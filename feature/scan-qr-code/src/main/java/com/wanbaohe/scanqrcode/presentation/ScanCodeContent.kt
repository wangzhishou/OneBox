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
import android.net.Uri
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePause
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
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
import com.wanbaohe.scanqrcode.presentation.audio.rememberScanStageSound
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

@Composable
fun ScanCodeContent(component: ScanCodeComponent) {
    val context = LocalContext.current
    val activity = LocalComponentActivity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val immersiveModeState = rememberImmersiveModeState()

    var soundEnabled by rememberSaveable { mutableStateOf(true) }
    val sound = rememberScanStageSound(enabled = soundEnabled)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isCameraActive by rememberSaveable { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var isLifecycleResumed by remember { mutableStateOf(true) }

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

                Lifecycle.Event.ON_PAUSE -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        cameraError = false
        if (granted) isCameraActive = true
    }

    val startCamera: () -> Unit = {
        if (hasCameraPermission) {
            cameraError = false
            isCameraActive = true
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val imagePicker = rememberImagePicker(
        onSuccess = { uri: Uri ->
            component.decodeFromImage(
                image = uri,
                onFailure = {
                    AppToastHost.showToast(
                        message = context.getString(CoreR.string.no_barcode_found),
                        icon = Icons.Outlined.LineQrScanner,
                    )
                    sound.playError()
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
            sound.playHit()
        }
    }

    LaunchedEffect(isCameraActive) {
        if (!isCameraActive) torchOn = false
    }

    val allItems = remember(component.state.latest, component.state.history) {
        (listOfNotNull(component.state.latest) + component.state.history).distinctBy { it.entry.raw }
    }
    val selected = component.state.selected
    val isSeeking = isCameraActive && isLifecycleResumed && selected == null && !cameraError

    val cameraController = rememberScanCameraController()
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }

    val toggleTorch: () -> Unit = {
        val next = !torchOn
        torchOn = next
        runCatching {
            val future = cameraController.enableTorch(next)
            future.addListener({ runCatching { future.get() } }, mainExecutor)
        }
        sound.playTick()
    }

    val pauseLens: () -> Unit = {
        isCameraActive = false
        runCatching { cameraController.enableTorch(false) }
    }

    val onCopyText: (String) -> Unit = { text -> Clipboard.copy(text) }
    val openSystemBrowser: (ScanCodeHistoryItem) -> Unit = { item ->
        ActionUtils.openWebBrowser(activity, item.entry.raw)
    }

    BaseScreen(
        title = { Text(stringResource(CoreR.string.scan_code)) },
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        consumeImeInsets = true,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            SoundEffectOnInteraction(enabled = false) {
                GlassIconButton(
                    onClick = {
                        val next = !soundEnabled
                        soundEnabled = next
                        sound.setEnabled(next)
                        if (next) sound.playTick()
                    },
                    colors = stageIconButtonColors(active = soundEnabled),
                ) {
                    Icon(
                        imageVector = if (soundEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
                        contentDescription = stringResource(CoreR.string.scan_stage_sound),
                    )
                }
            }
            GlassIconButton(
                onClick = { showHistorySheet = true },
                colors = stageIconButtonColors(active = false),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = stringResource(CoreR.string.scan_history),
                )
            }
            GlassIconButton(
                onClick = { component.onNavigate(Screen.ThemeSettings) },
                colors = stageIconButtonColors(active = false),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LinePaletteTools,
                    contentDescription = stringResource(CoreR.string.scan_stage_theme_settings),
                )
            }
        },
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val containerMaxWidth = maxWidth
            val wideLandscape = containerMaxWidth >= 640.dp && containerMaxWidth > maxHeight

            if (wideLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        var topHudHeightPx by remember { mutableIntStateOf(0) }
                        var bottomDockHeightPx by remember { mutableIntStateOf(0) }
                        val topReserve = with(density) { topHudHeightPx.toDp() }
                        val bottomReserve = with(density) {
                            if (selected == null) bottomDockHeightPx.toDp() else 20.dp
                        }

                        if (isCameraActive) {
                            CameraPreviewWithViewfinder(
                                controller = cameraController,
                                isSeeking = isSeeking,
                                hitTrigger = hitTrigger,
                                topReserve = topReserve,
                                bottomReserve = bottomReserve,
                                onBarcodeDecoded = { component.onBarcodeDecoded(it) },
                                onCameraError = {
                                    cameraError = true
                                    isCameraActive = false
                                },
                                )

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .onSizeChanged { topHudHeightPx = it.height },
                            ) {
                                if (immersiveModeState.isUiVisible) {
                                    CameraTopHud(
                                        isSeeking = isSeeking,
                                        torchOn = torchOn,
                                        onToggleTorch = toggleTorch,
                                        onPickImage = { imagePicker.pickImage() },
                                        onImmersive = { immersiveModeState.toggle() },
                                        onPauseLens = pauseLens,
                                    )
                                }
                            }

                            if (selected == null && immersiveModeState.isUiVisible) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .onSizeChanged { bottomDockHeightPx = it.height }
                                        .padding(bottom = 12.dp),
                                ) {
                                    CameraBottomIdleDock(
                                        isDecodingImage = component.state.isDecodingImage,
                                        onPickImage = { imagePicker.pickImage() },
                                    )
                                }
                            }
                        } else {
                            StandbyLensBackdrop(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { immersiveModeState.toggle() },
                                    )
                            )
                            if (immersiveModeState.isUiVisible) {
                                StandbyLensCard(
                                    hasCameraPermission = hasCameraPermission,
                                    cameraError = cameraError,
                                    isDecodingImage = component.state.isDecodingImage,
                                    onStartCamera = startCamera,
                                    onPickImage = { imagePicker.pickImage() },
                                    modifier = Modifier
                                        .padding(horizontal = 20.dp)
                                        .widthIn(max = 360.dp)
                                        .fillMaxWidth(),
                                )
                            }
                        }

                        if (component.state.isDecodingImage) {
                            DecodingIndicator(modifier = Modifier.align(Alignment.TopCenter))
                        }
                    }

                    if (immersiveModeState.isUiVisible) {
                        GlassSurface(
                            modifier = Modifier
                                .width(if (containerMaxWidth >= 800.dp) 340.dp else 300.dp)
                                .fillMaxHeight(),
                            style = GlassStyle.Thin,
                            shape = RoundedCornerShape(26.dp),
                            borderWidth = 0.dp,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding()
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
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    var topHudHeightPx by remember { mutableIntStateOf(0) }
                    var bottomOverlayHeightPx by remember { mutableIntStateOf(0) }
                    val topReserve = with(density) {
                        if (isCameraActive && immersiveModeState.isUiVisible) topHudHeightPx.toDp() else 0.dp
                    }
                    val bottomReserve = with(density) {
                        if (isCameraActive && immersiveModeState.isUiVisible) bottomOverlayHeightPx.toDp() else 0.dp
                    }

                    if (isCameraActive) {
                        CameraPreviewWithViewfinder(
                            controller = cameraController,
                            isSeeking = isSeeking,
                            hitTrigger = hitTrigger,
                            topReserve = topReserve,
                            bottomReserve = bottomReserve,
                            onBarcodeDecoded = { component.onBarcodeDecoded(it) },
                            onCameraError = {
                                cameraError = true
                                isCameraActive = false
                            },
                        )

                        if (immersiveModeState.isUiVisible) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .onSizeChanged { topHudHeightPx = it.height },
                            ) {
                                CameraTopHud(
                                    isSeeking = isSeeking,
                                    torchOn = torchOn,
                                    onToggleTorch = toggleTorch,
                                    onPickImage = { imagePicker.pickImage() },
                                    onImmersive = { immersiveModeState.toggle() },
                                    onPauseLens = pauseLens,
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onSizeChanged { bottomOverlayHeightPx = it.height },
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    if (selected != null) {
                                        GlassSurface(
                                            modifier = Modifier.fillMaxWidth(),
                                            style = GlassStyle.Regular,
                                            shape = RoundedCornerShape(26.dp),
                                            borderWidth = 0.dp,
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                ScanResultCardContent(
                                                    item = selected,
                                                    isCameraActive = isCameraActive,
                                                    compact = false,
                                                    onOpen = { component.openHistoryItem(selected) },
                                                    onOpenInBrowser = { openSystemBrowser(selected) },
                                                    onCopy = onCopyText,
                                                    onDismiss = { component.dismissSelectedResult() },
                                                    onResumeScan = { component.dismissSelectedResult() },
                                                )
                                                RecentResultsToggle(
                                                    count = allItems.size,
                                                    expanded = recentExpanded,
                                                    onToggle = { recentExpanded = !recentExpanded },
                                                )
                                                if (recentExpanded) {
                                                    allItems.filter { it.entry.raw != selected.entry.raw }.take(3)
                                                        .forEach { recentItem ->
                                                            ScanHistoryRow(
                                                                item = recentItem,
                                                                selected = false,
                                                                onClick = { component.selectResult(recentItem) },
                                                            )
                                                        }
                                                }
                                            }
                                        }
                                    } else {
                                        CameraBottomIdleDock(
                                            isDecodingImage = component.state.isDecodingImage,
                                            onPickImage = { imagePicker.pickImage() },
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        StandbyLensBackdrop(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { immersiveModeState.toggle() },
                                )
                        )
                        if (immersiveModeState.isUiVisible) {
                            if (selected != null) {
                                GlassSurface(
                                    modifier = Modifier
                                        .padding(horizontal = 20.dp)
                                        .fillMaxWidth(),
                                    style = GlassStyle.Regular,
                                    shape = RoundedCornerShape(28.dp),
                                    borderWidth = 0.dp,
                                ) {
                                    Box(modifier = Modifier.padding(16.dp)) {
                                        ScanResultCardContent(
                                            item = selected,
                                            isCameraActive = false,
                                            compact = false,
                                            onOpen = { component.openHistoryItem(selected) },
                                            onOpenInBrowser = { openSystemBrowser(selected) },
                                            onCopy = onCopyText,
                                            onDismiss = { component.dismissSelectedResult() },
                                            onResumeScan = { component.dismissSelectedResult() },
                                        )
                                    }
                                }
                            } else {
                                StandbyLensCard(
                                    hasCameraPermission = hasCameraPermission,
                                    cameraError = cameraError,
                                    isDecodingImage = component.state.isDecodingImage,
                                    onStartCamera = startCamera,
                                    onPickImage = { imagePicker.pickImage() },
                                    modifier = Modifier
                                        .padding(horizontal = 20.dp)
                                        .widthIn(max = 380.dp)
                                        .fillMaxWidth(),
                                )
                            }
                        }
                    }

                    if (component.state.isDecodingImage) {
                        DecodingIndicator(modifier = Modifier.align(Alignment.TopCenter))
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
private fun CameraPreviewWithViewfinder(
    controller: androidx.camera.view.LifecycleCameraController,
    isSeeking: Boolean,
    hitTrigger: Int,
    topReserve: Dp,
    bottomReserve: Dp,
    onBarcodeDecoded: (String) -> Unit,
    onCameraError: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(28.dp)),
    ) {
        ScanCameraPreview(
            controller = controller,
            isSeeking = isSeeking,
            onBarcodeDecoded = onBarcodeDecoded,
            onCameraError = onCameraError,
            modifier = Modifier.fillMaxSize(),
        )
        ScanViewfinderOverlay(
            isSeeking = isSeeking,
            hitTrigger = hitTrigger,
            bottomReserve = bottomReserve,
            topReserve = topReserve,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun DecodingIndicator(modifier: Modifier = Modifier) {
    GlassSurface(
        modifier = modifier.padding(top = 6.dp),
        style = GlassStyle.Regular,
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
        style = GlassStyle.Thin,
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
                modifier = Modifier.size(48.dp),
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
                borderWidth = 0.dp,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineQrScanner,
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
            SoundEffectOnInteraction(enabled = false) {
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
}

@Composable
private fun CameraTopHud(
    isSeeking: Boolean,
    torchOn: Boolean,
    onToggleTorch: () -> Unit,
    onPickImage: () -> Unit,
    onImmersive: () -> Unit,
    onPauseLens: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassSurface(
            style = GlassStyle.Thin,
            shape = OneBoxDesignSystem.pillShape,
            borderWidth = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = stringResource(
                        if (isSeeking) CoreR.string.scan_stage_seeking else CoreR.string.latest_scan_result
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        SoundEffectOnInteraction(enabled = false) {
            GlassIconButton(
                onClick = onToggleTorch,
                colors = stageIconButtonColors(active = torchOn, activeTintPrimary = true),
                style = GlassStyle.Regular,
            ) {
                Icon(
                    imageVector = if (torchOn) Icons.Outlined.LineFlashOn else Icons.Outlined.LineFlashOff,
                    contentDescription = stringResource(CoreR.string.scan_stage_torch),
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        SoundEffectOnInteraction(enabled = false) {
            GlassIconButton(
                onClick = onPickImage,
                colors = stageIconButtonColors(active = false),
                style = GlassStyle.Regular,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineImageSearch,
                    contentDescription = stringResource(CoreR.string.scan_stage_scan_from_image),
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        GlassIconButton(
            onClick = onImmersive,
            colors = stageIconButtonColors(active = false),
            style = GlassStyle.Regular,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineFullscreen,
                contentDescription = stringResource(CoreR.string.scan_stage_immersive),
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        GlassIconButton(
            onClick = onPauseLens,
            colors = stageIconButtonColors(active = false),
            style = GlassStyle.Regular,
        ) {
            Icon(
                imageVector = Icons.Outlined.LinePause,
                contentDescription = stringResource(CoreR.string.scan_stage_pause_lens),
            )
        }
    }
}

@Composable
private fun CameraBottomIdleDock(
    isDecodingImage: Boolean,
    onPickImage: () -> Unit,
) {
    GlassSurface(
        style = GlassStyle.Regular,
        shape = OneBoxDesignSystem.pillShape,
        borderWidth = 0.dp,
    ) {
        SoundEffectOnInteraction(enabled = false) {
            GlassButton(
                onClick = onPickImage,
                enabled = !isDecodingImage,
                shape = OneBoxDesignSystem.pillShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                borderWidth = 0.dp,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 11.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineImageSearch,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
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
private fun RecentResultsToggle(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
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
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun stageIconButtonColors(
    active: Boolean,
    activeTintPrimary: Boolean = false,
): IconButtonColors {
    val container = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val content = when {
        active && activeTintPrimary -> MaterialTheme.colorScheme.primary
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    return IconButtonDefaults.iconButtonColors(
        containerColor = container,
        contentColor = content,
    )
}
