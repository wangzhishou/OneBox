/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: ImageToolbox derivative, modified
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.asciiart.presentation.components

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFitScreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreenExit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.asciiart.data.AsciiStageRenderer
import com.wanbaohe.asciiart.presentation.audio.AsciiStageSound
import com.wanbaohe.asciiart.presentation.screenLogic.AsciiArtComponent
import com.wanbaohe.asciiart.presentation.stage.AsciiColorMode
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.math.sqrt

private data class StageCallbacks(
    val onEmptyTap: () -> Unit,
    val onArtTap: () -> Unit,
    val onLensStart: (Offset) -> Unit,
    val onLensMove: (Offset) -> Unit,
    val onLensEnd: () -> Unit,
    val onTransform: (Float, Offset) -> Unit,
)

@Composable
internal fun AsciiStageCanvas(
    component: AsciiArtComponent,
    sound: AsciiStageSound,
    soundEnabled: Boolean,
    showHud: Boolean,
    isImmersive: Boolean,
    onToggleSound: () -> Unit,
    onPickImage: () -> Unit,
    onEmptyTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sample = component.sampleGrid
    val source = component.sourceBitmap
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val onNavigate = LocalOnNavigate.current

    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val inkColors = remember(primary, onSurface, tertiary) {
        intArrayOf(primary.toArgb(), onSurface.toArgb(), tertiary.toArgb())
    }

    val chars = remember(sample, component.gradient, component.contrast, component.isInvertImage) {
        if (sample == null) null else component.mapCharacters(sample)
    }

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val colorMode = component.colorMode
    androidx.compose.runtime.LaunchedEffect(sample, chars, colorMode, inkColors) {
        if (sample == null || chars == null) {
            previewBitmap = null
            return@LaunchedEffect
        }
        val rendered = withContext(Dispatchers.Default) {
            AsciiStageRenderer.renderPreviewBitmap(
                sample = sample,
                chars = chars,
                colorMode = colorMode,
                inkColors = inkColors
            )
        }
        previewBitmap = rendered
    }

    val sourceImageBitmap = remember(source) { source?.asImageBitmap() }
    val previewImageBitmap = remember(previewBitmap) { previewBitmap?.asImageBitmap() }

    var zoom by remember { mutableStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val lensProgress = remember { Animatable(0f) }
    var lensCenter by remember { mutableStateOf(Offset.Zero) }
    var resetJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val resetView: () -> Unit = resetView@{
        resetJob?.cancel()
        val startScale = zoom
        val startPan = panOffset
        resetJob = scope.launch {
            animate(0f, 1f, animationSpec = tween(280, easing = FastOutSlowInEasing)) { f, _ ->
                zoom = startScale + (1f - startScale) * f
                panOffset = Offset(startPan.x * (1f - f), startPan.y * (1f - f))
            }
            zoom = 1f
            panOffset = Offset.Zero
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val topReserve = if (showHud) 62.dp else 16.dp
        val bottomReserve = if (showHud) 66.dp else 16.dp
        val sidePad = if (maxWidth > 600.dp) 24.dp else 14.dp
        val availW = (maxWidth - sidePad * 2).coerceAtLeast(40.dp)
        val availH = (maxHeight - topReserve - bottomReserve).coerceAtLeast(40.dp)
        val gridAspect = sample?.let { it.cols.toFloat() / it.rows.coerceAtLeast(1) } ?: 1.55f
        val (fitW, fitH) = if (availW / availH > gridAspect) {
            (availH * gridAspect) to availH
        } else {
            availW to (availW / gridAspect)
        }

        val artWpx = with(density) { fitW.toPx() }
        val artHpx = with(density) { fitH.toPx() }
        val artLeftPx = (constraints.maxWidth - artWpx) * 0.5f
        val topPx = with(density) { topReserve.toPx() }
        val bottomPx = with(density) { bottomReserve.toPx() }
        val artTopPx = ((constraints.maxHeight - topPx - bottomPx) * 0.5f + topPx - artHpx * 0.5f)
            .coerceIn(0f, (constraints.maxHeight - artHpx).coerceAtLeast(0f))
        val artRect = Rect(artLeftPx, artTopPx, artLeftPx + artWpx, artTopPx + artHpx)
        val currentArtRect by rememberUpdatedState(artRect)

        val maxLensRadiusPx = with(density) { 84.dp.toPx() }
        val lensDiameterPx = maxLensRadiusPx * 2f
        val touchSlopSq = with(density) { 12.dp.toPx().let { it * it } }

        val callbacks = rememberUpdatedState(
            StageCallbacks(
                onEmptyTap = onEmptyTap,
                onArtTap = {
                    if (zoom > 1.05f || (panOffset.x * panOffset.x + panOffset.y * panOffset.y) > 64f) resetView()
                },
                onLensStart = { pos ->
                    lensCenter = pos
                    scope.launch { lensProgress.animateTo(1f, tween(110)) }
                    sound.playLens()
                },
                onLensMove = { pos -> lensCenter = pos },
                onLensEnd = {
                    scope.launch {
                        lensProgress.animateTo(
                            0f,
                            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                },
                onTransform = { z, panDelta ->
                    val nextZoom = (zoom * z).coerceIn(1f, 6f)
                    zoom = nextZoom
                    panOffset = if (nextZoom <= 1.001f) {
                        Offset.Zero
                    } else {
                        panOffset + panDelta
                    }
                }
            )
        )

        // Thin glass stage frame (no opaque fill so global theme background breathes through).
        GlassSurface(
            modifier = Modifier
                .offset { IntOffset(artLeftPx.roundToInt(), artTopPx.roundToInt()) }
                .size(fitW, fitH),
            style = GlassStyle.Thin,
            shape = MaterialTheme.shapes.large,
            borderWidth = 0.5.dp,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.large)
            ) {
                val img = previewImageBitmap ?: return@Canvas
                withTransform({
                    translate(panOffset.x, panOffset.y)
                    scale(zoom, zoom, pivot = Offset(size.width * 0.5f, size.height * 0.5f))
                }) {
                    drawImage(
                        image = img,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(img.width, img.height),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                        filterQuality = FilterQuality.Low
                    )
                }
            }
        }

        // Lens + gesture overlay across the whole stage area.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val cb = callbacks.value
                        val startMs = SystemClock.uptimeMillis()
                        var maxMoveSq = 0f
                        var lastPos = down.position
                        var multiTouch = false
                        var lensActive = true
                        val prev = HashMap<PointerId, Offset>()
                        prev[down.id] = down.position

                        cb.onLensStart(down.position)
                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) {
                                if (lensActive) cb.onLensEnd()
                                val dt = SystemClock.uptimeMillis() - startMs
                                if (!multiTouch && dt < 260L && maxMoveSq < touchSlopSq) {
                                    if (!currentArtRect.contains(lastPos)) {
                                        cb.onEmptyTap()
                                    } else {
                                        cb.onArtTap()
                                    }
                                }
                                break
                            }

                            if (pressed.size >= 2) {
                                multiTouch = true
                                if (lensActive) {
                                    cb.onLensEnd()
                                    lensActive = false
                                }
                                val p0 = pressed[0]
                                val p1 = pressed[1]
                                val prev0 = prev[p0.id]
                                val prev1 = prev[p1.id]
                                if (prev0 != null && prev1 != null) {
                                    val curDx = p0.position.x - p1.position.x
                                    val curDy = p0.position.y - p1.position.y
                                    val oldDx = prev0.x - prev1.x
                                    val oldDy = prev0.y - prev1.y
                                    val curDist = sqrt(curDx * curDx + curDy * curDy)
                                    val oldDist = sqrt(oldDx * oldDx + oldDy * oldDy)
                                    val factor = if (oldDist > 8f) (curDist / oldDist).coerceIn(0.75f, 1.35f) else 1f
                                    val cx = (p0.position.x + p1.position.x) * 0.5f
                                    val cy = (p0.position.y + p1.position.y) * 0.5f
                                    val ocx = (prev0.x + prev1.x) * 0.5f
                                    val ocy = (prev0.y + prev1.y) * 0.5f
                                    cb.onTransform(factor, Offset(cx - ocx, cy - ocy))
                                }
                                pressed.forEach { ch ->
                                    prev[ch.id] = ch.position
                                    ch.consume()
                                }
                            } else {
                                val ch = pressed.first()
                                val dx = ch.position.x - lastPos.x
                                val dy = ch.position.y - lastPos.y
                                maxMoveSq = maxOf(maxMoveSq, dx * dx + dy * dy)
                                lastPos = ch.position
                                prev[ch.id] = ch.position
                                if (!multiTouch) {
                                    cb.onLensMove(ch.position)
                                } else {
                                    cb.onTransform(1f, Offset(dx, dy))
                                }
                                ch.consume()
                            }
                        }
                    }
                }
        ) {
            val progress = lensProgress.value
            val src = source
            val srcImg = sourceImageBitmap
            if (progress > 0.01f && src != null && srcImg != null) {
                val radius = maxLensRadiusPx * progress
                val center = Offset(
                    lensCenter.x.coerceIn(radius * 0.35f, size.width - radius * 0.35f),
                    lensCenter.y.coerceIn(radius * 0.35f, size.height - radius * 0.35f)
                )
                val rect = currentArtRect
                val centerScreen = Offset(rect.left + rect.width * 0.5f, rect.top + rect.height * 0.5f)
                val localInArt = Offset(
                    ((center.x - panOffset.x - centerScreen.x) / zoom) + centerScreen.x - rect.left,
                    ((center.y - panOffset.y - centerScreen.y) / zoom) + centerScreen.y - rect.top
                )
                val u = (localInArt.x / rect.width).coerceIn(0f, 1f)
                val v = (localInArt.y / rect.height).coerceIn(0f, 1f)
                val srcW = src.width
                val srcH = src.height
                // Screen scale relative to original bitmap at current art width.
                val screenPerSrcPx = (rect.width * zoom) / srcW.toFloat()
                val srcPatch = (lensDiameterPx / (screenPerSrcPx * 2.6f)).coerceIn(16f, srcW.toFloat().coerceAtMost(srcH.toFloat()))
                val srcSize = srcPatch.roundToInt().coerceIn(8, minOf(srcW, srcH))
                val srcLeft = (u * srcW - srcSize * 0.5f).roundToInt().coerceIn(0, (srcW - srcSize).coerceAtLeast(0))
                val srcTop = (v * srcH - srcSize * 0.5f).roundToInt().coerceIn(0, (srcH - srcSize).coerceAtLeast(0))

                val lensPath = androidx.compose.ui.graphics.Path().apply {
                    addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
                }
                clipPath(lensPath) {
                    drawImage(
                        image = srcImg,
                        srcOffset = IntOffset(srcLeft, srcTop),
                        srcSize = IntSize(srcSize, srcSize),
                        dstOffset = IntOffset((center.x - radius).roundToInt(), (center.y - radius).roundToInt()),
                        dstSize = IntSize((radius * 2f).roundToInt(), (radius * 2f).roundToInt()),
                        filterQuality = FilterQuality.None
                    )
                    drawCircle(
                        color = surfaceColor,
                        radius = radius,
                        center = center,
                        style = Stroke(width = with(density) { 5.dp.toPx() })
                    )
                }
                drawCircle(
                    color = primary,
                    radius = radius + with(density) { 2.dp.toPx() },
                    center = center,
                    style = Stroke(width = with(density) { 2.dp.toPx() })
                )
                drawCircle(
                    color = surfaceColor,
                    radius = radius - with(density) { 3.dp.toPx() },
                    center = center,
                    style = Stroke(width = with(density) { 1.dp.toPx() })
                )
                // Four subtle cardinal ticks on the lens bezel.
                val tick = with(density) { 7.dp.toPx() }
                val ringInset = with(density) { 10.dp.toPx() }
                val innerR = radius - ringInset
                drawLine(primary, Offset(center.x - innerR, center.y), Offset(center.x - innerR + tick, center.y), strokeWidth = 2.dp.toPx())
                drawLine(primary, Offset(center.x + innerR - tick, center.y), Offset(center.x + innerR, center.y), strokeWidth = 2.dp.toPx())
                drawLine(primary, Offset(center.x, center.y - innerR), Offset(center.x, center.y - innerR + tick), strokeWidth = 2.dp.toPx())
                drawLine(primary, Offset(center.x, center.y + innerR - tick), Offset(center.x, center.y + innerR), strokeWidth = 2.dp.toPx())
            }
        }

        if (sample == null || previewBitmap == null) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .offset { IntOffset((artLeftPx + artWpx * 0.5f - 32.dp.toPx()).roundToInt(), (artTopPx + artHpx * 0.5f - 32.dp.toPx()).roundToInt()) },
                contentAlignment = Alignment.Center
            ) {
                EnhancedLoadingIndicator()
            }
        }

        if (showHud && sample != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassSurface(
                    style = GlassStyle.Thin,
                    shape = CircleShape,
                    borderWidth = 0.5.dp
                ) {
                    SoundEffectOnInteraction(enabled = false) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            ColorModePill(
                                selected = colorMode == AsciiColorMode.ThemeInk,
                                label = stringResource(CoreRes.string.ui_ascii_stage_mode_ink),
                                onClick = {
                                    component.setColorMode(AsciiColorMode.ThemeInk)
                                    sound.playTick()
                                }
                            )
                            ColorModePill(
                                selected = colorMode == AsciiColorMode.OriginalColor,
                                label = stringResource(CoreRes.string.ui_ascii_stage_mode_color),
                                onClick = {
                                    component.setColorMode(AsciiColorMode.OriginalColor)
                                    sound.playTick()
                                }
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        onClick = {
                            resetView()
                            sound.playTick()
                        },
                        modifier = Modifier.size(36.dp),
                        style = GlassStyle.Thin,
                        glassBorderWidth = 0.5.dp
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineFitScreen,
                            contentDescription = stringResource(CoreRes.string.ui_ascii_stage_reset_view),
                            modifier = Modifier.size(18.dp),
                            tint = onSurfaceVariant
                        )
                    }
                    GlassIconButton(
                        onClick = onPickImage,
                        modifier = Modifier.size(36.dp),
                        style = GlassStyle.Thin,
                        glassBorderWidth = 0.5.dp
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineImage,
                            contentDescription = stringResource(CoreRes.string.ui_ascii_stage_change_image),
                            modifier = Modifier.size(18.dp),
                            tint = onSurfaceVariant
                        )
                    }
                    GlassIconButton(
                        onClick = { onNavigate(Screen.ThemeSettings) },
                        modifier = Modifier.size(36.dp),
                        style = GlassStyle.Thin,
                        glassBorderWidth = 0.5.dp
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineTheme,
                            contentDescription = stringResource(CoreRes.string.ui_ascii_stage_theme),
                            modifier = Modifier.size(18.dp),
                            tint = onSurfaceVariant
                        )
                    }
                    SoundEffectOnInteraction(enabled = false) {
                        GlassIconButton(
                            onClick = onToggleSound,
                            modifier = Modifier.size(36.dp),
                            style = GlassStyle.Thin,
                            glassBorderWidth = 0.5.dp
                        ) {
                            Icon(
                                imageVector = if (soundEnabled) CoreIcons.Outlined.LineVolumeUp else CoreIcons.Outlined.LineVolumeOff,
                                contentDescription = stringResource(
                                    if (soundEnabled) CoreRes.string.ui_ascii_stage_sound_on
                                    else CoreRes.string.ui_ascii_stage_sound_off
                                ),
                                modifier = Modifier.size(18.dp),
                                tint = if (soundEnabled) primary else onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GlassSurface(style = GlassStyle.Thin, shape = CircleShape, borderWidth = 0.dp) {
                    Text(
                        text = stringResource(CoreRes.string.ui_ascii_stage_grid_badge, sample.cols, sample.rows),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                if (!isImmersive && zoom <= 1.02f) {
                    Text(
                        text = stringResource(CoreRes.string.ui_ascii_stage_lens_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariant,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        if (isImmersive) {
            SoundEffectOnInteraction(enabled = false) {
                GlassIconButton(
                    onClick = {
                        resetView()
                        onEmptyTap()
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                        .size(36.dp),
                    style = GlassStyle.Thin,
                    glassBorderWidth = 0.5.dp
                ) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineFullscreenExit,
                        contentDescription = stringResource(CoreRes.string.ui_ascii_stage_immersive),
                        modifier = Modifier.size(18.dp),
                        tint = onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ColorModePill(
    selected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    val shape = CircleShape
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
