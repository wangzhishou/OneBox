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

package com.wanbaohe.videotools.component

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.TextureView
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.interfaces.video.AudioExtractSpec
import com.wanbaohe.core.interfaces.video.AudioOutputFormat
import com.wanbaohe.core.interfaces.video.VideoCodecOption
import com.wanbaohe.core.interfaces.video.VideoCompressPreset
import com.wanbaohe.core.interfaces.video.VideoExportSpec
import com.wanbaohe.core.interfaces.video.VideoFrameRateCap
import com.wanbaohe.core.interfaces.video.VideoProcessingResult
import com.wanbaohe.core.interfaces.video.VideoProcessingService
import com.wanbaohe.core.interfaces.video.VideoResolutionCap
import com.wanbaohe.core.interfaces.video.VideoTaskState
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class VideoToolsComponent @AssistedInject constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUri: Uri?,
    @Assisted initialTab: String?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    @ApplicationContext private val context: Context,
    private val videoProcessingService: VideoProcessingService,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(
        VideoToolsUiState(
            activeTab = VideoToolsTab.fromKey(initialTab),
        )
    )
    val uiState: StateFlow<VideoToolsUiState> = _uiState.asStateFlow()

    private var player: ExoPlayer? = null
    private var attachedTextureView: TextureView? = null
    private var positionTickerJob: Job? = null
    private var exportJob: Job? = null
    private var lastExportTab: VideoToolsTab? = null
    private var inspectJob: Job? = null
    private var thumbnailJob: Job? = null

    init {
        initialUri?.let(::setVideoUri)
    }

    fun setVideoUri(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        inspectJob?.cancel()
        thumbnailJob?.cancel()
        _uiState.update {
            it.copy(
                inputUri = uri.toString(),
                isInspecting = true,
                inspectError = null,
                metadata = null,
                thumbnails = emptyList(),
                exportSpec = VideoExportSpec(),
                audioSpec = AudioExtractSpec(),
                deletedOriginal = false,
            )
        }
        preparePlayer(uri)

        inspectJob = componentScope.launch {
            val result = videoProcessingService.inspect(uri)
            result.onSuccess { meta ->
                _uiState.update { state ->
                    val clampedEnd = meta.durationMs.takeIf { it > 0L }
                    val updatedExport = state.exportSpec.copy(trimStartMs = 0L, trimEndMs = clampedEnd)
                    val updatedAudio = state.audioSpec.copy(trimStartMs = 0L, trimEndMs = clampedEnd)
                    state.copy(
                        metadata = meta,
                        isInspecting = false,
                        exportSpec = updatedExport,
                        audioSpec = updatedAudio,
                        videoEstimate = videoProcessingService.estimateOutput(meta, updatedExport),
                        audioEstimatedBytes = videoProcessingService.estimateAudioOutputSizeBytes(meta, updatedAudio),
                    )
                }
                loadThumbnails(uri)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isInspecting = false,
                        inspectError = err.message ?: "Failed to load video",
                    )
                }
            }
        }
    }

    private fun loadThumbnails(uri: Uri) {
        thumbnailJob = componentScope.launch {
            val thumbs = videoProcessingService.sampleThumbnails(uri = uri, count = 10, targetHeightPx = 96)
            _uiState.update { it.copy(thumbnails = thumbs) }
        }
    }

    private fun preparePlayer(uri: Uri) {
        val exo = player ?: ExoPlayer.Builder(context).build().also { created ->
            created.repeatMode = Player.REPEAT_MODE_ONE
            created.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _uiState.update { it.copy(isPlaying = isPlaying) }
                }
            })
            player = created
        }
        attachedTextureView?.let { exo.setVideoTextureView(it) }
        exo.setMediaItem(MediaItem.fromUri(uri))
        exo.volume = if (_uiState.value.previewMuted) 0f else 1f
        exo.prepare()
        exo.playWhenReady = false
        startPositionTicker()
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = componentScope.launch {
            while (isActive) {
                val exo = player
                if (exo != null) {
                    val pos = exo.currentPosition.coerceAtLeast(0L)
                    val state = _uiState.value
                    val startMs = state.exportSpec.trimStartMs
                    val endMs = state.exportSpec.trimEndMs ?: state.metadata?.durationMs ?: Long.MAX_VALUE
                    if (exo.isPlaying && pos >= endMs && endMs > startMs) {
                        exo.seekTo(startMs)
                    }
                    _uiState.update { it.copy(currentPositionMs = pos) }
                }
                delay(80L)
            }
        }
    }

    fun attachVideoTexture(view: TextureView) {
        attachedTextureView = view
        player?.setVideoTextureView(view)
    }

    fun detachVideoTexture(view: TextureView) {
        if (attachedTextureView === view) {
            player?.clearVideoTextureView(view)
            attachedTextureView = null
        }
    }

    fun togglePlayPause() {
        val exo = player ?: return
        val state = _uiState.value
        if (exo.isPlaying) {
            exo.pause()
        } else {
            val startMs = state.exportSpec.trimStartMs
            val endMs = state.exportSpec.trimEndMs ?: state.metadata?.durationMs ?: Long.MAX_VALUE
            if (exo.currentPosition < startMs || exo.currentPosition >= endMs) {
                exo.seekTo(startMs)
            }
            exo.play()
        }
    }

    fun pausePlayback() {
        player?.pause()
    }

    fun seekToMs(ms: Long) {
        val duration = _uiState.value.metadata?.durationMs ?: 0L
        val target = ms.coerceIn(0L, duration.coerceAtLeast(0L))
        player?.seekTo(target)
        _uiState.update { it.copy(currentPositionMs = target) }
    }

    fun togglePreviewMute() {
        val next = !_uiState.value.previewMuted
        player?.volume = if (next) 0f else 1f
        _uiState.update { it.copy(previewMuted = next) }
    }

    fun selectTab(tab: VideoToolsTab) {
        _uiState.update { state ->
            if (state.activeTab == tab) {
                state.copy(panelExpanded = !state.panelExpanded)
            } else {
                state.copy(activeTab = tab, panelExpanded = true)
            }
        }
    }

    fun collapsePanel() {
        _uiState.update { it.copy(panelExpanded = false) }
    }

    fun toggleAdvancedCompress() {
        _uiState.update { it.copy(showAdvancedCompress = !it.showAdvancedCompress) }
    }

    fun selectPreset(preset: VideoCompressPreset) {
        updateExportSpec { current ->
            when (preset) {
                VideoCompressPreset.CHAT_FAST -> current.copy(
                    preset = preset,
                    targetSizeMb = null,
                    resolutionCap = VideoResolutionCap.P720,
                    frameRateCap = VideoFrameRateCap.FPS_30,
                    codec = VideoCodecOption.H264,
                )

                VideoCompressPreset.HD_SAVER -> current.copy(
                    preset = preset,
                    targetSizeMb = null,
                    resolutionCap = VideoResolutionCap.P1080,
                    frameRateCap = VideoFrameRateCap.FPS_30,
                    codec = VideoCodecOption.H265,
                )

                VideoCompressPreset.TARGET_SIZE -> current.copy(
                    preset = preset,
                    targetSizeMb = current.targetSizeMb ?: 25.0,
                )

                VideoCompressPreset.CUSTOM -> current.copy(preset = preset)
            }
        }
    }

    fun setTargetSizeMb(mb: Double?) {
        updateExportSpec {
            it.copy(
                preset = VideoCompressPreset.TARGET_SIZE,
                targetSizeMb = mb?.coerceIn(1.0, 4096.0),
            )
        }
    }

    fun setResolutionCap(cap: VideoResolutionCap) {
        updateExportSpec {
            val nextPreset = if (it.preset == VideoCompressPreset.TARGET_SIZE) it.preset else VideoCompressPreset.CUSTOM
            it.copy(preset = nextPreset, resolutionCap = cap)
        }
    }

    fun setFrameRateCap(cap: VideoFrameRateCap) {
        updateExportSpec {
            val nextPreset = if (it.preset == VideoCompressPreset.TARGET_SIZE) it.preset else VideoCompressPreset.CUSTOM
            it.copy(preset = nextPreset, frameRateCap = cap)
        }
    }

    fun setCodec(codec: VideoCodecOption) {
        updateExportSpec {
            val nextPreset = if (it.preset == VideoCompressPreset.TARGET_SIZE) it.preset else VideoCompressPreset.CUSTOM
            it.copy(preset = nextPreset, codec = codec)
        }
    }

    fun setMuteAudio(mute: Boolean) {
        updateExportSpec { it.copy(muteAudio = mute) }
    }

    fun updateTrimRange(startMs: Long, endMs: Long) {
        val duration = _uiState.value.metadata?.durationMs ?: return
        val safeStart = startMs.coerceIn(0L, (duration - 200L).coerceAtLeast(0L))
        val safeEnd = endMs.coerceIn(safeStart + 200L, duration.coerceAtLeast(200L))
        _uiState.update { state ->
            val nextExport = state.exportSpec.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
            val nextAudio = state.audioSpec.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
            val meta = state.metadata
            state.copy(
                exportSpec = nextExport,
                audioSpec = nextAudio,
                videoEstimate = meta?.let { videoProcessingService.estimateOutput(it, nextExport) },
                audioEstimatedBytes = meta?.let { videoProcessingService.estimateAudioOutputSizeBytes(it, nextAudio) } ?: 0L,
            )
        }
    }

    fun nudgeTrimStart(deltaMs: Long) {
        val state = _uiState.value
        val duration = state.metadata?.durationMs ?: return
        val end = state.exportSpec.trimEndMs ?: duration
        updateTrimRange(state.exportSpec.trimStartMs + deltaMs, end)
    }

    fun nudgeTrimEnd(deltaMs: Long) {
        val state = _uiState.value
        val duration = state.metadata?.durationMs ?: return
        val end = state.exportSpec.trimEndMs ?: duration
        updateTrimRange(state.exportSpec.trimStartMs, end + deltaMs)
    }

    fun rotateBy(deltaDegrees: Int) {
        updateExportSpec {
            it.copy(rotationDegrees = ((it.rotationDegrees + deltaDegrees) % 360 + 360) % 360)
        }
    }

    fun toggleFlipHorizontal() {
        updateExportSpec { it.copy(flipHorizontal = !it.flipHorizontal) }
    }

    fun setAudioFormat(format: AudioOutputFormat) {
        updateAudioSpec { it.copy(format = format) }
    }

    fun setAudioBitrate(kbps: Int) {
        updateAudioSpec { it.copy(bitrateKbps = kbps) }
    }

    fun setAudioFade(fadeMs: Long) {
        updateAudioSpec { it.copy(fadeInMs = fadeMs, fadeOutMs = fadeMs) }
    }

    fun resetParams() {
        val meta = _uiState.value.metadata ?: return
        _uiState.update { state ->
            val defaultExport = VideoExportSpec(trimStartMs = 0L, trimEndMs = meta.durationMs)
            val defaultAudio = AudioExtractSpec(trimStartMs = 0L, trimEndMs = meta.durationMs)
            state.copy(
                exportSpec = defaultExport,
                audioSpec = defaultAudio,
                videoEstimate = videoProcessingService.estimateOutput(meta, defaultExport),
                audioEstimatedBytes = videoProcessingService.estimateAudioOutputSizeBytes(meta, defaultAudio),
            )
        }
    }

    fun startExport() {
        startExportForTab(_uiState.value.activeTab)
    }

    fun retryLastExport() {
        startExportForTab(lastExportTab ?: _uiState.value.activeTab)
    }

    private fun startExportForTab(targetTab: VideoToolsTab) {
        val state = _uiState.value
        val uriStr = state.inputUri ?: return
        val uri = uriStr.toUri()
        lastExportTab = targetTab
        player?.pause()
        exportJob?.cancel()
        _uiState.update {
            it.copy(
                showExportSheet = true,
                taskState = VideoTaskState.Preparing,
                deletedOriginal = false,
            )
        }
        exportJob = componentScope.launch {
            val flow = if (targetTab == VideoToolsTab.AUDIO) {
                videoProcessingService.extractAudio(
                    inputUri = uri,
                    spec = state.audioSpec,
                    actorType = "USER",
                    runInForegroundService = true,
                )
            } else {
                videoProcessingService.processVideo(
                    inputUri = uri,
                    spec = state.exportSpec,
                    actorType = "USER",
                    runInForegroundService = true,
                )
            }
            flow.collect { taskState ->
                _uiState.update { it.copy(taskState = taskState) }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(taskState = VideoTaskState.Cancelled, showExportSheet = false) }
    }

    fun dismissExportSheet() {
        if (!_uiState.value.isExporting) {
            _uiState.update { it.copy(showExportSheet = false) }
        }
    }

    fun showInfoDialog(show: Boolean) {
        _uiState.update { it.copy(showInfoDialog = show) }
    }

    fun showDeleteOriginalConfirm(show: Boolean) {
        _uiState.update { it.copy(showDeleteOriginalConfirm = show) }
    }

    fun markOriginalDeleted() {
        _uiState.update { it.copy(deletedOriginal = true, showDeleteOriginalConfirm = false) }
    }

    fun openResultInPlayer(result: VideoProcessingResult) {
        val uri = result.outputUri.toUri()
        _uiState.update { it.copy(showExportSheet = false) }
        if (result.isAudio) {
            onNavigate(Screen.AudioPlayer(uri = uri, mimeType = result.mimeType))
        } else {
            onNavigate(Screen.VideoPlayer(uri = uri, mimeType = result.mimeType))
        }
    }

    fun shareResult(result: VideoProcessingResult) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = result.mimeType
            putExtra(Intent.EXTRA_STREAM, result.outputUri.toUri())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, result.displayName).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun openFolder(result: VideoProcessingResult) {
        _uiState.update { it.copy(showExportSheet = false) }
        onNavigate(Screen.FileBrowser(initialUri = result.outputUri.toUri()))
    }

    private inline fun updateExportSpec(transform: (VideoExportSpec) -> VideoExportSpec) {
        _uiState.update { state ->
            val next = transform(state.exportSpec)
            val meta = state.metadata
            state.copy(
                exportSpec = next,
                videoEstimate = meta?.let { videoProcessingService.estimateOutput(it, next) },
            )
        }
    }

    private inline fun updateAudioSpec(transform: (AudioExtractSpec) -> AudioExtractSpec) {
        _uiState.update { state ->
            val next = transform(state.audioSpec)
            val meta = state.metadata
            state.copy(
                audioSpec = next,
                audioEstimatedBytes = meta?.let { videoProcessingService.estimateAudioOutputSizeBytes(it, next) } ?: 0L,
            )
        }
    }

    fun releasePlayer() {
        positionTickerJob?.cancel()
        exportJob?.cancel()
        player?.release()
        player = null
        attachedTextureView = null
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUri: Uri?,
            initialTab: String?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): VideoToolsComponent
    }
}
