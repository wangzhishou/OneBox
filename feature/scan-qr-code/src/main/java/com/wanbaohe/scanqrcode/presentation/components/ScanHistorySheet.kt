/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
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

package com.wanbaohe.scanqrcode.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.DeleteSweep
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassSearchTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.scanqrcode.presentation.model.ScanCodeHistoryItem

@Composable
internal fun ColumnScope.ScanHistoryListContent(
    items: List<ScanCodeHistoryItem>,
    selected: ScanCodeHistoryItem?,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelect: (ScanCodeHistoryItem) -> Unit,
    onDeleteItem: (ScanCodeHistoryItem) -> Unit,
    onClearAll: () -> Unit,
    listModifier: Modifier = Modifier,
    listBottomPadding: Dp = 8.dp,
    hasLeadingContent: Boolean = false,
    listHeader: LazyListScope.() -> Unit = {},
) {
    val filtered = items.filter { item ->
        query.isBlank() || item.entry.raw.contains(query.trim(), ignoreCase = true)
    }

    GlassSearchTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = stringResource(CoreR.string.scan_stage_search_history),
        style = GlassStyle.Medium,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(CoreR.string.scan_history),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (items.isNotEmpty()) {
            LocalMinimumInteractiveComponentSize.ProvidesValue(Dp.Unspecified) {
                IconButton(
                    onClick = onClearAll,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = stringResource(CoreR.string.clear_scan_history),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (filtered.isEmpty() && !hasLeadingContent) {
        Text(
            text = stringResource(
                if (items.isEmpty()) CoreR.string.scan_stage_no_history_yet else CoreR.string.scan_stage_empty_filtered
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
        )
    } else {
        LazyColumn(
            modifier = listModifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = listBottomPadding),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            listHeader()
            items(
                items = filtered,
                key = { item -> "${item.entry.scannedAtMillis}_${item.entry.raw.hashCode()}" },
                contentType = { "scan_history_entry" },
            ) { item ->
                ScanHistoryRow(
                    item = item,
                    selected = selected?.entry?.raw == item.entry.raw,
                    onClick = { onSelect(item) },
                    onDelete = { onDeleteItem(item) },
                )
            }
        }
    }
}

@Composable
internal fun ScanHistorySheet(
    visible: Boolean,
    items: List<ScanCodeHistoryItem>,
    selected: ScanCodeHistoryItem?,
    onDismiss: () -> Unit,
    onSelect: (ScanCodeHistoryItem) -> Unit,
    onDeleteItem: (ScanCodeHistoryItem) -> Unit,
    onClearAll: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(visible) {
        if (!visible) query = ""
    }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { onDismiss() },
        title = stringResource(CoreR.string.scan_history),
        enableBackHandler = true,
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScanHistoryListContent(
                items = items,
                selected = selected,
                query = query,
                onQueryChange = { query = it },
                onSelect = {
                    onSelect(it)
                    onDismiss()
                },
                onDeleteItem = onDeleteItem,
                onClearAll = onClearAll,
                listModifier = Modifier.heightIn(min = 120.dp, max = 320.dp),
                listBottomPadding = 8.dp,
            )
        }
    }
}
