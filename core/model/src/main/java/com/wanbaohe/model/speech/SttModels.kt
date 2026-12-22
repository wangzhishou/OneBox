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
 * 语音转文字（STT）引擎类型。
 *
 * 与 `TTSProviderType` 对称，新增引擎只需实现 `SttProvider` 并通过 Hilt `@IntoSet` 注册。
 */
enum class SttProviderType {
    /** 手机系统自带 SpeechRecognizer，零包体、即开即用。 */
    SYSTEM,

    /** 端侧离线 ASR 模型（LiteRT-LM / Parakeet / Whisper 等）。 */
    LOCAL_MODEL,

    /** 云端流式识别（自建 FunASR 网关反代 / 百度实时识别）。 */
    CLOUD,
}

/**
 * STT 引擎能力描述，供 UI 动态展示可用源与支持模式。
 */
data class SttProviderDescriptor(
    val providerType: SttProviderType,
    val source: SpeechEngineSource,
    val supportsOffline: Boolean,
    val supportsLiveMic: Boolean,
    val supportsAudioFile: Boolean,
)

/**
 * STT 识别输入源。
 */
sealed interface SttInputSource {
    /** 实时麦克风采集。 */
    data class Microphone(
        val languageTag: String = "",
    ) : SttInputSource

    /** 本地音频文件转写（优先 16kHz 单声道 16-bit PCM WAV）。 */
    data class AudioFile(
        val filePath: String,
        val mimeType: String = "audio/wav",
        val languageTag: String = "",
    ) : SttInputSource
}

/**
 * 统一的 STT 识别事件流。
 */
sealed interface SttEvent {
    data object Ready : SttEvent
    data class Rms(val level: Float) : SttEvent
    data class Partial(val text: String) : SttEvent
    /** 超时草稿仅供编辑，不能作为正式结果入库或扣分。 */
    data class TimedOut(val draft: String) : SttEvent
    data class Final(val text: String) : SttEvent
    data class Error(val message: String) : SttEvent
}
