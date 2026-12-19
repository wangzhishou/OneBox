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

package com.wanbaohe.model.speech

/**
 * 语音引擎（TTS / STT）来源层级。
 *
 * UI 与上层业务通过该枚举区分免登录离线引擎与需要配置/门控的云端引擎，
 * 新增具体引擎实现时无需在业务层硬编码 provider 类型。
 */
enum class SpeechEngineSource {
    /** 手机自带系统引擎（Android TextToSpeech / SpeechRecognizer），零包体、即开即用。 */
    SYSTEM,

    /** 可下载或手动导入的端侧离线模型（LiteRT-LM / Piper / Kokoro 等）。 */
    LOCAL_DOWNLOADED,

    /** 线上 BYOK 直连（用户自填 API Key，豁免代理积分）。 */
    CLOUD_DIRECT,

    /** 自有代理云端接口（需走登录、核验与积分门控）。 */
    CLOUD_PROXY,
}

/**
 * 语音引擎当前可用状态。
 */
sealed interface SpeechEngineStatus {
    data object Ready : SpeechEngineStatus
    data object NeedsApiConfig : SpeechEngineStatus
    data class ModelMissing(
        val modelId: String,
        val sizeHintBytes: Long? = null,
    ) : SpeechEngineStatus
    data object UnsupportedChannel : SpeechEngineStatus
    data class Unavailable(val reason: String) : SpeechEngineStatus
}

/**
 * 统一的音色描述，兼容系统语音包、端侧模型音色与云端预置音色。
 */
data class SpeechVoiceOption(
    val id: String,
    val displayName: String,
    val languageTag: String = "",
    val isLocal: Boolean = false,
)
