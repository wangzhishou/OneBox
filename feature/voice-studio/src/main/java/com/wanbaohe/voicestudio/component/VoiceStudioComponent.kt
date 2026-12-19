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

import android.content.Context
import android.net.Uri
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.core.R
import com.shifenmiao.model.tts.TTSAudioEntry
import com.shifenmiao.model.tts.TTSProviderType
import com.shifenmiao.tts.service.TTSService
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.common.speech.SpeechAccess
import com.wanbaohe.common.speech.SttService
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.model.speech.SpeechEngineStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VoiceStudioComponent @AssistedInject constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted("tab") initialTab: String?,
    @Assisted("text") initialText: String,
    @Assisted initialUri: Uri?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    @ApplicationContext private val context: Context,
    sttService: SttService,
    private val files: StudioFiles,
    val player: StudioPlayer,
    private val ttsService: TTSService,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val choices = ttsService.getProviderDescriptors().filter { it.isSelectable }
    private val prefs by lazy { context.getSharedPreferences("voice-studio", Context.MODE_PRIVATE) }
    private var saved = ttsService.getConfig()
    private val initialType = saved.providerType.takeIf { type ->
        saved.hasDirectConfig && choices.any { it.type == type }
    } ?: TTSProviderType.SYSTEM
    private val state = MutableStateFlow(
        VoiceStudioUiState(
            activeTab = if (initialUri != null) VoiceStudioTab.STT else VoiceStudioTab.fromKey(initialTab),
            draft = initialText,
            ttsProviders = choices,
            selectedTtsProvider = initialType,
            speed = if (initialType == TTSProviderType.MIMO) 1.0 else config(initialType).defaultSpeed.coerceIn(0.5, 2.0),
        )
    )
    val uiState = state.asStateFlow()
    val recognition = StudioRecognition(componentScope, sttService, files, state, initialUri)
    val history = ttsService.getAudiosByTag(TAG)
    private var synthesis: Job? = null
    private var refresh: Job? = null

    fun resume() {
        recognition.refresh()
        val latest = ttsService.getConfig()
        if (saved != latest) {
            saved = latest
            selectTtsProvider(latest.providerType.takeIf { type -> choices.any { it.type == type } }
                ?: TTSProviderType.SYSTEM, useDefaults = true)
        } else if (state.value.activeTab == VoiceStudioTab.TTS) refreshVoices()
    }

    fun selectTab(tab: VoiceStudioTab) {
        if (state.value.activeTab == tab) return
        release()
        state.update { it.copy(activeTab = tab) }
        if (tab == VoiceStudioTab.TTS) refreshVoices() else recognition.refresh()
    }

    fun openSettings() = onNavigate(Screen.TTSSettings)
    fun openModels() = onNavigate(Screen.LocalModelManagement)

    private fun config(type: TTSProviderType) =
        saved.takeIf { it.providerType == type } ?: ttsService.createDefaultConfig(type)

    fun selectTtsProvider(type: TTSProviderType, useDefaults: Boolean = false) {
        invalidate()
        val defaults = config(type)
        state.update {
            it.copy(
                selectedTtsProvider = type, ttsVoices = emptyList(), ttsStatus = null,
                selectedVoiceId = if (useDefaults) defaults.defaultVoice else "",
                speed = if (type == TTSProviderType.MIMO) 1.0 else defaults.defaultSpeed.coerceIn(0.5, 2.0),
            )
        }
        refreshVoices()
    }

    private fun refreshVoices() {
        state.value.synthesizedAudioPath?.let { player.prepareIfNeeded(componentScope, it, ::playbackFailed) }
        refresh?.cancel()
        val type = state.value.selectedTtsProvider
        val config = config(type)
        refresh = componentScope.launch {
            val status = ttsService.checkProviderStatus(config)
            val voices = if (status == SpeechEngineStatus.Ready) ttsService.listVoices(config) else emptyList()
            val last = withContext(Dispatchers.IO) { prefs.getString(type.name, null) }
            ensureActive()
            state.update { old ->
                val voice = listOf(old.selectedVoiceId, last, config.defaultVoice)
                    .firstOrNull { id -> voices.any { it.id == id } } ?: voices.firstOrNull()?.id ?: config.defaultVoice
                old.copy(ttsStatus = status, ttsVoices = voices, selectedVoiceId = voice,
                    proxy = ttsService.isProxyRoute(config))
            }
        }
    }

    fun updateDraft(text: String) {
        if (text == state.value.draft) return
        invalidate()
        state.update { it.copy(draft = text) }
    }

    fun selectVoice(id: String) {
        invalidate()
        val type = state.value.selectedTtsProvider
        state.update { it.copy(selectedVoiceId = id) }
        componentScope.launch(Dispatchers.IO) { prefs.edit().putString(type.name, id).apply() }
    }

    fun updateSpeed(value: Double) {
        invalidate()
        state.update { it.copy(speed = value.coerceIn(0.5, 2.0)) }
    }

    private fun invalidate() {
        synthesis?.cancel()
        player.release()
        state.update { it.copy(isSynthesizing = false, synthesizedAudioPath = null, ttsError = null) }
    }

    fun synthesize(preview: String? = null) {
        val current = state.value
        val text = preview ?: current.draft.trim()
        if (current.isSynthesizing || current.ttsStatus != SpeechEngineStatus.Ready || text.isBlank()) return
        if (current.selectedTtsProvider == TTSProviderType.SYSTEM &&
            text.length > android.speech.tts.TextToSpeech.getMaxSpeechInputLength()) {
            state.update { it.copy(ttsError = R.string.voice_studio_too_long) }
            return
        }
        val request = config(current.selectedTtsProvider).copy(
            defaultVoice = current.selectedVoiceId, defaultSpeed = current.speed,
        )
        invalidate()
        state.update { it.copy(isSynthesizing = true) }
        synthesis = componentScope.launch {
            try {
                val file = SpeechAccess.synthesize(ttsService, request, text, if (preview == null) TAG else "tts-test")
                ensureActive()
                if (file != null) showAudio(file, preview == null)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.update { it.copy(ttsError = R.string.created_by_ai_failed) }
            } finally {
                if (kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == true)
                    state.update { it.copy(isSynthesizing = false) }
            }
        }
    }

    private suspend fun showAudio(file: File, exportable: Boolean) {
        val size = withContext(Dispatchers.IO) { file.length() }
        if (size == 0L) return playbackFailed()
        if (exportable) state.update { it.copy(synthesizedAudioPath = file.path, audioSize = size) }
        player.play(componentScope, file.path, ::playbackFailed)
    }

    private fun playbackFailed() {
        state.update { it.copy(synthesizedAudioPath = null, ttsError = R.string.attachment_read_failed) }
    }

    fun togglePlayback() {
        val path = state.value.synthesizedAudioPath ?: return
        if (!player.toggle()) player.play(componentScope, path, ::playbackFailed)
    }

    fun restore(entry: TTSAudioEntry) {
        if (choices.none { it.type == entry.providerType }) {
            updateDraft(entry.text)
            return
        }
        selectTtsProvider(entry.providerType)
        state.update { it.copy(draft = entry.text, selectedVoiceId = entry.voice, speed = entry.speed) }
        synthesis = componentScope.launch { showAudio(File(entry.filePath), true) }
    }

    fun delete(entry: TTSAudioEntry) {
        if (state.value.synthesizedAudioPath == entry.filePath) invalidate()
        componentScope.launch(Dispatchers.IO) { ttsService.deleteAudio(entry.id) }
    }

    fun deliver(audio: Boolean, uri: Uri? = null) {
        val path = if (audio) state.value.synthesizedAudioPath ?: return else null
        val text = state.value.sttFinalText
        componentScope.launch {
            try {
                if (uri == null) files.share(path, text) else {
                    files.export(uri, path, text)
                    AppToastHost.showToast(R.string.save_success)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                AppToastHost.showToast(R.string.attachment_process_failed)
            }
        }
    }

    fun release() {
        recognition.cancel()
        player.release()
        refresh?.cancel()
        synthesis?.cancel()
        state.update { it.copy(isSynthesizing = false) }
    }

    private companion object { const val TAG = "voice-studio" }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            @Assisted("tab") initialTab: String?,
            @Assisted("text") initialText: String,
            initialUri: Uri?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): VoiceStudioComponent
    }
}
