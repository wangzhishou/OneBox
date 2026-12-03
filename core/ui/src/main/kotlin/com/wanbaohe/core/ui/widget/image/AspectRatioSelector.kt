/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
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

package com.wanbaohe.core.ui.widget.image

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.domain.model.DomainAspectRatio
import com.t8rin.imagetoolbox.core.domain.utils.ifCasts
import com.t8rin.imagetoolbox.core.domain.utils.trimTrailingZero
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCrop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDashboardCustomize
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.wanbaohe.core.ui.widget.enhanced.hapticsClickable
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.clearFocusOnTap
import com.wanbaohe.core.ui.widget.modifier.container
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.core.ui.widget.text.RoundedTextField
import kotlin.math.abs

@Composable
fun AspectRatioSelector(
    modifier: Modifier = Modifier,
    selectedAspectRatio: DomainAspectRatio? = DomainAspectRatio.Free,
    unselectedCardColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    contentPadding: PaddingValues = PaddingValues(
        start = 16.dp,
        top = 4.dp,
        bottom = 16.dp,
        end = 16.dp + WindowInsets
            .navigationBars
            .asPaddingValues()
            .calculateEndPadding(LocalLayoutDirection.current)
    ),
    title: @Composable ColumnScope.() -> Unit = {
        Text(
            text = stringResource(id = R.string.aspect_ratio),
            modifier = Modifier
                .padding(
                    start = 8.dp,
                    end = 8.dp,
                    top = 16.dp,
                    bottom = 8.dp
                ),
            fontWeight = FontWeight.Medium
        )
    },
    enableFadingEdges: Boolean = true,
    onAspectRatioChange: (DomainAspectRatio) -> Unit,
    color: Color = Color.Unspecified,
    shape: Shape = ShapeDefaults.extraLarge,
    aspectRatios: List<DomainAspectRatio> = aspectRatios()
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .container(
                color = color,
                shape = shape,
                resultPadding = 0.dp
            )
            .clearFocusOnTap()
    ) {
        title()
        val listState = rememberLazyListState()
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            contentPadding = contentPadding,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fadingEdges(
                scrollableState = listState,
                enabled = enableFadingEdges
            )
        ) {
            itemsIndexed(
                items = aspectRatios,
                key = { _, a -> a.aspectRatioKey() },
                contentType = { _, a -> a.isNumericAspectRatio() }
            ) { index, item ->
                val selected = (item == selectedAspectRatio)
                    .or(
                        item is DomainAspectRatio.Custom && selectedAspectRatio is DomainAspectRatio.Custom
                    )
                val itemTitle = item.aspectRatioTitle(
                    original = stringResource(R.string.original),
                    free = stringResource(R.string.free),
                    custom = stringResource(R.string.custom)
                )
                val isNumeric by remember(item) {
                    derivedStateOf { item.isNumericAspectRatio() }
                }
                val cardColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else unselectedCardColor,
                    label = "aspectRatioCardColor"
                )
                val contentColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                if (isNumeric) {
                    NumericAspectRatioCard(
                        title = itemTitle,
                        ratio = item.value,
                        cardColor = cardColor,
                        contentColor = contentColor,
                        onClick = { onAspectRatioChange(aspectRatios[index]) }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .height(106.dp)
                            .container(
                                resultPadding = 0.dp,
                                color = cardColor
                            )
                            .hapticsClickable {
                                if (!item::class.isInstance(selectedAspectRatio)) {
                                    onAspectRatioChange(aspectRatios[index])
                                }
                            }
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            when (item) {
                                is DomainAspectRatio.Original -> {
                                    Icon(
                                        imageVector = Icons.Outlined.LineImage,
                                        contentDescription = null,
                                        tint = contentColor
                                    )
                                }

                                is DomainAspectRatio.Free -> {
                                    Icon(
                                        imageVector = Icons.Outlined.LineCrop,
                                        contentDescription = null,
                                        tint = contentColor
                                    )
                                }

                                else -> {
                                    Icon(
                                        imageVector = Icons.Outlined.LineDashboardCustomize,
                                        contentDescription = null,
                                        tint = contentColor
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = itemTitle,
                                fontSize = 14.sp,
                                lineHeight = 14.sp,
                                color = contentColor
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(visible = selectedAspectRatio is DomainAspectRatio.Custom) {
            Row(
                Modifier
                    .padding(8.dp)
                    .container(
                        shape = ShapeDefaults.extraLarge,
                        color = unselectedCardColor
                    )
            ) {
                var tempWidth by remember {
                    mutableStateOf(selectedAspectRatio?.widthProportion?.toString() ?: "1")
                }
                var tempHeight by remember {
                    mutableStateOf(selectedAspectRatio?.heightProportion?.toString() ?: "1")
                }
                RoundedTextField(
                    value = tempWidth,
                    onValueChange = { value ->
                        tempWidth = value
                        val width = abs(value.toFloatOrNull() ?: 0f).coerceAtLeast(1f)

                        selectedAspectRatio.ifCasts<DomainAspectRatio.Custom> { aspect ->
                            onAspectRatioChange(
                                aspect.copy(widthProportion = width)
                            )
                        }
                    },
                    shape = ShapeDefaults.smallStart,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    label = {
                        Text(stringResource(R.string.width, " "))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(
                            start = 8.dp,
                            top = 8.dp,
                            bottom = 8.dp,
                            end = 2.dp
                        )
                )
                RoundedTextField(
                    value = tempHeight,
                    onValueChange = { value ->
                        tempHeight = value
                        val height = abs(value.toFloatOrNull() ?: 1f).coerceAtLeast(1f)

                        selectedAspectRatio.ifCasts<DomainAspectRatio.Custom> { aspect ->
                            onAspectRatioChange(
                                aspect.copy(heightProportion = height)
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    shape = ShapeDefaults.smallEnd,
                    label = {
                        Text(stringResource(R.string.height, " "))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(
                            start = 2.dp,
                            top = 8.dp,
                            bottom = 8.dp,
                            end = 8.dp
                        ),
                )
            }
        }
    }
}

@Composable
private fun NumericAspectRatioCard(
    title: String,
    ratio: Float,
    cardColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val safeRatio = ratio.coerceIn(0.25f, 4f)
    val maxBox = 44f
    val (boxWidth, boxHeight) = if (safeRatio >= 1f) {
        maxBox to (maxBox / safeRatio).coerceAtLeast(14f)
    } else {
        (maxBox * safeRatio).coerceAtLeast(14f) to maxBox
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .width(90.dp)
            .height(106.dp)
            .container(
                resultPadding = 0.dp,
                color = cardColor
            )
            .hapticsClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(48.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = boxWidth.dp, height = boxHeight.dp)
                    .drawBehind {
                        drawRect(
                            color = contentColor,
                            style = Stroke(width = 1.75.dp.toPx())
                        )
                    }
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            fontSize = 14.sp,
            lineHeight = 14.sp,
            color = contentColor,
            maxLines = 1
        )
    }
}

private fun DomainAspectRatio.isNumericAspectRatio(): Boolean =
    this != DomainAspectRatio.Original && this != DomainAspectRatio.Free && this !is DomainAspectRatio.Custom

private fun DomainAspectRatio.aspectRatioKey(): String = when (this) {
    is DomainAspectRatio.Original -> "original"
    is DomainAspectRatio.Free -> "free"
    is DomainAspectRatio.Custom -> "custom"
    else -> "${widthProportion.toString().trimTrailingZero()}:${heightProportion.toString().trimTrailingZero()}"
}

private fun DomainAspectRatio.aspectRatioTitle(
    original: String,
    free: String,
    custom: String,
): String = when (this) {
    is DomainAspectRatio.Original -> original
    is DomainAspectRatio.Free -> free
    is DomainAspectRatio.Custom -> custom
    else -> "${widthProportion.toString().trimTrailingZero()}:${heightProportion.toString().trimTrailingZero()}"
}

val DomainAspectRatio.Companion.Saver by lazy {
    Saver<DomainAspectRatio?, String>(
        save = {
            it?.asString()
        },
        restore = {
            DomainAspectRatio.fromString(it)
        }
    )
}
