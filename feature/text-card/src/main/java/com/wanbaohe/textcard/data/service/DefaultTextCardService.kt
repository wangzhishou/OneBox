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

package com.wanbaohe.textcard.data.service

import android.content.Context
import com.shifenmiao.interfaces.logging.ImageSaveLogger
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.logger.makeLog
import com.wanbaohe.core.ui.utils.helper.SaveSuccessNotifier
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.interfaces.textcard.TextCardExportedFile
import com.wanbaohe.interfaces.textcard.TextCardGenerateRequest
import com.wanbaohe.interfaces.textcard.TextCardGenerateResult
import com.wanbaohe.interfaces.textcard.TextCardProjectInfo
import com.wanbaohe.interfaces.textcard.TextCardService
import com.wanbaohe.interfaces.textcard.TextCardStationeryInfo
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.TextCardExportResult
import com.wanbaohe.textcard.domain.TextCardExportService
import com.wanbaohe.textcard.domain.TextCardPaperRepository
import com.wanbaohe.textcard.domain.TextCardProjectStore
import com.wanbaohe.textcard.domain.model.CanvasSpec
import com.wanbaohe.textcard.domain.model.StationeryPaper
import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.model.TextCardExportFormat
import com.wanbaohe.textcard.domain.model.TextCardOutputMode
import com.wanbaohe.textcard.domain.model.TextCardRole
import com.wanbaohe.textcard.domain.model.withAnnotations
import com.wanbaohe.textcard.domain.render.TextCardLayoutEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 图文卡片无 UI 依赖核心业务服务实现，供编辑器 UI 与 AI Agent 工具层共享。
 */
@Singleton
internal class DefaultTextCardService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchersHolder: DispatchersHolder,
    private val paperRepository: TextCardPaperRepository,
    private val projectStore: TextCardProjectStore,
    private val layoutEngine: TextCardLayoutEngine,
    private val exportService: TextCardExportService,
    private val imageSaveLogger: ImageSaveLogger,
) : TextCardService {

    override suspend fun listStationery(refresh: Boolean): List<TextCardStationeryInfo> {
        val papers = if (refresh) {
            paperRepository.refreshPapers()
        } else {
            paperRepository.loadCachedPapers().ifEmpty { paperRepository.refreshPapers() }
        }
        return papers.map { it.toInfo() }
    }

    override fun observeProjects(): Flow<List<TextCardProjectInfo>> =
        projectStore.projects.map { list ->
            list.map {
                TextCardProjectInfo(
                    id = it.id,
                    name = it.name,
                    updatedAt = it.updatedAt,
                    pageCount = it.pageCount,
                )
            }
        }

    override suspend fun deleteProject(id: String) {
        projectStore.delete(id)
    }

    override suspend fun generateAndExport(
        request: TextCardGenerateRequest,
        actorType: String,
    ): TextCardGenerateResult {
        require(
            request.body.isNotBlank() || request.title.isNotBlank()
        ) { "Text card content must not be blank" }

        val selectedPaper = resolveStationery(request.stationeryId)
        val document = buildDocument(request, selectedPaper)
        val layout = withContext(dispatchersHolder.defaultDispatcher) {
            layoutEngine.layout(document).withAnnotations(document)
        }
        val result = exportService.export(document, layout, pageIndices = null)
        if (result.saved.isEmpty() && result.failedPages.isNotEmpty() && !result.errorMessage.isNullOrBlank()) {
            throw IOException(result.errorMessage)
        }
        if (result.saved.isNotEmpty()) {
            recordSaveLog(result, actorType)
        }
        return TextCardGenerateResult(
            savedFiles = result.saved.map {
                TextCardExportedFile(
                    page = it.page,
                    uri = it.uri,
                    fileName = it.fileName,
                    savingPath = it.savingPath,
                )
            },
            failedPages = result.failedPages,
            usedStationeryTitle = selectedPaper?.title,
        )
    }

    internal suspend fun recordExportLog(
        result: TextCardExportResult,
        actorType: String = "USER",
    ) {
        recordSaveLog(result, actorType)
    }

    internal fun formatSaveOutcomeMessage(result: TextCardExportResult): String {
        val first = result.saved.first()
        return if (result.saved.size == 1) {
            SaveSuccessNotifier.successMessage(
                fileName = first.fileName,
                savingPath = first.savingPath,
            )
        } else {
            context.getString(R.string.textcard_export_pages_success, result.saved.size)
        }
    }

    private suspend fun resolveStationery(stationeryId: String?): StationeryPaper? {
        if (stationeryId.isNullOrBlank()) return null
        val cached = paperRepository.loadCachedPapers()
        return cached.firstOrNull {
            it.documentId.equals(stationeryId, ignoreCase = true) ||
                it.title.equals(stationeryId, ignoreCase = true)
        } ?: paperRepository.refreshPapers().firstOrNull {
            it.documentId.equals(stationeryId, ignoreCase = true) ||
                it.title.equals(stationeryId, ignoreCase = true)
        }
    }

    private suspend fun buildDocument(
        request: TextCardGenerateRequest,
        stationery: StationeryPaper?,
    ): TextCardDocument {
        var doc = TextCardDocument(
            showPageNumber = request.showPageNumber,
            contentMode = if (request.isMarkdown) {
                com.wanbaohe.textcard.domain.model.TextCardContentMode.Markdown
            } else {
                com.wanbaohe.textcard.domain.model.TextCardContentMode.PlainText
            },
            outputMode = if (request.longImage) {
                TextCardOutputMode.LongImage
            } else {
                TextCardOutputMode.Pages
            },
            exportFormat = when (request.exportFormat.lowercase()) {
                "jpg", "jpeg" -> TextCardExportFormat.Jpg
                "webp" -> TextCardExportFormat.Webp
                else -> TextCardExportFormat.Png
            },
            exportQuality = request.exportQuality.coerceIn(10, 100),
        )
        doc = doc
            .updateBlock(TextCardRole.Title) { it.copy(content = request.title.trim()) }
            .updateBlock(TextCardRole.Body) { it.copy(content = request.body.trim()) }
            .updateBlock(TextCardRole.Author) { it.copy(content = request.author.trim()) }
            .updateBlock(TextCardRole.Source) { it.copy(content = request.source.trim()) }

        if (stationery != null) {
            val localPath = paperRepository.ensureOriginal(stationery.toBackground())
                ?: throw IOException("Could not download stationery: ${stationery.title}")
            val textColor = stationery.defaultTextColor
            doc = doc.copy(
                canvas = CanvasSpec.Stationery(
                    paperId = stationery.documentId,
                    stationeryWidth = stationery.width,
                    stationeryHeight = stationery.height,
                ),
                background = stationery.toBackground(localPath = localPath),
                title = doc.title.copy(color = textColor),
                body = doc.body.copy(color = textColor),
                author = doc.author.copy(color = textColor),
                source = doc.source.copy(color = textColor),
            )
        }
        return doc
    }

    private suspend fun recordSaveLog(
        result: TextCardExportResult,
        actorType: String,
    ) {
        val first = result.saved.firstOrNull() ?: return
        val message = formatSaveOutcomeMessage(result)
        val description = if (result.saved.size == 1) {
            SaveSuccessNotifier.linkifiedMessage(
                message = message,
                fileName = first.fileName,
                linkableFileUri = first.uri,
                savingPath = first.savingPath,
            )
        } else {
            message
        }
        runCatching {
            imageSaveLogger.recordImageSave(
                screenId = Screen.TextCard().id.toString(),
                screenName = context.getString(com.shifenmiao.core.R.string.text_card),
                description = if (actorType != "USER") "[$actorType] $description" else description,
                fileUri = first.uri,
                fileName = first.fileName,
                savePath = first.savingPath,
            )
        }.onFailure { it.makeLog("TextCardSaveLog") }
    }

    private fun StationeryPaper.toInfo() = TextCardStationeryInfo(
        documentId = documentId,
        title = title,
        category = category,
        categoryLabel = categoryLabel,
        width = width,
        height = height,
        isDark = isDark,
        longImageMode = longImageMode.name,
    )
}
