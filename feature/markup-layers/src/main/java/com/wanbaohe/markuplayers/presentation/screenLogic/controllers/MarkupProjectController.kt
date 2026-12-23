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

package com.wanbaohe.markuplayers.presentation.screenLogic.controllers

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.shifenmiao.common.recent.RecentAccessRepository
import com.shifenmiao.database.recent_access.entity.RecentAccessEntity
import com.t8rin.imagetoolbox.core.utils.appContext
import com.t8rin.imagetoolbox.core.utils.fileProviderAuthority
import com.t8rin.imagetoolbox.core.utils.filename
import com.t8rin.logger.makeLog
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.state.update
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.data.project.MarkupProjectStore
import com.wanbaohe.markuplayers.domain.project.MarkupDocument
import com.wanbaohe.markuplayers.domain.project.MarkupProjectSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * 项目持久化、防抖自动保存、孤儿资产回收与首页「最近文件」领域协作者。
 */
internal class MarkupProjectController(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineContext,
    private val projectStore: MarkupProjectStore,
    private val recentAccessRepository: RecentAccessRepository,
    private val onRegisterChangesCleared: () -> Unit,
) {
    var projectId: String? = null
        private set

    private val _projectName = mutableStateOf("")
    val projectName: String by _projectName

    private val _projects = mutableStateOf<List<MarkupProjectSummary>>(emptyList())
    val projects: List<MarkupProjectSummary> by _projects

    private val _isProjectSaving = mutableStateOf(false)
    val isProjectSaving: Boolean by _isProjectSaving

    private val _projectSaveError = mutableStateOf<String?>(null)
    val projectSaveError: String? by _projectSaveError

    private val _recentProjects = mutableStateOf<List<RecentAccessEntity>>(emptyList())
    val recentProjects: List<RecentAccessEntity> by _recentProjects

    var documentRevision: Long = 0L
        private set

    private var autosaveJob: Job? = null
    private val projectWriteMutex = Mutex()

    fun incrementRevision(): Long {
        documentRevision++
        return documentRevision
    }

    fun observeProjects() {
        scope.launch {
            projectStore.projects.collect { _projects.value = it }
        }
        scope.launch {
            try {
                projectStore.refresh()
                // 低优先级回收超过 24 小时的孤儿资产，防止私有目录无限膨胀
                scope.launch(ioDispatcher) {
                    runCatching { projectStore.pruneOrphanAssets() }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                failure.makeLog(LOG_TAG)
                AppToastHost.showFailureToast(
                    appContext.getString(
                        R.string.studio_project_load_failed,
                        appContext.getString(com.t8rin.imagetoolbox.core.resources.R.string.something_went_wrong)
                    )
                )
            }
        }
    }

    fun observeRecentProjects() {
        scope.launch {
            recentAccessRepository
                .observeByType(RecentAccessRepository.TYPE_FILE, limit = RECENT_OBSERVE_LIMIT)
                .collect { entries ->
                    _recentProjects.update {
                        entries.filter { entity ->
                            IMAGE_EXTENSIONS.any {
                                entity.displayName.lowercase().endsWith(".$it")
                            }
                        }.take(RECENT_PROJECTS_LIMIT)
                    }
                }
        }
    }

    fun recordRecentAccess(
        uri: Uri,
        displayName: String? = null,
    ) {
        if (uri.isTransientUri()) return
        scope.launch(ioDispatcher) {
            runCatching {
                recentAccessRepository.recordAccess(
                    uri = uri.toString(),
                    displayName = displayName?.takeIf { it.isNotBlank() }
                        ?: uri.filename().orEmpty().ifBlank { FALLBACK_IMAGE_NAME },
                    accessType = RecentAccessRepository.TYPE_FILE,
                    pathHint = uri.path
                )
            }
        }
    }

    fun beginNewProject(name: String? = null): String {
        autosaveJob?.cancel()
        val id = UUID.randomUUID().toString()
        projectId = id
        _projectName.value = name?.takeIf { it.isNotBlank() }
            ?: appContext.getString(R.string.studio_project_untitled)
        _projectSaveError.value = null
        return id
    }

    fun onProjectOpened(id: String) {
        projectId = id
        _projectName.value = _projects.value.firstOrNull { it.id == id }?.name
            ?: appContext.getString(R.string.studio_project_untitled)
        _projectSaveError.value = null
    }

    fun renameProject(name: String): Boolean {
        val normalized = name.trim()
        require(normalized.isNotEmpty()) { "Project name must not be empty" }
        if (normalized == _projectName.value) return false
        _projectName.value = normalized
        return true
    }

    fun scheduleAutosave(
        document: MarkupDocument,
        cachedThumbnail: () -> Pair<Bitmap?, Long>,
        renderThumbnail: suspend (MarkupDocument) -> Bitmap,
    ) {
        val id = projectId ?: return
        val name = _projectName.value
        val revision = documentRevision
        autosaveJob?.cancel()
        autosaveJob = scope.launch {
            delay(AUTOSAVE_DELAY_MS)
            persistProject(
                id = id,
                name = name,
                document = document,
                revision = revision,
                interactive = false,
                cachedThumbnail = cachedThumbnail,
                renderThumbnail = renderThumbnail,
            )
        }
    }

    fun saveProject(
        document: MarkupDocument,
        cachedThumbnail: () -> Pair<Bitmap?, Long>,
        renderThumbnail: suspend (MarkupDocument) -> Bitmap,
        onComplete: () -> Unit = {},
    ) {
        val id = projectId ?: return
        val revision = documentRevision
        val name = _projectName.value
        autosaveJob?.cancel()
        autosaveJob = scope.launch {
            val saved = persistProject(
                id = id,
                name = name,
                document = document,
                revision = revision,
                interactive = true,
                cachedThumbnail = cachedThumbnail,
                renderThumbnail = renderThumbnail,
            )
            if (saved) onComplete()
        }
    }

    suspend fun persistProject(
        id: String,
        name: String,
        document: MarkupDocument,
        revision: Long,
        interactive: Boolean,
        cachedThumbnail: () -> Pair<Bitmap?, Long>,
        renderThumbnail: suspend (MarkupDocument) -> Bitmap,
    ): Boolean = projectWriteMutex.withLock {
        _isProjectSaving.value = true
        try {
            val (preview, previewRev) = cachedThumbnail()
            val thumbnail = preview.takeIf { previewRev == revision }
                ?: runCatching { renderThumbnail(document) }.getOrNull()
            projectStore.save(id, name, document, thumbnail)
            if (projectId == id && documentRevision == revision) {
                _projectSaveError.value = null
                onRegisterChangesCleared()
            }
            true
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            failure.makeLog(LOG_TAG)
            val message = appContext.getString(
                R.string.studio_project_save_failed,
                appContext.getString(com.t8rin.imagetoolbox.core.resources.R.string.something_went_wrong)
            )
            if (interactive && projectId == id) _projectSaveError.value = message
            AppToastHost.showFailureToast(message)
            false
        } finally {
            _isProjectSaving.value = false
        }
    }

    fun deleteProject(id: String) {
        scope.launch {
            try {
                projectStore.delete(id)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                failure.makeLog(LOG_TAG)
                AppToastHost.showFailureToast(
                    appContext.getString(
                        R.string.studio_project_save_failed,
                        appContext.getString(com.t8rin.imagetoolbox.core.resources.R.string.something_went_wrong)
                    )
                )
            }
        }
    }

    fun reset() {
        autosaveJob?.cancel()
        autosaveJob = null
        documentRevision++
        projectId = null
        _projectName.value = ""
        _projectSaveError.value = null
    }

    private fun Uri.isTransientUri(): Boolean =
        toString().contains(appContext.fileProviderAuthority) ||
            (scheme == ContentResolver.SCHEME_FILE &&
                path?.startsWith(appContext.cacheDir.absolutePath) == true)

    private companion object {
        const val LOG_TAG = "MarkupProjectController"
        const val AUTOSAVE_DELAY_MS = 750L
        const val RECENT_PROJECTS_LIMIT = 12
        const val RECENT_OBSERVE_LIMIT = 50
        val IMAGE_EXTENSIONS = listOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
        const val FALLBACK_IMAGE_NAME = "图片"
    }
}
