/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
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

package com.t8rin.imagetoolbox.feature.pdf_tools.presentation.rearrange.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDragHandle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.wanbaohe.core.ui.widget.enhanced.enhancedFlingBehavior
import com.wanbaohe.core.ui.widget.enhanced.longPress
import com.wanbaohe.core.ui.widget.enhanced.press
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.pdftools.audio.PaperFlipSound
import com.wanbaohe.pdftools.ui.DEFAULT_PDF_ASPECT_RATIO
import com.wanbaohe.pdftools.ui.PdfGridActionChip
import com.wanbaohe.pdftools.ui.PdfPageCornerBadge
import com.wanbaohe.pdftools.ui.PdfPageGridScaffold
import com.wanbaohe.pdftools.ui.PdfPageNumberBadge
import com.wanbaohe.pdftools.ui.pdfGridContentPadding
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

@Composable
internal fun PdfPagesRearrangeGrid(
    pages: List<PageData>?,
    modifier: Modifier = Modifier,
    onReorder: (List<PageData>) -> Unit,
    title: String = stringResource(R.string.hold_drag_drop),
    coerceHeight: Boolean = true
) {
    val data = remember(pages) { mutableStateOf(pages ?: emptyList()) }
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyGridState()

    val state = rememberReorderableLazyGridState(
        lazyGridState = listState,
        onMove = { from, to ->
            haptics.press()
            data.value = data.value.toMutableList().apply {
                add(to.index, removeAt(from.index))
            }
        }
    )

    PdfPageGridScaffold(
        title = title,
        pageCount = data.value.size,
        modifier = modifier.then(
            if (coerceHeight) {
                Modifier.heightIn(max = LocalWindowInfo.current.containerDpSize.height * 0.82f)
            } else {
                Modifier
            }
        ),
        actions = {
            PdfGridActionChip(
                text = stringResource(R.string.reset),
                icon = Icons.Outlined.LineUndo,
                contentDescription = stringResource(R.string.restore),
                onClick = { onReorder(data.value.sortedBy { it.index }) },
            )
        },
    ) { columns ->
        LazyVerticalGrid(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .fadingEdges(scrollableState = listState, isVertical = true),
            contentPadding = pdfGridContentPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            flingBehavior = enhancedFlingBehavior(),
            columns = GridCells.Fixed(columns),
        ) {
            items(
                items = data.value,
                key = { uri -> uri.toString() + uri.hashCode() },
                contentType = { "pdf_rearrange_page" },
            ) { page ->
                ReorderableItem(
                    state = state,
                    key = page.toString() + page.hashCode(),
                ) { isDragging ->
                    var aspect by remember(page.request) {
                        mutableFloatStateOf(DEFAULT_PDF_ASPECT_RATIO)
                    }
                    GlassSurface(
                        style = if (isDragging) GlassStyle.Dense else GlassStyle.Regular,
                        color = if (isDragging) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = ShapeDefaults.large,
                        borderWidth = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect)
                            .graphicsLayer {
                                alpha = if (isDragging) 0.9f else 1f
                                scaleX = if (isDragging) 1.03f else 1f
                                scaleY = scaleX
                            }
                            .longPressDraggableHandle(
                                onDragStarted = { haptics.longPress() },
                                onDragStopped = {
                                    onReorder(data.value)
                                    PaperFlipSound.play()
                                },
                            ),
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            Picture(
                                model = page.request,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(5.dp),
                                shape = ShapeDefaults.default,
                                contentScale = ContentScale.Fit,
                                showTransparencyChecker = false,
                                onSuccess = { success ->
                                    val image = success.result.image
                                    if (image.height > 0) {
                                        aspect = (image.width.toFloat() / image.height)
                                            .coerceIn(0.4f, 2.5f)
                                    }
                                },
                            )
                            PdfPageNumberBadge(
                                pageNumber = page.index + 1,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp),
                            )
                            PdfPageCornerBadge(
                                icon = Icons.Outlined.LineDragHandle,
                                contentDescription = stringResource(R.string.hold_drag_drop),
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

internal data class PageData(
    val index: Int,
    val request: ImageRequest
)
