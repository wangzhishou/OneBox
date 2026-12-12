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

package com.wanbaohe.profile.clearspace.component

import android.content.IntentSender
import android.net.Uri
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.common.localmodel.LocalModelRepository
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.core.storage.StorageTier
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.profile.clearspace.model.ClearSpaceTab
import com.wanbaohe.profile.clearspace.model.ClearSpaceUiState
import com.wanbaohe.profile.clearspace.model.PhotoCategory
import com.wanbaohe.profile.clearspace.model.PhotoSlimResult
import com.wanbaohe.profile.clearspace.service.AppSpaceCleanerService
import com.wanbaohe.profile.clearspace.service.PhotoCleanerService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ClearSpaceComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val appSpaceCleanerService: AppSpaceCleanerService,
    private val photoCleanerService: PhotoCleanerService,
    private val localModelRepository: LocalModelRepository,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(
        ClearSpaceUiState(
            hasPhotoPermission = photoCleanerService.hasReadImagePermission(),
        )
    )
    val uiState: StateFlow<ClearSpaceUiState> = _uiState.asStateFlow()

    val requiredImagePermission: String
        get() = photoCleanerService.requiredImagePermission()

    private val appStorageRefreshGeneration = AtomicLong(0L)
    private var appStorageRefreshJob: Job? = null
    private var scanJob: Job? = null
    private var slimJob: Job? = null

    init {
        refreshAppStorage()
        componentScope.launch {
            localModelRepository.installedModelsChanged.collect {
                // 清理流程结束后会统一做最终扫描，清理期间忽略中间变更事件避免并发扫描与快照回写
                if (_uiState.value.clearingKey == null) {
                    refreshAppStorage()
                }
            }
        }
    }

    fun selectTab(tab: ClearSpaceTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == ClearSpaceTab.PHOTO_CLEANER) {
            val granted = photoCleanerService.hasReadImagePermission()
            _uiState.update { it.copy(hasPhotoPermission = granted) }
        }
    }

    fun refreshAppStorage() {
        val generation = appStorageRefreshGeneration.incrementAndGet()
        appStorageRefreshJob?.cancel()
        appStorageRefreshJob = componentScope.launch(ioDispatcher) {
            _uiState.update { it.copy(isLoadingAppStorage = true) }
            val snapshot = try {
                appSpaceCleanerService.measureSnapshot()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                null
            }
            if (appStorageRefreshGeneration.get() != generation) return@launch
            _uiState.update {
                it.copy(
                    isLoadingAppStorage = false,
                    appSnapshot = snapshot ?: it.appSnapshot,
                )
            }
        }
    }

    fun requestConfirmAllCaches() {
        _uiState.update { it.copy(pendingConfirmAllCaches = true) }
    }

    fun requestConfirmDirectory(directory: StorageDirectory) {
        if (!directory.tier.isClearableByCleaner) return
        _uiState.update { it.copy(pendingConfirmDirectory = directory) }
    }

    fun requestConfirmTier(tier: StorageTier) {
        if (!tier.isClearableByCleaner) return
        _uiState.update { it.copy(pendingConfirmTier = tier) }
    }

    fun requestConfirmBucket(bucketId: String) {
        val exists = _uiState.value.appSnapshot?.cacheBuckets?.any { it.id == bucketId } == true
        if (!exists) return
        _uiState.update { it.copy(pendingConfirmBucketId = bucketId) }
    }

    fun dismissConfirmDialog() {
        _uiState.update {
            it.copy(
                pendingConfirmAllCaches = false,
                pendingConfirmDirectory = null,
                pendingConfirmTier = null,
                pendingConfirmBucketId = null,
            )
        }
    }

    fun confirmClearAllCaches(
        onCompleted: (freedBytes: Long) -> Unit,
    ) {
        dismissConfirmDialog()
        runClearOperation(KEY_ALL_CACHES, onCompleted) {
            appSpaceCleanerService.clearAllCaches()
        }
    }

    fun confirmClearDirectory(
        directory: StorageDirectory,
        onCompleted: (freedBytes: Long) -> Unit,
    ) {
        dismissConfirmDialog()
        runClearOperation(directory.name, onCompleted) {
            appSpaceCleanerService.clearDirectory(directory)
        }
    }

    fun confirmClearTier(
        tier: StorageTier,
        onCompleted: (freedBytes: Long) -> Unit,
    ) {
        dismissConfirmDialog()
        runClearOperation(tier.name, onCompleted) {
            appSpaceCleanerService.clearTier(tier)
        }
    }

    fun openLocalModelManagement() {
        onNavigate(Screen.LocalModelManagement)
    }

    fun openStorageDirectory(directory: StorageDirectory) {
        val file = appSpaceCleanerService.browsableDirectory(directory) ?: return
        onNavigate(Screen.FileBrowser(initialUri = Uri.fromFile(file)))
    }

    fun openCacheBucket(bucketId: String) {
        val bucket = _uiState.value.appSnapshot?.cacheBuckets?.find { it.id == bucketId } ?: return
        val file = appSpaceCleanerService.browsableBucket(bucket) ?: return
        onNavigate(Screen.FileBrowser(initialUri = Uri.fromFile(file)))
    }

    fun confirmClearBucket(onCompleted: (freedBytes: Long) -> Unit) {
        val bucketId = _uiState.value.pendingConfirmBucketId ?: return
        val bucket = _uiState.value.appSnapshot?.cacheBuckets?.find { it.id == bucketId } ?: return
        dismissConfirmDialog()
        runClearOperation(bucket.id, onCompleted) {
            appSpaceCleanerService.clearCacheBucket(bucket)
        }
    }

    private fun runClearOperation(
        key: String,
        onCompleted: (freedBytes: Long) -> Unit,
        action: suspend () -> Long,
    ) {
        if (_uiState.value.clearingKey != null) return
        // 启动协程前同步标记 clearingKey 并推进代次，封堵窗口期内的新扫描或旧扫描回写
        val generation = appStorageRefreshGeneration.incrementAndGet()
        appStorageRefreshJob?.cancel()
        _uiState.update { it.copy(clearingKey = key) }
        componentScope.launch(ioDispatcher) {
            val freed = try {
                action()
            } catch (cancelled: CancellationException) {
                _uiState.update { it.copy(clearingKey = null, isLoadingAppStorage = false) }
                throw cancelled
            } catch (_: Throwable) {
                0L
            }
            val snapshot = try {
                appSpaceCleanerService.measureSnapshot()
            } catch (cancelled: CancellationException) {
                _uiState.update { it.copy(clearingKey = null, isLoadingAppStorage = false) }
                throw cancelled
            } catch (_: Throwable) {
                null
            }
            _uiState.update {
                it.copy(
                    clearingKey = null,
                    isLoadingAppStorage = false,
                    appSnapshot = if (appStorageRefreshGeneration.get() == generation) {
                        snapshot ?: it.appSnapshot
                    } else {
                        it.appSnapshot
                    },
                )
            }
            withContext(uiDispatcher) { onCompleted(freed) }
        }
    }

    // ── 相册照片清理与瘦身 ─────────────────────────────────────────────────

    fun onPhotoPermissionResult() {
        val granted = photoCleanerService.hasReadImagePermission()
        _uiState.update { it.copy(hasPhotoPermission = granted) }
        if (granted) {
            startPhotoScan()
        }
    }

    fun startPhotoScan() {
        if (!photoCleanerService.hasReadImagePermission()) {
            _uiState.update { it.copy(hasPhotoPermission = false) }
            return
        }
        scanJob?.cancel()
        scanJob = componentScope.launch(ioDispatcher) {
            _uiState.update {
                it.copy(
                    isScanningPhotos = true,
                    photoScanProgress = 0f,
                    selectedPhotoIds = emptySet(),
                )
            }
            val summary = runCatching {
                photoCleanerService.scanGallery { progress ->
                    _uiState.update { state -> state.copy(photoScanProgress = progress) }
                }
            }.getOrNull()

            val defaultSelection = summary?.let { defaultSelectionFor(it, _uiState.value.selectedPhotoCategory) }
                .orEmpty()
            _uiState.update {
                it.copy(
                    isScanningPhotos = false,
                    photoScanProgress = 1f,
                    photoSummary = summary ?: it.photoSummary,
                    selectedPhotoIds = defaultSelection,
                )
            }
        }
    }

    fun selectPhotoCategory(category: PhotoCategory) {
        val summary = _uiState.value.photoSummary
        val nextSelection = if (summary != null) defaultSelectionFor(summary, category) else emptySet()
        _uiState.update {
            it.copy(
                selectedPhotoCategory = category,
                selectedPhotoIds = nextSelection,
            )
        }
    }

    fun togglePhotoSelection(photoId: Long) {
        _uiState.update { state ->
            val next = if (photoId in state.selectedPhotoIds) {
                state.selectedPhotoIds - photoId
            } else {
                state.selectedPhotoIds + photoId
            }
            state.copy(selectedPhotoIds = next)
        }
    }

    fun selectAllInCurrentCategory() {
        val state = _uiState.value
        val summary = state.photoSummary ?: return
        val ids = when (state.selectedPhotoCategory) {
            PhotoCategory.DUPLICATES -> summary.duplicateGroups.flatMap { group ->
                group.photos.filter { it.id != group.bestPhotoId }.map { it.id }
            }

            PhotoCategory.LARGE_PHOTOS -> summary.largePhotos.map { it.id }
            PhotoCategory.SCREENSHOTS -> summary.screenshots.map { it.id }
        }.toSet()
        _uiState.update { it.copy(selectedPhotoIds = ids) }
    }

    fun clearPhotoSelection() {
        _uiState.update { it.copy(selectedPhotoIds = emptySet()) }
    }

    fun buildTrashIntentSenderForSelection(): IntentSender? {
        val state = _uiState.value
        val lookup = state.photoSummary?.allPhotosById ?: return null
        val uris = state.selectedPhotoIds.mapNotNull { lookup[it]?.uri }
        return photoCleanerService.createTrashIntentSender(uris)
    }

    fun buildTrashIntentSender(uris: List<Uri>): IntentSender? =
        photoCleanerService.createTrashIntentSender(uris)

    fun onTrashCompleted(success: Boolean) {
        if (!success) return
        _uiState.update { it.copy(selectedPhotoIds = emptySet()) }
        refreshAppStorage()
        startPhotoScan()
    }

    fun slimSelectedPhotos(onResult: (PhotoSlimResult) -> Unit) {
        if (_uiState.value.isSlimmingPhotos) return
        val state = _uiState.value
        val lookup = state.photoSummary?.allPhotosById ?: return
        val targets = state.selectedPhotoIds.mapNotNull { lookup[it] }
        if (targets.isEmpty()) return

        slimJob?.cancel()
        slimJob = componentScope.launch(ioDispatcher) {
            _uiState.update { it.copy(isSlimmingPhotos = true, slimProgress = 0f) }
            val result = runCatching {
                photoCleanerService.slimPhotos(targets) { progress ->
                    _uiState.update { s -> s.copy(slimProgress = progress) }
                }
            }.getOrDefault(PhotoSlimResult(0, targets.size, 0L, emptyList()))
            _uiState.update { it.copy(isSlimmingPhotos = false, slimProgress = 1f) }
            withContext(uiDispatcher) { onResult(result) }
        }
    }

    private fun defaultSelectionFor(
        summary: com.wanbaohe.profile.clearspace.model.PhotoScanSummary,
        category: PhotoCategory,
    ): Set<Long> = when (category) {
        // 重复/相似图默认勾选除 Best 之外的其余照片，方便一键移入回收站
        PhotoCategory.DUPLICATES -> summary.duplicateGroups.flatMap { group ->
            group.photos.filter { it.id != group.bestPhotoId }.map { it.id }
        }.toSet()

        PhotoCategory.LARGE_PHOTOS,
        PhotoCategory.SCREENSHOTS -> emptySet()
    }

    private companion object {
        const val KEY_ALL_CACHES = "all_caches"
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): ClearSpaceComponent
    }
}
