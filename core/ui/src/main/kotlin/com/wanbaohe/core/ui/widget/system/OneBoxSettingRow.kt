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

package com.wanbaohe.core.ui.widget.system

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.wanbaohe.base.ui.card.TonalCardIcon
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults

/** 分组内共享一层玻璃。只有带主状态的入口使用强调图标。 */
@Composable
fun OneBoxSettingRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    endValue: String? = null,
    featured: Boolean = false,
    emphasizeSubtitle: Boolean = false,
    trailingIcon: ImageVector? = Icons.Outlined.LineKeyboardArrowRight,
    control: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    OneBoxListItem(
        modifier = modifier,
        compact = true,
        onClick = onClick,
        leadingContent = {
            if (featured) {
                Box(Modifier.padding(end = 4.dp)) {
                    TonalCardIcon(TonalCardPaletteDefaults.forIndex(0)) { size, tint ->
                        Icon(icon, null, size, tint)
                    }
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 4.dp).size(20.dp),
                    tint = colors.onSurfaceVariant,
                )
            }
        },
        headlineContent = {
            Text(
                title,
                style = if (featured) type.titleMediumEmphasized else type.bodyMediumEmphasized,
                color = colors.onSurface,
            )
        },
        subtitle = if (subtitle.isNullOrBlank()) null else {
            {
                Text(
                    subtitle,
                    style = if (emphasizeSubtitle) type.labelMediumEmphasized else type.bodySmall,
                    color = if (emphasizeSubtitle) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        trailingContent = control ?: trailingIcon?.let { image ->
            {
                if (!endValue.isNullOrBlank()) {
                    Text(
                        endValue,
                        modifier = Modifier.widthIn(max = 128.dp),
                        style = type.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                val size = if (image == Icons.Outlined.LineKeyboardArrowRight) {
                    OneBoxDesignSystem.chevronSize
                } else 16.dp
                Icon(image, null, Modifier.size(size), tint = colors.onSurfaceVariant)
            }
        },
    )
}
