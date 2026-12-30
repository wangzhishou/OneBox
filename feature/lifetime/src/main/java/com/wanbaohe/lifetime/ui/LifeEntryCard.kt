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

package com.wanbaohe.lifetime.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.icon.IconAvatar
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.time.LocalDate
import java.util.Locale

@Composable
internal fun LifeEntryCard(
    iconKey: String,
    fallbackName: String,
    title: String,
    value: String,
    unit: String?,
    dateLabel: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = OneBoxDesignSystem.sectionCardShape,
        style = GlassStyle.Thin,
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainer),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    alignItems(FlexAlignItems.Center)
                    justifyContent(FlexJustifyContent.SpaceBetween)
                    columnGap(6.dp)
                    rowGap(4.dp)
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconAvatar(
                        iconName = iconKey, fallbackName = fallbackName, size = 26.dp,
                        containerColor = scheme.primaryContainer, tint = scheme.onPrimaryContainer,
                        shape = ThemeCorners(OneBoxDesignSystem.smallRadius), iconSizeRatio = .62f
                    )
                    Text(
                        title, style = MaterialTheme.typography.titleSmall,
                        color = scheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
                badge?.invoke()
            }
            Text(
                buildAnnotatedString {
                    append(value)
                    if (!unit.isNullOrBlank()) {
                        withStyle(MaterialTheme.typography.bodyMedium.toSpanStyle()) { append(" $unit") }
                    }
                },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
                color = accent
            )
            Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

internal fun formatShortDate(date: LocalDate): String =
    "${date.year}/${date.monthValue.toString().padStart(2, '0')}/${date.dayOfMonth.toString().padStart(2, '0')}"

/**
 * 日期 + 星期：`2027/03/18 · 周四`。
 * 星期用系统/应用当前 Locale，不额外进资源。
 */
@Composable
internal fun formatDateWithWeekday(date: LocalDate?): String {
    if (date == null) return "—"
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val weekday = date.dayOfWeek.getDisplayName(
        java.time.format.TextStyle.SHORT,
        locale
    )
    return "${formatShortDate(date)} · $weekday"
}
