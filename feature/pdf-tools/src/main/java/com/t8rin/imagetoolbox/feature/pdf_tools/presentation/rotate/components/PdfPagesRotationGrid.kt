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

package com.t8rin.imagetoolbox.feature.pdf_tools.presentation.rotate.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.wanbaohe.core.ui.utils.animation.lessSpringySpec
import com.wanbaohe.core.ui.widget.enhanced.enhancedFlingBehavior
import com.wanbaohe.core.ui.widget.enhanced.hapticsClickable
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.pdftools.ui.DEFAULT_PDF_ASPECT_RATIO
import com.wanbaohe.pdftools.ui.PdfGridActionChip
import com.wanbaohe.pdftools.ui.PdfPageGridScaffold
import com.wanbaohe.pdftools.ui.PdfPageNumberBadge
import com.wanbaohe.pdftools.ui.pdfGridContentPadding

@Composable
internal fun PdfPagesRotationGrid(
    pages: List<Any>,
    modifier: Modifier = Modifier,
    onAutoClick: () -> Unit,
    onRotateAll: () -> Unit,
    onClearAll: () -> Unit,
    rotations: List<Int>,
    onRotateAt: (Int) -> Unit,
    title: String = stringResource(R.string.pages),
    coerceHeight: Boolean = true
) {
    PdfPageGridScaffold(
        title = title,
        pageCount = pages.size,
        modifier = modifier.then(
            if (coerceHeight) {
                Modifier.heightIn(max = LocalWindowInfo.current.containerDpSize.height * 0.82f)
            } else {
                Modifier
            }
        ),
        actions = {
            PdfGridActionChip(
                text = stringResource(R.string.auto),
                icon = Icons.Outlined.LineAutoFix,
                contentDescription = stringResource(R.string.auto),
                onClick = onAutoClick,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            PdfGridActionChip(
                text = stringResource(R.string.all),
                icon = Icons.Outlined.LineRotateRight,
                contentDescription = stringResource(R.string.ui_pdf_stage_rotate_all),
                onClick = onRotateAll,
            )
            PdfGridActionChip(
                text = stringResource(R.string.reset),
                icon = Icons.Outlined.LineUndo,
                contentDescription = stringResource(R.string.restore),
                onClick = onClearAll,
            )
        },
    ) { columns ->
        val listState = rememberLazyGridState()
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
            itemsIndexed(
                items = pages,
                key = { _, uri -> uri.toString() + uri.hashCode() },
                contentType = { _, _ -> "pdf_rotation_page" },
            ) { index, uri ->
                var aspect by remember(uri) { mutableFloatStateOf(DEFAULT_PDF_ASPECT_RATIO) }
                val targetRotation = ((rotations.getOrNull(index) ?: 0) % 360 + 360) % 360
                val animatedAngle by animateFloatAsState(
                    targetValue = rotations.getOrNull(index)?.toFloat() ?: 0f,
                    animationSpec = lessSpringySpec(),
                    label = "pageRotationAngle",
                )
                GlassSurface(
                    style = if (targetRotation != 0) GlassStyle.Thick else GlassStyle.Regular,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = ShapeDefaults.large,
                    borderWidth = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspect)
                        .hapticsClickable { onRotateAt(index) },
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val quarterTurn = targetRotation % 180 != 0
                        val fitWidth = if (quarterTurn) {
                            minOf(maxHeight, maxWidth * aspect)
                        } else {
                            minOf(maxWidth, maxHeight * aspect)
                        }
                        val fitHeight = fitWidth / aspect
                        Picture(
                            model = uri,
                            modifier = Modifier
                                .size(width = fitWidth, height = fitHeight)
                                .align(Alignment.Center)
                                .rotate(animatedAngle),
                            showTransparencyChecker = false,
                            contentScale = ContentScale.Fit,
                            onSuccess = { success ->
                                val image = success.result.image
                                if (image.height > 0) {
                                    aspect = (image.width.toFloat() / image.height)
                                        .coerceIn(0.4f, 2.5f)
                                }
                            },
                        )
                        PdfPageNumberBadge(
                            pageNumber = index + 1,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(2.dp),
                        )
                        if (targetRotation != 0) {
                            PdfRotationDegreeBadge(
                                degrees = targetRotation,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfRotationDegreeBadge(
    degrees: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .glassBackground(
                style = GlassStyle.Thick,
                shape = ShapeDefaults.circle,
                color = MaterialTheme.colorScheme.primaryContainer,
                borderWidth = 0.dp,
            )
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "${degrees}°",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
