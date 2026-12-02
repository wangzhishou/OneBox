/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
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

package com.wanbaohe.imagecutting.presentation.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.domain.utils.roundTo
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.SelectInverse
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBorderHorizontal
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBorderVertical
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedRangeSliderItem
import com.wanbaohe.imagecutting.domain.CutParams
import com.wanbaohe.imagecutting.domain.PivotPair

@Composable
internal fun CutAxisPanel(
    isVertical: Boolean,
    value: CutParams,
    onValueChange: (CutParams) -> Unit,
    modifier: Modifier = Modifier,
) {
    val params by rememberUpdatedState(value)
    val currentPair = if (isVertical) params.vertical else params.horizontal
    val currentRange = currentPair?.let { it.start..it.end } ?: 0f..1f
    val isInverse = if (isVertical) params.inverseVertical else params.inverseHorizontal
    val hasAxisChange = currentPair != null && (currentPair.start > 0f || currentPair.end < 1f) || isInverse
    val tabId = if (isVertical) "vertical" else "horizontal"
    val tabLabel = stringResource(if (isVertical) CoreRes.string.vertical else CoreRes.string.horizontal)

    EditorPagedPanel(
        tabs = remember(tabId, tabLabel) { listOf(EditorPanelTab(id = tabId, label = tabLabel)) },
        userScrollEnabled = false,
        modifier = modifier,
    ) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EnhancedChip(
                selected = isInverse,
                onClick = {
                    onValueChange(
                        if (isVertical) {
                            params.copy(inverseVertical = !params.inverseVertical)
                        } else {
                            params.copy(inverseHorizontal = !params.inverseHorizontal)
                        }
                    )
                },
                selectedColor = MaterialTheme.colorScheme.primaryContainer,
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = CoreIcons.Rounded.SelectInverse,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(stringResource(CoreRes.string.inverse_selection))
                    }
                },
            )
            if (hasAxisChange) {
                EnhancedChip(
                    selected = false,
                    onClick = {
                        onValueChange(
                            if (isVertical) {
                                params.copy(vertical = null, inverseVertical = false)
                            } else {
                                params.copy(horizontal = null, inverseHorizontal = false)
                            }
                        )
                    },
                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineRestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(stringResource(CoreRes.string.reset))
                        }
                    },
                )
            }
        }

        EnhancedRangeSliderItem(
            value = currentRange,
            valueRange = 0f..1f,
            icon = if (isVertical) {
                CoreIcons.Outlined.LineBorderVertical
            } else {
                CoreIcons.Outlined.LineBorderHorizontal
            },
            title = stringResource(
                if (isVertical) CoreRes.string.vertical_pivot_line
                else CoreRes.string.horizontal_pivot_line
            ),
            internalStateTransformation = {
                it.start.roundTo(3)..it.endInclusive.roundTo(3)
            },
            onValueChange = {
                val pair = PivotPair(start = it.start, end = it.endInclusive)
                onValueChange(
                    if (isVertical) params.copy(vertical = pair)
                    else params.copy(horizontal = pair)
                )
            },
        )
    }
    }
}
