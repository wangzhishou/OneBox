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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSpeedTest
import com.wanbaohe.common.game.GameTonalPalette
import com.wanbaohe.core.ui.widget.glass.ColoredGlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.pinball.R
import com.wanbaohe.pinball.component.PinballPhase
import com.wanbaohe.pinball.component.PinballUiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.ceil

@Immutable
private data class TopTelemetryState(
    val score: Int = 0,
    val remainingBricks: Int = 0,
    val lives: Int = 3,
    val level: Int = 1,
)

/**
 * 竖屏对局顶栏悬浮光学遥测胶囊：
 * - 独立细粒度订阅，避免高频得分变化触发整页重组；
 * - 全程使用 tnum 等宽表格数字消除跳动；
 * - 彻底解放底部拇指操控区。
 */
@Composable
internal fun PinballTopTelemetryPill(
    uiState: StateFlow<PinballUiState>,
    palette: GameTonalPalette,
    modifier: Modifier = Modifier,
) {
    val flow = remember(uiState) {
        uiState.map { s ->
            TopTelemetryState(
                score = s.score,
                remainingBricks = s.remainingBricks,
                lives = s.lives,
                level = s.level,
            )
        }.distinctUntilChanged()
    }
    val telemetry by flow.collectAsState(initial = TopTelemetryState())

    GlassSurface(
        modifier = modifier,
        style = GlassStyle.Regular,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = telemetry.score.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineGridOn,
                    contentDescription = stringResource(R.string.pinball_bricks),
                    modifier = Modifier.size(13.dp),
                    tint = palette.onPrimaryContainer,
                )
                Text(
                    text = telemetry.remainingBricks.toString(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 3 枚琉璃生命微光点
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                repeat(3) { index ->
                    val alive = index < telemetry.lives
                    Box(
                        modifier = Modifier
                            .size(7.dp)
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
}

@Immutable
private data class ActiveBuffState(
    val phase: PinballPhase = PinballPhase.Ready,
    val ballCount: Int = 1,
    val enlargeSecondsInt: Int = 0,
    val combo: Int = 0,
    val fastForward: Boolean = false,
    val showFastForwardHint: Boolean = false,
)

/**
 * 顶栏下方悬浮动态轻语条：仅在多球、变大、高连击或残局快进就绪时短暂浮现
 */
@Composable
internal fun PinballActiveWhisper(
    uiState: StateFlow<PinballUiState>,
    palette: GameTonalPalette,
    onToggleFastForward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val flow = remember(uiState) {
        uiState.map { s ->
            ActiveBuffState(
                phase = s.phase,
                ballCount = s.ballCount,
                enlargeSecondsInt = if (s.enlargedBallCount > 0) ceil(s.enlargeSeconds).toInt() else 0,
                combo = s.combo,
                fastForward = s.fastForward,
                showFastForwardHint = s.showFastForwardHint,
            )
        }.distinctUntilChanged()
    }
    val buff by flow.collectAsState(initial = ActiveBuffState())
    val hasBuff = buff.phase == PinballPhase.Playing && (
        buff.ballCount > 1 ||
            buff.enlargeSecondsInt > 0 ||
            buff.combo >= 4 ||
            buff.fastForward ||
            buff.showFastForwardHint
        )

    AnimatedVisibility(
        visible = hasBuff,
        modifier = modifier,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (buff.ballCount > 1) {
                ColoredGlassSurface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    style = GlassStyle.Medium,
                    shape = CircleShape,
                    borderWidth = 0.dp,
                ) {
                    Text(
                        text = stringResource(R.string.pinball_split_active, buff.ballCount),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = palette.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            if (buff.enlargeSecondsInt > 0) {
                ColoredGlassSurface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    style = GlassStyle.Medium,
                    shape = CircleShape,
                    borderWidth = 0.dp,
                ) {
                    Text(
                        text = stringResource(R.string.pinball_enlarge_active, buff.enlargeSecondsInt),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = palette.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            if (buff.combo >= 4) {
                ColoredGlassSurface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    style = GlassStyle.Medium,
                    shape = CircleShape,
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineFlashOn,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = palette.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.pinball_combo, buff.combo),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = palette.onPrimaryContainer,
                        )
                    }
                }
            }
            if (buff.fastForward || buff.showFastForwardHint) {
                GlassButton(
                    onClick = onToggleFastForward,
                    color = if (buff.fastForward) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (buff.fastForward) {
                        palette.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    shape = CircleShape,
                    borderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineSpeedTest,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.pinball_fast_forward),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }
    }
}

@Immutable
private data class ComboLineState(
    val active: Boolean = false,
    val progress: Float = 0f,
)

/**
 * 底部发丝级连击能量光条（绝不占用拇指操控区）
 */
@Composable
internal fun PinballBottomComboLine(
    uiState: StateFlow<PinballUiState>,
    palette: GameTonalPalette,
    modifier: Modifier = Modifier,
) {
    val flow = remember(uiState) {
        uiState.map { s ->
            ComboLineState(
                active = s.phase == PinballPhase.Playing && s.combo > 1,
                progress = if (s.combo > 1) s.comboProgress else 0f,
            )
        }.distinctUntilChanged()
    }
    val line by flow.collectAsState(initial = ComboLineState())
    if (line.active) {
        GlassLinearProgressIndicator(
            progress = { line.progress },
            modifier = modifier
                .fillMaxWidth()
                .height(3.dp),
            color = palette.onPrimaryContainer,
        )
    }
}
