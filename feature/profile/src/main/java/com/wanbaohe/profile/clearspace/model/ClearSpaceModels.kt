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

package com.wanbaohe.profile.clearspace.model

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.core.storage.StorageTier
import com.wanbaohe.core.storage.StorageUsageBreakdown

enum class ClearSpaceTab {
    APP_STORAGE,
    PHOTO_CLEANER,
}

enum class PhotoCategory {
    DUPLICATES,
    LARGE_PHOTOS,
    SCREENSHOTS,
}

/**
 * 未在 [com.wanbaohe.core.storage.StorageDirectory] 登记、但落在系统缓存根下的一块占用。
 * 按顶层目录拆开，避免「系统 / 图片 / 网页」挤在同一行。
 */
enum class CacheBucketKind {
    COIL,
    WEBVIEW,
    HTTP,
    IMAGE_COMPRESSED,
    CAMERA_WATERMARK,
    UI_AUTOMATION,
    CODE_CACHE,
    LOOSE_FILES,
    OTHER,
}

@Immutable
data class CacheBucket(
    val id: String,
    val absolutePath: String,
    val kind: CacheBucketKind,
    /** [CacheBucketKind.OTHER] 时用文件夹名当标题；已知类型为 null。 */
    val rawName: String?,
    val bytes: Long,
    val fileCount: Int,
)

@Immutable
data class DeviceStorageInfo(
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class AppStorageSnapshot(
    val device: DeviceStorageInfo,
    val breakdown: StorageUsageBreakdown,
    val cacheBuckets: List<CacheBucket>,
) {
    val totalCacheBytes: Long
        get() = (breakdown.byTier[StorageTier.CACHE] ?: 0L) + cacheBuckets.sumOf { it.bytes }

    val totalModelsBytes: Long
        get() = breakdown.byTier[StorageTier.MODELS] ?: 0L

    val totalResourcesBytes: Long
        get() = breakdown.byTier[StorageTier.RESOURCES] ?: 0L

    val totalUserDataBytes: Long
        get() = breakdown.byTier[StorageTier.USER_DATA] ?: 0L

    val totalAppBytes: Long
        get() = breakdown.totalBytes + cacheBuckets.sumOf { it.bytes }
}

@Immutable
data class GalleryPhotoItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateModifiedSec: Long,
    val relativePath: String,
    val sharpnessScore: Double,
    val isScreenshot: Boolean,
)

@Immutable
data class DuplicatePhotoGroup(
    val groupId: String,
    val bestPhotoId: Long,
    val photos: List<GalleryPhotoItem>,
    val reclaimableBytes: Long,
)

@Immutable
data class PhotoScanSummary(
    val totalScanned: Int,
    val duplicateGroups: List<DuplicatePhotoGroup>,
    val largePhotos: List<GalleryPhotoItem>,
    val screenshots: List<GalleryPhotoItem>,
) {
    val duplicateReclaimableBytes: Long
        get() = duplicateGroups.sumOf { it.reclaimableBytes }

    val largePhotosTotalBytes: Long
        get() = largePhotos.sumOf { it.sizeBytes }

    val screenshotsTotalBytes: Long
        get() = screenshots.sumOf { it.sizeBytes }

    val allPhotosById: Map<Long, GalleryPhotoItem> by lazy {
        buildMap {
            duplicateGroups.forEach { group ->
                group.photos.forEach { put(it.id, it) }
            }
            largePhotos.forEach { put(it.id, it) }
            screenshots.forEach { put(it.id, it) }
        }
    }
}

@Immutable
data class PhotoSlimResult(
    val slimmedCount: Int,
    val skippedCount: Int,
    val savedBytes: Long,
    val originalUrisToTrash: List<Uri>,
)

@Immutable
data class ClearSpaceUiState(
    val selectedTab: ClearSpaceTab = ClearSpaceTab.APP_STORAGE,
    val isLoadingAppStorage: Boolean = true,
    val appSnapshot: AppStorageSnapshot? = null,
    val clearingKey: String? = null,
    val hasPhotoPermission: Boolean = false,
    val isScanningPhotos: Boolean = false,
    val photoScanProgress: Float = 0f,
    val photoSummary: PhotoScanSummary? = null,
    val selectedPhotoCategory: PhotoCategory = PhotoCategory.DUPLICATES,
    val selectedPhotoIds: Set<Long> = emptySet(),
    val isSlimmingPhotos: Boolean = false,
    val slimProgress: Float = 0f,
    val pendingConfirmDirectory: StorageDirectory? = null,
    val pendingConfirmTier: StorageTier? = null,
    val pendingConfirmBucketId: String? = null,
    val pendingConfirmAllCaches: Boolean = false,
) {
    val selectedPhotosBytes: Long
        get() {
            val lookup = photoSummary?.allPhotosById ?: return 0L
            return selectedPhotoIds.sumOf { lookup[it]?.sizeBytes ?: 0L }
        }
}
