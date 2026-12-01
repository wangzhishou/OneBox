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

package com.wanbaohe.colortools.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.dynamic.theme.LocalDynamicThemeState
import com.t8rin.imagetoolbox.core.domain.model.ColorPalette
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Swatch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAreaChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlender
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.rememberAppColorTuple
import com.wanbaohe.colortools.domain.PaletteBatchAddResult
import com.wanbaohe.colortools.presentation.components.ColorHarmonies
import com.wanbaohe.colortools.presentation.components.ColorHistogram
import com.wanbaohe.colortools.presentation.components.ColorInfo
import com.wanbaohe.colortools.presentation.components.ColorMixing
import com.wanbaohe.colortools.presentation.components.ColorShading
import com.wanbaohe.colortools.presentation.components.PaletteEditor
import com.wanbaohe.colortools.presentation.screenLogic.ColorToolsComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.controls.selection.ColorRowSelector
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBarStyle
import kotlinx.coroutines.delay

private enum class ColorToolTab { PALETTE, INFO, MIXING, SHADING, HISTOGRAM }

@Composable
fun ColorToolsContent(
    component: ColorToolsComponent
) {
    val themeState = LocalDynamicThemeState.current
    val settingsState = LocalSettingsState.current
    val allowChangeColor = settingsState.allowChangeColorByImage

    val appColorTuple = rememberAppColorTuple()
    val selectedColor = component.selectedColor.takeOrElse { appColorTuple.primary }

    val palettes = settingsState.customPalettes
    // 切组时先在本地记住 id，等 DataStore 回流追平后再交还设置值，避免闪回旧组
    var pendingPaletteId by remember { mutableStateOf<String?>(null) }
    var handledInitialPaletteId by remember { mutableStateOf<String?>(null) }
    val initialPaletteId = component.initialPaletteId
    LaunchedEffect(initialPaletteId, palettes) {
        if (initialPaletteId.isNullOrBlank()) return@LaunchedEffect
        if (handledInitialPaletteId == initialPaletteId) return@LaunchedEffect
        if (palettes.none { it.id == initialPaletteId }) return@LaunchedEffect
        handledInitialPaletteId = initialPaletteId
        pendingPaletteId = initialPaletteId
        component.selectPalette(initialPaletteId)
    }
    LaunchedEffect(settingsState.selectedPaletteId, pendingPaletteId) {
        if (pendingPaletteId == settingsState.selectedPaletteId) {
            pendingPaletteId = null
        }
    }
    val activePalette = remember(palettes, settingsState.selectedPaletteId, pendingPaletteId) {
        palettes.firstOrNull {
            it.id == (pendingPaletteId ?: settingsState.selectedPaletteId)
        } ?: palettes.firstOrNull()
    }
    val quickColors = remember(activePalette) {
        activePalette?.colors
            ?.takeIf { it.isNotEmpty() }
            ?.map { Color(it) }
            ?: ColorPalette.DEFAULT_COLORS.map { Color(it) }
    }

    // 防抖更新动态主题，避免快速拖动取色/输入色值时每帧全屏重算配色
    LaunchedEffect(selectedColor, allowChangeColor) {
        if (allowChangeColor) {
            delay(150L)
            themeState.updateColor(selectedColor)
        }
    }

    var selectedTab by rememberSaveable {
        mutableStateOf(
            ColorToolTab.entries.getOrNull(component.initialTab) ?: ColorToolTab.PALETTE
        )
    }

    val paletteFullToast = stringResource(CoreR.string.palette_full, ColorPalette.MAX_COLORS)
    val context = androidx.compose.ui.platform.LocalContext.current

    fun saveColorsToActivePalette(colors: List<Color>) {
        val targetPalette = activePalette
        if (targetPalette == null) {
            AppToastHost.showToast(CoreR.string.palette_empty_title)
            return
        }
        component.addColorsToPalette(
            paletteId = targetPalette.id,
            argbs = colors.map { it.toArgb() }
        ) { result ->
            when (result) {
                is PaletteBatchAddResult.Success -> {
                    val msg = if (result.addedCount == result.requestedCount) {
                        context.getString(CoreR.string.palette_added_count, result.addedCount)
                    } else {
                        context.getString(
                            CoreR.string.palette_added_count_of_total,
                            result.addedCount,
                            result.requestedCount
                        )
                    }
                    AppToastHost.showToast(msg)
                }

                PaletteBatchAddResult.PaletteFull -> AppToastHost.showToast(paletteFullToast)
                PaletteBatchAddResult.AlreadyContainsAll ->
                    AppToastHost.showToast(CoreR.string.palette_already_contains)
                PaletteBatchAddResult.NotFound ->
                    AppToastHost.showToast(CoreR.string.palette_empty_title)
            }
        }
    }

    val paletteLabel = stringResource(CoreR.string.palette_tab)
    val infoLabel = stringResource(CoreR.string.color_info_tab)
    val mixingLabel = stringResource(CoreR.string.color_mixing)
    val shadingLabel = stringResource(CoreR.string.color_shading_tab)
    val histogramLabel = stringResource(CoreR.string.histogram)
    val navItems = remember(paletteLabel, infoLabel, mixingLabel, shadingLabel, histogramLabel) {
        listOf(
            BottomNavItem(
                id = ColorToolTab.PALETTE.name,
                label = paletteLabel,
                icon = Icons.Outlined.LinePaletteTools
            ),
            BottomNavItem(
                id = ColorToolTab.INFO.name,
                label = infoLabel,
                icon = Icons.Outlined.LineInfo
            ),
            BottomNavItem(
                id = ColorToolTab.MIXING.name,
                label = mixingLabel,
                icon = Icons.Outlined.LineBlender
            ),
            BottomNavItem(
                id = ColorToolTab.SHADING.name,
                label = shadingLabel,
                icon = Icons.Rounded.Swatch
            ),
            BottomNavItem(
                id = ColorToolTab.HISTOGRAM.name,
                label = histogramLabel,
                icon = Icons.Outlined.LineAreaChart
            )
        )
    }
    // 五个 tab 均分一行。文案已收成短词，再把字号降到 labelSmall、字距归零，避免省略号
    val tabLabelStyle = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)
    val navStyle = remember { BottomNavigationBarStyle(tabHorizontalPadding = 4.dp) }

    BaseScreen(
        title = stringResource(CoreR.string.color_tools),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        consumeImeInsets = true
    ) {
        // 直方图页分析的是图片而非选中色，切到直方图时收起顶部选色栏释放空间
        AnimatedVisibility(
            visible = selectedTab != ColorToolTab.HISTOGRAM,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            ColorRowSelector(
                value = selectedColor,
                onValueChange = component::updateSelectedColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                icon = null,
                title = stringResource(CoreR.string.selected_color),
                defaultColors = quickColors,
                swatchShape = MaterialTheme.shapes.large
            )
        }
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                fadeIn() togetherWith fadeOut()
            },
            modifier = Modifier.weight(1f),
            label = "color_tool_tab"
        ) { tab ->
            if (tab == ColorToolTab.PALETTE) {
                PaletteEditor(
                    component = component,
                    selectedColor = selectedColor,
                    onColorChange = component::updateSelectedColor,
                    selectedPaletteId = activePalette?.id,
                    onSelectPalette = { id ->
                        pendingPaletteId = id
                        component.selectPalette(id)
                    },
                    onOpenImagePaletteTools = {
                        component.onNavigate(Screen.PaletteTools())
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (tab) {
                        ColorToolTab.INFO -> {
                            ColorInfo(
                                selectedColor = selectedColor,
                                onColorChange = component::updateSelectedColor
                            )
                            Text(
                                text = stringResource(CoreR.string.color_harmonies),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            ColorHarmonies(
                                selectedColor = selectedColor,
                                onSelectColor = component::updateSelectedColor,
                                onSaveToPalette = ::saveColorsToActivePalette
                            )
                        }

                        ColorToolTab.MIXING -> ColorMixing(
                            selectedColor = selectedColor,
                            appColorTuple = appColorTuple,
                            onSelectColor = component::updateSelectedColor,
                            onSaveToPalette = ::saveColorsToActivePalette
                        )

                        ColorToolTab.SHADING -> ColorShading(
                            selectedColor = selectedColor,
                            onSelectColor = component::updateSelectedColor,
                            onSaveToPalette = ::saveColorsToActivePalette
                        )

                        ColorToolTab.HISTOGRAM -> ColorHistogram()

                        ColorToolTab.PALETTE -> Unit
                    }
                }
            }
        }
        BottomNavigationBar(
            items = navItems,
            selectedItemId = selectedTab.name,
            onItemClick = { item ->
                selectedTab = ColorToolTab.valueOf(item.id)
            },
            modifier = Modifier.fillMaxWidth(),
            tabTextStyle = tabLabelStyle,
            style = navStyle
        )
    }
}
