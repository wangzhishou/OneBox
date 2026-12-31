/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.imagesplitting.presentation.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smarttoolfactory.extendedcolors.util.roundToTwoDigits
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePercent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTableRows
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewColumn
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.imagesplitting.domain.SplitParams
import kotlin.math.roundToInt

private val SPLIT_GRID_PRESETS = listOf(
    3 to 3,
    2 to 2,
    1 to 3,
    3 to 1,
    1 to 2,
    2 to 1,
    2 to 3,
    3 to 2,
)

@Composable
internal fun SplitGridPanel(
    value: SplitParams,
    onValueChange: (SplitParams) -> Unit,
    modifier: Modifier = Modifier,
) {
    var rowsCount by remember(value.rowsCount) { mutableIntStateOf(value.rowsCount) }
    var columnsCount by remember(value.columnsCount) { mutableIntStateOf(value.columnsCount) }
    val tabLabel = stringResource(CoreRes.string.image_splitting)

    EditorPagedPanel(
        tabs = remember(tabLabel) { listOf(EditorPanelTab(id = "grid", label = tabLabel)) },
        userScrollEnabled = false,
        modifier = modifier,
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 快捷预设横向 Chip（九宫格、四宫格、三联图等）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SPLIT_GRID_PRESETS.forEach { (rows, cols) ->
                val selected = value.rowsCount == rows && value.columnsCount == cols &&
                    value.rowPercentages.isEmpty() && value.columnPercentages.isEmpty()
                EnhancedChip(
                    selected = selected,
                    onClick = {
                        rowsCount = rows
                        columnsCount = cols
                        onValueChange(
                            value.copy(
                                rowsCount = rows,
                                columnsCount = cols,
                                rowPercentages = emptyList(),
                                columnPercentages = emptyList(),
                            )
                        )
                    },
                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                    label = { Text("${rows}×${cols}") },
                )
            }
        }

        // 紧凑行数滑块
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LineTableRows,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(CoreRes.string.rows_count),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            EnhancedSlider(
                value = rowsCount.toFloat(),
                onValueChange = {
                    val next = it.roundToInt()
                    if (next != rowsCount) {
                        rowsCount = next
                        onValueChange(value.copy(rowsCount = next))
                    }
                },
                valueRange = 1f..20f,
                steps = 18,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = rowsCount.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }

        // 紧凑列数滑块
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LineViewColumn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(CoreRes.string.columns_count),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            EnhancedSlider(
                value = columnsCount.toFloat(),
                onValueChange = {
                    val next = it.roundToInt()
                    if (next != columnsCount) {
                        columnsCount = next
                        onValueChange(value.copy(columnsCount = next))
                    }
                },
                valueRange = 1f..20f,
                steps = 18,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = columnsCount.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
    }
}

@Composable
internal fun SplitRatioPanel(
    value: SplitParams,
    onValueChange: (SplitParams) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabLabel = stringResource(CoreRes.string.part_percents)
    EditorPagedPanel(
        tabs = remember(tabLabel) { listOf(EditorPanelTab(id = "ratio", label = tabLabel)) },
        userScrollEnabled = false,
        modifier = modifier,
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (value.rowsCount > 1) {
            PercentagesField(
                label = "${stringResource(CoreRes.string.rows_count)} · ${stringResource(CoreRes.string.part_percents)}",
                totalSize = value.rowsCount,
                percentageValues = value.rowPercentages,
                onValueChange = {
                    onValueChange(value.copy(rowPercentages = it))
                },
            )
        }
        if (value.columnsCount > 1) {
            PercentagesField(
                label = "${stringResource(CoreRes.string.columns_count)} · ${stringResource(CoreRes.string.part_percents)}",
                totalSize = value.columnsCount,
                percentageValues = value.columnPercentages,
                onValueChange = {
                    onValueChange(value.copy(columnPercentages = it))
                },
            )
        }
    }
    }
}

@Composable
private fun PercentagesField(
    label: String,
    totalSize: Int,
    percentageValues: List<Float>,
    onValueChange: (List<Float>) -> Unit,
) {
    val defaultHint by remember(totalSize) {
        derivedStateOf {
            List(totalSize) { 1f / totalSize }.joinToString("/") {
                it.roundToTwoDigits().toString()
            }
        }
    }
    var percentages by remember {
        mutableStateOf(
            percentageValues.joinToString("/") {
                it.roundToTwoDigits().toString()
            }
        )
    }

    LaunchedEffect(percentageValues, totalSize) {
        if (percentageValues.size > totalSize) {
            percentages = percentageValues.take(totalSize).joinToString("/") {
                it.roundToTwoDigits().toString()
            }
        }
    }

    LaunchedEffect(percentages) {
        onValueChange(
            percentages.split("/").mapNotNull { it.toFloatOrNull() }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LinePercent,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        GlassOutlinedTextField(
            value = percentages,
            onValueChange = { percentages = it },
            placeholder = { Text(text = defaultHint) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
