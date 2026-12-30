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

package com.wanbaohe.productranking.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCart
import com.wanbaohe.core.ui.widget.glass.GlassPullToRefreshBox
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.productranking.domain.model.Product
import com.wanbaohe.productranking.domain.model.ProductRankingTab
import com.wanbaohe.productranking.presentation.screenLogic.ProductTabState

@Composable
internal fun ProductRankingPane(
    tab: ProductRankingTab,
    state: ProductTabState,
    openingProductId: String?,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onProductClick: (Product) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyStaggeredGridState()
    val cacheWindow = remember {
        LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f)
    }
    LaunchedEffect(tab) {
        gridState.scrollToItem(0)
    }
    GlassPullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        when {
            state.isLoading && state.products.isEmpty() -> ProductLoading()
            state.isError && state.products.isEmpty() -> ProductMessage(
                message = stringResource(R.string.product_ranking_load_failed),
                onRetry = onRefresh,
            )
            state.products.isEmpty() -> ProductMessage(
                message = stringResource(R.string.product_ranking_empty),
            )
            else -> {
                val lastVisibleIndex by remember {
                    derivedStateOf {
                        gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    }
                }
                LaunchedEffect(
                    lastVisibleIndex,
                    state.products.size,
                    state.page,
                    state.hasMore,
                    state.isLoadingMore,
                    state.appendError,
                ) {
                    if (state.initialized && state.hasMore && !state.isLoadingMore &&
                        !state.appendError && lastVisibleIndex >= state.products.size - 4
                    ) {
                        onLoadMore()
                    }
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
                    items(
                        items = state.products,
                        key = Product::stableId,
                        contentType = { "product_card" },
                    ) { product ->
                        ProductCard(
                            product = product,
                            showRank = tab == ProductRankingTab.TODAY && state.keyword.isBlank(),
                            isOpening = openingProductId == product.stableId,
                            onClick = { onProductClick(product) },
                        )
                    }
                    item(
                        key = "product_ranking_footer",
                        contentType = "product_ranking_footer",
                        span = StaggeredGridItemSpan.FullLine,
                    ) {
                        ProductRankingFooter(
                            state = state,
                            onLoadMore = onLoadMore,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            modifier = Modifier.size(32.dp),
            strokeWidth = 3.dp,
        )
    }
}

@Composable
private fun ProductMessage(
    message: String,
    onRetry: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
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
                Icon(
                    imageVector = CoreIcons.Outlined.LineShoppingCart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                if (onRetry != null) {
                    OnePrimaryButton(
                        text = stringResource(R.string.button_retry),
                        onClick = onRetry,
                        leadingIcon = CoreIcons.Outlined.Refresh,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductRankingFooter(
    state: ProductTabState,
    onLoadMore: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.isLoadingMore) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp,
            )
        } else if (state.appendError) {
            OnePrimaryButton(
                text = stringResource(R.string.button_retry),
                onClick = onLoadMore,
            )
        }
        Text(
            text = stringResource(R.string.product_ranking_price_notice),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
