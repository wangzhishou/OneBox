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

package com.wanbaohe.blog.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.blog.AuthorInfo
import com.shifenmiao.common.components.blog.BlogTagChips
import com.shifenmiao.common.components.text.defaultTextSelectionMenuItems
import com.shifenmiao.common.handle.LocalUrlNavigator
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.markdown.OneBoxMarkdownContent
import com.shifenmiao.common.markdown.OneBoxMarkdownContentState
import com.shifenmiao.common.markdown.rememberInAppLinkHandler
import com.shifenmiao.common.markdown.rememberOneBoxMarkdownContentState
import com.shifenmiao.core.R
import com.shifenmiao.model.blog.BlogDetailState
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChatBubble
import com.wanbaohe.blog.logic.BlogComponent
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
fun BlogContent(
    blogComponent: BlogComponent,
    appComponent: AppComponent,
    onGoBack: () -> Unit = {},
    modifier: Modifier = Modifier,
    markdownState: OneBoxMarkdownContentState = rememberOneBoxMarkdownContentState(),
    onCommentClick: (() -> Unit)? = null,
) {
    val blogDetailState by blogComponent.blogDetailState.collectAsState()
    val navigator = LocalUrlNavigator.current
    val onLinkClick = rememberInAppLinkHandler()
    val selectionItems = defaultTextSelectionMenuItems(
        appComponent = appComponent,
        onNavigate = { screen -> navigator.navigate(screen) },
    )

    val isLoading = blogDetailState is BlogDetailState.Loading
    val errorMessage = (blogDetailState as? BlogDetailState.Error)?.message
        ?: if (blogDetailState is BlogDetailState.Error) stringResource(R.string.error_message) else null
    val blog = (blogDetailState as? BlogDetailState.Success)?.blog
    val tags = blog?.tags?.filter { it.name.isNotBlank() }.orEmpty()

    OneBoxMarkdownContent(
        message = blog?.content.orEmpty(),
        modifier = modifier.fillMaxSize(),
        isLoading = isLoading,
        errorMessage = errorMessage,
        onRetry = { blogComponent.onRetry() },
        onGoBack = onGoBack,
        onLinkClick = onLinkClick,
        // 中号标题栏自己已经在标题下方留了空，这里不再叠一层上边距。
        // 没有标签时也不传 header，避免空占位再被块间距撑开。
        paddingValues = PaddingValues(start = 16.dp, top = 0.dp, end = 16.dp, bottom = 8.dp),
        state = markdownState,
        selectionItems = selectionItems,
        headerContent = if (tags.isEmpty()) {
            null
        } else {
            { BlogTagChips(tags = tags) }
        },
        footerContent = {
            blog?.author?.let { author ->
                Spacer(modifier = Modifier.height(8.dp))
                AuthorInfo(
                    authorName = author.nickname.orEmpty(),
                    authorAvatar = author.avatar,
                    publishDate = blog.publishedAt
                )
            }
            if (onCommentClick != null) {
                val count = (blog?.commentCount ?: 0).coerceAtLeast(0)
                Spacer(modifier = Modifier.height(16.dp))
                GlassTonalButton(
                    onClick = onCommentClick,
                    shape = OneBoxDesignSystem.pillShape,
                    style = GlassStyle.Regular,
                    borderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineChatBubble,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (count > 0) {
                            pluralStringResource(R.plurals.comments_count_format, count, count)
                        } else {
                            stringResource(R.string.comment)
                        },
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(30.dp))
        },
    )
}
