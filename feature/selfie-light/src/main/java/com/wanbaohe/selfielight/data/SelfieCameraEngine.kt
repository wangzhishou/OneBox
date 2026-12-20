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

package com.wanbaohe.selfielight.data

import android.content.Context
import android.util.Log
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * 自拍补光灯轻量 CameraX 引擎：专注前置预览、点击对焦、双指缩放与镜像拍照。
 */
class SelfieCameraEngine @Inject constructor(
    @ApplicationContext context: Context,
    private val storageRegistry: AppStorageRegistry,
) {
    interface Listener {
        fun onCameraReady(usingFrontCamera: Boolean)
        fun onCameraError()
        fun onCaptureFileReady(tempFilePath: String)
        fun onCaptureError()
    }

    private val appContext = context.applicationContext
    private val mainExecutor: Executor = ContextCompat.getMainExecutor(appContext)
    private val providerFuture = ProcessCameraProvider.getInstance(appContext)

    private var provider: ProcessCameraProvider? = null
    private var lifecycleOwner: LifecycleOwner? = null
    private var previewView: PreviewView? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var usingFrontCamera: Boolean = true
    private var released = false

    var listener: Listener? = null

    init {
        providerFuture.addListener(
            {
                runCatching { providerFuture.get() }
                    .onSuccess { resolved ->
                        if (!released) {
                            provider = resolved
                            bindInternal()
                        }
                    }
                    .onFailure {
                        Log.e(TAG, "Failed to initialize ProcessCameraProvider", it)
                        listener?.onCameraError()
                    }
            },
            mainExecutor,
        )
    }

    fun bind(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        this.lifecycleOwner = lifecycleOwner
        this.previewView = previewView
        attachTouchInteractions(previewView)
        bindInternal()
    }

    fun unbind() {
        lifecycleOwner = null
        previewView = null
        camera = null
        imageCapture = null
        runCatching { provider?.unbindAll() }.onFailure { error ->
            Log.w(TAG, "Failed to unbind selfie camera", error)
        }
    }

    fun capturePhoto(mirrorEnabled: Boolean) {
        val capture = imageCapture ?: run {
            listener?.onCaptureError()
            return
        }
        val cacheDir = File(storageRegistry.dir(StorageDirectory.TMP), "selfie-light").apply {
            mkdirs()
        }
        val tempFile = File(cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val metadata = ImageCapture.Metadata().apply {
            isReversedHorizontal = usingFrontCamera && mirrorEnabled
        }
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile)
            .setMetadata(metadata)
            .build()

        capture.takePicture(
            outputOptions,
            mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    listener?.onCaptureFileReady(tempFile.absolutePath)
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Selfie capture failed", exception)
                    tempFile.delete()
                    listener?.onCaptureError()
                }
            },
        )
    }

    fun release() {
        released = true
        listener = null
        unbind()
    }

    private fun bindInternal() {
        val activeProvider = provider ?: return
        val owner = lifecycleOwner ?: return
        val view = previewView ?: return

        val selector = when {
            runCatching { activeProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false) -> {
                usingFrontCamera = true
                CameraSelector.DEFAULT_FRONT_CAMERA
            }
            runCatching { activeProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false) -> {
                usingFrontCamera = false
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            else -> {
                listener?.onCameraError()
                return
            }
        }

        val preview = Preview.Builder().build().apply {
            surfaceProvider = view.surfaceProvider
        }
        val capture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setFlashMode(ImageCapture.FLASH_MODE_OFF)
            .build()

        runCatching {
            activeProvider.unbindAll()
            camera = activeProvider.bindToLifecycle(owner, selector, preview, capture)
            imageCapture = capture
            listener?.onCameraReady(usingFrontCamera)
        }.onFailure { error ->
            Log.e(TAG, "Failed to bind selfie camera", error)
            listener?.onCameraError()
        }
    }

    private fun attachTouchInteractions(view: PreviewView) {
        val scaleDetector = ScaleGestureDetector(
            view.context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val activeCamera = camera ?: return false
                    val zoomState = activeCamera.cameraInfo.zoomState.value ?: return false
                    val target = (zoomState.zoomRatio * detector.scaleFactor).coerceIn(
                        zoomState.minZoomRatio,
                        zoomState.maxZoomRatio,
                    )
                    activeCamera.cameraControl.setZoomRatio(target)
                    return true
                }
            },
        )

        view.setOnTouchListener { targetView, event ->
            scaleDetector.onTouchEvent(event)
            if (event.action == MotionEvent.ACTION_UP && !scaleDetector.isInProgress) {
                val activeCamera = camera
                if (activeCamera != null) {
                    val point = view.meteringPointFactory.createPoint(event.x, event.y)
                    val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                        .build()
                    activeCamera.cameraControl.startFocusAndMetering(action)
                }
                targetView.performClick()
            }
            true
        }
    }

    private companion object {
        const val TAG = "SelfieCameraEngine"
    }
}
