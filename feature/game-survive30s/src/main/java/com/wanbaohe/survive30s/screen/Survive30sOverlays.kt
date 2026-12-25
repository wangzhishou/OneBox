/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.survive30s.screen

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReplay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTimer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.wanbaohe.common.game.GameTonalPalette
import com.wanbaohe.core.ui.widget.glass.ColoredGlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.survive30s.R
import com.wanbaohe.survive30s.component.SURVIVE_GAME_DURATION
import com.wanbaohe.survive30s.component.SurvivalPhase
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import com.shifenmiao.core.R as CoreR

/**
 * 首屏无弹窗活舞台编排：
 * - 零白底遮罩，完整露出 3D 光学星盘与悬浮演示珠；
 * - 顶部轻编排大号 30.0s 等宽视觉锚点 + 历史最佳胶囊；
 * - 底部一行精炼微图例 + 主 CTA（同时支持在舞台上直接滑动开局）。
 */
@Composable
internal fun SurviveIdleOverlay(
    bestTime: Float,
    palette: GameTonalPalette,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimens = AppTheme.dimens
    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = dimens.pageHorizontal, vertical = 16.dp),
    ) {
        // 上部轻编排视觉锚点（位于顶栏下方、星盘圆环上方呼吸区）
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "30.0s",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.Light,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (bestTime > 0f) {
                ColoredGlassSurface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    style = GlassStyle.Regular,
                    shape = CircleShape,
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineMedal,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = palette.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.survive_30s_best_time, bestTime),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                            color = palette.onPrimaryContainer,
                        )
                    }
                }
            }
        }

        // 底部轻动作坞（严格收在收框后的光学星盘下方，不压边）
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassSurface(
                style = GlassStyle.Thin,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            ) {
                Text(
                    text = stringResource(R.string.survive_30s_hint_compact),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }

            GlassButton(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = palette.onPrimaryContainer,
                shape = CircleShape,
                pressedShape = MaterialTheme.shapes.large,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LinePlay,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.survive_30s_start),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
            }

            Text(
                text = stringResource(R.string.survive_30s_drag_to_start),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 暂停悬浮玻璃卡（无阻塞白底弹窗，保留背后 3D 静止舞台）
 */
@Composable
internal fun SurvivePausedOverlay(
    elapsed: Float,
    bestTime: Float,
    phase: SurvivalPhase,
    palette: GameTonalPalette,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlayCardFrame(modifier = modifier) {
        Text(
            text = stringResource(R.string.survive_30s_paused),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = String.format(Locale.getDefault(), "%.1fs", elapsed),
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = phaseAccentColor(phase, palette),
        )
        SurvivalTimelineBar(
            elapsed = elapsed,
            bestTime = bestTime,
            palette = palette,
            modifier = Modifier.fillMaxWidth(),
        )
        GlassButton(
            onClick = onResume,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = palette.onPrimaryContainer,
            shape = CircleShape,
        ) {
            Icon(
                imageVector = Icons.Outlined.LinePlay,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.survive_30s_resume),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
                alignItems(FlexAlignItems.Center)
                gap(8.dp)
            },
        ) {
            GlassTextButton(
                onClick = onBack,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineChevronLeft,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.survive_30s_back))
            }
            GlassTonalButton(
                onClick = onRestart,
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                style = GlassStyle.Medium,
                borderWidth = 0.dp,
                shape = CircleShape,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineReplay,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.survive_30s_retry))
            }
        }
    }
}

/**
 * 结算战报悬浮玻璃卡：
 * - 定格事故现场背景 + 30s 三阶段生存时间轴可视化；
 * - 终结 5 按钮轰炸：「复活 / 再来一次」清晰主次，辅助入口收束为底栏轻操作。
 */
@Composable
internal fun SurviveGameOverOverlay(
    elapsed: Float,
    bestTime: Float,
    isNewRecord: Boolean,
    nearMissCount: Int,
    phase: SurvivalPhase,
    canRevive: Boolean,
    reviveCost: Int,
    palette: GameTonalPalette,
    onRevive: () -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    onShowStage: () -> Unit,
    onWatchAds: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val gapToWin = (SURVIVE_GAME_DURATION - elapsed).coerceAtLeast(0f)

    OverlayCardFrame(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.survive_30s_game_over),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (isNewRecord) {
                ColoredGlassSurface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    style = GlassStyle.Medium,
                    shape = CircleShape,
                    borderWidth = 0.dp,
                ) {
                    Text(
                        text = stringResource(R.string.survive_30s_new_record),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // 核心成绩读数 + 距通关余量
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = String.format(Locale.getDefault(), "%.1fs", elapsed),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = phaseAccentColor(phase, palette),
            )
            Text(
                text = stringResource(R.string.survive_30s_gap_to_win, gapToWin),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 30s 三阶段生存时间轴（含历史最佳刻度）
        SurvivalTimelineBar(
            elapsed = elapsed,
            bestTime = bestTime,
            palette = palette,
            modifier = Modifier.fillMaxWidth(),
        )

        // 紧凑指标胶囊行
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.Center)
                alignItems(FlexAlignItems.Center)
                gap(8.dp)
            },
        ) {
            TelemetryMiniPill(
                icon = Icons.Outlined.LineFlashOn,
                text = stringResource(R.string.survive_30s_near_miss) + " $nearMissCount",
                tint = palette.onTertiaryContainer,
            )
            if (bestTime > 0f) {
                TelemetryMiniPill(
                    icon = Icons.Outlined.LineMedal,
                    text = stringResource(R.string.survive_30s_best_time, bestTime),
                    tint = palette.onPrimaryContainer,
                )
            }
            TelemetryMiniPill(
                icon = Icons.Outlined.LineTimer,
                text = phaseLabel(phase),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 主行动区：高频主操作独占焦点
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (canRevive) {
                GlassButton(
                    onClick = onRevive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = palette.onPrimaryContainer,
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LinePlay,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(CoreR.string.game_survive30s_revive_points, reviveCost),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                GlassTonalButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    style = GlassStyle.Medium,
                    borderWidth = 0.dp,
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineReplay,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.survive_30s_retry),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                GlassButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = palette.onPrimaryContainer,
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineReplay,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.survive_30s_retry),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                    )
                }
            }
        }

        // 静默辅助工具行（单行平衡排布，不抢主视觉）
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.Center)
                alignItems(FlexAlignItems.Center)
                gap(4.dp)
            },
        ) {
            GlassTextButton(
                onClick = onShowStage,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineVisibility,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.survive_30s_back_to_scene),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            onWatchAds?.let { watchAds ->
                GlassTextButton(
                    onClick = watchAds,
                    contentColor = palette.onPrimaryContainer,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LinePlay,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.survive_30s_watch_ads_for_points),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            GlassTextButton(
                onClick = onBack,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineChevronLeft,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.survive_30s_back),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/**
 * 30.0s 通关荣耀浮层（纯代码光学星环徽章，零位图增量）
 */
@Composable
internal fun SurviveWinOverlay(
    nearMissCount: Int,
    palette: GameTonalPalette,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlayCardFrame(modifier = modifier) {
        ProceduralVictoryEmblem(
            primary = MaterialTheme.colorScheme.primaryContainer,
            onPrimary = palette.onPrimaryContainer,
            tertiary = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.size(76.dp),
        )
        Text(
            text = stringResource(R.string.survive_30s_win),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.survive_30s_win_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TelemetryMiniPill(
            icon = Icons.Outlined.LineFlashOn,
            text = stringResource(R.string.survive_30s_near_miss) + " $nearMissCount",
            tint = palette.onTertiaryContainer,
        )
        GlassButton(
            onClick = onRestart,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = palette.onPrimaryContainer,
            shape = CircleShape,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineReplay,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.survive_30s_retry),
                style = MaterialTheme.typography.titleSmallEmphasized,
            )
        }
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
                alignItems(FlexAlignItems.Center)
            },
        ) {
            GlassTextButton(
                onClick = onBack,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineChevronLeft,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.survive_30s_back))
            }
        }
    }
}

@Composable
private fun OverlayCardFrame(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val dimens = AppTheme.dimens
    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = dimens.pageHorizontal, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth(),
            style = GlassStyle.Dense,
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            borderWidth = 0.8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(dimens.cardContentPadding + 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun TelemetryMiniPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
) {
    GlassSurface(
        style = GlassStyle.Thin,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = tint,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * 30s 三阶段生存时间轴（0-10s 热身 / 10-20s 加压 / 20-30s 风暴 + 最佳刻度线）
 */
@Composable
private fun SurvivalTimelineBar(
    elapsed: Float,
    bestTime: Float,
    palette: GameTonalPalette,
    modifier: Modifier = Modifier,
) {
    val progress = (elapsed / SURVIVE_GAME_DURATION).coerceIn(0f, 1f)
    val bestProgress = (bestTime / SURVIVE_GAME_DURATION).coerceIn(0f, 1f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val seg1Color = palette.onPrimaryContainer
    val seg2Color = palette.onTertiaryContainer
    val seg3Color = palette.errorInk

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
        ) {
            val barH = 6.dp.toPx()
            val barTop = (size.height - barH) * 0.5f
            val corner = CornerRadius(barH * 0.5f, barH * 0.5f)
            val gapPx = 3.dp.toPx()
            val segW = (size.width - gapPx * 2f) / 3f

            // 三段式底轨
            for (i in 0..2) {
                val left = i * (segW + gapPx)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, barTop),
                    size = Size(segW, barH),
                    cornerRadius = corner,
                )
            }

            // 按阶段染色填充
            val segColors = arrayOf(seg1Color, seg2Color, seg3Color)
            for (i in 0..2) {
                val segStart = i / 3f
                val segEnd = (i + 1) / 3f
                val fillFrac = ((progress - segStart) / (segEnd - segStart)).coerceIn(0f, 1f)
                if (fillFrac > 0.001f) {
                    val left = i * (segW + gapPx)
                    drawRoundRect(
                        color = segColors[i],
                        topLeft = Offset(left, barTop),
                        size = Size((segW * fillFrac).coerceAtLeast(barH), barH),
                        cornerRadius = corner,
                    )
                }
            }

            // 历史最佳竖向标尺（精确扣减两段 gap，与分段填充条零错位对齐）
            if (bestProgress > 0.01f) {
                val scaled = bestProgress * 3f
                val segIndex = scaled.toInt().coerceIn(0, 2)
                val segLocal = (scaled - segIndex).coerceIn(0f, 1f)
                val bx = segIndex * (segW + gapPx) + segLocal * segW
                drawLine(
                    color = seg1Color,
                    start = Offset(bx, 1.dp.toPx()),
                    end = Offset(bx, size.height - 1.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.survive_30s_phase_warmup),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.survive_30s_phase_rush),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.survive_30s_phase_storm),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 纯代码绘制的 30s 通关光学星盘徽章（零位图增量，任意 DPI 锐利）
 */
@Composable
private fun ProceduralVictoryEmblem(
    primary: Color,
    onPrimary: Color,
    tertiary: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = center
            val outerR = size.minDimension * 0.46f
            val innerR = size.minDimension * 0.34f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary, tertiary, Color.Transparent),
                    center = c,
                    radius = outerR * 1.12f,
                ),
                radius = outerR,
                center = c,
            )
            drawCircle(
                color = onPrimary,
                radius = innerR,
                center = c,
                style = Stroke(width = 1.6.dp.toPx()),
            )
            // 12 段精密星盘放射刻度
            for (i in 0 until 12) {
                val ang = (i * 30.0) * PI / 180.0
                val r0 = innerR + 3.dp.toPx()
                val r1 = outerR - if (i % 3 == 0) 0.dp.toPx() else 2.5.dp.toPx()
                drawLine(
                    color = onPrimary,
                    start = Offset(c.x + (cos(ang) * r0).toFloat(), c.y + (sin(ang) * r0).toFloat()),
                    end = Offset(c.x + (cos(ang) * r1).toFloat(), c.y + (sin(ang) * r1).toFloat()),
                    strokeWidth = if (i % 3 == 0) 1.8.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        Icon(
            imageVector = Icons.Outlined.LineMedal,
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = onPrimary,
        )
    }
}

@Composable
private fun phaseLabel(phase: SurvivalPhase): String = when (phase) {
    SurvivalPhase.Warmup -> stringResource(R.string.survive_30s_phase_warmup)
    SurvivalPhase.Rush -> stringResource(R.string.survive_30s_phase_rush)
    SurvivalPhase.Storm -> stringResource(R.string.survive_30s_phase_storm)
}
