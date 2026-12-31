/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.pinball.screen

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReplay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.wanbaohe.common.game.GameTonalPalette
import com.wanbaohe.core.ui.widget.glass.ColoredGlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.pinball.R
import com.wanbaohe.pinball.component.PINBALL_MAX_LEVEL
import com.wanbaohe.pinball.component.PinballUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 暂停悬浮玻璃卡（保留背后定格 3D 舞台）
 */
@Composable
internal fun PinballPausedOverlay(
    hasConsole: Boolean,
    state: PinballUiState,
    palette: GameTonalPalette,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    onSelectLevel: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    PinballOverlayCardFrame(modifier = modifier) {
        Text(
            text = stringResource(R.string.pinball_paused),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (hasConsole) {
            CompactLevelGrid(state, palette, onSelectLevel, showHelp = true)
            return@PinballOverlayCardFrame
        }
        Text(
            text = state.score.toString(),
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        StageClearProgressRow(state = state, palette = palette)

        GlassButton(
            onClick = onResume,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = palette.onPrimaryContainer,
            shape = CircleShape,
            borderWidth = 0.dp,
        ) {
            Icon(
                imageVector = Icons.Outlined.LinePlay,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.pinball_resume),
                style = MaterialTheme.typography.labelLarge,
            )
        }

        CompactLevelGrid(
            state = state,
            palette = palette,
            onSelectLevel = onSelectLevel,
            showHelp = true,
        )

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
                Text(stringResource(R.string.pinball_back))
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
                Text(stringResource(R.string.pinball_restart))
            }
        }
    }
}

/**
 * 结算战报悬浮玻璃卡
 */
@Composable
internal fun PinballGameOverOverlay(
    state: PinballUiState,
    palette: GameTonalPalette,
    onRevive: () -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    onShowStage: () -> Unit,
    onSelectLevel: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    PinballOverlayCardFrame(modifier = modifier) {
        Text(
            text = stringResource(R.string.pinball_game_over),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = state.score.toString(),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.pinball_best_value, state.bestScore),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        StageClearProgressRow(state = state, palette = palette)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.canRevive) {
                GlassButton(
                    onClick = onRevive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = palette.onPrimaryContainer,
                    shape = CircleShape,
                    borderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LinePlay,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(CoreR.string.game_pinball_revive_points, state.reviveCost),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            GlassButton(
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                color = if (state.canRevive) {
                    MaterialTheme.colorScheme.surfaceContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = if (state.canRevive) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    palette.onPrimaryContainer
                },
                shape = CircleShape,
                borderWidth = 0.dp,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineReplay,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.pinball_restart),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
            }
        }

        CompactLevelGrid(
            state = state,
            palette = palette,
            onSelectLevel = onSelectLevel,
        )

        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.Center)
                alignItems(FlexAlignItems.Center)
                gap(6.dp)
            },
        ) {
            GlassTextButton(
                onClick = onShowStage,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineVisibility,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.pinball_back_to_scene),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            GlassTextButton(
                onClick = onBack,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineChevronLeft,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.pinball_back),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

/**
 * 过关 / 8 关全通荣耀悬浮玻璃卡（纯代码光学棱晶徽章，零位图增量）
 */
@Composable
internal fun PinballLevelCompleteOverlay(
    state: PinballUiState,
    palette: GameTonalPalette,
    onNextOrReplay: () -> Unit,
    onBack: () -> Unit,
    onSelectLevel: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFinal = state.level >= PINBALL_MAX_LEVEL
    val title = stringResource(
        if (state.justEarnedFullClearReward) R.string.pinball_all_levels_complete
        else R.string.pinball_level_complete
    )
    val subtitle = when {
        state.justEarnedFullClearReward -> stringResource(
            R.string.pinball_all_levels_reward_description,
            state.fullClearRewardPoints,
        )
        isFinal -> stringResource(R.string.pinball_final_level_complete_description)
        else -> stringResource(R.string.pinball_level_complete_description)
    }

    PinballOverlayCardFrame(modifier = modifier) {
        ProceduralPrismEmblem(
            level = state.level,
            fullClear = state.justEarnedFullClearReward,
            primary = MaterialTheme.colorScheme.primaryContainer,
            onPrimary = palette.onPrimaryContainer,
            tertiary = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.size(72.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.Center)
                alignItems(FlexAlignItems.Center)
                gap(8.dp)
            },
        ) {
            ColoredGlassSurface(
                color = MaterialTheme.colorScheme.primaryContainer,
                style = GlassStyle.Thin,
                shape = CircleShape,
                borderWidth = 0.dp,
            ) {
                Text(
                    text = stringResource(R.string.pinball_score_value, state.score),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = palette.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
            if (state.maxCombo >= 4) {
                GlassSurface(
                    style = GlassStyle.Thin,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Text(
                        text = stringResource(R.string.pinball_combo, state.maxCombo),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
            GlassSurface(
                style = GlassStyle.Thin,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
            ) {
                Text(
                    text = stringResource(R.string.pinball_best_value, state.bestScore),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }

        GlassButton(
            onClick = onNextOrReplay,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = palette.onPrimaryContainer,
            shape = CircleShape,
            borderWidth = 0.dp,
        ) {
            Icon(
                imageVector = if (isFinal) Icons.Outlined.LineReplay else Icons.Outlined.LineChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(
                    if (isFinal) R.string.pinball_play_again_round else R.string.pinball_next_level
                ),
                style = MaterialTheme.typography.titleSmallEmphasized,
            )
        }

        CompactLevelGrid(
            state = state,
            palette = palette,
            onSelectLevel = onSelectLevel,
        )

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
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineChevronLeft,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.pinball_back))
            }
        }
    }
}

@Composable
internal fun PinballOverlayCardFrame(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dimens = AppTheme.dimens
    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = dimens.pageHorizontal, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val shape = MaterialTheme.shapes.extraLarge
        GlassSurface(
            modifier = Modifier
                .widthIn(max = 368.dp)
                .fillMaxWidth(),
            style = GlassStyle.Dense,
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(dimens.cardContentPadding + 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun StageClearProgressRow(
    state: PinballUiState,
    palette: GameTonalPalette,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.pinball_level_option, state.level),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.pinball_bricks_remaining, state.remainingBricks),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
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
}

@Composable
private fun CompactLevelGrid(
    state: PinballUiState,
    palette: GameTonalPalette,
    onSelectLevel: (Int) -> Unit,
    showHelp: Boolean = false,
) {
    var levelsOpen by remember { mutableStateOf(false) }
    var helpOpen by remember { mutableStateOf(false) }
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassTextButton(onClick = { levelsOpen = !levelsOpen }) {
            Text(stringResource(R.string.pinball_select_level))
            Spacer(Modifier.width(6.dp))
            Icon(
                if (levelsOpen) Icons.Outlined.LineExpandLess else Icons.Outlined.LineExpandMore,
                null,
                Modifier.size(OneBoxDesignSystem.chevronSize),
            )
        }
        if (showHelp) {
            GlassTextButton(onClick = { helpOpen = !helpOpen }) {
                Icon(Icons.Outlined.LineInfo, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(CoreR.string.button_help))
            }
        }
    }
    if (showHelp && helpOpen) {
        PowerUpLegendCompact(palette)
        Text(stringResource(R.string.pinball_aim_hint), style = MaterialTheme.typography.bodyMedium)
        if (LocalConfiguration.current.keyboard == Configuration.KEYBOARD_QWERTY) {
            Text(stringResource(R.string.pinball_keyboard_hint), style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (!levelsOpen) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(
                R.string.pinball_clear_progress,
                state.clearedLevelCount,
                PINBALL_MAX_LEVEL,
                state.totalLevelClears,
                state.fullClearCount,
            ),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (state.fullClearRewardPoints > 0) {
            Text(
                text = stringResource(
                    R.string.pinball_full_clear_reward_hint,
                    PINBALL_MAX_LEVEL,
                    state.fullClearRewardPoints,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = palette.onPrimaryContainer,
                textAlign = TextAlign.Center,
            )
        }
        PinballLevelSelector(state, palette, twoRows = true, onSelectLevel)
    }
}

internal enum class PinballLegendGlyph {
    Split,
    Enlarge,
    Bomb,
    Laser,
    Pierce,
    Shield,
    Armor,
}

@Composable
internal fun PowerUpLegendCompact(
    palette: GameTonalPalette,
    modifier: Modifier = Modifier,
) {
    val armorTileColor = palette.errorContainer
    FlexBox(
        modifier = modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            justifyContent(FlexJustifyContent.Center)
            alignItems(FlexAlignItems.Center)
            gap(6.dp)
        },
    ) {
        PowerUpChip(
            containerColor = palette.tertiaryContainer,
            inkColor = palette.onTertiaryContainer,
            glyph = PinballLegendGlyph.Split,
            label = stringResource(R.string.pinball_legend_split_short),
        )
        PowerUpChip(
            containerColor = palette.primaryContainer,
            inkColor = palette.onPrimaryContainer,
            glyph = PinballLegendGlyph.Laser,
            label = stringResource(R.string.pinball_legend_laser_short),
        )
        PowerUpChip(
            containerColor = palette.errorContainer,
            inkColor = palette.errorInk,
            glyph = PinballLegendGlyph.Bomb,
            label = stringResource(R.string.pinball_legend_bomb_short),
        )
        PowerUpChip(
            containerColor = palette.tertiaryContainer,
            inkColor = palette.onPrimaryContainer,
            glyph = PinballLegendGlyph.Pierce,
            label = stringResource(R.string.pinball_legend_pierce_short),
        )
        PowerUpChip(
            containerColor = palette.secondaryContainer,
            inkColor = palette.onSecondaryContainer,
            glyph = PinballLegendGlyph.Enlarge,
            label = stringResource(R.string.pinball_legend_enlarge_short),
        )
        PowerUpChip(
            containerColor = palette.primaryContainer,
            inkColor = palette.onPrimaryContainer,
            glyph = PinballLegendGlyph.Shield,
            label = stringResource(R.string.pinball_legend_shield_short),
        )
        PowerUpChip(
            containerColor = armorTileColor,
            inkColor = palette.onErrorContainer,
            glyph = PinballLegendGlyph.Armor,
            label = stringResource(R.string.pinball_legend_armor_short),
        )
    }
}

@Composable
private fun PowerUpChip(
    containerColor: Color,
    inkColor: Color,
    glyph: PinballLegendGlyph,
    label: String,
) {
    val diamondPath = remember { Path() }
    GlassSurface(
        style = GlassStyle.Thin,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Canvas(modifier = Modifier.size(14.dp)) {
                val radius = CornerRadius(size.minDimension * 0.26f)
                drawRoundRect(color = containerColor, cornerRadius = radius)
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                when (glyph) {
                    PinballLegendGlyph.Split -> {
                        val half = size.minDimension * 0.24f
                        val sw = size.minDimension * 0.14f
                        drawLine(inkColor, Offset(cx - half, cy), Offset(cx + half, cy), sw, StrokeCap.Round)
                        drawLine(inkColor, Offset(cx, cy - half), Offset(cx, cy + half), sw, StrokeCap.Round)
                    }
                    PinballLegendGlyph.Enlarge -> {
                        drawCircle(inkColor, size.minDimension * 0.22f, Offset(cx, cy), style = Stroke(size.minDimension * 0.10f))
                        drawCircle(inkColor, size.minDimension * 0.07f, Offset(cx, cy))
                    }
                    PinballLegendGlyph.Bomb -> {
                        val d = size.minDimension * 0.27f
                        diamondPath.reset()
                        diamondPath.moveTo(cx, cy - d)
                        diamondPath.lineTo(cx + d, cy)
                        diamondPath.lineTo(cx, cy + d)
                        diamondPath.lineTo(cx - d, cy)
                        diamondPath.close()
                        drawPath(diamondPath, inkColor)
                        drawCircle(containerColor, size.minDimension * 0.075f, Offset(cx, cy))
                    }
                    PinballLegendGlyph.Laser -> {
                        val half = size.minDimension * 0.30f
                        val sw = size.minDimension * 0.12f
                        drawLine(inkColor, Offset(cx - half, cy), Offset(cx + half, cy), sw, StrokeCap.Round)
                        drawLine(inkColor, Offset(cx, cy - half), Offset(cx, cy + half), sw, StrokeCap.Round)
                        drawCircle(containerColor, size.minDimension * 0.08f, Offset(cx, cy))
                    }
                    PinballLegendGlyph.Pierce -> {
                        val sw = size.minDimension * 0.11f
                        val d = size.minDimension * 0.22f
                        drawLine(inkColor, Offset(cx - d, cy + d * 0.3f), Offset(cx, cy - d * 0.8f), sw, StrokeCap.Round)
                        drawLine(inkColor, Offset(cx, cy - d * 0.8f), Offset(cx + d, cy + d * 0.3f), sw, StrokeCap.Round)
                    }
                    PinballLegendGlyph.Shield -> {
                        val sw = size.minDimension * 0.11f
                        drawArc(
                            color = inkColor,
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(cx - size.minDimension * 0.24f, cy - size.minDimension * 0.16f),
                            size = Size(size.minDimension * 0.48f, size.minDimension * 0.48f),
                            style = Stroke(sw, cap = StrokeCap.Round),
                        )
                        drawCircle(inkColor, size.minDimension * 0.07f, Offset(cx, cy + size.minDimension * 0.08f))
                    }
                    PinballLegendGlyph.Armor -> {
                        val inset = size.minDimension * 0.22f
                        drawRoundRect(
                            color = inkColor,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2f, size.height - inset * 2f),
                            cornerRadius = CornerRadius(size.minDimension * 0.12f),
                            style = Stroke(size.minDimension * 0.11f),
                        )
                    }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 纯代码绘制的光学棱晶过关徽章（零位图增量，任意 DPI 锐利）
 */
@Composable
private fun ProceduralPrismEmblem(
    level: Int,
    fullClear: Boolean,
    primary: Color,
    onPrimary: Color,
    tertiary: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        GlassSurface(
            modifier = Modifier.fillMaxSize(),
            style = GlassStyle.Medium,
            color = if (fullClear) tertiary else primary,
            shape = CircleShape,
            borderWidth = 0.dp,
        ) {}
        if (fullClear) {
            repeat(PINBALL_MAX_LEVEL) { index ->
                val angle = index * PI / 4.0
                LevelBlueprintMiniature(
                    index + 1, onPrimary,
                    Modifier.offset((26 * cos(angle)).dp, (26 * sin(angle)).dp).size(12.dp),
                )
            }
            Icon(Icons.Outlined.LineMedal, null, Modifier.size(22.dp), tint = onPrimary)
        } else {
            LevelBlueprintMiniature(level, onPrimary, Modifier.size(34.dp, 30.dp))
        }
    }
}
