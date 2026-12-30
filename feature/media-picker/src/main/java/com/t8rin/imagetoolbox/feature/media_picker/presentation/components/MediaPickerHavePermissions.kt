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

package com.t8rin.imagetoolbox.feature.media_picker.presentation.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.wanbaohe.core.ui.widget.enhanced.EnhancedChip
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.animateContentSizeNoClip
import com.wanbaohe.core.ui.widget.modifier.drawHorizontalStroke
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.core.ui.widget.other.BoxAnimatedVisibility
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.text.AutoSizeText
import com.t8rin.imagetoolbox.feature.media_picker.domain.model.Album
import com.t8rin.imagetoolbox.feature.media_picker.domain.model.AllowedMedia
import com.t8rin.imagetoolbox.feature.media_picker.presentation.screenLogic.MediaPickerComponent

@Composable
internal fun MediaPickerHavePermissions(
    component: MediaPickerComponent,
    allowedMedia: AllowedMedia,
    allowMultiple: Boolean,
    onPicked: (List<Uri>) -> Unit,
    isPartialAccess: Boolean = false,
    onManagePartialAccess: () -> Unit = {},
    onUseSystemPicker: () -> Unit = {},
) {
    var selectedAlbumIndex by rememberSaveable { mutableLongStateOf(-1) }

    val albumsState by component.albumsState.collectAsState()
    val mediaState by component.mediaState.collectAsState()
    var isSearching by rememberSaveable {
        mutableStateOf(false)
    }
    val hasNoMedia = mediaState.media.isEmpty() && !mediaState.isLoading

    Column {
        // 部分授权且当前有可展示照片时，顶部保留简洁的「选择更多」入口；
        // 当已授权照片为 0 张时，居中空态已直接承接「选择更多照片」，避免同屏出现两套重复操作。
        AnimatedVisibility(visible = isPartialAccess && !hasNoMedia) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                style = GlassStyle.Regular,
                color = MaterialTheme.colorScheme.surfaceContainer,
                borderWidth = 0.dp,
                shape = ShapeDefaults.large,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(com.shifenmiao.core.R.string.media_picker_partial_access_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    GlassTonalButton(
                        onClick = onManagePartialAccess,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = GlassStyle.Medium,
                        borderWidth = 0.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(com.shifenmiao.core.R.string.media_picker_manage_access),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = albumsState.albums.size > 1
        ) {
            val layoutDirection = LocalLayoutDirection.current
            var showAlbumThumbnail by rememberSaveable {
                mutableStateOf(false)
            }
            val listState = rememberLazyListState()
            Row(
                modifier = Modifier
                    .drawHorizontalStroke()
                    .glassBackground(
                        style = GlassStyle.Medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        borderWidth = 0.dp,
                    )
            ) {
                LazyRow(
                    modifier = Modifier
                        .weight(1f)
                        .fadingEdges(listState)
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(
                        space = 8.dp
                    ),
                    contentPadding = PaddingValues(
                        start = WindowInsets.displayCutout
                            .asPaddingValues()
                            .calculateStartPadding(layoutDirection) + 8.dp,
                        end = WindowInsets.displayCutout
                            .asPaddingValues()
                            .calculateEndPadding(layoutDirection) + 8.dp
                    ),
                    state = listState
                ) {
                    items(
                        items = albumsState.albums,
                        key = Album::toString
                    ) { album ->
                        val selected = selectedAlbumIndex == album.id
                        val isImageVisible = showAlbumThumbnail && album.uri.isNotEmpty()
                        EnhancedChip(
                            selected = selected,
                            selectedColor = MaterialTheme.colorScheme.secondaryContainer,
                            unselectedColor = MaterialTheme.colorScheme.surfaceContainer,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = {
                                selectedAlbumIndex = album.id
                                component.getAlbum(selectedAlbumIndex)
                            },
                            contentPadding = PaddingValues(
                                horizontal = animateDpAsState(
                                    if (isImageVisible) 8.dp
                                    else 12.dp
                                ).value,
                                vertical = animateDpAsState(
                                    if (isImageVisible) 8.dp
                                    else 0.dp
                                ).value
                            ),
                            label = {
                                val title =
                                    if (album.id == -1L) stringResource(R.string.all) else album.label
                                Column(
                                    modifier = Modifier
                                        .animateContentSizeNoClip(
                                            alignment = Alignment.Center
                                        )
                                        .then(
                                            if (showAlbumThumbnail && album.uri.isEmpty()) {
                                                Modifier.height(140.dp)
                                            } else Modifier
                                        ),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    var width by remember {
                                        mutableStateOf(1.dp)
                                    }
                                    val density = LocalDensity.current
                                    Text(
                                        text = title,
                                        modifier = Modifier.onSizeChanged {
                                            width = with(density) {
                                                it.width.toDp().coerceAtLeast(100.dp)
                                            }
                                        }
                                    )
                                    BoxAnimatedVisibility(
                                        visible = isImageVisible,
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically()
                                    ) {
                                        Box {
                                            BoxAnimatedVisibility(
                                                visible = width > 1.dp,
                                                enter = fadeIn() + scaleIn(),
                                                exit = fadeOut() + scaleOut()
                                            ) {
                                                Picture(
                                                    model = album.uri,
                                                    modifier = Modifier
                                                        .padding(top = 8.dp)
                                                        .height(100.dp)
                                                        .width(width),
                                                    shape = ShapeDefaults.small
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .padding(top = 8.dp)
                                                    .height(100.dp)
                                                    .width(width)
                                                    .clip(ShapeDefaults.small)
                                                    .background(
                                                        MaterialTheme
                                                            .colorScheme
                                                            .surfaceContainerLow
                                                            .copy(0.6f)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                AutoSizeText(
                                                    text = album.count.toString(),
                                                    style = MaterialTheme.typography.headlineLarge.copy(
                                                        fontSize = 20.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            defaultMinSize = 32.dp,
                            shape = ShapeDefaults.default
                        )
                    }
                }
                EnhancedIconButton(
                    onClick = { showAlbumThumbnail = !showAlbumThumbnail }
                ) {
                    val rotation by animateFloatAsState(if (showAlbumThumbnail) 180f else 0f)
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExpandMore,
                        contentDescription = stringResource(com.shifenmiao.core.R.string.expand),
                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize).rotate(rotation)
                    )
                }
            }
        }
        MediaPickerGridWithOverlays(
            component = component,
            isSearching = isSearching,
            allowedMedia = allowedMedia,
            allowMultiple = allowMultiple,
            selectedAlbumIndex = selectedAlbumIndex,
            onSearchingChange = { isSearching = it },
            onPicked = onPicked,
            isPartialAccess = isPartialAccess,
            onManagePartialAccess = onManagePartialAccess,
            onUseSystemPicker = onUseSystemPicker,
        )
    }
    BackHandler(selectedAlbumIndex != -1L) {
        selectedAlbumIndex = -1L
        component.getAlbum(selectedAlbumIndex)
    }

    BackHandler(isSearching) {
        isSearching = false
    }
}
