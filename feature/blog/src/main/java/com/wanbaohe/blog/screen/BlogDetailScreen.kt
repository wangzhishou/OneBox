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
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.blog.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import com.shifenmiao.base.pullrefresh.PullToRefreshLayout
import com.shifenmiao.base.pullrefresh.rememberPullToRefreshStateOnTime
import com.shifenmiao.base.utils.DateUtils.convertElapsedTimeIntoText
import com.shifenmiao.common.components.blog.BlogHeader
import com.shifenmiao.common.components.comments.CommentsHost
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.markdown.rememberOneBoxMarkdownContentState
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.model.blog.BLOG_TYPE_PLAYGROUND
import com.shifenmiao.model.blog.BlogDetailState
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChatBubble
import com.wanbaohe.blog.logic.BlogComponent
import com.wanbaohe.blog.ui.BlogContent
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBarType
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import kotlinx.coroutines.launch

@Composable
fun BlogDetailScreen(
    appComponent: AppComponent,
    blogComponent: BlogComponent
) {
    val blogDetailState by blogComponent.blogDetailState.collectAsState()
    val isDetailRefreshing by blogComponent.isDetailRefreshing.collectAsState()
    val currentTitle = remember(blogDetailState) {
        mutableStateOf(
            (blogDetailState as? BlogDetailState.Success)?.blog?.title ?: ""
        )
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val markdownState = rememberOneBoxMarkdownContentState()
    val coroutineScope = rememberCoroutineScope()

    val loadedBlog = (blogDetailState as? BlogDetailState.Success)?.blog
    val commentDocumentId = loadedBlog?.documentId?.takeIf { it.isNotBlank() }
        ?: blogComponent.screenParams?.documentId?.takeIf { it.isNotBlank() }
    val isPlayground = (loadedBlog?.type ?: blogComponent.screenParams?.blogType) == BLOG_TYPE_PLAYGROUND
    val onCommentClick: (() -> Unit)? = if (isPlayground && commentDocumentId != null) {
        {
            blogComponent.showComments(
                documentId = commentDocumentId,
                itemTitle = loadedBlog?.title ?: blogComponent.screenParams?.title.orEmpty(),
            )
        }
    } else {
        null
    }
    val commentAction: (@Composable RowScope.() -> Unit)? = if (onCommentClick != null) {
        {
            GlassIconButton(onClick = onCommentClick, showBackground = false) {
                Icon(
                    imageVector = Icons.Outlined.LineChatBubble,
                    contentDescription = stringResource(CoreR.string.comments_title),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    } else {
        null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BaseScreen(
            title = {
                BlogHeader(title = currentTitle.value, isFixed = false)
            },
            onGoBack = appComponent.onGoBack,
            actions = commentAction,
            type = EnhancedTopAppBarType.Medium,
            supportGlassEffect = true,
            scrollBehavior = scrollBehavior,
            onTitleClick = {
                coroutineScope.launch { markdownState.scrollToContentStart() }
            },
            showNavigationBarsPadding = true
        ) {
            val pullRefreshLayoutState = rememberPullToRefreshStateOnTime(
                onTimeUpdated = { timeElapsed ->
                    convertElapsedTimeIntoText(timeElapsed)
                }
            )
            PullToRefreshLayout(
                modifier = Modifier.fillMaxSize(),
                pullRefreshLayoutState = pullRefreshLayoutState,
                onRefresh = { blogComponent.refreshBlogDetail() },
                isRefreshing = isDetailRefreshing
            ) {
                BlogContent(
                    blogComponent = blogComponent,
                    appComponent = appComponent,
                    onGoBack = { appComponent.onGoBack },
                    modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                    markdownState = markdownState,
                    onCommentClick = onCommentClick,
                )
            }
        }

        val commentsSlot by blogComponent.commentsSlot.subscribeAsState()
        commentsSlot.child?.instance?.let { child ->
            CommentsHost(
                component = child.component,
                onDismissed = { blogComponent.dismissComments(child.component) },
            )
        }
    }
}
