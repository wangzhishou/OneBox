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
import android.hardware.camera2.CameraCharacteristics
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.concurrent.Executor

internal class CameraEngine(context: Context) {

    private val executor: Executor = ContextCompat.getMainExecutor(context)

    val controller = LifecycleCameraController(context.applicationContext).apply {
        cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
        imageCaptureFlashMode = ImageCapture.FLASH_MODE_OFF
        isPinchToZoomEnabled = true
        isTapToFocusEnabled = true
        isAutoRotationEnabled = true
    }

    var zoomRatio: Float by mutableFloatStateOf(1f)
        private set

    private var zoomObserverLifecycle: LifecycleOwner? = null
    private val zoomObserver = androidx.lifecycle.Observer<androidx.camera.core.ZoomState> { state ->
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

    fun setFlashMode(mode: Int) {
        controller.imageCaptureFlashMode = mode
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
        controller.cameraSelector = selector
        return true
    }

    fun capture(
        target: File,
        useFrontCamera: Boolean,
        onSaved: () -> Unit,
        onError: (ImageCaptureException) -> Unit,
    ) {
        val metadata = ImageCapture.Metadata().apply {
            isReversedHorizontal = useFrontCamera
        }
        val outputOptions = ImageCapture.OutputFileOptions.Builder(target)
            .setMetadata(metadata)
            .build()
        controller.takePicture(
            outputOptions,
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    onSaved()
                }

                override fun onError(exception: ImageCaptureException) {
                    onError(exception)
                }
            },
        )
    }
}

@Composable
internal fun CameraPreview(
    engine: CameraEngine,
    onError: (Throwable) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(engine, lifecycleOwner) {
        runCatching { engine.bind(lifecycleOwner) }.onFailure(onError)
        onDispose { engine.unbind() }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            PreviewView(context).apply {
                implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                controller = engine.controller
            }
        },
        update = { previewView ->
            previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
        },
    )
}
