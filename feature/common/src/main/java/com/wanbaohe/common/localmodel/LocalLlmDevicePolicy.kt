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

package com.wanbaohe.common.localmodel

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.core.content.getSystemService
import java.io.File

/**
 * 端侧 LLM 设备的内存准入、上下文预算与按模型隔离的推理缓存策略。
 *
 * 由运行时（LiteRtLmRuntime）、模型注册表（LocalModelDirectoryRegistry）、
 * 模型管理页（LocalModelManagementComponent）与模型仓库（DefaultLocalModelRepository）共用，
 * 避免上下文预算漂移或缓存清理漏删。
 */
object LocalLlmDevicePolicy {

    const val CACHE_SUBDIR_GPU = "gpu"
    const val CACHE_SUBDIR_CPU = "cpu"

    const val DEFAULT_CONTEXT_WINDOW_TOKENS = 4096
    const val LOW_RAM_CONTEXT_WINDOW_TOKENS = 2048

    /** 6 GB 物理机在 Android 上报告的 totalMem 通常约 5.4~5.7 GiB；低于 5200 MiB（~5.08 GiB）视为 ≤4 GB 档。 */
    private const val LOW_RAM_TOTAL_THRESHOLD_BYTES = 5_200L * 1024 * 1024

    /** ≥300 MiB 的 .litertlm 视为大语言模型（如 Gemma 3 1B 585MB、Qwen3-0.6B 615MB、HY-MT3 1.83GB），小模型（如 Whisper 42MB）不按大 LLM 门槛拦截。 */
    private const val LARGE_LLM_FILE_SIZE_THRESHOLD_BYTES = 300L * 1024 * 1024
    private const val LARGE_LLM_MIN_AVAIL_RAM_BYTES = 1_024L * 1024 * 1024

    /** 超大文件（如 1.83GB 翻译模型）不按 2x 线性放大，封顶 2 GiB 避免误杀 6 GB / 8 GB 真机。 */
    private const val LARGE_LLM_MAX_AVAIL_RAM_BYTES = 2_048L * 1024 * 1024
    private const val LARGE_LLM_AVAIL_HEADROOM_BYTES = 512L * 1024 * 1024
    private const val SMALL_MODEL_MIN_AVAIL_RAM_BYTES = 256L * 1024 * 1024
    private const val LMK_SAFETY_HEADROOM_BYTES = 512L * 1024 * 1024

    private val SAFE_CACHE_SEGMENT_REGEX = Regex("[^a-zA-Z0-9._-]")

    fun readMemoryInfo(context: Context): ActivityManager.MemoryInfo? {
        val activityManager = context.getSystemService<ActivityManager>() ?: return null
        return ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
    }

    fun isLowRamDevice(context: Context): Boolean {
        val activityManager = context.getSystemService<ActivityManager>() ?: return false
        if (activityManager.isLowRamDevice) return true
        val info = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        return info.totalMem in 1 until LOW_RAM_TOTAL_THRESHOLD_BYTES
    }

    fun isEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val hardware = Build.HARDWARE.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()
        val product = Build.PRODUCT.lowercase()
        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            fingerprint.contains("emulator") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            manufacturer.contains("genymotion") ||
            product.contains("sdk_gphone") ||
            product.contains("emulator") ||
            product.contains("vbox86p")
    }

    /** 统一上下文窗口预算：低内存或模拟器钳位至 2048，其余保持默认 4096（或模型声明的更小值）。 */
    fun recommendedContextWindowTokens(
        context: Context,
        requested: Int = DEFAULT_CONTEXT_WINDOW_TOKENS,
    ): Int {
        val normalized = requested.takeIf { it > 0 } ?: DEFAULT_CONTEXT_WINDOW_TOKENS
        return if (isLowRamDevice(context) || isEmulator()) {
            minOf(normalized, LOW_RAM_CONTEXT_WINDOW_TOKENS)
        } else {
            normalized
        }
    }

    /**
     * 模型级内存准入判断：
     * LiteRT-LM CPU XNNPACK / GPU 多子图初始化峰值可达模型体积的数倍
     * （实测 585MB Gemma 3 1B 仅 CPU 初始化即可吃掉 ~1.1 GiB RSS + 2.4 GiB Swap，在 4GB 设备稳定触发 LMK）。
     * 在 Engine.initialize() 之前安全拒绝已知超出设备承载能力的模型，避免整个进程被系统强杀。
     */
    fun hasEnoughMemoryForModel(context: Context, modelFileBytes: Long): Boolean {
        val info = readMemoryInfo(context) ?: return true
        if (info.lowMemory) return false
        if (modelFileBytes <= 0L) return true

        val isLargeLlm = modelFileBytes >= LARGE_LLM_FILE_SIZE_THRESHOLD_BYTES
        if (isLargeLlm) {
            if (info.totalMem in 1 until LOW_RAM_TOTAL_THRESHOLD_BYTES) {
                return false
            }
            val minAvail = (modelFileBytes + LARGE_LLM_AVAIL_HEADROOM_BYTES)
                .coerceIn(LARGE_LLM_MIN_AVAIL_RAM_BYTES, LARGE_LLM_MAX_AVAIL_RAM_BYTES)
            val thresholdFloor = if (info.threshold > 0L) info.threshold + LMK_SAFETY_HEADROOM_BYTES else 0L
            return info.availMem >= maxOf(minAvail, thresholdFloor)
        }

        val minAvail = maxOf(modelFileBytes * 3L, SMALL_MODEL_MIN_AVAIL_RAM_BYTES)
        return info.availMem >= minAvail
    }

    /** 将 modelId / 文件名规范化为安全的单级缓存子目录名（小写化并自动剥离任意大小写的 .litertlm 后缀）。 */
    fun modelCacheKey(modelIdOrFileName: String): String {
        val base = modelIdOrFileName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .lowercase()
            .removeSuffix(".litertlm")
            .replace(SAFE_CACHE_SEGMENT_REGEX, "_")
            .trim('_')
        return base.ifBlank { "default" }
    }

    fun modelBackendCacheDir(baseCacheDir: File, modelIdOrFileName: String, isGpu: Boolean): File {
        val backendDir = File(baseCacheDir, if (isGpu) CACHE_SUBDIR_GPU else CACHE_SUBDIR_CPU)
        return File(backendDir, modelCacheKey(modelIdOrFileName))
    }
}
