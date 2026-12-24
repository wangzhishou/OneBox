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
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.shifenmiao.base.longtask.LongTaskCenter
import com.shifenmiao.base.longtask.LongTaskKind
import com.shifenmiao.core.R
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.channel.OnDeviceAiCapabilities
import com.shifenmiao.model.tts.TTSConfig
import com.shifenmiao.model.tts.TTSProviderType
import com.shifenmiao.tts.service.TTSService
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.common.speech.SpeechAccess
import com.wanbaohe.common.speech.SttService
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.database.voicestudio.VoiceStudioRecordEntity
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SttProviderType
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
    private val historyStore: StudioHistoryStore,
    private val longTaskCenter: LongTaskCenter,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val choices = ttsService.getProviderDescriptors().filter { it.isSelectable }
    private val prefs by lazy { context.getSharedPreferences("voice-studio", Context.MODE_PRIVATE) }
    private var saved: TTSConfig? = null
    private val isOverseas = FlavorType.fromName().isOverseas
    private val defaultSttProvider = if (isOverseas) SttProviderType.SYSTEM else SttProviderType.CLOUD
    private val defaultTtsProvider = when {
        isOverseas && choices.any { it.type == TTSProviderType.SYSTEM } -> TTSProviderType.SYSTEM
        !isOverseas && choices.any { it.type == TTSProviderType.MIMO } -> TTSProviderType.MIMO
        else -> choices.firstOrNull()?.type ?: TTSProviderType.SYSTEM
    }
    private val state = MutableStateFlow(
        VoiceStudioUiState(
            activeTab = when {
                initialUri != null -> VoiceStudioTab.STT
                // 只带文字、未指定 Tab 的外部入口: 文字写入的是合成草稿, 直接进合成页
                initialTab.isNullOrBlank() && initialText.isNotBlank() -> VoiceStudioTab.TTS
                else -> VoiceStudioTab.fromKey(initialTab)
            },
            draft = initialText,
            selectedSttProvider = defaultSttProvider,
            ttsProviders = choices,
            selectedTtsProvider = defaultTtsProvider,
            speed = 1.0,
            supportsLocalModels = OnDeviceAiCapabilities.fromFlavor().isLocalAsrSupported,
        )
    )
    val uiState = state.asStateFlow()
    val recognition = StudioRecognition(
        scope = componentScope,
        service = sttService,
        files = files,
        state = state,
        pending = initialUri,
        onPersistProvider = { type ->
            componentScope.launch(Dispatchers.IO) {
                prefs.edit().putString(KEY_STT_PROVIDER, type.name).apply()
            }
        },
        onPersistLanguage = { tag ->
            componentScope.launch(Dispatchers.IO) {
                prefs.edit().putString(KEY_STT_LANGUAGE, tag).apply()
            }
        },
        onSaveSttRecord = { text, provider, isFile, lang ->
            historyStore.saveSttRecord(text, provider, isFile, lang)
        },
        withKeepAlive = { taskId, block ->
            longTaskCenter.withTask(
                id = taskId,
                kind = LongTaskKind.GENERIC,
                title = context.getString(R.string.voice_studio_fg_transcribing),
            ) {
                block()
            }
        },
    )
    val history = historyStore.observeAll()
    private var synthesis: Job? = null
    private var previewing = false
    private var playbackJob: Job? = null
    private var resumed = false
    private var playbackGeneration = 0L
    private var refresh: Job? = null
    private var restored = false

    init {
        restorePreferencesAndDrafts()
        componentContext.lifecycle.doOnDestroy { destroy() }
    }

    /** 在 IO 线程异步恢复用户引擎偏好、识别语种与上次草稿，避免构造期主线程磁盘读 */
    private fun restorePreferencesAndDrafts() = componentScope.launch {
        val loaded = withContext(Dispatchers.IO) {
            val config = ttsService.getConfig()
            val sttDraft = prefs.getString(KEY_STT_DRAFT, null).orEmpty()
            val ttsDraft = prefs.getString(KEY_TTS_DRAFT, null).orEmpty()
            val sttProvName = prefs.getString(KEY_STT_PROVIDER, null)
            val ttsProvName = prefs.getString(KEY_TTS_PROVIDER, null)
            val sttLang = prefs.getString(KEY_STT_LANGUAGE, null).orEmpty()
            LoadedPrefs(config, sttDraft, ttsDraft, sttProvName, ttsProvName, sttLang)
        }
        saved = loaded.config
        val sttProv = loaded.sttProviderName
            ?.let { runCatching { SttProviderType.valueOf(it) }.getOrNull() }
            ?: defaultSttProvider
        val persistedTts = loaded.ttsProviderName
            ?.let { runCatching { TTSProviderType.valueOf(it) }.getOrNull() }
            ?.takeIf { type -> choices.any { it.type == type } }
        val ttsProv = persistedTts ?: loaded.config.providerType.takeIf { type ->
            loaded.config.hasDirectConfig && choices.any { it.type == type }
        } ?: defaultTtsProvider
        val ttsDefaults = config(ttsProv)
        restored = true
        state.update { old ->
            old.copy(
                selectedSttProvider = sttProv,
                sttLanguageTag = loaded.sttLanguage,
                sttFinalText = old.sttFinalText.ifBlank { loaded.sttDraft },
                draft = old.draft.ifBlank { loaded.ttsDraft },
                selectedTtsProvider = ttsProv,
                speed = if (ttsProv == TTSProviderType.MIMO) 1.0 else ttsDefaults.defaultSpeed.coerceIn(0.5, 2.0),
            )
        }
        recognition.refresh()
        if (state.value.activeTab != VoiceStudioTab.STT) {
            refreshVoices()
        }
    }

    private fun saveDrafts() {
        val current = state.value
        componentScope.launch(Dispatchers.IO) {
            prefs.edit()
                .putString(KEY_STT_DRAFT, current.sttFinalText)
                .putString(KEY_TTS_DRAFT, current.draft)
                .apply()
        }
    }

    fun resume() {
        resumed = true
        if (!restored) return
        recognition.refresh()
        componentScope.launch {
            val latest = withContext(Dispatchers.IO) { ttsService.getConfig() }
            if (saved != latest) {
                saved = latest
                val nextType = latest.providerType.takeIf { type -> choices.any { it.type == type } }
                    ?: TTSProviderType.SYSTEM
                selectTtsProvider(nextType, useDefaults = true)
            } else if (state.value.activeTab != VoiceStudioTab.STT) {
                refreshVoices()
            }
        }
    }

    fun selectTab(tab: VoiceStudioTab) {
        if (state.value.activeTab == tab) return
        // 切 Tab 仅停实时录音与播放，不静默中断后台文件导入转写
        recognition.cancelLiveMicOnly()
        stopPlayback()
        state.update { it.copy(activeTab = tab) }
        when (tab) {
            VoiceStudioTab.STT -> recognition.refresh()
            VoiceStudioTab.TTS -> refreshVoices()
            VoiceStudioTab.SETTINGS -> {
                recognition.refresh()
                refreshVoices()
            }
        }
    }

    fun openHistory() {
        if (state.value.liveMicActive) return
        stopPlayback()
        val defaultFilter = when (state.value.activeTab) {
            VoiceStudioTab.STT -> HistoryFilter.STT
            VoiceStudioTab.TTS -> HistoryFilter.TTS
            VoiceStudioTab.SETTINGS -> HistoryFilter.ALL
        }
        state.update { it.copy(route = VoiceStudioRoute.History(defaultFilter)) }
    }

    fun closeHistory() {
        state.update { it.copy(route = VoiceStudioRoute.Main) }
    }

    fun openSettings() = onNavigate(Screen.TTSSettings)
    fun openModels() = onNavigate(Screen.LocalModelManagement)

    private fun config(type: TTSProviderType): TTSConfig {
        val currentSaved = saved
        return currentSaved?.takeIf { it.providerType == type } ?: ttsService.createDefaultConfig(type)
    }

    fun maxTtsChars(type: TTSProviderType = state.value.selectedTtsProvider): Int = when (type) {
        TTSProviderType.SYSTEM -> android.speech.tts.TextToSpeech.getMaxSpeechInputLength()
        TTSProviderType.OPENAI_COMPATIBLE -> OPENAI_MAX_CHARS
        TTSProviderType.MIMO -> MIMO_MAX_CHARS
    }

    fun selectTtsProvider(type: TTSProviderType, useDefaults: Boolean = false, preferredVoice: String? = null) {
        invalidate()
        val defaults = config(type)
        state.update {
            it.copy(
                selectedTtsProvider = type, ttsVoices = emptyList(), ttsStatus = null,
                selectedVoiceId = preferredVoice ?: if (useDefaults) defaults.defaultVoice else "",
                speed = if (type == TTSProviderType.MIMO) 1.0 else defaults.defaultSpeed.coerceIn(0.5, 2.0),
            )
        }
        componentScope.launch(Dispatchers.IO) {
            prefs.edit().putString(KEY_TTS_PROVIDER, type.name).apply()
        }
        refreshVoices(preferredVoice)
    }

    private fun refreshVoices(preferredVoice: String? = null) {
        if (canPlay()) {
            state.value.synthesizedAudioPath?.let { player.prepareIfNeeded(componentScope, it, ::playbackFailed) }
        }
        refresh?.cancel()
        val type = state.value.selectedTtsProvider
        val config = config(type)
        refresh = componentScope.launch {
            val status = ttsService.checkProviderStatus(config)
            val voices = if (status == SpeechEngineStatus.Ready) ttsService.listVoices(config) else emptyList()
            val last = withContext(Dispatchers.IO) { prefs.getString(type.name, null) }
            ensureActive()
            state.update { old ->
                if (old.selectedTtsProvider != type) return@update old
                val voice = listOfNotNull(preferredVoice, old.selectedVoiceId, last, config.defaultVoice)
                    .firstOrNull { id -> id.isNotBlank() && voices.any { it.id == id } }
                    ?: voices.firstOrNull()?.id
                    ?: config.defaultVoice
                old.copy(
                    ttsStatus = status,
                    ttsVoices = voices,
                    selectedVoiceId = voice,
                    proxy = ttsService.isProxyRoute(config),
                )
            }
        }
    }

    fun updateDraft(text: String) {
        if (text == state.value.draft) return
        invalidate()
        state.update { it.copy(draft = text) }
    }

    /** 识别结果送去合成: 已有不同草稿时追加到末尾, 不覆盖用户已写的内容 */
    fun sendToSynthesis(text: String) {
        val draft = state.value.draft
        updateDraft(if (draft.isBlank() || draft.contains(text)) draft.ifBlank { text } else "${draft.trimEnd()}\n$text")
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
        stopPlayback()
        state.update { it.copy(isSynthesizing = false, synthesizedAudioPath = null, ttsError = null) }
    }

    private fun canPlay(): Boolean = with(state.value) {
        resumed && route == VoiceStudioRoute.Main && activeTab == VoiceStudioTab.TTS && !liveMicActive
    }

    /** 离开时撤销本次自动播放，即使合成完成前再次回到 TTS 页也不恢复。正式作品继续归档。 */
    private fun stopPlayback() {
        playbackGeneration++
        if (previewing) {
            synthesis?.cancel()
            previewing = false
            state.update { it.copy(isSynthesizing = false) }
        }
        playbackJob?.cancel()
        player.release()
    }

    fun synthesize(preview: String? = null) {
        val current = state.value
        val text = preview ?: current.draft.trim()
        if (!canPlay() || current.isSynthesizing || current.ttsStatus != SpeechEngineStatus.Ready || text.isBlank()) return
        if (text.length > maxTtsChars(current.selectedTtsProvider)) {
            state.update { it.copy(ttsError = R.string.voice_studio_too_long) }
            return
        }
        val request = config(current.selectedTtsProvider).copy(
            defaultVoice = current.selectedVoiceId, defaultSpeed = current.speed,
        )
        // 试听不动正式作品: 只停掉当前播放, 保留上次合成结果的播放/保存/分享入口
        if (preview == null) invalidate() else stopPlayback()
        val generation = playbackGeneration
        previewing = preview != null
        state.update { it.copy(isSynthesizing = true, ttsError = null) }
        synthesis = componentScope.launch {
            try {
                val file = if (preview == null) {
                    longTaskCenter.withTask(
                        id = "voice-studio.synthesize",
                        kind = LongTaskKind.GENERIC,
                        title = context.getString(R.string.voice_studio_fg_synthesizing),
                    ) {
                        SpeechAccess.synthesize(ttsService, request, text, TAG)
                    }
                } else {
                    SpeechAccess.synthesize(ttsService, request, text, TTSService.PREVIEW_TAG)
                }
                ensureActive()
                if (file != null) {
                    val targetFile = if (preview == null) {
                        historyStore.saveTtsRecord(
                            text = text,
                            provider = current.selectedTtsProvider,
                            voiceId = current.selectedVoiceId,
                            speed = current.speed,
                            sourceFile = file,
                        )
                    } else {
                        file
                    }
                    ensureActive()
                    showAudio(targetFile, preview == null, generation)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.update { it.copy(ttsError = R.string.created_by_ai_failed) }
            } finally {
                if (kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == true) {
                    previewing = false
                    state.update { it.copy(isSynthesizing = false) }
                }
            }
        }
    }

    private suspend fun showAudio(file: File, exportable: Boolean, generation: Long) {
        val size = withContext(Dispatchers.IO) { if (file.isFile) file.length() else 0L }
        if (size == 0L) return if (exportable) playbackFailed() else previewFailed()
        if (exportable) state.update { it.copy(synthesizedAudioPath = file.path, audioSize = size) }
        if (generation != playbackGeneration || !canPlay()) return
        player.play(componentScope, file.path, if (exportable) ::playbackFailed else ::previewFailed)
    }

    private fun playbackFailed() {
        state.update { it.copy(synthesizedAudioPath = null, ttsError = R.string.attachment_read_failed) }
    }

    private fun previewFailed() {
        state.update { it.copy(ttsError = R.string.attachment_read_failed) }
    }

    fun togglePlayback() {
        if (!canPlay()) return
        val path = state.value.synthesizedAudioPath ?: return
        // 播放器里可能是试听音频, 此时切回正式作品
        if (player.path != path || !player.toggle()) player.play(componentScope, path, ::playbackFailed)
    }

    fun restore(record: VoiceStudioRecordEntity) {
        if (state.value.liveMicActive) return
        if (record.kind == VoiceStudioRecordEntity.KIND_STT) {
            state.update {
                it.copy(
                    route = VoiceStudioRoute.Main,
                    activeTab = VoiceStudioTab.STT,
                    sttFinalText = record.text,
                    clearedSttSnapshot = null,
                    sttError = null,
                )
            }
            return
        }
        val providerType = runCatching { TTSProviderType.valueOf(record.provider) }
            .getOrDefault(TTSProviderType.SYSTEM)
        if (choices.none { it.type == providerType }) {
            updateDraft(record.text)
            state.update { it.copy(route = VoiceStudioRoute.Main, activeTab = VoiceStudioTab.TTS) }
            return
        }
        selectTtsProvider(providerType, preferredVoice = record.voiceOrSource)
        val restoredSpeed = if (providerType == TTSProviderType.MIMO) 1.0 else record.speed.coerceIn(0.5, 2.0)
        state.update {
            it.copy(
                route = VoiceStudioRoute.Main,
                activeTab = VoiceStudioTab.TTS,
                draft = record.text,
                selectedVoiceId = record.voiceOrSource,
                speed = restoredSpeed,
            )
        }
        playbackJob?.cancel()
        val generation = playbackGeneration
        playbackJob = componentScope.launch {
            val file = File(record.audioPath)
            val exists = withContext(Dispatchers.IO) { record.audioPath.isNotBlank() && file.isFile && file.length() > 0L }
            if (exists) {
                showAudio(file, true, generation)
            } else {
                AppToastHost.showToast(R.string.voice_studio_cache_expired)
            }
        }
    }

    fun delete(record: VoiceStudioRecordEntity) {
        if (record.audioPath.isNotBlank() && state.value.synthesizedAudioPath == record.audioPath) {
            invalidate()
        }
        componentScope.launch { historyStore.delete(record) }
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

    /** 页面退后台/锁屏：停实时录音与播放并落盘草稿，保留长转写与合成在 dataSync 前台保活下继续运行 */
    fun pause() {
        resumed = false
        recognition.cancelLiveMicOnly()
        stopPlayback()
        saveDrafts()
    }

    /** 页面真正销毁时取消全部任务并释放资源 */
    private fun destroy() {
        resumed = false
        recognition.cancel()
        stopPlayback()
        refresh?.cancel()
        synthesis?.cancel()
        state.update { it.copy(isSynthesizing = false) }
        saveDrafts()
    }

    private data class LoadedPrefs(
        val config: TTSConfig,
        val sttDraft: String,
        val ttsDraft: String,
        val sttProviderName: String?,
        val ttsProviderName: String?,
        val sttLanguage: String,
    )

    private companion object {
        const val TAG = "voice-studio"
        const val KEY_STT_DRAFT = "draft_stt"
        const val KEY_TTS_DRAFT = "draft_tts"
        const val KEY_STT_PROVIDER = "selected_stt_provider"
        const val KEY_TTS_PROVIDER = "selected_tts_provider"
        const val KEY_STT_LANGUAGE = "selected_stt_language"
        const val OPENAI_MAX_CHARS = 4096
        const val MIMO_MAX_CHARS = 4000
    }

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
