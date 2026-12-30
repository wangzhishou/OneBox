/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.camera.watermark.presentation.screen

import com.wanbaohe.watermark.template.domain.WatermarkOpticalEmblem
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import com.wanbaohe.watermark.template.domain.BuiltinTemplateId
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.runtime.collectAsState
import com.wanbaohe.watermark.template.domain.WatermarkHandoffConfig
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.key
import androidx.core.view.WindowCompat
import androidx.lifecycle.Observer
import com.t8rin.imagetoolbox.core.resources.R as CoreResourcesR
import android.Manifest
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.shifenmiao.model.event.PermissionRequest
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraswitch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashAuto
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePause
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSunny
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.camera.watermark.R
import com.wanbaohe.camera.watermark.domain.CameraCaptureMode
import com.wanbaohe.camera.watermark.domain.CameraFlashMode
import com.wanbaohe.camera.watermark.domain.CameraGrid
import com.wanbaohe.camera.watermark.domain.CameraRatio
import com.wanbaohe.camera.watermark.domain.CameraWatermarkStyle
import com.wanbaohe.camera.watermark.domain.CameraWhiteBalance
import com.wanbaohe.camera.watermark.domain.CreativeCameraUiState
import com.wanbaohe.camera.watermark.domain.CreativeScene
import com.wanbaohe.camera.watermark.presentation.components.CameraSettingsSheet
import com.wanbaohe.camera.watermark.presentation.components.CameraSettingsTab
import com.wanbaohe.camera.watermark.presentation.screenLogic.CameraWatermarkComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.ContextUtils.requestPermissions
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.enhanced.EditorPreviewBlurScope
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.watermark.template.domain.WatermarkSampleBackdrop
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private val ObsidianStageColor = Color(0xFF0A0B0D)
private val SmokedGlassColor = Color(0xFF1A1C20)
private val SmokedGlassLightColor = Color(0xFF2B2E35)
private val OpticalAmber = Color(0xFFE8B86D)
private val OpticalCrimson = Color(0xFFE3262F)
private val OpticalIvory = Color(0xFFF7F5F0)

@Composable
fun CameraWatermarkScreen(
    component: CameraWatermarkComponent,
) {
    val context = LocalContext.current
    val activity = LocalComponentActivity.current
    val haptic = LocalHapticFeedback.current
    val state = component.state
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val selectedSettingsTab = CameraSettingsTab.entries.firstOrNull { it.name == state.settingsTabName }
        ?: CameraSettingsTab.WATERMARK
    var showLocationGuide by rememberSaveable { mutableStateOf(true) }
    var shutterFlashVisible by remember { mutableStateOf(false) }
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    var bottomDeckHeightPx by remember { mutableIntStateOf(0) }
    var hasCameraPermission by remember {
        mutableStateOf(context.hasPermission(Manifest.permission.CAMERA))
    }
    var hasAudioPermission by remember {
        mutableStateOf(context.hasPermission(Manifest.permission.RECORD_AUDIO))
    }
    var hasLocationPermission by remember {
        mutableStateOf(
            context.hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ||
                context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION),
        )
    }
    var requestLocationAfterPermission by rememberSaveable { mutableStateOf(false) }
    var requestRecordingAfterPermission by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        hasLocationPermission = context.hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ||
            context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        if (requestLocationAfterPermission && hasLocationPermission) {
            component.toggleLocation(true)
        }
        requestLocationAfterPermission = false
    }

    val requestCameraPermission: () -> Unit = {
        activity.requestPermissions(
            permissions = arrayOf(Manifest.permission.CAMERA),
            permissionRequest = PermissionRequest.CAMERA,
            onSuccess = { hasCameraPermission = true },
            onFailed = {
                hasCameraPermission = context.hasPermission(Manifest.permission.CAMERA)
            },
        )
    }
    LaunchedEffect(hasCameraPermission, hasLocationPermission, state.settingsLoaded) {
        if (hasCameraPermission && hasLocationPermission && state.settingsLoaded &&
            state.settings.locationEnabled
        ) component.refreshLocation()
    }
    LaunchedEffect(state.messageRes) {
        val message = state.messageRes ?: return@LaunchedEffect
        when (message) {
            R.string.camera_photo_saved, R.string.camera_video_saved -> AppToastHost.showToast(message)
            else -> AppToastHost.showFailureToast(message)
        }
        component.consumeMessage()
    }
    LaunchedEffect(state.isCapturing) {
        if (state.isCapturing && state.settings.mode == CameraCaptureMode.PHOTO) {
            shutterFlashVisible = true
            delay(95L)
            shutterFlashVisible = false
        }
    }
    val bars = remember(activity) { WindowCompat.getInsetsController(activity.window, activity.window.decorView) }
    DisposableEffect(bars, hasCameraPermission) {
        val previous = bars.isAppearanceLightStatusBars
        val listener = WindowInsetsControllerCompat.OnControllableInsetsChangedListener { controller, _ ->
            if (hasCameraPermission) controller.isAppearanceLightStatusBars = false
        }
        bars.addOnControllableInsetsChangedListener(listener)
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            bars.removeOnControllableInsetsChangedListener(listener)
            bars.isAppearanceLightStatusBars = previous
        }
    }
    SideEffect {
        if (hasCameraPermission && bars.isAppearanceLightStatusBars) bars.isAppearanceLightStatusBars = false
    }
    BackHandler {
        when {
            showSettings -> showSettings = false
            !component.handleBack() -> component.onGoBack()
        }
    }

    EditorPreviewBlurScope {
        if (!hasCameraPermission) {
            CameraPermissionContent(
                onBack = component.onGoBack,
                onRequest = requestCameraPermission,
            )
            return@EditorPreviewBlurScope
        }
        state.pendingPhoto?.let { photo ->
            CapturedPhotoContent(
                uri = photo,
                isSaving = state.isSaving,
                originalOnly = state.afterCapturePreset != null && state.pendingRawPhoto == photo,
                onRetake = component::retake,
                onEditInStudio = component::openPendingInWatermarking,
                onSave = component::savePendingPhoto,
            )
            return@EditorPreviewBlurScope
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianStageColor),
        ) {
            val isLandscapeWide = maxWidth > maxHeight && maxWidth >= 600.dp
            val containerHeightPx = with(LocalDensity.current) { maxHeight.toPx().coerceAtLeast(1f) }
            LaunchedEffect(state.settings.ratio, state.settings.watermarkStyle, topBarHeightPx, bottomDeckHeightPx, containerHeightPx, isLandscapeWide) {
                if (state.settings.ratio == CameraRatio.FULL && !isLandscapeWide &&
                    state.settings.watermarkStyle != CameraWatermarkStyle.LEICA
                ) {
                    val topFrac = (topBarHeightPx / containerHeightPx).coerceIn(0.06f, 0.20f)
                    val bottomFrac = (bottomDeckHeightPx / containerHeightPx).coerceIn(0.08f, 0.45f)
                    component.updatePreviewInsets(topFrac, bottomFrac)
                } else {
                    component.updatePreviewInsets(0.03f, 0f)
                }
            }

            CameraPreviewArea(
                state = state,
                topInsetPx = topBarHeightPx,
                bottomInsetPx = bottomDeckHeightPx,
                component = component,
                sideDeck = isLandscapeWide,
                onExposureChange = component::setExposureCompensation,
                modifier = if (isLandscapeWide) {
                    Modifier
                        .fillMaxSize()
                        .padding(end = 124.dp)
                        .align(Alignment.CenterStart)
                } else {
                    Modifier.fillMaxSize()
                },
            )

            // 90ms 光学快门幕帘微闪反馈
            AnimatedVisibility(
                visible = shutterFlashVisible,
                enter = fadeIn(tween(30)),
                exit = fadeOut(tween(90)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f)))
            }

            CameraTopControls(
                state = state,
                onBack = { if (!component.handleBack()) component.onGoBack() },
                onCycleRatio = component::cycleRatio,
                onFlash = component::cycleFlashMode,
                onTorch = { enabled -> component.updateSettings { it.copy(torchEnabled = enabled) } },
                onSettings = {
                    showLocationGuide = false
                    showSettings = true
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(end = if (isLandscapeWide) 124.dp else 0.dp)
                    .onSizeChanged { topBarHeightPx = it.height },
            )

            val triggerShutter: () -> Unit = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (state.settings.mode == CameraCaptureMode.VIDEO &&
                    state.settings.audioEnabled && !hasAudioPermission && !state.isRecording
                ) {
                    requestRecordingAfterPermission = true
                    activity.requestPermissions(
                        permissions = arrayOf(Manifest.permission.RECORD_AUDIO),
                        permissionRequest = PermissionRequest.MICROPHONE,
                        onSuccess = {
                            hasAudioPermission = true
                            if (requestRecordingAfterPermission && hasCameraPermission) {
                                component.onShutter(true)
                            }
                            requestRecordingAfterPermission = false
                        },
                        onFailed = {
                            hasAudioPermission = context.hasPermission(Manifest.permission.RECORD_AUDIO)
                            requestRecordingAfterPermission = false
                        },
                    )
                } else {
                    component.onShutter(hasAudioPermission)
                }
            }

            val handleQuickAction: (CameraQuickAction) -> Unit = { action ->
                when (action) {
                    CameraQuickAction.TOGGLE_MODE -> component.selectMode(
                        if (state.settings.mode == CameraCaptureMode.PHOTO) {
                            CameraCaptureMode.VIDEO
                        } else {
                            CameraCaptureMode.PHOTO
                        },
                    )
                    CameraQuickAction.CYCLE_RATIO -> component.cycleRatio()
                    CameraQuickAction.CYCLE_TIMER -> component.cycleTimer()
                    CameraQuickAction.CYCLE_GRID -> component.cycleGrid()
                    CameraQuickAction.CYCLE_FILTER -> component.selectFilter(
                        state.capabilities.supportedFilters.sortedBy { it.ordinal }
                            .nextValue(state.settings.filter),
                    )
                    CameraQuickAction.OPEN_EXPOSURE -> {
                        showLocationGuide = false
                        showSettings = true
                    }
                    CameraQuickAction.CYCLE_ZOOM -> {
                        val next = when {
                            state.zoomRatio < 1.5f -> 2f.coerceAtMost(state.capabilities.maxZoomRatio)
                            state.zoomRatio < state.capabilities.maxZoomRatio -> state.capabilities.maxZoomRatio
                            else -> state.capabilities.minZoomRatio
                        }
                        component.setZoomRatio(next)
                    }
                    CameraQuickAction.EXPAND_SCENE,
                    CameraQuickAction.EXPAND_WHITE_BALANCE -> Unit
                }
            }

            Box(
                modifier = Modifier
                    .align(if (isLandscapeWide) Alignment.CenterEnd else Alignment.BottomCenter)
                    .onSizeChanged { bottomDeckHeightPx = it.height },
            ) {
                if (isLandscapeWide) {
                    CameraLandscapeSideDeck(
                        state = state,
                        onGallery = component::openGallery,
                        onShutter = triggerShutter,
                        onPause = component::toggleRecordingPause,
                        onMute = component::toggleRecordingMute,
                        onSwitch = component::switchCamera,
                        onZoomSelect = component::setZoomRatio,
                    )
                } else {
                    CameraBottomControls(
                        state = state,
                        onTemplate = { style ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            component.selectWatermark(style)
                        },
                        onZoomSelect = { ratio ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            component.setZoomRatio(ratio)
                        },
                        selectedSettingsTab = selectedSettingsTab,
                        onSettingsTab = { tab ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            component.selectSettingsTab(tab.name)
                            showLocationGuide = false
                        },
                        onQuickAction = handleQuickAction,
                        onSceneChange = component::selectScene,
                        onWhiteBalanceChange = { whiteBalance ->
                            component.updateSettings { it.copy(whiteBalance = whiteBalance) }
                        },
                        onGallery = component::openGallery,
                        onShutter = triggerShutter,
                        onPause = component::toggleRecordingPause,
                        onMute = component::toggleRecordingMute,
                        onSwitch = component::switchCamera,
                    )
                }
            }

            if (state.settings.mode == CameraCaptureMode.PHOTO) {
                state.afterCapturePreset?.let { preset ->
                    val label = when (preset) {
                        WatermarkHandoffConfig.MOUNT -> CoreResourcesR.string.watermark_photo_mount_short
                        WatermarkHandoffConfig.DOCUMENT -> CoreResourcesR.string.watermark_use_document
                        BuiltinTemplateId.COPYRIGHT_TILE.id -> CoreResourcesR.string.watermark_template_repeat
                        else -> CoreResourcesR.string.watermark_my_templates
                    }
                    Text(
                        text = stringResource(R.string.camera_edit_in_watermarking) + " · " + stringResource(label),
                        style = MaterialTheme.typography.labelMedium,
                        color = OpticalIvory,
                        modifier = Modifier.align(Alignment.TopCenter)
                            .padding(top = with(LocalDensity.current) { topBarHeightPx.toDp() })
                            .background(SmokedGlassColor, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            state.countdownSeconds?.let { seconds ->
                Text(
                    text = seconds.toString(),
                    style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Light,
                    color = OpticalIvory,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        CameraSettingsSheet(
            visible = showSettings,
            state = state,
            selectedTab = selectedSettingsTab,
            onSelectTab = { tab -> component.selectSettingsTab(tab.name) },
            onDismiss = { showSettings = false },
            onSettingsChange = component::updateSettings,
            onSignatureChange = component::updateSignature,
            onStyleChange = component::selectWatermark,
            onExposureChange = component::setExposureCompensation,
            onZoomChange = component::setZoomRatio,
            onSceneChange = component::selectScene,
            onLocationChange = { enabled ->
                if (enabled && !hasLocationPermission) {
                    requestLocationAfterPermission = true
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        ),
                    )
                } else {
                    component.toggleLocation(enabled)
                }
            },
            onModeChange = component::selectMode,
            onFilterChange = component::selectFilter,
        )
    }
}

@Composable
private fun LiveCameraPreview(
    state: CreativeCameraUiState,
    component: CameraWatermarkComponent,
    viewportRatio: Float,
) {
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val settings = state.settings
    val analyze = settings.histogramEnabled || settings.watermarkStyle == CameraWatermarkStyle.MINIMAL
    var attempt by remember { mutableIntStateOf(0) }
    // A resizable window can change the CameraX viewport independently of the selected ratio.
    val boundRatio = remember(state.isRecording, viewportRatio.takeUnless { state.isRecording }) {
        viewportRatio
    }
    // A new surface for each use-case group. Changes to the watermark text or controls are draw-only.
    key(
        owner, settings.mode, settings.lens, settings.ratio, settings.photoQuality,
        settings.videoQuality, settings.frameRate, settings.videoStabilization,
        settings.hdrEnabled, analyze, attempt, boundRatio,
    ) {
        val view = remember {
            PreviewView(context).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        }
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        var streaming by remember { mutableStateOf(false) }
        var stalled by remember { mutableStateOf(false) }
        DisposableEffect(view) {
            val observer = Observer<PreviewView.StreamState> {
                streaming = it == PreviewView.StreamState.STREAMING
                component.onStreamChanged(streaming)
            }
            view.previewStreamState.observe(owner, observer)
            onDispose {
                view.previewStreamState.removeObserver(observer)
                component.unbindCamera()
            }
        }
        LaunchedEffect(view) {
            // Coalesce fast ratio changes before CameraX reads the viewport.
            delay(90)
            view.doOnLayout {
                if (view.isAttachedToWindow) component.bindCamera(owner, view)
            }
        }
        LaunchedEffect(streaming) {
            stalled = false
            if (!streaming) {
                delay(4500)
                stalled = true
            }
        }
        if (stalled && !state.isRecording) {
            GlassSurface(
                onClick = { attempt++ },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                style = GlassStyle.Dense,
                borderWidth = 0.dp,
            ) {
                Text(stringResource(CoreResourcesR.string.button_retry), Modifier.padding(16.dp))
            }
        } else if (!streaming && !state.isRecording) {
            CircularProgressIndicator(color = OpticalAmber, strokeWidth = 2.5.dp)
        }
    }
}

@Composable
private fun ViewfinderOverlay(component: CameraWatermarkComponent) {
    val overlay by component.previewOverlay.collectAsState()
    var tick by remember { mutableIntStateOf(0) }
    val adaptive = overlay.style == CameraWatermarkStyle.MINIMAL
    LaunchedEffect(adaptive, overlay.showTimestamp) {
        while (adaptive || overlay.showTimestamp) {
            delay(if (adaptive) 250L else 1000L)
            tick++
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        tick // Read in draw only, so the timer cannot recompose the viewfinder.
        component.drawPreview(drawContext.canvas.nativeCanvas, size.width, size.height, overlay)
    }
}

@Composable
private fun CameraPreviewArea(
    state: CreativeCameraUiState,
    topInsetPx: Int,
    bottomInsetPx: Int,
    component: CameraWatermarkComponent,
    sideDeck: Boolean,
    onExposureChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val portrait = maxHeight > maxWidth
        val classic = state.settings.mode == CameraCaptureMode.PHOTO &&
            state.settings.watermarkStyle == CameraWatermarkStyle.LEICA
        val requested = state.settings.ratio.value?.let { if (portrait) 1f / it else it }
        val photoRatio = requested ?: (maxWidth / maxHeight)
        val ratio = when {
            classic -> 1f / (1f / photoRatio + WatermarkHandoffConfig.CLASSIC_BAND_RATIO)
            state.settings.mode == CameraCaptureMode.VIDEO -> photoRatio
            else -> requested
        }
        val framePadding = if (ratio == null) Modifier else with(density) {
            Modifier.padding(top = topInsetPx.toDp(), bottom = if (sideDeck) 0.dp else bottomInsetPx.toDp())
        }
        Box(Modifier.fillMaxSize().then(framePadding), contentAlignment = Alignment.Center) {
            // Fit both constraints. Forcing the width first can push the caption behind the shutter.
            val frameModifier = if (ratio == null) Modifier.fillMaxSize() else Modifier.aspectRatio(ratio)
            BoxWithConstraints(
                modifier = frameModifier.clip(ThemeCorners(0.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val previewW = maxWidth
                val band = if (classic) previewW * WatermarkHandoffConfig.CLASSIC_BAND_RATIO else 0.dp
                val previewH = maxHeight - band
                Box(Modifier.fillMaxSize().padding(bottom = band), contentAlignment = Alignment.Center) {
                    if (state.settingsLoaded && topInsetPx > 0 && bottomInsetPx > 0) {
                        LiveCameraPreview(state, component, photoRatio)
                    }
                    CameraGridOverlay(state.settings.grid, Modifier.fillMaxSize())
                }
                if (state.isCameraReady && state.settings.watermarkStyle != CameraWatermarkStyle.NONE) {
                    ViewfinderOverlay(component)
                }
                OpticalFocusReticle(
                    normalizedPoint = state.focusPointNormalized,
                    triggerCount = state.focusTriggerCount,
                    exposureIndex = state.exposureIndex,
                    minExposure = state.capabilities.minExposureIndex,
                    maxExposure = state.capabilities.maxExposureIndex,
                    exposureStep = state.capabilities.exposureStep,
                    previewWidth = previewW,
                    previewHeight = previewH,
                    onExposureChange = onExposureChange,
                    modifier = Modifier.align(Alignment.TopStart),
                )
                if (state.settings.histogramEnabled && state.histogram.isNotEmpty()) {
                    CameraHistogram(
                        values = state.histogram,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 68.dp, end = 16.dp)
                            .size(width = 112.dp, height = 56.dp),
                    )
                }
            }
        }
    }
}

/**
 * 光学测光对焦框 + 侧边曝光微调滑轨：
 * 锚定在取景窗 TopStart 原点，精确贴合点击位置并防出界；连续拖动 EV 滑轨不中断手势。
 */
@Composable
private fun OpticalFocusReticle(
    normalizedPoint: Pair<Float, Float>?,
    triggerCount: Int,
    exposureIndex: Int,
    minExposure: Int,
    maxExposure: Int,
    exposureStep: Float,
    previewWidth: androidx.compose.ui.unit.Dp,
    previewHeight: androidx.compose.ui.unit.Dp,
    onExposureChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (normalizedPoint == null || triggerCount == 0) return
    val scale = remember { Animatable(1.3f) }
    val alpha = remember { Animatable(0f) }
    var isAdjustingEv by remember { mutableStateOf(false) }

    LaunchedEffect(triggerCount, isAdjustingEv) {
        if (!isAdjustingEv) {
            scale.snapTo(1.26f)
            alpha.snapTo(1f)
            scale.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium))
            delay(1500L)
            alpha.animateTo(0.32f, tween(300))
            delay(1600L)
            alpha.animateTo(0f, tween(280))
        } else {
            alpha.snapTo(1f)
        }
    }
    if (alpha.value <= 0.01f && !isAdjustingEv) return

    val density = LocalDensity.current
    val reticleSize = 68.dp
    val reticlePx = with(density) { reticleSize.toPx() }
    val halfReticlePx = reticlePx / 2f
    val previewWPx = with(density) { previewWidth.toPx() }
    val previewHPx = with(density) { previewHeight.toPx() }
    val centerX = previewWPx * normalizedPoint.first
    val centerY = previewHPx * normalizedPoint.second
    val supportsEv = minExposure < maxExposure
    val placeEvLeft = normalizedPoint.first > 0.72f
    val evExtraPx = with(density) { if (supportsEv) 38.dp.toPx() else 0f }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .offset {
                val totalW = reticlePx + evExtraPx
                val rawX = centerX - halfReticlePx - if (supportsEv && placeEvLeft) evExtraPx else 0f
                val rawY = centerY - halfReticlePx
                IntOffset(
                    x = rawX.coerceIn(0f, (previewWPx - totalW).coerceAtLeast(0f)).roundToInt(),
                    y = rawY.coerceIn(0f, (previewHPx - reticlePx).coerceAtLeast(0f)).roundToInt(),
                )
            }
            .alpha(alpha.value),
    ) {
        if (supportsEv && placeEvLeft) {
            OpticalExposureRail(
                exposureIndex = exposureIndex,
                minExposure = minExposure,
                maxExposure = maxExposure,
                exposureStep = exposureStep,
                onAdjustingChange = { isAdjustingEv = it },
                onExposureChange = onExposureChange,
            )
        }
        Canvas(
            modifier = Modifier
                .size(reticleSize)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
        ) {
            val corner = size.minDimension * 0.24f
            val stroke = 1.6.dp.toPx()
            val w = size.width
            val h = size.height
            // 四角光学取景括号
            drawLine(OpticalAmber, Offset(0f, corner), Offset.Zero, stroke, StrokeCap.Round)
            drawLine(OpticalAmber, Offset.Zero, Offset(corner, 0f), stroke, StrokeCap.Round)
            drawLine(OpticalAmber, Offset(w - corner, 0f), Offset(w, 0f), stroke, StrokeCap.Round)
            drawLine(OpticalAmber, Offset(w, 0f), Offset(w, corner), stroke, StrokeCap.Round)
            drawLine(OpticalAmber, Offset(0f, h - corner), Offset(0f, h), stroke, StrokeCap.Round)
            drawLine(OpticalAmber, Offset(0f, h), Offset(corner, h), stroke, StrokeCap.Round)
            drawLine(OpticalAmber, Offset(w - corner, h), Offset(w, h), stroke, StrokeCap.Round)
            drawLine(OpticalAmber, Offset(w, h - corner), Offset(w, h), stroke, StrokeCap.Round)
            // 中心测光微点
            drawCircle(OpticalAmber, radius = 2.dp.toPx(), center = Offset(w / 2f, h / 2f))
        }
        if (supportsEv && !placeEvLeft) {
            OpticalExposureRail(
                exposureIndex = exposureIndex,
                minExposure = minExposure,
                maxExposure = maxExposure,
                exposureStep = exposureStep,
                onAdjustingChange = { isAdjustingEv = it },
                onExposureChange = onExposureChange,
            )
        }
    }
}

@Composable
private fun OpticalExposureRail(
    exposureIndex: Int,
    minExposure: Int,
    maxExposure: Int,
    exposureStep: Float,
    onAdjustingChange: (Boolean) -> Unit,
    onExposureChange: (Int) -> Unit,
) {
    val range = (maxExposure - minExposure).coerceAtLeast(1)
    val fraction = ((exposureIndex - minExposure).toFloat() / range).coerceIn(0f, 1f)
    val latestExposureIndex by rememberUpdatedState(exposureIndex)
    val latestOnExposureChange by rememberUpdatedState(onExposureChange)
    val latestOnAdjustingChange by rememberUpdatedState(onAdjustingChange)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(30.dp)
            .height(92.dp)
            .pointerInput(minExposure, maxExposure) {
                var accum = 0f
                var currentDragExposure = latestExposureIndex
                detectVerticalDragGestures(
                    onDragStart = {
                        accum = 0f
                        currentDragExposure = latestExposureIndex
                        latestOnAdjustingChange(true)
                    },
                    onDragEnd = { latestOnAdjustingChange(false) },
                    onDragCancel = { latestOnAdjustingChange(false) },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        accum -= dragAmount
                        val stepPx = (size.height / range.coerceAtMost(16).toFloat()).coerceAtLeast(8f)
                        val deltaSteps = (accum / stepPx).toInt()
                        if (deltaSteps != 0) {
                            accum -= deltaSteps * stepPx
                            val next = (currentDragExposure + deltaSteps).coerceIn(minExposure, maxExposure)
                            if (next != currentDragExposure) {
                                currentDragExposure = next
                                latestOnExposureChange(next)
                            }
                        }
                    },
                )
            },
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = CoreIcons.Outlined.LineSunny,
            contentDescription = stringResource(R.string.camera_adjust_exposure),
            tint = OpticalAmber,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .width(12.dp)
                .height(54.dp),
        ) {
            val cx = size.width / 2f
            drawLine(
                color = OpticalAmber.copy(alpha = 0.35f),
                start = Offset(cx, 0f),
                end = Offset(cx, size.height),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val dotY = size.height * (1f - fraction)
            drawCircle(
                color = OpticalAmber,
                radius = 4.dp.toPx(),
                center = Offset(cx, dotY),
            )
        }
        if (exposureIndex != 0) {
            Text(
                text = "%+.1f".format(exposureIndex * exposureStep),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = OpticalAmber,
                maxLines = 1,
            )
        }
    }
}

/**
 * 顶部隐形光学状态栏：
 * 去除冗长页面标题，以暗色烟熏玻璃微胶囊承接返回、画幅/录像状态与闪光/设置。
 */
@Composable
private fun CameraTopControls(
    state: CreativeCameraUiState,
    onBack: () -> Unit,
    onCycleRatio: () -> Unit,
    onFlash: () -> Unit,
    onTorch: (Boolean) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color(0x8A0A0B0D),
                    1f to Color.Transparent,
                ),
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OpticalGlassIconButton(onClick = onBack, description = stringResource(R.string.camera_back)) {
            Icon(CoreIcons.Outlined.LineChevronLeft, contentDescription = null, modifier = Modifier.size(20.dp))
        }

        if (state.isRecording) {
            RecordingBadge(
                durationMs = state.recordingDurationMs,
                paused = state.isRecordingPaused,
            )
        } else {
            val ratioText = when (state.settings.ratio) {
                CameraRatio.FULL -> stringResource(R.string.camera_ratio_full)
                CameraRatio.RATIO_4_3 -> "4:3"
                CameraRatio.RATIO_1_1 -> "1:1"
                CameraRatio.RATIO_16_9 -> "16:9"
            }
            val modeDetail = if (state.settings.mode == CameraCaptureMode.VIDEO) {
                state.settings.videoQuality.shortLabel
            } else {
                stringResource(state.settings.photoQuality.labelRes)
            }
            GlassSurface(
                onClick = onCycleRatio,
                shape = CircleShape,
                color = SmokedGlassColor,
                contentColor = OpticalIvory,
                style = GlassStyle.Regular,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = ratioText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = OpticalAmber,
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.labelMedium,
                        color = OpticalIvory.copy(alpha = 0.45f),
                    )
                    Text(
                        text = modeDetail,
                        style = MaterialTheme.typography.labelMedium,
                        color = OpticalIvory.copy(alpha = 0.88f),
                        maxLines = 1,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.capabilities.hasFlashUnit && state.settings.mode == CameraCaptureMode.PHOTO) {
                OpticalGlassIconButton(
                    onClick = onFlash,
                    description = stringResource(R.string.camera_flash),
                    highlighted = state.settings.flashMode == CameraFlashMode.ON,
                ) {
                    Icon(
                        imageVector = when (state.settings.flashMode) {
                            CameraFlashMode.OFF -> CoreIcons.Outlined.LineFlashOff
                            CameraFlashMode.AUTO -> CoreIcons.Outlined.LineFlashAuto
                            CameraFlashMode.ON -> CoreIcons.Outlined.LineFlashOn
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (state.capabilities.hasFlashUnit && state.settings.mode == CameraCaptureMode.VIDEO) {
                OpticalGlassIconButton(
                    onClick = { onTorch(!state.settings.torchEnabled) },
                    description = stringResource(R.string.camera_torch),
                    highlighted = state.settings.torchEnabled,
                ) {
                    Icon(CoreIcons.Outlined.LineFlashOn, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            OpticalGlassIconButton(onClick = onSettings, description = stringResource(R.string.camera_settings)) {
                Icon(CoreIcons.Outlined.LineSettings, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

private enum class CameraQuickAction {
    TOGGLE_MODE,
    CYCLE_RATIO,
    CYCLE_TIMER,
    CYCLE_GRID,
    CYCLE_FILTER,
    OPEN_EXPOSURE,
    CYCLE_ZOOM,
    EXPAND_SCENE,
    EXPAND_WHITE_BALANCE,
}

private data class CameraQuickSetting(
    val label: String,
    val action: CameraQuickAction,
    val active: Boolean = false,
)

@Composable
private fun CameraBottomControls(
    state: CreativeCameraUiState,
    modifier: Modifier = Modifier,
    onTemplate: (CameraWatermarkStyle) -> Unit,
    onZoomSelect: (Float) -> Unit,
    selectedSettingsTab: CameraSettingsTab,
    onSettingsTab: (CameraSettingsTab) -> Unit,
    onQuickAction: (CameraQuickAction) -> Unit,
    onSceneChange: (CreativeScene) -> Unit,
    onWhiteBalanceChange: (CameraWhiteBalance) -> Unit,
    onGallery: () -> Unit,
    onShutter: () -> Unit,
    onPause: () -> Unit,
    onMute: () -> Unit,
    onSwitch: () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.28f to Color(0xA60A0B0D),
                    1f to Color(0xEB0A0B0D),
                ),
            )
            .navigationBarsPadding()
            .padding(top = 18.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!state.isRecording && state.capabilities.maxZoomRatio > state.capabilities.minZoomRatio) {
            OpticalZoomPillBar(
                minZoom = state.capabilities.minZoomRatio,
                maxZoom = state.capabilities.maxZoomRatio,
                currentZoom = state.zoomRatio,
                onSelect = onZoomSelect,
            )
            Spacer(Modifier.height(10.dp))
        }

        if (!state.isRecording) {
            QuickSettingsContent(
                state = state,
                selectedTab = selectedSettingsTab,
                onTemplate = onTemplate,
                onQuickAction = onQuickAction,
                onSceneChange = onSceneChange,
                onWhiteBalanceChange = onWhiteBalanceChange,
            )
            Spacer(Modifier.height(14.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.isRecording) {
                OpticalGlassIconButton(
                    onClick = onMute,
                    description = stringResource(R.string.camera_mute),
                    enabled = state.settings.audioEnabled,
                    highlighted = state.isRecordingMuted,
                ) {
                    Icon(CoreIcons.Outlined.LineMic, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            } else {
                GlassSurface(
                    onClick = onGallery,
                    enabled = true,
                    modifier = Modifier.size(52.dp),
                    shape = CircleShape,
                    color = SmokedGlassColor,
                    contentColor = OpticalIvory,
                    style = GlassStyle.Regular,
                    borderWidth = 0.dp,
                ) {
                    if (state.lastCaptureUri != null) {
                        AsyncImage(
                            model = state.lastCaptureUri,
                            contentDescription = stringResource(R.string.camera_last_capture),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(2.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Icon(
                            CoreIcons.Outlined.LineImage,
                            contentDescription = null,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            ShutterButton(
                mode = state.settings.mode,
                isRecording = state.isRecording,
                enabled = !state.isCapturing,
                onClick = onShutter,
            )

            if (state.isRecording) {
                OpticalGlassIconButton(
                    onClick = onPause,
                    description = stringResource(R.string.camera_pause),
                    highlighted = state.isRecordingPaused,
                ) {
                    Icon(
                        if (state.isRecordingPaused) CoreIcons.Outlined.LineCameraAlt else CoreIcons.Outlined.LinePause,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                val switchDescription = stringResource(R.string.camera_switch)
                GlassSurface(
                    onClick = onSwitch,
                    enabled = state.capabilities.hasFrontCamera,
                    modifier = Modifier
                        .size(52.dp)
                        .semantics { contentDescription = switchDescription },
                    shape = CircleShape,
                    color = SmokedGlassColor,
                    contentColor = OpticalIvory,
                    style = GlassStyle.Regular,
                    borderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineCameraswitch,
                        contentDescription = null,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }

        if (!state.isRecording) {
            Spacer(Modifier.height(10.dp))
            CameraSettingsDestinations(
                selected = selectedSettingsTab,
                onSelected = onSettingsTab,
            )
        }
    }
}

@Composable
private fun CameraLandscapeSideDeck(
    state: CreativeCameraUiState,
    onGallery: () -> Unit,
    onShutter: () -> Unit,
    onPause: () -> Unit,
    onMute: () -> Unit,
    onSwitch: () -> Unit,
    onZoomSelect: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(124.dp)
            .background(Color(0xD90A0B0D))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 20.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        if (!state.isRecording && state.capabilities.maxZoomRatio > state.capabilities.minZoomRatio) {
            OpticalZoomPillBar(
                minZoom = state.capabilities.minZoomRatio,
                maxZoom = state.capabilities.maxZoomRatio,
                currentZoom = state.zoomRatio,
                onSelect = onZoomSelect,
                compact = true,
            )
        } else {
            Spacer(Modifier.height(32.dp))
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (state.isRecording) {
                OpticalGlassIconButton(onClick = onPause, description = stringResource(R.string.camera_pause)) {
                    Icon(
                        if (state.isRecordingPaused) CoreIcons.Outlined.LineCameraAlt else CoreIcons.Outlined.LinePause,
                        contentDescription = null,
                    )
                }
            } else {
                OpticalGlassIconButton(
                    onClick = onSwitch,
                    description = stringResource(R.string.camera_switch),
                    enabled = state.capabilities.hasFrontCamera,
                ) {
                    Icon(CoreIcons.Outlined.LineCameraswitch, contentDescription = null)
                }
            }

            ShutterButton(
                mode = state.settings.mode,
                isRecording = state.isRecording,
                enabled = !state.isCapturing,
                onClick = onShutter,
            )

            if (state.isRecording) {
                OpticalGlassIconButton(
                    onClick = onMute,
                    description = stringResource(R.string.camera_mute),
                    enabled = state.settings.audioEnabled,
                    highlighted = state.isRecordingMuted,
                ) {
                    Icon(CoreIcons.Outlined.LineMic, contentDescription = null)
                }
            } else {
                GlassSurface(
                    onClick = onGallery,
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = SmokedGlassColor,
                    contentColor = OpticalIvory,
                    style = GlassStyle.Regular,
                    borderWidth = 0.dp,
                ) {
                    if (state.lastCaptureUri != null) {
                        AsyncImage(
                            model = state.lastCaptureUri,
                            contentDescription = stringResource(R.string.camera_last_capture),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                        )
                    } else {
                        Icon(CoreIcons.Outlined.LineImage, contentDescription = null, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }

    }
}

@Composable
private fun OpticalZoomPillBar(
    minZoom: Float,
    maxZoom: Float,
    currentZoom: Float,
    onSelect: (Float) -> Unit,
    compact: Boolean = false,
) {
    val stops = remember(minZoom, maxZoom) {
        buildList {
            if (minZoom < 0.85f) add(minZoom)
            add(1f.coerceIn(minZoom, maxZoom))
            if (maxZoom >= 1.95f) add(2f)
            if (!compact && maxZoom >= 4.8f) add(5f)
        }.distinctBy { (it * 10f).roundToInt() }
    }
    if (stops.size <= 1) return

    SoundEffectOnInteraction(enabled = false) {
        GlassSurface(
            shape = CircleShape,
            color = SmokedGlassColor,
            style = GlassStyle.Regular,
            borderWidth = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                stops.forEach { stop ->
                    val isActive = abs(currentZoom - stop) < 0.18f ||
                        (stop == stops.last() && currentZoom > stop + 0.18f)
                    val label = if (isActive && abs(currentZoom - stop) >= 0.15f) {
                        "%.1fx".format(currentZoom)
                    } else if (abs(stop - stop.roundToInt()) < 0.08f) {
                        "${stop.roundToInt()}x"
                    } else {
                        "%.1fx".format(stop)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isActive) SmokedGlassLightColor else Color.Transparent)
                            .clickable { onSelect(stop) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isActive) OpticalAmber else OpticalIvory.copy(alpha = 0.72f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSettingsContent(
    state: CreativeCameraUiState,
    selectedTab: CameraSettingsTab,
    onTemplate: (CameraWatermarkStyle) -> Unit,
    onQuickAction: (CameraQuickAction) -> Unit,
    onSceneChange: (CreativeScene) -> Unit,
    onWhiteBalanceChange: (CameraWhiteBalance) -> Unit,
) {
    AnimatedContent(
        targetState = selectedTab,
        modifier = Modifier.fillMaxWidth(),
        transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal
            val enter = slideInHorizontally(
                animationSpec = tween(220),
                initialOffsetX = { if (forward) it / 3 else -it / 3 },
            ) + fadeIn(animationSpec = tween(160))
            val exit = slideOutHorizontally(
                animationSpec = tween(180),
                targetOffsetX = { if (forward) -it / 3 else it / 3 },
            ) + fadeOut(animationSpec = tween(120))
            enter togetherWith exit
        },
        label = "camera_quick_settings",
    ) { tab ->
        when (tab) {
            CameraSettingsTab.WATERMARK -> WatermarkTemplateCarousel(
                selected = state.settings.watermarkStyle,
                darkBand = state.settings.darkClassicBand,
                emblem = state.settings.watermarkEmblem,
                onSelected = onTemplate,
            )
            CameraSettingsTab.CAPTURE -> {
                val gridLabel = stringResource(
                    when (state.settings.grid) {
                        CameraGrid.OFF -> R.string.camera_grid_off
                        CameraGrid.THIRDS -> R.string.camera_grid_thirds
                        CameraGrid.GOLDEN -> R.string.camera_grid_golden
                        CameraGrid.DIAGONAL -> R.string.camera_grid_diagonal
                    },
                )
                QuickSettingsCarousel(
                    settings = listOf(
                        CameraQuickSetting(
                            label = stringResource(
                                if (state.settings.mode == CameraCaptureMode.PHOTO) {
                                    R.string.camera_mode_photo
                                } else {
                                    R.string.camera_mode_video
                                },
                            ),
                            action = CameraQuickAction.TOGGLE_MODE,
                            active = state.settings.mode == CameraCaptureMode.VIDEO,
                        ),
                        CameraQuickSetting(
                            label = when (state.settings.ratio) {
                                CameraRatio.FULL -> stringResource(R.string.camera_ratio_full)
                                CameraRatio.RATIO_4_3 -> "4:3"
                                CameraRatio.RATIO_1_1 -> "1:1"
                                CameraRatio.RATIO_16_9 -> "16:9"
                            },
                            action = CameraQuickAction.CYCLE_RATIO,
                        ),
                        CameraQuickSetting(
                            label = "${state.settings.timer.seconds}s",
                            action = CameraQuickAction.CYCLE_TIMER,
                            active = state.settings.timer.seconds > 0,
                        ),
                        CameraQuickSetting(
                            label = gridLabel,
                            action = CameraQuickAction.CYCLE_GRID,
                            active = state.settings.grid != CameraGrid.OFF,
                        ),
                        CameraQuickSetting(
                            label = stringResource(state.settings.filter.labelRes),
                            action = CameraQuickAction.CYCLE_FILTER,
                            active = state.settings.filter != com.wanbaohe.camera.watermark.domain.CreativeFilter.ORIGINAL,
                        ),
                    ),
                    onAction = onQuickAction,
                )
            }
            CameraSettingsTab.PROFESSIONAL -> ProfessionalQuickSettings(
                state = state,
                onQuickAction = onQuickAction,
                onSceneChange = onSceneChange,
                onWhiteBalanceChange = onWhiteBalanceChange,
            )
        }
    }
}

@Composable
private fun ProfessionalQuickSettings(
    state: CreativeCameraUiState,
    onQuickAction: (CameraQuickAction) -> Unit,
    onSceneChange: (CreativeScene) -> Unit,
    onWhiteBalanceChange: (CameraWhiteBalance) -> Unit,
) {
    val sceneOptions = state.capabilities.supportedScenes.sortedBy { it.ordinal }
    val whiteBalanceOptions = state.capabilities.supportedWhiteBalances.sortedBy { it.ordinal }
    var expandedSetting by rememberSaveable { mutableStateOf<String?>(null) }
    AnimatedContent(
        targetState = expandedSetting,
        transitionSpec = {
            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(120))
        },
        label = "professional_quick_setting_expansion",
    ) { expanded ->
        when {
            expanded == "scene" && sceneOptions.size > 1 -> ExpandedProfessionalOptions(
                title = stringResource(R.string.camera_scene),
                options = sceneOptions,
                selected = state.settings.scene,
                label = { stringResource(it.labelRes) },
                onDismiss = { expandedSetting = null },
                onSelected = {
                    onSceneChange(it)
                    expandedSetting = null
                },
            )
            expanded == "white_balance" && whiteBalanceOptions.size > 1 -> ExpandedProfessionalOptions(
                title = stringResource(R.string.camera_white_balance),
                options = whiteBalanceOptions,
                selected = state.settings.whiteBalance,
                label = { stringResource(it.labelRes) },
                onDismiss = { expandedSetting = null },
                onSelected = {
                    onWhiteBalanceChange(it)
                    expandedSetting = null
                },
            )
            else -> {
                val settings = mutableListOf<CameraQuickSetting>()
                if (state.capabilities.minExposureIndex < state.capabilities.maxExposureIndex) {
                    settings += CameraQuickSetting(
                        label = stringResource(
                            R.string.camera_exposure_short,
                            state.exposureIndex * state.capabilities.exposureStep,
                        ),
                        action = CameraQuickAction.OPEN_EXPOSURE,
                        active = state.exposureIndex != 0,
                    )
                }
                if (sceneOptions.size > 1) {
                    settings += CameraQuickSetting(
                        label = "${stringResource(R.string.camera_scene)} · " +
                            stringResource(state.settings.scene.labelRes),
                        action = CameraQuickAction.EXPAND_SCENE,
                        active = state.settings.scene != CreativeScene.AUTO,
                    )
                }
                if (whiteBalanceOptions.size > 1) {
                    settings += CameraQuickSetting(
                        label = "${stringResource(R.string.camera_white_balance)} · " +
                            stringResource(state.settings.whiteBalance.labelRes),
                        action = CameraQuickAction.EXPAND_WHITE_BALANCE,
                        active = state.settings.whiteBalance != CameraWhiteBalance.AUTO,
                    )
                }
                QuickSettingsCarousel(
                    settings = settings,
                    onAction = { action ->
                        when (action) {
                            CameraQuickAction.EXPAND_SCENE -> expandedSetting = "scene"
                            CameraQuickAction.EXPAND_WHITE_BALANCE -> expandedSetting = "white_balance"
                            else -> onQuickAction(action)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun <T> ExpandedProfessionalOptions(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onDismiss: () -> Unit,
    onSelected: (T) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OpticalPillChip(
                label = stringResource(R.string.camera_back),
                selected = false,
                onClick = onDismiss,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = OpticalIvory.copy(alpha = 0.85f),
            )
        }
        Spacer(Modifier.height(6.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(
                space = 8.dp,
                alignment = Alignment.CenterHorizontally,
            ),
        ) {
            items(options, key = { it.toString() }) { option ->
                OpticalPillChip(
                    label = label(option),
                    selected = option == selected,
                    onClick = { onSelected(option) },
                )
            }
        }
    }
}

@Composable
private fun QuickSettingsCarousel(
    settings: List<CameraQuickSetting>,
    onAction: (CameraQuickAction) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(
            space = 8.dp,
            alignment = Alignment.CenterHorizontally,
        ),
    ) {
        items(settings, key = CameraQuickSetting::action) { setting ->
            OpticalPillChip(
                label = setting.label,
                selected = setting.active,
                onClick = { onAction(setting.action) },
            )
        }
    }
}

@Composable
private fun OpticalPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    GlassSurface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) SmokedGlassLightColor else SmokedGlassColor,
        contentColor = if (selected) OpticalAmber else OpticalIvory,
        style = if (selected) GlassStyle.Dense else GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

/**
 * 视觉化微缩水印模板轮播（含「无水印」首项）：
 * 用 0 KB 精密矢量缩略框呈现每种版式结构，选中态以琥珀金微光标识。
 */
@Composable
private fun WatermarkTemplateCarousel(
    emblem: WatermarkOpticalEmblem,
    darkBand: Boolean,
    selected: CameraWatermarkStyle,
    onSelected: (CameraWatermarkStyle) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selected) {
        val index = selected.ordinal
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            listState.scrollToItem(index)
        }
    }
    LazyRow(
        state = listState,
        cacheWindow = LazyLayoutCacheWindow(ahead = 140.dp, behind = 70.dp),
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = CameraWatermarkStyle.entries,
            key = CameraWatermarkStyle::name,
            contentType = { "style" },
        ) { style ->
            val isSelected = style == selected
            GlassSurface(
                onClick = { onSelected(style) },
                modifier = Modifier
                    .widthIn(min = 68.dp)
                    .semantics { this.selected = isSelected },
                shape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
                color = if (isSelected) SmokedGlassLightColor else SmokedGlassColor,
                contentColor = if (isSelected) OpticalAmber else OpticalIvory.copy(alpha = 0.82f),
                style = if (isSelected) GlassStyle.Dense else GlassStyle.Regular,
                borderWidth = 0.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.width(56.dp).height(30.dp)) {
                        WatermarkStyleMiniGlyph(
                            darkBand = darkBand,
                            style = style,
                            highlighted = isSelected,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (style == CameraWatermarkStyle.LEICA) {
                            Image(
                                painter = painterResource(emblem.drawableRes),
                                contentDescription = null,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp).size(8.dp),
                                colorFilter = if (emblem.adaptStrokeOnDarkBand && darkBand) {
                                    ColorFilter.tint(OpticalIvory)
                                } else null,
                            )
                        }
                    }
                    Text(
                        text = stringResource(style.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun WatermarkStyleMiniGlyph(
    darkBand: Boolean,
    style: CameraWatermarkStyle,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val frameBg = if (highlighted) Color(0xFF23262E) else Color(0xFF14161A)
        val accent = if (highlighted) OpticalAmber else OpticalIvory.copy(alpha = 0.72f)
        val subtle = OpticalIvory.copy(alpha = 0.34f)
        val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

        drawRoundRect(color = frameBg, size = size, cornerRadius = radius)
        when (style) {
            CameraWatermarkStyle.NONE -> {
                drawLine(
                    color = subtle,
                    start = Offset(w * 0.34f, h * 0.72f),
                    end = Offset(w * 0.66f, h * 0.28f),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            CameraWatermarkStyle.LEICA -> {
                val bandH = h * 0.32f
                drawRoundRect(
                    color = if (darkBand) ObsidianStageColor else Color(0xFFFAF9F6),
                    topLeft = Offset(0f, h - bandH),
                    size = Size(w, bandH),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
                drawLine(
                    color = if (darkBand) OpticalIvory else Color(0xFF2C2C2E),
                    start = Offset(w * 0.14f, h - bandH / 2f),
                    end = Offset(w * 0.42f, h - bandH / 2f),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            CameraWatermarkStyle.MINIMAL -> {
                drawLine(accent, Offset(w * 0.12f, h * 0.26f), Offset(w * 0.36f, h * 0.26f), 1.3.dp.toPx(), StrokeCap.Round)
                drawLine(subtle, Offset(w * 0.66f, h * 0.26f), Offset(w * 0.88f, h * 0.26f), 1.3.dp.toPx(), StrokeCap.Round)
                drawLine(accent, Offset(w * 0.12f, h * 0.76f), Offset(w * 0.48f, h * 0.76f), 1.3.dp.toPx(), StrokeCap.Round)
                drawLine(subtle, Offset(w * 0.68f, h * 0.76f), Offset(w * 0.88f, h * 0.76f), 1.3.dp.toPx(), StrokeCap.Round)
            }
            CameraWatermarkStyle.TIMESTAMP -> {
                drawLine(OpticalAmber, Offset(w * 0.16f, h * 0.54f), Offset(w * 0.16f, h * 0.84f), 1.8.dp.toPx(), StrokeCap.Round)
                drawLine(accent, Offset(w * 0.24f, h * 0.62f), Offset(w * 0.64f, h * 0.62f), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(subtle, Offset(w * 0.24f, h * 0.78f), Offset(w * 0.52f, h * 0.78f), 1.2.dp.toPx(), StrokeCap.Round)
            }
            CameraWatermarkStyle.COORDINATES -> {
                drawLine(OpticalAmber, Offset(w * 0.42f, h * 0.64f), Offset(w * 0.86f, h * 0.64f), 1.8.dp.toPx(), StrokeCap.Round)
                drawLine(subtle, Offset(w * 0.52f, h * 0.80f), Offset(w * 0.86f, h * 0.80f), 1.1.dp.toPx(), StrokeCap.Round)
            }
            CameraWatermarkStyle.SIGNATURE -> {
                drawLine(accent, Offset(w * 0.36f, h * 0.76f), Offset(w * 0.86f, h * 0.76f), 1.4.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun CameraSettingsDestinations(
    selected: CameraSettingsTab,
    onSelected: (CameraSettingsTab) -> Unit,
) {
    SoundEffectOnInteraction(enabled = false) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            CameraSettingsTab.entries.forEach { tab ->
                val label = stringResource(tab.labelRes)
                val isSelected = tab == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) OpticalIvory else OpticalIvory.copy(alpha = 0.52f),
                    animationSpec = tween(180),
                    label = "camera_settings_tab_color",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelected(tab) }
                        .padding(vertical = 6.dp)
                        .semantics { contentDescription = label },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = textColor,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier
                            .size(4.dp)
                            .background(if (isSelected) OpticalAmber else Color.Transparent, CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun OpticalGlassIconButton(
    onClick: () -> Unit,
    description: String,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    content: @Composable () -> Unit,
) {
    GlassSurface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(44.dp)
            .semantics { contentDescription = description },
        shape = CircleShape,
        color = if (highlighted) SmokedGlassLightColor else SmokedGlassColor,
        contentColor = when {
            !enabled -> OpticalIvory.copy(alpha = 0.35f)
            highlighted -> OpticalAmber
            else -> OpticalIvory
        },
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}

@Composable
private fun ShutterButton(
    mode: CameraCaptureMode,
    isRecording: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val description = stringResource(R.string.camera_shutter)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val innerScale by animateFloatAsState(
        targetValue = if (pressed) 0.87f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "shutter_scale",
    )

    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(3.dp)) {
            drawCircle(
                color = OpticalIvory.copy(alpha = 0.92f),
                style = Stroke(width = 2.6.dp.toPx()),
            )
            val innerMax = size.minDimension * 0.39f * innerScale
            if (mode == CameraCaptureMode.VIDEO && isRecording) {
                val rectSize = size.minDimension * 0.34f * innerScale
                drawRoundRect(
                    color = OpticalCrimson,
                    topLeft = Offset((size.width - rectSize) / 2f, (size.height - rectSize) / 2f),
                    size = Size(rectSize, rectSize),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                )
            } else {
                drawCircle(
                    color = if (mode == CameraCaptureMode.VIDEO) OpticalCrimson else OpticalIvory,
                    radius = innerMax,
                )
            }
        }
    }
}

@Composable
private fun CameraGridOverlay(grid: CameraGrid, modifier: Modifier = Modifier) {
    if (grid == CameraGrid.OFF) return
    Canvas(modifier) {
        val color = OpticalIvory.copy(alpha = 0.38f)
        val stroke = 0.65.dp.toPx()
        when (grid) {
            CameraGrid.OFF -> Unit
            CameraGrid.THIRDS -> {
                listOf(1f / 3f, 2f / 3f).forEach { fraction ->
                    drawLine(color, Offset(size.width * fraction, 0f), Offset(size.width * fraction, size.height), stroke)
                    drawLine(color, Offset(0f, size.height * fraction), Offset(size.width, size.height * fraction), stroke)
                }
            }
            CameraGrid.GOLDEN -> {
                listOf(0.382f, 0.618f).forEach { fraction ->
                    drawLine(color, Offset(size.width * fraction, 0f), Offset(size.width * fraction, size.height), stroke)
                    drawLine(color, Offset(0f, size.height * fraction), Offset(size.width, size.height * fraction), stroke)
                }
            }
            CameraGrid.DIAGONAL -> {
                drawLine(color, Offset.Zero, Offset(size.width, size.height), stroke)
                drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), stroke)
                drawCircle(color, radius = size.minDimension * 0.18f, style = Stroke(stroke))
            }
        }
    }
}

@Composable
private fun CameraHistogram(values: List<Int>, modifier: Modifier = Modifier) {
    val max = values.maxOrNull()?.coerceAtLeast(1) ?: 1
    Canvas(
        modifier
            .background(Color(0x780A0B0D), AutoCornersShape(OneBoxDesignSystem.smallRadius))
            .padding(6.dp),
    ) {
        val barWidth = size.width / values.size
        values.forEachIndexed { index, value ->
            val height = size.height * value.toFloat() / max
            drawRect(
                color = OpticalIvory.copy(alpha = 0.78f),
                topLeft = Offset(index * barWidth, size.height - height),
                size = Size(barWidth.coerceAtLeast(1f), height),
            )
        }
    }
}

@Composable
private fun RecordingBadge(durationMs: Long, paused: Boolean, modifier: Modifier = Modifier) {
    val totalSeconds = durationMs / 1000L
    GlassSurface(
        modifier = modifier,
        shape = CircleShape,
        color = SmokedGlassColor,
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(8.dp).background(if (paused) OpticalAmber else OpticalCrimson, CircleShape))
            Text(
                text = "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = OpticalIvory,
            )
        }
    }
}

@Composable
private fun CameraPermissionContent(onBack: () -> Unit, onRequest: () -> Unit) {
    val frameShape = AutoCornersShape(OneBoxDesignSystem.mediumRadius)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .width(220.dp)
                .graphicsLayer { rotationZ = -2.2f }
                .dropShadow(frameShape) {
                    radius = 22.dp.toPx()
                    offset = Offset(0f, 10.dp.toPx())
                    color = Color.Black
                    alpha = 0.16f
                }
                .clip(frameShape)
                .background(Color(0xFFFAF8F3))
                .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 26.dp),
        ) {
            AsyncImage(
                model = WatermarkSampleBackdrop.STUDIO_STILL.drawableRes,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(AutoCornersShape(6.dp)),
            )
        }
        Spacer(Modifier.height(32.dp))
        Text(
            text = stringResource(R.string.camera_permission_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.camera_permission_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OneSecondaryButton(
                text = stringResource(R.string.camera_back),
                onClick = onBack,
            )
            OnePrimaryButton(
                text = stringResource(R.string.camera_permission_grant),
                leadingIcon = CoreIcons.Outlined.LineCameraAlt,
                onClick = onRequest,
            )
        }
    }
}

/**
 * 暗房一体化拍后审片台：
 * 保持纯黑曜石底面与烟熏玻璃三联操作坞，支持「重拍 / 无损进图片水印精修 / 保存到相册」。
 */
@Composable
private fun CapturedPhotoContent(
    uri: android.net.Uri,
    isSaving: Boolean,
    originalOnly: Boolean,
    onRetake: () -> Unit,
    onEditInStudio: () -> Unit,
    onSave: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(ObsidianStageColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OpticalGlassIconButton(onClick = onRetake, description = stringResource(R.string.camera_retake)) {
                Icon(CoreIcons.Outlined.LineChevronLeft, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Text(
                text = stringResource(R.string.camera_confirm_photo),
                style = MaterialTheme.typography.titleMedium,
                color = OpticalIvory,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.size(44.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = uri,
                contentDescription = stringResource(R.string.camera_captured_photo),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            if (isSaving) {
                CircularProgressIndicator(color = OpticalAmber, strokeWidth = 2.5.dp)
            }
        }
        FlexBox(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            GlassSurface(
                onClick = onRetake,
                enabled = !isSaving,
                shape = CircleShape,
                color = SmokedGlassColor,
                contentColor = OpticalIvory,
                style = GlassStyle.Regular,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(CoreIcons.Outlined.LineRestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.camera_retake),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            GlassSurface(
                onClick = onEditInStudio,
                enabled = !isSaving,
                shape = CircleShape,
                color = SmokedGlassLightColor,
                contentColor = OpticalIvory,
                style = GlassStyle.Dense,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(CoreIcons.Outlined.LineTune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.camera_edit_in_watermarking),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            GlassSurface(
                onClick = onSave,
                enabled = !isSaving,
                shape = CircleShape,
                color = OpticalAmber,
                contentColor = Color(0xFF14120F),
                style = GlassStyle.None,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(CoreIcons.Outlined.LineCheckCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (originalOnly) {
                            stringResource(R.string.camera_save_to_gallery) + " · " + stringResource(CoreResourcesR.string.original)
                        } else stringResource(R.string.camera_save_to_gallery),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun <T> List<T>.nextValue(current: T): T {
    if (isEmpty()) return current
    val index = indexOf(current)
    return this[(index + 1 + size) % size]
}

private fun android.content.Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
