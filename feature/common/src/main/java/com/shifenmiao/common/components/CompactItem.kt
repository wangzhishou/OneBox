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

package com.shifenmiao.common.components

import com.wanbaohe.core.ui.widget.system.OneBoxThemedIconBadge
import com.wanbaohe.base.ui.card.TonalCardPalette
import androidx.compose.ui.graphics.vector.ImageVector
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.intl.Locale
import com.wanbaohe.base.ui.icon.IconAvatar
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.storage.AppSharedStorage
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.icon.BuildCustomIcon
import com.wanbaohe.base.ui.card.CardDropdownMenu
import com.wanbaohe.core.ui.widget.glass.glassBackground

// 胶囊按小批次换行，长列表仍由外层 Lazy 容器按需组合。
const val CapsuleBatchSize = 12

// 普通手机保持四列，长译名由标题换行承接。窄窗和大字号按可用宽度减列。
@Composable
fun compactGridColumns(width: Dp, gap: Dp): Int {
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    if (width in 284.dp..519.dp && scale <= 1.15f) return 4
    val minWidth = 84.dp * scale
    return ((width + gap) / (minWidth + gap)).toInt().coerceAtLeast(1)
}

@Composable
fun CompactItemGroup(
    count: Int,
    content: @Composable (index: Int, modifier: Modifier) -> Unit,
) {
    val grid = LocalSettingsState.current.itemListStyle == ItemListStyle.Grid
    val gap = 8.dp
    if (!grid) {
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(gap)
                rowGap(gap)
            },
        ) {
            repeat(count) { content(it, Modifier) }
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = compactGridColumns(maxWidth, gap)
        val cell = Modifier.width(((maxWidth + gap) / columns - gap).coerceAtLeast(0.dp))
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (start in 0 until count step columns) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (index in start until minOf(start + columns, count)) content(index, cell)
                }
            }
        }
    }
}

@Composable
fun CompactItem(
    item: ItemWithCategoriesAndStats,
    modifier: Modifier = Modifier,
    highlightedTitle: AnnotatedString? = null,
    menu: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)? = null,
    onClick: () -> Unit,
) {
    val title = item.item.title
    val palette = TonalCardPaletteDefaults.forIndex(item.item.id)
    key(item.item.id) {
        CompactEntry(
            title = highlightedTitle ?: AnnotatedString(title),
            palette = palette,
            modifier = modifier,
            menu = menu,
            onClick = onClick,
        ) { grid ->
            if (grid) {
                IconAvatar(
                    iconName = item.item.iconName,
                    fallbackName = title,
                    size = 46.dp,
                    shape = OneBoxDesignSystem.pillShape,
                    containerColor = palette.iconContainerColor,
                    tint = palette.iconContentColor,
                    iconSizeRatio = 0.55f,
                )
            } else {
                BuildCustomIcon(
                    iconName = item.item.iconName?.takeIf { it.isNotEmpty() } ?: title,
                    fallbackName = title,
                    modifier = Modifier.size(18.dp),
                    tint = palette.iconContentColor,
                )
            }
        }
    }
}

@Composable
fun CompactSetting(
    title: String,
    icon: ImageVector,
    themeIndex: Int,
    modifier: Modifier,
    onClick: () -> Unit,
    control: (@Composable RowScope.() -> Unit)? = null,
) {
    val palette = TonalCardPaletteDefaults.forIndex(themeIndex)
    CompactEntry(
        title = AnnotatedString(title),
        palette = palette,
        modifier = modifier,
        onClick = onClick,
        hasControl = control != null,
        setting = true,
    ) { grid ->
        when {
            control != null -> Row(verticalAlignment = Alignment.CenterVertically, content = control)
            grid -> OneBoxThemedIconBadge(icon = icon, themeIndex = themeIndex)
            else -> Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = palette.iconContentColor)
        }
    }
}

@Composable
private fun CompactEntry(
    title: AnnotatedString,
    palette: TonalCardPalette,
    modifier: Modifier,
    menu: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)? = null,
    onClick: () -> Unit,
    hasControl: Boolean = false,
    setting: Boolean = false,
    leading: @Composable (grid: Boolean) -> Unit,
) {
    val grid = LocalSettingsState.current.itemListStyle == ItemListStyle.Grid
    val lines = if (grid && Locale.current.language != "zh") 3 else 2
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    val container = modifier.glassBackground(
        shape = if (grid) MaterialTheme.shapes.large else OneBoxDesignSystem.pillShape,
        style = if (grid) GlassStyle.Thin else GlassStyle.Regular,
        color = palette.containerColor,
    )
    Box(container.combinedClickable(
        onClick = onClick,
        onLongClick = menu?.let {
            {
                AppSharedStorage.markOnboardingHintShown(AppSharedStorage.ONBOARDING_HINT_CARD_LONG_PRESS)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                expanded = true
            }
        },
    )) {
        if (grid) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.height(46.dp), contentAlignment = Alignment.Center) { leading(true) }
                Spacer(Modifier.height(6.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.titleColor,
                    textAlign = TextAlign.Center,
                    minLines = lines,
                    maxLines = lines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Row(
                Modifier
                    .heightIn(min = if (setting) 48.dp else 44.dp)
                    .padding(horizontal = 12.dp, vertical = if (hasControl) 0.dp else 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading(false)
                Text(
                    title,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (expanded && menu != null) {
            CardDropdownMenu(onDismiss = { expanded = false }, content = menu)
        }
    }
}
