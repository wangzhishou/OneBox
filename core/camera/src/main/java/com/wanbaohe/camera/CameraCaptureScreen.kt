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

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.camera.core.ImageCapture
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraswitch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCenterFocusStrong
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashAuto
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun CameraCaptureScreen(
    engine: CameraEngine,
    aspectRatio: CameraAspectRatio,
    flashMode: Int,
    showGrid: Boolean,
    soundEnabled: Boolean,
    isCapturing: Boolean,
    galleryEnabled: Boolean,
    captureFlashTick: Int,
    thumbnail: Bitmap?,
    onAspectRatioChange: (CameraAspectRatio) -> Unit,
    onFlashModeChange: (Int) -> Unit,
    onShowGridChange: (Boolean) -> Unit,
    onSoundTick: () -> Unit,
    onSoundClick: () -> Unit,
    onSwitchCamera: () -> Unit,
    onCapture: (Float?) -> Unit,
    onPickGallery: () -> Unit,
    onThumbnailClick: () -> Unit,
    onBack: () -> Unit,
    onError: (Throwable) -> Unit,
) {
    var immersive by rememberSaveable { mutableStateOf(false) }
    var switchQuarterTurns by remember { mutableIntStateOf(0) }
    val switchRotation by animateFloatAsState(
        targetValue = switchQuarterTurns * 180f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "switchRotation",
    )
    val switchIconModifier = Modifier.graphicsLayer { rotationZ = switchRotation }

    BackHandler(enabled = immersive) { immersive = false }

    val flashAlpha = remember { Animatable(0f) }
    LaunchedEffect(captureFlashTick) {
        if (captureFlashTick > 0) {
            flashAlpha.snapTo(0.55f)
            flashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 220))
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val density = LocalDensity.current
        val rootWpx = constraints.maxWidth.toFloat()
        val rootHpx = constraints.maxHeight.toFloat()
        val isLandscape = maxWidth > maxHeight
        val isFullBleed = immersive || aspectRatio == CameraAspectRatio.FULL_SCREEN

        var sensorAspect by remember { mutableFloatStateOf(if (isLandscape) 4f / 3f else 3f / 4f) }
        var cameraReady by remember { mutableStateOf(engine.hasCameraInfo) }
        LaunchedEffect(engine, isLandscape) {
            sensorAspect = engine.sensorAspectRatio(isLandscape)
            cameraReady = engine.hasCameraInfo
            while (!cameraReady) {
                delay(200)
                cameraReady = engine.hasCameraInfo
                if (cameraReady) sensorAspect = engine.sensorAspectRatio(isLandscape)
            }
        }

        val statusTopPx = WindowInsets.statusBars.getTop(density).toFloat()
        val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
        val topReservePx = statusTopPx + with(density) {
            (if (!immersive) (if (isLandscape) 66.dp else 68.dp) else 6.dp).toPx()
        }
        val bottomReservePx = navBottomPx + with(density) {
            if (immersive) 6.dp.toPx()
            else if (isLandscape) 54.dp.toPx()
            else 174.dp.toPx()
        }
        val rightReservePx = with(density) {
            if (immersive) 0.dp.toPx()
            else if (isLandscape) 108.dp.toPx()
            else 0.dp.toPx()
        }

        val cropRatio = if (isFullBleed) {
            rootWpx / rootHpx.coerceAtLeast(1f)
        } else {
            aspectRatio.resolveCropRatio(rootWpx, rootHpx)
        }
        val frameCropRatio = if (aspectRatio == CameraAspectRatio.ORIGINAL && !isFullBleed) {
            null
        } else {
            cropRatio
        }
        val displayFrameRatio = when {
            isFullBleed -> rootWpx / rootHpx.coerceAtLeast(1f)
            aspectRatio == CameraAspectRatio.ORIGINAL -> sensorAspect
            else -> cropRatio ?: sensorAspect
        }

        val availW = (rootWpx - rightReservePx).coerceAtLeast(1f)
        val availH = (rootHpx - topReservePx - bottomReservePx).coerceAtLeast(1f)
        val (frameW, frameH) = if (isFullBleed) {
            rootWpx to rootHpx
        } else {
            fitFrameSize(displayFrameRatio, availW, availH)
        }
        val leftPx = if (isFullBleed) 0f else ((availW - frameW) / 2f).roundToInt().toFloat()
        val topPx = if (isFullBleed) {
            0f
        } else {
            topReservePx + ((availH - frameH) / 2f).roundToInt().toFloat()
        }
        val frameWdp = with(density) { frameW.toDp() }
        val frameHdp = with(density) { frameH.toDp() }
        val offsetX = leftPx.roundToInt()
        val offsetY = topPx.roundToInt()
        val exportCropRatio = if (aspectRatio == CameraAspectRatio.ORIGINAL) null else frameCropRatio

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX, offsetY) }
                .size(frameWdp, frameHdp)
                .border(1.dp, Color.White.copy(alpha = 0.16f))
                .clipToBounds(),
        ) {
            CameraPreview(
                engine = engine,
                onError = onError,
                modifier = Modifier.fillMaxSize(),
            )
            CameraViewfinderOverlay(showGrid = showGrid && !isCapturing)
        }

        if (isFullBleed && !immersive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x73000000), Color.Transparent),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0x8C000000)),
                        ),
                    ),
            )
        }

        if (immersive) {
            SoundEffectOnInteraction(enabled = false) {
                GlassSurface(
                    onClick = { immersive = false },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 12.dp),
                    shape = CircleShape,
                    style = GlassStyle.None,
                    color = CameraHudContainerColor,
                    contentColor = Color.White,
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.camera_optics_exit_immersive),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !immersive,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = if (isLandscape) {
                Modifier.align(Alignment.TopStart)
            } else {
                Modifier.align(Alignment.TopCenter)
            },
        ) {
            if (isLandscape) {
                LandscapeTopBar(
                    flashMode = flashMode,
                    showGrid = showGrid,
                    soundEnabled = soundEnabled,
                    galleryEnabled = galleryEnabled,
                    zoomRatio = engine.zoomRatio,
                    onFlashCycle = { onSoundTick(); onFlashModeChange(nextFlashMode(flashMode)) },
                    onGridToggle = { onSoundTick(); onShowGridChange(!showGrid) },
                    onSoundClick = onSoundClick,
                    onPickGallery = onPickGallery,
                    onImmersive = { onSoundTick(); immersive = true },
                    onBack = onBack,
                    onResetZoom = { onSoundTick(); engine.resetZoom() },
                )
            } else {
                PortraitTopBar(
                    flashMode = flashMode,
                    showGrid = showGrid,
                    soundEnabled = soundEnabled,
                    galleryEnabled = galleryEnabled,
                    zoomRatio = engine.zoomRatio,
                    onFlashCycle = { onSoundTick(); onFlashModeChange(nextFlashMode(flashMode)) },
                    onGridToggle = { onSoundTick(); onShowGridChange(!showGrid) },
                    onSoundClick = onSoundClick,
                    onPickGallery = onPickGallery,
                    onImmersive = { onSoundTick(); immersive = true },
                    onBack = onBack,
                    onResetZoom = { onSoundTick(); engine.resetZoom() },
                )
            }
        }

        AnimatedVisibility(
            visible = !immersive,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = if (isLandscape) {
                Modifier.align(Alignment.BottomStart)
            } else {
                Modifier.align(Alignment.BottomCenter)
            },
        ) {
            if (isLandscape) {
                Box(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(start = 12.dp, bottom = 6.dp)
                        .widthIn(max = 360.dp),
                ) {
                    CameraRatioCapsule(
                        selected = aspectRatio,
                        enabled = !isCapturing,
                        onSelected = onAspectRatioChange,
                        onSoundTick = onSoundTick,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CameraRatioCapsule(
                        selected = aspectRatio,
                        enabled = !isCapturing,
                        onSelected = onAspectRatioChange,
                        onSoundTick = onSoundTick,
                    )
                    PortraitShutterRow(
                        isCapturing = isCapturing || !cameraReady,
                        galleryEnabled = galleryEnabled,
                        thumbnail = thumbnail,
                        switchIconModifier = switchIconModifier,
                        onSwitchClick = {
                            switchQuarterTurns++
                            onSwitchCamera()
                        },
                        onCapture = { onCapture(exportCropRatio) },
                        onPickGallery = onPickGallery,
                        onThumbnailClick = onThumbnailClick,
                    )
                }
            }
        }

        if (!immersive && isLandscape) {
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140)),
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(end = 12.dp)
                        .width(96.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CameraHudIconButton(
                        icon = Icons.Outlined.LineCameraswitch,
                        withDarkDisc = true,
                        contentDescription = stringResource(R.string.camera_optics_switch),
                        onClick = {
                            switchQuarterTurns++
                            onSwitchCamera()
                        },
                        enabled = !isCapturing,
                        iconSize = 24.dp,
                        iconModifier = switchIconModifier,
                    )
                    CameraShutterButton(
                        enabled = !isCapturing && cameraReady,
                        onClick = { onCapture(exportCropRatio) },
                        size = 78.dp,
                    )
                    CameraLastShotSlot(
                        thumbnail = thumbnail,
                        isCapturing = isCapturing,
                        galleryEnabled = galleryEnabled,
                        onThumbnailClick = onThumbnailClick,
                        onPickGallery = onPickGallery,
                    )
                }
            }
        }

        if (flashAlpha.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = flashAlpha.value)),
            )
        }
    }
}

private fun nextFlashMode(current: Int): Int = when (current) {
    ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
    ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
    else -> ImageCapture.FLASH_MODE_OFF
}

@Composable
private fun PortraitTopBar(
    flashMode: Int,
    showGrid: Boolean,
    soundEnabled: Boolean,
    galleryEnabled: Boolean,
    zoomRatio: Float,
    onFlashCycle: () -> Unit,
    onGridToggle: () -> Unit,
    onSoundClick: () -> Unit,
    onPickGallery: () -> Unit,
    onImmersive: () -> Unit,
    onBack: () -> Unit,
    onResetZoom: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CameraCapsule {
            CameraHudIconButton(
                icon = Icons.Outlined.LineClose,
                contentDescription = stringResource(R.string.camera_optics_back),
                onClick = onBack,
            )
            CameraHudIconButton(
                icon = Icons.Outlined.LineCenterFocusStrong,
                contentDescription = stringResource(R.string.camera_optics_immersive),
                onClick = onImmersive,
            )
        }

        if (zoomRatio > 1.01f) {
            ZoomReadoutChip(zoomRatio = zoomRatio, onReset = onResetZoom)
        }

        CameraCapsule {
            FlashHudButton(flashMode = flashMode, onClick = onFlashCycle)
            CameraHudIconButton(
                icon = if (showGrid) Icons.Outlined.LineGridOn else Icons.Outlined.LineGridOff,
                contentDescription = stringResource(
                    if (showGrid) R.string.camera_optics_grid_off else R.string.camera_optics_grid_on,
                ),
                onClick = onGridToggle,
                active = showGrid,
            )
            SoundHudButton(soundEnabled = soundEnabled, onClick = onSoundClick)
            if (galleryEnabled) {
                CameraHudIconButton(
                    icon = Icons.Outlined.LinePhotoLibrary,
                    contentDescription = stringResource(R.string.camera_optics_pick_gallery),
                    onClick = onPickGallery,
                )
            }
        }
    }
}

@Composable
private fun LandscapeTopBar(
    flashMode: Int,
    showGrid: Boolean,
    soundEnabled: Boolean,
    galleryEnabled: Boolean,
    zoomRatio: Float,
    onFlashCycle: () -> Unit,
    onGridToggle: () -> Unit,
    onSoundClick: () -> Unit,
    onPickGallery: () -> Unit,
    onImmersive: () -> Unit,
    onBack: () -> Unit,
    onResetZoom: () -> Unit,
) {
    Row(
        modifier = Modifier
            .statusBarsPadding()
            .padding(start = 12.dp, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CameraCapsule {
            CameraHudIconButton(
                icon = Icons.Outlined.LineClose,
                contentDescription = stringResource(R.string.camera_optics_back),
                onClick = onBack,
            )
            CameraHudIconButton(
                icon = Icons.Outlined.LineCenterFocusStrong,
                contentDescription = stringResource(R.string.camera_optics_immersive),
                onClick = onImmersive,
            )
            FlashHudButton(flashMode = flashMode, onClick = onFlashCycle)
            CameraHudIconButton(
                icon = if (showGrid) Icons.Outlined.LineGridOn else Icons.Outlined.LineGridOff,
                contentDescription = stringResource(
                    if (showGrid) R.string.camera_optics_grid_off else R.string.camera_optics_grid_on,
                ),
                onClick = onGridToggle,
                active = showGrid,
            )
            SoundHudButton(soundEnabled = soundEnabled, onClick = onSoundClick)
            if (galleryEnabled) {
                CameraHudIconButton(
                    icon = Icons.Outlined.LinePhotoLibrary,
                    contentDescription = stringResource(R.string.camera_optics_pick_gallery),
                    onClick = onPickGallery,
                )
            }
        }
        if (zoomRatio > 1.01f) {
            ZoomReadoutChip(zoomRatio = zoomRatio, onReset = onResetZoom)
        }
    }
}

@Composable
private fun FlashHudButton(flashMode: Int, onClick: () -> Unit) {
    CameraHudIconButton(
        icon = when (flashMode) {
            ImageCapture.FLASH_MODE_AUTO -> Icons.Outlined.LineFlashAuto
            ImageCapture.FLASH_MODE_ON -> Icons.Outlined.LineFlashOn
            else -> Icons.Outlined.LineFlashOff
        },
        contentDescription = stringResource(
            when (flashMode) {
                ImageCapture.FLASH_MODE_AUTO -> R.string.camera_optics_flash_auto
                ImageCapture.FLASH_MODE_ON -> R.string.camera_optics_flash_on
                else -> R.string.camera_optics_flash_off
            },
        ),
        onClick = onClick,
        active = flashMode != ImageCapture.FLASH_MODE_OFF,
    )
}

@Composable
private fun SoundHudButton(soundEnabled: Boolean, onClick: () -> Unit) {
    CameraHudIconButton(
        icon = if (soundEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
        contentDescription = stringResource(
            if (soundEnabled) R.string.camera_optics_sound_on else R.string.camera_optics_sound_off,
        ),
        onClick = onClick,
    )
}

@Composable
private fun ZoomReadoutChip(zoomRatio: Float, onReset: () -> Unit) {
    SoundEffectOnInteraction(enabled = false) {
        GlassSurface(
            onClick = onReset,
            shape = CircleShape,
            style = GlassStyle.None,
            color = CameraHudContainerColor,
            contentColor = Color.White,
            borderWidth = 0.dp,
        ) {
            Text(
                text = String.format(java.util.Locale.ROOT, "%.1f×", zoomRatio),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun PortraitShutterRow(
    isCapturing: Boolean,
    galleryEnabled: Boolean,
    thumbnail: Bitmap?,
    switchIconModifier: Modifier,
    onSwitchClick: () -> Unit,
    onCapture: () -> Unit,
    onPickGallery: () -> Unit,
    onThumbnailClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            CameraLastShotSlot(
                thumbnail = thumbnail,
                isCapturing = isCapturing,
                galleryEnabled = galleryEnabled,
                onThumbnailClick = onThumbnailClick,
                onPickGallery = onPickGallery,
            )
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            CameraShutterButton(
                enabled = !isCapturing,
                onClick = onCapture,
                size = 80.dp,
            )
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            CameraHudIconButton(
                icon = Icons.Outlined.LineCameraswitch,
                withDarkDisc = true,
                contentDescription = stringResource(R.string.camera_optics_switch),
                onClick = onSwitchClick,
                enabled = !isCapturing,
                iconSize = 25.dp,
                iconModifier = switchIconModifier,
            )
        }
    }
}

@Composable
private fun CameraLastShotSlot(
    thumbnail: Bitmap?,
    isCapturing: Boolean,
    galleryEnabled: Boolean,
    onThumbnailClick: () -> Unit,
    onPickGallery: () -> Unit,
) {
    val imageBitmap = remember(thumbnail) { thumbnail?.asImageBitmap() }
    when {
        imageBitmap != null -> {
            GlassSurface(
                onClick = onThumbnailClick,
                enabled = !isCapturing,
                modifier = Modifier.size(52.dp),
                shape = RoundedCornerShape(14.dp),
                color = CameraHudContainerColor,
                contentColor = Color.White,
                style = GlassStyle.None,
                borderWidth = 0.dp,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = stringResource(R.string.camera_optics_last_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        galleryEnabled -> {
            CameraHudIconButton(
                icon = Icons.Outlined.LinePhotoLibrary,
                withDarkDisc = true,
                contentDescription = stringResource(R.string.camera_optics_pick_gallery),
                onClick = onPickGallery,
                iconSize = 24.dp,
                iconModifier = Modifier,
            )
        }

        else -> {
            Box(modifier = Modifier.size(48.dp))
        }
    }
}
