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
import com.t8rin.logger.makeLog
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.TextCardPaperRepository
import com.wanbaohe.textcard.domain.model.BackgroundSpec
import com.wanbaohe.textcard.domain.model.CanvasSpec
import com.wanbaohe.textcard.domain.model.StationeryPaper
import com.wanbaohe.textcard.domain.model.TextCardDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * 运营信纸协调器：负责清单加载、刷新、按需单飞下载、默认信纸选纸及配色联动。
 */
internal class TextCardStationeryCoordinator(
    private val scope: CoroutineScope,
    private val paperRepository: TextCardPaperRepository,
    private val document: () -> TextCardDocument,
    private val prepareSwitch: () -> Unit,
    private val mutateDocument: (recordHistory: Boolean, (TextCardDocument) -> TextCardDocument) -> Unit,
) {

    private val _stationeryPapers = mutableStateOf<List<StationeryPaper>>(emptyList())
    val stationeryPapers: List<StationeryPaper> by _stationeryPapers

    private val _downloadingStationeryIds = mutableStateOf<Set<String>>(emptySet())
    val downloadingStationeryIds: Set<String> by _downloadingStationeryIds

    private val _stationeryRefreshing = mutableStateOf(false)
    val stationeryRefreshing: Boolean by _stationeryRefreshing

    private var papersJob: Job? = null
    private var backgroundExplicitlySelected = false

    fun resetExplicitSelection() {
        backgroundExplicitlySelected = false
    }

    fun markExplicitlySelected() {
        backgroundExplicitlySelected = true
    }

    fun selectStationery(paper: StationeryPaper, notifyOnFailure: Boolean = true) {
        prepareSwitch()
        backgroundExplicitlySelected = true
        val stationery = paper.toBackground()
        mutateDocument(true) { current ->
            val applyDefaultColor = !current.userCustomizedTextColor
            current.copy(
                canvas = CanvasSpec.Stationery(
                    paperId = paper.documentId,
                    stationeryWidth = paper.width,
                    stationeryHeight = paper.height,
                ),
                background = stationery,
                title = if (applyDefaultColor) {
                    current.title.copy(color = paper.defaultTextColor)
                } else current.title,
                body = if (applyDefaultColor) {
                    current.body.copy(color = paper.defaultTextColor)
                } else current.body,
                author = if (applyDefaultColor) {
                    current.author.copy(color = paper.defaultTextColor)
                } else current.author,
                source = if (applyDefaultColor) {
                    current.source.copy(color = paper.defaultTextColor)
                } else current.source,
            )
        }
        if (paper.documentId in downloadingStationeryIds) return
        _downloadingStationeryIds.update { it + paper.documentId }
        scope.launch {
            val path = runCatching { paperRepository.ensureOriginal(stationery) }
                .onFailure { it.makeLog("TextCardStationeryDownload") }
                .getOrNull()
            if (path != null) {
                updateStationeryPath(paper.documentId, path)
            } else if (notifyOnFailure) {
                AppToastHost.showToast(R.string.textcard_stationery_download_failed)
            }
            _downloadingStationeryIds.update { it - paper.documentId }
        }
    }

    fun loadStationeryPapers() {
        if (papersJob?.isActive == true || _stationeryPapers.value.isNotEmpty()) return
        papersJob = scope.launch {
            val cached = runCatching { paperRepository.loadCachedPapers() }
                .onFailure { it.makeLog("TextCardStationeryCache") }
                .getOrDefault(emptyList())
            if (cached.isNotEmpty()) {
                _stationeryPapers.value = cached
                selectDefaultStationery()
            }
            refreshStationeryPapersInternal()
        }
    }

    fun refreshStationeryPapers() {
        if (papersJob?.isActive == true) return
        papersJob = scope.launch { refreshStationeryPapersInternal(userInitiated = true) }
    }

    fun ensureCurrentStationeryOriginal() {
        val stationery = document().background as? BackgroundSpec.Stationery ?: return
        scope.launch {
            val path = runCatching { paperRepository.ensureOriginal(stationery) }.getOrNull()
            if (path != null) updateStationeryPath(stationery.paperId, path)
        }
    }

    suspend fun requireDownloadedStationery(snapshot: TextCardDocument): TextCardDocument {
        val stationery = snapshot.background as? BackgroundSpec.Stationery ?: return snapshot
        val path = paperRepository.ensureOriginal(stationery)
            ?: throw IOException("Could not download stationery")
        return snapshot.copy(background = stationery.copy(localPath = path))
    }

    private suspend fun refreshStationeryPapersInternal(userInitiated: Boolean = false) {
        _stationeryRefreshing.value = true
        val refreshed = runCatching { paperRepository.refreshPapers() }
            .onFailure {
                it.makeLog("TextCardStationeryRefresh")
                if (userInitiated) AppToastHost.showFailureToast(it)
            }
            .getOrDefault(_stationeryPapers.value)
        _stationeryPapers.value = refreshed
        selectDefaultStationery()
        _stationeryRefreshing.value = false
    }

    private fun selectDefaultStationery() {
        if (backgroundExplicitlySelected || document().background is BackgroundSpec.Stationery) return
        stationeryPapers.firstOrNull()?.let { selectStationery(it, notifyOnFailure = false) }
    }

    private fun updateStationeryPath(paperId: String, path: String) {
        val current = document().background as? BackgroundSpec.Stationery ?: return
        if (current.paperId != paperId || current.localPath == path) return
        mutateDocument(false) {
            it.copy(background = current.copy(localPath = path))
        }
    }
}
