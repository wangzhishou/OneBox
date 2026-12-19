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
import com.wanbaohe.common.speech.SpeechAccess
import com.wanbaohe.common.speech.SttService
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
) {
    private val _rmsLevel = MutableStateFlow(0f)
    /** 高频录音音量独立流, 避免带动整页 Compose 重组 */
    val rmsLevel = _rmsLevel.asStateFlow()

    private var listening = false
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
            val mic = providers.filter { it.supportsLiveMic && statuses[it.providerType] != SpeechEngineStatus.UnsupportedChannel }
            // 不将系统录音静默切换到云端。
            val selected = state.value.selectedSttProvider.takeIf { t -> mic.any { it.providerType == t } }
                ?: SttProviderType.SYSTEM
            val file = providers.firstOrNull { it.supportsAudioFile }?.providerType
            state.update { it.copy(sttProviders = mic, selectedSttProvider = selected,
                sttStatus = statuses[selected], fileStatus = statuses[file]) }
            if (state.value.activeTab == VoiceStudioTab.STT) pending?.let(::importAudio)
        }
    }

    fun select(type: SttProviderType) {
        cancel()
        state.update { it.copy(selectedSttProvider = type, sttStatus = null, sttError = null) }
        refresh()
    }

    fun edit(text: String) {
        state.update { it.copy(sttFinalText = text, sttError = null) }
    }

    fun start() {
        val current = state.value
        if (current.activeTab != VoiceStudioTab.STT || current.sttStatus != SpeechEngineStatus.Ready) return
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
        val provider = service.getProviderDescriptors().first { it.supportsAudioFile }.providerType
        run(provider, uri)
    }

    private fun run(provider: SttProviderType, uri: Uri?) {
        if (state.value.isRecognizing) return
        val id = UUID.randomUUID().toString()
        active = provider to id
        _rmsLevel.value = 0f
        state.update { it.copy(isRecognizing = true, importing = uri != null, importProgress = 0,
            sttPartialText = "", sttError = null) }
        task = scope.launch {
            try {
                val proxy = service.isProxyRoute(provider)
                if (proxy && !SpeechAccess.authorize(1)) return@launch
                ensureActive()
                if (uri == null) {
                    collect(provider, id, SttInputSource.Microphone(), proxy)
                } else {
                    files.transcribe(uri, { percent ->
                        if (active?.second == id) state.update { it.copy(importProgress = percent) }
                    }) { file -> collect(provider, id, SttInputSource.AudioFile(file.path), proxy) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (active?.second == id) state.update {
                    it.copy(sttError = if (uri == null) R.string.attachment_process_failed else R.string.voice_studio_file_error)
                }
            } finally {
                if (active?.second == id) reset()
            }
        }
    }

    private suspend fun collect(provider: SttProviderType, id: String, input: SttInputSource, proxy: Boolean) {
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
                is SttEvent.Error -> state.update { it.copy(sttError = R.string.voice_studio_recognition_failed) }
                is SttEvent.Final -> {
                    if (event.text.isNotBlank()) {
                        if (proxy) SpeechAccess.charge(SpeechAccess.cost(event.text))
                        state.update { old -> old.copy(sttFinalText = merge(old.sttFinalText, event.text), sttPartialText = "") }
                    } else state.update { it.copy(sttError = R.string.voice_studio_recognition_failed) }
                }
            }
        }
    }

    fun finish() {
        val (provider, id) = active ?: return
        if (state.value.importing || !listening) cancel()
        else if (!state.value.finishing) {
            state.update { it.copy(finishing = true, recordingSince = null) }
            scope.launch { service.finish(provider, id) }
        }
    }

    /** 任务结束(成功/失败/取消)都把未定稿的已识别内容并入结果, 不随状态复位丢失 */
    private fun reset() {
        active = null
        listening = false
        _rmsLevel.value = 0f
        state.update { old ->
            old.copy(isRecognizing = false, importing = false, finishing = false, recordingSince = null,
                sttPartialText = "", sttFinalText = merge(old.sttFinalText, old.sttPartialText))
        }
    }

    private fun merge(old: String, new: String) = listOf(old, new).filter(String::isNotBlank).joinToString("\n")

    fun cancel() {
        checking?.cancel()
        val (provider, id) = active ?: return
        reset()
        task?.cancel()
        scope.launch { service.cancel(provider, id) }
    }
}
