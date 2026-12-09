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
 */

package com.wanbaohe.textcard.presentation.screenLogic

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.t8rin.logger.makeLog
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.model.TextCardOutputMode
import com.wanbaohe.textcard.domain.model.TextCardRenderState
import com.wanbaohe.textcard.domain.model.TextCardSourceAnchor
import com.wanbaohe.textcard.domain.model.TextCardSourceSelection
import com.wanbaohe.textcard.domain.model.normalizedAnchor
import com.wanbaohe.textcard.domain.model.pageFor
import com.wanbaohe.textcard.domain.model.withAnnotations
import com.wanbaohe.textcard.domain.render.TextCardLayout
import com.wanbaohe.textcard.domain.render.TextCardLayoutEngine
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 排版与分页协调器：管理防抖重排、当前页码、选区锚点同步及长图高度状态。
 */
internal class TextCardLayoutCoordinator(
    private val scope: CoroutineScope,
    private val defaultDispatcher: CoroutineContext,
    private val layoutEngine: TextCardLayoutEngine,
    private val document: () -> TextCardDocument,
    private val documentRevision: () -> Long,
    private val isCanvasTextEditing: () -> Boolean,
    private val pageSelection: () -> TextCardSourceSelection?,
    private val clearPageSelection: () -> Unit,
    private val onBeforePageChange: () -> Unit,
) {

    private val _layout = mutableStateOf<TextCardLayout?>(null)
    val layout: TextCardLayout? by _layout

    private val _layoutError = mutableStateOf<String?>(null)
    val layoutError: String? by _layoutError

    private val _isLayoutComputing = mutableStateOf(false)
    val isLayoutComputing: Boolean by _isLayoutComputing

    private val _pageCountChange = mutableStateOf<Pair<Int, Int>?>(null)
    val pageCountChange: Pair<Int, Int>? by _pageCountChange

    private val _currentPage = mutableStateOf(0)
    val currentPage: Int by _currentPage

    var currentAnchor: TextCardSourceAnchor = TextCardSourceAnchor()
    var completedLayoutRevision: Long by mutableStateOf(-1L)
        private set

    val isLayoutCurrent: Boolean
        get() = completedLayoutRevision == documentRevision() && !isCanvasTextEditing()

    val longImageRequiredHeight: Int?
        get() = layout?.longImageRequiredHeight

    private var layoutJob: Job? = null

    fun reset() {
        layoutJob?.cancel()
        _layout.value = null
        _layoutError.value = null
        completedLayoutRevision = -1L
        _pageCountChange.value = null
        _currentPage.value = 0
        currentAnchor = TextCardSourceAnchor()
    }

    fun cancelPending() {
        layoutJob?.cancel()
    }

    fun setCurrentPageDirect(pageIndex: Int) {
        _currentPage.value = pageIndex.coerceAtLeast(0)
    }

    fun setCurrentPage(index: Int, preservePageSelection: Boolean = false) {
        val currentLayout = layout ?: return
        val count = currentLayout.pages.size
        val target = index.coerceIn(0, (count - 1).coerceAtLeast(0))
        if (target != _currentPage.value) {
            val hadCanvasSession = isCanvasTextEditing()
            onBeforePageChange()
            if (!preservePageSelection) {
                clearPageSelection()
                currentLayout.pages.getOrNull(target)?.segments?.firstOrNull()?.let { segment ->
                    currentAnchor = TextCardSourceAnchor(
                        role = segment.role,
                        offset = segment.sourceStart,
                    )
                }
            } else {
                pageSelection()?.let { selection ->
                    currentAnchor = TextCardSourceAnchor(selection.role, selection.start)
                }
            }
            _currentPage.value = target
            if (hadCanvasSession) recomputeLayout(immediate = true)
        }
    }

    fun previewState(): TextCardRenderState? {
        val currentLayout = layout ?: return null
        return if (document().outputMode == TextCardOutputMode.LongImage) {
            currentLayout.longImage ?: currentLayout.pages.getOrNull(currentPage)
        } else {
            currentLayout.pages.getOrNull(currentPage) ?: currentLayout.pages.firstOrNull()
        }
    }

    fun recomputeLayout(immediate: Boolean = false) {
        layoutJob?.cancel()
        if (isCanvasTextEditing()) return
        val snapshot = document()
        val revision = documentRevision()
        val previousPageCount = layout?.pages?.size
        layoutJob = scope.launch {
            if (!immediate) delay(120)
            _layoutError.value = null
            _isLayoutComputing.value = true
            val result = try {
                Result.success(withContext(defaultDispatcher) { layoutEngine.layout(snapshot) })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Result.failure(error)
            }
            if (revision == documentRevision() && !isCanvasTextEditing()) {
                result.onSuccess { newLayout ->
                    val annotatedLayout = newLayout.withAnnotations(snapshot)
                    _layout.value = annotatedLayout
                    completedLayoutRevision = revision
                    currentAnchor = document().normalizedAnchor(currentAnchor)
                    _currentPage.value = annotatedLayout.pageFor(currentAnchor)
                    _pageCountChange.value = previousPageCount
                        ?.takeIf { it != annotatedLayout.pages.size }
                        ?.let { it to annotatedLayout.pages.size }
                    syncPageSelectionAfterLayout(annotatedLayout)
                }.onFailure { error ->
                    _layout.value = null
                    completedLayoutRevision = -1L
                    _layoutError.value = error.message
                    error.makeLog("TextCardLayout")
                    AppToastHost.showFailureToast(error)
                }
                _isLayoutComputing.value = false
            }
        }
    }

    private fun syncPageSelectionAfterLayout(newLayout: TextCardLayout) {
        if (isCanvasTextEditing()) return
        val selection = pageSelection() ?: return
        val index = newLayout.pages.indexOfFirst { state ->
            state.segments.any { segment ->
                segment.role == selection.role &&
                    segment.sourceStart < selection.end &&
                    segment.sourceEnd > selection.start
            }
        }
        if (index >= 0) {
            setCurrentPage(index, preservePageSelection = true)
        } else {
            clearPageSelection()
        }
    }
}
