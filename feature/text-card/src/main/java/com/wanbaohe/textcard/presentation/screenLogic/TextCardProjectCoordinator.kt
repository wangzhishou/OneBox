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

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.t8rin.imagetoolbox.core.utils.appContext
import com.t8rin.logger.makeLog
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.StoredTextCardProject
import com.wanbaohe.textcard.domain.TextCardExportRenderer
import com.wanbaohe.textcard.domain.TextCardProjectStore
import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.render.TextCardLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * 项目持久化协调器：负责自动保存防抖、过期版本跳过、缩略图渲染与项目管理（打开/重命名/复制/删除）。
 */
internal class TextCardProjectCoordinator(
    private val scope: CoroutineScope,
    private val projectStore: TextCardProjectStore,
    private val exportRenderer: TextCardExportRenderer,
    private val isEditing: () -> Boolean,
    private val document: () -> TextCardDocument,
    private val documentRevision: () -> Long,
    private val currentLayoutForRevision: (Long) -> TextCardLayout?,
    private val onDurableDocumentSaved: (TextCardDocument) -> Unit,
) {

    val projects = projectStore.projects

    private val _isProjectSaving = mutableStateOf(false)
    val isProjectSaving: Boolean by _isProjectSaving

    private val _lastSavedAt = mutableStateOf<Long?>(null)
    val lastSavedAt: Long? by _lastSavedAt

    private val _savedRevision = mutableStateOf(-1L)
    private val _savingRevision = mutableStateOf(-1L)
    private val _projectSaveError = mutableStateOf<String?>(null)

    private val _isLoadingProject = mutableStateOf(false)
    val isLoadingProject: Boolean by _isLoadingProject

    val projectSaveStatus: TextCardProjectSaveStatus
        get() {
            val revision = documentRevision()
            return when {
                _projectSaveError.value != null -> TextCardProjectSaveStatus.Failed
                _savingRevision.value == revision -> TextCardProjectSaveStatus.Saving
                _savedRevision.value != revision -> TextCardProjectSaveStatus.Dirty
                _lastSavedAt.value != null -> TextCardProjectSaveStatus.Saved
                else -> TextCardProjectSaveStatus.Dirty
            }
        }

    private var projectId: String? = null
    private var projectName: String = ""
    private var autosaveJob: Job? = null
    private var projectSaveJob: Job? = null
    private val projectWriteMutex = Mutex()

    fun refreshProjects() {
        scope.launch {
            runCatching { projectStore.refresh() }
                .onFailure { it.makeLog("TextCardProjects") }
        }
    }

    fun startNewProject(name: String) {
        projectId = UUID.randomUUID().toString()
        projectName = name
        _savedRevision.value = -1L
        _savingRevision.value = -1L
        _projectSaveError.value = null
        _lastSavedAt.value = null
    }

    fun markLoadedProject(id: String, name: String, updatedAt: Long, revision: Long) {
        projectId = id
        projectName = name
        _savedRevision.value = revision
        _savingRevision.value = -1L
        _projectSaveError.value = null
        _lastSavedAt.value = updatedAt
    }

    fun setLoading(loading: Boolean) {
        _isLoadingProject.value = loading
    }

    fun openProject(
        id: String,
        onBeforeLoad: () -> Unit,
        onLoaded: (StoredTextCardProject) -> Unit,
    ) {
        if (_isLoadingProject.value) return
        onBeforeLoad()
        scope.launch {
            _isLoadingProject.value = true
            runCatching { projectStore.load(id) }
                .onSuccess(onLoaded)
                .onFailure(AppToastHost::showFailureToast)
            _isLoadingProject.value = false
        }
    }

    fun renameProject(id: String, name: String) {
        val normalized = name.trim()
        if (normalized.isEmpty()) return
        scope.launch {
            runCatching { projectStore.rename(id, normalized) }
                .onFailure(AppToastHost::showFailureToast)
        }
    }

    fun duplicateProject(id: String) {
        val source = projects.value.firstOrNull { it.id == id } ?: return
        scope.launch {
            runCatching {
                projectStore.duplicate(
                    id = id,
                    newId = UUID.randomUUID().toString(),
                    newName = appContext.getString(R.string.textcard_project_name_copy, source.name),
                )
            }.onSuccess { projectStore.refresh() }
                .onFailure(AppToastHost::showFailureToast)
        }
    }

    fun deleteProject(id: String) {
        scope.launch {
            runCatching { projectStore.delete(id) }
                .onFailure(AppToastHost::showFailureToast)
        }
    }

    fun scheduleAutosave() {
        autosaveJob?.cancel()
        if (!isEditing()) return
        autosaveJob = scope.launch {
            delay(900)
            autosaveJob = null
            saveProject()
        }
    }

    fun saveProject(onComplete: () -> Unit = {}) {
        if (!isEditing()) {
            onComplete()
            return
        }
        autosaveJob?.cancel()
        if (!document().hasContent && _lastSavedAt.value == null) {
            onComplete()
            return
        }
        val id = projectId ?: run {
            onComplete()
            return
        }
        val snapshot = document()
        val revision = documentRevision()
        val name = projectName.ifBlank { snapshot.displayName() }
        val cachedLayout = currentLayoutForRevision(revision)
        projectSaveJob = scope.launch {
            try {
                projectWriteMutex.withLock {
                    if (revision != documentRevision()) return@withLock
                    _isProjectSaving.value = true
                    _savingRevision.value = revision
                    var thumbnail: Bitmap? = null
                    try {
                        thumbnail = cachedLayout?.pages?.firstOrNull()?.let { page ->
                            try {
                                exportRenderer.renderThumbnail(page)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (failure: Throwable) {
                                failure.makeLog("TextCardProjectThumbnail")
                                null
                            }
                        }
                        val durable = projectStore.save(
                            id = id,
                            name = name,
                            document = snapshot,
                            pageCount = cachedLayout?.pages?.size,
                            thumbnail = thumbnail,
                        )
                        _savedRevision.value = revision
                        _projectSaveError.value = null
                        _lastSavedAt.value = System.currentTimeMillis()
                        if (revision == documentRevision()) {
                            onDurableDocumentSaved(durable)
                        } else {
                            scheduleAutosave()
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Throwable) {
                        error.makeLog("TextCardProjectSave")
                        _projectSaveError.value = error.message
                            ?: appContext.getString(R.string.textcard_save_failed)
                        AppToastHost.showFailureToast(error)
                    } finally {
                        thumbnail?.recycle()
                        _savingRevision.value = -1L
                        _isProjectSaving.value = false
                    }
                }
            } finally {
                onComplete()
            }
        }
    }
}
