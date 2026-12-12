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

import com.shifenmiao.model.channel.FlavorType

/**
 * 端侧离线语音转录（ASR）`.litertlm` 模型配置（仅海外 google / foss 渠道）。
 *
 * 与 `LocalTranslationModel` 保持一致的双版本分流策略：
 * - `google`（litertlm 0.20.x）：主力使用 `parakeet_tdt_0.6b_v3_5s_i8_stateful.litertlm`（欧美 25 语种）；
 * - `foss`（litertlm 0.19.1 F-Droid 合规线）：默认回退至 `whisper_tiny_30s_i8.litertlm`。
 */
object LocalAsrModel {
    const val FILE_NAME = "parakeet_tdt_0.6b_v3_5s_i8_stateful.litertlm"
    const val MODEL_NAME = "parakeet_tdt_0.6b_v3_5s_i8_stateful"
    const val DISPLAY_NAME = "Parakeet-TDT 0.6B v3"

    const val LEGACY_FILE_NAME = "whisper_tiny_30s_i8.litertlm"
    const val LEGACY_MODEL_NAME = "whisper_tiny_30s_i8"
    const val LEGACY_DISPLAY_NAME = "Whisper Tiny"

    /**
     * 兜底下载地址：Hugging Face `litert-community` 官方直链（仅海外渠道使用）；
     * 后续上传至 R2 镜像后可通过远程配置 `localAsrModelUrl` 覆盖。
     */
    const val DEFAULT_DOWNLOAD_URL =
        "https://huggingface.co/litert-community/parakeet-tdt-0.6b-v3/resolve/main/parakeet_tdt_0.6b_v3_5s_i8_stateful.litertlm"

    /**
     * foss 0.19.1 兼容档兜底下载地址：Hugging Face `litert-community` 官方直链；
     * 后续可通过远程配置 `localAsrLegacyModelUrl` 覆盖。
     */
    const val LEGACY_DEFAULT_DOWNLOAD_URL =
        "https://huggingface.co/litert-community/whisper-tiny/resolve/main/whisper_tiny_30s_i8.litertlm"

    val defaultDownloadUrl: String get() = DEFAULT_DOWNLOAD_URL

    val legacyDefaultDownloadUrl: String get() = LEGACY_DEFAULT_DOWNLOAD_URL

    val activeFileName: String
        get() = if (FlavorType.fromName() == FlavorType.FOSS) LEGACY_FILE_NAME else FILE_NAME

    val activeModelName: String
        get() = if (FlavorType.fromName() == FlavorType.FOSS) LEGACY_MODEL_NAME else MODEL_NAME

    val activeDisplayName: String
        get() = if (FlavorType.fromName() == FlavorType.FOSS) LEGACY_DISPLAY_NAME else DISPLAY_NAME

    val activeDefaultDownloadUrl: String
        get() = if (FlavorType.fromName() == FlavorType.FOSS) LEGACY_DEFAULT_DOWNLOAD_URL else DEFAULT_DOWNLOAD_URL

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
