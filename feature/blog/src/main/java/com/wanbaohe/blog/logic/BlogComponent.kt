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

package com.wanbaohe.blog.logic

import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.slot.ChildSlot
import com.arkivanov.decompose.router.slot.SlotNavigation
import com.arkivanov.decompose.router.slot.activate
import com.arkivanov.decompose.router.slot.childSlot
import com.arkivanov.decompose.router.slot.dismiss
import com.arkivanov.decompose.value.Value
import com.shifenmiao.common.blog.BlogRepository
import com.shifenmiao.common.components.comments.COMMENT_UID_BLOG
import com.shifenmiao.common.components.comments.CommentsComponent
import com.shifenmiao.common.logic.CommonComponent
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.model.ScreenParams
import com.shifenmiao.model.blog.BlogDetailState
import com.shifenmiao.model.blog.BlogItem
import com.shifenmiao.network.api.ApiService
import com.shifenmiao.network.api.RemoteId
import com.wanbaohe.blog.repository.FeedbackRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.settings.domain.SettingsManager

class BlogComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val screenParams: ScreenParams?,
    settingsManager: SettingsManager,
    dispatchersHolder: DispatchersHolder,
    appDatabase: AppDatabase,
    apiService: ApiService,
    fileController: FileController,
    private val blogRepository: BlogRepository,
    private val commentsComponentFactory: CommentsComponent.Factory,
) : CommonComponent(
    settingsManager,
    dispatchersHolder,
    componentContext,
    appDatabase,
    apiService,
    fileController
) {

    private val feedbackRepository: FeedbackRepository = FeedbackRepository(
        apiService
    )

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isDetailRefreshing = MutableStateFlow(false)
    val isDetailRefreshing: StateFlow<Boolean> = _isDetailRefreshing.asStateFlow()

    private val _blogDetailState = MutableStateFlow<BlogDetailState>(BlogDetailState.Loading)
    val blogDetailState: StateFlow<BlogDetailState> = _blogDetailState

    // Cached paging data flow
    private val blogPagingFlow: Flow<PagingData<BlogItem>> by lazy {
        feedbackRepository.getBlogPager().flow.cachedIn(componentScope)
    }

    // Get the blog paging data flow
    fun getBlogFlow(): Flow<PagingData<BlogItem>> = blogPagingFlow

    init {
        // Initialize the blog detail state if an ID is provided
        loadData()
    }

    fun refreshBlogs() {
        componentScope.launch {
            _isRefreshing.value = true
            try {
                // Force refresh by invalidating the paging source
                feedbackRepository.invalidatePagingSource()
                // Short delay to ensure UI shows refresh indicator
                delay(500)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun screenRemoteId(): RemoteId? = RemoteId.of(
        documentId = screenParams?.documentId,
        remoteId = screenParams?.id,
    )

    fun loadData() {
        screenRemoteId()?.let(::fetchBlogDetail)
    }

    fun onRetry() {
        loadData()
    }

    private fun fetchBlogDetail(remoteId: RemoteId, forceRefresh: Boolean = false) {
        componentScope.launch(ioDispatcher) {
            try {
                if (!forceRefresh) _blogDetailState.value = BlogDetailState.Loading
                val blogDetail = feedbackRepository.getBlogDetail(remoteId, screenParams?.blogType, forceRefresh)
                // 下拉刷新失败时保留已展示内容, 避免正文/标题/评论数闪空
                if (blogDetail == null && forceRefresh) return@launch
                _blogDetailState.value = if (blogDetail != null) {
                    BlogDetailState.Success(blogDetail)
                } else {
                    BlogDetailState.Empty
                }
            } catch (e: Exception) {
                if (!forceRefresh) _blogDetailState.value = BlogDetailState.Error(e.message)
            } finally {
                _isDetailRefreshing.value = false
            }
        }
    }

    fun refreshBlogDetail() {
        val blog = (_blogDetailState.value as? BlogDetailState.Success)?.blog ?: return
        val remoteId = RemoteId.of(blog.documentId, blog.id) ?: screenRemoteId() ?: return
        _isDetailRefreshing.value = true
        fetchBlogDetail(remoteId, forceRefresh = true)
    }

    // ── 评论底部弹窗 (Decompose childSlot) ────────────────────────────────

    private val commentsNavigation = SlotNavigation<CommentsConfig>()

    val commentsSlot: Value<ChildSlot<CommentsConfig, CommentsChild>> = childSlot(
        source = commentsNavigation,
        serializer = CommentsConfig.serializer(),
        initialConfiguration = { null },
        handleBackButton = false,
        childFactory = { config, context ->
            CommentsChild(
                commentsComponentFactory(
                    componentContext = context,
                    documentId = config.documentId,
                    itemTitle = config.itemTitle,
                    uid = COMMENT_UID_BLOG,
                    focusCommentId = 0,
                    onClose = commentsNavigation::dismiss,
                    onCommentCountChanged = { delta -> adjustCommentCount(config.documentId, delta) },
                )
            )
        }
    )

    fun showComments(documentId: String, itemTitle: String) {
        if (documentId.isBlank()) return
        commentsNavigation.activate(
            CommentsConfig(
                documentId = documentId,
                itemTitle = itemTitle,
                activationId = System.nanoTime(),
            )
        )
    }

    fun dismissComments(component: CommentsComponent? = null) {
        if (component != null && commentsSlot.value.child?.instance?.component !== component) {
            return
        }
        commentsNavigation.dismiss()
    }

    private fun adjustCommentCount(documentId: String, delta: Int) {
        (_blogDetailState.value as? BlogDetailState.Success)?.let { state ->
            if (state.blog.documentId == documentId) {
                val nextCount = ((state.blog.commentCount ?: 0) + delta).coerceAtLeast(0)
                _blogDetailState.value = state.copy(blog = state.blog.copy(commentCount = nextCount))
            }
        }
        componentScope.launch(ioDispatcher) {
            blogRepository.adjustCommentCount(documentId, delta)
        }
    }

    @Serializable
    data class CommentsConfig(
        val documentId: String,
        val itemTitle: String,
        val activationId: Long = 0,
    )

    data class CommentsChild(val component: CommentsComponent)

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            screenParams: ScreenParams?
        ): BlogComponent
    }
}