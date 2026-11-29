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

package com.t8rin.imagetoolbox.feature.pdf_tools.presentation.remove_pages.components

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.CheckCircle
import com.t8rin.imagetoolbox.core.resources.icons.Pages
import com.t8rin.imagetoolbox.core.resources.icons.Restore
import com.wanbaohe.core.ui.theme.White
import com.wanbaohe.core.ui.widget.buttons.MediaCheckBox
import com.wanbaohe.core.ui.widget.controls.page.PageInputDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.enhanced.enhancedFlingBehavior
import com.wanbaohe.core.ui.widget.enhanced.hapticsClickable
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.animateContentSizeNoClip
import com.wanbaohe.core.ui.widget.modifier.container
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.core.ui.widget.modifier.transparencyChecker
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


@Composable
internal fun PdfPagesRemoveGrid(
    pages: List<Any>,
    modifier: Modifier = Modifier
        .container(
            shape = ShapeDefaults.extraLarge,
            clip = false
        ),
    onUpdatePages: (List<Int>) -> Unit,
    onClearAll: () -> Unit,
    pagesToDelete: List<Int>,
    onClickPage: (Int) -> Unit,
    title: String = stringResource(R.string.pages_selection),
    coerceHeight: Boolean = true,
    pagesCount: Int
) {
    var showPageSelector by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .then(
                if (coerceHeight) {
                    Modifier
                        .heightIn(
                            max = LocalWindowInfo.current.containerDpSize.height * 0.7f
                        )
                } else {
                    Modifier
                }
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .padding(
                    top = 16.dp,
                    bottom = 8.dp,
                    start = 16.dp,
                    end = 8.dp
                )
        ) {
            Text(
                fontWeight = FontWeight.Medium,
                text = title,
                modifier = Modifier.weight(1f),
                fontSize = 18.sp,
            )
            Spacer(Modifier.width(16.dp))

            EnhancedButton(
                onClick = { showPageSelector = true },
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                contentPadding = PaddingValues(start = 8.dp, end = 10.dp),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .height(30.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Pages,
                        contentDescription = "manually",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.manually))
                }
            }
            EnhancedButton(
                onClick = onClearAll,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                contentPadding = PaddingValues(start = 8.dp, end = 12.dp),
                modifier = Modifier
                    .padding(start = 8.dp, end = 8.dp)
                    .height(30.dp),
            ) {
                Row {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = "Restore",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.reset))
                }
            }
        }
        Box(modifier = Modifier.weight(1f, false)) {
            val listState = rememberLazyGridState()
            LazyVerticalGrid(
                state = listState,
                modifier = Modifier
                    .fadingEdges(
                        scrollableState = listState,
                        isVertical = true
                    )
                    .animateContentSizeNoClip(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                flingBehavior = enhancedFlingBehavior(),
                columns = GridCells.Adaptive(minSize = 150.dp)
            ) {
                itemsIndexed(
                    items = pages,
                    key = { _, uri -> uri.toString() + uri.hashCode() }
                ) { index, uri ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .container(
                                color = MaterialTheme.colorScheme.errorContainer,
                                resultPadding = 0.dp
                            )
                    ) {
                        val transition = updateTransition(index in pagesToDelete)

                        Box(
                            modifier = Modifier
                                .padding(
                                    transition.animateDp {
                                        if (it) 12.dp else 0.dp
                                    }.value
                                )
                                .container(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = AutoCornersShape(
                                        transition.animateDp {
                                            if (it) OneBoxDesignSystem.mediumRadius else 16.dp
                                        }.value
                                    ),
                                    resultPadding = 8.dp
                                )
                                .container(
                                    shape = AutoCornersShape(
                                        transition.animateDp {
                                            if (it) 4.dp else OneBoxDesignSystem.mediumRadius
                                        }.value
                                    ),
                                    color = Color.Transparent,
                                    resultPadding = 0.dp
                                )
                                .hapticsClickable { onClickPage(index) }
                        ) {
                            Picture(
                                model = uri,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .transparencyChecker(),
                                showTransparencyChecker = false,
                                shape = RectangleShape,
                                contentScale = ContentScale.Inside
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainerLow.copy(0.6f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    transition.animateDp {
                                        if (it) 6.dp else 12.dp
                                    }.value
                                )
                        ) {
                            MediaCheckBox(
                                isChecked = transition.targetState,
                                uncheckedColor = White.copy(0.8f),
                                checkedColor = MaterialTheme.colorScheme.onErrorContainer,
                                checkedIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.CheckCircle,
                                modifier = Modifier
                                    .clip(ShapeDefaults.circle)
                                    .background(
                                        transition.animateColor {
                                            if (it) MaterialTheme.colorScheme.errorContainer else Color.Transparent
                                        }.value
                                    )
                            )
                        }
                    }
                }
            }
        }
    }

    PageInputDialog(
        visible = showPageSelector,
        onDismiss = { showPageSelector = false },
        value = pagesToDelete,
        onValueChange = onUpdatePages,
        pagesCount = pagesCount
    )
}
