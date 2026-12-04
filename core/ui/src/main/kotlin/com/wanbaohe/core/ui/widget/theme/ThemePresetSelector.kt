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

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.rememberAsyncImagePainter
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.Constants
import com.shifenmiao.storage.AppSharedStorage
import com.t8rin.imagetoolbox.core.resources.icons.Theme
import com.t8rin.imagetoolbox.core.settings.domain.model.AppThemePreset
import com.t8rin.imagetoolbox.core.settings.domain.model.NightMode
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsManager
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalThemeRepository
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.glassSelectionBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDarkMode
import com.t8rin.imagetoolbox.core.resources.icons.Transparency
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlurOn
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/** 主题卡片固定高度，避免选中/删除图标出现时跳动。两行标题留给阿语等较长名字。 */
private val CARD_FIXED_HEIGHT = 136.dp
private val CARD_WIDTH = 64.dp
/** 卡片宽度上限：名字真的很长时才折行，普通中文四字名远远到不了。 */
private val CARD_MAX_WIDTH = 96.dp
private const val CARD_HORIZONTAL_PADDING_DP = 4
private val CARD_SPACING = 8.dp

/**
 * 卡片宽度按标题实测宽度来定：先量单行宽度，加上左右内边距，再夹在
 * [CARD_WIDTH]（最小）与 [CARD_MAX_WIDTH]（最大）之间。
 *
 * 之前宽度写死 64dp，系统字号一放大四字标题就放不下，被折成「新建主 / 题」
 * 这种 3+1 的孤字。整体放大字号的人本来就多，卡片跟着长一点比把字切两半强。
 * 字号为默认值时单行宽度仍小于 64dp，宽度不变。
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
            (singleLineWidth.toDp() + (CARD_HORIZONTAL_PADDING_DP * 2).dp + 1.dp)
                .coerceIn(CARD_WIDTH, CARD_MAX_WIDTH)
        }
    }
}

/**
 * 可复用的主题预设选择器 —— 横向滚动卡片行 + 新建按钮 + 可选的"更多设置"入口。
 *
 * 在 TopAppBarEmoji 弹窗、DrawerMenu、DisplaySettingItem 中共用。
 *
 * @param onNavigateToThemeSettings 点击"更多设置"或"+新建"时导航到全屏主题设置页。
 *                                  传 null 时不显示"更多设置"链接。
 */
@Composable
fun ThemePresetSelector(
    modifier: Modifier = Modifier,
    onNavigateToThemeSettings: (() -> Unit)? = null,
) {
    val settingsManager = LocalSettingsManager.current
    val themeRepository = LocalThemeRepository.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val allThemes by themeRepository.observeAllThemes()
        .collectAsState(initial = themeRepository.themesSnapshot)
    val activeThemeId = LocalSettingsState.current.activeThemeId

    // 删除确认状态
    var pendingDeletePreset by remember { mutableStateOf<AppThemePreset?>(null) }

    // 行内第 0 项是“新建主题”卡片，因此主题索引需要 +1。
    val selectedIndexInRow = remember(activeThemeId, allThemes) {
        val themeIndex = allThemes.indexOfFirst { it.id == activeThemeId }
        if (themeIndex >= 0) themeIndex + 1 else -1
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        // ── 横向滚动主题卡片。停靠时按整张卡片对齐,名字不会停在半个词上。──
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(CARD_SPACING),
            flingBehavior = rememberSnapFlingBehavior(listState),
        ) {
            item {
                Box(Modifier.padding(vertical = shadowRoom)) {
                    CreateThemeCard(
                        onClick = {
                            onNavigateToThemeSettings?.invoke()
                        }
                    )
                }
            }
            items(allThemes, key = { it.id }) { preset ->
                ThemePresetCard(
                    modifier = Modifier.padding(vertical = shadowRoom),
                    preset = preset,
                    isSelected = preset.id == activeThemeId,
                    onClick = {
                        scope.launch {
                            settingsManager.applyThemePreset(preset)
                            // 点选预设 = 连它自带的日夜模式一起切过去
                            settingsManager.setNightMode(preset.nightMode)
                        }
                    },
                    onDelete = if (!preset.isBuiltin) {
                        { pendingDeletePreset = preset }
                    } else null,
                )
            }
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

// ══════════════════════════════════════════════════════════════
//  主题预设卡片（内部组件）
// ══════════════════════════════════════════════════════════════

@Composable
fun ThemePresetCard(
    modifier: Modifier = Modifier,
    preset: AppThemePreset,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onCopy: (() -> Unit)? = null,
) {
    val containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceContainerLow

    val label = preset.displayName()
    val cardWidth = rememberCardWidth(label)

    val shape = MaterialTheme.shapes.medium
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(cardWidth)
            .height(CARD_FIXED_HEIGHT)
            .glassSelectionBackground(
                selected = isSelected,
                style = GlassStyle.Regular,
                color = containerColor,
                shape = shape
            )
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        val backgroundUri = preset.customBackgroundImageUri
        // 首启隐私协议未同意前不发起任何网络请求(F-Droid 合规红线):
        // 远程主题背景图退化为配色预览圆点, 同意后随下次组合自动恢复
        val remoteBgAllowed = AppSharedStorage.loadPrivacyPolicyVersion() >= Constants.PRIVACY_POLICY_VERSION
        if (preset.isDynamicColors) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .glassBackground(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStar, null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else if (backgroundUri != null && remoteBgAllowed) {
            Image(
                painter = rememberAsyncImagePainter(model = backgroundUri),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape),
            )
        } else {
            ThemeMiniPreview(preset, Modifier.size(40.dp))
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        // 特效图标
        Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
        ) {
            if (preset.isGlassmorphismEnabled) {
                Icon(
                    com.t8rin.imagetoolbox.core.resources.Icons.Filled.Transparency, null, Modifier.size(10.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
            if (preset.isLiquidGlassEnabled) {
                Icon(
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlurOn, null, Modifier.size(10.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
            if (preset.nightMode == NightMode.Dark) {
                Icon(
                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDarkMode, null, Modifier.size(10.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // ── 选中 + 复制 + 删除 放在同一行 ──
        if (isSelected || onCopy != null || onDelete != null) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isSelected) {
                    Icon(
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check, null,
                        Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                if (onCopy != null) {
                    if (isSelected) Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ContentCopy,
                        stringResource(R.string.theme_preset_copy),
                        Modifier
                            .size(14.dp)
                            .clickable { onCopy() },
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                }
                if (onDelete != null) {
                    if (isSelected || onCopy != null) Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                        stringResource(R.string.theme_preset_delete),
                        Modifier
                            .size(14.dp)
                            .clickable { onDelete() },
                        tint = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }
}

/**
 * 主题卡片上的迷你预览: 一个"页面"里放一张"卡片"。
 *
 * 之前只有四色饼图 + 三个 10dp 小图标, 14 套主题全靠四字名字区分, 看不出
 * 有没有背景层、卡片透不透、圆角性格。这里把三件事直接画出来:
 * - 底: 有背景层(网格渐变 / 自定义图)才画渐变, 否则是纯 surface;
 * - 卡片: 玻璃开启时按 glassBaseAlpha 叠透明度, 关闭时实心;
 * - 圆角: 以 6dp 为 100% 基准, 0f 直角 / 2f 加倍。
 */
@Composable
fun ThemeMiniPreview(
    preset: AppThemePreset,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = remember(preset.colorTupleString, preset.isDynamicColors) {
        if (preset.isDynamicColors) emptyList()
        else AppThemePreset.parseColorTuple(preset.colorTupleString).mapNotNull { intColor ->
            intColor.takeIf { it != 0 }?.let { Color(it) }
        }
    }
    val primary = colors.getOrNull(0) ?: scheme.primary
    val tertiary = colors.getOrNull(2) ?: scheme.tertiary
    val surface = colors.getOrNull(3) ?: scheme.surface

    val hasBackdrop = preset.isMeshGradientBackgroundEnabled ||
        preset.customBackgroundImageUri != null
    val backdropBrush: Brush = if (hasBackdrop) {
        Brush.linearGradient(listOf(primary, tertiary))
    } else {
        SolidColor(surface)
    }

    // 圆角性格: 6dp = 100%, 0f 直角, 2f 加倍; 上限 12dp 免得预览糊成一个圆
    val cardCorner = RoundedCornerShape(
        (6.dp * preset.cornerRadiusScale).coerceIn(0.dp, 12.dp)
    )
    val cardColor = if (preset.isGlassmorphismEnabled) {
        surface.copy(alpha = preset.glassBaseAlpha.coerceIn(0.15f, 1f))
    } else {
        scheme.surfaceContainerHigh
    }
    // 描边只在真的有背景层时画, 与 effectiveGlassBorderAlpha 的行为保持一致
    val borderAlpha = if (hasBackdrop) preset.glassBorderAlpha.coerceIn(0f, 1f) else 0f

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(backdropBrush),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 24.dp, height = 16.dp)
                .clip(cardCorner)
                .background(cardColor)
                .then(
                    if (borderAlpha > 0f) Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = borderAlpha),
                        shape = cardCorner,
                    ) else Modifier
                )
        )
    }
}

@Composable
fun CreateThemeCard(onClick: () -> Unit) {
    val label = stringResource(R.string.theme_preset_create)
    val cardWidth = rememberCardWidth(label)
    val shape = MaterialTheme.shapes.medium
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(cardWidth)
            .height(CARD_FIXED_HEIGHT)
            .glassSelectionBackground(
                selected = false,
                style = GlassStyle.Regular,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = shape
            )
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .glassBackground(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add, null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}



