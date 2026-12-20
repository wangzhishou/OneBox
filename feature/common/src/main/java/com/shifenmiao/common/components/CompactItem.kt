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

import androidx.compose.ui.text.intl.Locale
import com.wanbaohe.base.ui.icon.IconAvatar
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.icon.BuildCustomIcon
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.glassBackground

// 胶囊按小批次换行，长列表仍由外层 Lazy 容器按需组合。
const val CapsuleBatchSize = 12

// 长译名预留更宽的列，首页、发现和横向推荐共用同一宽度基准。
@Composable
fun compactGridMinWidth() = when (Locale.current.language) {
    "zh", "ja", "ko" -> 76.dp
    else -> 96.dp
} * LocalDensity.current.fontScale.coerceAtLeast(1f)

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
        val minWidth = compactGridMinWidth()
        val columns = ((maxWidth + gap) / (minWidth + gap)).toInt().coerceAtLeast(1)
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
    val grid = LocalSettingsState.current.itemListStyle == ItemListStyle.Grid
    val title = item.item.title
    val lines = if (grid && Locale.current.language != "zh") 3 else 2
    val palette = TonalCardPaletteDefaults.forIndex(item.item.id)
    var expanded by remember(item.item.id) { mutableStateOf(false) }
    val container = if (grid) modifier else modifier.glassBackground(
        shape = CircleShape,
        color = palette.containerColor,
    )
    Box(container.combinedClickable(
        onClick = onClick,
        onLongClick = menu?.let { { expanded = true } },
    )) {
        if (grid) {
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                IconAvatar(
                    iconName = item.item.iconName,
                    fallbackName = title,
                    size = 46.dp,
                    shape = CircleShape,
                    containerColor = palette.iconContainerColor,
                    tint = palette.iconContentColor,
                    iconSizeRatio = 0.55f,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    highlightedTitle ?: AnnotatedString(title),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    minLines = lines,
                    maxLines = lines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Row(
                Modifier.heightIn(min = 44.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BuildCustomIcon(
                    iconName = item.item.iconName?.takeIf { it.isNotEmpty() } ?: title,
                    fallbackName = title,
                    modifier = Modifier.size(18.dp),
                    tint = palette.iconContentColor,
                )
                Text(
                    highlightedTitle ?: AnnotatedString(title),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (expanded && menu != null) {
            EnhancedDropdownMenu(expanded = true, onDismissRequest = { expanded = false }) {
                menu { expanded = false }
            }
        }
    }
}
