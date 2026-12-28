/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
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

package com.wanbaohe.scanqrcode.presentation.camera

import androidx.camera.core.CameraSelector
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors

@Composable
fun rememberScanCameraController(): LifecycleCameraController {
    val context = LocalContext.current
    return remember(context.applicationContext) {
        LifecycleCameraController(context.applicationContext).apply {
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            isTapToFocusEnabled = true
            isPinchToZoomEnabled = true
            setEnabledUseCases(androidx.camera.view.CameraController.IMAGE_ANALYSIS)
            setImageAnalysisBackpressureStrategy(
                androidx.camera.core.ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
            )
        }
    }
}

@Composable
fun ScanCameraPreview(
    controller: LifecycleCameraController,
    isSeeking: Boolean,
    onBarcodeDecoded: (String) -> Unit,
    onCameraError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appContext = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnDecoded by rememberUpdatedState(onBarcodeDecoded)
    val currentOnError by rememberUpdatedState(onCameraError)

    val analysisExecutor = remember { Executors.newSingleThreadExecutor { runnable -> Thread(runnable, "ScanFrameAnalyzer") } }
    val analyzer = remember {
        BarcodeFrameAnalyzer { raw -> currentOnDecoded(raw) }
    }

    SideEffect {
        analyzer.isPaused = !isSeeking
    }

    DisposableEffect(controller, lifecycleOwner, analysisExecutor, analyzer) {
        val hasAnyCamera = appContext.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)
        if (!hasAnyCamera) {
            currentOnError()
        } else {
            runCatching {
                controller.setImageAnalysisAnalyzer(analysisExecutor, analyzer)
                controller.bindToLifecycle(lifecycleOwner)
            }.onFailure {
                currentOnError()
            }
        }

        onDispose {
            runCatching { controller.clearImageAnalysisAnalyzer() }
            runCatching { controller.enableTorch(false) }
            runCatching { controller.unbind() }
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            PreviewView(context).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                this.controller = controller
            }
        },
        update = { previewView ->
            if (previewView.controller != controller) {
                previewView.controller = controller
            }
        },
    )
}
