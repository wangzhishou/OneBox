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

package com.wanbaohe.markuplayers.presentation.tools.effects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.filters.domain.model.TemplateFilter
import com.t8rin.imagetoolbox.core.filters.presentation.widget.FilterItem
import com.t8rin.imagetoolbox.core.filters.presentation.widget.FilterTemplateCreationSheet
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Gradient
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExtension
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.image.HistogramChart
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.presentation.components.EditorTargetSelector
import com.wanbaohe.markuplayers.presentation.components.LayerIconButton
import com.wanbaohe.markuplayers.presentation.components.SheetHeader
import com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent
import kotlin.math.roundToInt

/**
 * 滤镜效果栈管理弹窗：
 * - 支持多滤镜排序、单条隐藏/显示（`canHide = true`）、完整参数调节、强度 0–100%；
 * - 原生支持每条滤镜独立绑定局部蒙版（仅在选区内生效，选区外保留原图）；
 * - 支持将单条或整组效果保存为滤镜模板，并提供实时 RGB 直方图预览。
 */
@Composable
fun EffectsToolSheet(
    visible: Boolean,
    component: MarkupLayersComponent,
    onDismiss: () -> Unit,
    onAddEffect: () -> Unit,
    onEditEffectMask: (index: Int) -> Unit,
) {
    if (!visible) return
    val candidateLayerId = remember { component.selectedLayerId }
    val targetId = component.selectedLayerId
    val enabled = component.selectedLayer?.transform?.locked != true
    val effects = component.targetEffects
    var showTemplateCreationSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(targetId) { component.endEffectsChange() }
    DisposableEffect(component, targetId) {
        onDispose { component.endEffectsChange() }
    }
    EnhancedModalBottomSheet(
        visible = true,
        dragHandle = {},
        onDismiss = {
            component.endEffectsChange()
            onDismiss()
        },
        sheetContent = {
            SheetHeader(
                title = stringResource(R.string.studio_effects),
                onClose = {
                    component.endEffectsChange()
                    onDismiss()
                }
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                EditorTargetSelector(
                    component = component,
                    candidateLayerId = candidateLayerId
                )
                component.displayBitmap?.let { preview ->
                    HistogramChart(
                        model = preview,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .glassBackground(
                                style = GlassStyle.Thin,
                                shape = ShapeDefaults.default,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                borderWidth = 0.dp,
                            )
                    )
                }
                if (component.rasterizeRequiredLayer != null) {
                    Text(
                        text = stringResource(R.string.studio_effects_vector_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (effects.isEmpty()) {
                    Text(
                        text = stringResource(R.string.studio_effects_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                effects.forEachIndexed { index, effect ->
                    key(targetId, index, effect.filter::class) {
                        var draggingStrength by remember { mutableStateOf(false) }
                        val controlsFilter = remember(effect.filter, effect.filter.isVisible) {
                            effect.filter.copy(effect.filter.value).also {
                                it.isVisible = effect.filter.isVisible
                            }
                        }
                        val filterTitle = stringResource(effect.filter.title)
                        val hasMask = effect.mask != null
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = (index + 1).toString(),
                                    style = MaterialTheme.typography.labelLarge
                                )
                                EnhancedChip(
                                    selected = hasMask,
                                    onClick = {
                                        component.endEffectsChange()
                                        onEditEffectMask(index)
                                    },
                                    selectedColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.heightIn(min = 32.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Gradient,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = stringResource(
                                                if (hasMask) R.string.studio_effect_mask_active
                                                else R.string.studio_effect_mask_add
                                            ),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                LayerIconButton(
                                    icon = Icons.Outlined.LineKeyboardArrowUp,
                                    contentDescription = stringResource(R.string.studio_effects_move_up),
                                    enabled = enabled && index > 0,
                                    onClick = {
                                        component.endEffectsChange()
                                        component.moveEffect(index, -1)
                                    }
                                )
                                LayerIconButton(
                                    icon = Icons.Outlined.LineKeyboardArrowDown,
                                    contentDescription = stringResource(R.string.studio_effects_move_down),
                                    enabled = enabled && index < effects.lastIndex,
                                    onClick = {
                                        component.endEffectsChange()
                                        component.moveEffect(index, 1)
                                    }
                                )
                            }
                            FilterItem(
                                filter = controlsFilter,
                                showDragHandle = false,
                                onRemove = {
                                    if (enabled) {
                                        component.endEffectsChange()
                                        component.removeEffect(index)
                                    }
                                },
                                previewOnly = !enabled,
                                onFilterChange = { value ->
                                    if (enabled && index in component.targetEffects.indices) {
                                        val updated = effect.filter.copy(value).also {
                                            it.isVisible = controlsFilter.isVisible
                                        }
                                        component.replaceEffect(index, updated)
                                    }
                                },
                                onCreateTemplate = {
                                    component.filterTemplateCreationSheetComponent
                                        .setInitialTemplateFilter(
                                            TemplateFilter(
                                                name = filterTitle,
                                                filters = listOf(effect.filter)
                                            )
                                        )
                                    showTemplateCreationSheet = true
                                },
                                canHide = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.studio_effects_strength),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = stringResource(
                                        R.string.studio_percent,
                                        (effect.strength * 100).roundToInt()
                                    ),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            EnhancedSlider(
                                value = effect.strength,
                                enabled = enabled,
                                valueRange = 0f..1f,
                                onValueChange = {
                                    if (!draggingStrength) {
                                        component.endEffectsChange()
                                        component.beginEffectsChange()
                                        draggingStrength = true
                                    }
                                    if (index in component.targetEffects.indices) {
                                        component.updateEffectStrengthTransient(index, it)
                                    }
                                },
                                onValueChangeFinished = {
                                    draggingStrength = false
                                    component.endEffectsChange()
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            )
                        }
                    }
                }
                // 次要操作 + 主操作同一行、按钮宽度自适应内容并整体右对齐
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (effects.isNotEmpty()) {
                        val stackName = stringResource(effects.first().filter.title)
                        TextButton(
                            onClick = {
                                component.filterTemplateCreationSheetComponent
                                    .setInitialTemplateFilter(
                                        TemplateFilter(
                                            name = stackName,
                                            filters = effects.map { it.filter }
                                        )
                                    )
                                showTemplateCreationSheet = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineExtension,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(
                                    com.t8rin.imagetoolbox.core.resources.R.string.create_template
                                )
                            )
                        }
                    }
                    ConfirmButton(
                        text = stringResource(R.string.studio_effects_add),
                        enabled = enabled,
                        onClick = {
                            component.endEffectsChange()
                            onAddEffect()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }
    )

    FilterTemplateCreationSheet(
        component = component.filterTemplateCreationSheetComponent,
        visible = showTemplateCreationSheet,
        onDismiss = { showTemplateCreationSheet = false }
    )
}
