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

package com.wanbaohe.core.ui.widget.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.domain.image.model.MetadataTag
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.Exif
import com.wanbaohe.core.ui.utils.helper.ImageUtils.localizedName
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.preferences.PreferenceItem
import com.wanbaohe.core.ui.widget.text.AutoSizeText
import com.wanbaohe.core.ui.widget.text.RoundedTextField
import com.wanbaohe.core.ui.widget.text.TitleItem
import java.util.Locale
import com.t8rin.imagetoolbox.core.resources.icons.ArrowBack
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRemove
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearchOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch

/**
 * RAW 专用标签（ORF / RW2 / DNG），普通图片没有这些字段，
 * 混在通用标签列表里只会干扰选择。
 */
private val RAW_ONLY_TAGS: Set<MetadataTag> = setOf(
    MetadataTag.OrfPreviewImageStart,
    MetadataTag.OrfPreviewImageLength,
    MetadataTag.OrfAspectFrame,
    MetadataTag.Rw2SensorBottomBorder,
    MetadataTag.Rw2SensorLeftBorder,
    MetadataTag.Rw2SensorRightBorder,
    MetadataTag.Rw2SensorTopBorder,
    MetadataTag.Rw2Iso,
    MetadataTag.DngVersion,
    MetadataTag.DefaultCropSize,
)

@Composable
fun AddExifSheet(
    visible: Boolean,
    onDismiss: (Boolean) -> Unit,
    selectedTags: List<MetadataTag>,
    onTagSelected: (MetadataTag) -> Unit,
    isTagsRemovable: Boolean = false,
    presentTags: Set<MetadataTag> = emptySet()
) {
    val context = LocalContext.current
    val tags by remember(selectedTags, isTagsRemovable, presentTags, context) {
        derivedStateOf {
            val candidates = MetadataTag.entries.filter { it !in RAW_ONLY_TAGS }
            val visibleTags = if (isTagsRemovable) {
                candidates
            } else {
                candidates.filter { it !in selectedTags }
            }
            visibleTags.sortedWith(
                compareBy<MetadataTag>(
                    // 已勾选的排最前
                    { it !in selectedTags },
                    // 本图实际存在的标签靠前
                    { it !in presentTags },
                    // 按当前语言的显示名排序，不再按 tag key 字母序
                    { it.localizedName(context).lowercase() }
                )
            )
        }
    }
    if (tags.isEmpty()) {
        SideEffect {
            onDismiss(false)
        }
    }
    var isSearching by rememberSaveable {
        mutableStateOf(false)
    }
    var searchKeyword by rememberSaveable(isSearching) {
        mutableStateOf("")
    }
    val list by remember(tags, searchKeyword) {
        derivedStateOf {
            tags.filter {
                it.localizedName(context).contains(searchKeyword, true)
                        || it.localizedName(context, Locale.ENGLISH).contains(searchKeyword, true)
            }
        }
    }
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        confirmButton = {},
        enableBottomContentWeight = false,
        title = {
            AnimatedContent(
                targetState = isSearching
            ) { searching ->
                if (searching) {
                    BackHandler {
                        searchKeyword = ""
                        isSearching = false
                    }
                    ProvideTextStyle(value = MaterialTheme.typography.bodyLarge) {
                        RoundedTextField(
                            maxLines = 1,
                            hint = { Text(stringResource(id = R.string.search_here)) },
                            keyboardOptions = KeyboardOptions.Default.copy(
                                imeAction = ImeAction.Search,
                                autoCorrectEnabled = null
                            ),
                            value = searchKeyword,
                            onValueChange = {
                                searchKeyword = it
                            },
                            startIcon = {
                                EnhancedIconButton(
                                    onClick = {
                                        searchKeyword = ""
                                        isSearching = false
                                    },
                                    modifier = Modifier.padding(start = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronLeft,
                                        contentDescription = stringResource(R.string.exit),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            endIcon = {
                                AnimatedVisibility(
                                    visible = searchKeyword.isNotEmpty(),
                                    enter = fadeIn() + scaleIn(),
                                    exit = fadeOut() + scaleOut()
                                ) {
                                    EnhancedIconButton(
                                        onClick = {
                                            searchKeyword = ""
                                        },
                                        modifier = Modifier.padding(end = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                                            contentDescription = stringResource(R.string.close),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            shape = CircleShape
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TitleItem(
                            text = stringResource(
                                if (isTagsRemovable) R.string.tags_to_remove else R.string.add_tag
                            ),
                            icon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Exif
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        EnhancedIconButton(
                            onClick = { isSearching = true },
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearch,
                                contentDescription = stringResource(R.string.search_here)
                            )
                        }
                        EnhancedButton(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = { onDismiss(false) }
                        ) {
                            AutoSizeText(stringResource(R.string.close))
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                }
            }
        },
        sheetContent = {
            AnimatedContent(list.isNotEmpty()) { haveData ->
                if (haveData) {
                    LazyColumn(
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(
                            items = list,
                            key = { _, t -> t.key }
                        ) { index, tag ->
                            val isSelected by remember(isTagsRemovable, tag, selectedTags) {
                                derivedStateOf {
                                    isTagsRemovable && tag in selectedTags
                                }
                            }
                            val endIcon by remember(isSelected) {
                                derivedStateOf {
                                    if (isSelected) {
                                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRemove
                                    } else com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAddCircleOutline
                                }
                            }
                            PreferenceItem(
                                title = tag.localizedName,
                                subtitle = if (tag in presentTags) {
                                    stringResource(R.string.tag_present_in_image)
                                } else null,
                                modifier = Modifier,
                                endIcon = endIcon,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(
                                    animateFloatAsState(if (isSelected) 0.35f else 0.1f).value
                                ),
                                shape = ShapeDefaults.byIndex(
                                    index = index,
                                    size = list.size
                                ),
                                onClick = {
                                    onTagSelected(tag)
                                }
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.5f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.nothing_found_by_search),
                            fontSize = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(
                                start = 24.dp,
                                end = 24.dp,
                                top = 8.dp,
                                bottom = 8.dp
                            )
                        )
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearchOff,
                            contentDescription = null,
                            modifier = Modifier
                                .weight(2f)
                                .sizeIn(maxHeight = 140.dp, maxWidth = 140.dp)
                                .fillMaxSize()
                        )
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    )
}