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
 */

package com.wanbaohe.markuplayers.presentation.tools.filter

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.filters.presentation.model.UiFilter
import com.t8rin.imagetoolbox.core.filters.presentation.model.toUiFilter
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Gradient
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBarChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.core.filters.presentation.widget.FilterCatalogPanel
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.image.HistogramChart
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent
import kotlin.math.roundToInt

/**
 * 图片创作底部非模态滤镜面板（方案 A）：
 * - 直接承载完整横向分类滤镜目录（收藏 / 模板 / 常用 / 色彩 / LUT / 光效 / 特效 / 模糊 / 像素 / 畸变 / 抖动）与内联搜索；
 * - 支持「单选预览 / 追加叠加」模式切换、实时 RGB 直方图开关；
 * - 选中任意滤镜后，底部就地展示强度滑块、局部蒙版入口与参数/效果栈详情入口，画布全程实时可见。
 */
@Composable
fun FilterPanel(
    component: MarkupLayersComponent,
    appendMode: Boolean,
    onAppendModeChange: (Boolean) -> Unit,
    onOpenEffects: () -> Unit,
    onOpenEffectMask: (effectIndex: Int) -> Unit,
    onRequestRasterize: (layerId: String, filters: List<UiFilter<*>>, append: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showHistogram by rememberSaveable { mutableStateOf(false) }
    val effects = component.targetEffects
    val activeIndex = effects.lastIndex
    val activeEffect = effects.lastOrNull()

    Column(modifier = modifier.fillMaxWidth()) {
        // 可选实时 RGB 直方图条
        AnimatedVisibility(visible = showHistogram && component.displayBitmap != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                HistogramChart(
                    model = component.displayBitmap,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .glassBackground(
                            style = GlassStyle.Thin,
                            shape = ShapeDefaults.default,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            borderWidth = 0.dp,
                        )
                )
            }
        }

        // 完整横向滤镜目录
        FilterCatalogPanel(
            component = component.addFiltersSheetComponent,
            filterTemplateCreationSheetComponent = component.filterTemplateCreationSheetComponent,
            selectedFilter = component.targetFilter,
            activeFilterCount = effects.size,
            previewSource = component.bitmap ?: component.displayBitmap,
            canAddTemplates = true,
            onFilterSelected = { filter ->
                val vector = component.rasterizeRequiredLayer
                if (vector != null) {
                    onRequestRasterize(vector.id, listOf(filter), appendMode)
                } else if (appendMode) {
                    component.addEffect(filter)
                } else {
                    component.selectFilter(filter)
                }
            },
            onTemplateSelected = { template ->
                val uiFilters = template.filters.map { it.toUiFilter() }
                if (uiFilters.isEmpty()) return@FilterCatalogPanel
                val vector = component.rasterizeRequiredLayer
                if (vector != null) {
                    onRequestRasterize(vector.id, uiFilters, true)
                } else {
                    component.addEffects(uiFilters)
                }
            },
            onClearFilters = { component.selectFilter(null) },
            headerActions = {
                // 叠加模式开关：开启后点击滤镜为追加叠加，关闭时为单选即时替换
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            if (appendMode) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent
                        )
                        .clickable { onAppendModeChange(!appendMode) }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.markup_filter_stack_mode),
                        tint = if (appendMode) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(2.dp))
                // RGB 直方图开关
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            if (showHistogram) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent
                        )
                        .clickable { showHistogram = !showHistogram }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineBarChart,
                        contentDescription = stringResource(
                            com.t8rin.imagetoolbox.core.resources.R.string.histogram
                        ),
                        tint = if (showHistogram) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(2.dp))
                // 效果栈/参数管理入口
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (effects.isNotEmpty()) MaterialTheme.colorScheme.secondaryContainer
                            else Color.Transparent
                        )
                        .clickable(onClick = onOpenEffects)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineTune,
                            contentDescription = stringResource(R.string.studio_effects),
                            tint = if (effects.isNotEmpty()) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        if (effects.isNotEmpty()) {
                            Text(
                                text = effects.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        )

        // 就地快捷调节条：当前有生效滤镜时，直接调强度 / 局部蒙版 / 打开完整参数
        if (activeEffect != null && activeIndex >= 0) {
            var draggingStrength by rememberSaveable(activeIndex) { mutableStateOf(false) }
            val hasMask = activeEffect.mask != null
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
            ) {
                Text(
                    text = stringResource(activeEffect.filter.title),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(64.dp)
                )
                EnhancedSlider(
                    value = activeEffect.strength,
                    valueRange = 0f..1f,
                    onValueChange = { value ->
                        if (!draggingStrength) {
                            component.endEffectsChange()
                            component.beginEffectsChange()
                            draggingStrength = true
                        }
                        if (activeIndex in component.targetEffects.indices) {
                            component.updateEffectStrengthTransient(activeIndex, value)
                        }
                    },
                    onValueChangeFinished = {
                        draggingStrength = false
                        component.endEffectsChange()
                    },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(
                        R.string.studio_percent,
                        (activeEffect.strength * 100).roundToInt()
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                EnhancedIconButton(
                    onClick = { onOpenEffectMask(activeIndex) },
                    containerColor = if (hasMask) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else Color.Transparent,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Gradient,
                        contentDescription = stringResource(R.string.studio_effect_mask_title),
                        tint = if (hasMask) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
