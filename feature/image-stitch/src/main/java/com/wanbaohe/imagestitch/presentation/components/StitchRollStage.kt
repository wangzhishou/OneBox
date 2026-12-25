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
 */

package com.wanbaohe.imagestitch.presentation.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDragHandle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLineWeight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMovie
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStraighten
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTexture
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.imagestitch.R as StitchR
import com.t8rin.imagetoolbox.core.resources.R as StageRes
import com.wanbaohe.imagestitch.domain.StitchMode
import com.wanbaohe.imagestitch.domain.StitchSeamStyle
import com.wanbaohe.imagestitch.presentation.audio.StitchSoundCue
import com.wanbaohe.imagestitch.presentation.audio.StitchStageSound
import com.wanbaohe.imagestitch.presentation.screenLogic.ImageStitchingComponent

@Composable
fun stitchSeamStyleLabel(style: StitchSeamStyle): String = stringResource(
    when (style) {
        StitchSeamStyle.SEAMLESS -> StageRes.string.stitch_stage_seamless
        StitchSeamStyle.BREATHING -> StageRes.string.stitch_stage_breathing
        StitchSeamStyle.FILM -> StageRes.string.stitch_stage_film
        StitchSeamStyle.LINE -> StageRes.string.stitch_stage_line
    }
)

@Composable
internal fun stitchSeamIcon(style: StitchSeamStyle) = when (style) {
    StitchSeamStyle.SEAMLESS -> CoreIcons.Outlined.LineStraighten
    StitchSeamStyle.BREATHING -> CoreIcons.Outlined.LineTexture
    StitchSeamStyle.FILM -> CoreIcons.Outlined.LineMovie
    StitchSeamStyle.LINE -> CoreIcons.Outlined.LineLineWeight
}

@Composable
private fun rememberStitchThumb(component: ImageStitchingComponent, uriString: String): Bitmap? {
    val bmp by produceState<Bitmap?>(initialValue = null, key1 = uriString) {
        value = component.loadThumbnail(android.net.Uri.parse(uriString))
    }
    return bmp
}

@Composable
fun StitchRollStage(
    component: ImageStitchingComponent,
    onCanvasTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uris = component.uris.orEmpty()
    val params = component.combiningParams
    val mode = params.stitchMode
    val isHorizontalStrip = mode is StitchMode.Horizontal
    val isGrid = mode.gridCellsCount() > 0

    val bandColor = MaterialTheme.colorScheme.surfaceContainer
    val holeColor = MaterialTheme.colorScheme.onSurfaceVariant
    val lineColor = MaterialTheme.colorScheme.primary
    val stripBg = if (params.backgroundColor != 0) Color(params.backgroundColor) else Color.Transparent

    var selectedUri by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedIndex = uris.indexOfFirst { it.toString() == selectedUri }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCanvasTap,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isGrid -> StitchGridRoll(
                component = component,
                urisStrings = uris.map { it.toString() },
                columns = mode.gridCellsCount().coerceAtLeast(1),
                isHorizontalGrid = mode is StitchMode.Grid.Horizontal,
                selectedIndex = selectedIndex,
                onSelectIndex = { selectedUri = uris.getOrNull(it)?.toString() },
            )

            else -> {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val density = LocalDensity.current
                    val verticalMarginPx = with(density) { 24.dp.roundToPx() }
                    val gapPx = params.effectiveSpacingPx()
                    val exportW = component.effectiveExportSize.width.coerceAtLeast(1)
                    val exportH = component.effectiveExportSize.height.coerceAtLeast(1)

                    if (isHorizontalStrip) {
                        val cardHeightPx = with(density) { maxHeight.roundToPx() - verticalMarginPx * 2 - 56 }.coerceAtLeast(120)
                        val cardHeightDp = with(density) { cardHeightPx.toDp() }
                        val previewScale = cardHeightPx.toFloat() / exportH.toFloat().coerceAtLeast(1f)
                        val scaledGapDp = with(density) { (if (params.isAutoDedupActive()) 0f else gapPx * previewScale).toDp() }
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            uris.forEachIndexed { index, uri ->
                                key(uri.toString()) {
                                    val bmp = rememberStitchThumb(component, uri.toString())
                                    val aspect = if (bmp != null) bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat() else 1.333f
                                    val cardWidthDp = with(density) { (cardHeightPx * aspect).toDp() }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.width(cardWidthDp),
                                    ) {
                                        Box {
                                            StripPaperCard(
                                                bitmap = bmp,
                                                index = index,
                                                total = uris.size,
                                                widthDp = cardWidthDp,
                                                heightDp = cardHeightDp,
                                                isSelected = selectedIndex == index,
                                                onSelect = { selectedUri = uri.toString() },
                                                onMove = { from, to -> component.moveImage(from, to) },
                                                isHorizontal = true,
                                                modifier = Modifier,
                                            )
                                        }
                                    }
                                }
                                if (index < uris.lastIndex && !(params.isAutoDedupActive())) {
                                    Box(
                                        modifier = Modifier.width(scaledGapDp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        SeamDecorationCanvas(
                                            style = params.seamStyle,
                                            isHorizontal = true,
                                            bandColor = bandColor,
                                            holeColor = holeColor,
                                            lineColor = lineColor,
                                            modifier = Modifier.matchParentSize(),
                                        )
                                        SoundEffectOnInteraction(enabled = false) {
                                            GlassFilterChip(
                                                selected = false,
                                                onClick = {
                                                    component.cycleSeamStyle()
                                                    StitchStageSound.play(StitchSoundCue.SEAM_TICK)
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = stitchSeamIcon(params.seamStyle),
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = "${stringResource(StageRes.string.stitch_stage_seam_label, index + 1)} · ${stitchSeamStyleLabel(params.seamStyle)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                                style = GlassStyle.Regular,
                                                modifier = Modifier
                                                    .requiredWidth(124.dp)
                                                    .testTag("stitch_seam_handle_$index"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val stageWidthDp = (maxWidth - 56.dp).coerceAtLeast(120.dp)
                        val stageWidthPx = with(density) { stageWidthDp.roundToPx() }
                        // Estimate preview scale from badge export width for exact px gap mapping on stage
                        val previewScale = stageWidthPx.toFloat() / exportW.toFloat().coerceAtLeast(1f)
                        val scaledGapDp = with(density) { (if (params.isAutoDedupActive()) 0f else gapPx * previewScale).toDp() }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(stageWidthDp)
                                    .background(stripBg, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 0.dp),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    uris.forEachIndexed { index, uri ->
                                        key(uri.toString()) {
                                            val bmp = rememberStitchThumb(component, uri.toString())
                                            val aspect = if (bmp != null) bmp.height.toFloat() / bmp.width.coerceAtLeast(1).toFloat() else 0.75f
                                            val itemHeightDp = with(density) { (stageWidthPx * aspect).toDp() }
                                            StripPaperCard(
                                                bitmap = bmp,
                                                index = index,
                                                total = uris.size,
                                                widthDp = stageWidthDp,
                                                heightDp = itemHeightDp,
                                                isSelected = selectedIndex == index,
                                                onSelect = { selectedUri = uri.toString() },
                                                onMove = { from, to -> component.moveImage(from, to) },
                                                isHorizontal = false,
                                            )
                                            if (index < uris.lastIndex) {
                                                if (params.isAutoDedupActive()) {
                                                    Spacer(Modifier.height(0.dp))
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(scaledGapDp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        SeamDecorationCanvas(
                                                            style = params.seamStyle,
                                                            isHorizontal = false,
                                                            bandColor = bandColor,
                                                            holeColor = holeColor,
                                                            lineColor = lineColor,
                                                            modifier = Modifier.matchParentSize(),
                                                        )
                                                        SoundEffectOnInteraction(enabled = false) {
                                                            GlassFilterChip(
                                                                selected = params.seamStyle != StitchSeamStyle.SEAMLESS,
                                                                onClick = {
                                                                    component.cycleSeamStyle()
                                                                    StitchStageSound.play(StitchSoundCue.SEAM_TICK)
                                                                },
                                                                leadingIcon = {
                                                                    Icon(
                                                                        imageVector = stitchSeamIcon(params.seamStyle),
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(14.dp),
                                                                    )
                                                                },
                                                                label = {
                                                                    Text(
                                                                        text = "${stringResource(StageRes.string.stitch_stage_seam_label, index + 1)} · ${stitchSeamStyleLabel(params.seamStyle)}",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                    )
                                                                },
                                                                style = GlassStyle.Medium,
                                                                modifier = Modifier
                                                                    .requiredHeight(32.dp)
                                                                    .testTag("stitch_seam_handle_$index"),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (params.isAutoDedupActive()) {
                                Text(
                                    text = stringResource(StageRes.string.stitch_stage_dedup_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedIndex in uris.indices && !isGrid) {
            GlassSurface(
                style = GlassStyle.Regular,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .testTag("stitch_selected_actions_bar"),
            ) {
                SelectedItemActions(
                    index = selectedIndex,
                    total = uris.size,
                    isHorizontal = isHorizontalStrip,
                    onMovePrev = { component.moveImage(selectedIndex, selectedIndex - 1) },
                    onMoveNext = { component.moveImage(selectedIndex, selectedIndex + 1) },
                    onRemove = {
                        component.removeImageAt(selectedIndex)
                        selectedUri = null
                    },
                )
            }
        }
    }
}

@Composable
private fun StripPaperCard(
    bitmap: Bitmap?,
    index: Int,
    total: Int,
    widthDp: androidx.compose.ui.unit.Dp,
    heightDp: androidx.compose.ui.unit.Dp,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onMove: (Int, Int) -> Unit,
    isHorizontal: Boolean,
    modifier: Modifier = Modifier,
) {
    val currentIndex by rememberUpdatedState(index)
    val lastIndex by rememberUpdatedState(total - 1)
    var localDragOffset by remember(bitmap) { mutableFloatStateOf(0f) }
    var isDragging by remember(bitmap) { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .width(widthDp)
            .height(heightDp)
            .graphicsLayer {
                if (isHorizontal) {
                    translationX = localDragOffset
                } else {
                    translationY = localDragOffset
                }
                val s = if (isDragging) 1.03f else 1f
                scaleX = s
                scaleY = s
                alpha = if (isDragging) 0.92f else 1f
            }
            .shadow(if (isDragging) 12.dp else 3.dp, cardShape, clip = false)
            .clip(cardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSelect,
            )
            .pointerInput(isHorizontal) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        isDragging = true
                        localDragOffset = 0f
                        StitchStageSound.play(StitchSoundCue.PAPER_FLIP)
                    },
                    onDragEnd = {
                        isDragging = false
                        localDragOffset = 0f
                        StitchStageSound.play(StitchSoundCue.PAPER_DROP)
                    },
                    onDragCancel = {
                        isDragging = false
                        localDragOffset = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val delta = if (isHorizontal) dragAmount.x else dragAmount.y
                        localDragOffset += delta
                        val extent = (if (isHorizontal) size.width else size.height).toFloat().coerceAtLeast(1f)
                        val threshold = extent * 0.55f
                        when {
                            localDragOffset > threshold && currentIndex < lastIndex -> {
                                onMove(currentIndex, currentIndex + 1)
                                localDragOffset -= threshold
                            }
                            localDragOffset < -threshold && currentIndex > 0 -> {
                                onMove(currentIndex, currentIndex - 1)
                                localDragOffset += threshold
                            }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = stringResource(StageRes.string.stitch_stage_item_desc, index + 1, total),
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Corner order badge & subtle grip
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .clip(RoundedCornerShape(50))
                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
            Text(
                text = "${index + 1}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(3.dp),
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LineDragHandle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun SelectedItemActions(
    index: Int,
    total: Int,
    isHorizontal: Boolean,
    onMovePrev: () -> Unit,
    onMoveNext: () -> Unit,
    onRemove: () -> Unit,
) {
    SoundEffectOnInteraction(enabled = false) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(vertical = 4.dp)
                .testTag("stitch_selected_actions_$index"),
        ) {
            GlassIconButton(
                onClick = {
                    onMovePrev()
                    StitchStageSound.play(StitchSoundCue.SEAM_TICK)
                },
                enabled = index > 0,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = if (isHorizontal) CoreIcons.Outlined.LineChevronLeft else CoreIcons.Outlined.LineKeyboardArrowUp,
                    contentDescription = stringResource(StageRes.string.stitch_stage_move_prev, index + 1),
                    modifier = Modifier.size(18.dp),
                )
            }
            GlassIconButton(
                onClick = {
                    onMoveNext()
                    StitchStageSound.play(StitchSoundCue.SEAM_TICK)
                },
                enabled = index < total - 1,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = if (isHorizontal) CoreIcons.Outlined.LineChevronRight else CoreIcons.Outlined.LineKeyboardArrowDown,
                    contentDescription = stringResource(StageRes.string.stitch_stage_move_next, index + 1),
                    modifier = Modifier.size(18.dp),
                )
            }
            GlassIconButton(
                onClick = {
                    onRemove()
                    StitchStageSound.play(StitchSoundCue.PAPER_DROP)
                },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineDeleteOutline,
                    contentDescription = stringResource(StageRes.string.stitch_stage_remove, index + 1),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun StitchGridRoll(
    component: ImageStitchingComponent,
    urisStrings: List<String>,
    columns: Int,
    isHorizontalGrid: Boolean,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
) {
    val gapDp = (component.combiningParams.spacing.coerceAtLeast(0).toFloat() / 6f).coerceIn(2f, 24f).dp
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val rows = (urisStrings.size + columns - 1) / columns
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gapDp),
                ) {
                    for (c in 0 until columns) {
                        val idx = r * columns + c
                        if (idx < urisStrings.size) {
                            key(urisStrings[idx]) {
                                val bmp = rememberStitchThumb(component, urisStrings[idx])
                                val aspect = if (bmp != null) bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat() else 1f
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(aspect)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { onSelectIndex(idx) },
                                        ),
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = stringResource(StageRes.string.stitch_stage_item_desc, idx + 1, urisStrings.size),
                                            contentScale = ContentScale.FillBounds,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(gapDp))
            }
            if (selectedIndex in urisStrings.indices) {
                SelectedItemActions(
                    index = selectedIndex,
                    total = urisStrings.size,
                    isHorizontal = true,
                    onMovePrev = { component.moveImage(selectedIndex, selectedIndex - 1) },
                    onMoveNext = { component.moveImage(selectedIndex, selectedIndex + 1) },
                    onRemove = { component.removeImageAt(selectedIndex) },
                )
            }
        }
    }
}

@Composable
private fun SeamDecorationCanvas(
    style: StitchSeamStyle,
    isHorizontal: Boolean,
    bandColor: Color,
    holeColor: Color,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (style != StitchSeamStyle.FILM && style != StitchSeamStyle.LINE) return@Canvas
        val thickness = if (isHorizontal) size.width else size.height
        val along = if (isHorizontal) size.height else size.width
        when (style) {
            StitchSeamStyle.FILM -> {
                drawRect(color = bandColor)
                if (along < thickness) return@Canvas
                val holeThickness = thickness * 0.46f
                val holeLength = holeThickness * 0.78f
                val pitch = holeLength * 2.05f
                val count = (along / pitch).toInt().coerceAtLeast(1)
                val spanUsed = (count - 1) * pitch + holeLength
                val marginStart = ((along - spanUsed) / 2f).coerceAtLeast(2f)
                val bandCenter = thickness / 2f
                val rx = thickness * 0.12f
                for (k in 0 until count) {
                    val start = marginStart + k * pitch
                    if (start + holeLength > along - 1f) break
                    val topLeft = if (isHorizontal) {
                        Offset(bandCenter - holeThickness / 2f, start)
                    } else {
                        Offset(start, bandCenter - holeThickness / 2f)
                    }
                    val sz = if (isHorizontal) {
                        Size(holeThickness, holeLength)
                    } else {
                        Size(holeLength, holeThickness)
                    }
                    drawRoundRect(
                        color = holeColor,
                        topLeft = topLeft,
                        size = sz,
                        cornerRadius = CornerRadius(rx, rx),
                    )
                }
            }

            StitchSeamStyle.LINE -> {
                val stroke = (thickness * 0.35f).coerceAtLeast(2.dp.toPx())
                val c = thickness / 2f
                if (isHorizontal) {
                    drawLine(lineColor, Offset(c, 0f), Offset(c, size.height), strokeWidth = stroke)
                } else {
                    drawLine(lineColor, Offset(0f, c), Offset(size.width, c), strokeWidth = stroke)
                }
            }

            else -> Unit
        }
    }
}
