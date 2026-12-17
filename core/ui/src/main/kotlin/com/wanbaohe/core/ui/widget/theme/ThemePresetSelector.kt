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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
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
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlurOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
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
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 主题卡片基准高度（预留两行长语言标题 + 24dp 底部按钮空间），避免选中/删除图标出现时跳动。 */
private val CARD_BASE_HEIGHT = 144.dp
private val CARD_WIDTH = 84.dp
/** 卡片宽度上限：名字很长时才折行，普通中英文名都能清爽展示。 */
private val CARD_MAX_WIDTH = 104.dp
private const val CARD_HORIZONTAL_PADDING_DP = 6
private val CARD_SPACING = 8.dp
private val PREVIEW_HEIGHT = 54.dp
private val COLOR_STRIP_HEIGHT = 7.dp

/** 跟随系统字体缩放等比加高，保持同行卡片等高且放大字号时底部按钮不溢出。 */
@Composable
private fun rememberCardHeight(): Dp {
    val fontScale = LocalDensity.current.fontScale
    return remember(fontScale) {
        CARD_BASE_HEIGHT + ((fontScale - 1f).coerceAtLeast(0f) * 32f).dp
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
        .collectAsStateWithLifecycle(initialValue = themeRepository.themesSnapshot)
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
    else MaterialTheme.colorScheme.surfaceContainer

    val label = preset.displayName()
    val cardWidth = rememberCardWidth(label)
    val cardHeight = rememberCardHeight()
    // 首启隐私协议未同意前不发起任何网络请求(F-Droid 合规红线)；不缓存以保证同意后随下次组合自动恢复
    val remoteBgAllowed = AppSharedStorage.loadPrivacyPolicyVersion() >= Constants.PRIVACY_POLICY_VERSION

    val shape = MaterialTheme.shapes.medium
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(cardWidth)
            .height(cardHeight)
            .clip(shape)
            .glassBackground(
                style = if (isSelected) GlassStyle.Thick else GlassStyle.Regular,
                color = containerColor,
                shape = shape,
                borderWidth = 0.dp,
            )
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = CARD_HORIZONTAL_PADDING_DP.dp)
    ) {
        // 1. 统一迷你画布：一眼看清有没有背景层（壁纸 / 流光 / 素底）、深浅调、玻璃质感与圆角性格
        ThemeMiniPreview(
            preset = preset,
            isSelected = isSelected,
            remoteBgAllowed = remoteBgAllowed,
            modifier = Modifier
                .fillMaxWidth()
                .height(PREVIEW_HEIGHT),
        )

        Spacer(modifier = Modifier.height(5.dp))

        // 2. 四色主题色带：Primary / Secondary / Tertiary / Surface 一览无余
        ThemeColorStrip(
            preset = preset,
            modifier = Modifier
                .fillMaxWidth()
                .height(COLOR_STRIP_HEIGHT),
        )

        Spacer(modifier = Modifier.height(5.dp))

        // 3. 主题名称（保留两行给俄语/阿语/印地语等长名称）
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.weight(1f))

        // 4. 底部轻操作区（放大点击热区到 24dp，选中勾已上移至预览窗右上角）
        if (onCopy != null || onDelete != null) {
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
                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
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
                            tint = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.75f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 主题卡片上的统一迷你预览画布：
 * - 底图层：壁纸图 / 三色流光渐变 / 纯色素底（深色预设自动以深底预览，无需靠月亮小图标猜）
 * - 前景层：迷你卡片按 [AppThemePreset.isGlassmorphismEnabled]、[AppThemePreset.glassBaseAlpha]
 *   与 [AppThemePreset.cornerRadiusScale] 绘制（0% 直角主题直接呈锐利直角卡片）
 * - 选中态：右上角固定小圆勾；液态玻璃在左上角给极简角标
 */
@Composable
fun ThemeMiniPreview(
    preset: AppThemePreset,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    remoteBgAllowed: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val colors = remember(preset.colorTupleString, preset.isDynamicColors) {
        if (preset.isDynamicColors) emptyList()
        else AppThemePreset.parseColorTuple(preset.colorTupleString).mapNotNull { intColor ->
            intColor.takeIf { it != 0 }?.let { Color(it) }
        }
    }
    val primary = colors.getOrNull(0) ?: scheme.primary
    val secondary = colors.getOrNull(1) ?: scheme.secondary
    val tertiary = colors.getOrNull(2) ?: scheme.tertiary
    val surface = colors.getOrNull(3) ?: scheme.surface

    val backgroundUri = preset.customBackgroundImageUri
    val hasCustomImage = backgroundUri != null && remoteBgAllowed
    val hasBackdrop = preset.isMeshGradientBackgroundEnabled || hasCustomImage
    val isDarkPreview = preset.nightMode == NightMode.Dark

    val outerCorner = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .clip(outerCorner)
            .then(
                when {
                    preset.isDynamicColors -> Modifier.background(
                        Brush.linearGradient(
                            listOf(scheme.primaryContainer, scheme.tertiaryContainer)
                        )
                    )
                    hasCustomImage -> Modifier.background(scheme.surfaceContainer)
                    preset.isMeshGradientBackgroundEnabled -> Modifier.background(
                        Brush.linearGradient(listOf(primary, secondary, tertiary))
                    )
                    else -> {
                        val plainBg = if (isDarkPreview) {
                            lerp(Color(0xFF171920), primary, 0.14f)
                        } else {
                            lerp(Color(0xFFF6F6FA), surface, 0.22f)
                        }
                        Modifier.background(SolidColor(plainBg))
                    }
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        // 壁纸底图
        if (!preset.isDynamicColors && hasCustomImage) {
            Image(
                painter = rememberAsyncImagePainter(model = backgroundUri),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (!preset.isDynamicColors && preset.isMeshGradientBackgroundEnabled) {
            // 流光背景按深浅模式压暗或提柔，让深色流光一眼可辨
            val scrim = if (isDarkPreview) Color(0xFF0E1118).copy(alpha = 0.56f)
            else Color.White.copy(alpha = 0.14f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrim)
            )
        }

        // 前景内容：动态取色显示星标，其余主题显示迷你界面卡片
        if (preset.isDynamicColors) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineStar,
                contentDescription = null,
                tint = scheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
            )
        } else {
            val cardCorner = RoundedCornerShape(
                (6.dp * preset.cornerRadiusScale).coerceIn(0.dp, 12.dp)
            )
            val accentCorner = RoundedCornerShape(
                (2.dp * preset.cornerRadiusScale).coerceIn(0.dp, 4.dp)
            )
            val cardColor = when {
                preset.isGlassmorphismEnabled && isDarkPreview ->
                    Color.White.copy(alpha = (1f - preset.glassBaseAlpha * 0.65f).coerceIn(0.18f, 0.44f))
                preset.isGlassmorphismEnabled ->
                    Color.White.copy(alpha = preset.glassBaseAlpha.coerceIn(0.42f, 0.86f))
                isDarkPreview -> lerp(Color(0xFF232632), primary, 0.18f)
                else -> Color.White.copy(alpha = 0.94f)
            }
            val borderAlpha = if (hasBackdrop && preset.isGlassmorphismEnabled) {
                preset.glassBorderAlpha.coerceIn(0f, 1f)
            } else 0f

            Box(
                modifier = Modifier
                    .size(width = 42.dp, height = 24.dp)
                    .clip(cardCorner)
                    .background(cardColor)
                    .then(
                        if (borderAlpha > 0f) Modifier.border(
                            width = 0.75.dp,
                            color = Color.White.copy(alpha = borderAlpha),
                            shape = cardCorner,
                        ) else Modifier
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                // 迷你强调色条，让实心/素底主题（如直角锐紫）也有清晰的卡片层次
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(width = 16.dp, height = 5.dp)
                        .clip(accentCorner)
                        .background(primary)
                )
            }
        }

        // 液态玻璃极简角标（左上角）
        if (preset.isLiquidGlassEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineBlurOn,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(10.dp),
                )
            }
        }

        // 选中角标（右上角）
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Check,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(10.dp),
                )
            }
        }
    }
}

/**
 * 主题四色条：并排展示 Primary / Secondary / Tertiary / Surface，
 * 让每套主题（包括带壁纸和单色主题）的配色方案一目了然。
 */
@Composable
private fun ThemeColorStrip(
    preset: AppThemePreset,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val swatches = remember(preset.colorTupleString, preset.isDynamicColors, scheme) {
        if (preset.isDynamicColors) {
            listOf(
                scheme.primary,
                scheme.secondary,
                scheme.tertiary,
                scheme.surfaceContainerHigh,
            )
        } else {
            val parsed = AppThemePreset.parseColorTuple(preset.colorTupleString)
                .mapNotNull { intColor -> intColor.takeIf { it != 0 }?.let { Color(it) } }
            if (parsed.size >= 4) parsed.take(4)
            else listOf(
                parsed.getOrNull(0) ?: scheme.primary,
                parsed.getOrNull(1) ?: scheme.secondary,
                parsed.getOrNull(2) ?: scheme.tertiary,
                parsed.getOrNull(3) ?: scheme.surfaceContainerHigh,
            )
        }
    }

    Row(
        modifier = modifier.clip(RoundedCornerShape(4.dp)),
    ) {
        swatches.forEach { color ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}

@Composable
fun CreateThemeCard(onClick: () -> Unit) {
    val label = stringResource(R.string.theme_preset_create)
    val cardWidth = rememberCardWidth(label)
    val cardHeight = rememberCardHeight()
    val shape = MaterialTheme.shapes.medium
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
            .padding(vertical = 8.dp, horizontal = CARD_HORIZONTAL_PADDING_DP.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PREVIEW_HEIGHT)
                .glassBackground(
                    style = GlassStyle.Thin,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(8.dp),
                    borderWidth = 0.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.height(5.dp + COLOR_STRIP_HEIGHT + 5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
