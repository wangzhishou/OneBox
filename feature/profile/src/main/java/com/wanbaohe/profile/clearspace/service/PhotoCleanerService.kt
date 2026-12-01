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

package com.wanbaohe.profile.clearspace.service

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Size
import androidx.core.content.ContextCompat
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.profile.clearspace.model.DuplicatePhotoGroup
import com.wanbaohe.profile.clearspace.model.GalleryPhotoItem
import com.wanbaohe.profile.clearspace.model.PhotoScanSummary
import com.wanbaohe.profile.clearspace.model.PhotoSlimResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

/**
 * 本地相册重复/相似照片筛查与无损感瘦身服务。
 *
 * 权限策略（Google Play 合规、不过度索权）：
 * - 仅复用现有 `READ_MEDIA_IMAGES`（Android 14+ 兼容部分照片授权 `READ_MEDIA_VISUAL_USER_SELECTED`），
 *   不申请 `MANAGE_EXTERNAL_STORAGE` 与 `READ_MEDIA_VIDEO`。
 * - 删除原图一律通过 Android 11+ 系统原生回收站确认弹窗（[MediaStore.createTrashRequest]），
 *   30 天内可恢复，零静默破坏。
 * - 瘦身模式将大图转存为高质量 WebP（仅当体积节省 >= 20% 才落盘），随后交由用户决定是否将原图移入回收站。
 */
@Singleton
class PhotoCleanerService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchersHolder: DispatchersHolder,
) {

    fun hasReadImagePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_IMAGES,
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                ) == PackageManager.PERMISSION_GRANTED
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_IMAGES,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun requiredImagePermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    /**
     * 扫描相册图片，在 `ioDispatcher` 读缩略图、`defaultDispatcher` 算 64-bit dHash 与清晰度方差，
     * 产出重复/相似分组、超大原图列表与截屏列表。
     */
    suspend fun scanGallery(
        onProgress: (Float) -> Unit = {},
    ): PhotoScanSummary = withContext(dispatchersHolder.ioDispatcher) {
        val rawPhotos = queryRecentImages()
        if (rawPhotos.isEmpty()) {
            onProgress(1f)
            return@withContext PhotoScanSummary(
                totalScanned = 0,
                duplicateGroups = emptyList(),
                largePhotos = emptyList(),
                screenshots = emptyList(),
            )
        }

        val hashed = ArrayList<HashedPhoto>(rawPhotos.size)
        val total = rawPhotos.size
        rawPhotos.forEachIndexed { index, raw ->
            coroutineContext.ensureActive()
            val thumb = loadTinyThumbnail(raw.uri)
            val dHash: Long?
            val sharpness: Double
            if (thumb != null) {
                val metrics = try {
                    withContext(dispatchersHolder.defaultDispatcher) {
                        computeDHash(thumb) to computeLaplacianVariance(thumb)
                    }
                } finally {
                    thumb.recycle()
                }
                dHash = metrics.first
                sharpness = metrics.second
            } else {
                dHash = null
                sharpness = 0.0
            }
            hashed.add(
                HashedPhoto(
                    item = raw.copy(sharpnessScore = sharpness),
                    dHash = dHash,
                )
            )
            if (index % PROGRESS_BATCH == 0 || index == total - 1) {
                onProgress(((index + 1).toFloat() / total.toFloat()) * 0.85f)
            }
        }

        val summary = withContext(dispatchersHolder.defaultDispatcher) {
            val duplicateGroups = clusterDuplicates(hashed)
            val largePhotos = hashed.asSequence()
                .map { it.item }
                .filter { it.sizeBytes >= LARGE_PHOTO_THRESHOLD_BYTES }
                .sortedByDescending { it.sizeBytes }
                .toList()
            val screenshots = hashed.asSequence()
                .map { it.item }
                .filter { it.isScreenshot }
                .sortedByDescending { it.sizeBytes }
                .toList()
            PhotoScanSummary(
                totalScanned = rawPhotos.size,
                duplicateGroups = duplicateGroups,
                largePhotos = largePhotos,
                screenshots = screenshots,
            )
        }
        onProgress(1f)
        summary
    }

    /**
     * 构建系统原生回收站确认弹窗 IntentSender（Android 11+）。
     * 低版本返回 null（由调用方降级处理）。
     */
    fun createTrashIntentSender(uris: List<Uri>): IntentSender? {
        if (uris.isEmpty()) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createTrashRequest(context.contentResolver, uris, true).intentSender
        } else {
            null
        }
    }

    /**
     * 对选中的大图执行无损感 WebP 瘦身：
     * - 保持高画质（WebP 质量 84，超长边超过 4096px 才等比收敛）
     * - 仅当新图比原图节省至少 20% 空间才写入 `Pictures/OneBox/Slim/`
     * - 返回可移入系统回收站的原图 URI 列表，由系统弹窗交由用户二次确认。
     */
    suspend fun slimPhotos(
        photos: List<GalleryPhotoItem>,
        onProgress: (Float) -> Unit = {},
    ): PhotoSlimResult = withContext(dispatchersHolder.ioDispatcher) {
        if (photos.isEmpty()) {
            return@withContext PhotoSlimResult(0, 0, 0L, emptyList())
        }
        var slimmedCount = 0
        var skippedCount = 0
        var savedBytes = 0L
        val originalsToTrash = mutableListOf<Uri>()

        photos.forEachIndexed { index, photo ->
            coroutineContext.ensureActive()
            val outcome = slimSinglePhoto(photo)
            if (outcome != null) {
                slimmedCount += 1
                savedBytes += outcome
                originalsToTrash += photo.uri
            } else {
                skippedCount += 1
            }
            onProgress((index + 1).toFloat() / photos.size.toFloat())
        }

        PhotoSlimResult(
            slimmedCount = slimmedCount,
            skippedCount = skippedCount,
            savedBytes = savedBytes,
            originalUrisToTrash = originalsToTrash,
        )
    }

    private fun slimSinglePhoto(photo: GalleryPhotoItem): Long? = runCatching {
        val orientation = readExifOrientation(photo.uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(photo.uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxSide / (sampleSize * 2) >= SLIM_MAX_DIMENSION) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(photo.uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOptions)
        } ?: return null

        val oriented = applyExifOrientation(decoded, orientation)
        val finalBitmap = scaleDownIfNeeded(oriented, SLIM_MAX_DIMENSION)

        val compressedBytes = try {
            val out = ByteArrayOutputStream()
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            finalBitmap.compress(format, SLIM_WEBP_QUALITY, out)
            out.toByteArray()
        } finally {
            finalBitmap.recycle()
        }

        val newSize = compressedBytes.size.toLong()
        val saved = photo.sizeBytes - newSize
        // 仅当至少节省 20% 且 > 64KB 才落盘，避免对已高度压缩的图做无意义重编
        if (saved < MIN_SLIM_SAVINGS_BYTES || newSize > (photo.sizeBytes * MAX_SLIM_RATIO).toLong()) {
            return null
        }

        val baseName = photo.displayName.substringBeforeLast('.', photo.displayName)
        val outputName = "${baseName}_slim.webp"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, outputName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/webp")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/OneBox/Slim",
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val insertedUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return null
        try {
            resolver.openOutputStream(insertedUri)?.use { output ->
                output.write(compressedBytes)
                output.flush()
            } ?: run {
                resolver.delete(insertedUri, null, null)
                return null
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val complete = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(insertedUri, complete, null, null)
            }
            saved
        } catch (error: Throwable) {
            runCatching { resolver.delete(insertedUri, null, null) }
            throw error
        }
    }.getOrNull()

    private fun readExifOrientation(uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyExifOrientation(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return source
        }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (rotated !== source) {
            source.recycle()
        }
        return rotated
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= maxDimension) return source
        val scale = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        if (scaled !== source) {
            source.recycle()
        }
        return scaled
    }

    private fun queryRecentImages(): List<GalleryPhotoItem> {
        val projection = buildList {
            add(MediaStore.Images.Media._ID)
            add(MediaStore.Images.Media.DISPLAY_NAME)
            add(MediaStore.Images.Media.SIZE)
            add(MediaStore.Images.Media.WIDTH)
            add(MediaStore.Images.Media.HEIGHT)
            add(MediaStore.Images.Media.DATE_MODIFIED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Images.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Images.Media.SIZE} >= ?"
        val selectionArgs = arrayOf(MIN_SCAN_SIZE_BYTES.toString())
        val sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} DESC"

        val results = mutableListOf<GalleryPhotoItem>()
        runCatching {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext() && results.size < MAX_SCAN_IMAGES) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol).orEmpty()
                    val size = cursor.getLong(sizeCol)
                    val width = cursor.getInt(widthCol)
                    val height = cursor.getInt(heightCol)
                    val dateMod = cursor.getLong(dateCol)
                    val relPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    val isScreenshot = relPath.contains("screenshot", ignoreCase = true) ||
                        relPath.contains("截屏") ||
                        relPath.contains("屏幕截图") ||
                        relPath.contains("截图") ||
                        name.startsWith("screenshot", ignoreCase = true) ||
                        name.startsWith("screen_", ignoreCase = true) ||
                        name.contains("截屏") ||
                        name.contains("屏幕截图") ||
                        name.contains("截图")

                    results.add(
                        GalleryPhotoItem(
                            id = id,
                            uri = uri,
                            displayName = name,
                            sizeBytes = size,
                            width = width,
                            height = height,
                            dateModifiedSec = dateMod,
                            relativePath = relPath,
                            sharpnessScore = 0.0,
                            isScreenshot = isScreenshot,
                        )
                    )
                }
            }
        }
        return results
    }

    private fun loadTinyThumbnail(uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.loadThumbnail(uri, Size(THUMB_SIZE, THUMB_SIZE), null)
        } else {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
            val minSide = minOf(opts.outWidth, opts.outHeight).coerceAtLeast(1)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = (minSide / THUMB_SIZE).coerceAtLeast(1)
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
        }
    }.getOrNull()

    /**
     * 计算 64-bit dHash（9×8 灰度图水平相邻像素比较）。
     */
    private fun computeDHash(source: Bitmap): Long {
        val scaled = Bitmap.createScaledBitmap(source, 9, 8, true)
        return try {
            var hash = 0L
            var bit = 0
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val left = luminance(scaled.getPixel(x, y))
                    val right = luminance(scaled.getPixel(x + 1, y))
                    if (left > right) {
                        hash = hash or (1L shl bit)
                    }
                    bit++
                }
            }
            hash
        } finally {
            if (scaled !== source) scaled.recycle()
        }
    }

    /**
     * 在 64×64 灰度缩略图上计算拉普拉斯方差（值越高画面越清晰，用于连拍组自动标 Best）。
     */
    private fun computeLaplacianVariance(source: Bitmap): Double {
        val scaled = Bitmap.createScaledBitmap(source, 64, 64, true)
        return try {
            val w = scaled.width
            val h = scaled.height
            val gray = IntArray(w * h)
            val pixels = IntArray(w * h)
            scaled.getPixels(pixels, 0, w, 0, 0, w, h)
            for (i in pixels.indices) {
                gray[i] = luminance(pixels[i])
            }
            var sum = 0.0
            var sumSq = 0.0
            var count = 0
            for (y in 1 until h - 1) {
                val row = y * w
                for (x in 1 until w - 1) {
                    val lap = (
                        gray[row - w + x] +
                            gray[row + w + x] +
                            gray[row + x - 1] +
                            gray[row + x + 1] -
                            4 * gray[row + x]
                        ).toDouble()
                    sum += lap
                    sumSq += lap * lap
                    count++
                }
            }
            if (count == 0) return 0.0
            val mean = sum / count
            (sumSq / count) - (mean * mean)
        } finally {
            if (scaled !== source) scaled.recycle()
        }
    }

    private fun luminance(pixel: Int): Int {
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        return (r * 299 + g * 587 + b * 114) / 1000
    }

    /**
     * 对带 dHash 的图片按 anchor 贪心聚类：
     * - 任意时间跨度内 dHash 汉明距离 <= 3（几乎完全相同的重复图）归为一组；
     * - 连拍窗口内（修改时间差 <= 10 分钟）dHash 汉明距离 <= 6 归为相似组。
     * 每组自动按清晰度（次选分辨率与体积）推荐 `Best` 最佳帧。
     */
    private fun clusterDuplicates(hashed: List<HashedPhoto>): List<DuplicatePhotoGroup> {
        val valid = hashed.filter { it.dHash != null }
        val visited = BooleanArray(valid.size)
        val groups = mutableListOf<DuplicatePhotoGroup>()

        for (i in valid.indices) {
            if (visited[i]) continue
            val anchor = valid[i]
            val anchorHash = anchor.dHash ?: continue
            val members = mutableListOf(anchor.item)
            visited[i] = true

            for (j in i + 1 until valid.size) {
                if (visited[j]) continue
                val candidate = valid[j]
                val candidateHash = candidate.dHash ?: continue
                val dist = java.lang.Long.bitCount(anchorHash xor candidateHash)
                val timeDeltaSec = abs(anchor.item.dateModifiedSec - candidate.item.dateModifiedSec)
                val isNearDuplicate = dist <= STRICT_DHASH_DISTANCE ||
                    (dist <= BURST_DHASH_DISTANCE && timeDeltaSec <= BURST_WINDOW_SECONDS)
                if (isNearDuplicate) {
                    visited[j] = true
                    members.add(candidate.item)
                }
            }

            if (members.size >= 2) {
                val sorted = members.sortedWith(
                    compareByDescending<GalleryPhotoItem> { it.sharpnessScore }
                        .thenByDescending { it.width.toLong() * it.height.toLong() }
                        .thenByDescending { it.sizeBytes },
                )
                val best = sorted.first()
                val reclaimable = sorted.drop(1).sumOf { it.sizeBytes }
                groups.add(
                    DuplicatePhotoGroup(
                        groupId = "dup_${best.id}",
                        bestPhotoId = best.id,
                        photos = sorted,
                        reclaimableBytes = reclaimable,
                    )
                )
            }
        }
        return groups.sortedByDescending { it.reclaimableBytes }
    }

    private data class HashedPhoto(
        val item: GalleryPhotoItem,
        val dHash: Long?,
    )

    private companion object {
        const val MAX_SCAN_IMAGES = 1_500
        const val MIN_SCAN_SIZE_BYTES = 50L * 1024L
        const val LARGE_PHOTO_THRESHOLD_BYTES = 3L * 1024L * 1024L
        const val THUMB_SIZE = 64
        const val PROGRESS_BATCH = 20
        const val STRICT_DHASH_DISTANCE = 3
        const val BURST_DHASH_DISTANCE = 6
        const val BURST_WINDOW_SECONDS = 600L
        const val SLIM_MAX_DIMENSION = 4096
        const val SLIM_WEBP_QUALITY = 84
        const val MIN_SLIM_SAVINGS_BYTES = 64L * 1024L
        const val MAX_SLIM_RATIO = 0.80
    }
}
