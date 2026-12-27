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

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wanbaohe.core.crop.CropBitmapRenderer
import com.wanbaohe.core.crop.model.CropSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class CameraStage {
    CAPTURE,
    CONFIRM,
    EDIT,
}

@Composable
internal fun CameraCaptureFlow(
    request: CameraCaptureRequest,
    processor: PhotoFileProcessor,
    onCancel: () -> Unit,
    onComplete: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val engine = remember { CameraEngine(context) }
    val sound = remember { CameraSound(context) }

    var stage by rememberSaveable { mutableStateOf(CameraStage.CAPTURE) }
    var captureRatio by rememberSaveable { mutableStateOf(request.initialAspectRatio) }
    var captureCropRatioValue by rememberSaveable { mutableFloatStateOf(Float.NaN) }
    var isCustomCropped by rememberSaveable { mutableStateOf(false) }
    var originalUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var workingUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var useFrontCamera by rememberSaveable { mutableStateOf(false) }
    var flashMode by rememberSaveable { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var showGrid by rememberSaveable { mutableStateOf(true) }
    var isCapturing by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loadedPreviewUriString by remember { mutableStateOf<String?>(null) }
    var outputSize by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var captureFlashTick by remember { mutableIntStateOf(0) }
    var soundEnabled by remember { mutableStateOf(sound.enabled) }

    val workingUri = workingUriString?.let(Uri::parse)
    val exportCropRatio: Float? = when {
        isCustomCropped -> null
        captureCropRatioValue.isNaN() -> null
        else -> captureCropRatioValue
    }
    val previewReady = previewBitmap != null &&
        workingUriString != null &&
        loadedPreviewUriString == workingUriString

    fun showError(messageRes: Int) {
        Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).show()
    }

    fun retake() {
        if (isProcessing || isImporting) return
        stage = CameraStage.CAPTURE
    }

    fun closeEditor() {
        if (isProcessing || isImporting) return
        stage = if (workingUriString != null && previewReady) CameraStage.CONFIRM else CameraStage.CAPTURE
    }

    fun confirmPhoto() {
        val source = workingUri ?: return
        if (isProcessing || isLoading || isImporting || !previewReady) return
        val ratioToExport = exportCropRatio
        scope.launch {
            try {
                isProcessing = true
                processor.export(source, request.outputUri, ratioToExport, request.jpegQuality)
                sound.play(CameraSoundCue.SUCCESS)
                onComplete(request.outputUri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                showError(R.string.camera_optics_image_failed)
            } finally {
                isProcessing = false
            }
        }
    }

    fun applyCropSpec(spec: CropSpec) {
        val sourceUri = workingUri ?: return
        if (isProcessing || isImporting || !previewReady) return
        scope.launch {
            try {
                isProcessing = true
                val fullBitmap = processor.loadPreviewBitmap(sourceUri, maxEdge = MAX_CROP_SOURCE_EDGE)
                val cropped = CropBitmapRenderer.apply(fullBitmap, spec)
                val savedFile = processor.saveBitmapToSession(cropped, request.jpegQuality)
                captureCropRatioValue = Float.NaN
                isCustomCropped = true
                workingUriString = Uri.fromFile(savedFile).toString()
                stage = CameraStage.CONFIRM
                sound.play(CameraSoundCue.TICK)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                showError(R.string.camera_optics_image_failed)
            } finally {
                isProcessing = false
            }
        }
    }

    fun capturePhoto(cropRatio: Float?) {
        if (isCapturing || isProcessing || isImporting) return
        isCapturing = true
        captureFlashTick++
        sound.play(CameraSoundCue.SHUTTER)
        haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        val target = processor.createCaptureFile()
        engine.capture(
            target = target,
            useFrontCamera = useFrontCamera,
            onSaved = {
                val oldOriginal = originalUriString?.let(Uri::parse)
                val oldWorking = workingUriString?.let(Uri::parse)
                processor.discard(oldOriginal, oldWorking)
                val capturedUri = Uri.fromFile(target).toString()
                originalUriString = capturedUri
                workingUriString = capturedUri
                captureCropRatioValue = cropRatio ?: Float.NaN
                isCustomCropped = false
                isCapturing = false
                stage = CameraStage.CONFIRM
            },
            onError = {
                target.delete()
                isCapturing = false
                showError(R.string.camera_optics_capture_failed)
            },
        )
    }

    fun importGalleryImage(uri: Uri) {
        if (isProcessing || isCapturing || isImporting) return
        scope.launch {
            try {
                isImporting = true
                val imported = withContext(Dispatchers.IO) {
                    val file = processor.importFromUri(uri, request.jpegQuality)
                    processor.discard(originalUriString?.let(Uri::parse), workingUriString?.let(Uri::parse))
                    file
                }
                val importedUri = Uri.fromFile(imported).toString()
                originalUriString = importedUri
                workingUriString = importedUri
                captureCropRatioValue = Float.NaN
                isCustomCropped = true
                stage = CameraStage.CONFIRM
                sound.play(CameraSoundCue.TICK)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                showError(R.string.camera_optics_image_failed)
            } finally {
                isImporting = false
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) importGalleryImage(uri)
    }

    fun launchGallery() {
        if (!request.galleryEnabled || isProcessing || isCapturing || isImporting) return
        sound.play(CameraSoundCue.TICK)
        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    LaunchedEffect(Unit) {
        processor.restoreSession(originalUriString?.let(Uri::parse), workingUri)
        if (useFrontCamera && !engine.selectCamera(true)) {
            useFrontCamera = false
        }
    }

    LaunchedEffect(flashMode) {
        engine.setFlashMode(flashMode)
    }

    LaunchedEffect(workingUriString) {
        val sourceString = workingUriString
        val source = sourceString?.let(Uri::parse)
        if (source == null) {
            previewBitmap = null
            loadedPreviewUriString = null
        } else {
            try {
                isLoading = true
                previewBitmap = processor.loadPreviewBitmap(source)
                loadedPreviewUriString = sourceString
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                previewBitmap = null
                loadedPreviewUriString = null
                showError(R.string.camera_optics_image_failed)
                if (stage != CameraStage.CAPTURE) stage = CameraStage.CAPTURE
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(workingUriString, exportCropRatio) {
        val source = workingUriString?.let(Uri::parse)
        outputSize = null
        if (source != null) {
            try {
                outputSize = processor.resolveExportSize(source, exportCropRatio)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                outputSize = null
            }
        }
    }

    val darkThemeSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val isDarkroomStage = stage == CameraStage.CAPTURE || stage == CameraStage.CONFIRM
    SideEffect {
        context.findActivity()?.window?.let { window ->
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            val darkIcons = if (isDarkroomStage) false else !darkThemeSurface
            controller.isAppearanceLightStatusBars = darkIcons
            controller.isAppearanceLightNavigationBars = darkIcons
        }
    }

    DisposableEffect(lifecycleOwner, sound, engine) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> sound.setActive(true)
                Lifecycle.Event.ON_STOP -> sound.setActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sound.release()
            engine.dispose()
        }
    }

    BackHandler {
        if (isProcessing || isImporting) return@BackHandler
        when (stage) {
            CameraStage.CAPTURE -> onCancel()
            CameraStage.CONFIRM -> retake()
            CameraStage.EDIT -> closeEditor()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when (stage) {
            CameraStage.CAPTURE -> CameraCaptureScreen(
                engine = engine,
                aspectRatio = captureRatio,
                flashMode = flashMode,
                showGrid = showGrid,
                soundEnabled = soundEnabled,
                isCapturing = isCapturing || isImporting,
                galleryEnabled = request.galleryEnabled,
                captureFlashTick = captureFlashTick,
                thumbnail = previewBitmap,
                onAspectRatioChange = { captureRatio = it },
                onFlashModeChange = { flashMode = it },
                onShowGridChange = { showGrid = it },
                onSoundTick = { sound.play(CameraSoundCue.TICK) },
                onSoundClick = {
                    val next = !soundEnabled
                    soundEnabled = next
                    sound.setEnabled(next)
                    if (next) sound.play(CameraSoundCue.TICK)
                },
                onSwitchCamera = {
                    val targetFront = !useFrontCamera
                    if (engine.selectCamera(targetFront)) {
                        useFrontCamera = targetFront
                        sound.play(CameraSoundCue.LENS)
                    } else {
                        showError(R.string.camera_optics_other_unavailable)
                    }
                },
                onCapture = { cropRatio -> capturePhoto(cropRatio) },
                onPickGallery = { launchGallery() },
                onThumbnailClick = {
                    if (previewReady && !isCapturing && !isImporting) {
                        stage = CameraStage.CONFIRM
                    }
                },
                onBack = onCancel,
                onError = { showError(R.string.camera_optics_unavailable) },
            )

            CameraStage.CONFIRM -> {
                val photo = previewBitmap
                if (previewReady && photo != null && workingUri != null) {
                    PhotoConfirmScreen(
                        bitmap = photo,
                        previewCropRatio = exportCropRatio,
                        ratioLabelRes = if (exportCropRatio != null) captureRatio.selectorLabelRes else null,
                        outputSize = outputSize,
                        editingEnabled = request.editingEnabled,
                        isProcessing = isProcessing || isLoading,
                        onRetake = ::retake,
                        onEdit = { if (!isProcessing && !isLoading) stage = CameraStage.EDIT },
                        onConfirm = ::confirmPhoto,
                    )
                }
            }

            CameraStage.EDIT -> {
                val photo = previewBitmap
                if (photo != null && previewReady) {
                    val editRatio = if (isCustomCropped || captureRatio == CameraAspectRatio.ORIGINAL || captureRatio == CameraAspectRatio.FULL_SCREEN) {
                        null
                    } else {
                        exportCropRatio
                    }
                    PhotoEditScreen(
                        bitmap = photo,
                        initialCropRatio = editRatio,
                        isProcessing = isProcessing,
                        onConfirmCrop = ::applyCropSpec,
                        onBack = ::closeEditor,
                    )
                }
            }
        }

        val showLoadingScrim = when (stage) {
            CameraStage.CAPTURE -> false
            CameraStage.CONFIRM, CameraStage.EDIT -> isProcessing || !previewReady
        }
        if (showLoadingScrim) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB3000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private const val MAX_CROP_SOURCE_EDGE = 4096
