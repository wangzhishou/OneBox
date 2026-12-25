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

package com.wanbaohe.mathvisualizer.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSearchTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.mathvisualizer.R
import com.wanbaohe.mathvisualizer.data.MathPresets
import com.wanbaohe.mathvisualizer.model.MathCategory
import com.wanbaohe.mathvisualizer.model.MathPreset
import com.wanbaohe.mathvisualizer.model.PresetFilter
import com.wanbaohe.mathvisualizer.ui.PresetWaterfallCard

/**
 * Screen 1：函数可视化瀑布流引导页。
 *
 * 展示全部 2D / 3D 数学模型瀑布流卡片，搜索与分类筛选一步直达；
 * 轻点任意示例卡片即无缝进入全屏 C++ GLES3 交互舞台（Screen 2）。
 */
@Composable
fun MathGalleryScreen(
    activePresetId: String,
    filter: PresetFilter,
    onFilterChange: (PresetFilter) -> Unit,
    onSelectPreset: (MathPreset) -> Unit,
    onOpenStageDirect: () -> Unit,
    onGoBack: () -> Unit,
) {
    val context = LocalContext.current
    val searchState = rememberTextFieldState()
    val query = searchState.text.toString().trim().lowercase()
    val filteredPresets = remember(filter, query) {
        MathPresets.all.filter { preset ->
            val matchCategory = when (filter) {
                PresetFilter.ALL -> true
                PresetFilter.PLANE -> preset.category == MathCategory.PLANE_CURVE
                PresetFilter.SPACE_CURVE -> preset.category == MathCategory.SPACE_CURVE
                PresetFilter.SPACE_SURFACE -> preset.category == MathCategory.SPACE_SURFACE
            }
            if (!matchCategory) return@filter false
            if (query.isEmpty()) return@filter true
            val title = context.getString(preset.nameRes).lowercase()
            val desc = context.getString(preset.descRes).lowercase()
            title.contains(query)
                || desc.contains(query)
                || preset.formulaLines.any { it.lowercase().contains(query) }
        }
    }

    BaseScreen(
        title = stringResource(R.string.math_visualizer_title),
        onGoBack = onGoBack,
        showNavigationBarsPadding = false,
        actions = {
            GlassIconButton(onClick = onOpenStageDirect) {
                Icon(
                    imageVector = Icons.Outlined.LineFullscreen,
                    contentDescription = stringResource(R.string.math_visualizer_title),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            GlassSearchTextField(
                state = searchState,
                placeholder = stringResource(R.string.math_presets_search_hint),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal),
            )

            Spacer(Modifier.height(10.dp))

            GlassSegmentedButtonRow(
                options = PresetFilter.entries,
                selectedOption = filter,
                onOptionSelected = onFilterChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal),
                rowStyle = GlassStyle.Thin,
                selectedStyle = GlassStyle.Medium,
                rowBorderWidth = 0.dp,
                buttonBorderWidth = 0.dp,
                label = { option ->
                    val textRes = when (option) {
                        PresetFilter.ALL -> R.string.math_filter_all
                        PresetFilter.PLANE -> R.string.math_filter_plane
                        PresetFilter.SPACE_CURVE -> R.string.math_filter_space_curve
                        PresetFilter.SPACE_SURFACE -> R.string.math_filter_space_surface
                    }
                    Text(
                        text = stringResource(textRes),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )

            Spacer(Modifier.height(12.dp))

            if (filteredPresets.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.math_presets_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    val columns = when {
                        maxWidth >= 1080.dp -> 4
                        maxWidth >= 700.dp -> 3
                        else -> 2
                    }
                    val horizontalPad = AppTheme.dimens.pageHorizontal
                    val spacing = 12.dp
                    val itemWidth =
                        (maxWidth - horizontalPad * 2 - spacing * (columns - 1)) / columns

                    FlexBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = horizontalPad,
                                end = horizontalPad,
                                top = 2.dp,
                                bottom = 24.dp,
                            ),
                        config = {
                            wrap(FlexWrap.Wrap)
                            columnGap(spacing)
                            rowGap(spacing)
                        },
                    ) {
                        filteredPresets.forEach { preset ->
                            Box(modifier = Modifier.width(itemWidth)) {
                                PresetWaterfallCard(
                                    preset = preset,
                                    selected = preset.id == activePresetId,
                                    onClick = { onSelectPreset(preset) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
