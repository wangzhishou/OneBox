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

package com.shifenmiao.online.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.shifenmiao.base.components.ErrorBox
import com.shifenmiao.common.components.LoadingNextPageItem
import com.shifenmiao.common.components.PageLoader
import com.shifenmiao.core.R
import com.shifenmiao.model.ScreenParams
import com.shifenmiao.model.blog.BlogItem
import com.shifenmiao.online.component.PlaygroundComponent
import com.shifenmiao.online.ui.catalogItems
import com.shifenmiao.online.ui.itemGridContentPadding
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.card.PlaceholderCard
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassPullToRefreshBox
import com.wanbaohe.online.ui.PlaygroundCard
import com.wanbaohe.online.ui.PlaygroundFooter

@Composable
fun PlaygroundScreen(
    playgroundComponent: PlaygroundComponent,
    onCommentClick: (BlogItem) -> Unit,
) {
    val isRefreshing by playgroundComponent.isRefreshing.collectAsState()
    val refreshError by playgroundComponent.refreshError.collectAsState()
    val pagingItems = playgroundComponent.getBlogFlow().collectAsLazyPagingItems()
    val onNavigator = LocalOnNavigate.current
    val listStyle = LocalSettingsState.current.itemListStyle
    val gridState: LazyStaggeredGridState = rememberLazyStaggeredGridState()

    LaunchedEffect(Unit) {
        playgroundComponent.refreshIfNeeded()
    }

    val createFeedbackScreen = rememberCreateFeedbackScreen()

    GlassPullToRefreshBox(
        modifier = Modifier.fillMaxSize(),
        isRefreshing = isRefreshing,
        onRefresh = { playgroundComponent.refresh() },
    ) {
        when {
            pagingItems.itemCount == 0 && isRefreshing -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    PageLoader(modifier = Modifier.fillMaxWidth())
                }
            }

            pagingItems.itemCount == 0 && refreshError != null -> {
                ErrorBox(
                    errorMessage = stringResource(R.string.ai_refresh_failed),
                    onGoBack = { playgroundComponent.consumeRefreshError() },
                    onRetry = { playgroundComponent.refresh() }
                )
            }

            pagingItems.itemCount == 0 -> {
                EmptyPlaceholder(
                    onCreate = { onNavigator(createFeedbackScreen) }
                )
            }

            else -> {
                PlaygroundGrid(
                    pagingItems = pagingItems,
                    listStyle = listStyle,
                    gridState = gridState,
                    onBlogClick = { blog ->
                        onNavigator(
                            Screen.BlogDetail(
                                ScreenParams(
                                    id = blog.id,
                                    title = blog.title,
                                    blogType = PlaygroundComponent.BLOG_TYPE_PLAYGROUND,
                                    documentId = blog.documentId,
                                )
                            )
                        )
                    },
                    onCreateFeedback = { onNavigator(createFeedbackScreen) },
                    onCommentClick = onCommentClick,
                )
            }
        }
    }
}

@Composable
private fun rememberCreateFeedbackScreen(): Screen = Screen.CreateFeedback(
    blogType = PlaygroundComponent.BLOG_TYPE_PLAYGROUND
)

@Composable
private fun EmptyPlaceholder(
    onCreate: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(AppTheme.dimens.pageHorizontal),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 240.dp, max = 320.dp)
                .heightIn(min = 240.dp),
            contentAlignment = Alignment.Center
        ) {
            PlaceholderCard(
                onClick = onCreate,
                title = stringResource(R.string.playground_empty_title),
                description = stringResource(R.string.playground_empty_description),
            )
        }
    }
}

@Composable
private fun PlaygroundGrid(
    pagingItems: LazyPagingItems<BlogItem>,
    listStyle: ItemListStyle,
    gridState: LazyStaggeredGridState,
    onBlogClick: (BlogItem) -> Unit,
    onCreateFeedback: () -> Unit,
    onCommentClick: (BlogItem) -> Unit,
) {
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    // 瀑布流优先双列，窄窗或大字时按标题可用宽度减列。
    val columns = when (listStyle) {
        ItemListStyle.Capsule -> StaggeredGridCells.Fixed(1)
        ItemListStyle.Grid -> StaggeredGridCells.Adaptive(156.dp * scale)
        ItemListStyle.Columns -> StaggeredGridCells.Adaptive(336.dp * scale)
    }
    val gap = if (listStyle == ItemListStyle.Capsule) 8.dp else AppTheme.dimens.contentGap
    LazyVerticalStaggeredGrid(
        state = gridState,
        cacheWindow = cacheWindow,
        modifier = Modifier.fillMaxSize(),
        columns = columns,
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalItemSpacing = gap,
        contentPadding = itemGridContentPadding(),
    ) {
        catalogItems(
            count = pagingItems.itemCount,
            style = listStyle,
            itemKey = { index ->
                pagingItems.peek(index)?.id?.let { "playground_blog_$it" }
                    ?: "playground_placeholder_$index"
            },
        ) { index ->
            val blog = pagingItems[index] ?: return@catalogItems
            PlaygroundCard(
                blog = blog,
                listStyle = listStyle,
                index = index,
                onClick = { onBlogClick(blog) },
                onCommentClick = blog.documentId?.takeIf { it.isNotBlank() }?.let {
                    { onCommentClick(blog) }
                },
                modifier = if (listStyle == ItemListStyle.Capsule) Modifier else Modifier.animateItem(),
            )
        }

        if (pagingItems.loadState.append is LoadState.Loading) {
            item(
                key = "playground_append_loading",
                contentType = "playground_append_loading",
                span = StaggeredGridItemSpan.FullLine,
            ) {
                LoadingNextPageItem(modifier = Modifier)
            }
        }

        item(
            key = "playground_footer_placeholder",
            contentType = "playground_footer",
            span = StaggeredGridItemSpan.FullLine,
        ) {
            PlaygroundFooter(detailed = listStyle == ItemListStyle.Columns, onClick = onCreateFeedback)
        }
    }
}
