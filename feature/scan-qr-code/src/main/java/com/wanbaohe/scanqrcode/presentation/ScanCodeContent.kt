/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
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

package com.wanbaohe.scanqrcode.presentation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.LifecycleCameraController
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ImmersiveFadeContent
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraswitch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreenExit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScan
import com.wanbaohe.base.ui.ClearHistoryConfirmDialog
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.scanqrcode.presentation.camera.ScanCameraPreview
import com.wanbaohe.scanqrcode.presentation.camera.rememberScanCameraController
import com.wanbaohe.scanqrcode.presentation.components.ScanHistoryListContent
import com.wanbaohe.scanqrcode.presentation.components.ScanHistoryRow
import com.wanbaohe.scanqrcode.presentation.components.ScanHistorySheet
import com.wanbaohe.scanqrcode.presentation.components.ScanLensLineIcon
import com.wanbaohe.scanqrcode.presentation.components.ScanResultCardContent
import com.wanbaohe.scanqrcode.presentation.components.ScanViewfinderOverlay
import com.wanbaohe.scanqrcode.presentation.components.StandbyLensBackdrop
import com.wanbaohe.scanqrcode.presentation.model.ScanCodeHistoryItem
import com.wanbaohe.scanqrcode.presentation.screenLogic.ScanCodeComponent
import kotlin.math.roundToInt

private val CameraHudSurface = Color(0xB31E2026)
private val CameraHudSurfaceSoft = Color(0x961E2026)

@Composable
fun ScanCodeContent(component: ScanCodeComponent) {
    val context = LocalContext.current
    val activity = LocalComponentActivity.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current
    val immersiveModeState = rememberImmersiveModeState()
    val isUiVisible = immersiveModeState.isUiVisible
    val configuration = LocalConfiguration.current
    val isWideLandscape = configuration.screenWidthDp >= 640
    val sidebarWidth = if (configuration.screenWidthDp >= 800) 340.dp else 300.dp

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isCameraActive by rememberSaveable { mutableStateOf(true) }
    var autoPermissionRequested by rememberSaveable { mutableStateOf(false) }
    var permissionDeniedOnce by rememberSaveable { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var useFrontCamera by rememberSaveable { mutableStateOf(false) }
    var isLifecycleResumed by remember { mutableStateOf(true) }

    val cameraController = rememberScanCameraController()
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }

    val disableTorch: () -> Unit = {
        torchOn = false
        runCatching {
            val future = cameraController.enableTorch(false)
            future.addListener({ runCatching { future.get() } }, mainExecutor)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isLifecycleResumed = true
                    hasCameraPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                }

                Lifecycle.Event.ON_PAUSE -> {
                    isLifecycleResumed = false
                    disableTorch()
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            disableTorch()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        cameraError = false
        if (granted) {
            isCameraActive = true
        } else {
            permissionDeniedOnce = true
            isCameraActive = false
        }
    }

    LaunchedEffect(Unit) {
        if (isCameraActive && !hasCameraPermission && !autoPermissionRequested) {
            autoPermissionRequested = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val startCamera: () -> Unit = {
        cameraError = false
        if (hasCameraPermission) {
            isCameraActive = true
        } else {
            val showRationale = ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            if (permissionDeniedOnce && !showRationale) {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}"),
                        )
                    )
                }
            } else {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    LaunchedEffect(useFrontCamera) {
        val target = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val available = runCatching { cameraController.hasCamera(target) }.getOrDefault(false)
        if (available) {
            disableTorch()
            runCatching { cameraController.cameraSelector = target }
        } else if (useFrontCamera) {
            useFrontCamera = false
        }
    }

    val toggleTorch: () -> Unit = {
        val next = !torchOn
        torchOn = next
        runCatching {
            val future = cameraController.enableTorch(next)
            future.addListener({ runCatching { future.get() } }, mainExecutor)
        }
    }

    val imagePicker = rememberImagePicker(
        onSuccess = { uri: Uri ->
            component.decodeFromImage(
                image = uri,
                onFailure = {
                    AppToastHost.showToast(
                        message = context.getString(CoreR.string.no_barcode_found),
                        icon = Icons.Outlined.LineScan,
                    )
                },
            )
        },
    )

    var showHistorySheet by remember { mutableStateOf(false) }
    val showClearDialog = remember { mutableStateOf(false) }
    var recentExpanded by remember { mutableStateOf(false) }
    var sidebarQuery by rememberSaveable { mutableStateOf("") }

    var seenHitCount by remember { mutableIntStateOf(component.state.hitCount) }
    var hitTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(component.state.hitCount) {
        if (component.state.hitCount != seenHitCount) {
            seenHitCount = component.state.hitCount
            hitTrigger += 1
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val onCamera = isCameraActive && hasCameraPermission && !cameraError
    val allItems = remember(component.state.latest, component.state.history) {
        (listOfNotNull(component.state.latest) + component.state.history).distinctBy { it.entry.raw }
    }
    val selected = component.state.selected
    val isSeeking = onCamera && isLifecycleResumed && selected == null

    val onCopyText: (String) -> Unit = { text -> Clipboard.copy(text) }
    val openSystemBrowser: (ScanCodeHistoryItem) -> Unit = { item ->
        ActionUtils.openWebBrowser(activity, item.entry.raw)
    }

    val window = activity.window
    val bars = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    val darkThemeSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    DisposableEffect(bars, onCamera, darkThemeSurface) {
        val applyIcons: (WindowInsetsControllerCompat?) -> Unit = { controller ->
            val darkIcons = !onCamera && !darkThemeSurface
            controller?.isAppearanceLightStatusBars = darkIcons
            controller?.isAppearanceLightNavigationBars = darkIcons
        }
        val listener = WindowInsetsControllerCompat.OnControllableInsetsChangedListener { controller, _ ->
            applyIcons(controller)
        }
        bars?.addOnControllableInsetsChangedListener(listener)
        applyIcons(bars)
        onDispose {
            bars?.removeOnControllableInsetsChangedListener(listener)
            applyIcons(bars)
        }
    }
    SideEffect {
        val darkIcons = !onCamera && !darkThemeSurface
        if (bars != null && bars.isAppearanceLightStatusBars != darkIcons) {
            bars.isAppearanceLightStatusBars = darkIcons
        }
        if (bars != null && bars.isAppearanceLightNavigationBars != darkIcons) {
            bars.isAppearanceLightNavigationBars = darkIcons
        }
    }

    val defaultTopBarBottomPx = with(density) { WindowInsets.statusBars.getTop(density) } +
        with(density) { 64.dp.roundToPx() }
    val navBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    var bgTopInWindow by remember { mutableIntStateOf(0) }
    var contentTopInWindow by remember { mutableIntStateOf(0) }
    var bottomOverlayHeightPx by remember { mutableIntStateOf(0) }

    val measuredTopBarBottomPx = if (contentTopInWindow >= bgTopInWindow && contentTopInWindow > 0) {
        contentTopInWindow - bgTopInWindow
    } else {
        defaultTopBarBottomPx
    }
    val targetTopReserve = if (isUiVisible) {
        with(density) { measuredTopBarBottomPx.toDp() } + 16.dp
    } else {
        8.dp
    }
    val targetBottomReserve = if (isUiVisible) {
        with(density) { bottomOverlayHeightPx.toDp() }.coerceAtLeast(navBottomDp + 140.dp) + 14.dp
    } else {
        navBottomDp + 72.dp
    }
    val targetEndReserve = if (isWideLandscape && isUiVisible) sidebarWidth + 28.dp else 0.dp

    val topReserve by animateDpAsState(targetValue = targetTopReserve, animationSpec = tween(300), label = "cutoutTop")
    val bottomReserve by animateDpAsState(targetValue = targetBottomReserve, animationSpec = tween(300), label = "cutoutBottom")
    val endReserve by animateDpAsState(targetValue = targetEndReserve, animationSpec = tween(300), label = "cutoutEnd")

    BaseScreen(
        title = {
            Text(
                text = stringResource(CoreR.string.scan_code),
                style = MaterialTheme.typography.titleLargeEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        onGoBack = component.onGoBack,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = if (onCamera) Color.White else MaterialTheme.colorScheme.onSurface,
            navigationIconContentColor = if (onCamera) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            actionIconContentColor = if (onCamera) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        navigationIcon = {
            Box(modifier = Modifier.padding(start = 6.dp)) {
                ScanHudIconButton(
                    onClick = component.onGoBack,
                    icon = Icons.Outlined.LineChevronLeft,
                    contentDescription = stringResource(com.shifenmiao.core.R.string.back_button),
                    onCamera = onCamera,
                    iconSize = 24.dp,
                )
            }
        },
        actions = {
            Spacer(modifier = Modifier.width(4.dp))
            ScanHudIconButton(
                onClick = { showHistorySheet = true },
                icon = Icons.Outlined.LineHistory,
                contentDescription = stringResource(CoreR.string.scan_history),
                onCamera = onCamera,
            )
            if (onCamera) {
                Spacer(modifier = Modifier.width(6.dp))
                ScanHudIconButton(
                    onClick = { immersiveModeState.toggle() },
                    icon = Icons.Outlined.LineFullscreen,
                    contentDescription = stringResource(CoreR.string.scan_stage_immersive),
                    onCamera = true,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
        },
        backgroundImage = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .onGloballyPositioned { bgTopInWindow = it.boundsInWindow().top.roundToInt() }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            when {
                                !immersiveModeState.isUiVisible -> immersiveModeState.exitImmersive()
                                selected != null -> component.dismissSelectedResult()
                                else -> Unit
                            }
                        },
                    ),
            ) {
                if (onCamera) {
                    ScanCameraPreview(
                        controller = cameraController,
                        isSeeking = isSeeking,
                        onBarcodeDecoded = { component.onBarcodeDecoded(it) },
                        onCameraError = {
                            cameraError = true
                            isCameraActive = false
                            disableTorch()
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(maxOf(topReserve + 24.dp, 112.dp))
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.48f), Color.Black.copy(alpha = 0.16f), Color.Transparent)
                                )
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(bottomReserve + 24.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.24f), Color.Black.copy(alpha = 0.56f))
                                )
                            ),
                    )
                    ScanViewfinderOverlay(
                        isSeeking = isSeeking,
                        hitTrigger = hitTrigger,
                        topReserve = topReserve,
                        bottomReserve = bottomReserve,
                        endReserve = endReserve,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    StandbyLensBackdrop(modifier = Modifier.fillMaxSize())
                }
            }
        },
        showNavigationBarsPadding = false,
        consumeImeInsets = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onGloballyPositioned { contentTopInWindow = it.boundsInWindow().top.roundToInt() },
        ) {
            if (isWideLandscape) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (onCamera && selected == null && isUiVisible) {
                            CameraIdleDock(
                                onCamera = true,
                                useFrontCamera = useFrontCamera,
                                torchOn = torchOn,
                                isDecodingImage = component.state.isDecodingImage,
                                onToggleTorch = toggleTorch,
                                onSwitchCamera = { useFrontCamera = !useFrontCamera },
                                onPickImage = { imagePicker.pickImage() },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .onSizeChanged { bottomOverlayHeightPx = it.height },
                            )
                        } else if (!onCamera && selected == null && isUiVisible) {
                            StandbyLensCard(
                                hasCameraPermission = hasCameraPermission,
                                cameraError = cameraError,
                                isDecodingImage = component.state.isDecodingImage,
                                onStartCamera = startCamera,
                                onPickImage = { imagePicker.pickImage() },
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 20.dp)
                                    .widthIn(max = 360.dp)
                                    .fillMaxWidth(),
                            )
                        }
                        if (component.state.isDecodingImage) {
                            DecodingIndicator(modifier = Modifier.align(Alignment.TopCenter))
                        }
                    }

                    if (isUiVisible) {
                        GlassSurface(
                            modifier = Modifier
                                .width(sidebarWidth)
                                .fillMaxHeight()
                                .padding(top = 6.dp, end = 14.dp, bottom = 14.dp)
                                .imePadding()
                                .navigationBarsPadding(),
                            style = GlassStyle.None,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(28.dp),
                            borderWidth = 0.dp,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                            ) {
                                ScanHistoryListContent(
                                    items = allItems,
                                    selected = selected,
                                    query = sidebarQuery,
                                    onQueryChange = { sidebarQuery = it },
                                    onSelect = { component.selectResult(it) },
                                    onDeleteItem = { component.removeHistoryItem(it) },
                                    onClearAll = { showClearDialog.value = true },
                                    listModifier = Modifier.weight(1f),
                                    listBottomPadding = 8.dp,
                                    hasLeadingContent = selected != null,
                                    listHeader = {
                                        if (selected != null) {
                                            item(key = "scan_result_lead", contentType = "scan_result_lead") {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(bottom = 10.dp),
                                                ) {
                                                    ScanResultCardContent(
                                                        item = selected,
                                                        isCameraActive = isCameraActive,
                                                        compact = true,
                                                        onOpen = { component.openHistoryItem(selected) },
                                                        onOpenInBrowser = { openSystemBrowser(selected) },
                                                        onCopy = onCopyText,
                                                        onDismiss = { component.dismissSelectedResult() },
                                                        onResumeScan = { component.dismissSelectedResult() },
                                                    )
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            } else {
                if (isUiVisible) {
                    AnimatedContent(
                        targetState = selected,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .onSizeChanged { bottomOverlayHeightPx = it.height },
                        contentAlignment = Alignment.BottomCenter,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 4 }) togetherWith
                                (fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 4 })
                        },
                        label = "scanBottomResult",
                    ) { resultItem ->
                        if (resultItem != null) {
                            ScanResultBottomCard(
                                item = resultItem,
                                isCameraActive = isCameraActive,
                                allItems = allItems,
                                recentExpanded = recentExpanded,
                                onToggleRecent = { recentExpanded = !recentExpanded },
                                onOpen = { component.openHistoryItem(resultItem) },
                                onOpenInBrowser = { openSystemBrowser(resultItem) },
                                onCopy = onCopyText,
                                onDismiss = { component.dismissSelectedResult() },
                                onSelectRecent = { component.selectResult(it) },
                            )
                        } else if (onCamera) {
                            CameraIdleDock(
                                onCamera = true,
                                useFrontCamera = useFrontCamera,
                                torchOn = torchOn,
                                isDecodingImage = component.state.isDecodingImage,
                                onToggleTorch = toggleTorch,
                                onSwitchCamera = { useFrontCamera = !useFrontCamera },
                                onPickImage = { imagePicker.pickImage() },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (!onCamera && selected == null) {
                        StandbyLensCard(
                            hasCameraPermission = hasCameraPermission,
                            cameraError = cameraError,
                            isDecodingImage = component.state.isDecodingImage,
                            onStartCamera = startCamera,
                            onPickImage = { imagePicker.pickImage() },
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 24.dp)
                                .widthIn(max = 380.dp)
                                .fillMaxWidth(),
                        )
                    }
                }

                if (component.state.isDecodingImage) {
                    DecodingIndicator(modifier = Modifier.align(Alignment.TopCenter))
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                ImmersiveFadeContent(visible = !isUiVisible) {
                    GlassIconButton(
                        onClick = { immersiveModeState.exitImmersive() },
                        modifier = Modifier
                            .padding(bottom = 22.dp)
                            .size(46.dp),
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = CameraHudSurfaceSoft,
                            contentColor = Color.White,
                        ),
                        style = GlassStyle.None,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineFullscreenExit,
                            contentDescription = stringResource(CoreR.string.scan_stage_exit_immersive),
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }

    ScanHistorySheet(
        visible = showHistorySheet,
        items = allItems,
        selected = selected,
        onDismiss = { showHistorySheet = false },
        onSelect = { component.selectResult(it) },
        onDeleteItem = { component.removeHistoryItem(it) },
        onClearAll = { showClearDialog.value = true },
    )

    ClearHistoryConfirmDialog(
        showDialog = showClearDialog,
        onConfirm = component::clearHistory,
    )
}


@Composable
private fun ScanResultBottomCard(
    item: ScanCodeHistoryItem,
    isCameraActive: Boolean,
    allItems: List<ScanCodeHistoryItem>,
    recentExpanded: Boolean,
    onToggleRecent: () -> Unit,
    onOpen: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit,
    onSelectRecent: (ScanCodeHistoryItem) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp),
            style = GlassStyle.None,
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(28.dp),
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScanResultCardContent(
                    item = item,
                    isCameraActive = isCameraActive,
                    compact = false,
                    onOpen = onOpen,
                    onOpenInBrowser = onOpenInBrowser,
                    onCopy = onCopy,
                    onDismiss = onDismiss,
                    onResumeScan = onDismiss,
                )
                RecentResultsToggle(
                    count = allItems.size,
                    expanded = recentExpanded,
                    onToggle = onToggleRecent,
                )
                if (recentExpanded) {
                    allItems.filter { it.entry.raw != item.entry.raw }.take(3)
                        .forEach { recentItem ->
                            ScanHistoryRow(
                                item = recentItem,
                                selected = false,
                                onClick = { onSelectRecent(recentItem) },
                            )
                        }
                }
            }
        }
    }
}

@Composable
private fun DecodingIndicator(modifier: Modifier = Modifier) {
    GlassSurface(
        modifier = modifier.padding(top = 10.dp),
        style = GlassStyle.Thick,
        shape = CircleShape,
        borderWidth = 0.dp,
    ) {
        CircularProgressIndicator(
            modifier = Modifier
                .padding(10.dp)
                .size(20.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun StandbyLensCard(
    hasCameraPermission: Boolean,
    cameraError: Boolean,
    isDecodingImage: Boolean,
    onStartCamera: () -> Unit,
    onPickImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val subtitle = when {
        cameraError -> stringResource(CoreR.string.scan_stage_camera_unavailable)
        !hasCameraPermission -> stringResource(CoreR.string.scan_stage_permission_needed)
        else -> stringResource(CoreR.string.scan_stage_camera_standby_subtitle)
    }

    GlassSurface(
        modifier = modifier,
        style = GlassStyle.None,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(28.dp),
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = ScanLensLineIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(46.dp),
            )
            Text(
                text = stringResource(CoreR.string.scan_stage_camera_standby_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.size(4.dp))
            GlassButton(
                onClick = onStartCamera,
                shape = OneBoxDesignSystem.pillShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                containerAlpha = 1f,
                borderWidth = 0.dp,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineScan,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(CoreR.string.start_scanning),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                )
            }
            GlassTonalButton(
                onClick = onPickImage,
                enabled = !isDecodingImage,
                shape = OneBoxDesignSystem.pillShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                borderWidth = 0.dp,
                style = GlassStyle.Regular,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineImageSearch,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(CoreR.string.scan_stage_scan_from_image),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CameraIdleDock(
    onCamera: Boolean,
    useFrontCamera: Boolean,
    torchOn: Boolean,
    isDecodingImage: Boolean,
    onToggleTorch: () -> Unit,
    onSwitchCamera: () -> Unit,
    onPickImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "scanPulse")
    val dotAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scanDotAlpha",
    )

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassSurface(
            style = GlassStyle.None,
            color = CameraHudSurfaceSoft,
            shape = OneBoxDesignSystem.pillShape,
            borderWidth = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer { alpha = dotAlpha }
                        .background(Color.White, CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(CoreR.string.scan_stage_align_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScanHudIconButton(
                onClick = onToggleTorch,
                icon = if (torchOn) Icons.Outlined.LineFlashOn else Icons.Outlined.LineFlashOff,
                contentDescription = stringResource(CoreR.string.scan_stage_torch),
                onCamera = onCamera,
                active = torchOn,
                size = 52.dp,
                iconSize = 24.dp,
            )
            Spacer(modifier = Modifier.width(22.dp))
            GlassSurface(
                onClick = onPickImage,
                enabled = !isDecodingImage,
                shape = OneBoxDesignSystem.pillShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                style = GlassStyle.None,
                borderWidth = 0.dp,
                shadowElevation = 4.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineImageSearch,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(CoreR.string.scan_stage_scan_from_image),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                    )
                }
            }
            Spacer(modifier = Modifier.width(22.dp))
            ScanHudIconButton(
                onClick = onSwitchCamera,
                icon = Icons.Outlined.LineCameraswitch,
                contentDescription = stringResource(CoreR.string.scan_stage_switch_camera),
                onCamera = onCamera,
                size = 52.dp,
                iconSize = 24.dp,
            )
        }
    }
}

@Composable
private fun ScanHudIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    onCamera: Boolean,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    size: Dp = 46.dp,
    iconSize: Dp = 23.dp,
) {
    val colors = when {
        !onCamera -> IconButtonDefaults.iconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        active -> IconButtonDefaults.iconButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        else -> IconButtonDefaults.iconButtonColors(
            containerColor = CameraHudSurface,
            contentColor = Color.White,
        )
    }
    GlassIconButton(
        onClick = onClick,
        modifier = modifier.size(size),
        enabled = enabled,
        colors = colors,
        style = if (onCamera) GlassStyle.None else GlassStyle.Medium,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(iconSize),
            tint = when {
                !onCamera -> MaterialTheme.colorScheme.onSurfaceVariant
                active -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> Color.White
            },
        )
    }
}

@Composable
private fun RecentResultsToggle(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.LineHistory,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(CoreR.string.scan_stage_recent_count, count),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (expanded) Icons.Outlined.LineExpandLess else Icons.Outlined.LineExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
        )
    }
}
