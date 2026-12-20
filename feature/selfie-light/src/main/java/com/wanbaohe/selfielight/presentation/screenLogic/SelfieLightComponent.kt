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

package com.wanbaohe.selfielight.presentation.screenLogic

import android.content.Context
import android.net.Uri
import androidx.camera.view.PreviewView
import androidx.core.net.toUri
import androidx.lifecycle.LifecycleOwner
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.selfielight.R
import com.wanbaohe.selfielight.data.SelfieCameraEngine
import com.wanbaohe.selfielight.domain.SelfieLightPreferences
import com.wanbaohe.selfielight.domain.SelfieLightPreset
import com.wanbaohe.selfielight.domain.SelfieLightSavedState
import com.wanbaohe.selfielight.domain.SelfieLightSettings
import com.wanbaohe.selfielight.domain.SelfieLightUiState
import com.wanbaohe.selfielight.domain.SelfiePhotoStorageService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 自拍补光灯 Component：管理灯光参数、参数记忆、倒计时拍照、相机生命周期与成片查看。
 */
class SelfieLightComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @ApplicationContext private val appContext: Context,
    private val cameraEngine: SelfieCameraEngine,
    private val preferences: SelfieLightPreferences,
    private val photoStorageService: SelfiePhotoStorageService,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext), SelfieCameraEngine.Listener {

    private val _uiState = MutableStateFlow(SelfieLightUiState())
    val uiState = _uiState.asStateFlow()

    private var countdownJob: Job? = null
    private var persistJob: Job? = null
    private var preferencesLoaded = false

    init {
        cameraEngine.listener = this
        componentScope.launch {
            val saved = withContext(ioDispatcher) { preferences.load() }
            val resolvedUri = saved.lastCaptureUri
                .takeIf(String::isNotBlank)
                ?.let { raw -> runCatching { raw.toUri() }.getOrNull() }
                ?.takeIf { uri -> withContext(ioDispatcher) { photoStorageService.isUriReadable(uri) } }

            _uiState.update { current ->
                current.copy(
                    settings = saved.settings,
                    lastCaptureUri = resolvedUri,
                )
            }
            preferencesLoaded = true
        }
        componentContext.lifecycle.doOnDestroy {
            countdownJob?.cancel()
            persistJob?.cancel()
            cameraEngine.release()
        }
    }

    fun updateCameraPermission(granted: Boolean) {
        _uiState.update { it.copy(hasCameraPermission = granted) }
        if (!granted) {
            unbindCamera()
        }
    }

    fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        _uiState.update { it.copy(isCameraReady = false) }
        cameraEngine.bind(lifecycleOwner, previewView)
    }

    fun unbindCamera() {
        cancelCountdown()
        cameraEngine.unbind()
        _uiState.update { it.copy(isCameraReady = false) }
    }

    fun setBrightness(brightness: Float) {
        val clamped = brightness.coerceIn(0.15f, 1f)
        updateSettings { it.copy(brightness = clamped) }
    }

    fun setHue(hue: Float) {
        val clamped = hue.coerceIn(0f, 360f)
        updateSettings { it.copy(hue = clamped) }
    }

    fun setSoftness(softness: Float) {
        val clamped = softness.coerceIn(0f, 1f)
        updateSettings { it.copy(softness = clamped) }
    }

    fun selectPreset(preset: SelfieLightPreset) {
        updateSettings {
            it.copy(
                hue = preset.hue,
                softness = preset.softness,
            )
        }
    }

    fun toggleControlsExpanded() {
        updateSettings { it.copy(controlsExpanded = !it.controlsExpanded) }
    }

    fun cycleTimer() {
        cancelCountdown()
        updateSettings { it.copy(timer = it.timer.next()) }
    }

    fun toggleMirror() {
        updateSettings { it.copy(mirrorEnabled = !it.mirrorEnabled) }
    }

    fun togglePureLightMode() {
        cancelCountdown()
        val nextPureLight = !_uiState.value.settings.pureLightMode
        updateSettings { it.copy(pureLightMode = nextPureLight) }
        if (nextPureLight) {
            unbindCamera()
        }
    }

    fun onShutterClick() {
        val current = _uiState.value
        if (current.countdownSeconds > 0) {
            cancelCountdown()
            return
        }
        if (current.isCapturing || !current.showCameraPreview || !current.isCameraReady) return

        val delaySeconds = current.settings.timer.seconds
        if (delaySeconds <= 0) {
            triggerCaptureNow()
            return
        }

        countdownJob?.cancel()
        countdownJob = componentScope.launch {
            for (remaining in delaySeconds downTo 1) {
                _uiState.update { it.copy(countdownSeconds = remaining) }
                delay(1000L)
            }
            _uiState.update { it.copy(countdownSeconds = 0) }
            triggerCaptureNow()
        }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        if (_uiState.value.countdownSeconds > 0) {
            _uiState.update { it.copy(countdownSeconds = 0) }
        }
    }

    fun openPhotoPreview() {
        if (_uiState.value.lastCaptureUri != null) {
            _uiState.update { it.copy(showPhotoPreview = true) }
        }
    }

    fun dismissPhotoPreview() {
        _uiState.update { it.copy(showPhotoPreview = false) }
    }

    fun shareLastPhoto() {
        val uri = _uiState.value.lastCaptureUri ?: return
        val title = appContext.getString(R.string.selfie_light_share)
        if (!photoStorageService.sharePhoto(uri, title)) {
            emitMessage(R.string.selfie_light_action_failed)
        }
    }

    fun openLastPhotoInGallery() {
        val uri = _uiState.value.lastCaptureUri ?: return
        if (!photoStorageService.openInGallery(uri)) {
            emitMessage(R.string.selfie_light_action_failed)
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(messageRes = null) }
    }

    // ── SelfieCameraEngine.Listener ────────────────────────────────────────

    override fun onCameraReady(usingFrontCamera: Boolean) {
        _uiState.update {
            it.copy(
                isCameraReady = true,
                hasFrontCamera = usingFrontCamera,
            )
        }
    }

    override fun onCameraError() {
        _uiState.update { it.copy(isCameraReady = false) }
        emitMessage(R.string.selfie_light_camera_unavailable)
    }

    override fun onCaptureFileReady(tempFilePath: String) {
        val screenName = appContext.getString(com.shifenmiao.core.R.string.selfie_light)
        val description = appContext.getString(R.string.selfie_light_activity_log_desc)
        componentScope.launch {
            val result = withContext(ioDispatcher) {
                photoStorageService.saveCapturedPhoto(
                    sourcePath = tempFilePath,
                    screenName = screenName,
                    description = description,
                )
            }
            result.onSuccess { saved ->
                _uiState.update {
                    it.copy(
                        isCapturing = false,
                        lastCaptureUri = saved.uri,
                    )
                }
                emitMessage(R.string.selfie_light_photo_saved)
                schedulePersist(immediate = true)
            }.onFailure {
                _uiState.update { it.copy(isCapturing = false) }
                emitMessage(R.string.selfie_light_save_failed)
            }
        }
    }

    override fun onCaptureError() {
        _uiState.update { it.copy(isCapturing = false) }
        emitMessage(R.string.selfie_light_capture_failed)
    }

    // ── 内部方法 ────────────────────────────────────────────────────────────

    private fun triggerCaptureNow() {
        val current = _uiState.value
        if (current.isCapturing || !current.isCameraReady) return
        _uiState.update {
            it.copy(
                isCapturing = true,
                captureFlashTick = it.captureFlashTick + 1,
            )
        }
        cameraEngine.capturePhoto(mirrorEnabled = current.settings.mirrorEnabled)
    }

    private fun updateSettings(transform: (SelfieLightSettings) -> SelfieLightSettings) {
        _uiState.update { it.copy(settings = transform(it.settings)) }
        schedulePersist(immediate = false)
    }

    private fun emitMessage(resId: Int) {
        _uiState.update {
            it.copy(
                messageRes = resId,
                messageId = it.messageId + 1L,
            )
        }
    }

    private fun schedulePersist(immediate: Boolean) {
        if (!preferencesLoaded) return
        persistJob?.cancel()
        persistJob = componentScope.launch {
            if (!immediate) delay(PERSIST_DEBOUNCE_MS)
            val snapshot = _uiState.value
            withContext(ioDispatcher) {
                preferences.save(
                    SelfieLightSavedState(
                        settings = snapshot.settings,
                        lastCaptureUri = snapshot.lastCaptureUri?.toString().orEmpty(),
                    ),
                )
            }
        }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
        ): SelfieLightComponent
    }

    private companion object {
        const val PERSIST_DEBOUNCE_MS = 250L
    }
}
