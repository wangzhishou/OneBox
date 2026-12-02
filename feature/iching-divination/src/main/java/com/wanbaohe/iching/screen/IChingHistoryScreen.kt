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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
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

@Composable
fun IChingHistoryScreen(component: IChingHistoryComponent) {
    val state by component.uiState.collectAsState()
    var showClearConfirm by remember { mutableStateOf(false) }
    val localeTag = component.currentLocaleTag
    val timeFormatter = remember(localeTag) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
    }

    BaseScreen(
        title = stringResource(R.string.iching_history_title),
        onGoBack = component.onGoBack,
        actions = {
            if (state.records.isNotEmpty()) {
                EnhancedIconButton(
                    onClick = { showClearConfirm = true },
                    containerColor = Color.Transparent,
                    enableAutoShadowAndBorder = false,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClear,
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
            EnhancedIconButton(
                onClick = onDelete,
                containerColor = Color.Transparent,
                enableAutoShadowAndBorder = false,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.iching_history_delete),
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun HistoryHexagram(lineValues: List<Int>) {
    GlassSurface(
        modifier = Modifier.size(width = 68.dp, height = 72.dp),
        style = GlassStyle.Thin,
        shape = ThemeCorners(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            lineValues.asReversed().forEach { value ->
                val isYang = value == 7 || value == 9
                val color = if (value == 6 || value == 9) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else MaterialTheme.colorScheme.onSurface
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    if (isYang) {
                        Box(Modifier.fillMaxWidth().height(3.dp).background(color, ThemeCorners(99.dp)))
                    } else {
                        Box(Modifier.weight(1f).height(3.dp).background(color, ThemeCorners(99.dp)))
                        Box(Modifier.width(5.dp))
                        Box(Modifier.weight(1f).height(3.dp).background(color, ThemeCorners(99.dp)))
                    }
                }
            }
        }
    }
}
