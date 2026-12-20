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

package com.wanbaohe.selfielight.data

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.shifenmiao.interfaces.logging.ImageSaveLogger
import com.wanbaohe.selfielight.domain.SelfiePhotoSaveResult
import com.wanbaohe.selfielight.domain.SelfiePhotoStorageService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidSelfiePhotoStorageService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val imageSaveLogger: ImageSaveLogger,
) : SelfiePhotoStorageService {

    override suspend fun saveCapturedPhoto(
        sourcePath: String,
        screenName: String,
        description: String,
    ): Result<SelfiePhotoSaveResult> = runCatching {
        val sourceFile = File(sourcePath)
        require(sourceFile.exists()) { "Missing capture file: $sourcePath" }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val fileName = "OneBox_Selfie_$timestamp.jpg"
        val relativePath = "${Environment.DIRECTORY_DCIM}/OneBox"

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.DATE_TAKEN, System.currentTimeMillis())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            } else {
                @Suppress("DEPRECATION")
                val parent = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                    "OneBox",
                ).apply { mkdirs() }
                @Suppress("DEPRECATION")
                put(MediaStore.MediaColumns.DATA, File(parent, fileName).absolutePath)
            }
        }

        val resolver = context.contentResolver
        val outputUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Cannot insert MediaStore entry")

        try {
            resolver.openOutputStream(outputUri)?.use { output ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(output)
                }
            } ?: error("Cannot open MediaStore output stream")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publishValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(outputUri, publishValues, null, null)
            }
        } catch (error: Throwable) {
            resolver.delete(outputUri, null, null)
            throw error
        } finally {
            sourceFile.delete()
        }

        // 记录 ActivityLog，日志异常不阻断主流程
        runCatching {
            imageSaveLogger.recordImageSave(
                screenId = SCREEN_ID,
                screenName = screenName,
                description = description,
                fileUri = outputUri.toString(),
                fileName = fileName,
                savePath = relativePath,
            )
        }.onFailure { error ->
            android.util.Log.w(TAG, "Failed to record selfie activity log", error)
        }

        SelfiePhotoSaveResult(
            uri = outputUri,
            fileName = fileName,
            relativePath = relativePath,
        )
    }

    override suspend fun isUriReadable(uri: Uri): Boolean = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)

    override fun sharePhoto(uri: Uri, chooserTitle: String): Boolean = runCatching {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = context.contentResolver.getType(uri) ?: "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    override fun openInGallery(uri: Uri): Boolean = runCatching {
        val mimeType = context.contentResolver.getType(uri) ?: "image/*"
        val pm = context.packageManager
        val baseIntent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeType).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        // 1. 优先一步直达系统默认相册（CATEGORY_APP_GALLERY）
        val galleryPackage = resolveSystemGalleryPackage(pm)
        if (galleryPackage != null && !isOneBoxPackage(galleryPackage)) {
            val directGalleryIntent = Intent(baseIntent).setPackage(galleryPackage)
            if (queryViewHandlers(pm, directGalleryIntent).isNotEmpty()) {
                context.startActivity(directGalleryIntent)
                return@runCatching true
            }
        }

        // 2. 枚举全部可查看图片的组件，动态过滤掉 OneBox 自身全部入口（含 release/debug 包）
        val allHandlers = queryViewHandlers(pm, baseIntent)
        val selfComponents = allHandlers
            .filter { isOneBoxPackage(it.activityInfo.packageName) }
            .map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
            .distinct()
        val externalHandlers = allHandlers
            .filterNot { isOneBoxPackage(it.activityInfo.packageName) }

        // 3. 仅剩单个外部应用或命中常见相册包时直接一步打开
        val preferredExternal = externalHandlers.singleOrNull()
            ?: externalHandlers.firstOrNull { handler ->
                val pkg = handler.activityInfo.packageName.lowercase(Locale.ROOT)
                pkg.contains("photos") || pkg.contains("gallery") || pkg.contains("album")
            }
        if (preferredExternal != null) {
            val directIntent = Intent(baseIntent).setComponent(
                ComponentName(
                    preferredExternal.activityInfo.packageName,
                    preferredExternal.activityInfo.name,
                ),
            )
            context.startActivity(directIntent)
            return@runCatching true
        }

        // 4. 兜底弹系统选择器并彻底排除 OneBox 自身所有组件
        val chooser = Intent.createChooser(baseIntent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (selfComponents.isNotEmpty()) {
                putParcelableArrayListExtra(
                    Intent.EXTRA_EXCLUDE_COMPONENTS,
                    ArrayList(selfComponents),
                )
            }
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    private fun resolveSystemGalleryPackage(pm: PackageManager): String? {
        val galleryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(
                galleryIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(galleryIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolved?.activityInfo?.packageName
    }

    private fun queryViewHandlers(pm: PackageManager, intent: Intent) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }

    private fun isOneBoxPackage(packageName: String): Boolean =
        packageName == context.packageName || packageName == "com.shifenmiao.app" || packageName == "com.shifenmiao.app.debug"

    private companion object {
        const val TAG = "SelfiePhotoStorage"
        const val SCREEN_ID = "SelfieLight"
    }
}
