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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.wanbaohe.core.ui.widget.editor.LocalEditorPanelCollapse
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.model.CanvasSpec
import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.model.TextCardOutputMode
import com.wanbaohe.textcard.domain.model.TextCardRenderState
import com.wanbaohe.textcard.domain.model.startsAtManualPageBreak
import com.wanbaohe.textcard.presentation.editor.CardCanvasPreview
import com.wanbaohe.textcard.presentation.screenLogic.TextCardComponent
import com.wanbaohe.textcard.presentation.editor.CustomSizeDialog

@Composable
fun PagesPanel(
    component: TextCardComponent,
    modifier: Modifier = Modifier,
) {
    CanvasPagesPanel(component, modifier)
}

@Composable
private fun CanvasPagesPanel(component: TextCardComponent, modifier: Modifier = Modifier) {
    var showCustomSizeDialog by remember { mutableStateOf(false) }
    val layout = component.layout
    val onCollapse = LocalEditorPanelCollapse.current
    val outputModes = remember { listOf(TextCardOutputMode.Pages, TextCardOutputMode.LongImage) }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            (component.document.background as? com.wanbaohe.textcard.domain.model.BackgroundSpec.Stationery)
                ?.let { stationery ->
                    item(key = "follow_stationery", contentType = "canvas") {
                        CanvasCell(
                            canvas = CanvasSpec.Stationery(
                                paperId = stationery.paperId,
                                stationeryWidth = stationery.nativeWidth,
                                stationeryHeight = stationery.nativeHeight,
                            ),
                            document = component.document,
                            title = stringResource(R.string.textcard_canvas_follow_stationery),
                            ratioLabel = "${stationery.nativeWidth}×${stationery.nativeHeight}",
                            selected = component.document.canvas is CanvasSpec.Stationery,
                            onClick = component::followSelectedStationery,
                        )
                    }
                }
            items(
                items = CanvasSpec.builtIn,
                key = { it.ratioLabel },
                contentType = { "canvas" },
            ) { canvas ->
                CanvasCell(
                    canvas = canvas,
                    document = component.document,
                    selected = component.document.canvas == canvas,
                    onClick = { component.updateCanvas(canvas) },
                )
            }
            item(key = "custom", contentType = "canvas") {
                val custom = component.document.canvas as? CanvasSpec.Custom
                val previewCanvas = custom ?: component.lastCustomCanvas ?: CanvasSpec.Portrait
                CanvasCell(
                    canvas = previewCanvas,
                    document = component.document,
                    title = stringResource(R.string.textcard_canvas_custom),
                    ratioLabel = custom?.ratioLabel
                        ?: component.lastCustomCanvas?.ratioLabel
                        ?: "+",
                    selected = custom != null,
                    onClick = { showCustomSizeDialog = true },
                )
            }
        }

        // 输出模式 + 页码开关 + 收起箭头 合并为单行
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            GlassSegmentedButtonRow(
                options = outputModes,
                selectedOption = component.document.outputMode,
                onOptionSelected = component::updateOutputMode,
                hugContent = true,
                buttonHeight = 32.dp,
                label = { mode ->
                    Text(
                        text = stringResource(
                            if (mode == TextCardOutputMode.LongImage) {
                                R.string.textcard_output_long_image
                            } else {
                                R.string.textcard_output_pages
                            }
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                },
            )
            Spacer(Modifier.weight(1f))
            if (component.document.outputMode == TextCardOutputMode.Pages) {
                Text(
                    text = stringResource(R.string.textcard_page_number),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                GlassSwitch(
                    checked = component.document.showPageNumber,
                    onCheckedChange = component::updateShowPageNumber,
                )
            }
            if (onCollapse != null) {
                EnhancedIconButton(
                    onClick = onCollapse,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineExpandMore,
                        contentDescription = stringResource(R.string.textcard_hide_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                    )
                }
            }
        }

        if (component.document.outputMode == TextCardOutputMode.LongImage) {
            val pagesHeight = layout?.pages?.sumOf { it.canvas.height } ?: 0
            val requiredHeight = if (component.document.requiresStitchedLongImage) {
                pagesHeight
            } else {
                layout?.longImage?.canvas?.height ?: layout?.longImageRequiredHeight ?: 0
            }
            val overBudget = requiredHeight > TextCardDocument.MAX_LONG_IMAGE_SIDE ||
                component.document.canvas.width.toLong() * requiredHeight >
                TextCardDocument.MAX_LONG_IMAGE_PIXELS
            val unavailable = if (component.document.requiresStitchedLongImage) {
                pagesHeight == 0 || overBudget
            } else {
                layout?.longImage == null
            }
            if (unavailable) {
                Text(
                    text = stringResource(R.string.textcard_long_image_too_large, requiredHeight),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        val pages = layout?.pages.orEmpty()
        if (pages.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                itemsIndexed(
                    items = pages,
                    key = { index, _ -> index },
                    contentType = { _, _ -> "page_thumb" },
                ) { index, page ->
                    val selected = component.currentPage == index
                    GlassCard(
                        onClick = { component.setCurrentPage(index) },
                        colors = if (selected) {
                            tintedGlassCardColors(MaterialTheme.colorScheme.primaryContainer)
                        } else null,
                        modifier = Modifier.width(72.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CardCanvasPreview(
                                state = page,
                                cornerRadius = 6.dp,
                                interactive = false,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(3.dp),
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                if (page.startsAtManualPageBreak(component.document)) {
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = stringResource(R.string.textcard_manual_page_break_short),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomSizeDialog) {
        CustomSizeDialog(
            initial = component.document.canvas as? CanvasSpec.Custom
                ?: component.lastCustomCanvas,
            onConfirm = { width, height ->
                component.updateCustomCanvas(width, height)
                showCustomSizeDialog = false
            },
            onDismiss = { showCustomSizeDialog = false },
        )
    }
}

@Composable
private fun CanvasCell(
    canvas: CanvasSpec,
    document: TextCardDocument,
    title: String = stringResource(canvas.titleRes),
    ratioLabel: String = canvas.ratioLabel,
    selected: Boolean,
    onClick: () -> Unit,
) {
    GlassCard(
        onClick = onClick,
        shape = ThemeCorners(14.dp),
        colors = if (selected) {
            tintedGlassCardColors(MaterialTheme.colorScheme.primaryContainer)
        } else null,
        modifier = Modifier.width(96.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(8.dp),
        ) {
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                val fitHeight = maxWidth / maxHeight > canvas.aspectRatio
                val previewWidth = if (fitHeight) {
                    maxHeight * canvas.aspectRatio
                } else maxWidth
                val previewHeight = if (fitHeight) {
                    maxHeight
                } else maxWidth / canvas.aspectRatio
                CardCanvasPreview(
                    state = TextCardRenderState(
                        canvas = canvas,
                        background = document.background,
                        backgroundOpacity = document.backgroundOpacity,
                    ),
                    cornerRadius = 4.dp,
                    interactive = false,
                    modifier = Modifier.size(previewWidth, previewHeight),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = ratioLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
