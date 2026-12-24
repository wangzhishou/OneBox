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

package com.wanbaohe.iching.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.iching.R
import com.wanbaohe.iching.component.IChingHistoryComponent
import com.wanbaohe.iching.data.IChingHistoryRecord
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IChingHistoryScreen(component: IChingHistoryComponent) {
    val state by component.uiState.collectAsState()
    var showClearConfirm by remember { mutableStateOf(false) }
    val localeTag = component.currentLocaleTag
    val timeFormatter = remember(localeTag) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
    }
    val listState = rememberLazyListState(
        cacheWindow = LazyLayoutCacheWindow(ahead = 200.dp, behind = 120.dp),
    )

    BaseScreen(
        title = stringResource(R.string.iching_history_title),
        onGoBack = component.onGoBack,
        actions = {
            if (state.records.isNotEmpty()) {
                GlassIconButton(
                    onClick = { showClearConfirm = true },
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClear,
                        contentDescription = stringResource(R.string.iching_history_clear),
                    )
                }
            }
        },
        supportGlassEffect = true,
    ) {
        if (state.records.isEmpty()) {
            Text(
                text = stringResource(R.string.iching_history_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxSize().padding(top = 96.dp),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(
                    horizontal = AppTheme.dimens.pageHorizontal,
                    vertical = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(
                    items = state.records,
                    key = IChingHistoryRecord::id,
                    contentType = { "iching_history_record" },
                ) { record ->
                    val primaryName = remember(record.primaryNumber, localeTag) {
                        component.hexagramText(record.primaryNumber).name
                    }
                    val changedName = remember(record.changedNumber, localeTag) {
                        record.changedNumber?.let { component.hexagramText(it).name }
                    }
                    val formattedTime = remember(record.createdAt, timeFormatter) {
                        timeFormatter.format(Date(record.createdAt))
                    }
                    HistoryRecordCard(
                        record = record,
                        primaryName = primaryName,
                        changedName = changedName,
                        formattedTime = formattedTime,
                        onClick = { component.openRecord(record.id) },
                        onDelete = { component.deleteRecord(record.id) },
                    )
                }
            }
        }
    }

    EnhancedAlertDialog(
        visible = showClearConfirm,
        onDismissRequest = { showClearConfirm = false },
        title = { Text(stringResource(R.string.iching_history_clear)) },
        text = { Text(stringResource(R.string.iching_history_clear_confirm)) },
        confirmButton = {
            GlassTextButton(
                onClick = {
                    showClearConfirm = false
                    component.clearHistory()
                },
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) { Text(stringResource(R.string.iching_confirm)) }
        },
        dismissButton = {
            GlassTextButton(onClick = { showClearConfirm = false }) {
                Text(stringResource(R.string.iching_cancel))
            }
        },
    )
}

@Composable
private fun HistoryRecordCard(
    record: IChingHistoryRecord,
    primaryName: String,
    changedName: String?,
    formattedTime: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HistoryHexagram(record.lineValues)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = primaryName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = record.question.ifBlank { stringResource(R.string.iching_history_no_question) },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(formattedTime)
                        changedName?.let { append(" · ").append(it) }
                        if (record.aiContent.isNotBlank()) append(" · AI")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GlassIconButton(
                onClick = onDelete,
                showBackground = false,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.iching_history_delete),
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

/** 主题联动微缩卦画：上下经卦微留呼吸间距，静爻走 primary、动爻走 tertiary */
@Composable
private fun HistoryHexagram(lineValues: List<Int>) {
    val steadyColor = MaterialTheme.colorScheme.primary
    val changingColor = MaterialTheme.colorScheme.tertiary
    GlassSurface(
        modifier = Modifier.size(width = 68.dp, height = 74.dp),
        style = GlassStyle.Thin,
        shape = ThemeCorners(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 11.dp, vertical = 10.dp),
        ) {
            val reversed = lineValues.asReversed()
            if (reversed.isEmpty()) return@Canvas
            val barH = 3.4.dp.toPx()
            val trigramExtraGap = 3.dp.toPx()
            val totalGap = size.height - barH * 6f - trigramExtraGap
            val stepGap = (totalGap / 5f).coerceAtLeast(2.dp.toPx())
            val yinGap = 6.dp.toPx()
            val radius = CornerRadius(barH / 2f, barH / 2f)

            var y = 0f
            reversed.forEachIndexed { idx, value ->
                val isYang = value == 7 || value == 9
                val isChanging = value == 6 || value == 9
                val color = if (isChanging) changingColor else steadyColor
                if (isYang) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(0f, y),
                        size = Size(size.width, barH),
                        cornerRadius = radius,
                    )
                } else {
                    val segW = (size.width - yinGap) / 2f
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(0f, y),
                        size = Size(segW, barH),
                        cornerRadius = radius,
                    )
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(segW + yinGap, y),
                        size = Size(segW, barH),
                        cornerRadius = radius,
                    )
                }
                y += barH + stepGap + if (idx == 2) trigramExtraGap else 0f
            }
        }
    }
}
