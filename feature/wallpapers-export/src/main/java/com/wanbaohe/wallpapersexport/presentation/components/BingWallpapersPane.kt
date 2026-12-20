/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.wallpapersexport.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R as OneBoxRes
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.common.ui.ImageSourceTag
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassPullToRefreshBox
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.wallpapersexport.domain.model.BingWallpaper
import com.wanbaohe.wallpapersexport.domain.model.BingWallpaperCategory
import com.wanbaohe.wallpapersexport.domain.model.BingWallpaperOrientation
import com.wanbaohe.wallpapersexport.domain.model.BingWallpapersState
import com.wanbaohe.wallpapersexport.domain.model.filterByCategory

private const val PORTRAIT_ASPECT_RATIO = 9f / 16f
private const val LANDSCAPE_ASPECT_RATIO = 16f / 9f
private val WallpaperCardShape = RoundedCornerShape(18.dp)
private val WallpaperImageShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)

@Composable
internal fun BingWallpapersPane(
    state: BingWallpapersState,
    orientation: BingWallpaperOrientation,
    selectedCategoryId: String?,
    isRefreshing: Boolean,
    onCategoryChange: (String?) -> Unit,
    onWallpaperClick: (wallpaperId: String) -> Unit,
    onPortraitVariantFailed: (wallpaperId: String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cacheWindow = remember {
        LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f)
    }
    val gridState = rememberLazyStaggeredGridState()
    LaunchedEffect(selectedCategoryId) {
        gridState.scrollToItem(0)
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (state is BingWallpapersState.Success && state.categories.isNotEmpty()) {
            BingCategoryRow(
                categories = state.categories,
                selectedCategoryId = selectedCategoryId,
                onCategoryChange = onCategoryChange,
            )
        }
        GlassPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRetry,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when (state) {
                BingWallpapersState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 3.dp,
                        )
                    }
                }

                is BingWallpapersState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlassSurface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            style = GlassStyle.Regular,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = stringResource(OneBoxRes.string.bing_wallpapers_load_failed),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                PrimaryButton(
                                    text = stringResource(OneBoxRes.string.bing_wallpapers_retry),
                                    onClick = onRetry,
                                    icon = {
                                        Icon(
                                            imageVector = CoreIcons.Outlined.Refresh,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }

                is BingWallpapersState.Success -> {
                    val visibleWallpapers = remember(state.wallpapers, selectedCategoryId) {
                        state.wallpapers.filterByCategory(selectedCategoryId)
                    }
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Adaptive(minSize = 156.dp),
                        state = gridState,
                        cacheWindow = cacheWindow,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalItemSpacing = 12.dp,
                    ) {
                        itemsIndexed(
                            items = visibleWallpapers,
                            key = { _, item -> item.id },
                            contentType = { _, _ -> "wallpaper_card" },
                        ) { _, wallpaper ->
                            BingWallpaperCard(
                                wallpaper = wallpaper,
                                orientation = orientation,
                                onPortraitVariantFailed = { onPortraitVariantFailed(wallpaper.id) },
                                onClick = { onWallpaperClick(wallpaper.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BingCategoryRow(
    categories: List<BingWallpaperCategory>,
    selectedCategoryId: String?,
    onCategoryChange: (String?) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "wallpaper_category_all") {
            GlassFilterChip(
                selected = selectedCategoryId == null,
                onClick = { onCategoryChange(null) },
                label = { Text(stringResource(CoreRes.string.all)) },
            )
        }
        items(
            count = categories.size,
            key = { index -> "wallpaper_category_${categories[index].id}" },
            contentType = { "wallpaper_category" },
        ) { index ->
            val category = categories[index]
            GlassFilterChip(
                selected = selectedCategoryId == category.id,
                onClick = { onCategoryChange(category.id) },
                label = { Text(category.name, maxLines = 1) },
            )
        }
    }
}

@Composable
private fun BingWallpaperCard(
    wallpaper: BingWallpaper,
    orientation: BingWallpaperOrientation,
    onPortraitVariantFailed: () -> Unit,
    onClick: () -> Unit,
) {
    var useFallback by remember(wallpaper.id, orientation) { mutableStateOf(false) }
    val imageUrl = if (useFallback) {
        wallpaper.fallbackUrl()
    } else {
        wallpaper.thumbnailUrl(orientation)
    }
    val aspectRatio = if (
        !useFallback &&
        orientation == BingWallpaperOrientation.PORTRAIT &&
        wallpaper.hasPortraitImage
    ) {
        PORTRAIT_ASPECT_RATIO
    } else {
        LANDSCAPE_ASPECT_RATIO
    }

    GlassSurface(
        onClick = onClick,
        shape = WallpaperCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        style = GlassStyle.Thin,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Picture(
                model = imageUrl,
                contentDescription = wallpaper.title.ifBlank { null },
                contentScale = ContentScale.Crop,
                shape = WallpaperImageShape,
                shimmerEnabled = true,
                crossfadeEnabled = true,
                showTransparencyChecker = false,
                onError = {
                    if (!useFallback) {
                        useFallback = true
                        if (
                            orientation == BingWallpaperOrientation.PORTRAIT &&
                            wallpaper.hasPortraitImage
                        ) {
                            onPortraitVariantFailed()
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (wallpaper.title.isNotBlank()) {
                    Text(
                        text = wallpaper.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (wallpaper.formattedDate.isNotBlank()) {
                        Text(
                            text = wallpaper.formattedDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    ImageSourceTag(imageUrl)
                }
            }
        }
    }
}
