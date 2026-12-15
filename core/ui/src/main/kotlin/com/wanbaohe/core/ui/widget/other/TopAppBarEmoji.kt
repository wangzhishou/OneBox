/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.core.ui.widget.other

import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import com.t8rin.imagetoolbox.core.settings.domain.model.SettingsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.wanbaohe.base.ui.shapes.BubbleShape
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.smarttoolfactory.colordetector.util.ColorUtil.roundToTwoDigits
import com.t8rin.imagetoolbox.core.domain.utils.trimTrailingZero
import com.t8rin.imagetoolbox.core.settings.domain.SettingsManager
import com.t8rin.imagetoolbox.core.settings.domain.model.NightMode
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsManager
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.enhanced.HoldOverlayBlur
import com.wanbaohe.core.ui.widget.enhanced.OverlayScrimAlpha
import com.wanbaohe.core.ui.widget.enhanced.overlayBackdrop
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.tappable
import com.wanbaohe.core.ui.widget.theme.ThemeModeSelector
import com.wanbaohe.core.ui.widget.theme.ThemePresetSelector
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDarkMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettingsSuggest
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFont
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLightMode


@Composable
fun DisableContainer(
    modifier: Modifier = Modifier,
    enabled: Boolean,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.alpha(
            animateFloatAsState(
                if (enabled) 1f else 0.5f
            ).value
        )
    ) {
        content()
        if (!enabled) {
            Surface(
                color = Color.Transparent,
                modifier = Modifier.matchParentSize()
            ) {}
        }
    }
}

@Composable
fun TopAppBarEmoji() {
    ThemeQuickSettingsButton()
}

/**
 * 主题快捷设置按钮 - 点击展开浮动菜单
 *
 * 重构后的布局：
 * 1. 横向滚动主题预设卡片列表（ 千色千面  / 品牌色 / 预制主题 / 用户主题 / +新建）
 * 2. 深色/浅色/跟随系统模式切换
 * 3. 字体大小调整
 */
@Composable
fun ThemeQuickSettingsButton(
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    val settingsManager = LocalSettingsManager.current
    val onNavigate = LocalOnNavigate.current
    val backdrop = overlayBackdrop()
    val transition = remember { MutableTransitionState(false) }
    transition.targetState = expanded
    val backdropProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(if (expanded) 180 else 140)
    )
    HoldOverlayBlur(backdrop) { backdropProgress }

    var anchorBounds by remember { mutableStateOf<Rect?>(null) }
    Box(modifier = modifier.onGloballyPositioned { anchorBounds = it.boundsInWindow() }) {
        GlassIconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTheme,
                contentDescription = stringResource(R.string.theme_settings_title),
            )
        }

        if (expanded || transition.currentState || !transition.isIdle) {
            anchorBounds?.let { anchor ->
                val density = LocalDensity.current
                val windowWidth = LocalWindowInfo.current.containerSize.width
                val topMargin = with(density) { anchor.top.toDp() + 40.dp }
                val endMargin = with(density) {
                    (windowWidth - anchor.right).toDp() - 16.dp
                }.coerceAtLeast(0.dp)
                val bubbleShape = BubbleShape(
                    arrowSize = 10.dp,
                    arrowDirection = BubbleShape.ArrowDirection.Top,
                    arrowAlignment = BubbleShape.ArrowAlignment.End,
                    arrowOffset = 24.dp,
                    cornerRadius = 16.dp
                )
                Popup(
                    alignment = Alignment.TopStart,
                    offset = IntOffset(
                        x = -anchor.left.roundToInt(),
                        y = -anchor.top.roundToInt()
                    ),
                    onDismissRequest = { expanded = false },
                    properties = PopupProperties(
                        flags = WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                    )
                ) {
                    Box(Modifier.fillMaxSize()) {
                        AnimatedVisibility(
                            visibleState = transition,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(140)),
                            modifier = Modifier.matchParentSize()
                        ) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (backdrop != null) {
                                            Modifier.background(
                                                MaterialTheme.colorScheme.scrim.copy(alpha = OverlayScrimAlpha)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .tappable { expanded = false }
                            )
                        }
                        AnimatedVisibility(
                            visibleState = transition,
                            enter = fadeIn(tween(180)) + scaleIn(
                                animationSpec = tween(180),
                                initialScale = .96f,
                                transformOrigin = TransformOrigin(1f, 0f)
                            ),
                            exit = fadeOut(tween(140)) + scaleOut(
                                animationSpec = tween(140),
                                targetScale = .98f,
                                transformOrigin = TransformOrigin(1f, 0f)
                            ),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = topMargin, end = endMargin)
                        ) {
                            Surface(
                                shape = bubbleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shadowElevation = 2.dp,
                                modifier = Modifier.width(320.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(
                                            start = 16.dp, end = 16.dp,
                                            top = 18.dp, bottom = 16.dp
                                        )
                                ) {
                                    // ── 横向滚动主题预设选择器（复用组件）──
                                    ThemePresetSelector(
                                        onNavigateToThemeSettings = {
                                            expanded = false
                                            onNavigate(Screen.ThemeSettings)
                                        }
                                    )

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // ── 深色/浅色/跟随系统（与设置页共用同一份实现）──
                                    ThemeModeSelector(settingsManager = settingsManager)

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // ── 字体大小 ──
                                    ThemeMenuFontSizeItem(settingsManager = settingsManager)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════
//  通用子组件
// ══════════════════════════════════════════════════════════════


// ── 字体大小（对齐 M3 0.85..2.0 无障碍缩放区间）──
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemeMenuFontSizeItem(settingsManager: SettingsManager) {
    val localSettingsState = LocalSettingsState.current
    // 默认(null=跟随系统)时滑杆停在 1.0 档位, 可大可小
    val derivedValue by remember(localSettingsState.fontScale) {
        derivedStateOf {
            (localSettingsState.fontScale ?: 1f).let(SettingsState::coerceFontScale)
        }
    }
    var sliderValue by remember(derivedValue) { mutableFloatStateOf(derivedValue) }
    val localActivity = LocalComponentActivity.current
    val scope = rememberCoroutineScope()
    val onValueChange = { it: Float ->
        // 回到 1.0 即恢复"默认(跟随系统)"
        scope.launch { settingsManager.setFontScale(if (it == 1f) 0f else it); localActivity.recreate() }
    }
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFont,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.profile_item_font_size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            AnimatedContent(
                targetState = sliderValue,
                transitionSpec = { fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec) },
                label = "ThemeMenuFontScaleValue",
            ) { value ->
                Text(
                    // 1.0 即"默认(跟随系统)"
                    text = value.takeIf { it != 1f }?.toString()?.trimTrailingZero()
                        ?: stringResource(com.t8rin.imagetoolbox.core.resources.R.string.defaultt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        GlassCustomSlider(
            value = sliderValue,
            onValueChange = { sliderValue = it.roundToTwoDigits() },
            valueRange = SettingsState.FONT_SCALE_RANGE,
            steps = SettingsState.FONT_SCALE_SLIDER_STEPS,
            onValueChangeFinished = { onValueChange(sliderValue) },
        )
    }
}

// ── 保留供外部引用的子组件 ──

@Composable
fun ThemeMenuGuessThemeItem(settingsManager: SettingsManager) {
    // 直接读全局状态, 不用 remember 缓存: 切换主题预设会改写 DYNAMIC_COLORS, 缓存会变 stale
    val isDynamicColors = LocalSettingsState.current.isDynamicColors
    val scope = rememberCoroutineScope()

    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStar, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
        Text(stringResource(R.string.profile_item_dynamic_colors),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f))
        GlassSwitch(
            checked = isDynamicColors,
            onCheckedChange = { scope.launch { settingsManager.toggleDynamicColors() } },
            thumbContent = {
                if (isDynamicColors) Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check, null, Modifier.size(SwitchDefaults.IconSize))
            },
            colors = AppTheme.colors.switchColors()
        )
    }
}