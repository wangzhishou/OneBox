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

package com.wanbaohe.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

internal class PhotoFileProcessor(context: Context) {

    private val appContext = context.applicationContext
    private val sessionFiles = ConcurrentHashMap.newKeySet<File>()

    @Volatile
    private var staleCleanupDone = false

    private val sessionDirectory: File
        get() = File(appContext.cacheDir, "camera")

    fun createCaptureFile(): File {
        val dir = sessionDirectory
        if (!dir.exists()) runCatching { dir.mkdirs() }
        return File(dir, "capture-${UUID.randomUUID()}.jpg").also(sessionFiles::add)
    }

    fun restoreSession(originalUri: Uri?, workingUri: Uri?) {
        originalUri?.toSessionFile()?.let(sessionFiles::add)
        workingUri?.toSessionFile()?.let(sessionFiles::add)
    }

    fun discard(originalUri: Uri?, workingUri: Uri?) {
        setOfNotNull(originalUri, workingUri).forEach { uri ->
            uri.toSessionFile()?.let { file ->
                file.delete()
                sessionFiles.remove(file)
            }
        }
    }

    fun close() {
        sessionFiles.forEach(File::delete)
        sessionFiles.clear()
    }

    suspend fun loadPreviewBitmap(uri: Uri, maxEdge: Int = PREVIEW_MAX_EDGE): Bitmap = withContext(Dispatchers.IO) {
        cleanupStaleFilesOnce()
        decodeBitmap(uri, maxEdge)
    }

    suspend fun resolveExportSize(uri: Uri, cropRatio: Float?): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val bounds = readBounds(uri)
        val sampleSize = sampleSizeForMaxEdge(bounds.first, bounds.second, MAX_IMAGE_EDGE)
        val orientation = readExifOrientation(uri)
        exportDimensions(bounds.first, bounds.second, sampleSize, orientation, cropRatio)
    }

    suspend fun importFromUri(sourceUri: Uri, quality: Int): File = withContext(Dispatchers.IO) {
        val bitmap = decodeBitmap(sourceUri, MAX_IMAGE_EDGE)
        val target = createCaptureFile()
        try {
            writeBitmap(bitmap, Uri.fromFile(target), quality)
        } catch (error: Throwable) {
            target.delete()
            sessionFiles.remove(target)
            throw error
        }
        target
    }

    suspend fun saveBitmapToSession(bitmap: Bitmap, quality: Int): File = withContext(Dispatchers.IO) {
        val target = createCaptureFile()
        try {
            writeBitmap(bitmap, Uri.fromFile(target), quality)
        } catch (error: Throwable) {
            target.delete()
            sessionFiles.remove(target)
            throw error
        }
        target
    }

    suspend fun export(
        sourceUri: Uri,
        outputUri: Uri,
        cropRatio: Float?,
        quality: Int,
    ) = withContext(Dispatchers.IO) {
        if (cropRatio == null) {
            appContext.contentResolver.openInputStream(sourceUri).use { input ->
                requireNotNull(input)
                appContext.contentResolver.openOutputStream(outputUri, "wt").use { output ->
                    requireNotNull(output)
                    input.copyTo(output)
                    output.flush()
                }
            }
            return@withContext
        }

        val source = decodeBitmap(sourceUri, MAX_IMAGE_EDGE)
        val (cropW, cropH) = centerCropDimensions(source.width, source.height, cropRatio)
        val cropped = Bitmap.createBitmap(
            source,
            (source.width - cropW) / 2,
            (source.height - cropH) / 2,
            cropW,
            cropH,
        )
        writeBitmap(cropped, outputUri, quality)
    }

    private fun writeBitmap(bitmap: Bitmap, outputUri: Uri, quality: Int) {
        appContext.contentResolver.openOutputStream(outputUri, "wt").use { output ->
            requireNotNull(output)
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output))
            output.flush()
        }
    }

    private fun readBounds(uri: Uri): Pair<Int, Int> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input)
            BitmapFactory.decodeStream(input, null, bounds)
        }
        check(bounds.outWidth > 0 && bounds.outHeight > 0)
        return bounds.outWidth to bounds.outHeight
    }

    private fun readExifOrientation(uri: Uri): Int {
        return appContext.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input)
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }
    }

    private fun decodeBitmap(uri: Uri, maxEdge: Int): Bitmap {
        val (outWidth, outHeight) = readBounds(uri)
        val sampleSize = sampleSizeForMaxEdge(outWidth, outHeight, maxEdge)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = appContext.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input)
            BitmapFactory.decodeStream(input, null, options)
        }
        requireNotNull(decoded)

        val orientation = readExifOrientation(uri)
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
        }
        if (matrix.isIdentity) return decoded
        return Bitmap.createBitmap(
            decoded,
            0,
            0,
            decoded.width,
            decoded.height,
            matrix,
            true,
        )
    }

    private fun cleanupStaleFilesOnce() {
        if (staleCleanupDone) return
        staleCleanupDone = true
        runCatching {
            val cutoff = System.currentTimeMillis() - STALE_SESSION_AGE_MS
            sessionDirectory.listFiles()?.forEach { file ->
                if (!sessionFiles.contains(file) && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        }
    }

    private fun Uri.toSessionFile(): File? {
        if (scheme != "file") return null
        val file = path?.let(::File) ?: return null
        val dir = sessionDirectory
        return file.takeIf { runCatching { it.parentFile?.canonicalFile == dir.canonicalFile }.getOrDefault(false) }
    }

    private companion object {
        const val MAX_IMAGE_EDGE = 4096
        const val PREVIEW_MAX_EDGE = 1920
        const val STALE_SESSION_AGE_MS = 24L * 60 * 60 * 1000
    }
}
