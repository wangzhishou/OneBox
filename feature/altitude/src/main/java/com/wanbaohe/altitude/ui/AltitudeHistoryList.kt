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

package com.wanbaohe.altitude.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.ArrowUpward
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAltitude
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDownward
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.wanbaohe.altitude.domain.AltitudeRecord
import com.wanbaohe.altitude.domain.AltitudeUnit
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val dateFormatterThreadLocal = ThreadLocal.withInitial {
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
}

/**
 * 历史记录列表节（注入 LazyListScope，共享父 LazyColumn，避免嵌套滚动）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("DEPRECATION")
fun LazyListScope.altitudeHistoryItems(
    history: List<AltitudeRecord>,
    unit: AltitudeUnit,
    onDelete: (Long) -> Unit,
    onClick: (AltitudeRecord) -> Unit = {},
) {
    if (history.isEmpty()) {
        item(key = "empty_history", contentType = "empty") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 64.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineAltitude,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(CoreR.string.altitude_no_history),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    itemsIndexed(
        items = history,
        key = { _, record -> record.id },
        contentType = { _, _ -> "altitude_history_item" },
    ) { index, record ->
        val prevRecord = history.getOrNull(index + 1)
        val deltaMeters = prevRecord?.let { record.altitudeMeters - it.altitudeMeters }

        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                if (value == SwipeToDismissBoxValue.EndToStart) {
                    onDelete(record.id)
                    true
                } else {
                    false
                }
            },
        )

        val bgColor by animateColorAsState(
            targetValue = if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart)
                MaterialTheme.colorScheme.errorContainer
            else Color.Transparent,
            animationSpec = tween(200),
            label = "dismiss_bg",
        )

        SwipeToDismissBox(
            state = dismissState,
            backgroundContent = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 4.dp)
                        .clip(ThemeCorners(22.dp))
                        .background(bgColor)
                        .padding(end = 22.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                        Icon(
                            imageVector = Icons.Outlined.LineDeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            },
            enableDismissFromStartToEnd = false,
        ) {
            AltitudeHistoryCard(
                record = record,
                unit = unit,
                deltaMeters = deltaMeters,
                onClick = { onClick(record) },
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AltitudeHistoryCard(
    record: AltitudeRecord,
    unit: AltitudeUnit,
    deltaMeters: Float?,
    onClick: () -> Unit = {},
) {
    val valueText = remember(record.altitudeMeters, unit) {
        val v = unit.fromMeters(record.altitudeMeters)
        if (abs(v) >= 100f) "%.0f".format(v) else "%.1f".format(v)
    }
    val dateTime = remember(record.recordedAt) {
        dateFormatterThreadLocal.get()?.format(Date(record.recordedAt)).orEmpty().split(' ')
    }

    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(22.dp),
        style = GlassStyle.Regular,
        containerAlpha = 0.42f,
        borderWidth = 0.dp,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.width(76.dp)) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = unit.suffix.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = record.resolvedTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                record.weatherSnapshot?.brief
                    ?.takeIf { it.isNotBlank() }
                    ?.let { weatherBrief ->
                        Text(
                            text = weatherBrief,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                if (record.note.isNotBlank() && record.note != record.resolvedTitle) {
                    Text(
                        text = record.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = dateTime.getOrNull(0).orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = dateTime.getOrNull(1).orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                deltaMeters?.let { delta ->
                    DeltaBadge(delta = delta, unit = unit)
                }
            }
        }
    }
}

@Composable
private fun DeltaBadge(delta: Float, unit: AltitudeUnit) {
    if (abs(delta) < 0.5f) return
    val bg = if (delta > 0f) MaterialTheme.colorScheme.secondaryContainer
    else MaterialTheme.colorScheme.tertiaryContainer
    val fg = if (delta > 0f) MaterialTheme.colorScheme.onSecondaryContainer
    else MaterialTheme.colorScheme.onTertiaryContainer
    val icon = if (delta > 0f) Icons.Outlined.ArrowUpward else Icons.Outlined.LineArrowDownward

    Row(
        modifier = Modifier
            .clip(ThemeCorners(50))
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(10.dp))
        Text(
            text = "%.1f".format(abs(unit.fromMeters(delta))),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = fg,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}
