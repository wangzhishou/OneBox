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

package com.wanbaohe.poem.component

import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.poem.model.Poem
import com.wanbaohe.poem.service.PoemService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PoemSearchComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted("initialQuery") initialQuery: String?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val poemService: PoemService,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(PoemSearchUiState(query = initialQuery.orEmpty()))
    val uiState = _uiState.asStateFlow()

    init {
        poemService.refreshOfflineState()
        componentScope.launch {
            poemService.offlineState.collect { offlineState ->
                _uiState.update { it.copy(offlineState = offlineState) }
            }
        }
        componentScope.launch {
            poemService.fetchDynasties().onSuccess { dynasties ->
                _uiState.update { it.copy(dynasties = dynasties) }
            }
        }
        componentScope.launch {
            poemService.fetchTypes().onSuccess { types ->
                _uiState.update { it.copy(types = types) }
            }
        }
        if (!initialQuery.isNullOrBlank()) {
            search()
        }
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun onDynastySelected(dynasty: String?) {
        _uiState.update { it.copy(selectedDynasty = dynasty) }
        search()
    }

    fun onTypeSelected(type: String?) {
        _uiState.update { it.copy(selectedType = type) }
        search()
    }

    fun onAuthorSelected(author: String?) {
        _uiState.update { it.copy(selectedAuthor = author) }
        search()
    }

    fun startOfflineDownload() = poemService.startOfflineDownload()

    fun cancelOfflineDownload() = poemService.cancelOfflineDownload()

    /**
     * 搜索:本地离线库就绪时走本地 SQL 检索(支持 1–2 字短词、全部筛选项组合与纯筛选浏览);
     * 在线模式下关键词 ≥3 字符走 search API,短关键词(如两字诗人)改用 random 带筛选多次取样并本地过滤。
     */
    fun search() {
        val state = uiState.value
        if (state.isSearching) return
        val keyword = state.query.trim()
        val effectiveQuery = keyword.ifBlank { state.selectedAuthor.orEmpty() }
        componentScope.launch {
            val offlineReady = poemService.isOfflineLibraryReady()
            val hasFilter = listOf(state.selectedDynasty, state.selectedType, state.selectedAuthor)
                .any { !it.isNullOrBlank() }
            if (effectiveQuery.isEmpty() && !(offlineReady && hasFilter)) return@launch

            _uiState.update { it.copy(isSearching = true, error = null) }
            val result = when {
                offlineReady -> poemService.searchPoems(
                    query = keyword,
                    dynasty = state.selectedDynasty,
                    type = state.selectedType,
                    author = state.selectedAuthor,
                    limit = LOCAL_SEARCH_LIMIT,
                )

                effectiveQuery.length >= MIN_QUERY_LENGTH -> poemService.searchPoems(effectiveQuery)

                else -> poemService.fetchRandomPoems(
                    author = state.selectedAuthor,
                    dynasty = state.selectedDynasty,
                    type = state.selectedType,
                    char = keyword.firstOrNull()?.toString(),
                ).map { poems ->
                    if (keyword.isEmpty()) {
                        poems
                    } else {
                        poems.filter { poem ->
                            poem.title.contains(keyword) ||
                                poem.author.contains(keyword) ||
                                poem.content.any { it.contains(keyword) }
                        }
                    }
                }
            }
            result.onSuccess { poems ->
                _uiState.update {
                    it.copy(results = poems, hasSearched = true, isSearching = false)
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(hasSearched = true, isSearching = false, error = e.message)
                }
            }
        }
    }

    /** 点击搜索结果:落库 upsert(进历史)后直接跳转主页详情页 */
    fun openPoem(poem: Poem) {
        componentScope.launch(ioDispatcher) {
            poemService.upsertPoem(poem)
        }
        onNavigate(Screen.Poem(poemId = poem.id))
    }

    /** 结果卡片上的收藏 toggle */
    fun toggleFavorite(poem: Poem) {
        componentScope.launch {
            poemService.toggleFavorite(poem.id)
            val updated = poem.copy(isFavorite = !poem.isFavorite)
            _uiState.update { state ->
                state.copy(
                    results = state.results.map { if (it.id == poem.id) updated else it },
                )
            }
        }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            @Assisted("initialQuery") initialQuery: String?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): PoemSearchComponent
    }

    companion object {
        /** search API 要求关键词至少 3 个字符(仅在线模式) */
        private const val MIN_QUERY_LENGTH = 3
        private const val LOCAL_SEARCH_LIMIT = 100

        /** 诗人筛选固定列表(不调 /api/authors 全量);固定两行横向滚动展示,可放更多 */
        val FIXED_AUTHORS = listOf(
            "李白", "杜甫", "白居易", "苏轼", "辛弃疾",
            "李清照", "王维", "柳宗元", "陶渊明", "王昌龄",
            "李商隐", "杜牧", "陆游", "孟浩然", "刘禹锡",
            "岑参", "李贺", "王勃", "欧阳修", "王安石",
            "范仲淹", "晏殊", "黄庭坚", "秦观", "岳飞",
        )
    }
}
