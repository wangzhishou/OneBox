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

import android.app.ActivityManager
import android.content.Context
import androidx.core.content.getSystemService
import com.shifenmiao.common.localmodel.LocalModelRepository
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiRequestProtocol
import com.t8rin.logger.makeLog
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 端侧 LLM 会话管理器:在 [LocalLlmRuntime] 之上收口"加载状态 / 预热 / 延迟释放"三件事。
 *
 * - 加载状态:[loadingModelName] 非 null 表示模型正在加载(预热或首次推理前的 prepare),
 *   UI 据此展示"正在加载本地模型…"提示,把数秒的不可见等待变成可解释的等待。
 * - 预热:进入聊天页调 [maybeWarmUp],仅端侧引擎且总 RAM ≥ [WARM_UP_MIN_TOTAL_RAM_BYTES]
 *   才后台加载,低端机保持懒加载;幂等,已加载 / 加载中直接返回。
 * - 延迟释放:离开聊天页调 [scheduleRelease](默认 60s)后释放 native 权重,
 *   平衡"重回聊天秒回"与"后台长时间持有数 GB 权重被 LMK 杀";
 *   [prepare] 入口会取消待执行的释放,模型只在聊天场景存活。
 *
 * 内存压力保命路径(AppApplication.onTrimMemory)必须改走 [releaseAll],
 * 保证 [loadedModelId] 缓存不失真。
 */
@Singleton
class LocalLlmSessionManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val runtime: LocalLlmRuntime,
    private val modelRegistry: LocalLlmModelRegistry,
    localModelRepository: LocalModelRepository,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _loadingModelName = MutableStateFlow<String?>(null)
    val loadingModelName: StateFlow<String?> = _loadingModelName

    @Volatile
    private var loadingModelId: String? = null
    private val deletedWhileLoading = ConcurrentHashMap.newKeySet<String>()

    private var releaseJob: Job? = null

    init {
        // 本地模型被删除时：已加载则立即释放；正在加载中则打标，待 prepare 完成后立即释放避免竞态泄漏
        scope.launch {
            localModelRepository.deletedModelEvents.collect { deletedModelName ->
                runtime.clearModelRuntimeState(deletedModelName)
                val normalized = deletedModelName.lowercase()
                if (loadingModelId.equals(deletedModelName, ignoreCase = true)) {
                    deletedWhileLoading.add(normalized)
                }
                if (runtime.loadedModelId.value.equals(deletedModelName, ignoreCase = true)) {
                    makeLog { "LocalLlmSessionManager: releasing deleted model=$deletedModelName" }
                    releaseAll()
                }
            }
        }
    }

    /** prepare 唯一入口:直接以 runtime.isPreparedFor 为单一真值来源，避免双份缓存漂移与能力失配。 */
    suspend fun prepare(spec: LocalLlmModelSpec): LocalLlmPrepareResult {
        releaseJob?.cancel()
        releaseJob = null
        if (runtime.isPreparedFor(spec)) return LocalLlmPrepareResult.Success(spec.id)
        val normalizedId = spec.id.lowercase()
        deletedWhileLoading.remove(normalizedId)
        loadingModelId = spec.id
        _loadingModelName.value = spec.displayName
        val result = try {
            runCatching { runtime.prepare(spec) }
                .getOrElse { LocalLlmPrepareResult.Failure(LocalLlmError.Unknown(it.message ?: "prepare failed")) }
        } finally {
            if (loadingModelId == spec.id) loadingModelId = null
            _loadingModelName.compareAndSet(spec.displayName, null)
        }
        // 若在加载窗口内该模型被删除，立即释放刚加载的引擎并返回文件缺失错误
        if (deletedWhileLoading.remove(normalizedId)) {
            makeLog { "LocalLlmSessionManager: model deleted during prepare, releasing model=${spec.id}" }
            releaseAll()
            return LocalLlmPrepareResult.Failure(LocalLlmError.ModelFileMissing)
        }
        return result
    }

    /** 进入聊天页预热:协议 / RAM / 幂等检查通过后后台加载,失败静默(发送时还有懒加载兜底)。 */
    fun maybeWarmUp(engine: AiEngine) {
        if (engine.requestProtocol != AiRequestProtocol.LOCAL_ON_DEVICE) return
        val modelName = engine.model.name.takeIf { it.isNotBlank() } ?: return
        if (runtime.loadedModelId.value == modelName || _loadingModelName.value != null) return
        if (totalRamBytes() < WARM_UP_MIN_TOTAL_RAM_BYTES) {
            makeLog { "LocalLlmSessionManager: skip warm-up, total RAM below threshold" }
            return
        }
        scope.launch {
            val spec = modelRegistry.resolve(modelName) ?: return@launch
            makeLog { "LocalLlmSessionManager: warm-up start model=$modelName" }
            prepare(spec)
        }
    }

    /** 离开聊天页延迟释放;[delayMillis] 内再次 prepare(重回聊天 / 发消息)会取消。 */
    fun scheduleRelease(delayMillis: Long = RELEASE_DELAY_MILLIS) {
        if (runtime.loadedModelId.value == null && _loadingModelName.value == null) return
        releaseJob?.cancel()
        releaseJob = scope.launch {
            delay(delayMillis)
            makeLog { "LocalLlmSessionManager: delayed release fired" }
            releaseAll()
        }
    }

    /** 立即释放(内存压力保命路径);幂等,任何时刻调用都安全。 */
    suspend fun releaseAll() {
        releaseJob?.cancel()
        releaseJob = null
        _loadingModelName.value = null
        runtime.releaseAll()
    }

    private fun totalRamBytes(): Long {
        val activityManager = context.getSystemService<ActivityManager>() ?: return 0L
        val info = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(info)
        return info.totalMem
    }

    private companion object {
        /** 预热门槛:总 RAM ≥ 7GB(8GB 机型实际报告约 7.3GB+,6GB 机型约 5.5GB 不预热)。 */
        const val WARM_UP_MIN_TOTAL_RAM_BYTES = 7L * 1024 * 1024 * 1024
        const val RELEASE_DELAY_MILLIS = 60_000L
    }
}
