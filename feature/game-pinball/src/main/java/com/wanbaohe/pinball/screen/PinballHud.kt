/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.pinball.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSpeedTest
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTimer
import com.wanbaohe.common.game.GameTonalPalette
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.pinball.R
import com.wanbaohe.pinball.component.PinballPhase
import com.wanbaohe.pinball.component.PinballUiState
import kotlin.math.ceil
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Immutable
private data class TopTelemetryState(
    val remainingBricks: Int = 0,
    val lives: Int = 3,
    val level: Int = 1,
    val shieldCharges: Int = 0,
)

@Composable
internal fun PinballScore(
    uiState: StateFlow<PinballUiState>,
    palette: GameTonalPalette,
    withStats: Boolean,
) {
    val scores = remember(uiState) { uiState.map { it.score }.distinctUntilChanged() }
    val score by scores.collectAsState(initial = uiState.value.score)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = score.toString(),
            maxLines = 1,
            style = MaterialTheme.typography.titleLargeEmphasized.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 20.sp),
        )
        if (withStats) PinballStats(uiState, palette, compact = true)
    }
}

@Composable
internal fun PinballStats(
    uiState: StateFlow<PinballUiState>,
    palette: GameTonalPalette,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val flow = remember(uiState) {
        uiState.map { s ->
            TopTelemetryState(
                remainingBricks = s.remainingBricks,
                lives = s.lives,
                level = s.level,
                shieldCharges = s.shieldCharges,
            )
        }.distinctUntilChanged()
    }
    val telemetry by flow.collectAsState(initial = TopTelemetryState())

    val description = stringResource(R.string.pinball_bricks_remaining, telemetry.remainingBricks) + ", " +
        stringResource(R.string.pinball_level_lives, telemetry.level, telemetry.lives)

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = if (compact) Modifier else Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineGridOn,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = palette.onPrimaryContainer,
                )
                Text(
                    text = telemetry.remainingBricks.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (telemetry.shieldCharges > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineShield,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = palette.onPrimaryContainer,
                    )
                    if (telemetry.shieldCharges > 1) {
                        Text(
                            text = telemetry.shieldCharges.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = palette.onPrimaryContainer,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                repeat(3) { index ->
                    val alive = index < telemetry.lives
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (alive) {
                                    palette.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                    )
                }
            }
        }
    }

    if (compact) {
        Box(modifier = modifier.clearAndSetSemantics { contentDescription = description }) {
            rowContent()
        }
    } else {
        GlassSurface(
            modifier = modifier.clearAndSetSemantics { contentDescription = description },
            style = GlassStyle.Thin,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            rowContent()
        }
    }
}

@Immutable
private data class ActiveBuffState(
    val phase: PinballPhase = PinballPhase.Ready,
    val ballCount: Int = 1,
    val enlargeSecondsInt: Int = 0,
    val pierceSecondsInt: Int = 0,
    val combo: Int = 0,
    val fastForward: Boolean = false,
    val showFastForwardHint: Boolean = false,
)

/**
 * 对局状态轻提示：仅在多球、穿透、变大、高连击或残局加速时短暂浮现
 */
@Composable
internal fun PinballActiveWhisper(
    uiState: StateFlow<PinballUiState>,
    palette: GameTonalPalette,
    onToggleFastForward: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val flow = remember(uiState) {
        uiState.map { s ->
            ActiveBuffState(
                phase = s.phase,
                ballCount = s.ballCount,
                enlargeSecondsInt = if (s.enlargedBallCount > 0) ceil(s.enlargeSeconds).toInt() else 0,
                pierceSecondsInt = if (s.pierceSeconds > 0f) ceil(s.pierceSeconds).toInt() else 0,
                combo = s.combo,
                fastForward = s.fastForward,
                showFastForwardHint = s.showFastForwardHint,
            )
        }.distinctUntilChanged()
    }
    val buff by flow.collectAsState(initial = ActiveBuffState())
    val hasTelemetry = buff.ballCount > 1 || buff.enlargeSecondsInt > 0 || buff.pierceSecondsInt > 0 || buff.combo >= 6
    val showFastForwardBtn = onToggleFastForward != null && (buff.fastForward || buff.showFastForwardHint)
    val hasBuff = buff.phase == PinballPhase.Playing && (hasTelemetry || showFastForwardBtn)

    AnimatedVisibility(
        visible = hasBuff,
        modifier = modifier,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
        // 轻透分离排版：无厚重灰底胶囊，也不做“胶囊套胶囊”嵌套
        FlexBox(
            config = {
                wrap(FlexWrap.Wrap)
                alignItems(FlexAlignItems.Center)
                justifyContent(FlexJustifyContent.Center)
                gap(8.dp)
            },
        ) {
            if (hasTelemetry) {
                GlassSurface(
                    style = GlassStyle.Thin,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (buff.ballCount > 1) {
                            BuffReading(
                                Icons.Outlined.LineAddCircleOutline,
                                buff.ballCount.toString(),
                                stringResource(R.string.pinball_split_active, buff.ballCount),
                                palette.onTertiaryContainer,
                            )
                        }
                        if (buff.pierceSecondsInt > 0) {
                            BuffReading(
                                Icons.Outlined.LineStar,
                                "${buff.pierceSecondsInt}s",
                                stringResource(R.string.pinball_pierce_active, buff.pierceSecondsInt),
                                palette.onPrimaryContainer,
                            )
                        }
                        if (buff.enlargeSecondsInt > 0) {
                            BuffReading(
                                Icons.Outlined.LineTimer,
                                "${buff.enlargeSecondsInt}s",
                                stringResource(R.string.pinball_enlarge_active, buff.enlargeSecondsInt),
                                palette.onSecondaryContainer,
                            )
                        }
                        if (buff.combo >= 6) {
                            BuffReading(
                                Icons.Outlined.LineFlashOn,
                                "×${buff.combo}",
                                stringResource(R.string.pinball_combo, buff.combo),
                                palette.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
            if (showFastForwardBtn) {
                GlassTonalButton(
                    onClick = onToggleFastForward,
                    style = if (buff.fastForward) GlassStyle.Regular else GlassStyle.Thin,
                    color = if (buff.fastForward) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (buff.fastForward) {
                        palette.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 32.dp),
                    shape = CircleShape,
                    borderWidth = 0.dp,
                ) {
                    Icon(Icons.Outlined.LineSpeedTest, null, Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.pinball_fast_forward),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    )
                }
            }
        }
    }
}

@Composable
private fun BuffReading(
    icon: ImageVector,
    value: String,
    description: String,
    tint: Color,
) {
    Row(
        modifier = Modifier
            .heightIn(min = 24.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, null, Modifier.size(13.dp), tint = tint)
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
