/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.shifenmiao.ai.request

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.t8rin.logger.makeLog
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * LiteRT-LM 真实端侧运行时。
 *
 * 行为:
 * - prepare 校验模型文件存在后检查缓存(同时核对 modelId 与 supportsAudio 能力);
 *   未命中时先打断活跃推理并彻底释放旧 Engine 权重,再初始化新 Engine(优先 GPU,失败回退 CPU),
 *   避免聊天/翻译/ASR 大模型切换瞬间双份权重并存导致 OOM。
 *   注意部分设备(如模拟器)GPU 初始化延迟到首次推理才失败,此类失败由 generate
 *   在首批 token 之前捕获并做一次 CPU 回退重试。
 * - generate 每次新建 [Conversation]:system 消息进 systemInstruction,其余历史进
 *   initialMessages,最后一条作为本轮输入(支持文本与音频混排);流式 chunk 映射为 Token 事件。
 *   LiteRT-LM 按模型自带 chat template 渲染,不再走 [LocalChatTemplate.render];
 *   request.stop 的字符串没有原生对应参数,这里做输出后处理截断。
 * - cancel 通过 [Conversation.cancelProcess] 打断 native 推理;取消的轮次一律以
 *   Failed("cancelled") 收场,不会误报 Completed。
 *
 * 并发约定(三把锁,满足接口"native runtime 内部串行化"约束):
 * - [mutex] 只护可变状态(engine / loadedState / loadedModelId / conversations / cancelledSessionIds /
 *   activeSessionId / currentBackendIsGpu / releaseGeneration)的读写,临界区短平快;
 *   Engine 创建 / initialize / close 等耗时操作一律在锁外进行。
 * - [prepareMutex] 串行化模型加载/切换流程,切换前先通过 [inferenceMutex] 等待在途推理结束再释放旧权重。
 * - [inferenceMutex] 串行化整个推理过程(streamConversation + CPU 回退重试循环);
 *   协程取消按结构化取消上抛,锁随之释放。
 * - 新轮次接管:generate 排队进 [inferenceMutex] 之前,若仍有其他 sessionId 在推理,
 *   先 cancel(旧sessionId) 打断其 native 推理,避免新旧两轮互相等死。
 * - releaseAll 由 Application.onTrimMemory(TRIM_MEMORY_MODERATE 及以上)触发,
 *   任何时刻调用都安全(幂等),是内存压力下的保命路径。
 */
@Singleton
class LiteRtLmRuntime @Inject constructor(
    private val storageRegistry: AppStorageRegistry,
) : LocalLlmRuntime {

    private val mutex = Mutex()
    private val prepareMutex = Mutex()
    private val inferenceMutex = Mutex()
    private var engine: Engine? = null

    @Volatile
    private var loadedState: LoadedEngineState? = null
    private val _loadedModelId = MutableStateFlow<String?>(null)
    override val loadedModelId: StateFlow<String?> = _loadedModelId.asStateFlow()

    /** 当前 Engine 是否为 GPU 后端。部分设备(如模拟器)GPU 初始化延迟到首次推理才失败,
     *  generate 捕获到首批 token 之前的失败时据此做一次 CPU 回退重试。 */
    private var currentBackendIsGpu = false

    /** releaseAll 递增代际号:防止 onTrimMemory 在 createEngine 期间触发后仍挂载僵尸权重。 */
    private var releaseGeneration = 0L
    private val conversations = mutableMapOf<String, Conversation>()
    private val cancelledSessionIds = mutableSetOf<String>()

    /** 正在推理(持有 inferenceMutex)的 sessionId,供新轮次接管与 cancel 判活。 */
    private var activeSessionId: String? = null

    override fun isPreparedFor(model: LocalLlmModelSpec): Boolean {
        val state = loadedState ?: return false
        return state.modelId == model.id && (!model.supportsAudio || state.supportsAudio)
    }

    override suspend fun prepare(model: LocalLlmModelSpec): LocalLlmPrepareResult {
        if (model.modelPath.isBlank() || !File(model.modelPath).isFile) {
            return LocalLlmPrepareResult.Failure(LocalLlmError.ModelFileMissing)
        }
        return prepareMutex.withLock {
            // 锁内只做缓存命中判断: 目标模型已加载且满足音频能力要求时直接复用
            val cached = mutex.withLock { engine != null && isPreparedFor(model) }
            if (cached) return@withLock LocalLlmPrepareResult.Success(loadedModelId = model.id)

            // 切换模型或重建能力前，先打断正在进行的推理并彻底释放旧 Engine 权重，避免新旧权重叠加 OOM
            val activeConversations = mutex.withLock {
                activeSessionId?.let { cancelledSessionIds.add(it) }
                conversations.values.toList()
            }
            activeConversations.forEach { runCatching { it.cancelProcess() } }

            inferenceMutex.withLock {
                val (staleConversations, staleEngine) = mutex.withLock {
                    val convs = conversations.values.toList()
                    conversations.clear()
                    val old = engine
                    engine = null
                    loadedState = null
                    _loadedModelId.value = null
                    currentBackendIsGpu = false
                    convs to old
                }
                staleConversations.forEach { conv ->
                    runCatching { conv.cancelProcess() }
                    runCatching { conv.close() }
                }
                staleEngine?.let { closeEngine(it) }
            }

            val generationBeforeCreate = mutex.withLock { releaseGeneration }

            // Engine 创建与 initialize(大模型可达数秒)在状态锁外进行,不堵 cancel / releaseAll
            val created = createEngine(model, Backend.GPU())?.let { it to true }
                ?: createEngine(model, Backend.CPU())?.let { it to false }
                ?: return@withLock LocalLlmPrepareResult.Failure(LocalLlmError.RuntimeLoadFailed)
            val (newEngine, isGpu) = created

            var engineToClose: Engine? = null
            val releasedDuringCreate = mutex.withLock {
                if (releaseGeneration != generationBeforeCreate) {
                    engineToClose = newEngine
                    true
                } else {
                    engineToClose = engine
                    engine = newEngine
                    loadedState = LoadedEngineState(modelId = model.id, supportsAudio = model.supportsAudio)
                    _loadedModelId.value = model.id
                    currentBackendIsGpu = isGpu
                    false
                }
            }
            // 释放权重耗时,同样放在锁外
            engineToClose?.let { closeEngine(it) }
            if (releasedDuringCreate) {
                return@withLock LocalLlmPrepareResult.Failure(LocalLlmError.GenerationCancelled)
            }
            LocalLlmPrepareResult.Success(loadedModelId = model.id)
        }
    }

    override fun generate(request: LocalLlmGenerateRequest): Flow<LocalLlmGenerateEvent> = flow {
        // 新轮次接管:仍有其他 session 在推理时先打断它,再排队等推理锁;
        // 旧轮次会在流结束/失败后读到 cancelled 标记,以 Failed("cancelled") 收场
        mutex.withLock { activeSessionId }
            ?.takeIf { it != request.sessionId }
            ?.let { cancel(it) }

        inferenceMutex.withLock {
            val prepared = mutex.withLock {
                engine?.takeIf { isPreparedFor(request.model) }
            }
            if (prepared == null) {
                emit(LocalLlmGenerateEvent.Failed("Local model is not prepared: ${request.model.id}"))
                return@withLock
            }
            mutex.withLock { activeSessionId = request.sessionId }
            try {
                var currentEngine: Engine = prepared
                var emittedAnyToken = false
                var cpuRetried = false
                while (true) {
                    val failure = try {
                        streamConversation(currentEngine, request) { delta ->
                            emittedAnyToken = true
                            emit(LocalLlmGenerateEvent.Token(delta))
                        }
                        null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        t
                    }
                    // 成功与失败出口都要查取消标记:cancelProcess() 可能让流正常结束(无异常),
                    // 用户取消必须上报 Failed("cancelled") 而非 Completed
                    val cancelled = mutex.withLock { cancelledSessionIds.contains(request.sessionId) }
                    if (cancelled) {
                        emit(LocalLlmGenerateEvent.Failed("cancelled"))
                        return@withLock
                    }
                    if (failure == null) {
                        emit(LocalLlmGenerateEvent.Completed(finishReason = "stop"))
                        return@withLock
                    }
                    // GPU 初始化在部分设备(如模拟器)上延迟到首次推理才失败:
                    // 首批 token 之前的失败,回退 CPU 重建 Engine 重试一次;已产出 token 不重试,避免重复输出
                    val canCpuRetry = !emittedAnyToken && !cpuRetried && mutex.withLock { currentBackendIsGpu }
                    if (!canCpuRetry) {
                        emit(LocalLlmGenerateEvent.Failed(failure.message ?: "Local generation failed"))
                        return@withLock
                    }
                    cpuRetried = true
                    // CPU 重建前先释放失败的 GPU Engine，避免重试瞬间双份权重并存
                    makeLog { "LiteRtLmRuntime: GPU inference failed before first token, fallback to CPU. cause=${failure.message}" }
                    val staleGpu = mutex.withLock {
                        val old = engine
                        engine = null
                        loadedState = null
                        _loadedModelId.value = null
                        currentBackendIsGpu = false
                        old
                    }
                    staleGpu?.let { closeEngine(it) }

                    val cpuEngine = createEngine(request.model, Backend.CPU())
                    if (cpuEngine == null) {
                        emit(LocalLlmGenerateEvent.Failed("Local generation failed and CPU fallback unavailable"))
                        return@withLock
                    }
                    mutex.withLock {
                        engine = cpuEngine
                        loadedState = LoadedEngineState(
                            modelId = request.model.id,
                            supportsAudio = request.model.supportsAudio,
                        )
                        _loadedModelId.value = request.model.id
                        currentBackendIsGpu = false
                    }
                    currentEngine = cpuEngine
                }
            } finally {
                // 取消标记与活跃标记在所有出口统一清理(含 CancellationException 出口),避免无界增长
                withContext(NonCancellable) {
                    mutex.withLock {
                        if (activeSessionId == request.sessionId) activeSessionId = null
                        cancelledSessionIds.remove(request.sessionId)
                    }
                }
            }
        }
    }

    /** 单次会话流式输出;正常结束与命中 stop 串均正常返回,失败抛异常交由调用方处理。 */
    private suspend fun streamConversation(
        currentEngine: Engine,
        request: LocalLlmGenerateRequest,
        onDelta: suspend (String) -> Unit,
    ) {
        val nonSystem = request.messages.filterNot { it.role.equals("system", ignoreCase = true) }
        val outgoing = buildOutgoingMessage(nonSystem.lastOrNull(), request)
            ?: throw IllegalStateException("No message to send")
        val systemText = request.messages
            .filter { it.role.equals("system", ignoreCase = true) }
            .joinToString("\n") { it.textContent() }
        val maxOutputToken = request.maxTokens.takeIf { it > 0 }
        val config = ConversationConfig(
            systemInstruction = systemText.takeIf { it.isNotBlank() }?.let(Contents::of),
            initialMessages = nonSystem.dropLast(1).map { it.toLiteRtMessage() },
            samplerConfig = SamplerConfig(
                topK = request.topK.coerceAtLeast(1),
                topP = request.topP.coerceIn(0.0, 1.0),
                temperature = request.temperature.coerceAtLeast(0.0),
            ),
            maxOutputToken = maxOutputToken,
        )
        val conversation = withContext(Dispatchers.Default) { currentEngine.createConversation(config) }
        val alreadyCancelled = mutex.withLock {
            conversations[request.sessionId] = conversation
            cancelledSessionIds.contains(request.sessionId)
        }
        // 注册窗口内已被 cancel(如新轮次接管),立即打断,不空转 native 推理
        if (alreadyCancelled) runCatching { conversation.cancelProcess() }

        try {
            val activeStops = request.stop.filter { it.isNotEmpty() }
            val maxStopLen = activeStops.maxOfOrNull { it.length } ?: 0
            val fullText = StringBuilder()
            conversation.sendMessageAsync(outgoing, maxOutputToken = maxOutputToken)
                .collect { chunk ->
                    val delta = chunk.text()
                    if (delta.isEmpty()) return@collect
                    val prevLen = fullText.length
                    fullText.append(delta)
                    val stopIndex = if (activeStops.isEmpty()) {
                        null
                    } else {
                        val searchFrom = (prevLen - maxStopLen + 1).coerceAtLeast(0)
                        activeStops
                            .mapNotNull { s -> fullText.indexOf(s, searchFrom).takeIf { it >= 0 } }
                            .minOrNull()
                    }
                    if (stopIndex != null) {
                        // 命中 stop 串:只发截断后的增量,随后打断 native 推理
                        if (stopIndex > prevLen) {
                            onDelta(fullText.substring(prevLen, stopIndex))
                        }
                        conversation.cancelProcess()
                        throw StopSequenceReached()
                    }
                    onDelta(delta)
                }
        } catch (_: StopSequenceReached) {
            // 命中 stop 串,按正常结束处理
        } finally {
            mutex.withLock { conversations.remove(request.sessionId) }
            runCatching { conversation.close() }
        }
    }

    override suspend fun cancel(sessionId: String) {
        val conversation = mutex.withLock {
            val conv = conversations[sessionId]
            // 只对确实活跃的 session 打取消标记,避免对早已结束的 session 滞留标记
            if (conv != null || activeSessionId == sessionId) cancelledSessionIds.add(sessionId)
            conv
        }
        conversation?.let { runCatching { it.cancelProcess() } }
    }

    override suspend fun releaseAll() {
        val (activeConversations, staleEngine) = mutex.withLock {
            releaseGeneration += 1
            val convs = conversations.values.toList()
            conversations.clear()
            cancelledSessionIds.clear()
            val e = engine
            engine = null
            loadedState = null
            _loadedModelId.value = null
            currentBackendIsGpu = false
            convs to e
        }
        // 打断与关闭放在锁外:进行中的 generate 会因流断裂以 Failed 收场,
        // 其 finally 自行清理残余状态
        activeConversations.forEach { conversation ->
            runCatching { conversation.cancelProcess() }
            runCatching { conversation.close() }
        }
        staleEngine?.let { closeEngine(it) }
    }

    /** Engine.initialize 为阻塞调用(大模型可达数秒),放到 Default dispatcher。 */
    private suspend fun createEngine(model: LocalLlmModelSpec, backend: Backend): Engine? =
        withContext(Dispatchers.Default) {
            val candidate = Engine(
                EngineConfig(
                    modelPath = model.modelPath,
                    backend = backend,
                    audioBackend = if (model.supportsAudio) Backend.CPU() else null,
                    maxNumTokens = model.contextWindowTokens,
                    // 推理编译/权重缓存(GPU mldrift + XNNPack,单模型可达 ~1.8GB)落 noBackupFilesDir:
                    // 既避免被 installd 按 cacheDir 配额随时清空(S23 Ultra 实测 45s 即 purge)，
                    // 又自动排除出 Android 云备份，且可由 AppStorageRegistry 统一统计与清理
                    cacheDir = inferenceCacheDir().absolutePath,
                )
            )
            try {
                candidate.initialize()
                makeLog { "LiteRtLmRuntime: engine initialized model=${model.id} backend=${if (backend is Backend.GPU) "GPU" else "CPU"} audio=${model.supportsAudio}" }
                candidate
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                makeLog { "LiteRtLmRuntime: engine init failed model=${model.id} backend=${if (backend is Backend.GPU) "GPU" else "CPU"} audio=${model.supportsAudio}: $t" }
                if (candidate.isInitialized()) runCatching { candidate.close() }
                null
            }
        }

    private suspend fun inferenceCacheDir(): File =
        storageRegistry.prepare(StorageDirectory.LLM_INFERENCE_CACHE)

    /** 释放权重耗时,切到 Default 且不可取消;调用方不得持有 [mutex]。 */
    private suspend fun closeEngine(target: Engine) {
        withContext(NonCancellable + Dispatchers.Default) {
            if (target.isInitialized()) runCatching { target.close() }
        }
    }

    private fun buildOutgoingMessage(
        lastMessage: com.shifenmiao.model.ai.unified.LlmMessage?,
        request: LocalLlmGenerateRequest,
    ): Message? {
        val audioFilePath = request.audioFilePath?.takeIf { it.isNotBlank() }
        val audioBytes = request.audioBytes?.takeIf { it.isNotEmpty() }
        if (audioFilePath == null && audioBytes == null) {
            return lastMessage?.toLiteRtMessage()
        }
        val parts = mutableListOf<Content>()
        audioFilePath?.let { parts += Content.AudioFile(it) }
        audioBytes?.let { parts += Content.AudioBytes(it) }
        lastMessage?.textContent()?.takeIf { it.isNotBlank() }?.let { parts += Content.Text(it) }
        return Message.user(Contents.of(parts))
    }

    private fun com.shifenmiao.model.ai.unified.LlmMessage.toLiteRtMessage(): Message =
        when (role.lowercase()) {
            "assistant", "model" -> Message.model(textContent())
            else -> Message.user(textContent())
        }

    private fun Message.text(): String =
        contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }

    private data class LoadedEngineState(
        val modelId: String,
        val supportsAudio: Boolean,
    )

    private class StopSequenceReached : Exception()
}
