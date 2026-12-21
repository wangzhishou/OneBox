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

package com.wanbaohe.ai.asr

import com.shifenmiao.ai.request.LocalLlmError
import com.shifenmiao.ai.request.LocalLlmGenerateEvent
import com.shifenmiao.ai.request.LocalLlmGenerateRequest
import com.shifenmiao.ai.request.LocalLlmModelRegistry
import com.shifenmiao.ai.request.LocalLlmPrepareResult
import com.shifenmiao.ai.request.LocalLlmRuntime
import com.shifenmiao.ai.request.LocalLlmSessionManager
import com.shifenmiao.model.ai.unified.LlmMessage
import com.shifenmiao.model.channel.OnDeviceAiCapabilities
import com.wanbaohe.interfaces.ai.LocalAsrError
import com.wanbaohe.interfaces.ai.LocalAsrEvent
import com.wanbaohe.interfaces.ai.LocalAsrPrepareResult
import com.wanbaohe.interfaces.ai.LocalAsrRequest
import com.wanbaohe.interfaces.ai.LocalAsrService
import com.wanbaohe.model.remote.LocalAsrModel
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/**
 * 海外渠道（google / foss）端侧离线语音转录实现。
 *
 * 复用 [LocalLlmSessionManager] 与 [LocalLlmRuntime]（LiteRT-LM）：
 * - 切模型前先释放旧权重，避免聊天/翻译/ASR 大模型叠加 OOM；
 * - 共享 `onTrimMemory` 内存压力释放与模型删除事件监听；
 * - 全链路跟踪 session 取消状态，冷加载 `prepare()` 期间取消不会继续进入 `generate()`；
 * - 端侧离线运行，豁免登录、核验与积分门控。
 */
@Singleton
class LiteRtLocalAsrService @Inject constructor(
    private val runtime: LocalLlmRuntime,
    private val whisper: WhisperTranscriber,
    private val modelRegistry: LocalLlmModelRegistry,
    private val sessionManager: LocalLlmSessionManager,
) : LocalAsrService {

    private val capabilities = OnDeviceAiCapabilities.fromFlavor()
    private val activeSessions = ConcurrentHashMap.newKeySet<String>()
    private val cancelledSessions = ConcurrentHashMap.newKeySet<String>()

    override fun isSupported(): Boolean = capabilities.isLocalAsrSupported

    override fun isModelInstalled(modelName: String): Boolean {
        if (!capabilities.isLocalAsrSupported) return false
        val targetModel = resolveModelName(modelName)
        return modelRegistry.resolve(targetModel) != null
    }

    override suspend fun prepare(modelName: String): LocalAsrPrepareResult {
        if (!capabilities.isLocalAsrSupported) {
            return LocalAsrPrepareResult.Failure(LocalAsrError.UnsupportedChannel)
        }
        val targetModel = resolveModelName(modelName)
        val rawSpec = modelRegistry.resolve(targetModel)
            ?: return LocalAsrPrepareResult.Failure(LocalAsrError.ModelFileMissing)
        if (targetModel == LocalAsrModel.LEGACY_MODEL_NAME) {
            // 独立编码器与解码器在转写时按文件加载，生命周期不跨会话。
            return LocalAsrPrepareResult.Success(targetModel)
        }
        val spec = if (rawSpec.supportsAudio) rawSpec else rawSpec.copy(supportsAudio = true)
        return when (val result = sessionManager.prepare(spec)) {
            is LocalLlmPrepareResult.Success -> LocalAsrPrepareResult.Success(result.loadedModelId)
            is LocalLlmPrepareResult.Failure -> LocalAsrPrepareResult.Failure(result.error.toAsrError())
        }
    }

    override fun transcribe(request: LocalAsrRequest): Flow<LocalAsrEvent> = flow {
        if (!capabilities.isLocalAsrSupported) {
            emit(LocalAsrEvent.Failed(LocalAsrError.UnsupportedChannel))
            return@flow
        }
        val audioFile = request.wavFile?.takeIf { it.isFile && it.length() > 0L }
        val audioBytes = request.audioBytes?.takeIf { it.isNotEmpty() }
        if (audioFile == null && audioBytes == null) {
            emit(LocalAsrEvent.Failed(LocalAsrError.InvalidAudioInput))
            return@flow
        }

        val sessionId = request.sessionId
        if (cancelledSessions.contains(sessionId)) {
            cancelledSessions.remove(sessionId)
            emit(LocalAsrEvent.Failed(LocalAsrError.Cancelled))
            return@flow
        }
        activeSessions.add(sessionId)
        try {
            val targetModel = resolveModelName(request.modelName)
            val rawSpec = modelRegistry.resolve(targetModel)
            if (rawSpec == null) {
                emit(LocalAsrEvent.Failed(LocalAsrError.ModelFileMissing))
                return@flow
            }
            if (targetModel == LocalAsrModel.LEGACY_MODEL_NAME) {
                val transcript = StringBuilder()
                var failed = false
                whisper.segments(rawSpec.modelPath, request) { sessionId in cancelledSessions }
                    .catch { error ->
                        if (error is CancellationException) throw error
                        failed = true
                        android.util.Log.w("WhisperTiny", "Transcription failed", error)
                    }
                    .collect { segment ->
                        val delta = if (transcript.isEmpty()) segment else "\n$segment"
                        transcript.append(delta)
                        emit(LocalAsrEvent.Delta(delta))
                    }
                if (failed) {
                    emit(LocalAsrEvent.Failed(LocalAsrError.RuntimeLoadFailed))
                    return@flow
                }
                if (sessionId in cancelledSessions) emit(LocalAsrEvent.Failed(LocalAsrError.Cancelled))
                else emit(LocalAsrEvent.Completed(transcript.toString(), "stop"))
                return@flow
            }
            val spec = if (rawSpec.supportsAudio) rawSpec else rawSpec.copy(supportsAudio = true)

            if (cancelledSessions.contains(sessionId)) {
                emit(LocalAsrEvent.Failed(LocalAsrError.Cancelled))
                return@flow
            }

            when (val prepared = sessionManager.prepare(spec)) {
                is LocalLlmPrepareResult.Failure -> {
                    val error = if (cancelledSessions.contains(sessionId)) {
                        LocalAsrError.Cancelled
                    } else {
                        prepared.error.toAsrError()
                    }
                    emit(LocalAsrEvent.Failed(error))
                    return@flow
                }

                is LocalLlmPrepareResult.Success -> Unit
            }

            // 冷加载期间用户点击取消：prepare 结束后立刻中断，不再进入 generate()
            if (cancelledSessions.contains(sessionId)) {
                emit(LocalAsrEvent.Failed(LocalAsrError.Cancelled))
                return@flow
            }

            val prompt = request.prompt.ifBlank { LocalAsrRequest.DEFAULT_TRANSCRIBE_PROMPT }
            val runtimeRequest = LocalLlmGenerateRequest(
                sessionId = sessionId,
                model = spec,
                messages = listOf(LlmMessage.createTextMessage(role = "user", text = prompt)),
                temperature = 0.0,
                topP = 1.0,
                topK = 1,
                maxTokens = request.maxTokens.coerceAtLeast(1),
                audioFilePath = audioFile?.absolutePath,
                audioBytes = if (audioFile == null) audioBytes else null,
            )

            val fullText = StringBuilder()
            runtime.generate(runtimeRequest).collect { event ->
                when (event) {
                    is LocalLlmGenerateEvent.Token -> {
                        fullText.append(event.text)
                        emit(LocalAsrEvent.Delta(event.text))
                    }

                    is LocalLlmGenerateEvent.Completed -> emit(
                        LocalAsrEvent.Completed(
                            fullText = fullText.toString().trim(),
                            finishReason = event.finishReason,
                        )
                    )

                    is LocalLlmGenerateEvent.Failed -> {
                        val error = if (
                            cancelledSessions.contains(sessionId) ||
                            event.message.equals("cancelled", ignoreCase = true)
                        ) {
                            LocalAsrError.Cancelled
                        } else {
                            LocalAsrError.Unknown(event.message)
                        }
                        emit(LocalAsrEvent.Failed(error))
                    }
                }
            }
        } catch (e: CancellationException) {
            cancelledSessions.add(sessionId)
            withContext(NonCancellable) { runtime.cancel(sessionId) }
            throw e
        } finally {
            activeSessions.remove(sessionId)
            cancelledSessions.remove(sessionId)
        }
    }

    override suspend fun cancel(sessionId: String) {
        if (activeSessions.contains(sessionId)) {
            cancelledSessions.add(sessionId)
        }
        runtime.cancel(sessionId)
    }

    override fun scheduleRelease() = sessionManager.scheduleRelease()

    override suspend fun releaseAll() = sessionManager.releaseAll()

    private fun resolveModelName(modelName: String): String =
        modelName.trim().ifBlank { LocalAsrModel.activeModelName }

    private fun LocalLlmError.toAsrError(): LocalAsrError = when (this) {
        LocalLlmError.ModelFileMissing -> LocalAsrError.ModelFileMissing
        LocalLlmError.RuntimeLoadFailed,
        LocalLlmError.UnsupportedAbi,
        LocalLlmError.NotEnoughMemory -> LocalAsrError.RuntimeLoadFailed

        LocalLlmError.GenerationCancelled -> LocalAsrError.Cancelled
        LocalLlmError.ContextTooLong -> LocalAsrError.Unknown("Context window exceeded")
        is LocalLlmError.Unknown -> LocalAsrError.Unknown(message)
    }
}
