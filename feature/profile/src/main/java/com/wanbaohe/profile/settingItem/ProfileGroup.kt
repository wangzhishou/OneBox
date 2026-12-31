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

package com.wanbaohe.profile.settingItem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.CompactItemGroup
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxExpandableSectionHeader
import com.wanbaohe.profile.model.ProfileSetting

@Composable
internal fun ProfileGroup(
    group: ProfileSetting,
    items: List<ProfileSetting>,
    render: @Composable (ProfileSetting, Modifier) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    OneBoxExpandableSectionHeader(
        title = stringResource(group.groupTitle),
        expanded = expanded,
        modifier = Modifier.fillMaxWidth(),
        topPadding = OneBoxDesignSystem.itemSpacing,
        minHeight = 44.dp,
        showActionLabel = false,
        onToggle = { expanded = !expanded },
    )
    if (!expanded) return

    val style = LocalSettingsState.current.itemListStyle
    val ai = group == ProfileSetting.AIGroup
    val shortcuts = group.usesShortcutGrid(style)
    if (style != ItemListStyle.Columns && !shortcuts) {
        CompactItemGroup(items.size) { index, cell -> render(items[index], cell) }
        return
    }
    val color = if (ai) TonalCardPaletteDefaults.forIndex(1).containerColor
        else MaterialTheme.colorScheme.surfaceContainer
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = OneBoxDesignSystem.sectionCardShape,
        style = GlassStyle.Thin,
        colors = tintedGlassCardColors(color),
        borderWidth = 0.dp,
    ) {
        if (shortcuts) {
            ProfileShortcutGrid(items, render)
        } else {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                items.forEach { item -> key(item.id) { render(item, Modifier) } }
            }
        }
    }
}

private fun ProfileSetting.usesShortcutGrid(style: ItemListStyle): Boolean = when (this) {
    ProfileSetting.AIGroup -> style != ItemListStyle.Capsule
    ProfileSetting.OperateGroup, ProfileSetting.SettingGroup -> style == ItemListStyle.Columns
    else -> false
}

internal fun ProfileSetting.isShortcut(style: ItemListStyle): Boolean =
    this != ProfileSetting.AIModelWorkSettings && ProfileSetting.entries.any { group ->
        group.usesShortcutGrid(style) && this in group.settingsList.orEmpty()
    }

@Composable
private fun ProfileShortcutGrid(
    items: List<ProfileSetting>,
    render: @Composable (ProfileSetting, Modifier) -> Unit,
) {
    val headers = items.filter { it == ProfileSetting.AIModelWorkSettings }
    val shortcuts = items.filterNot { it == ProfileSetting.AIModelWorkSettings }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp)) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        // 中文短标题支持更紧凑的单格宽度，常规手机可 5 项排 1 行；放不下时按最少行数均衡折行居中。
        val minCellWidth = if (Locale.current.language == "zh") 64.dp else 104.dp
        val maxCols = (maxWidth / (minCellWidth * scale)).toInt().coerceAtLeast(1)
        val columns = balancedShortcutColumns(shortcuts.size, maxCols)
        val slotWidth = maxWidth / columns
        Column(Modifier.fillMaxWidth()) {
            headers.forEach { item ->
                key(item.id) { render(item, Modifier.fillMaxWidth()) }
            }
            shortcuts.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.Top,
                ) {
                    rowItems.forEach { item ->
                        key(item.id) { render(item, Modifier.width(slotWidth)) }
                    }
                }
            }
        }
    }
}

private fun balancedShortcutColumns(count: Int, maxCols: Int): Int {
    if (count <= 1) return 1
    val capped = maxCols.coerceIn(1, count)
    val rows = (count + capped - 1) / capped
    return (count + rows - 1) / rows
}
