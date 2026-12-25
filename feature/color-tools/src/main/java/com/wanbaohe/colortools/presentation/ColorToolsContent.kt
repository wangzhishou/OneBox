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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppHeightMode
import com.shifenmiao.theme.AppTheme
import com.t8rin.dynamic.theme.ColorTuple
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
import com.wanbaohe.colortools.presentation.audio.ColorStageSound
import com.wanbaohe.colortools.presentation.components.ColorHarmonies
import com.wanbaohe.colortools.presentation.components.ColorHistogram
import com.wanbaohe.colortools.presentation.components.ColorInfo
import com.wanbaohe.colortools.presentation.components.ColorMixing
import com.wanbaohe.colortools.presentation.components.ColorShading
import com.wanbaohe.colortools.presentation.components.PaletteEditor
import com.wanbaohe.colortools.presentation.screenLogic.ColorToolsComponent
import com.wanbaohe.colortools.presentation.stage.ColorSolidStage
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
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
    val context = LocalContext.current
    val sound = remember { ColorStageSound() }
    DisposableEffect(sound) {
        onDispose { sound.release() }
    }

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
    val navStyle = remember { BottomNavigationBarStyle(tabHorizontalPadding = 4.dp) }
    val onSelectPalette: (String?) -> Unit = { id ->
        pendingPaletteId = id
        component.selectPalette(id)
    }

    BaseScreen(
        title = stringResource(CoreR.string.color_tools),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        consumeImeInsets = true,
        bottomBar = {
            BottomNavigationBar(
                items = navItems,
                selectedItemId = selectedTab.name,
                onItemClick = { item ->
                    selectedTab = ColorToolTab.valueOf(item.id)
                },
                modifier = Modifier.fillMaxWidth(),
                style = navStyle,
                navigationBarsPadding = true
            )
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideLayout = maxWidth >= 840.dp || (maxWidth >= 600.dp && maxHeight < 600.dp)
            if (isWideLayout) {
                val panelWidth = when {
                    maxWidth >= 1180.dp -> 440.dp
                    maxWidth >= 900.dp -> 420.dp
                    else -> 380.dp
                }
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp)
                    ) {
                        ColorSolidStage(
                            selectedColor = selectedColor,
                            onColorPicked = component::updateSelectedColor,
                            sound = sound,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(panelWidth)
                            .fillMaxHeight()
                            .padding(end = 12.dp, start = 4.dp, top = 10.dp, bottom = 10.dp)
                    ) {
                        GlassSurface(
                            modifier = Modifier.fillMaxSize(),
                            style = GlassStyle.Thin,
                            borderWidth = 0.dp,
                            shape = MaterialTheme.shapes.extraLarge
                        ) {
                            ColorToolTabContent(
                                tab = selectedTab,
                                component = component,
                                selectedColor = selectedColor,
                                appColorTuple = appColorTuple,
                                activePaletteId = activePalette?.id,
                                onSelectPalette = onSelectPalette,
                                onSaveColors = ::saveColorsToActivePalette,
                                sound = sound,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            } else {
                val profile = AppTheme.uiProfile
                val stageHeight = when {
                    maxHeight < 560.dp -> 220.dp
                    profile.heightMode == AppHeightMode.Compact -> 256.dp
                    else -> 300.dp
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(stageHeight + 14.dp)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        ColorSolidStage(
                            selectedColor = selectedColor,
                            onColorPicked = component::updateSelectedColor,
                            sound = sound,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        ColorToolTabContent(
                            tab = selectedTab,
                            component = component,
                            selectedColor = selectedColor,
                            appColorTuple = appColorTuple,
                            activePaletteId = activePalette?.id,
                            onSelectPalette = onSelectPalette,
                            onSaveColors = ::saveColorsToActivePalette,
                            sound = sound,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorToolTabContent(
    tab: ColorToolTab,
    component: ColorToolsComponent,
    selectedColor: Color,
    appColorTuple: ColorTuple,
    activePaletteId: String?,
    onSelectPalette: (String?) -> Unit,
    onSaveColors: (List<Color>) -> Unit,
    sound: ColorStageSound,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = tab,
        transitionSpec = {
            fadeIn() togetherWith fadeOut()
        },
        modifier = modifier,
        label = "color_tool_tab"
    ) { currentTab ->
        if (currentTab == ColorToolTab.PALETTE) {
            PaletteEditor(
                component = component,
                selectedColor = selectedColor,
                onColorChange = component::updateSelectedColor,
                selectedPaletteId = activePaletteId,
                onSelectPalette = onSelectPalette,
                onOpenImagePaletteTools = {
                    component.onNavigate(Screen.PaletteTools())
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val scrollState = remember(currentTab) { ScrollState(0) }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (currentTab) {
                    ColorToolTab.INFO -> {
                        ColorInfo(
                            selectedColor = selectedColor,
                            onColorChange = component::updateSelectedColor
                        )
                        Text(
                            text = stringResource(CoreR.string.color_harmonies),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        ColorHarmonies(
                            selectedColor = selectedColor,
                            onSelectColor = component::updateSelectedColor,
                            onSaveToPalette = onSaveColors,
                            sound = sound
                        )
                    }

                    ColorToolTab.MIXING -> ColorMixing(
                        selectedColor = selectedColor,
                        appColorTuple = appColorTuple,
                        onSelectColor = component::updateSelectedColor,
                        onSaveToPalette = onSaveColors
                    )

                    ColorToolTab.SHADING -> ColorShading(
                        selectedColor = selectedColor,
                        onSelectColor = component::updateSelectedColor,
                        onSaveToPalette = onSaveColors,
                        sound = sound
                    )

                    ColorToolTab.HISTOGRAM -> ColorHistogram()

                    ColorToolTab.PALETTE -> Unit
                }
            }
        }
    }
}
