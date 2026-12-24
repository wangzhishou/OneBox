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

import android.net.Uri
import com.shifenmiao.core.R
import com.shifenmiao.model.channel.FlavorType
import com.wanbaohe.common.speech.SpeechAccess
import com.wanbaohe.common.speech.SttService
import com.wanbaohe.core.video.AudioTooLongException
import com.wanbaohe.core.video.NoAudioTrackException
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SttEvent
import com.wanbaohe.model.speech.SttInputSource
import com.wanbaohe.model.speech.SttProviderType
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class StudioRecognition(
    private val scope: CoroutineScope,
    private val service: SttService,
    private val files: StudioFiles,
    private val state: MutableStateFlow<VoiceStudioUiState>,
    private var pending: Uri?,
    private val onPersistProvider: (SttProviderType) -> Unit = {},
    private val onPersistLanguage: (String) -> Unit = {},
    private val onSaveSttRecord: suspend (text: String, provider: SttProviderType, isFile: Boolean, languageTag: String) -> Unit = { _, _, _, _ -> },
    private val withKeepAlive: suspend (taskId: String, block: suspend () -> Unit) -> Unit = { _, block -> block() },
) {
    private val _rmsLevel = MutableStateFlow(0f)
    /** 高频录音音量独立流, 避免带动整页 Compose 重组 */
    val rmsLevel = _rmsLevel.asStateFlow()

    private var listening = false
    private var explicitSelection = false
    private var task: Job? = null
    private var checking: Job? = null
    @Volatile private var active: Pair<SttProviderType, String>? = null

    fun refresh() {
        checking?.cancel()
        checking = scope.launch {
            val providers = service.getProviderDescriptors()
            val statuses = withContext(Dispatchers.IO) {
                providers.associate { it.providerType to service.checkProviderStatus(it.providerType) }
            }
            val isOverseas = FlavorType.fromName().isOverseas
            val mic = providers
                .filter { it.supportsLiveMic && statuses[it.providerType] != SpeechEngineStatus.UnsupportedChannel }
                .sortedBy {
                    when (it.providerType) {
                        SttProviderType.SYSTEM -> if (isOverseas) 0 else 2
                        SttProviderType.LOCAL_MODEL -> 1
                        SttProviderType.CLOUD -> if (isOverseas) 2 else 0
                    }
                }
            val current = state.value.selectedSttProvider
            val inMic = mic.any { it.providerType == current }
            val defaultFallback = if (isOverseas) SttProviderType.SYSTEM else SttProviderType.CLOUD
            // 当前引擎不在本渠道列表（如切回国内渠道/云端关闭），或非手动切换且当前引擎不可用时，自动回落到已就绪引擎
            val selected = when {
                !inMic -> mic.firstOrNull { statuses[it.providerType] == SpeechEngineStatus.Ready }?.providerType
                    ?: mic.firstOrNull()?.providerType
                    ?: defaultFallback
                !explicitSelection && statuses[current] is SpeechEngineStatus.Unavailable ->
                    mic.firstOrNull { statuses[it.providerType] == SpeechEngineStatus.Ready }?.providerType
                        ?: current
                else -> current
            }
            val file = providers.firstOrNull { it.supportsAudioFile }?.providerType
            state.update { it.copy(sttProviders = mic, selectedSttProvider = selected,
                sttStatus = statuses[selected], fileStatus = statuses[file]) }
            if (state.value.activeTab == VoiceStudioTab.STT) pending?.let(::importAudio)
        }
    }

    fun select(type: SttProviderType) {
        explicitSelection = true
        cancel()
        state.update { it.copy(selectedSttProvider = type, sttStatus = null, sttError = null) }
        onPersistProvider(type)
        refresh()
    }

    fun selectLanguage(languageTag: String) {
        if (state.value.sttLanguageTag == languageTag) return
        state.update { it.copy(sttLanguageTag = languageTag) }
        onPersistLanguage(languageTag)
    }

    fun edit(text: String) {
        state.update {
            it.copy(
                sttFinalText = text,
                sttError = null,
                clearedSttSnapshot = if (text.isNotBlank()) null else it.clearedSttSnapshot,
            )
        }
    }

    fun clearWithUndo() {
        val current = state.value.sttFinalText
        if (current.isBlank()) return
        state.update { it.copy(sttFinalText = "", clearedSttSnapshot = current, sttError = null) }
    }

    fun undoClear() {
        val snapshot = state.value.clearedSttSnapshot ?: return
        state.update { it.copy(sttFinalText = snapshot, clearedSttSnapshot = null) }
    }

    fun start() {
        val current = state.value
        if (current.route != VoiceStudioRoute.Main || current.activeTab != VoiceStudioTab.STT ||
            current.sttStatus != SpeechEngineStatus.Ready
        ) return
        run(current.selectedSttProvider, null)
    }

    fun importAudio(uri: Uri) {
        pending = uri
        if (state.value.fileStatus != SpeechEngineStatus.Ready) {
            if (state.value.fileStatus == SpeechEngineStatus.UnsupportedChannel)
                state.update { it.copy(sttError = R.string.voice_studio_unavailable) }
            return
        }
        pending = null
        val provider = service.getProviderDescriptors().firstOrNull { it.supportsAudioFile }?.providerType ?: return
        run(provider, uri)
    }

    private fun run(provider: SttProviderType, uri: Uri?) {
        if (state.value.isRecognizing) return
        val id = UUID.randomUUID().toString()
        val languageTag = state.value.sttLanguageTag
        active = provider to id
        _rmsLevel.value = 0f
        state.update { it.copy(isRecognizing = true, importing = uri != null, importProgress = 0,
            sttPartialText = "", sttError = null) }
        task = scope.launch {
            var commitPartialOnExit = true
            try {
                val proxy = service.isProxyRoute(provider)
                if (proxy && !SpeechAccess.authorize(1)) {
                    commitPartialOnExit = false
                    return@launch
                }
                ensureActive()
                if (uri == null) {
                    val hadError = collect(provider, id, SttInputSource.Microphone(languageTag = languageTag), proxy)
                    if (hadError) commitPartialOnExit = false
                } else {
                    withKeepAlive("voice-studio.transcribe.$id") {
                        files.transcribe(uri, { percent ->
                            if (active?.second == id) state.update { it.copy(importProgress = percent) }
                        }) { file ->
                            val hadError = collect(
                                provider,
                                id,
                                SttInputSource.AudioFile(file.path, languageTag = languageTag),
                                proxy,
                            )
                            if (hadError) commitPartialOnExit = false
                        }
                    }
                }
            } catch (e: CancellationException) {
                commitPartialOnExit = false
                throw e
            } catch (e: Exception) {
                commitPartialOnExit = false
                if (active?.second == id) {
                    val errorRes = when (e) {
                        is AudioTooLongException -> R.string.voice_studio_error_too_long_audio
                        is FileTooLargeException -> R.string.voice_studio_error_file_too_large
                        is InsufficientStorageException -> R.string.voice_studio_error_no_space
                        is NoAudioTrackException -> R.string.voice_studio_error_no_audio_track
                        else -> if (uri == null) R.string.attachment_process_failed else R.string.voice_studio_file_error
                    }
                    state.update { it.copy(sttError = errorRes) }
                }
            } finally {
                if (active?.second == id) reset(commitPartial = commitPartialOnExit)
            }
        }
    }

    /** @return 是否收到过 Error 事件 */
    private suspend fun collect(
        provider: SttProviderType,
        id: String,
        input: SttInputSource,
        proxy: Boolean,
    ): Boolean {
        var hadError = false
        service.recognize(provider, id, input).collect { event ->
            if (active?.second != id) return@collect
            when (event) {
                SttEvent.Ready -> {
                    listening = true
                    if (input is SttInputSource.Microphone)
                        state.update { it.copy(recordingSince = android.os.SystemClock.elapsedRealtime()) }
                }
                is SttEvent.Rms -> _rmsLevel.value = event.level
                is SttEvent.Partial -> state.update { it.copy(sttPartialText = event.text) }
                is SttEvent.TimedOut -> {
                    hadError = true
                    state.update { old ->
                        old.copy(
                            sttFinalText = merge(old.sttFinalText, event.draft),
                            sttPartialText = "",
                            clearedSttSnapshot = old.clearedSttSnapshot.takeIf { event.draft.isBlank() },
                            sttError = R.string.ai_chat_error_title_timeout,
                        )
                    }
                }
                is SttEvent.Error -> {
                    hadError = true
                    state.update { it.copy(sttError = R.string.voice_studio_recognition_failed) }
                }
                is SttEvent.Final -> {
                    if (event.text.isNotBlank()) {
                        if (proxy) SpeechAccess.charge(SpeechAccess.cost(event.text))
                        state.update { old ->
                            old.copy(
                                sttFinalText = merge(old.sttFinalText, event.text),
                                sttPartialText = "",
                                clearedSttSnapshot = null,
                            )
                        }
                        val lang = when (input) {
                            is SttInputSource.Microphone -> input.languageTag
                            is SttInputSource.AudioFile -> input.languageTag
                        }
                        onSaveSttRecord(event.text, provider, input is SttInputSource.AudioFile, lang)
                    } else {
                        hadError = true
                        state.update { it.copy(sttError = R.string.voice_studio_no_speech) }
                    }
                }
            }
        }
        return hadError
    }

    fun finish() {
        val (provider, id) = active ?: return
        if (state.value.importing || !listening) cancel()
        else if (!state.value.finishing) {
            state.update { it.copy(finishing = true, recordingSince = null) }
            scope.launch { service.finish(provider, id) }
        }
    }

    /** 仅在正常结束且存在未定稿文本时合并，主动取消或异常报错时不污染正文 */
    private fun reset(commitPartial: Boolean) {
        active = null
        listening = false
        _rmsLevel.value = 0f
        state.update { old ->
            val merged = if (commitPartial) merge(old.sttFinalText, old.sttPartialText) else old.sttFinalText
            old.copy(
                isRecognizing = false,
                importing = false,
                finishing = false,
                recordingSince = null,
                sttPartialText = "",
                sttFinalText = merged,
            )
        }
    }

    private fun merge(old: String, new: String) = listOf(old, new).filter(String::isNotBlank).joinToString("\n")

    /** 仅取消实时麦克风录音（切 Tab 时保留后台音频文件转写不中断） */
    fun cancelLiveMicOnly() {
        if (!state.value.importing) cancel()
    }

    fun cancel() {
        checking?.cancel()
        val (provider, id) = active ?: return
        reset(commitPartial = false)
        task?.cancel()
        scope.launch { service.cancel(provider, id) }
    }
}
