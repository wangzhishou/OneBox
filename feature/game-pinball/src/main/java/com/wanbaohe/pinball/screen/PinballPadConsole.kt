/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.pinball.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReplay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSpeedTest
import com.wanbaohe.common.game.GameTonalPalette
import com.wanbaohe.core.ui.widget.glass.ColoredGlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.pinball.R
import com.wanbaohe.pinball.component.PINBALL_MAX_LEVEL
import com.wanbaohe.pinball.component.PinballPhase
import com.wanbaohe.pinball.component.PinballUiState
import com.wanbaohe.pinball.component.PinballViewMode
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.ceil

private val ConsoleLevelRows = (1..PINBALL_MAX_LEVEL).chunked(4)

/**
 * Pad 横屏 / 宽屏双栏右侧光学玻璃控台：
 * - 实时大字等宽仪表盘（得分、最佳、剩余砖块进度、生命琉璃点、活跃 Buff）
 * - 8 关程序化微缩阵型直选矩阵（非对局态点击即实时切换左侧 3D 活舞台）
 * - 快捷操控区（发射/暂停/重开/1.8×快进 + 紧凑机制图例 + 键鼠操作轻提示）
 */
@Composable
internal fun PinballPadConsole(
    uiState: StateFlow<PinballUiState>,
    palette: GameTonalPalette,
    onLaunch: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onToggleFastForward: () -> Unit,
    onSelectViewMode: (PinballViewMode) -> Unit,
    onSelectLevel: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by uiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. 实时遥测玻璃仪表卡
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${stringResource(R.string.pinball_level_option, state.level)} · ${pinballLevelName(state.level)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // 3 枚琉璃生命点
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(3) { idx ->
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (idx < state.lives) palette.onPrimaryContainer
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = state.score.toString(),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (state.bestScore > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineMedal,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = state.bestScore.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.pinball_bricks_remaining, state.remainingBricks),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${(state.clearedProgress * 100f).toInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = palette.onPrimaryContainer,
                        )
                    }
                    GlassLinearProgressIndicator(
                        progress = { state.clearedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = palette.onPrimaryContainer,
                    )
                }

                // 活跃状态胶囊（多球 / 变大 / 连击）
                if (state.ballCount > 1 || state.enlargedBallCount > 0 || state.combo > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (state.ballCount > 1) {
                            ColoredGlassSurface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                style = GlassStyle.Thin,
                                shape = CircleShape,
                                borderWidth = 0.dp,
                            ) {
                                Text(
                                    text = stringResource(R.string.pinball_split_active, state.ballCount),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = palette.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        if (state.enlargedBallCount > 0) {
                            ColoredGlassSurface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                style = GlassStyle.Thin,
                                shape = CircleShape,
                                borderWidth = 0.dp,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.pinball_enlarge_active,
                                        ceil(state.enlargeSeconds).toInt(),
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = palette.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        if (state.combo > 1) {
                            ColoredGlassSurface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                style = GlassStyle.Thin,
                                shape = CircleShape,
                                borderWidth = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineFlashOn,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = palette.onPrimaryContainer,
                                    )
                                    Text(
                                        text = "×${state.combo}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = palette.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. 8 关微缩阵型直选面板
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.pinball_select_level),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${state.clearedLevelCount}/${PINBALL_MAX_LEVEL}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = palette.onPrimaryContainer,
                    )
                }

                ConsoleLevelRows.forEach { rowLevels ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowLevels.forEach { level ->
                            val isCurrent = level == state.level
                            val isCleared = state.isLevelCleared(level)
                            val canSwitch = state.phase != PinballPhase.Playing
                            val desc = stringResource(R.string.pinball_level_option, level)
                            val tileTint = when {
                                isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                isCleared -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainer
                            }
                            val contentTint = when {
                                isCurrent -> palette.onPrimaryContainer
                                isCleared -> palette.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            GlassButton(
                                onClick = { if (canSwitch) onSelectLevel(level) },
                                enabled = canSwitch || isCurrent,
                                color = tileTint,
                                contentColor = contentTint,
                                shape = MaterialTheme.shapes.medium,
                                borderWidth = 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .semantics { contentDescription = desc },
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    LevelBlueprintMiniature(
                                        level = level,
                                        tint = contentTint,
                                        modifier = Modifier.size(width = 28.dp, height = 22.dp),
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = level.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                        )
                                        if (isCleared) {
                                            Icon(
                                                imageVector = Icons.Outlined.LineCheckCircleOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(11.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. 2D / 2.5D / 3D 视角切换条
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Regular,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PinballViewMode.entries.forEach { mode ->
                    val selected = state.viewMode == mode
                    GlassButton(
                        onClick = { onSelectViewMode(mode) },
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        contentColor = if (selected) {
                            palette.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        shape = CircleShape,
                        borderWidth = 0.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp),
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }
        }

        // 4. 主动作与快捷开关
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val isPlaying = state.phase == PinballPhase.Playing
            val isPaused = state.phase == PinballPhase.Paused
            GlassButton(
                onClick = {
                    when {
                        isPlaying -> onPause()
                        isPaused -> onResume()
                        else -> onLaunch()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = palette.onPrimaryContainer,
                shape = CircleShape,
                borderWidth = 0.dp,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.LinePauseBars else Icons.Outlined.LinePlay,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        when {
                            isPlaying -> R.string.pinball_pause
                            isPaused -> R.string.pinball_resume
                            else -> R.string.pinball_launch
                        }
                    ),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassTonalButton(
                    onClick = onToggleFastForward,
                    enabled = isPlaying,
                    color = if (state.fastForward) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (state.fastForward) {
                        palette.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    style = GlassStyle.Medium,
                    borderWidth = 0.dp,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineSpeedTest,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.pinball_fast_forward),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                GlassTonalButton(
                    onClick = onRestart,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    style = GlassStyle.Medium,
                    borderWidth = 0.dp,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineReplay,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.pinball_restart),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        // 4. 紧凑机制图例 + 外接键盘提示
        PowerUpLegendCompact(palette = palette)

        Text(
            text = stringResource(R.string.pinball_keyboard_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

/**
 * 纯代码绘制的 8 关几何阵型微缩图（零位图依赖，一眼区分关卡结构）
 */
@Composable
private fun LevelBlueprintMiniature(
    level: Int,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.4.dp.toPx())
        val softFill = tint.copy(alpha = 0.24f)
        val strong = tint.copy(alpha = 0.85f)
        when (level) {
            1 -> {
                // 织锦初鸣：菱形网格矩阵
                for (r in 0..2) {
                    for (c in 0..3) {
                        val cw = w * 0.20f
                        val ch = h * 0.24f
                        drawRoundRect(
                            color = if ((r + c) % 2 == 0) strong else softFill,
                            topLeft = Offset(c * (w * 0.25f) + 1f, r * (h * 0.30f) + 1f),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(2f, 2f),
                        )
                    }
                }
            }
            2 -> {
                // 静谧庭院：底部宽口围城
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h * 0.72f), CornerRadius(3f, 3f))
                drawLine(strong, Offset(2f, 2f), Offset(w - 2f, 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(2f, 2f), Offset(2f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(w - 2f, 2f), Offset(w - 2f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(2f, h - 2f), Offset(w * 0.32f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(w * 0.68f, h - 2f), Offset(w - 2f, h - 2f), 1.6.dp.toPx())
            }
            3 -> {
                // 绯紫拱门：偏右窄门堡垒
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h * 0.74f), CornerRadius(3f, 3f))
                drawLine(strong, Offset(2f, 2f), Offset(w - 2f, 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(2f, 2f), Offset(2f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(w - 2f, 2f), Offset(w - 2f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(2f, h - 2f), Offset(w * 0.56f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(w * 0.78f, h - 2f), Offset(w - 2f, h - 2f), 1.6.dp.toPx())
            }
            4 -> {
                // 双锁前厅：对称双锁孔
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h - 4f), CornerRadius(3f, 3f), style = stroke)
                drawLine(strong, Offset(w * 0.24f, h * 0.68f), Offset(w * 0.76f, h * 0.68f), 1.6.dp.toPx())
                drawCircle(strong, 2.2.dp.toPx(), Offset(w * 0.22f, h * 0.68f))
                drawCircle(strong, 2.2.dp.toPx(), Offset(w * 0.78f, h * 0.68f))
            }
            5 -> {
                // 折廊迷宫：三层错位回廊
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h * 0.45f), CornerRadius(2f, 2f))
                drawLine(strong, Offset(2f, h * 0.55f), Offset(w * 0.72f, h * 0.55f), 1.5.dp.toPx())
                drawLine(strong, Offset(w * 0.28f, h * 0.76f), Offset(w - 2f, h * 0.76f), 1.5.dp.toPx())
                drawLine(strong, Offset(2f, h * 0.96f), Offset(w * 0.60f, h * 0.96f), 1.5.dp.toPx())
            }
            6 -> {
                // 三叉秘库：中央竖道 + 两侧钩室
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h - 4f), CornerRadius(3f, 3f), style = stroke)
                drawLine(strong, Offset(w * 0.5f, h * 0.20f), Offset(w * 0.5f, h - 2f), 1.6.dp.toPx())
                drawLine(strong, Offset(w * 0.24f, h * 0.36f), Offset(w * 0.24f, h * 0.72f), 1.5.dp.toPx())
                drawLine(strong, Offset(w * 0.76f, h * 0.36f), Offset(w * 0.76f, h * 0.72f), 1.5.dp.toPx())
                drawLine(strong, Offset(w * 0.24f, h * 0.72f), Offset(w * 0.76f, h * 0.72f), 1.5.dp.toPx())
            }
            7 -> {
                // 环形核心堡垒：同心圆穹顶
                val r = minOf(w, h) * 0.42f
                drawCircle(softFill, r * 0.72f, Offset(w * 0.5f, h * 0.5f))
                drawCircle(strong, r, Offset(w * 0.5f, h * 0.5f), style = stroke)
            }
            else -> {
                // 双城终章：外城 + 中央内堡
                drawRoundRect(softFill, Offset(2f, 2f), Size(w - 4f, h - 4f), CornerRadius(3f, 3f), style = stroke)
                drawRoundRect(strong, Offset(w * 0.30f, h * 0.22f), Size(w * 0.40f, h * 0.38f), CornerRadius(2f, 2f), style = stroke)
                drawLine(strong, Offset(2f, h * 0.80f), Offset(w * 0.40f, h * 0.80f), 1.5.dp.toPx())
                drawLine(strong, Offset(w * 0.60f, h * 0.80f), Offset(w - 2f, h * 0.80f), 1.5.dp.toPx())
            }
        }
    }
}
