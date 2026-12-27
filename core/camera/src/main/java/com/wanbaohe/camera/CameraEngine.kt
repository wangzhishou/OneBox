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

package com.wanbaohe.camera

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.camera2.CameraCharacteristics
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.SessionConfig
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.concurrent.Executor

internal class CameraEngine(context: Context) {

    private val appContext = context.applicationContext
    private val executor: Executor = ContextCompat.getMainExecutor(appContext)

    private val previewUseCase = Preview.Builder().build()
    private val imageCapture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        .setFlashMode(ImageCapture.FLASH_MODE_OFF)
        .build()
    private val sessionConfig = SessionConfig.Builder(previewUseCase, imageCapture)
        .setAutoRotationEnabled(false)
        .build()

    val controller = LifecycleCameraController(appContext).apply {
        isPinchToZoomEnabled = true
        isTapToFocusEnabled = true
        isAutoRotationEnabled = false
        setSessionConfig(sessionConfig, CameraSelector.DEFAULT_BACK_CAMERA)
    }

    var zoomRatio: Float by mutableFloatStateOf(1f)
        private set

    private var zoomObserverLifecycle: LifecycleOwner? = null
    private val zoomObserver = Observer<androidx.camera.core.ZoomState> { state ->
        zoomRatio = state?.zoomRatio ?: 1f
    }

    fun bind(lifecycleOwner: LifecycleOwner) {
        controller.bindToLifecycle(lifecycleOwner)
        if (zoomObserverLifecycle !== lifecycleOwner) {
            zoomObserverLifecycle?.let { controller.zoomState.removeObserver(zoomObserver) }
            controller.zoomState.observe(lifecycleOwner, zoomObserver)
            zoomObserverLifecycle = lifecycleOwner
        }
    }

    fun unbind() {
        controller.unbind()
    }

    fun dispose() {
        zoomObserverLifecycle?.let { controller.zoomState.removeObserver(zoomObserver) }
        zoomObserverLifecycle = null
        runCatching { controller.unbind() }
    }

    /**
     * 预览画面方向由 PreviewView 自身变换矩阵负责（Preview.targetRotation 保持默认，避免双重旋转）；
     * 拍照 JPEG 的 targetRotation 与 ViewPort 同源使用 display rotation，
     * 保证「屏幕方向锁定」或旋转切换窗口期内导出像素方向与取景框严格一致。
     */
    fun syncTargetRotation(rotation: Int) {
        if (rotation == Surface.ROTATION_0 || rotation == Surface.ROTATION_90 ||
            rotation == Surface.ROTATION_180 || rotation == Surface.ROTATION_270
        ) {
            imageCapture.targetRotation = rotation
        }
    }

    fun setFlashMode(mode: Int) {
        imageCapture.flashMode = mode
    }

    fun applyZoomRatio(ratio: Float) {
        runCatching { controller.setZoomRatio(ratio) }
    }

    fun resetZoom() = applyZoomRatio(1f)

    val hasCameraInfo: Boolean
        get() = runCatching { controller.cameraInfo != null }.getOrDefault(false)

    @OptIn(androidx.camera.camera2.interop.ExperimentalCamera2Interop::class)
    fun sensorAspectRatio(isLandscape: Boolean): Float {
        val info = runCatching { controller.cameraInfo }.getOrNull() ?: return if (isLandscape) 4f / 3f else 3f / 4f
        val rect = runCatching {
            Camera2CameraInfo.from(info).getCameraCharacteristic(
                CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE,
            )
        }.getOrNull() ?: return if (isLandscape) 4f / 3f else 3f / 4f
        val shortEdge = minOf(rect.width(), rect.height()).toFloat().coerceAtLeast(1f)
        val longEdge = maxOf(rect.width(), rect.height()).toFloat()
        return if (isLandscape) longEdge / shortEdge else shortEdge / longEdge
    }

    fun selectCamera(useFrontCamera: Boolean): Boolean {
        val selector = if (useFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        if (!runCatching { controller.hasCamera(selector) }.getOrDefault(false)) return false
        runCatching { resetZoom() }
        return runCatching {
            controller.cameraSelector = selector
            true
        }.getOrDefault(false)
    }

    fun capture(
        target: File,
        useFrontCamera: Boolean,
        onSaved: () -> Unit,
        onError: (Throwable) -> Unit,
    ) {
        val metadata = ImageCapture.Metadata().apply {
            isReversedHorizontal = useFrontCamera
        }
        val outputOptions = ImageCapture.OutputFileOptions.Builder(target)
            .setMetadata(metadata)
            .build()
        try {
            controller.takePicture(
                outputOptions,
                executor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        onSaved()
                    }

                    override fun onError(exception: androidx.camera.core.ImageCaptureException) {
                        onError(exception)
                    }
                },
            )
        } catch (error: Throwable) {
            onError(error)
        }
    }
}

@Composable
internal fun CameraPreview(
    engine: CameraEngine,
    onError: (Throwable) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(engine, lifecycleOwner) {
        runCatching { engine.bind(lifecycleOwner) }.onFailure(onError)
        onDispose { engine.unbind() }
    }

    DisposableEffect(context, engine) {
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val handler = Handler(Looper.getMainLooper())
        fun currentRotation(): Int =
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0

        engine.syncTargetRotation(currentRotation())
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    engine.syncTargetRotation(currentRotation())
                }
            }
        }
        displayManager?.registerDisplayListener(listener, handler)
        onDispose { displayManager?.unregisterDisplayListener(listener) }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                controller = engine.controller
            }
        },
        update = { previewView ->
            previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
            previewView.display?.let { engine.syncTargetRotation(it.rotation) }
        },
    )
}
