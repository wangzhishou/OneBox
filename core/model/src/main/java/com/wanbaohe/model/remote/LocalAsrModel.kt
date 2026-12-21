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

package com.wanbaohe.model.remote

/**
 * 端侧离线语音转录（ASR）`.litertlm` 模型配置（仅海外 google / foss 渠道）。
 * 默认使用 `parakeet_tdt_0.6b_v3_5s_i8_stateful.litertlm`（欧美 25 语种），
 * Whisper Tiny 作为旧安装与用户手动导入模型的兼容档保留。
 */
object LocalAsrModel {
    const val FILE_NAME = "parakeet_tdt_0.6b_v3_5s_i8_stateful.litertlm"
    const val MODEL_NAME = "parakeet_tdt_0.6b_v3_5s_i8_stateful"
    const val DISPLAY_NAME = "Parakeet-TDT 0.6B v3"

    const val LEGACY_FILE_NAME = "whisper_tiny_30s_i8.litertlm"
    const val LEGACY_MODEL_NAME = "whisper_tiny_30s_i8"
    const val LEGACY_DISPLAY_NAME = "Whisper Tiny"
    const val LEGACY_SIZE_BYTES = 41_804_416L

    /** 语音工坊与模型管理页当前推荐下载的统一真源。 */
    const val RECOMMENDED_FILE_NAME = LEGACY_FILE_NAME
    const val RECOMMENDED_MODEL_NAME = LEGACY_MODEL_NAME
    const val RECOMMENDED_SIZE_BYTES = LEGACY_SIZE_BYTES

    /**
     * 兜底下载地址：万宝盒 R2 镜像（与 gemma3 / Qwen3 同一 `models/` 前缀），国内可直连；
     * 线上以远程配置 `localAsrModelUrl` 为准（未下发或为空才回退到这里）。
     * 来源：Hugging Face `litert-community/parakeet-tdt-0.6b-v3`。
     */
    const val DEFAULT_DOWNLOAD_URL =
        "https://images.oneboxable.com/models/parakeet_tdt_0.6b_v3_5s_i8_stateful.litertlm"

    /**
     * 旧版 Whisper Tiny 兜底下载地址（R2 镜像）；可通过远程配置 `localAsrLegacyModelUrl` 覆盖。
     * 来源：Hugging Face `litert-community/whisper-tiny`。
     */
    const val LEGACY_DEFAULT_DOWNLOAD_URL =
        "https://images.oneboxable.com/models/whisper_tiny_30s_i8.litertlm"

    val defaultDownloadUrl: String get() = DEFAULT_DOWNLOAD_URL

    val legacyDefaultDownloadUrl: String get() = LEGACY_DEFAULT_DOWNLOAD_URL

    val activeFileName: String = FILE_NAME
    val activeModelName: String = MODEL_NAME
    val activeDisplayName: String = DISPLAY_NAME
    val activeDefaultDownloadUrl: String = DEFAULT_DOWNLOAD_URL

    /**
     * 判断给定模型名（不含 `.litertlm` 扩展名）是否需要启用 LiteRT-LM 音频执行器。
     * 除内置活跃/兼容档外，也覆盖用户手动导入的常见开源 ASR `.litertlm` 命名。
     */
    fun isAsrModelName(modelName: String): Boolean {
        val normalized = modelName.trim().lowercase()
        if (normalized.isEmpty()) return false
        return normalized == MODEL_NAME ||
            normalized == LEGACY_MODEL_NAME ||
            ASR_NAME_PREFIXES.any { normalized.startsWith(it) } ||
            ASR_NAME_KEYWORDS.any { normalized.contains(it) }
    }

    private val ASR_NAME_PREFIXES = listOf(
        "parakeet",
        "whisper",
        "moonshine",
        "granite-speech",
        "cohere-transcribe",
        "qwen3-asr",
        "fun-asr",
        "sensevoice",
    )

    private val ASR_NAME_KEYWORDS = listOf(
        "-asr",
        "_asr",
        "transcribe",
    )
}
