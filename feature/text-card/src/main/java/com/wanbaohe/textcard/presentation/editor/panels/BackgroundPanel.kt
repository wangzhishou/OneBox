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

package com.wanbaohe.textcard.presentation.editor.panels

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassScrollEffectScope
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.modifier.meshGradient
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.model.BackgroundSpec
import com.wanbaohe.textcard.domain.model.GradientPresets
import com.wanbaohe.textcard.domain.model.PaperKind
import com.wanbaohe.textcard.domain.render.MESH_RESOLUTION
import com.wanbaohe.textcard.domain.render.toPointPairs
import com.wanbaohe.textcard.presentation.editor.drawPaperTexture
import com.wanbaohe.textcard.presentation.screenLogic.TextCardComponent
import kotlin.math.roundToInt

/**
 * 紧凑非模态背景面板：子胶囊切换「纸张 / 渐变 / 自定义」，单行横向滚动预览 + 底部单行不透明度滑杆，
 * 避免纵向堆叠 4 个区块遮挡卡片预览。
 */
@Composable
fun BackgroundPanel(component: TextCardComponent) {
    val background = component.background
    val imagePicker = rememberImagePicker { uri: Uri ->
        component.updateBackground(BackgroundSpec.Image(uri.toString()))
    }
    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            TextCardOptionPill(
                label = stringResource(R.string.textcard_tab_background),
                selected = categoryIndex == 0,
                onClick = { categoryIndex = 0 },
            )
            TextCardOptionPill(
                label = stringResource(R.string.textcard_gradient),
                selected = categoryIndex == 1,
                onClick = { categoryIndex = 1 },
            )
            TextCardOptionPill(
                label = stringResource(R.string.textcard_custom),
                selected = categoryIndex == 2,
                onClick = { categoryIndex = 2 },
            )
        }

        when (categoryIndex) {
            0 -> {
                val listState = rememberLazyListState()
                GlassScrollEffectScope(isScrolling = listState.isScrollInProgress) {
                    LazyRow(
                        state = listState,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        item(key = "none", contentType = "paper") {
                            PaperCell(
                                label = stringResource(R.string.textcard_paper_none),
                                selected = background is BackgroundSpec.None,
                                onClick = { component.updateBackground(BackgroundSpec.None) },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Block,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(
                            items = PaperKind.entries,
                            key = { "builtin_$it" },
                            contentType = { "paper" },
                        ) { kind ->
                            PaperCell(
                                label = stringResource(kind.labelRes),
                                selected = background == BackgroundSpec.Paper(kind),
                                onClick = { component.updateBackground(BackgroundSpec.Paper(kind)) },
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) { drawPaperTexture(kind) }
                            }
                        }
                        items(
                            items = component.remotePapers,
                            key = { "remote_${it.localPath}" },
                            contentType = { "remote_paper" },
                        ) { paper ->
                            PaperCell(
                                label = paper.title,
                                selected = (background as? BackgroundSpec.Image)?.uri == paper.localPath,
                                onClick = { component.updateBackground(BackgroundSpec.Image(paper.localPath)) },
                            ) {
                                Picture(
                                    model = paper.localPath,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    showTransparencyChecker = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }

            1 -> {
                val listState = rememberLazyListState()
                GlassScrollEffectScope(isScrolling = listState.isScrollInProgress) {
                    LazyRow(
                        state = listState,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(
                            items = GradientPresets.all,
                            key = { it.hashCode() },
                            contentType = { "gradient" },
                        ) { preset ->
                            SelectableCell(
                                selected = background == preset,
                                onClick = { component.updateBackground(preset) },
                                modifier = Modifier.width(88.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .meshGradient(
                                            points = preset.toPointPairs(),
                                            resolutionX = MESH_RESOLUTION,
                                            resolutionY = MESH_RESOLUTION,
                                        )
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PaperCell(
                        label = stringResource(R.string.textcard_pick_from_gallery),
                        selected = background is BackgroundSpec.Image,
                        onClick = { imagePicker.pickImage() },
                    ) {
                        if (background is BackgroundSpec.Image) {
                            Picture(
                                model = background.uri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                showTransparencyChecker = false,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    PaperCell(
                        label = stringResource(R.string.textcard_edit_background_advanced),
                        selected = false,
                        onClick = component::startBackgroundHandoff,
                        labelMaxLines = 1,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp),
        ) {
            Text(
                text = stringResource(R.string.textcard_opacity),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.widthIn(min = 52.dp),
            )
            EnhancedSlider(
                value = component.backgroundOpacity,
                onValueChange = component::updateBackgroundOpacity,
                onValueChangeFinished = { component.endContinuousEdit() },
                valueRange = 0f..1f,
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            )
            Text(
                text = "${(component.backgroundOpacity * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.widthIn(min = 40.dp),
            )
        }
    }
}

@Composable
internal fun PanelTitle(titleRes: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(titleRes),
        style = MaterialTheme.typography.titleSmall,
        modifier = modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun PaperCell(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    labelMaxLines: Int = 1,
    content: @Composable () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(84.dp)) {
        SelectableCell(selected = selected, onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = labelMaxLines,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun SelectableCell(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.aspectRatio(4f / 3f)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else MaterialTheme.colorScheme.outlineVariant,
                    shape = ThemeCorners(OneBoxDesignSystem.mediumRadius)
                )
                .clickable(onClick = onClick)
        ) { content() }
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(16.dp)
            )
        }
    }
}
