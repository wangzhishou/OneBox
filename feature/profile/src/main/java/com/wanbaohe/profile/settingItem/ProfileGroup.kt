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

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Grid
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
        topPadding = OneBoxDesignSystem.compactSpacing,
        minHeight = 48.dp,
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
        style = if (shortcuts) GlassStyle.Thin else GlassStyle.Regular,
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
    val count = items.count { it != ProfileSetting.AIModelWorkSettings }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp)) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        // 较长的翻译优先排两列，避免单词被窄格拆断。
        val cellWidth = if (Locale.current.language == "zh") 80.dp else 124.dp
        val columns = when {
            count > 0 && maxWidth >= cellWidth * scale * count -> count
            count > 1 && maxWidth >= 160.dp * scale -> 2
            else -> 1
        }
        Grid(
            modifier = Modifier.fillMaxWidth(),
            config = { repeat(columns) { column(1.fr) } },
        ) {
            items.forEach { item ->
                val cell = if (item == ProfileSetting.AIModelWorkSettings) {
                    Modifier.gridItem(columnSpan = columns)
                } else Modifier
                key(item.id) { render(item, cell) }
            }
        }
    }
}
