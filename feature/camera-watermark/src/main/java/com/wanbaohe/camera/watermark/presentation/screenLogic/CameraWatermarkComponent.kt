/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.camera.watermark.presentation.screenLogic

import com.wanbaohe.camera.watermark.data.WatermarkOverlayState
import android.location.Location
import androidx.camera.view.PreviewView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.LifecycleOwner
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.camera.watermark.R
import com.wanbaohe.camera.watermark.data.CameraXEngine
import com.wanbaohe.camera.watermark.domain.CameraCaptureMode
import com.wanbaohe.camera.watermark.domain.CameraFlashMode
import com.wanbaohe.camera.watermark.domain.CameraGrid
import com.wanbaohe.camera.watermark.domain.CameraLens
import com.wanbaohe.camera.watermark.domain.CameraRatio
import com.wanbaohe.camera.watermark.domain.CameraTimer
import com.wanbaohe.camera.watermark.domain.CameraWatermarkMetadata
import com.wanbaohe.camera.watermark.domain.CameraWatermarkPreferences
import com.wanbaohe.camera.watermark.domain.CameraWatermarkSavedState
import com.wanbaohe.camera.watermark.domain.CameraWatermarkStyle
import com.wanbaohe.camera.watermark.domain.CreativeCameraSettings
import com.wanbaohe.camera.watermark.domain.CreativeCameraUiState
import com.wanbaohe.camera.watermark.domain.CreativeFilter
import com.wanbaohe.camera.watermark.domain.CreativeScene
import com.wanbaohe.camera.watermark.domain.GalleryLauncher
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.core.weather.domain.repository.CurrentLocationProvider
import com.wanbaohe.core.weather.domain.repository.WeatherRepository
import com.wanbaohe.watermark.template.domain.WatermarkHandoffConfig
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CameraWatermarkComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialPresetId: String?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    val cameraEngine: CameraXEngine,
    private val currentLocationProvider: CurrentLocationProvider,
    private val weatherRepository: WeatherRepository,
    private val preferences: CameraWatermarkPreferences,
    private val galleryLauncher: GalleryLauncher,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext), CameraXEngine.Listener {
    private val _state = mutableStateOf(CreativeCameraUiState())
    val state: CreativeCameraUiState by _state
    private var shutterJob: Job? = null
    private var locationJob: Job? = null
    private var persistJob: Job? = null
    private var preferencesLoaded = false

    init {
        cameraEngine.listener = this
        componentScope.launch {
            val saved = withContext(ioDispatcher) { preferences.load() }
            val routedStyle = CameraWatermarkStyle.fromPresetId(initialPresetId)
            val effectiveSettings = if (routedStyle != null) {
                saved.settings.copy(watermarkStyle = routedStyle, mode = CameraCaptureMode.PHOTO)
            } else {
                saved.settings
            }
            _state.update {
                it.copy(
                    settings = effectiveSettings,
                    settingsLoaded = true,
                    afterCapturePreset = initialPresetId?.takeIf {
                        routedStyle == CameraWatermarkStyle.NONE && it != routedStyle.toTemplatePresetId()
                    },
                    exposureIndex = saved.exposureIndex,
                    zoomRatio = saved.zoomRatio,
                    lastCaptureUri = saved.lastCaptureUri.takeIf(String::isNotBlank)?.let(android.net.Uri::parse),
                    settingsTabName = saved.settingsTabName,
                )
            }
            preferencesLoaded = true
            cameraEngine.updateSettings(effectiveSettings)
        }
        // 实时监听共享署名变更：从图片水印精修返回后，相机内署名自动同步，绝不回写旧值
        componentScope.launch {
            preferences.observeSignature().collect { latestSignature ->
                if (!preferencesLoaded) return@collect
                if (state.settings.signatureText != latestSignature) {
                    val updated = state.settings.copy(signatureText = latestSignature)
                    _state.update { it.copy(settings = updated) }
                    cameraEngine.updateSettings(updated)
                }
            }
        }
        componentContext.lifecycle.doOnDestroy {
            shutterJob?.cancel()
            locationJob?.cancel()
            cameraEngine.release()
        }
    }

    fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        _state.update { it.copy(isCameraReady = false) }
        cameraEngine.bind(lifecycleOwner, previewView, state.settings)
    }

    val previewOverlay = cameraEngine.previewOverlay

    fun drawPreview(
        canvas: android.graphics.Canvas,
        width: Float,
        height: Float,
        overlay: WatermarkOverlayState,
    ) {
        cameraEngine.drawPreview(canvas, width, height, overlay)
    }

    fun onStreamChanged(streaming: Boolean) {
        _state.update { it.copy(isCameraReady = streaming) }
    }

    fun unbindCamera() {
        cameraEngine.unbind()
        _state.update { it.copy(isCameraReady = false) }
    }

    fun updateSettings(transform: (CreativeCameraSettings) -> CreativeCameraSettings) {
        if (state.isCapturing || state.isRecording) return
        val updated = transform(state.settings)
        _state.update {
            it.copy(
                settings = updated,
                afterCapturePreset = it.afterCapturePreset.takeIf { _ ->
                    updated.watermarkStyle == it.settings.watermarkStyle
                },
                messageRes = null,
            )
        }
        cameraEngine.updateSettings(updated)
        persistState()
    }

    fun selectWatermark(style: CameraWatermarkStyle) {
        if (state.isCapturing || state.isRecording) return
        _state.update { it.copy(afterCapturePreset = null) }
        updateSettings { it.copy(watermarkStyle = style) }
    }

    fun updateSignature(signature: String) {
        val trimmed = signature.take(28)
        updateSettings { it.copy(signatureText = trimmed) }
        componentScope.launch {
            withContext(ioDispatcher) { preferences.saveSignature(trimmed) }
        }
    }

    fun selectSettingsTab(name: String) {
        _state.update { it.copy(settingsTabName = name) }
        persistState()
    }

    fun openGallery() {
        if (!galleryLauncher.open(state.lastCaptureUri)) {
            _state.update { it.copy(messageRes = R.string.camera_gallery_open_failed) }
        }
    }

    private fun persistState() {
        if (!preferencesLoaded) return
        val current = state
        val saved = CameraWatermarkSavedState(
            settings = current.settings,
            exposureIndex = current.exposureIndex,
            zoomRatio = current.zoomRatio,
            lastCaptureUri = current.lastCaptureUri?.toString().orEmpty(),
            settingsTabName = current.settingsTabName,
        )
        persistJob?.cancel()
        persistJob = componentScope.launch {
            delay(150)
            withContext(ioDispatcher) { preferences.save(saved) }
        }
    }

    fun selectMode(mode: CameraCaptureMode) {
        if (state.isRecording) return
        updateSettings { it.copy(mode = mode, torchEnabled = false, hdrEnabled = false) }
    }

    fun switchCamera() {
        if (!state.capabilities.hasFrontCamera || state.isRecording) return
        updateSettings {
            it.copy(
                lens = if (it.lens == CameraLens.BACK) CameraLens.FRONT else CameraLens.BACK,
                flashMode = CameraFlashMode.OFF,
                torchEnabled = false,
            )
        }
        _state.update { it.copy(zoomRatio = 1f, exposureIndex = 0) }
        persistState()
    }

    fun cycleFlashMode() {
        if (!state.capabilities.hasFlashUnit) return
        updateSettings {
            it.copy(
                flashMode = when (it.flashMode) {
                    CameraFlashMode.OFF -> CameraFlashMode.AUTO
                    CameraFlashMode.AUTO -> CameraFlashMode.ON
                    CameraFlashMode.ON -> CameraFlashMode.OFF
                },
            )
        }
    }

    fun cycleRatio() {
        val values = CameraRatio.entries
        updateSettings { it.copy(ratio = values[(values.indexOf(it.ratio) + 1) % values.size]) }
    }

    fun cycleTimer() {
        val values = CameraTimer.entries
        updateSettings { it.copy(timer = values[(values.indexOf(it.timer) + 1) % values.size]) }
    }

    fun cycleGrid() {
        val values = CameraGrid.entries
        updateSettings { it.copy(grid = values[(values.indexOf(it.grid) + 1) % values.size]) }
    }

    fun selectFilter(filter: CreativeFilter) {
        updateSettings { it.copy(filter = filter, scene = CreativeScene.AUTO) }
    }

    fun selectScene(scene: CreativeScene) {
        updateSettings { it.copy(scene = scene, filter = CreativeFilter.ORIGINAL) }
    }

    fun setExposureCompensation(index: Int) {
        val value = index.coerceIn(
            state.capabilities.minExposureIndex,
            state.capabilities.maxExposureIndex,
        )
        _state.update { it.copy(exposureIndex = value) }
        cameraEngine.setExposureCompensation(value)
        persistState()
    }

    fun setZoomRatio(ratio: Float) {
        _state.update { it.copy(zoomRatio = ratio) }
        cameraEngine.setZoomRatio(ratio)
        persistState()
    }

    fun toggleLocation(enabled: Boolean) {
        updateSettings { it.copy(locationEnabled = enabled) }
        when {
            enabled -> refreshLocation()
            else -> {
                locationJob?.cancel()
                cameraEngine.updateLocation(null)
                cameraEngine.updateWatermarkMetadata(CameraWatermarkMetadata())
            }
        }
    }

    fun refreshLocation() {
        locationJob?.cancel()
        locationJob = componentScope.launch {
            val snapshot = withContext(ioDispatcher) {
                runCatching { currentLocationProvider.currentLocation() }.getOrNull()
            }
            val location = snapshot?.let { value ->
                Location("OneBox").apply {
                    latitude = value.latitude
                    longitude = value.longitude
                    value.altitudeMeters?.let(::setAltitude)
                    accuracy = value.accuracyMeters ?: 0f
                    time = System.currentTimeMillis()
                }
            }
            cameraEngine.updateLocation(location)
            if (location == null) {
                if (state.settings.locationEnabled) {
                    _state.update { it.copy(messageRes = R.string.camera_location_failed) }
                }
                return@launch
            }
            val metadata = withContext(ioDispatcher) {
                val weather = if (state.settings.weatherEnabled) {
                    weatherRepository.getPlaceWeather(location.latitude, location.longitude)
                        .getOrNull()?.current
                } else {
                    null
                }
                val city = if (state.settings.locationEnabled) {
                    weatherRepository.getCityAtLocation(location.latitude, location.longitude).getOrNull()
                } else {
                    null
                }
                CameraWatermarkMetadata(
                    placeLabel = city?.let { place ->
                        listOf(place.adm1, place.adm2, place.name)
                            .filter(String::isNotBlank)
                            .distinct()
                            .joinToString(" · ")
                    }.orEmpty(),
                    weatherText = weather?.text.orEmpty(),
                    temperatureCelsius = weather?.temp.orEmpty(),
                    windDirection = weather?.windDir.orEmpty(),
                    windScale = weather?.windScale.orEmpty(),
                    humidity = weather?.humidity.orEmpty(),
                )
            }
            cameraEngine.updateWatermarkMetadata(metadata)
        }
    }

    fun onShutter(audioPermissionGranted: Boolean) {
        if (state.isRecording) {
            cameraEngine.stopRecording()
            return
        }
        if (state.countdownSeconds != null) {
            cancelCountdown()
            return
        }
        if (state.isCapturing || !state.isCameraReady || state.pendingPhoto != null) return
        val seconds = state.settings.timer.seconds
        if (seconds > 0) {
            shutterJob = componentScope.launch {
                for (second in seconds downTo 1) {
                    _state.update { it.copy(countdownSeconds = second) }
                    delay(1000L)
                }
                _state.update { it.copy(countdownSeconds = null) }
                performShutter(audioPermissionGranted)
            }
        } else {
            performShutter(audioPermissionGranted)
        }
    }

    private fun performShutter(audioPermissionGranted: Boolean) {
        if (!state.isCameraReady) return
        _state.update { it.copy(isCapturing = true) }
        when (state.settings.mode) {
            CameraCaptureMode.PHOTO -> {
                val current = state.settings
                val config = WatermarkHandoffConfig(
                    presetId = state.afterCapturePreset ?: current.watermarkStyle.toTemplatePresetId(),
                    darkClassicBand = current.darkClassicBand,
                    emblem = current.watermarkEmblem,
                    showTimestamp = current.timestampEnabled,
                    showLocation = current.locationEnabled,
                    showCameraParameters = current.cameraParametersEnabled,
                    signatureText = current.signatureText,
                )
                _state.update { it.copy(pendingConfig = config) }
                cameraEngine.capturePhoto(config)
            }
            CameraCaptureMode.VIDEO -> cameraEngine.startRecording(audioPermissionGranted)
        }
    }

    fun toggleRecordingPause() {
        if (!state.isRecording) return
        if (state.isRecordingPaused) cameraEngine.resumeRecording() else cameraEngine.pauseRecording()
    }

    fun toggleRecordingMute() {
        if (!state.isRecording || !state.settings.audioEnabled) return
        val muted = !state.isRecordingMuted
        cameraEngine.muteRecording(muted)
        _state.update { it.copy(isRecordingMuted = muted) }
    }

    fun updatePreviewInsets(topFraction: Float, bottomFraction: Float) {
        cameraEngine.updatePreviewInsets(topFraction, bottomFraction)
    }

    fun savePendingPhoto() {
        if (state.isSaving) return
        val photo = state.pendingPhoto ?: return
        val raw = state.pendingRawPhoto
        _state.update { it.copy(isSaving = true) }
        cameraEngine.savePhoto(photo, raw) { savedUri ->
            _state.update { current ->
                current.copy(
                    pendingPhoto = null,
                    pendingRawPhoto = null,
                    pendingConfig = null,
                    lastCaptureUri = savedUri,
                    isSaving = false,
                    messageRes = R.string.camera_photo_saved,
                )
            }
            persistState()
        }
    }

    /**
     * 无损接力至图片水印精修台：
     * 透传未压印原图（保留 CameraX 原始方向与完整 EXIF）+ 完整相机水印配置 + 临时文件清理所有权。
     */
    fun openPendingInWatermarking() {
        if (state.isSaving) return
        val config = state.pendingConfig ?: return
        val rawUri = state.pendingRawPhoto ?: state.pendingPhoto ?: return
        val previewUri = state.pendingPhoto
        if (previewUri != null && previewUri != rawUri) {
            cameraEngine.discardPhoto(previewUri)
        }
        _state.update { it.copy(pendingPhoto = null, pendingRawPhoto = null, pendingConfig = null) }
        onNavigate(Screen.Watermarking(listOf(rawUri), config.presetId, config.encode()))
    }

    fun retake() {
        if (state.isSaving) return
        state.pendingPhoto?.let { cameraEngine.discardPhoto(it, state.pendingRawPhoto) }
        _state.update { it.copy(pendingPhoto = null, pendingRawPhoto = null, pendingConfig = null, isSaving = false) }
    }

    fun cancelCountdown() {
        shutterJob?.cancel()
        shutterJob = null
        _state.update { it.copy(countdownSeconds = null) }
    }

    fun consumeMessage() {
        _state.update { it.copy(messageRes = null) }
    }

    fun handleBack(): Boolean = when {
        state.isRecording -> {
            cameraEngine.stopRecording()
            true
        }
        state.countdownSeconds != null -> {
            cancelCountdown()
            true
        }
        state.pendingPhoto != null -> {
            retake()
            true
        }
        else -> false
    }

    override fun onReady(capabilities: com.wanbaohe.camera.watermark.domain.CreativeCameraCapabilities) {
        _state.update { current ->
            val settings = current.settings
            val updatedSettings = settings.copy(
                filter = if (settings.filter in capabilities.supportedFilters) settings.filter else CreativeFilter.ORIGINAL,
                scene = if (settings.scene in capabilities.supportedScenes) settings.scene else CreativeScene.AUTO,
                whiteBalance = if (settings.whiteBalance in capabilities.supportedWhiteBalances) {
                    settings.whiteBalance
                } else {
                    com.wanbaohe.camera.watermark.domain.CameraWhiteBalance.AUTO
                },
                videoQuality = if (settings.videoQuality in capabilities.supportedVideoQualities) {
                    settings.videoQuality
                } else {
                    capabilities.supportedVideoQualities.first()
                },
                frameRate = if (settings.frameRate in capabilities.supportedFrameRates) {
                    settings.frameRate
                } else {
                    com.wanbaohe.camera.watermark.domain.CameraFrameRate.AUTO
                },
                videoStabilization = settings.videoStabilization && capabilities.supportsVideoStabilization,
            )
            current.copy(
                capabilities = capabilities,
                settings = updatedSettings,
                isCapturing = false,
                zoomRatio = current.zoomRatio.coerceIn(capabilities.minZoomRatio, capabilities.maxZoomRatio),
            )
        }
        cameraEngine.updateSettings(state.settings)
        cameraEngine.setExposureCompensation(state.exposureIndex)
        cameraEngine.setZoomRatio(state.zoomRatio)
    }

    override fun onZoomChanged(ratio: Float) {
        _state.update { it.copy(zoomRatio = ratio) }
        persistState()
    }

    override fun onTapToFocus(normalizedX: Float, normalizedY: Float) {
        _state.update {
            it.copy(
                focusPointNormalized = normalizedX to normalizedY,
                focusTriggerCount = it.focusTriggerCount + 1,
            )
        }
    }

    override fun onFailure(failure: CameraXEngine.Failure) {
        val message = when (failure) {
            CameraXEngine.Failure.INITIALIZATION -> R.string.camera_initialization_failed
            CameraXEngine.Failure.CAPTURE -> R.string.camera_capture_failed
            CameraXEngine.Failure.RECORDING -> R.string.camera_recording_failed
            CameraXEngine.Failure.EFFECT -> R.string.camera_effect_failed
            CameraXEngine.Failure.SAVE -> R.string.camera_save_failed
        }
        _state.update { current ->
            current.copy(
                messageRes = message,
                isCapturing = false,
                isSaving = false,
                isRecording = false,
                isRecordingPaused = false,
                countdownSeconds = null,
            )
        }
    }

    override fun onPhotoCaptured(previewUri: android.net.Uri, rawUri: android.net.Uri) {
        // 不把临时预览文件写入 lastCaptureUri，避免精修/重拍删除临时文件后相册入口悬空失效
        _state.update { current ->
            current.copy(
                pendingPhoto = previewUri,
                pendingRawPhoto = rawUri,
                isCapturing = false,
            )
        }
    }

    override fun onRecordingStarted() {
        _state.update { current ->
            current.copy(
                isCapturing = false,
                isRecording = true,
                isRecordingPaused = false,
                isRecordingMuted = false,
                recordingDurationMs = 0L,
            )
        }
    }

    override fun onRecordingPaused() {
        _state.update { it.copy(isRecordingPaused = true) }
    }

    override fun onRecordingResumed() {
        _state.update { it.copy(isRecordingPaused = false) }
    }

    override fun onRecordingProgress(durationMs: Long) {
        _state.update { it.copy(recordingDurationMs = durationMs) }
    }

    override fun onVideoSaved(uri: android.net.Uri) {
        _state.update { current ->
            current.copy(
                lastCaptureUri = uri,
                isCapturing = false,
                isRecording = false,
                isRecordingPaused = false,
                isRecordingMuted = false,
                recordingDurationMs = 0L,
                messageRes = R.string.camera_video_saved,
            )
        }
        persistState()
    }

    override fun onHistogram(values: List<Int>) {
        _state.update { it.copy(histogram = values) }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialPresetId: String?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): CameraWatermarkComponent
    }
}
