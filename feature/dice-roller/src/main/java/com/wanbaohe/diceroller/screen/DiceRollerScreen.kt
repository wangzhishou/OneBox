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
 *
 * You should have received a copy of the Apache License,
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.diceroller.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCasino
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.diceroller.R
import com.wanbaohe.diceroller.component.DiceResult
import com.wanbaohe.diceroller.component.DiceRollerComponent
import com.wanbaohe.diceroller.component.DiceRollerUiState
import com.wanbaohe.diceroller.component.DiceThemeColors
import com.wanbaohe.diceroller.ui.DiceCountSelector
import com.wanbaohe.diceroller.ui.DiceHistorySheet
import com.wanbaohe.engine.android.surface.GameSurface

/**
 * 投骰子主页面（全屏 3D 舞台 + 悬浮玻璃控制层）
 */
@Composable
fun DiceRollerScreen(
    component: DiceRollerComponent,
) {
    val state by component.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> component.setPaused(true)
                Lifecycle.Event.ON_RESUME -> component.setPaused(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(colorScheme, isDark) {
        val tableColor = if (isDark) colorScheme.surfaceContainerLowest else colorScheme.surfaceContainerLow
        val bodyColor = if (isDark) Color(0xFFF3EFE8) else Color(0xFFFCF9F3)
        val pipColor = Color(0xFF1C202B)
        val redPipColor = Color(0xFFD93238)
        component.updateTheme(
            DiceThemeColors(
                tableColor = tableColor.toArgb(),
                accentColor = colorScheme.primary.toArgb(),
                bodyColor = bodyColor.toArgb(),
                pipColor = pipColor.toArgb(),
                redPipColor = redPipColor.toArgb(),
                isDark = isDark,
            )
        )
    }

    BaseScreen(
        title = stringResource(R.string.dice_roller_title),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        colors = topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = colorScheme.onSurface,
            navigationIconContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
        actions = {
            GlassIconButton(
                onClick = component::toggleHistory,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = stringResource(R.string.dice_roller_history)
                )
            }
        },
        background = {
            GameSurface(
                controller = component.engineController,
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        component.updateViewport(size.width, size.height)
                    },
                onSnapshot = component::updateSnapshot,
                translucent = false,
            )
        },
        foreground = {
            // 顶部悬浮结果徽章（停稳瞬间弹出）
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 68.dp, start = 20.dp, end = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedVisibility(
                    visible = state.currentRoll.isNotEmpty() && !state.isRolling,
                    enter = fadeIn(tween(220)) + scaleIn(
                        initialScale = 0.82f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        )
                    ),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f),
                ) {
                    FloatingResultBadge(
                        total = state.total,
                        results = state.currentRoll,
                    )
                }
            }

            // 底部悬浮毛玻璃控制台
            FloatingControlDock(
                state = state,
                onCountChange = component::setDiceCount,
                onRoll = component::roll,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 14.dp),
            )
        },
    )

    DiceHistorySheet(
        state = state.showHistory,
        records = state.history,
        onDismiss = component::toggleHistory,
        onClear = component::clearHistory
    )
}

@Composable
private fun FloatingResultBadge(
    total: Int,
    results: List<DiceResult>,
) {
    GlassSurface(
        style = GlassStyle.Regular,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = total.toString(),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.dice_roller_total),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            if (results.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    results.forEach { die ->
                        val isRed = die.value == 1 || die.value == 4
                        GlassSurface(
                            style = GlassStyle.Thin,
                            shape = CircleShape,
                            color = if (isRed) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            borderWidth = 0.dp,
                        ) {
                            Text(
                                text = die.value.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isRed) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingControlDock(
    state: DiceRollerUiState,
    onCountChange: (Int) -> Unit,
    onRoll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ShakeHintText()

        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Thin,
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DiceCountSelector(
                    count = state.diceCount,
                    maxCount = DiceRollerUiState.MAX_DICE,
                    onCountChange = onCountChange,
                )

                GlassButton(
                    onClick = onRoll,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    borderWidth = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .heightIn(min = 52.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineCasino,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.dice_roller_roll),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShakeHintText() {
    val infiniteTransition = rememberInfiniteTransition(label = "hint_anim")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hint_alpha",
    )

    Text(
        text = stringResource(R.string.dice_roller_shake_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.alpha(alpha),
        textAlign = TextAlign.Center,
    )
}
