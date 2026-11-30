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

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassScrollEffectScope
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.model.CanvasSpec
import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.model.TextCardOutputMode
import com.wanbaohe.textcard.domain.model.TextCardRenderState
import com.wanbaohe.textcard.domain.model.startsAtManualPageBreak
import com.wanbaohe.textcard.presentation.editor.CardCanvasPreview
import com.wanbaohe.textcard.presentation.screenLogic.TextCardComponent
import com.wanbaohe.textcard.presentation.selection.CustomSizeDialog

/**
 * 非模态「版面与背景」双页面板（复用 [EditorPagedPanel]）：
 * - 页 1「页面」：横向画布比例卡 + 紧凑「多页/长图 + 页码开关」单行 + 多页缩略图横滚条；
 * - 页 2「背景」：紧凑分类背景条 + 不透明度滑杆，右侧头部附带在线纸张刷新按钮。
 */
@Composable
fun PagesPanel(
    component: TextCardComponent,
    modifier: Modifier = Modifier,
) {
    val pagesLabel = stringResource(R.string.textcard_tab_pages)
    val bgLabel = stringResource(R.string.textcard_tab_background)
    val tabs = remember(pagesLabel, bgLabel) {
        listOf(
            EditorPanelTab(id = "pages", label = pagesLabel),
            EditorPanelTab(id = "background", label = bgLabel),
        )
    }

    EditorPagedPanel(
        tabs = tabs,
        pageHeight = 196.dp,
        userScrollEnabled = false,
        modifier = modifier,
        trailingHeaderContent = {
            EnhancedIconButton(
                onClick = component::refreshRemotePapers,
                enabled = !component.remotePapersRefreshing,
                modifier = Modifier.size(34.dp),
            ) {
                if (component.remotePapersRefreshing) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.textcard_refresh_papers),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
    ) { page ->
        when (page) {
            0 -> CanvasPagesPanel(component)
            else -> BackgroundPanel(component)
        }
    }
}

@Composable
private fun CanvasPagesPanel(component: TextCardComponent) {
    var showCustomSizeDialog by remember { mutableStateOf(false) }
    val layout = component.layout
    val canvasListState = rememberLazyListState()
    val pagesListState = rememberLazyListState()

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        GlassScrollEffectScope(isScrolling = canvasListState.isScrollInProgress) {
            LazyRow(
                state = canvasListState,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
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
        }

        // 输出模式 + 页码开关 合并为单行
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextCardOptionPill(
                label = stringResource(R.string.textcard_output_pages),
                selected = component.document.outputMode == TextCardOutputMode.Pages,
                onClick = { component.updateOutputMode(TextCardOutputMode.Pages) },
            )
            TextCardOptionPill(
                label = stringResource(R.string.textcard_output_long_image),
                selected = component.document.outputMode == TextCardOutputMode.LongImage,
                onClick = { component.updateOutputMode(TextCardOutputMode.LongImage) },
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
        }

        if (component.document.outputMode == TextCardOutputMode.LongImage) {
            val requiredHeight = layout?.longImageRequiredHeight ?: 0
            val overBudget = requiredHeight > TextCardDocument.MAX_LONG_IMAGE_SIDE ||
                component.document.canvas.width.toLong() * requiredHeight >
                TextCardDocument.MAX_LONG_IMAGE_PIXELS
            if (layout?.longImage == null && (component.document.annotations.isEmpty() || overBudget)) {
                Text(
                    text = stringResource(
                        R.string.textcard_long_image_too_large,
                        layout?.longImageRequiredHeight ?: 0,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        val pages = layout?.pages.orEmpty()
        if (pages.size > 1) {
            GlassScrollEffectScope(isScrolling = pagesListState.isScrollInProgress) {
                LazyRow(
                    state = pagesListState,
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
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.onPrimaryContainer)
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
