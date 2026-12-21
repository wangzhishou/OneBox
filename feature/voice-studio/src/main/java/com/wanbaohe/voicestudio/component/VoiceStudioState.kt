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
 */

package com.wanbaohe.voicestudio.component

import com.shifenmiao.model.tts.TTSProviderDescriptor
import com.shifenmiao.model.tts.TTSProviderType
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SpeechVoiceOption
import com.wanbaohe.model.speech.SttProviderDescriptor
import com.wanbaohe.model.speech.SttProviderType

enum class VoiceStudioTab(val key: String) {
    STT("stt"),
    TTS("tts"),
    SETTINGS("settings");

    companion object {
        fun fromKey(key: String?): VoiceStudioTab = when (key?.trim()?.lowercase()) {
            "tts", "speak", "synthesis" -> TTS
            "settings", "setting", "config" -> SETTINGS
            else -> STT
        }
    }
}

enum class HistoryFilter {
    ALL,
    STT,
    TTS,
}

sealed interface VoiceStudioRoute {
    data object Main : VoiceStudioRoute
    data class History(val initialFilter: HistoryFilter = HistoryFilter.ALL) : VoiceStudioRoute
}

data class VoiceStudioUiState(
    val route: VoiceStudioRoute = VoiceStudioRoute.Main,
    val activeTab: VoiceStudioTab = VoiceStudioTab.STT,

    // STT state
    val sttProviders: List<SttProviderDescriptor> = emptyList(),
    val selectedSttProvider: SttProviderType = SttProviderType.SYSTEM,
    /** 空串表示自动/跟随系统语言 */
    val sttLanguageTag: String = "",
    val sttStatus: SpeechEngineStatus? = null,
    val isRecognizing: Boolean = false,
    /** 已请求结束录音, 正在等待最终结果 */
    val finishing: Boolean = false,
    /** 麦克风录音开始时刻(elapsedRealtime), 用于录音计时 */
    val recordingSince: Long? = null,
    val sttPartialText: String = "",
    val sttFinalText: String = "",
    /** 最近一次清空前的文本，支持一键撤销 */
    val clearedSttSnapshot: String? = null,
    val sttError: Int? = null,
    val fileStatus: SpeechEngineStatus? = null,
    val importing: Boolean = false,
    val importProgress: Int = 0,
    val supportsLocalModels: Boolean = false,

    // TTS state
    val ttsProviders: List<TTSProviderDescriptor> = emptyList(),
    val selectedTtsProvider: TTSProviderType = TTSProviderType.SYSTEM,
    val ttsStatus: SpeechEngineStatus? = null,
    val ttsVoices: List<SpeechVoiceOption> = emptyList(),
    val selectedVoiceId: String = "",
    val speed: Double = 1.0,
    val isSynthesizing: Boolean = false,
    val draft: String = "",
    val proxy: Boolean = false,
    val audioSize: Long = 0,
    val synthesizedAudioPath: String? = null,
    val ttsError: Int? = null,
) {
    val liveMicActive: Boolean get() = isRecognizing && !importing
}
