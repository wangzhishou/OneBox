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
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.setting.display.screen

import androidx.compose.ui.draw.drawBehind
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.settings.CardColorMode
import androidx.compose.ui.text.style.TextAlign
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.utils.Navigation
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.theme.AppTheme
import com.smarttoolfactory.colordetector.util.ColorUtil.roundToTwoDigits
import com.t8rin.dynamic.theme.ColorSpecVersion
import com.t8rin.dynamic.theme.PaletteStyle
import com.t8rin.imagetoolbox.core.domain.utils.trimTrailingZero
import com.t8rin.imagetoolbox.core.settings.domain.model.NightMode
import com.t8rin.imagetoolbox.core.settings.domain.model.SettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsManager
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.enhanced.performEnhancedHapticPreview
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.palette_selection.getSubtitle
import com.wanbaohe.core.ui.widget.palette_selection.getTitle
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.theme.ThemeModeSelector
import com.wanbaohe.core.ui.widget.theme.ThemePresetSelector
import com.t8rin.imagetoolbox.feature.settings.presentation.screenLogic.SettingsComponent
import com.wanbaohe.setting.display.component.DisplaySettingsComponent
import kotlinx.coroutines.launch
import java.text.NumberFormat
import kotlin.math.roundToInt
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.wanbaohe.settings.R as SettingsR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRobot
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.OpenInNew
import com.t8rin.imagetoolbox.core.resources.icons.line.LineApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDarkMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettingsSuggest
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFont
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLightMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineScience
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCelebration
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoorFront
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVibration
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.t8rin.imagetoolbox.core.resources.icons.Refresh

@Composable
fun DisplaySettingsScreen(component: DisplaySettingsComponent) {
    val onNavigate = LocalOnNavigate.current
    val settingsComponent = component.settingsComponent

    BaseScreen(
        title = stringResource(R.string.profile_item_dispaly),
        onGoBack = component.onGoBack,
        isShowDefaultActions = true,
        showNavigationBarsPadding = true,
        supportGlassEffect = true,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppTheme.dimens.pageHorizontal,
                end = AppTheme.dimens.pageHorizontal,
                bottom = OneBoxDesignSystem.blockSpacing,
            )
        ) {
            item { Spacer(modifier = Modifier.height(OneBoxDesignSystem.screenTopSpacing)) }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.blockSpacing)
                ) {
                    // 列表样式 / 显示字体 / 文字大小 是高频操作, 提到最上面;
                    // 主题预设与日夜模式在顶栏调色盘弹窗里也有入口, 放后面不影响到达
                    ItemListStyleSetting()
                    CardColorSetting()
                    FontFamilySettingSection()
                    FontSizeSettingSection(settingsComponent)
                    StartEntrySettingItem()
                    ThemePresetSelector(
                        onNavigateToThemeSettings = {
                            onNavigate(Screen.ThemeSettings)
                        }
                    )
                    ThemeSettingItem()
                    GlobalAppearanceSettingItem()
                    PointsSettingItem()
                    QuickSettingItem(component.appComponentProxy)
                    DisableRobotSettingItem(component.appComponentProxy)
                    // 微信小程序开关仅国内渠道有意义, 海外(google/foss)隐藏
                    if (!FlavorType.fromName().isOverseas) {
                        MiniProgramSettingItem()
                    }
                    ConfettiSettingItem(component)
                    VibrationStrengthSettingItem(settingsComponent)
                }
            }
        }
    }
}

private sealed interface StartEntryOption {
    data class Tab(val screen: Screen) : StartEntryOption
    data object More : StartEntryOption
}

@Composable
fun StartEntrySettingItem(onBeforeNavigate: (() -> Unit)? = null) {
    val onNavigate = LocalOnNavigate.current
    val quickScreens = Navigation.rememberStartEntryOptions()
    val options = remember(quickScreens) {
        quickScreens.map { StartEntryOption.Tab(it) } + StartEntryOption.More
    }
    // 选中态由持久化的 Screen.id 派生:命中快捷项高亮对应 tab,
    // 其他启动页(含「更多」页里选的工具页)高亮「更多」,未设置时高亮首页(与默认启动一致)
    val selectedScreenId by AppSharedStorage.startEntryScreenId.collectAsState()
    val selectedOption = options.firstOrNull {
        it is StartEntryOption.Tab && it.screen.id == selectedScreenId
    } ?: if (selectedScreenId == null) options.first() else StartEntryOption.More

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.profile_start_entry),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        GlassSegmentedButtonRow(
            options = options,
            selectedOption = selectedOption,
            onOptionSelected = { option ->
                when (option) {
                    is StartEntryOption.Tab -> {
                        if (option.screen.id != selectedScreenId) {
                            AppSharedStorage.saveStartEntryScreenId(option.screen.id)
                        }
                    }
                    StartEntryOption.More -> {
                        onBeforeNavigate?.invoke()
                        onNavigate(Screen.StartEntrySettings)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { option ->
                Text(
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    text = when (option) {
                        is StartEntryOption.Tab -> stringResource(option.screen.title)
                        StartEntryOption.More -> stringResource(R.string.see_all)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(end = 2.dp)
                )
            },
            selectedIcon = {
                Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDoorFront,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            },
            rowColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

@Composable
fun ThemeSettingItem() {
    // 抽屉、显示设置页、顶栏弹窗共用同一个实现, 避免各处长得不一样
    ThemeModeSelector()
}

// ══════════════════════════════════════════════════════════════
//  全局外观(调色板风格 / 对比度 / 色彩规范 / Expressive 动效)
// ══════════════════════════════════════════════════════════════

/**
 * 这几项**不随主题预设走**: 主题预设只管颜色 / 玻璃 / 背景 / 圆角,
 * 换肤不会覆盖它们。原先挤在「主题设置」页里, 用户改一半切主题时
 * 分不清哪些被覆盖哪些保留, 因此物理分区到「显示设置」并明说。
 * 全部即时落盘, 没有草稿, 也没有撤销。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GlobalAppearanceSettingItem() {
    val settingsState = LocalSettingsState.current
    val settingsManager = LocalSettingsManager.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val contrastFormatter = remember {
        NumberFormat.getNumberInstance().apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 2
        }
    }
    // UiSettingsState 里 themeStyle / themeColorSpec 已经是枚举, 直接用
    val currentPaletteStyle = settingsState.themeStyle
    val currentColorSpec = settingsState.themeColorSpec
    // 只要有一项偏离 SettingsState.Default, 标题行就露出「重置」按钮
    val isAppearanceModified =
        currentPaletteStyle != PaletteStyle.TonalSpot ||
            settingsState.themeContrastLevel != 0.0 ||
            currentColorSpec != ColorSpecVersion.Spec2021 ||
            settingsState.isExpressiveTheme

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(OneBoxDesignSystem.cardPadding),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .glassBackground(
                            style = GlassStyle.Regular,
                            shape = OneBoxDesignSystem.compactBadgeShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTheme,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = stringResource(SettingsR.string.theme_color_system_section),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (isAppearanceModified) {
                    GlassTonalButton(
                        onClick = {
                            scope.launch { settingsManager.resetThemeColorAndMotion() }
                        },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(CoreR.string.reset),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
            }

            Text(
                text = stringResource(SettingsR.string.theme_color_system_global_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = stringResource(SettingsR.string.theme_palette_style_label),
                style = MaterialTheme.typography.bodyMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(OneBoxDesignSystem.microSpacing)
                    rowGap(OneBoxDesignSystem.microSpacing)
                },
            ) {
                PaletteStyle.entries.forEach { style ->
                    GlassFilterChip(
                        selected = style == currentPaletteStyle,
                        onClick = { scope.launch { settingsManager.setThemeStyle(style.ordinal) } },
                        label = {
                            Text(
                                text = style.getTitle(context),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        },
                        leadingIcon = if (style == currentPaletteStyle) {
                            {
                                Icon(
                                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            borderColor = Color.Transparent,
                            selectedBorderColor = Color.Transparent,
                            enabled = true,
                            selected = style == currentPaletteStyle,
                        ),
                    )
                }
            }

            Text(
                text = currentPaletteStyle.getSubtitle(context),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(SettingsR.string.theme_contrast_label),
                    style = MaterialTheme.typography.bodyMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = contrastFormatter.format(
                        (settingsState.themeContrastLevel * 100).roundToInt() / 100.0
                    ),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            GlassCustomSlider(
                modifier = Modifier.fillMaxWidth(),
                value = settingsState.themeContrastLevel.toFloat(),
                onValueChange = { scope.launch { settingsManager.setThemeContrast(it.toDouble()) } },
                valueRange = -1f..1f,
            )

            AppearanceSwitchRow(
                label = stringResource(SettingsR.string.theme_color_spec_2025),
                checked = currentColorSpec == ColorSpecVersion.Spec2025,
                onCheckedChange = {
                    scope.launch {
                        settingsManager.setThemeColorSpec(
                            if (it) ColorSpecVersion.Spec2025.ordinal
                            else ColorSpecVersion.Spec2021.ordinal
                        )
                    }
                },
            )
            Text(
                text = stringResource(SettingsR.string.theme_color_spec_2025_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            AppearanceSwitchRow(
                label = stringResource(SettingsR.string.theme_expressive_motion),
                checked = settingsState.isExpressiveTheme,
                onCheckedChange = { scope.launch { settingsManager.setExpressiveTheme(it) } },
            )
            Text(
                text = stringResource(SettingsR.string.theme_expressive_motion_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AppearanceSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        GlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            thumbContent = {
                if (checked) Icon(
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check, null,
                    Modifier.size(SwitchDefaults.IconSize),
                )
            },
            colors = AppTheme.colors.switchColors(),
        )
    }
}

@Composable
fun PointsSettingItem() {
    val isShowPointsTip = AppSharedStorage.isShowPointsTips.collectAsState()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMagic,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.profile_item_show_points_tip),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        GlassSwitch(
            checked = isShowPointsTip.value,
            onCheckedChange = {
                AppSharedStorage.saveIsShowPointsTips(it)
            },
            thumbContent = {
                if (isShowPointsTip.value) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            },
            colors = AppTheme.colors.switchColors()
        )
    }
}

@Composable
fun QuickSettingItem(appComponent: AppComponent, isMe: Boolean = false) {
    val isShowQuickSetting by AppSharedStorage.isEnableSensor.collectAsState()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVibration,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.profile_item_quick_setting),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        GlassSwitch(
            checked = isShowQuickSetting,
            onCheckedChange = {
                AppSharedStorage.saveIsEnableSensor(it)
                if (it) {
                    appComponent.initSensor()
                    appComponent.registerShakeListener()
                } else {
                    appComponent.unregisterShakeListener()
                }
            },
            thumbContent = {
                if (isShowQuickSetting) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            },
            colors = AppTheme.colors.switchColors()
        )
    }
}

@Composable
fun ConfettiSettingItem(component: DisplaySettingsComponent) {
    val settingsState = LocalSettingsState.current
    val scope = rememberCoroutineScope()
    val isConfettiEnabled = settingsState.isConfettiEnabled
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCelebration,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.profile_item_confetti),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        GlassSwitch(
            checked = isConfettiEnabled,
            onCheckedChange = { enabled ->
                scope.launch {
                    component.settingsComponent.toggleConfettiEnabled()
                }
                if (enabled) {
                    com.wanbaohe.core.ui.utils.helper.AppToastHost.showConfetti()
                }
            },
            thumbContent = {
                if (isConfettiEnabled) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            },
            colors = AppTheme.colors.switchColors()
        )
    }
}

@Composable
fun VibrationStrengthSettingItem(settingsComponent: SettingsComponent) {
    val settingsState = LocalSettingsState.current
    val view = LocalView.current
    val options = remember { listOf(0, 1, 2) }
    val selected = settingsState.hapticsStrength.coerceIn(0, 2)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVibration,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(CoreR.string.vibration_strength),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        GlassSegmentedButtonRow(
            options = options,
            selectedOption = selected,
            onOptionSelected = { strength ->
                if (strength != selected) {
                    settingsComponent.setVibrationStrength(strength)
                }
                if (strength > 0) {
                    view.performEnhancedHapticPreview(strength)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { strength ->
                Text(
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    text = stringResource(
                        when (strength) {
                            0 -> SettingsR.string.vibration_strength_off
                            1 -> SettingsR.string.vibration_strength_light
                            else -> SettingsR.string.vibration_strength_strong
                        }
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(end = 2.dp)
                )
            },
            selectedIcon = {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            },
            rowColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

@Composable
fun DebugEnvironmentSettingItem(appComponent: AppComponent) {
    val isDebug = remember { mutableStateOf(appComponent.isDebugEnvironment()) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineScience,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.profile_item_debug_environment),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        GlassSwitch(
            checked = isDebug.value,
            onCheckedChange = {
                isDebug.value = it
                if (it) {
                    appComponent.setDebug()
                } else {
                    appComponent.setRelease()
                }
            },
            thumbContent = {
                if (isDebug.value) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            },
            colors = AppTheme.colors.switchColors()
        )
    }
}

@Composable
fun DisableRobotSettingItem(appComponent: AppComponent) {
    val isDisableRobot by AppSharedStorage.isDisableRobot.collectAsState()
    // isDisableRobot = true 表示隐藏悬浮球, Switch 选中态对应「开启/显示」
    val isEnabled = !isDisableRobot
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRobot,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.profile_item_disable_robot),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        GlassSwitch(
            checked = isEnabled,
            onCheckedChange = { enabled ->
                appComponent.setDisableRobot(!enabled)
            },
            thumbContent = {
                if (isEnabled) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            },
            colors = AppTheme.colors.switchColors()
        )
    }
}

@Composable
fun MiniProgramSettingItem() {
    val isMiniProgramRememberChoice = AppSharedStorage.isMiniProgramRememberChoice.collectAsState()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.mini_program_remember_choice),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        GlassSwitch(
            checked = isMiniProgramRememberChoice.value,
            onCheckedChange = {
                AppSharedStorage.saveMiniProgramRememberChoice(it)
            },
            thumbContent = {
                if (isMiniProgramRememberChoice.value) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                }
            },
            colors = AppTheme.colors.switchColors()
        )
    }
}

@Composable
private fun FontFamilySettingSection() {
    val onNavigate = LocalOnNavigate.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFont,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.profile_item_font_family),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        GlassTextButton(
            onClick = { onNavigate(Screen.FontSettings) },
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            Text(
                text = stringResource(R.string.edit),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FontSizeSettingSection(settingsComponent: SettingsComponent) {
    val settingsState = LocalSettingsState.current
    // 默认(null=跟随系统)时滑杆停在 1.0 的中间位置, 可大可小
    val derivedValue by remember(settingsState) {
        derivedStateOf {
            (settingsState.fontScale ?: 1f).let(SettingsState::coerceFontScale)
        }
    }
    var sliderValue by remember(derivedValue) {
        mutableFloatStateOf(derivedValue)
    }

    val localActivity = LocalComponentActivity.current
    val onValueChange = { it: Float ->
        // 回到 1.0 即恢复"默认(跟随系统)"
        settingsComponent.setFontScale(if (it == 1f) 0f else it)
        localActivity.recreate()
    }
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFont,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.profile_item_font_size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            AnimatedContent(
                targetState = sliderValue,
                transitionSpec = {
                    fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec)
                }, label = "FontSizeScaleValue"
            ) { value ->
                Text(
                    // 1.0 即"默认(跟随系统)"
                    text = value.takeIf { it != 1f }?.toString()?.trimTrailingZero()
                        ?: stringResource(CoreR.string.defaultt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        GlassCustomSlider(
            modifier = Modifier.fillMaxWidth(),
            value = sliderValue,
            onValueChange = {
                sliderValue = it.roundToTwoDigits()
            },
            valueRange = SettingsState.FONT_SCALE_RANGE,
            onValueChangeFinished = {
                onValueChange(sliderValue)
            },
            steps = SettingsState.FONT_SCALE_SLIDER_STEPS,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FontSizeQuickSettingItem() {
    val localSettingsState = LocalSettingsState.current
    val settingsManager = LocalSettingsManager.current
    // 默认(null=跟随系统)时滑杆停在 1.0 的中间位置, 可大可小
    val derivedValue by remember(localSettingsState.fontScale) {
        derivedStateOf {
            (localSettingsState.fontScale ?: 1f).let(SettingsState::coerceFontScale)
        }
    }
    var sliderValue by remember(derivedValue) {
        mutableFloatStateOf(derivedValue)
    }
    val localActivity = LocalComponentActivity.current
    val scope = rememberCoroutineScope()
    val onValueChange = { it: Float ->
        scope.launch {
            // 回到 1.0 即恢复"默认(跟随系统)"
            settingsManager.setFontScale(if (it == 1f) 0f else it)
            localActivity.recreate()
        }
    }
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFont,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.profile_item_font_size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            AnimatedContent(
                targetState = sliderValue,
                transitionSpec = {
                    fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec)
                }, label = "FontSizeQuickScaleValue"
            ) { value ->
                Text(
                    // 1.0 即"默认(跟随系统)"
                    text = value.takeIf { it != 1f }?.toString()?.trimTrailingZero()
                        ?: stringResource(CoreR.string.defaultt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        GlassCustomSlider(
            modifier = Modifier.fillMaxWidth(),
            value = sliderValue,
            onValueChange = {
                sliderValue = it.roundToTwoDigits()
            },
            valueRange = SettingsState.FONT_SCALE_RANGE,
            onValueChangeFinished = {
                onValueChange(sliderValue)
            },
            steps = SettingsState.FONT_SCALE_SLIDER_STEPS,
        )
    }
}

@Composable
private fun CardColorSetting() {
    val mode = LocalSettingsState.current.cardColorMode
    val manager = LocalSettingsManager.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    DataSelector(
        value = mode,
        entries = CardColorMode.entries,
        title = stringResource(R.string.card_color_mode),
        titleIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePaletteTools,
        canExpand = false,
        wrapItems = true,
        behaveAsContainer = false,
        titlePadding = PaddingValues(0.dp),
        contentPadding = PaddingValues(top = 8.dp),
        itemLeadingContent = { option, selected -> CardColorSwatch(option, selected) },
        selectedItemColor = when (mode) {
            CardColorMode.Cycle -> scheme.surfaceContainerHigh
            CardColorMode.Primary -> scheme.primaryContainer
            CardColorMode.Secondary -> scheme.secondaryContainer
            CardColorMode.Tertiary -> scheme.tertiaryContainer
        },
        itemContentText = {
            stringResource(
                when (it) {
                    CardColorMode.Cycle -> R.string.card_color_cycle
                    CardColorMode.Primary -> R.string.theme_preset_primary_color
                    CardColorMode.Secondary -> R.string.theme_preset_secondary_color
                    CardColorMode.Tertiary -> R.string.theme_preset_tertiary_color
                }
            )
        },
        onValueChange = { next ->
            if (next != mode) scope.launch { manager.setCardColorMode(next) }
        },
    )
}

@Composable
private fun CardColorSwatch(option: CardColorMode, selected: Boolean) {
    val palette = option.slot?.let { TonalCardPaletteDefaults.previewSlot(it) }
    val ink = palette?.iconContentColor ?: MaterialTheme.colorScheme.onSurface
    val check = palette?.iconContainerColor ?: MaterialTheme.colorScheme.surface
    Box(
        modifier = Modifier.padding(end = 5.dp).size(16.dp).drawBehind {
            if (palette != null || selected) drawCircle(ink)
        },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                contentDescription = null,
                tint = check,
                modifier = Modifier.size(13.dp),
            )
        } else if (palette == null) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePaletteTools,
                contentDescription = null,
                tint = ink,
            )
        }
    }
}

@Composable
fun ItemListStyleSetting() {
    val settings = LocalSettingsState.current
    val selected = settings.itemListStyle
    val manager = LocalSettingsManager.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineGridOn,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(R.string.item_list_style), style = MaterialTheme.typography.bodyMedium)
        }
        GlassSegmentedButtonRow(
            options = ItemListStyle.entries,
            selectedOption = selected,
            onOptionSelected = { style ->
                if (style != selected) scope.launch { manager.setItemListStyle(style) }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { style ->
                val label = when (style) {
                    ItemListStyle.Grid -> R.string.item_style_grid
                    ItemListStyle.Capsule -> R.string.item_style_capsule
                    ItemListStyle.Columns -> R.string.item_style_columns
                }
                Text(stringResource(label), textAlign = TextAlign.Center)
            },
        )

        if (selected == ItemListStyle.Columns) {
            AppearanceSwitchRow(
                label = stringResource(R.string.compact_home_shortcuts),
                checked = settings.compactHomeShortcuts,
                onCheckedChange = { scope.launch { manager.setCompactHomeShortcuts(it) } },
            )
        }
    }
}
