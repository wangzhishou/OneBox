/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.t8rin.imagetoolbox.feature.compare.presentation.components

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoLibrary
import com.t8rin.imagetoolbox.feature.compare.R as CompareR
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.Picture

@Composable
internal fun CompareStartScreen(
    slotAUri: Uri?,
    slotBUri: Uri?,
    onPickSlotA: () -> Unit,
    onPickSlotB: () -> Unit,
    onPickPair: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        val isLandscape = maxWidth > maxHeight
        val rootMaxHeight = maxHeight

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(0.9f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CompareStartHeading(compact = rootMaxHeight < 430.dp)
                    GlassButton(
                        onClick = onPickPair,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.LineCompare, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(CompareR.string.compare_pick_pair),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    val gap = 14.dp
                    val cardW = ((maxWidth - gap) / 2f).coerceAtMost(maxHeight * 0.86f)
                    val cardH = (maxHeight * 0.88f).coerceAtMost(cardW * 1.18f).coerceAtLeast(120.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        PaperStackSlotCard(
                            badge = "A",
                            label = stringResource(CompareR.string.compare_slot_a),
                            uri = slotAUri,
                            onClick = onPickSlotA,
                            compact = cardH < 175.dp,
                            modifier = Modifier.size(width = cardW, height = cardH),
                        )
                        PaperStackSlotCard(
                            badge = "B",
                            label = stringResource(CompareR.string.compare_slot_b),
                            uri = slotBUri,
                            onClick = onPickSlotB,
                            compact = cardH < 175.dp,
                            modifier = Modifier.size(width = cardW, height = cardH),
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CompareStartHeading(compact = false)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val gap = 14.dp
                    val cardW = ((maxWidth - gap) / 2f).coerceIn(140.dp, 236.dp)
                    val cardH = (cardW * 1.28f).coerceAtMost(maxHeight * 0.62f).coerceAtLeast(150.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PaperStackSlotCard(
                            badge = "A",
                            label = stringResource(CompareR.string.compare_slot_a),
                            uri = slotAUri,
                            onClick = onPickSlotA,
                            rotation = -2.5f,
                            modifier = Modifier
                                .offset(y = (-8).dp)
                                .size(width = cardW, height = cardH),
                        )
                        PaperStackSlotCard(
                            badge = "B",
                            label = stringResource(CompareR.string.compare_slot_b),
                            uri = slotBUri,
                            onClick = onPickSlotB,
                            rotation = 2.5f,
                            modifier = Modifier
                                .offset(y = 8.dp)
                                .size(width = cardW, height = cardH),
                        )
                    }
                }
                GlassButton(
                    onClick = onPickPair,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Icon(Icons.Outlined.LineCompare, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(CompareR.string.compare_pick_pair),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompareStartHeading(compact: Boolean) {
    Column {
        Text(
            text = stringResource(CompareR.string.compare_start_title),
            style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(CompareR.string.compare_start_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun PaperStackSlotCard(
    badge: String,
    label: String,
    uri: Uri?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rotation: Float = 0f,
    compact: Boolean = false,
) {
    Box(modifier = modifier) {
        GlassSurface(
            style = GlassStyle.Thin,
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationX = 8.dp.toPx()
                    translationY = 10.dp.toPx()
                    rotationZ = rotation * 0.6f
                },
        ) {}
        CompareSlotCard(
            badge = badge,
            label = label,
            uri = uri,
            onClick = onClick,
            compact = compact,
            rotation = rotation,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun CompareSlotCard(
    badge: String,
    label: String,
    uri: Uri?,
    onClick: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
    rotation: Float = 0f,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "slotScale",
    )
    val currentRotation by animateFloatAsState(
        targetValue = if (pressed) 0f else rotation,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "slotTilt",
    )

    GlassSurface(
        onClick = onClick,
        style = GlassStyle.Regular,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        interactionSource = interactionSource,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }.rotate(currentRotation),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
        ) {
            if (uri != null) {
                Picture(
                    model = uri,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    shape = RoundedCornerShape(18.dp),
                    showTransparencyChecker = false,
                    shimmerEnabled = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp)),
                )
                GlassSurface(
                    style = GlassStyle.Medium,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.align(Alignment.TopStart),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        GlassSurface(
                            style = GlassStyle.Regular,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LinePhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(if (compact) 26.dp else 34.dp),
                        )
                        Text(
                            text = label,
                            style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(CompareR.string.compare_slot_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Box(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}
