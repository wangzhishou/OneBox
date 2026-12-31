/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.pinball.screen

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.wanbaohe.common.game.GameTonalPalette
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.pinball.R
import com.wanbaohe.pinball.component.PINBALL_MAX_LEVEL
import com.wanbaohe.pinball.component.PinballUiState

@Composable
internal fun PinballLevelHeading(
    state: PinballUiState,
    palette: GameTonalPalette,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.widthIn(max = 440.dp).fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.pageHorizontal + 12.dp)
            .heightIn(min = 44.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LevelBlueprintMiniature(state.level, palette.onPrimaryContainer, Modifier.size(22.dp, 18.dp))
        Text(
            text = stringResource(R.string.pinball_level_option, state.level),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (state.bestScore > 0) {
            Icon(Icons.Outlined.LineMedal, stringResource(R.string.pinball_best),
                Modifier.size(16.dp), tint = palette.onPrimaryContainer)
            Text(
                text = state.bestScore.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun PinballPortraitReadyDock(
    state: PinballUiState,
    palette: GameTonalPalette,
    compact: Boolean,
    twoRows: Boolean,
    onLaunch: () -> Unit,
    onSelectLevel: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.widthIn(max = 460.dp).fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = AppTheme.dimens.pageHorizontal).padding(bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!compact) {
            PinballLevelSelector(state, palette, twoRows, onSelectLevel)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (compact) PinballLevelPicker(state, palette, onSelectLevel)
            GlassButton(
                onClick = onLaunch,
                modifier = Modifier.weight(1f, fill = false).widthIn(min = 216.dp).heightIn(min = 52.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = CircleShape,
                pressedShape = MaterialTheme.shapes.large,
                borderWidth = 0.dp,
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.LinePlay, null, Modifier.size(19.dp))
                Spacer(Modifier.width(9.dp))
                Text(
                    text = stringResource(if (state.awaitingInitialStart) R.string.pinball_ready else R.string.pinball_launch),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
internal fun PinballLevelPicker(
    state: PinballUiState,
    palette: GameTonalPalette,
    onSelectLevel: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selecting by remember { mutableStateOf(false) }
    GlassTonalButton(
        onClick = { selecting = true },
        shape = CircleShape,
        borderWidth = 0.dp,
        modifier = modifier.heightIn(min = 50.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        Icon(Icons.Outlined.LineGridOn, stringResource(R.string.pinball_select_level), Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = state.level.toString(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    EnhancedModalBottomSheet(
        visible = selecting,
        onDismiss = { selecting = it },
        title = stringResource(R.string.pinball_select_level),
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PinballLevelHeading(state, palette)
            PinballLevelSelector(state, palette, twoRows = true) {
                selecting = false
                onSelectLevel(it)
            }
            Text(
                text = stringResource(R.string.pinball_aim_hint),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
internal fun PinballLevelSelector(
    state: PinballUiState,
    palette: GameTonalPalette,
    twoRows: Boolean,
    onSelectLevel: (Int) -> Unit,
) {
    val columns = if (twoRows) 4 else PINBALL_MAX_LEVEL
    val current = state.level - 1
    val done = stringResource(CoreR.string.done)
    GlassSurface(
        style = GlassStyle.Thin,
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
        shape = if (twoRows) MaterialTheme.shapes.extraLarge else CircleShape,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
            val cell = maxWidth / columns
            val x = animateDpAsState(cell * (current % columns), label = "levelX")
            val y = animateDpAsState(48.dp * (current / columns), label = "levelY")
            Box(
                Modifier.offset { IntOffset(x.value.roundToPx(), y.value.roundToPx()) }
                    .size(cell, 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                GlassSurface(
                    modifier = Modifier.size(40.dp),
                    style = GlassStyle.Dense,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    borderWidth = 0.dp,
                ) {}
            }
            Column {
                repeat(PINBALL_MAX_LEVEL / columns) { row ->
                    Row {
                        repeat(columns) { col ->
                            val number = row * columns + col + 1
                            val selected = state.level == number
                            val cleared = state.isLevelCleared(number)
                            val desc = stringResource(R.string.pinball_level_option, number)
                            Box(
                                modifier = Modifier.weight(1f).height(48.dp).clip(CircleShape)
                                    .selectable(selected = selected, role = Role.RadioButton) { onSelectLevel(number) }
                                    .semantics { contentDescription = desc },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = number.toString(),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = if (selected) palette.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (cleared) {
                                    Icon(Icons.Outlined.LineCheckCircleOutline, done,
                                        Modifier.offset(x = 12.dp, y = (-10).dp).size(11.dp),
                                        tint = palette.onPrimaryContainer)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
