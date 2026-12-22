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

package com.wanbaohe.core.ui.widget.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.dynamic.theme.rememberAppColorTuple
import com.t8rin.dynamic.theme.rememberColorScheme
import com.t8rin.imagetoolbox.core.settings.presentation.model.asColorTuple
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.t8rin.imagetoolbox.core.settings.domain.model.AppThemePreset
import com.t8rin.imagetoolbox.core.settings.domain.model.NightMode
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsManager
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalThemeRepository
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 主题卡片基准高度（预留两行长语言标题 + 24dp 底部按钮空间），避免选中/删除图标出现时跳动。 */
private val CARD_BASE_HEIGHT = 100.dp
private val CARD_WIDTH = 76.dp
/** 卡片宽度上限：名字很长时才折行，普通中英文名都能清爽展示。 */
private val CARD_MAX_WIDTH = 92.dp
private const val CARD_HORIZONTAL_PADDING_DP = 6
private val CARD_SPACING = 8.dp
private val PALETTE_HEIGHT = 38.dp

/** 跟随系统字体缩放等比加高，保持同行卡片等高且放大字号时底部按钮不溢出。 */
@Composable
private fun rememberCardHeight(reserveActions: Boolean): Dp {
    val fontScale = LocalDensity.current.fontScale
    return remember(fontScale, reserveActions) {
        val height = if (reserveActions) CARD_BASE_HEIGHT else CARD_BASE_HEIGHT - 24.dp
        height + ((fontScale - 1f).coerceAtLeast(0f) * 32f).dp
    }
}

/**
 * 卡片宽度按标题实测宽度来定：先量单行宽度，加上左右内边距，再夹在
 * [CARD_WIDTH]（最小）与 [CARD_MAX_WIDTH]（最大）之间。
 */
@Composable
private fun rememberCardWidth(label: String): Dp {
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelSmall
    val measurer = rememberTextMeasurer()
    return remember(label, style, density) {
        val singleLineWidth = measurer.measure(
            text = AnnotatedString(label),
            style = style,
            maxLines = 1,
            softWrap = false,
        ).size.width
        with(density) {
            (singleLineWidth.toDp() + (CARD_HORIZONTAL_PADDING_DP * 2).dp + 2.dp)
                .coerceIn(CARD_WIDTH, CARD_MAX_WIDTH)
        }
    }
}

/**
 * 可复用的主题预设选择器 —— 横向滚动卡片行 + 新建按钮 + 可选的"更多设置"入口。
 *
 * 在 TopAppBarEmoji 弹窗、DrawerMenu、DisplaySettingItem 中共用。
 *
 * @param wrap true 时卡片自动换行平铺（用于抽屉等窄容器，避免卡片在视口右缘被裁半）；
 *             false 时保持横向滚动卡片行。
 * @param onNavigateToThemeSettings 点击"更多设置"或"+新建"时导航到全屏主题设置页。
 *                                  传 null 时不显示"更多设置"链接。
 */
@Composable
fun ThemePresetSelector(
    modifier: Modifier = Modifier,
    wrap: Boolean = false,
    onNavigateToThemeSettings: (() -> Unit)? = null,
) {
    val settingsManager = LocalSettingsManager.current
    val themeRepository = LocalThemeRepository.current
    val scope = rememberCoroutineScope()

    val allThemes by themeRepository.observeAllThemes()
        .collectAsStateWithLifecycle(initialValue = themeRepository.themesSnapshot)
    val activeThemeId = LocalSettingsState.current.activeThemeId

    // 删除确认状态
    var pendingDeletePreset by remember { mutableStateOf<AppThemePreset?>(null) }

    Column(modifier = modifier) {
        // ── 标题行 ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTheme,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.theme_preset_section),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (onNavigateToThemeSettings != null) {
                Row(
                    modifier = Modifier
                        .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                        .clickable { onNavigateToThemeSettings() }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.theme_preset_more_settings),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (wrap) {
            ThemePresetGrid(
                allThemes = allThemes,
                activeThemeId = activeThemeId,
                onCreate = onNavigateToThemeSettings,
                onSelect = { preset ->
                    scope.launch {
                        settingsManager.applyThemePreset(preset)
                        settingsManager.setNightMode(preset.nightMode)
                    }
                },
                onDelete = { pendingDeletePreset = it },
            )
        } else {
            ThemePresetRow(
                allThemes = allThemes,
                activeThemeId = activeThemeId,
                onCreate = onNavigateToThemeSettings,
                onSelect = { preset ->
                    scope.launch {
                        settingsManager.applyThemePreset(preset)
                        settingsManager.setNightMode(preset.nightMode)
                    }
                },
                onDelete = { pendingDeletePreset = it },
            )
        }
    }

    // ── 删除确认弹窗 ──
    pendingDeletePreset?.let { preset ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { pendingDeletePreset = null },
            title = { Text(stringResource(R.string.theme_delete_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.theme_delete_confirm_message,
                        preset.displayName(),
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        themeRepository.deleteUserTheme(preset.id)
                        if (preset.id == activeThemeId) {
                            // 删除的是当前主题: 回落到默认主题, 同样带上它的日夜模式
                            settingsManager.applyThemePreset(AppThemePreset.Default)
                            settingsManager.setNightMode(AppThemePreset.Default.nightMode)
                        }
                    }
                    pendingDeletePreset = null
                }) {
                    Text(stringResource(R.string.theme_delete_confirm_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePreset = null }) {
                    Text(stringResource(R.string.theme_delete_confirm_cancel))
                }
            },
        )
    }
}

/** 主题快捷选择和完整设置页共用，新建图片主题后自动定位到选中卡片。 */
@Composable
fun ThemePresetRow(
    allThemes: List<AppThemePreset>,
    activeThemeId: String,
    onCreate: (() -> Unit)?,
    onSelect: (AppThemePreset) -> Unit,
    onDelete: (AppThemePreset) -> Unit,
    modifier: Modifier = Modifier,
    onCopy: ((AppThemePreset) -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    // 显示“新建主题”卡片时它占第 0 项，主题索引需要 +1。
    val hasCreateCard = onCreate != null
    val selectedIndexInRow = remember(activeThemeId, allThemes, hasCreateCard) {
        val themeIndex = allThemes.indexOfFirst { it.id == activeThemeId }
        if (themeIndex >= 0) themeIndex + if (hasCreateCard) 1 else 0 else -1
    }

    LaunchedEffect(selectedIndexInRow) {
        if (selectedIndexInRow < 0) return@LaunchedEffect
        // 选中项已经完整露出来就不动,避免一进页面把「新建」顶出屏幕。
        snapshotFlow { listState.layoutInfo }
            .first { it.visibleItemsInfo.isNotEmpty() }
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.find { it.index == selectedIndexInRow }
        val fullyVisible = item != null &&
            item.offset >= info.viewportStartOffset &&
            item.offset + item.size <= info.viewportEndOffset
        if (!fullyVisible) {
            listState.animateScrollToItem(selectedIndexInRow)
        }
    }

    val shadowRoom = if (
        LocalSettingsState.current.drawContainerShadows &&
        LocalSettingsState.current.isGlassAlphaEnabled
    ) 12.dp else 0.dp

    val reserveActions = onCopy != null || remember(allThemes) { allThemes.any { !it.isBuiltin } }
    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(CARD_SPACING),
        flingBehavior = rememberSnapFlingBehavior(listState),
        cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) },
    ) {
        if (onCreate != null) {
            item(key = "create", contentType = "create") {
                Box(Modifier.padding(vertical = shadowRoom)) {
                    CreateThemeCard(reserveActions = reserveActions, onClick = onCreate)
                }
            }
        }
        items(allThemes, key = { it.id }, contentType = { "preset" }) { preset ->
            ThemePresetCard(
                modifier = Modifier.padding(vertical = shadowRoom),
                reserveActions = reserveActions,
                preset = preset,
                isSelected = preset.id == activeThemeId,
                onClick = { onSelect(preset) },
                onDelete = if (!preset.isBuiltin) ({ onDelete(preset) }) else null,
                onCopy = onCopy?.let { copy -> { copy(preset) } },
            )
        }
    }
}

/** 窄容器（抽屉）用的换行平铺变体：与 [ThemePresetRow] 同卡片同行为，仅布局换行。 */
@Composable
fun ThemePresetGrid(
    allThemes: List<AppThemePreset>,
    activeThemeId: String,
    onCreate: (() -> Unit)?,
    onSelect: (AppThemePreset) -> Unit,
    onDelete: (AppThemePreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shadowRoom = if (
        LocalSettingsState.current.drawContainerShadows &&
        LocalSettingsState.current.isGlassAlphaEnabled
    ) 12.dp else 0.dp

    val reserveActions = remember(allThemes) { allThemes.any { !it.isBuiltin } }
    FlexBox(
        modifier = modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            columnGap(CARD_SPACING)
            rowGap(CARD_SPACING)
        },
    ) {
        if (onCreate != null) {
            Box(Modifier.padding(vertical = shadowRoom)) {
                CreateThemeCard(reserveActions = reserveActions, onClick = onCreate)
            }
        }
        allThemes.forEach { preset ->
            ThemePresetCard(
                modifier = Modifier.padding(vertical = shadowRoom),
                reserveActions = reserveActions,
                preset = preset,
                isSelected = preset.id == activeThemeId,
                onClick = { onSelect(preset) },
                onDelete = if (!preset.isBuiltin) ({ onDelete(preset) }) else null,
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════
//  主题预设卡片（内部组件）
// ══════════════════════════════════════════════════════════════

@Composable
private fun ThemePresetCard(
    modifier: Modifier = Modifier,
    preset: AppThemePreset,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
    reserveActions: Boolean = onCopy != null || onDelete != null,
) {
    val scheme = rememberPresetScheme(preset)
    val containerColor = lerp(scheme.surface, scheme.primary, if (isSelected) 0.13f else 0.045f)
    val label = preset.displayName()
    val cardWidth = rememberCardWidth(label)
    val cardHeight = rememberCardHeight(reserveActions)
    val shape = RoundedCornerShape(13.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(cardWidth)
            .height(cardHeight)
            .clip(shape)
            .background(containerColor)
            .clickable { onClick() }
            .padding(bottom = 4.dp)
    ) {
        ThemePalette(scheme, isSelected)
        Spacer(Modifier.weight(1f))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) scheme.primary else scheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = CARD_HORIZONTAL_PADDING_DP.dp),
        )

        Spacer(modifier = Modifier.weight(1f))

        // 同行预留等高操作区，避免标题错位。
        if (reserveActions && onCopy == null && onDelete == null) {
            Spacer(Modifier.height(24.dp))
        } else if (onCopy != null || onDelete != null) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (onCopy != null) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable { onCopy() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.theme_preset_copy),
                            modifier = Modifier.size(14.dp),
                            tint = if (isSelected) scheme.primary
                            else scheme.onSurfaceVariant.copy(alpha = 0.75f),
                        )
                    }
                }
                if (onDelete != null) {
                    if (onCopy != null) Spacer(modifier = Modifier.width(2.dp))
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable { onDelete() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.theme_preset_delete),
                            modifier = Modifier.size(14.dp),
                            tint = scheme.error.copy(alpha = 0.75f),
                        )
                    }
                }
            }
        }
    }
}

/** 与应用主题使用相同的调色板生成器，预览不读取当前主题的颜色。 */
@Composable
private fun rememberPresetScheme(preset: AppThemePreset): ColorScheme {
    val settings = LocalSettingsState.current
    val dark = when (preset.nightMode) {
        NightMode.System -> isSystemInDarkTheme()
        else -> preset.nightMode == NightMode.Dark
    }
    val seed = remember(preset.colorTupleString) { preset.colorTupleString.asColorTuple() }
    val tuple = if (preset.isDynamicColors) {
        rememberAppColorTuple(seed, dynamicColor = true, darkTheme = dark)
    } else seed
    return rememberColorScheme(
        isDarkTheme = dark,
        amoledMode = settings.isAmoledMode,
        colorTuple = tuple,
        style = settings.themeStyle,
        contrastLevel = settings.themeContrastLevel,
        specVersion = settings.themeColorSpec,
        dynamicColor = preset.isDynamicColors,
        isInvertColors = settings.isInvertThemeColors,
        colorBlindType = settings.colorBlindType,
    )
}

/** 主容器色占一半，另两种容器色上下拼接。 */
@Composable
private fun ThemePalette(scheme: ColorScheme, isSelected: Boolean) {
    Row(Modifier.fillMaxWidth().height(PALETTE_HEIGHT)) {
        Box(
            Modifier.weight(1f).fillMaxHeight().background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) {
                Box(
                    Modifier.size(20.dp).background(scheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Box(Modifier.fillMaxWidth().weight(1f).background(scheme.secondaryContainer))
            Box(Modifier.fillMaxWidth().weight(1f).background(scheme.tertiaryContainer))
        }
    }
}

@Composable
private fun CreateThemeCard(reserveActions: Boolean = true, onClick: () -> Unit) {
    val label = stringResource(R.string.theme_preset_create)
    val cardWidth = rememberCardWidth(label)
    val cardHeight = rememberCardHeight(reserveActions)
    val shape = RoundedCornerShape(13.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .clip(shape)
            .glassBackground(
                style = GlassStyle.Regular,
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = shape,
                borderWidth = 0.dp,
            )
            .clickable { onClick() }
            .padding(bottom = 4.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(PALETTE_HEIGHT)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = CARD_HORIZONTAL_PADDING_DP.dp),
        )
        Spacer(Modifier.weight(1f))
        if (reserveActions) Spacer(Modifier.height(24.dp))
    }
}
