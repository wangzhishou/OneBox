/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 * Licensed under the Apache License, Version 2.0
 */

package com.wanbaohe.survive30s.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlashOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.wanbaohe.common.game.GameTonalPalette
import com.wanbaohe.core.ui.widget.glass.ColoredGlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.survive30s.R
import com.wanbaohe.survive30s.component.SURVIVE_GAME_DURATION
import com.wanbaohe.survive30s.component.Survive30sUiState
import com.wanbaohe.survive30s.component.SurvivalPhase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.Locale

@Immutable
private data class QuantizedHudState(
    val remainingTenths: Int = 300,
    val shieldCount: Int = 0,
    val nearMissCount: Int = 0,
    val nearMissCharge: Int = 0,
    val invincibleTenths: Int = 0,
    val phase: SurvivalPhase = SurvivalPhase.Warmup,
)

/**
 * 顶部悬浮光学计时胶囊：
 * - 独立订阅并按 0.1s 量化，将主线程重组从 60Hz 降至 ≤10Hz；
 * - 全程使用 tnum 等宽表格数字消除跳动；
 * - 彻底解放底部 30% 拇指触控区，不被手掌遮挡。
 */
@Composable
internal fun SurviveTopChronometer(
    uiState: StateFlow<Survive30sUiState>,
    palette: GameTonalPalette,
    modifier: Modifier = Modifier,
) {
    val hudFlow = remember(uiState) {
        uiState.map { s ->
            val remaining = (SURVIVE_GAME_DURATION - s.elapsedSec).coerceAtLeast(0f)
            QuantizedHudState(
                remainingTenths = (remaining * 10f).toInt(),
                shieldCount = s.shieldCount,
                nearMissCount = s.nearMissCount,
                nearMissCharge = s.nearMissCharge,
                invincibleTenths = (s.invincibleSec * 10f).toInt(),
                phase = s.phase,
            )
        }.distinctUntilChanged()
    }
    val hud by hudFlow.collectAsState(initial = QuantizedHudState())
    val remainingSec = hud.remainingTenths / 10f
    val phaseAccent = phaseAccentColor(hud.phase, palette)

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
            // 阶段微光点 + 等宽倒计时
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(phaseAccent),
                )
                Text(
                    text = String.format(Locale.getDefault(), "%.1fs", remainingSec),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = phaseAccent,
                )
            }

            // 护盾与擦身紧凑图标计数
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineShield,
                        contentDescription = stringResource(R.string.survive_30s_shield),
                        modifier = Modifier.size(14.dp),
                        tint = if (hud.shieldCount > 0) {
                            palette.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = hud.shieldCount.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (hud.shieldCount > 0) {
                            palette.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineFlashOn,
                        contentDescription = stringResource(R.string.survive_30s_near_miss),
                        modifier = Modifier.size(14.dp),
                        tint = if (hud.nearMissCount > 0) {
                            palette.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = hud.nearMissCount.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Immutable
private data class WhisperState(
    val phase: SurvivalPhase = SurvivalPhase.Warmup,
    val invincibleTenths: Int = 0,
    val hasStarted: Boolean = false,
)

/**
 * 悬浮于顶栏正下方的极轻状态轻语胶囊（仅在无敌生效或阶段切换 1.3s 内短暂浮现）
 */
@Composable
internal fun SurvivePhaseWhisper(
    uiState: StateFlow<Survive30sUiState>,
    palette: GameTonalPalette,
    modifier: Modifier = Modifier,
) {
    val whisperFlow = remember(uiState) {
        uiState.map {
            WhisperState(
                phase = it.phase,
                invincibleTenths = (it.invincibleSec * 10f).toInt(),
                hasStarted = it.elapsedSec > 0.2f,
            )
        }.distinctUntilChanged()
    }
    val state by whisperFlow.collectAsState(initial = WhisperState())
    var phaseToastLabel by remember { mutableStateOf<String?>(null) }
    var lastPhase by remember { mutableStateOf(state.phase) }

    val rushLabel = stringResource(R.string.survive_30s_phase_rush)
    val stormLabel = stringResource(R.string.survive_30s_phase_storm)

    LaunchedEffect(state.phase) {
        if (state.phase != lastPhase && state.phase != SurvivalPhase.Warmup) {
            phaseToastLabel = if (state.phase == SurvivalPhase.Rush) rushLabel else stormLabel
            lastPhase = state.phase
            delay(1300L)
            phaseToastLabel = null
        } else {
            lastPhase = state.phase
        }
    }

    val activeText = when {
        state.invincibleTenths > 0 -> stringResource(R.string.survive_30s_invincible, state.invincibleTenths / 10f)
        phaseToastLabel != null -> phaseToastLabel
        else -> null
    }
    val tintContainer = when {
        state.invincibleTenths > 0 -> MaterialTheme.colorScheme.primaryContainer
        state.phase == SurvivalPhase.Storm -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val tintContent = when {
        state.invincibleTenths > 0 -> palette.onPrimaryContainer
        state.phase == SurvivalPhase.Storm -> palette.onErrorContainer
        else -> palette.onTertiaryContainer
    }

    AnimatedVisibility(
        visible = activeText != null && state.hasStarted,
        modifier = modifier,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
    ) {
        if (activeText != null) {
            ColoredGlassSurface(
                color = tintContainer,
                style = GlassStyle.Medium,
                shape = CircleShape,
                borderWidth = 0.dp,
            ) {
                Text(
                    text = activeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = tintContent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

internal fun phaseAccentColor(phase: SurvivalPhase, palette: GameTonalPalette): Color = when (phase) {
    SurvivalPhase.Warmup -> palette.onPrimaryContainer
    SurvivalPhase.Rush -> palette.onTertiaryContainer
    SurvivalPhase.Storm -> palette.errorInk
}
