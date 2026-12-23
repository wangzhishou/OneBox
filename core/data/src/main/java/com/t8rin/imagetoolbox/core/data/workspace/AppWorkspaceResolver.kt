/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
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

package com.t8rin.imagetoolbox.core.data.workspace

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.t8rin.imagetoolbox.core.data.utils.SafUriUtils
import com.t8rin.imagetoolbox.core.settings.domain.SettingsProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 解析并管理 App / AI Agent 的工作目录。
 *
 * 优先级：用户主动选择的激活工作目录（含 SAF tree URI） > 系统设置的 saveFolderUri > 默认 Documents/OneBox。
 * 同时负责持久化 READ/WRITE SAF 权限并统一校验目录读写权限状态。
 */
@Singleton
class AppWorkspaceResolver @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsProvider: SettingsProvider,
) {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _activeWorkspace = MutableStateFlow(buildActiveWorkspaceInfo())
    val activeWorkspace: StateFlow<ActiveWorkspaceInfo> = _activeWorkspace.asStateFlow()

    fun resolve(): AppWorkspaceRoot {
        val info = buildActiveWorkspaceInfo()
        val resolvedFile = info.filePath?.let { File(it) } ?: defaultWorkspaceRootFile()
        val description = when {
            info.needsPermission -> "Workspace requires SAF folder permission"
            info.isDefault -> "Default Documents/OneBox workspace"
            info.isSafTree -> "Authorized SAF workspace folder"
            else -> "Configured app workspace folder"
        }
        return AppWorkspaceRoot(
            name = APP_WORKSPACE_NAME,
            file = resolvedFile,
            description = description,
            uri = info.uri,
            isSafTree = info.isSafTree,
            isDefault = info.isDefault,
            hasReadAccess = info.hasReadAccess,
            hasWriteAccess = info.hasWriteAccess,
            needsPermission = info.needsPermission,
        )
    }

    fun defaultWorkspaceInfo(): ActiveWorkspaceInfo {
        val configuredUri = settingsProvider.settingsState.value.saveFolderUri
            ?.takeIf { it.isNotBlank() }
        if (configuredUri != null) {
            return inspectUri(configuredUri, isDefault = true)
        }
        val defaultFile = defaultWorkspaceRootFile()
        return inspectUri(Uri.fromFile(defaultFile).toString(), isDefault = true)
    }

    /**
     * 选择并持久化工作目录。若为 `content://` tree URI，会尝试持久化 READ + WRITE 权限。
     * 返回当前选定目录是否具备写入权限。
     */
    fun selectWorkspace(uri: Uri, takePersistablePermission: Boolean = true): Boolean {
        if (takePersistablePermission && uri.scheme == "content") {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }.recoverCatching {
                // 部分 DocumentProvider 仅支持只读持久化，兜底申请读权限
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        prefs.edit().putString(KEY_ACTIVE_WORKSPACE_URI, uri.toString()).apply()
        val updated = buildActiveWorkspaceInfo()
        _activeWorkspace.value = updated
        return updated.hasWriteAccess
    }

    fun resetToDefault() {
        prefs.edit().remove(KEY_ACTIVE_WORKSPACE_URI).apply()
        _activeWorkspace.value = buildActiveWorkspaceInfo()
    }

    fun refreshStatus() {
        _activeWorkspace.value = buildActiveWorkspaceInfo()
    }

    fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    fun isAppOwnedPath(file: File): Boolean {
        val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
        val roots = buildList {
            context.getExternalFilesDir(null)?.let { runCatching { it.canonicalPath }.getOrNull() }?.let(::add)
            context.filesDir?.let { runCatching { it.canonicalPath }.getOrNull() }?.let(::add)
            context.noBackupFilesDir?.let { runCatching { it.canonicalPath }.getOrNull() }?.let(::add)
            context.cacheDir?.let { runCatching { it.canonicalPath }.getOrNull() }?.let(::add)
            context.codeCacheDir?.let { runCatching { it.canonicalPath }.getOrNull() }?.let(::add)
            context.externalCacheDirs?.forEach { dir ->
                dir?.let { runCatching { it.canonicalPath }.getOrNull() }?.let(::add)
            }
        }
        return roots.any { root -> canonical == root || canonical.startsWith("$root/") }
    }

    fun hasPersistedSafPermission(treeUri: Uri, requireWrite: Boolean): Boolean {
        if (treeUri.scheme != "content") return false
        val persisted = context.contentResolver.persistedUriPermissions
        val targetTree = normalizeToTreeUriString(treeUri)
        return persisted.any { perm ->
            val permTree = normalizeToTreeUriString(perm.uri)
            val matches = perm.uri == treeUri || (targetTree != null && permTree == targetTree)
            matches && perm.isReadPermission && (!requireWrite || perm.isWritePermission)
        }
    }

    /**
     * 查找能够覆盖 [rawUriOrPath] 的已持久化 SAF tree URI。
     * 例如用户授权了 `Documents` 目录，AI 要操作 `Documents/OneBox/note.md` 时可自动命中该授权树。
     */
    fun findAuthorizedTreeUriFor(rawUriOrPath: String, requireWrite: Boolean): Uri? {
        val parsed = rawUriOrPath.toInputUri()
        if (parsed.scheme == "content" && DocumentsContract.isTreeUri(parsed)) {
            if (hasPersistedSafPermission(parsed, requireWrite)) return parsed
        }
        val targetFile = resolveUriToFile(rawUriOrPath) ?: return null
        val targetPath = runCatching { targetFile.canonicalPath }.getOrDefault(targetFile.absolutePath)

        val candidates = context.contentResolver.persistedUriPermissions
            .filter { perm ->
                perm.isReadPermission && (!requireWrite || perm.isWritePermission) &&
                    DocumentsContract.isTreeUri(perm.uri)
            }
            .mapNotNull { perm ->
                val treeFile = SafUriUtils.treeUriToFileUri(perm.uri)?.path?.let(::File) ?: return@mapNotNull null
                val treePath = runCatching { treeFile.canonicalPath }.getOrDefault(treeFile.absolutePath)
                if (targetPath == treePath || targetPath.startsWith(treePath.trimEnd(File.separatorChar) + File.separator)) {
                    perm.uri to treePath.length
                } else {
                    null
                }
            }
        // 选择路径最长（最具体）的已授权目录树
        return candidates.maxByOrNull { it.second }?.first
    }

    fun inspectUri(rawUri: String, isDefault: Boolean = false): ActiveWorkspaceInfo {
        val parsed = rawUri.toInputUri()
        val isSafTree = parsed.scheme == "content" && DocumentsContract.isTreeUri(parsed)
        val localFile = resolveUriToFile(rawUri)
        val filePath = localFile?.let { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
        val displayPath = formatDisplayPath(parsed, localFile)
        val displayName = formatDisplayName(parsed, localFile, displayPath)

        val allFiles = hasAllFilesAccess()
        val appOwned = localFile != null && isAppOwnedPath(localFile)
        val safRead = findAuthorizedTreeUriFor(rawUri, requireWrite = false) != null
        val safWrite = findAuthorizedTreeUriFor(rawUri, requireWrite = true) != null

        val hasReadAccess = when {
            allFiles || appOwned -> true
            safRead -> true
            isSafTree -> hasPersistedSafPermission(parsed, requireWrite = false)
            localFile != null -> localFile.exists() && localFile.canRead()
            else -> false
        }
        val hasWriteAccess = when {
            allFiles || appOwned -> true
            safWrite -> true
            isSafTree -> hasPersistedSafPermission(parsed, requireWrite = true)
            localFile != null -> (localFile.exists() && localFile.canWrite()) ||
                (localFile.parentFile?.canWrite() == true)
            else -> false
        }

        return ActiveWorkspaceInfo(
            uri = rawUri,
            displayName = displayName,
            displayPath = displayPath,
            filePath = filePath,
            isDefault = isDefault,
            isSafTree = isSafTree,
            hasReadAccess = hasReadAccess,
            hasWriteAccess = hasWriteAccess,
            needsPermission = !hasWriteAccess,
        )
    }

    fun checkAccess(rawUriOrPath: String, requireWrite: Boolean): WorkspaceAccessCheck {
        val localFile = resolveUriToFile(rawUriOrPath)
        val allFiles = hasAllFilesAccess()
        val appOwned = localFile != null && isAppOwnedPath(localFile)
        if (allFiles || appOwned) {
            return WorkspaceAccessCheck.DirectFileAccess(localFile ?: defaultWorkspaceRootFile())
        }
        val directWritable = localFile != null && (
            (localFile.exists() && localFile.canWrite()) ||
                (!localFile.exists() && localFile.parentFile?.canWrite() == true)
            )
        val directReadable = localFile != null && localFile.exists() && localFile.canRead()
        if ((!requireWrite && directReadable) || (requireWrite && directWritable)) {
            return WorkspaceAccessCheck.DirectFileAccess(localFile!!)
        }
        val authorizedTree = findAuthorizedTreeUriFor(rawUriOrPath, requireWrite)
        if (authorizedTree != null) {
            return WorkspaceAccessCheck.SafTreeAccess(
                treeUri = authorizedTree,
                targetFile = localFile,
            )
        }
        return WorkspaceAccessCheck.PermissionDenied(
            displayPath = localFile?.let { formatDisplayPath(Uri.fromFile(it), it) } ?: rawUriOrPath,
            requireWrite = requireWrite,
        )
    }

    private fun buildActiveWorkspaceInfo(): ActiveWorkspaceInfo {
        val savedUri = prefs.getString(KEY_ACTIVE_WORKSPACE_URI, null)?.takeIf { it.isNotBlank() }
        if (savedUri != null) {
            val defaultInfo = defaultWorkspaceInfo()
            return inspectUri(savedUri, isDefault = savedUri == defaultInfo.uri)
        }
        return defaultWorkspaceInfo()
    }

    private fun resolveUriToFile(rawUri: String): File? {
        return runCatching {
            val parsed = rawUri.toInputUri()
            val localUri = when (parsed.scheme) {
                null, "", "file" -> parsed
                "content" -> SafUriUtils.treeUriToFileUri(parsed)
                    ?: SafUriUtils.documentUriToFileUri(parsed)
                else -> null
            } ?: return null
            val path = localUri.path ?: return null
            File(path).canonicalFile
        }.getOrNull()
    }

    private fun normalizeToTreeUriString(uri: Uri): String? {
        return runCatching {
            if (DocumentsContract.isTreeUri(uri)) {
                val treeId = DocumentsContract.getTreeDocumentId(uri)
                DocumentsContract.buildTreeDocumentUri(uri.authority, treeId).toString()
            } else {
                null
            }
        }.getOrNull()
    }

    private fun formatDisplayPath(uri: Uri, localFile: File?): String {
        val primaryRoot = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
        val path = localFile?.absolutePath ?: runCatching {
            if (uri.scheme == "content" && DocumentsContract.isTreeUri(uri)) {
                val docId = DocumentsContract.getTreeDocumentId(uri)
                docId.substringAfter(':', docId)
            } else {
                uri.path.orEmpty()
            }
        }.getOrDefault("")
        return when {
            path == primaryRoot -> "Internal Storage"
            path.startsWith("$primaryRoot/") -> path.removePrefix("$primaryRoot/")
            path.isNotBlank() -> path
            else -> uri.toString()
        }
    }

    private fun formatDisplayName(uri: Uri, localFile: File?, displayPath: String): String {
        localFile?.name?.takeIf { it.isNotBlank() }?.let { return it }
        return displayPath.trimEnd('/').substringAfterLast('/').ifBlank {
            uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/').orEmpty()
                .ifBlank { DEFAULT_WORKSPACE_FOLDER_NAME }
        }
    }

    @Suppress("DEPRECATION")
    private fun defaultWorkspaceRootFile(): File {
        return File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            DEFAULT_WORKSPACE_FOLDER_NAME,
        ).canonicalFile
    }

    private fun String.toInputUri() = toUri().let { uri ->
        if (uri.scheme.isNullOrBlank()) Uri.fromFile(File(this)) else uri
    }

    companion object {
        private const val PREFS_NAME = "ai_workspace_prefs"
        private const val KEY_ACTIVE_WORKSPACE_URI = "active_workspace_uri"
        private const val APP_WORKSPACE_NAME = "app_workspace"
        private const val DEFAULT_WORKSPACE_FOLDER_NAME = "OneBox"
    }
}

data class AppWorkspaceRoot(
    val name: String,
    val file: File,
    val description: String,
    val uri: String = Uri.fromFile(file).toString(),
    val isSafTree: Boolean = false,
    val isDefault: Boolean = true,
    val hasReadAccess: Boolean = true,
    val hasWriteAccess: Boolean = true,
    val needsPermission: Boolean = false,
)

data class ActiveWorkspaceInfo(
    val uri: String,
    val displayName: String,
    val displayPath: String,
    val filePath: String?,
    val isDefault: Boolean,
    val isSafTree: Boolean,
    val hasReadAccess: Boolean,
    val hasWriteAccess: Boolean,
    val needsPermission: Boolean,
)

sealed interface WorkspaceAccessCheck {
    data class DirectFileAccess(val file: File) : WorkspaceAccessCheck
    data class SafTreeAccess(val treeUri: Uri, val targetFile: File?) : WorkspaceAccessCheck
    data class PermissionDenied(
        val displayPath: String,
        val requireWrite: Boolean,
    ) : WorkspaceAccessCheck
}
