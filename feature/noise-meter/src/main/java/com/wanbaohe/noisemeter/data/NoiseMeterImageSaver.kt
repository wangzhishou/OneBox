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

package com.wanbaohe.noisemeter.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.noisemeter.domain.NoiseReportSaveOutcome
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 噪音检测报告图保存器。
 *
 * - Android 10+：写入 MediaStore `Pictures/OneBox/NoiseMeter`，直进系统相册，无需存储权限；
 * - Android 9 及以下：有权限写入系统相册，否则优雅落盘到 [StorageDirectory.WORKSPACE_ROOT]/noise-meter。
 */
@Singleton
class NoiseMeterImageSaver @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageRegistry: AppStorageRegistry,
) {
    suspend fun save(
        bitmap: Bitmap,
        fileName: String = defaultFileName(),
    ): NoiseReportSaveOutcome = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveWithMediaStore(bitmap, fileName)
            } else {
                saveLegacy(bitmap, fileName)
            }
        }.getOrElse { error ->
            NoiseReportSaveOutcome.Failed(error.message ?: "save failed")
        }
    }

    private fun saveWithMediaStore(bitmap: Bitmap, fileName: String): NoiseReportSaveOutcome {
        val resolver = context.contentResolver
        val relativePath = "${Environment.DIRECTORY_PICTURES}/OneBox/NoiseMeter"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return NoiseReportSaveOutcome.Failed("insert failed")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    error("compress failed")
                }
            } ?: error("open output failed")

            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return NoiseReportSaveOutcome.Gallery(
                uri = uri,
                fileName = fileName,
                relativePath = relativePath,
            )
        } catch (throwable: Throwable) {
            try {
                resolver.delete(uri, null, null)
            } catch (_: Throwable) {
            }
            throw throwable
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacy(bitmap: Bitmap, fileName: String): NoiseReportSaveOutcome {
        val granted = context.checkSelfPermission(
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            val imageUrl = MediaStore.Images.Media.insertImage(
                context.contentResolver,
                bitmap,
                fileName,
                null,
            )
            if (imageUrl != null) {
                return NoiseReportSaveOutcome.Gallery(
                    uri = Uri.parse(imageUrl),
                    fileName = fileName,
                    relativePath = Environment.DIRECTORY_PICTURES,
                )
            }
        }

        val workspaceDir = File(storageRegistry.dir(StorageDirectory.WORKSPACE_ROOT), "noise-meter").apply {
            if (!exists()) mkdirs()
        }
        val file = File(workspaceDir, fileName)
        file.outputStream().use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                error("compress failed")
            }
        }
        return NoiseReportSaveOutcome.AppStorage(
            file = file,
            fileName = fileName,
            relativePath = "workspace/noise-meter",
        )
    }

    companion object {
        fun defaultFileName(): String {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            return "OneBox_NoiseMeter_$stamp.png"
        }
    }
}
