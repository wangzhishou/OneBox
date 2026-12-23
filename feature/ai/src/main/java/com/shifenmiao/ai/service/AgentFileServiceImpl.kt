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

package com.shifenmiao.ai.service

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.shifenmiao.base.utils.FileUtils
import com.shifenmiao.model.file.AgentApplyRangePatchData
import com.shifenmiao.model.file.AgentApplyRangePatchParams
import com.shifenmiao.model.file.AgentApplyTextPatchData
import com.shifenmiao.model.file.AgentApplyTextPatchParams
import com.shifenmiao.model.file.AgentBatchRenameData
import com.shifenmiao.model.file.AgentBatchRenameItemData
import com.shifenmiao.model.file.AgentBatchRenameParams
import com.shifenmiao.model.file.AgentBrowseFilesData
import com.shifenmiao.model.file.AgentBrowseFilesParams
import com.shifenmiao.model.file.AgentEditFileData
import com.shifenmiao.model.file.AgentEditFileParams
import com.shifenmiao.model.file.AgentFileContextLine
import com.shifenmiao.model.file.AgentFileContextRange
import com.shifenmiao.model.file.AgentFileItem
import com.shifenmiao.model.file.AgentFileLine
import com.shifenmiao.model.file.AgentFileOperationResult
import com.shifenmiao.model.file.AgentFileSearchMatch
import com.shifenmiao.model.file.AgentFileService
import com.shifenmiao.model.file.AgentGlobFileMatch
import com.shifenmiao.model.file.AgentGlobFilesData
import com.shifenmiao.model.file.AgentGlobFilesParams
import com.shifenmiao.model.file.AgentGrepFileMatch
import com.shifenmiao.model.file.AgentGrepFilesData
import com.shifenmiao.model.file.AgentGrepFilesParams
import com.shifenmiao.model.file.AgentLocateFileData
import com.shifenmiao.model.file.AgentManageFileData
import com.shifenmiao.model.file.AgentManageFileParams
import com.shifenmiao.model.file.AgentReadFileData
import com.shifenmiao.model.file.AgentReadFileParams
import com.shifenmiao.model.file.AgentReadMultipleFilesData
import com.shifenmiao.model.file.AgentReadMultipleFilesItemData
import com.shifenmiao.model.file.AgentReadMultipleFilesParams
import com.shifenmiao.model.file.AgentSearchContextData
import com.shifenmiao.model.file.AgentSearchContextParams
import com.shifenmiao.model.file.AgentSearchFileData
import com.shifenmiao.model.file.AgentSearchFileParams
import com.shifenmiao.model.file.AgentStatFileData
import com.shifenmiao.model.file.AgentUnzipFileData
import com.shifenmiao.model.file.AgentUnzipFileItem
import com.shifenmiao.model.file.AgentUnzipFileParams
import com.shifenmiao.model.file.AgentWorkspaceRootItem
import com.shifenmiao.model.file.AgentWorkspaceRootsData
import com.t8rin.imagetoolbox.core.data.utils.SafUriUtils
import com.t8rin.imagetoolbox.core.data.workspace.AppWorkspaceResolver
import com.t8rin.imagetoolbox.core.data.workspace.WorkspaceAccessCheck
import com.wanbaohe.file.browser.model.FileItem
import com.wanbaohe.file.browser.rename.BatchRenameEngine
import com.wanbaohe.file.browser.rename.BatchRenameExecutor
import com.wanbaohe.file.browser.rename.BatchRenameRule
import com.wanbaohe.file.browser.rename.BatchRenameSource
import com.wanbaohe.file.browser.rename.CaseTransform
import com.wanbaohe.file.browser.rename.ConflictPolicy
import com.wanbaohe.file.browser.rename.ExtensionMode
import com.wanbaohe.file.browser.rename.MatchMode
import com.wanbaohe.file.browser.rename.SequencePosition
import com.wanbaohe.file.browser.utils.FileHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.regex.Pattern
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AgentFileServiceImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fileHelper: FileHelper,
    private val batchRenameExecutor: BatchRenameExecutor,
    private val appWorkspaceResolver: AppWorkspaceResolver,
) : AgentFileService {

    override suspend fun workspaceRoots(): AgentFileOperationResult<AgentWorkspaceRootsData> {
        return withContext(Dispatchers.IO) {
            val workspaceRoot = appWorkspaceResolver.resolve()
            val roots = listOf(workspaceRoot)

            AgentFileOperationResult.Success(
                AgentWorkspaceRootsData(
                    returnedCount = roots.size,
                    items = roots.map { root ->
                        AgentWorkspaceRootItem(
                            name = root.name,
                            uri = root.uri,
                            displayPath = root.file.absolutePath,
                            exists = root.file.exists() || (root.isSafTree && root.hasReadAccess),
                            writable = root.hasWriteAccess,
                            description = root.description,
                        )
                    },
                )
            )
        }
    }

    override suspend fun browseFiles(params: AgentBrowseFilesParams): AgentFileOperationResult<AgentBrowseFilesData> {
        return withContext(Dispatchers.IO) {
            val rawTarget = resolveTargetUriOrDefault(params.directoryUri)
            when (val access = checkPathAccess(rawTarget, requireWrite = false)) {
                is WorkspaceAccessCheck.PermissionDenied -> {
                    return@withContext errorResult(permissionDeniedMessage(access))
                }

                is WorkspaceAccessCheck.DirectFileAccess -> {
                    val directoryFile = access.file.takeIf { !it.exists() || it.isDirectory }
                        ?: return@withContext errorResult("Target is not a directory: ${access.file.absolutePath}")
                    val directoryUri = directoryFile.toFileUri()
                    val items = fileHelper.loadFilesFromUri(directoryUri).getOrElse {
                        return@withContext errorResult(it.message ?: "Unable to browse directory")
                    }
                    val filteredItems = items
                        .filter { (it.isDirectory && params.includeDirectories) || (!it.isDirectory && params.includeFiles) }
                        .sortedWith(
                            compareByDescending<FileItem> { it.isDirectory }
                                .thenBy { it.name.lowercase(Locale.getDefault()) }
                        )
                        .take(params.limit.coerceIn(1, 100))

                    AgentFileOperationResult.Success(
                        AgentBrowseFilesData(
                            directoryUri = directoryUri.toString(),
                            displayPath = directoryFile.absolutePath,
                            parentDirectoryUri = directoryFile.parentFile?.toFileUriString(),
                            returnedCount = filteredItems.size,
                            items = filteredItems.map { it.toPayload() },
                        )
                    )
                }

                is WorkspaceAccessCheck.SafTreeAccess -> {
                    val children = SafAgentFileHelper.listChildren(context, access.treeUri, access.targetFile)
                        ?: return@withContext errorResult(
                            "Unable to browse authorized SAF directory: ${SafAgentFileHelper.displayPathOf(access.treeUri, access.targetFile)}"
                        )
                    val filtered = children
                        .filter { (it.isDirectory && params.includeDirectories) || (!it.isDirectory && params.includeFiles) }
                        .sortedWith(
                            compareByDescending<DocumentFile> { it.isDirectory }
                                .thenBy { (it.name ?: "").lowercase(Locale.getDefault()) }
                        )
                        .take(params.limit.coerceIn(1, 100))
                    val displayPath = SafAgentFileHelper.displayPathOf(access.treeUri, access.targetFile)
                    val directoryUriString = access.targetFile?.toFileUriString() ?: access.treeUri.toString()
                    val parentDirUri = access.targetFile?.parentFile?.toFileUriString()
                    AgentFileOperationResult.Success(
                        AgentBrowseFilesData(
                            directoryUri = directoryUriString,
                            displayPath = displayPath,
                            parentDirectoryUri = parentDirUri,
                            returnedCount = filtered.size,
                            items = filtered.map { doc ->
                                val itemFile = access.targetFile?.let { File(it, doc.name.orEmpty()) }
                                doc.toAgentFileItem(itemFile)
                            },
                        )
                    )
                }
            }
        }
    }

    override suspend fun locateFile(targetUri: String): AgentFileOperationResult<AgentLocateFileData> {
        return withContext(Dispatchers.IO) {
            when (val access = checkPathAccess(targetUri, requireWrite = false)) {
                is WorkspaceAccessCheck.PermissionDenied -> {
                    return@withContext errorResult(permissionDeniedMessage(access))
                }

                is WorkspaceAccessCheck.DirectFileAccess -> {
                    val targetFile = access.file.takeIf { it.exists() }
                        ?: return@withContext errorResult("Target does not exist: ${access.file.absolutePath}")
                    val directoryFile = if (targetFile.isDirectory) targetFile else targetFile.parentFile ?: targetFile
                    AgentFileOperationResult.Success(
                        AgentLocateFileData(
                            targetUri = targetFile.toFileUriString(),
                            fileName = targetFile.name,
                            directoryUri = directoryFile.toFileUriString(),
                            displayPath = directoryFile.absolutePath,
                            parentDirectoryUri = directoryFile.parentFile?.toFileUriString(),
                        )
                    )
                }

                is WorkspaceAccessCheck.SafTreeAccess -> {
                    val doc = SafAgentFileHelper.resolveDocument(context, access.treeUri, access.targetFile)
                        ?: return@withContext errorResult("Target does not exist in authorized SAF folder")
                    val targetFile = access.targetFile
                    val dirFile = if (doc.isDirectory) targetFile else targetFile?.parentFile
                    AgentFileOperationResult.Success(
                        AgentLocateFileData(
                            targetUri = targetFile?.toFileUriString() ?: doc.uri.toString(),
                            fileName = doc.name.orEmpty(),
                            directoryUri = dirFile?.toFileUriString() ?: access.treeUri.toString(),
                            displayPath = SafAgentFileHelper.displayPathOf(access.treeUri, dirFile),
                            parentDirectoryUri = dirFile?.parentFile?.toFileUriString(),
                        )
                    )
                }
            }
        }
    }

    override suspend fun globFiles(params: AgentGlobFilesParams): AgentFileOperationResult<AgentGlobFilesData> {
        return withContext(Dispatchers.IO) {
            val rawTarget = resolveTargetUriOrDefault(params.directoryUri)
            val regex = runCatching {
                Pattern.compile(globToRegex(params.globPattern))
            }.getOrElse {
                return@withContext errorResult(it.message ?: "Invalid glob pattern")
            }
            val limit = params.maxResults.coerceIn(1, 2000)

            when (val access = checkPathAccess(rawTarget, requireWrite = false)) {
                is WorkspaceAccessCheck.PermissionDenied -> {
                    return@withContext errorResult(permissionDeniedMessage(access))
                }

                is WorkspaceAccessCheck.DirectFileAccess -> {
                    val root = access.file
                    if (!root.exists()) return@withContext errorResult("Directory does not exist")
                    if (!root.isDirectory) return@withContext errorResult("Target is not a directory")
                    val matches = mutableListOf<AgentGlobFileMatch>()
                    var truncated = false
                    root.walkTopDown().drop(1).forEach { file ->
                        val relativePath = file.relativeTo(root).invariantSeparatorsPath
                        val isIncluded = (file.isDirectory && params.includeDirectories) || (!file.isDirectory && params.includeFiles)
                        if (isIncluded && regex.matcher(relativePath).matches()) {
                            if (matches.size >= limit) {
                                truncated = true
                                return@forEach
                            }
                            matches += AgentGlobFileMatch(
                                uri = file.toFileUriString(),
                                path = file.absolutePath,
                                relativePath = relativePath,
                                isDirectory = file.isDirectory,
                            )
                        }
                    }
                    AgentFileOperationResult.Success(
                        AgentGlobFilesData(
                            directoryUri = root.toFileUriString(),
                            displayPath = root.absolutePath,
                            globPattern = params.globPattern,
                            returnedCount = matches.size,
                            truncated = truncated,
                            matches = matches,
                        )
                    )
                }

                is WorkspaceAccessCheck.SafTreeAccess -> {
                    val rootDoc = SafAgentFileHelper.resolveDocument(context, access.treeUri, access.targetFile)
                        ?: return@withContext errorResult("Directory does not exist in authorized SAF folder")
                    if (!rootDoc.isDirectory) return@withContext errorResult("Target is not a directory")
                    val rootDisplay = SafAgentFileHelper.displayPathOf(access.treeUri, access.targetFile)
                    val matches = mutableListOf<AgentGlobFileMatch>()
                    var truncated = false

                    fun walk(doc: DocumentFile, prefix: String, fileCursor: File?) {
                        if (truncated) return
                        doc.listFiles().forEach { child ->
                            if (truncated) return@forEach
                            val name = child.name ?: return@forEach
                            val relativePath = if (prefix.isEmpty()) name else "$prefix/$name"
                            val childFile = fileCursor?.let { File(it, name) }
                            val isIncluded = (child.isDirectory && params.includeDirectories) ||
                                (!child.isDirectory && params.includeFiles)
                            if (isIncluded && regex.matcher(relativePath).matches()) {
                                if (matches.size >= limit) {
                                    truncated = true
                                    return@forEach
                                }
                                matches += AgentGlobFileMatch(
                                    uri = childFile?.toFileUriString() ?: child.uri.toString(),
                                    path = childFile?.absolutePath ?: relativePath,
                                    relativePath = relativePath,
                                    isDirectory = child.isDirectory,
                                )
                            }
                            if (child.isDirectory) {
                                walk(child, relativePath, childFile)
                            }
                        }
                    }

                    walk(rootDoc, "", access.targetFile)
                    AgentFileOperationResult.Success(
                        AgentGlobFilesData(
                            directoryUri = access.targetFile?.toFileUriString() ?: access.treeUri.toString(),
                            displayPath = rootDisplay,
                            globPattern = params.globPattern,
                            returnedCount = matches.size,
                            truncated = truncated,
                            matches = matches,
                        )
                    )
                }
            }
        }
    }

    override suspend fun grepFiles(params: AgentGrepFilesParams): AgentFileOperationResult<AgentGrepFilesData> {
        return withContext(Dispatchers.IO) {
            if (params.query.isBlank()) return@withContext errorResult("query is blank")
            val rawTarget = resolveTargetUriOrDefault(params.directoryUri)

            val globMatcher = params.globPattern?.takeIf { it.isNotBlank() }?.let {
                runCatching { Pattern.compile(globToRegex(it)) }.getOrElse { error ->
                    return@withContext errorResult(error.message ?: "Invalid glob pattern")
                }
            }
            val regex = if (params.isRegex) {
                runCatching {
                    Pattern.compile(
                        params.query,
                        if (params.caseSensitive) 0 else Pattern.CASE_INSENSITIVE,
                    )
                }.getOrElse { error ->
                    return@withContext errorResult(error.message ?: "Invalid regex pattern")
                }
            } else {
                null
            }
            val keyword = if (params.caseSensitive) params.query else params.query.lowercase()
            val limit = params.maxMatches.coerceIn(1, 5000)

            when (val access = checkPathAccess(rawTarget, requireWrite = false)) {
                is WorkspaceAccessCheck.PermissionDenied -> {
                    return@withContext errorResult(permissionDeniedMessage(access))
                }

                is WorkspaceAccessCheck.DirectFileAccess -> {
                    val root = access.file
                    if (!root.exists()) return@withContext errorResult("Directory does not exist")
                    if (!root.isDirectory) return@withContext errorResult("Target is not a directory")
                    val matches = mutableListOf<AgentGrepFileMatch>()
                    var scannedFiles = 0
                    var totalMatches = 0
                    var truncated = false

                    root.walkTopDown().filter { it.isFile }.forEach { file ->
                        if (truncated) return@forEach
                        val relativePath = file.relativeTo(root).invariantSeparatorsPath
                        if (globMatcher != null && !globMatcher.matcher(relativePath).matches()) return@forEach
                        val sample = runCatching {
                            file.inputStream().use { input -> input.readSampleBytes(TEXT_SAMPLE_BYTES) }
                        }.getOrNull() ?: return@forEach
                        if (!looksLikeText(sample, guessMimeType(file))) return@forEach
                        scannedFiles += 1
                        val lines = runCatching { file.readText(Charsets.UTF_8).toLineList() }.getOrNull() ?: return@forEach
                        lines.forEachIndexed { index, line ->
                            val isMatch = if (regex != null) {
                                regex.matcher(line).find()
                            } else {
                                val candidate = if (params.caseSensitive) line else line.lowercase()
                                candidate.contains(keyword)
                            }
                            if (isMatch) {
                                totalMatches += 1
                                if (matches.size < limit) {
                                    matches += AgentGrepFileMatch(
                                        fileUri = file.toFileUriString(),
                                        displayPath = file.absolutePath,
                                        relativePath = relativePath,
                                        lineNumber = index + 1,
                                        line = line.take(500),
                                    )
                                } else {
                                    truncated = true
                                }
                            }
                        }
                    }

                    AgentFileOperationResult.Success(
                        AgentGrepFilesData(
                            directoryUri = root.toFileUriString(),
                            displayPath = root.absolutePath,
                            query = params.query,
                            isRegex = params.isRegex,
                            caseSensitive = params.caseSensitive,
                            scannedFiles = scannedFiles,
                            totalMatches = totalMatches,
                            returnedMatches = matches.size,
                            truncated = truncated,
                            matches = matches,
                        )
                    )
                }

                is WorkspaceAccessCheck.SafTreeAccess -> {
                    val rootDoc = SafAgentFileHelper.resolveDocument(context, access.treeUri, access.targetFile)
                        ?: return@withContext errorResult("Directory does not exist in authorized SAF folder")
                    if (!rootDoc.isDirectory) return@withContext errorResult("Target is not a directory")
                    val rootDisplay = SafAgentFileHelper.displayPathOf(access.treeUri, access.targetFile)
                    val matches = mutableListOf<AgentGrepFileMatch>()
                    var scannedFiles = 0
                    var totalMatches = 0
                    var truncated = false

                    fun walk(doc: DocumentFile, prefix: String, fileCursor: File?) {
                        if (truncated) return
                        doc.listFiles().forEach { child ->
                            if (truncated) return@forEach
                            val name = child.name ?: return@forEach
                            val relativePath = if (prefix.isEmpty()) name else "$prefix/$name"
                            val childFile = fileCursor?.let { File(it, name) }
                            if (child.isDirectory) {
                                walk(child, relativePath, childFile)
                                return@forEach
                            }
                            if (globMatcher != null && !globMatcher.matcher(relativePath).matches()) return@forEach
                            val sample = runCatching {
                                context.contentResolver.openInputStream(child.uri)?.use { input ->
                                    input.readSampleBytes(TEXT_SAMPLE_BYTES)
                                }
                            }.getOrNull() ?: return@forEach
                            val mimeType = child.type ?: childFile?.let(::guessMimeType)
                            if (!looksLikeText(sample, mimeType)) return@forEach
                            scannedFiles += 1
                            val text = SafAgentFileHelper.readText(context, child) ?: return@forEach
                            text.toLineList().forEachIndexed { index, line ->
                                val isMatch = if (regex != null) {
                                    regex.matcher(line).find()
                                } else {
                                    val candidate = if (params.caseSensitive) line else line.lowercase()
                                    candidate.contains(keyword)
                                }
                                if (isMatch) {
                                    totalMatches += 1
                                    if (matches.size < limit) {
                                        matches += AgentGrepFileMatch(
                                            fileUri = childFile?.toFileUriString() ?: child.uri.toString(),
                                            displayPath = childFile?.absolutePath ?: relativePath,
                                            relativePath = relativePath,
                                            lineNumber = index + 1,
                                            line = line.take(500),
                                        )
                                    } else {
                                        truncated = true
                                    }
                                }
                            }
                        }
                    }

                    walk(rootDoc, "", access.targetFile)
                    AgentFileOperationResult.Success(
                        AgentGrepFilesData(
                            directoryUri = access.targetFile?.toFileUriString() ?: access.treeUri.toString(),
                            displayPath = rootDisplay,
                            query = params.query,
                            isRegex = params.isRegex,
                            caseSensitive = params.caseSensitive,
                            scannedFiles = scannedFiles,
                            totalMatches = totalMatches,
                            returnedMatches = matches.size,
                            truncated = truncated,
                            matches = matches,
                        )
                    )
                }
            }
        }
    }

    override suspend fun statFile(targetUri: String): AgentFileOperationResult<AgentStatFileData> {
        return withContext(Dispatchers.IO) {
            when (val access = checkPathAccess(targetUri, requireWrite = false)) {
                is WorkspaceAccessCheck.PermissionDenied -> {
                    return@withContext errorResult(permissionDeniedMessage(access))
                }

                is WorkspaceAccessCheck.DirectFileAccess -> {
                    val file = access.file
                    val exists = file.exists()
                    val isDirectory = exists && file.isDirectory
                    val sizeBytes = if (exists && !isDirectory) file.length() else 0L
                    AgentFileOperationResult.Success(
                        AgentStatFileData(
                            fileUri = file.toFileUriString(),
                            displayPath = file.absolutePath,
                            parentDirectoryUri = file.parentFile?.toFileUriString(),
                            name = file.name,
                            exists = exists,
                            isDirectory = isDirectory,
                            sizeBytes = sizeBytes,
                            formattedSize = formatSize(sizeBytes),
                            mimeType = guessMimeType(file),
                            lastModified = timestampFormatter.format(file.lastModified()),
                        )
                    )
                }

                is WorkspaceAccessCheck.SafTreeAccess -> {
                    val doc = SafAgentFileHelper.resolveDocument(context, access.treeUri, access.targetFile)
                    val targetFile = access.targetFile
                    val exists = doc != null && doc.exists()
                    val isDirectory = exists && doc!!.isDirectory
                    val sizeBytes = if (exists && !isDirectory) doc!!.length() else 0L
                    val name = doc?.name ?: targetFile?.name.orEmpty()
                    AgentFileOperationResult.Success(
                        AgentStatFileData(
                            fileUri = targetFile?.toFileUriString() ?: doc?.uri?.toString() ?: targetUri,
                            displayPath = SafAgentFileHelper.displayPathOf(access.treeUri, targetFile),
                            parentDirectoryUri = targetFile?.parentFile?.toFileUriString(),
                            name = name,
                            exists = exists,
                            isDirectory = isDirectory,
                            sizeBytes = sizeBytes,
                            formattedSize = formatSize(sizeBytes),
                            mimeType = doc?.type ?: targetFile?.let(::guessMimeType),
                            lastModified = timestampFormatter.format(doc?.lastModified() ?: 0L),
                        )
                    )
                }
            }
        }
    }

    override suspend fun readFile(params: AgentReadFileParams): AgentFileOperationResult<AgentReadFileData> {
        return withTextContent(params.fileUri, requireWrite = false) { handle ->
            val snapshot = buildReadSnapshot(
                lines = handle.lines,
                startLine = params.startLine,
                endLine = params.endLine,
                maxLength = params.maxLength,
            )
            AgentFileOperationResult.Success(
                AgentReadFileData(
                    fileUri = handle.fileUri,
                    displayPath = handle.displayPath,
                    mimeType = handle.mimeType,
                    totalLines = snapshot.totalLines,
                    startLine = snapshot.startLine,
                    endLine = snapshot.endLine,
                    returnedLineCount = snapshot.returnedLineCount,
                    totalCharacters = snapshot.totalCharacters,
                    isTruncated = snapshot.isTruncated,
                    lines = snapshot.lines,
                )
            )
        }
    }

    override suspend fun readMultipleFiles(params: AgentReadMultipleFilesParams): AgentFileOperationResult<AgentReadMultipleFilesData> {
        if (params.files.isEmpty()) return errorResult("files is empty")
        val maxLength = params.maxLengthPerFile.coerceAtLeast(1)
        val items = mutableListOf<AgentReadMultipleFilesItemData>()
        params.files.forEachIndexed { index, item ->
            val result = withTextContent(item.fileUri, requireWrite = false) { handle ->
                val snapshot = buildReadSnapshot(
                    lines = handle.lines,
                    startLine = item.startLine,
                    endLine = item.endLine,
                    maxLength = maxLength,
                )
                AgentFileOperationResult.Success(
                    AgentReadMultipleFilesItemData(
                        fileUri = handle.fileUri,
                        displayPath = handle.displayPath,
                        mimeType = handle.mimeType,
                        totalLines = snapshot.totalLines,
                        startLine = snapshot.startLine,
                        endLine = snapshot.endLine,
                        returnedLineCount = snapshot.returnedLineCount,
                        totalCharacters = snapshot.totalCharacters,
                        isTruncated = snapshot.isTruncated,
                        lines = snapshot.lines,
                    )
                )
            }
            when (result) {
                is AgentFileOperationResult.Success -> items += result.data
                is AgentFileOperationResult.Error -> return errorResult("File ${index + 1}: ${result.message}")
            }
        }
        return AgentFileOperationResult.Success(
            AgentReadMultipleFilesData(
                returnedCount = items.size,
                items = items,
            )
        )
    }

    override suspend fun searchInFile(params: AgentSearchFileParams): AgentFileOperationResult<AgentSearchFileData> {
        if (params.keyword.isBlank()) return errorResult("keyword is blank")
        return withTextContent(params.fileUri, requireWrite = false) { handle ->
            val matches = findMatches(
                lines = handle.lines,
                keyword = params.keyword,
                caseSensitive = params.caseSensitive,
            )
            val returnedMatches = matches.take(params.maxMatches.coerceIn(1, 100))
            AgentFileOperationResult.Success(
                AgentSearchFileData(
                    fileUri = handle.fileUri,
                    displayPath = handle.displayPath,
                    keyword = params.keyword,
                    caseSensitive = params.caseSensitive,
                    totalLines = handle.lines.size,
                    totalMatches = matches.size,
                    returnedMatches = returnedMatches.size,
                    matches = returnedMatches.map { match ->
                        AgentFileSearchMatch(
                            lineNumber = match.lineNumber,
                            line = match.content,
                        )
                    },
                )
            )
        }
    }

    override suspend fun readSearchContext(params: AgentSearchContextParams): AgentFileOperationResult<AgentSearchContextData> {
        if (params.keyword.isBlank()) return errorResult("keyword is blank")
        return withTextContent(params.fileUri, requireWrite = false) { handle ->
            val matches = findMatches(
                lines = handle.lines,
                keyword = params.keyword,
                caseSensitive = params.caseSensitive,
            )
            val limitedMatches = matches.take(params.maxMatches.coerceIn(1, 100))
            val ranges = mergeRanges(
                ranges = limitedMatches.map { match ->
                    val start = (match.lineNumber - params.contextLines.coerceAtLeast(0)).coerceAtLeast(1)
                    val end = (match.lineNumber + params.contextLines.coerceAtLeast(0)).coerceAtMost(handle.lines.size)
                    start..end
                }
            )
            val highlightedLines = limitedMatches.mapTo(mutableSetOf()) { it.lineNumber }

            AgentFileOperationResult.Success(
                AgentSearchContextData(
                    fileUri = handle.fileUri,
                    displayPath = handle.displayPath,
                    keyword = params.keyword,
                    caseSensitive = params.caseSensitive,
                    totalLines = handle.lines.size,
                    totalMatches = matches.size,
                    returnedMatches = limitedMatches.size,
                    ranges = ranges.map { range ->
                        AgentFileContextRange(
                            startLine = range.first,
                            endLine = range.last,
                            lines = range.map { lineNumber ->
                                AgentFileContextLine(
                                    lineNumber = lineNumber,
                                    content = handle.lines[lineNumber - 1],
                                    isMatch = highlightedLines.contains(lineNumber),
                                )
                            },
                        )
                    },
                )
            )
        }
    }

    override suspend fun editFile(params: AgentEditFileParams): AgentFileOperationResult<AgentEditFileData> {
        if (params.action.isBlank()) return errorResult("action is blank")
        return withTextContent(params.fileUri, requireWrite = true) { handle ->
            val originalText = handle.text
            val lineSeparator = detectLineSeparator(originalText)
            val result = when (params.action) {
                "replace_text" -> replaceText(
                    originalText = originalText,
                    oldText = params.oldText,
                    newText = params.newText,
                    replaceAll = params.replaceAll,
                )

                "replace_lines" -> replaceLines(
                    originalText = originalText,
                    newText = params.newText,
                    startLine = params.startLine,
                    endLine = params.endLine,
                    lineSeparator = lineSeparator,
                )

                "insert_before_line" -> insertAtLine(
                    originalText = originalText,
                    newText = params.newText,
                    line = params.line,
                    insertAfter = false,
                    lineSeparator = lineSeparator,
                )

                "insert_after_line" -> insertAtLine(
                    originalText = originalText,
                    newText = params.newText,
                    line = params.line,
                    insertAfter = true,
                    lineSeparator = lineSeparator,
                )

                "append" -> appendOrPrepend(
                    originalText = originalText,
                    newText = params.newText,
                    append = true,
                )

                "prepend" -> appendOrPrepend(
                    originalText = originalText,
                    newText = params.newText,
                    append = false,
                )

                else -> return@withTextContent errorResult("Unsupported edit action: ${params.action}")
            }

            when (result) {
                is EditResult.Error -> result.toOperationError()
                is EditResult.Success -> {
                    if (!handle.writer(result.updatedText)) {
                        return@withTextContent errorResult("Unable to write updated file content")
                    }
                    AgentFileOperationResult.Success(
                        AgentEditFileData(
                            action = params.action,
                            fileUri = handle.fileUri,
                            displayPath = handle.displayPath,
                            parentDirectoryUri = handle.parentDirectoryUri,
                            replacedCount = result.replacedCount,
                            startLine = params.startLine,
                            endLine = params.endLine,
                            line = params.line,
                            preview = result.preview.take(500),
                        )
                    )
                }
            }
        }
    }

    override suspend fun applyTextPatch(params: AgentApplyTextPatchParams): AgentFileOperationResult<AgentApplyTextPatchData> {
        if (params.hunks.isEmpty()) return errorResult("hunks is empty")
        return withTextContent(params.fileUri, requireWrite = true) { handle ->
            var content = handle.text
            var appliedHunks = 0
            var replacementCount = 0
            params.hunks.forEachIndexed { index, hunk ->
                if (hunk.oldText.isEmpty()) {
                    return@withTextContent errorResult("Hunk ${index + 1} oldText is blank")
                }
                val occurrences = content.windowed(
                    size = hunk.oldText.length,
                    step = 1,
                    partialWindows = false,
                ).count { it == hunk.oldText }
                if (occurrences == 0) {
                    return@withTextContent errorResult("Hunk ${index + 1} oldText not found")
                }
                content = if (hunk.replaceAll) {
                    content.replace(hunk.oldText, hunk.newText)
                } else {
                    content.replaceFirst(hunk.oldText, hunk.newText)
                }
                appliedHunks += 1
                replacementCount += if (hunk.replaceAll) occurrences else 1
            }
            if (!handle.writer(content)) {
                return@withTextContent errorResult("Unable to write patched file content")
            }
            AgentFileOperationResult.Success(
                AgentApplyTextPatchData(
                    fileUri = handle.fileUri,
                    displayPath = handle.displayPath,
                    parentDirectoryUri = handle.parentDirectoryUri,
                    appliedHunkCount = appliedHunks,
                    totalReplacementCount = replacementCount,
                    preview = content.take(1000),
                )
            )
        }
    }

    override suspend fun applyRangePatch(params: AgentApplyRangePatchParams): AgentFileOperationResult<AgentApplyRangePatchData> {
        if (params.hunks.isEmpty()) return errorResult("hunks is empty")
        return withTextContent(params.fileUri, requireWrite = true) { handle ->
            val originalText = handle.text
            val lineSeparator = detectLineSeparator(originalText)
            var currentText = originalText
            var appliedHunks = 0
            var replacedLines = 0

            params.hunks.sortedByDescending { it.startLine }.forEachIndexed { index, hunk ->
                val lines = currentText.toMutableLineList()
                if (hunk.startLine <= 0 || hunk.endLine < hunk.startLine) {
                    return@withTextContent errorResult("Hunk ${index + 1} has invalid line range")
                }
                val boundedStart = hunk.startLine.coerceAtMost(lines.size.coerceAtLeast(1))
                val boundedEnd = hunk.endLine.coerceAtMost(lines.size.coerceAtLeast(boundedStart))
                if (lines.isNotEmpty() && boundedStart > lines.size) {
                    return@withTextContent errorResult("Hunk ${index + 1} line range out of bounds")
                }
                if (hunk.oldText != null) {
                    val existing = if (lines.isEmpty()) {
                        ""
                    } else {
                        lines.subList(boundedStart - 1, boundedEnd).joinToString(lineSeparator)
                    }
                    if (existing != hunk.oldText) {
                        return@withTextContent errorResult("Hunk ${index + 1} oldText mismatch")
                    }
                }
                val replacementLines = hunk.newText.splitToLinesPreserveEmpty()
                val updatedLines = buildList {
                    addAll(lines.take((boundedStart - 1).coerceAtLeast(0)))
                    addAll(replacementLines)
                    addAll(lines.drop(boundedEnd))
                }
                currentText = updatedLines.joinToString(lineSeparator)
                appliedHunks += 1
                replacedLines += boundedEnd - boundedStart + 1
            }

            if (!handle.writer(currentText)) {
                return@withTextContent errorResult("Unable to write patched file content")
            }
            AgentFileOperationResult.Success(
                AgentApplyRangePatchData(
                    fileUri = handle.fileUri,
                    displayPath = handle.displayPath,
                    parentDirectoryUri = handle.parentDirectoryUri,
                    appliedHunkCount = appliedHunks,
                    totalReplacementCount = replacedLines,
                    preview = currentText.take(1000),
                )
            )
        }
    }

    override suspend fun manageFile(params: AgentManageFileParams): AgentFileOperationResult<AgentManageFileData> {
        return withContext(Dispatchers.IO) {
            runCatching {
                when (params.action) {
                    "delete" -> deletePath(params)
                    "rename" -> renamePath(params)
                    "copy" -> copyPath(params)
                    "move" -> movePath(params)
                    "create_file" -> createFile(params)
                    "create_folder" -> createFolder(params)
                    "write_file" -> writeFile(params)
                    else -> AgentFileOperationResult.Error("Unsupported manage action: ${params.action}")
                }
            }.getOrElse {
                AgentFileOperationResult.Error(it.message ?: "File operation failed")
            }
        }
    }

    override suspend fun batchRenameFiles(params: AgentBatchRenameParams): AgentFileOperationResult<AgentBatchRenameData> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val requireWrite = params.action != "preview"
                if (params.action == "undo") {
                    val tx = params.batchId?.takeIf { it.isNotBlank() }?.let(batchRenameExecutor::getTransaction)
                        ?: batchRenameExecutor.getLastTransaction()
                    val firstParent = tx?.entries?.firstOrNull()?.oldUri?.let(::resolveLocalFile)?.parentFile
                    if (firstParent != null) {
                        val access = checkPathAccess(firstParent.toFileUriString(), requireWrite = true)
                        if (access is WorkspaceAccessCheck.PermissionDenied) {
                            return@withContext errorResult(permissionDeniedMessage(access))
                        }
                    }
                    val res = batchRenameExecutor.undo(params.batchId)
                    if (res.failedCount > 0 || res.errors.isNotEmpty()) {
                        if (res.batchId != null && res.entries.isNotEmpty()) {
                            return@withContext AgentFileOperationResult.Success(
                                AgentBatchRenameData(
                                    action = "undo",
                                    success = false,
                                    directoryUri = firstParent?.toFileUriString(),
                                    displayPath = firstParent?.absolutePath,
                                    batchId = res.batchId,
                                    totalCount = tx?.entries?.size ?: res.entries.size,
                                    changedCount = res.entries.size,
                                    renamedCount = res.renamedCount,
                                    failedCount = res.failedCount,
                                    items = res.entries.map { entry ->
                                        AgentBatchRenameItemData(
                                            oldUri = entry.oldUri,
                                            newUri = entry.newUri,
                                            oldName = entry.oldName,
                                            newName = entry.newName,
                                            status = "UNRECOVERED",
                                        )
                                    },
                                    errors = res.errors,
                                )
                            )
                        }
                        return@withContext errorResult(res.errors.joinToString("; ").ifBlank { "Undo failed" })
                    }
                    return@withContext AgentFileOperationResult.Success(
                        AgentBatchRenameData(
                            action = "undo",
                            success = true,
                            directoryUri = firstParent?.toFileUriString(),
                            displayPath = firstParent?.absolutePath,
                            batchId = tx?.batchId,
                            totalCount = res.entries.size,
                            changedCount = res.entries.size,
                            renamedCount = res.renamedCount,
                            items = res.entries.map { entry ->
                                AgentBatchRenameItemData(
                                    oldUri = entry.oldUri,
                                    newUri = entry.newUri,
                                    oldName = entry.oldName,
                                    newName = entry.newName,
                                    status = "RESTORED",
                                )
                            },
                        )
                    )
                }

                val targetFiles: List<File>
                val parentDir: File
                val requestedFileUris = params.fileUris
                if (!requestedFileUris.isNullOrEmpty()) {
                    val resolved = mutableListOf<File>()
                    for (rawUri in requestedFileUris) {
                        val access = checkPathAccess(rawUri, requireWrite = requireWrite)
                        if (access is WorkspaceAccessCheck.PermissionDenied) {
                            return@withContext errorResult(permissionDeniedMessage(access))
                        }
                        val file = resolveExistingFile(rawUri)
                            ?: return@withContext errorResult("File not found or cannot be resolved: $rawUri")
                        resolved += file
                    }
                    val distinctParents = resolved.map {
                        it.parentFile?.canonicalFile
                            ?: return@withContext errorResult("Target file has no parent directory: ${it.absolutePath}")
                    }.distinct()
                    if (distinctParents.size > 1) {
                        return@withContext errorResult(
                            "All file_uris must be in the same directory (found ${distinctParents.size} directories)"
                        )
                    }
                    parentDir = distinctParents.first()
                    targetFiles = resolved
                } else {
                    val rawTarget = resolveTargetUriOrDefault(params.directoryUri)
                    val access = checkPathAccess(rawTarget, requireWrite = requireWrite)
                    if (access is WorkspaceAccessCheck.PermissionDenied) {
                        return@withContext errorResult(permissionDeniedMessage(access))
                    }
                    val dir = resolveDirectoryOrDefault(params.directoryUri)
                        ?: return@withContext errorResult("Unable to resolve directory_uri to local file path")
                    if (!dir.exists() || !dir.isDirectory) {
                        return@withContext errorResult("Directory does not exist: ${dir.absolutePath}")
                    }
                    parentDir = dir
                    val globRegex = params.globPattern?.takeIf { it.isNotBlank() }?.let {
                        runCatching { Pattern.compile(globToRegex(it), Pattern.CASE_INSENSITIVE) }.getOrElse { err ->
                            return@withContext errorResult(err.message ?: "Invalid glob_pattern")
                        }
                    }
                    targetFiles = dir.listFiles().orEmpty()
                        .filter { child ->
                            val typeOk = child.isFile || (child.isDirectory && params.includeDirectories)
                            val globOk = globRegex == null || globRegex.matcher(child.name).matches()
                            typeOk && globOk
                        }
                }

                val sortedFiles = when (params.sortBy.lowercase(Locale.ROOT)) {
                    "date" -> targetFiles.sortedBy { it.lastModified() }
                    "size" -> targetFiles.sortedBy { it.length() }
                    else -> targetFiles.sortedBy { it.name.lowercase(Locale.ROOT) }
                }

                val rule = BatchRenameRule(
                    findPattern = params.findPattern,
                    replaceWith = params.replaceWith,
                    matchMode = when (params.matchMode.lowercase(Locale.ROOT)) {
                        "wildcard" -> MatchMode.WILDCARD
                        "regex" -> MatchMode.REGEX
                        else -> MatchMode.LITERAL
                    },
                    caseSensitive = params.caseSensitive,
                    prefix = params.prefix,
                    suffix = params.suffix,
                    useSequence = params.useSequence,
                    sequenceStart = params.sequenceStart,
                    sequenceStep = params.sequenceStep,
                    sequencePadding = params.sequencePadding,
                    sequencePosition = when (params.sequencePosition.lowercase(Locale.ROOT)) {
                        "prefix" -> SequencePosition.PREFIX
                        "replace_name" -> SequencePosition.REPLACE_NAME
                        else -> SequencePosition.SUFFIX
                    },
                    sequenceSeparator = params.sequenceSeparator,
                    template = params.template,
                    extensionMode = when (params.extensionMode.lowercase(Locale.ROOT)) {
                        "replace" -> ExtensionMode.REPLACE
                        "lowercase" -> ExtensionMode.LOWERCASE
                        "uppercase" -> ExtensionMode.UPPERCASE
                        else -> ExtensionMode.KEEP
                    },
                    newExtension = params.newExtension,
                    caseTransform = when (params.caseTransform.lowercase(Locale.ROOT)) {
                        "lowercase" -> CaseTransform.LOWERCASE
                        "uppercase" -> CaseTransform.UPPERCASE
                        "title_case" -> CaseTransform.TITLE_CASE
                        else -> CaseTransform.NONE
                    },
                    conflictPolicy = when (params.conflictPolicy.lowercase(Locale.ROOT)) {
                        "auto_number" -> ConflictPolicy.AUTO_NUMBER
                        "skip" -> ConflictPolicy.SKIP
                        else -> ConflictPolicy.BLOCK
                    },
                )

                val sources = sortedFiles.map { file ->
                    BatchRenameSource(
                        id = file.toFileUriString(),
                        name = file.name,
                        isDirectory = file.isDirectory,
                        lastModifiedMillis = file.lastModified(),
                    )
                }
                val existingSiblingNames = parentDir.listFiles().orEmpty().mapTo(mutableSetOf()) { it.name }
                val plan = BatchRenameEngine.plan(
                    sources = sources,
                    rule = rule,
                    existingDirectoryNames = existingSiblingNames,
                )

                if (params.action == "preview") {
                    return@withContext AgentFileOperationResult.Success(
                        AgentBatchRenameData(
                            action = "preview",
                            directoryUri = parentDir.toFileUriString(),
                            displayPath = parentDir.absolutePath,
                            totalCount = plan.items.size,
                            changedCount = plan.changedCount,
                            unchangedCount = plan.unchangedCount,
                            conflictCount = plan.conflictCount,
                            invalidCount = plan.invalidCount,
                            skippedCount = plan.skippedCount,
                            canExecute = plan.canExecute,
                            patternError = plan.patternError,
                            items = plan.items.take(200).map { item ->
                                AgentBatchRenameItemData(
                                    oldUri = item.id,
                                    oldName = item.oldName,
                                    newName = item.newName,
                                    status = item.status.name,
                                    conflictReason = item.conflictReason,
                                )
                            },
                        )
                    )
                }

                if (plan.patternError != null) {
                    return@withContext errorResult(plan.patternError!!)
                }

                val uriById = sortedFiles.associate { it.toFileUriString() to it.toFileUri() }
                val execResult = batchRenameExecutor.execute(plan, uriById)
                if (execResult.failedCount > 0 || execResult.errors.isNotEmpty()) {
                    if (execResult.batchId != null && execResult.entries.isNotEmpty()) {
                        return@withContext AgentFileOperationResult.Success(
                            AgentBatchRenameData(
                                action = "execute",
                                success = false,
                                directoryUri = parentDir.toFileUriString(),
                                displayPath = parentDir.absolutePath,
                                batchId = execResult.batchId,
                                totalCount = plan.items.size,
                                changedCount = plan.changedCount,
                                renamedCount = execResult.renamedCount,
                                failedCount = execResult.failedCount,
                                unchangedCount = plan.unchangedCount,
                                conflictCount = plan.conflictCount,
                                invalidCount = plan.invalidCount,
                                skippedCount = execResult.skippedCount,
                                canExecute = false,
                                items = execResult.entries.take(200).map { entry ->
                                    AgentBatchRenameItemData(
                                        oldUri = entry.oldUri,
                                        newUri = entry.newUri,
                                        oldName = entry.oldName,
                                        newName = entry.newName,
                                        status = "UNRECOVERED",
                                    )
                                },
                                errors = execResult.errors,
                            )
                        )
                    }
                    return@withContext errorResult(
                        execResult.errors.joinToString("; ").ifBlank { "Batch rename failed" }
                    )
                }

                AgentFileOperationResult.Success(
                    AgentBatchRenameData(
                        action = "execute",
                        success = true,
                        directoryUri = parentDir.toFileUriString(),
                        displayPath = parentDir.absolutePath,
                        batchId = execResult.batchId,
                        totalCount = plan.items.size,
                        changedCount = plan.changedCount,
                        renamedCount = execResult.renamedCount,
                        failedCount = 0,
                        unchangedCount = plan.unchangedCount,
                        conflictCount = plan.conflictCount,
                        invalidCount = plan.invalidCount,
                        skippedCount = execResult.skippedCount,
                        canExecute = plan.canExecute,
                        items = execResult.entries.take(200).map { entry ->
                            AgentBatchRenameItemData(
                                oldUri = entry.oldUri,
                                newUri = entry.newUri,
                                oldName = entry.oldName,
                                newName = entry.newName,
                                status = "RENAMED",
                            )
                        },
                        errors = execResult.errors,
                    )
                )
            }.getOrElse {
                AgentFileOperationResult.Error(it.message ?: "Batch rename failed")
            }
        }
    }

    override suspend fun unzipFile(params: AgentUnzipFileParams): AgentFileOperationResult<AgentUnzipFileData> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val sourceAccess = checkPathAccess(params.sourceUri, requireWrite = false)
                if (sourceAccess is WorkspaceAccessCheck.PermissionDenied) {
                    return@withContext errorResult(permissionDeniedMessage(sourceAccess))
                }
                val source = resolveExistingFile(params.sourceUri)
                    ?: return@withContext errorResult("Unable to resolve source URI to local file path")
                if (source.isDirectory) {
                    return@withContext errorResult("Source is a directory, expected a zip file")
                }
                val destination = params.destinationDirectoryUri
                    ?.takeIf { it.isNotBlank() }
                    ?.let(::resolveLocalFile)
                    ?: File(source.parentFile, source.nameWithoutExtension)
                val destCanonical = destination.canonicalFile
                val destAccess = checkPathAccess(destCanonical.toFileUriString(), requireWrite = true)
                if (destAccess is WorkspaceAccessCheck.PermissionDenied) {
                    return@withContext errorResult(permissionDeniedMessage(destAccess))
                }
                if (destCanonical.exists() && !destCanonical.isDirectory) {
                    return@withContext errorResult("Destination exists and is not a directory")
                }
                if (!destCanonical.exists() && !destCanonical.mkdirs()) {
                    return@withContext errorResult("Unable to create destination directory")
                }

                val items = mutableListOf<AgentUnzipFileItem>()
                var extractedCount = 0
                var skippedCount = 0
                var truncated = false
                ZipInputStream(source.inputStream().buffered()).use { zipIn ->
                    var entry = zipIn.nextEntry
                    while (entry != null) {
                        if (extractedCount >= MAX_UNZIP_ENTRIES) {
                            truncated = true
                            break
                        }
                        // zip-slip 防护:条目必须落在目标目录内
                        val outFile = File(destCanonical, entry.name).canonicalFile
                        if (!isSameOrDescendant(outFile, destCanonical)) {
                            skippedCount++
                            zipIn.closeEntry()
                            entry = zipIn.nextEntry
                            continue
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            outFile.outputStream().buffered().use { output ->
                                zipIn.copyTo(output)
                            }
                        }
                        extractedCount++
                        if (items.size < MAX_UNZIP_LIST_ITEMS) {
                            items.add(
                                AgentUnzipFileItem(
                                    uri = outFile.toFileUriString(),
                                    path = outFile.absolutePath,
                                    relativePath = entry.name,
                                    isDirectory = entry.isDirectory,
                                    sizeBytes = if (entry.isDirectory) 0L else outFile.length(),
                                )
                            )
                        }
                        zipIn.closeEntry()
                        entry = zipIn.nextEntry
                    }
                }

                AgentFileOperationResult.Success(
                    AgentUnzipFileData(
                        sourceUri = source.toFileUriString(),
                        destinationDirectoryUri = destCanonical.toFileUriString(),
                        displayPath = destCanonical.absolutePath,
                        extractedCount = extractedCount,
                        skippedCount = skippedCount,
                        truncated = truncated,
                        items = items,
                    )
                )
            }.getOrElse {
                AgentFileOperationResult.Error(it.message ?: "Unzip failed")
            }
        }
    }

    private suspend fun <T> withTextContent(
        rawUri: String,
        requireWrite: Boolean,
        block: suspend (TextFileHandle) -> AgentFileOperationResult<T>,
    ): AgentFileOperationResult<T> {
        return when (val access = checkPathAccess(rawUri, requireWrite = requireWrite)) {
            is WorkspaceAccessCheck.PermissionDenied -> errorResult(permissionDeniedMessage(access))

            is WorkspaceAccessCheck.DirectFileAccess -> {
                val file = access.file.takeIf { it.exists() }
                    ?: return errorResult("File does not exist: ${access.file.absolutePath}")
                if (file.isDirectory) return errorResult("Target is a directory, expected a file")
                val mimeType = guessMimeType(file)
                val sample = file.inputStream().use { input -> input.readSampleBytes(TEXT_SAMPLE_BYTES) }
                if (!looksLikeText(sample, mimeType)) {
                    return errorResult("Binary or unsupported file type")
                }
                val content = file.readText(Charsets.UTF_8)
                block(
                    TextFileHandle(
                        fileUri = file.toFileUriString(),
                        displayPath = file.absolutePath,
                        parentDirectoryUri = file.parentFile?.toFileUriString(),
                        mimeType = mimeType,
                        text = content,
                        lines = content.toLineList(),
                        writer = { updated ->
                            runCatching {
                                file.parentFile?.mkdirs()
                                file.writeText(updated, Charsets.UTF_8)
                                true
                            }.getOrDefault(false)
                        },
                    )
                )
            }

            is WorkspaceAccessCheck.SafTreeAccess -> {
                val doc = SafAgentFileHelper.resolveDocument(context, access.treeUri, access.targetFile)
                    ?: return errorResult("File does not exist in authorized SAF folder")
                if (doc.isDirectory) return errorResult("Target is a directory, expected a file")
                val mimeType = doc.type ?: access.targetFile?.let(::guessMimeType)
                val sample = runCatching {
                    context.contentResolver.openInputStream(doc.uri)?.use { input ->
                        input.readSampleBytes(TEXT_SAMPLE_BYTES)
                    }
                }.getOrNull() ?: return errorResult("Unable to read file from authorized SAF folder")
                if (!looksLikeText(sample, mimeType)) {
                    return errorResult("Binary or unsupported file type")
                }
                val content = SafAgentFileHelper.readText(context, doc)
                    ?: return errorResult("Unable to read text content from authorized SAF folder")
                val displayPath = SafAgentFileHelper.displayPathOf(access.treeUri, access.targetFile)
                block(
                    TextFileHandle(
                        fileUri = access.targetFile?.toFileUriString() ?: doc.uri.toString(),
                        displayPath = displayPath,
                        parentDirectoryUri = access.targetFile?.parentFile?.toFileUriString(),
                        mimeType = mimeType,
                        text = content,
                        lines = content.toLineList(),
                        writer = { updated ->
                            SafAgentFileHelper.writeText(context, doc, updated, append = false)
                        },
                    )
                )
            }
        }
    }

    private fun deletePath(params: AgentManageFileParams): AgentFileOperationResult<AgentManageFileData> {
        val rawSource = params.sourceUri
            ?: return AgentFileOperationResult.Error("source_uri is blank")
        return when (val access = checkPathAccess(rawSource, requireWrite = true)) {
            is WorkspaceAccessCheck.PermissionDenied -> AgentFileOperationResult.Error(permissionDeniedMessage(access))

            is WorkspaceAccessCheck.DirectFileAccess -> {
                val source = access.file.takeIf { it.exists() }
                    ?: return AgentFileOperationResult.Error("Source does not exist: ${access.file.absolutePath}")
                val parent = source.parentFile
                deleteRecursively(source)
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "delete",
                        affectedUri = source.toFileUriString(),
                        targetUri = null,
                        created = false,
                        displayPath = parent?.absolutePath,
                        parentDirectoryUri = parent?.toFileUriString(),
                    )
                )
            }

            is WorkspaceAccessCheck.SafTreeAccess -> {
                val doc = SafAgentFileHelper.resolveDocument(context, access.treeUri, access.targetFile)
                    ?: return AgentFileOperationResult.Error("Source does not exist in authorized SAF folder")
                if (!doc.delete()) {
                    return AgentFileOperationResult.Error("Unable to delete item in authorized SAF folder")
                }
                val parent = access.targetFile?.parentFile
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "delete",
                        affectedUri = access.targetFile?.toFileUriString() ?: doc.uri.toString(),
                        targetUri = null,
                        created = false,
                        displayPath = parent?.absolutePath ?: SafAgentFileHelper.displayPathOf(access.treeUri, null),
                        parentDirectoryUri = parent?.toFileUriString(),
                    )
                )
            }
        }
    }

    private fun renamePath(params: AgentManageFileParams): AgentFileOperationResult<AgentManageFileData> {
        val rawSource = params.sourceUri
            ?: return AgentFileOperationResult.Error("source_uri is blank")
        val newName = params.newName?.takeIf { it.isNotBlank() }
            ?: return AgentFileOperationResult.Error("new_name is blank")
        if (!isValidSinglePathSegment(newName)) {
            return AgentFileOperationResult.Error("new_name must be a single path segment")
        }
        return when (val access = checkPathAccess(rawSource, requireWrite = true)) {
            is WorkspaceAccessCheck.PermissionDenied -> AgentFileOperationResult.Error(permissionDeniedMessage(access))

            is WorkspaceAccessCheck.DirectFileAccess -> {
                val source = access.file.takeIf { it.exists() }
                    ?: return AgentFileOperationResult.Error("Source does not exist: ${access.file.absolutePath}")
                val parent = source.parentFile ?: return AgentFileOperationResult.Error("Source has no parent directory")
                val target = File(parent, newName).canonicalFile
                if (target.exists() && target != source.canonicalFile) {
                    return AgentFileOperationResult.Error("Target already exists")
                }
                if (!source.renameTo(target)) {
                    copyRecursively(source, target)
                    deleteRecursively(source)
                }
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "rename",
                        affectedUri = source.toFileUriString(),
                        targetUri = target.toFileUriString(),
                        created = false,
                        displayPath = target.absolutePath,
                        parentDirectoryUri = parent.toFileUriString(),
                    )
                )
            }

            is WorkspaceAccessCheck.SafTreeAccess -> {
                val doc = SafAgentFileHelper.resolveDocument(context, access.treeUri, access.targetFile)
                    ?: return AgentFileOperationResult.Error("Source does not exist in authorized SAF folder")
                if (!doc.renameTo(newName)) {
                    return AgentFileOperationResult.Error("Unable to rename item in authorized SAF folder")
                }
                val parent = access.targetFile?.parentFile
                val targetFile = parent?.let { File(it, newName) }
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "rename",
                        affectedUri = access.targetFile?.toFileUriString() ?: rawSource,
                        targetUri = targetFile?.toFileUriString() ?: doc.uri.toString(),
                        created = false,
                        displayPath = targetFile?.absolutePath ?: newName,
                        parentDirectoryUri = parent?.toFileUriString(),
                    )
                )
            }
        }
    }

    private fun copyPath(params: AgentManageFileParams): AgentFileOperationResult<AgentManageFileData> {
        val rawSource = params.sourceUri
            ?: return AgentFileOperationResult.Error("source_uri is blank")
        val rawDest = resolveTargetUriOrDefault(params.destinationDirectoryUri)
        val sourceAccess = checkPathAccess(rawSource, requireWrite = false)
        if (sourceAccess is WorkspaceAccessCheck.PermissionDenied) {
            return AgentFileOperationResult.Error(permissionDeniedMessage(sourceAccess))
        }
        val destAccess = checkPathAccess(rawDest, requireWrite = true)
        if (destAccess is WorkspaceAccessCheck.PermissionDenied) {
            return AgentFileOperationResult.Error(permissionDeniedMessage(destAccess))
        }

        if (sourceAccess is WorkspaceAccessCheck.DirectFileAccess && destAccess is WorkspaceAccessCheck.DirectFileAccess) {
            val source = sourceAccess.file.takeIf { it.exists() }
                ?: return AgentFileOperationResult.Error("Source does not exist")
            val destinationDirectory = destAccess.file
            if (!destinationDirectory.exists()) destinationDirectory.mkdirs()
            val targetName = params.newName?.takeIf { it.isNotBlank() } ?: source.name
            if (!isValidSinglePathSegment(targetName)) {
                return AgentFileOperationResult.Error("new_name must be a single path segment")
            }
            val target = File(destinationDirectory, targetName).canonicalFile
            if (source.isDirectory && isSameOrDescendant(target, source)) {
                return AgentFileOperationResult.Error("Cannot copy a directory into itself or its child")
            }
            if (target.exists()) {
                return AgentFileOperationResult.Error("Target already exists")
            }
            copyRecursively(source, target)
            return AgentFileOperationResult.Success(
                AgentManageFileData(
                    action = "copy",
                    affectedUri = source.toFileUriString(),
                    targetUri = target.toFileUriString(),
                    created = true,
                    displayPath = target.absolutePath,
                    parentDirectoryUri = destinationDirectory.toFileUriString(),
                )
            )
        }

        // 涉及 SAF 目录树的复制（仅支持单文件）
        val sourceUri: Uri
        val sourceName: String
        val isDir: Boolean
        when (sourceAccess) {
            is WorkspaceAccessCheck.DirectFileAccess -> {
                val f = sourceAccess.file.takeIf { it.exists() }
                    ?: return AgentFileOperationResult.Error("Source does not exist")
                sourceUri = f.toFileUri()
                sourceName = f.name
                isDir = f.isDirectory
            }

            is WorkspaceAccessCheck.SafTreeAccess -> {
                val doc = SafAgentFileHelper.resolveDocument(context, sourceAccess.treeUri, sourceAccess.targetFile)
                    ?: return AgentFileOperationResult.Error("Source does not exist in authorized SAF folder")
                sourceUri = doc.uri
                sourceName = doc.name ?: "file"
                isDir = doc.isDirectory
            }

            is WorkspaceAccessCheck.PermissionDenied -> error("unreachable")
        }
        if (isDir) {
            return AgentFileOperationResult.Error("Recursive directory copy via SAF is not supported yet")
        }
        val targetName = params.newName?.takeIf { it.isNotBlank() } ?: sourceName
        if (!isValidSinglePathSegment(targetName)) {
            return AgentFileOperationResult.Error("new_name must be a single path segment")
        }
        return when (destAccess) {
            is WorkspaceAccessCheck.SafTreeAccess -> {
                val destDir = destAccess.targetFile
                    ?: return AgentFileOperationResult.Error("Unable to resolve SAF destination path")
                val targetFile = File(destDir, targetName)
                val targetDoc = SafAgentFileHelper.resolveOrCreateFile(
                    context = context,
                    treeUri = destAccess.treeUri,
                    targetFile = targetFile,
                    mimeType = guessMimeType(targetFile),
                ) ?: return AgentFileOperationResult.Error("Unable to create destination file in SAF folder")
                if (!SafAgentFileHelper.copyDocumentContent(context, sourceUri, targetDoc)) {
                    return AgentFileOperationResult.Error("Unable to copy content to SAF folder")
                }
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "copy",
                        affectedUri = rawSource,
                        targetUri = targetFile.toFileUriString(),
                        created = true,
                        displayPath = targetFile.absolutePath,
                        parentDirectoryUri = destDir.toFileUriString(),
                    )
                )
            }

            is WorkspaceAccessCheck.DirectFileAccess -> {
                val destDir = destAccess.file
                if (!destDir.exists()) destDir.mkdirs()
                val target = File(destDir, targetName).canonicalFile
                if (target.exists()) return AgentFileOperationResult.Error("Target already exists")
                val copied = runCatching {
                    context.contentResolver.openInputStream(sourceUri)?.use { input ->
                        target.outputStream().buffered().use { output -> input.copyTo(output) }
                    } != null
                }.getOrDefault(false)
                if (!copied) return AgentFileOperationResult.Error("Unable to copy from SAF source")
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "copy",
                        affectedUri = rawSource,
                        targetUri = target.toFileUriString(),
                        created = true,
                        displayPath = target.absolutePath,
                        parentDirectoryUri = destDir.toFileUriString(),
                    )
                )
            }

            is WorkspaceAccessCheck.PermissionDenied -> error("unreachable")
        }
    }

    private fun movePath(params: AgentManageFileParams): AgentFileOperationResult<AgentManageFileData> {
        val rawSource = params.sourceUri
            ?: return AgentFileOperationResult.Error("source_uri is blank")
        val rawDest = resolveTargetUriOrDefault(params.destinationDirectoryUri)
        val sourceAccess = checkPathAccess(rawSource, requireWrite = true)
        if (sourceAccess is WorkspaceAccessCheck.PermissionDenied) {
            return AgentFileOperationResult.Error(permissionDeniedMessage(sourceAccess))
        }
        val destAccess = checkPathAccess(rawDest, requireWrite = true)
        if (destAccess is WorkspaceAccessCheck.PermissionDenied) {
            return AgentFileOperationResult.Error(permissionDeniedMessage(destAccess))
        }

        if (sourceAccess is WorkspaceAccessCheck.DirectFileAccess && destAccess is WorkspaceAccessCheck.DirectFileAccess) {
            val source = sourceAccess.file.takeIf { it.exists() }
                ?: return AgentFileOperationResult.Error("Source does not exist")
            val destinationDirectory = destAccess.file
            if (!destinationDirectory.exists()) destinationDirectory.mkdirs()
            val targetName = params.newName?.takeIf { it.isNotBlank() } ?: source.name
            if (!isValidSinglePathSegment(targetName)) {
                return AgentFileOperationResult.Error("new_name must be a single path segment")
            }
            val target = File(destinationDirectory, targetName).canonicalFile
            if (source.isDirectory && isSameOrDescendant(target, source)) {
                return AgentFileOperationResult.Error("Cannot move a directory into itself or its child")
            }
            if (target.exists() && target != source.canonicalFile) {
                return AgentFileOperationResult.Error("Target already exists")
            }
            if (!source.renameTo(target)) {
                copyRecursively(source, target)
                deleteRecursively(source)
            }
            return AgentFileOperationResult.Success(
                AgentManageFileData(
                    action = "move",
                    affectedUri = source.toFileUriString(),
                    targetUri = target.toFileUriString(),
                    created = false,
                    displayPath = target.absolutePath,
                    parentDirectoryUri = destinationDirectory.toFileUriString(),
                )
            )
        }

        val copyResult = copyPath(params)
        if (copyResult is AgentFileOperationResult.Error) return copyResult
        val deleteResult = deletePath(params)
        if (deleteResult is AgentFileOperationResult.Error) return deleteResult
        val copied = (copyResult as AgentFileOperationResult.Success).data
        return AgentFileOperationResult.Success(copied.copy(action = "move", created = false))
    }

    private fun createFile(params: AgentManageFileParams): AgentFileOperationResult<AgentManageFileData> {
        val fileName = params.fileName?.takeIf { it.isNotBlank() }
            ?: return AgentFileOperationResult.Error("file_name is blank")
        if (!isValidSinglePathSegment(fileName)) {
            return AgentFileOperationResult.Error("file_name must be a single path segment")
        }
        val rawDest = resolveTargetUriOrDefault(params.destinationDirectoryUri)
        return when (val access = checkPathAccess(rawDest, requireWrite = true)) {
            is WorkspaceAccessCheck.PermissionDenied -> AgentFileOperationResult.Error(permissionDeniedMessage(access))

            is WorkspaceAccessCheck.DirectFileAccess -> {
                val destinationDirectory = access.file
                if (!destinationDirectory.exists()) destinationDirectory.mkdirs()
                val target = File(destinationDirectory, fileName).canonicalFile
                target.parentFile?.mkdirs()
                if (!target.exists()) target.createNewFile()
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "create_file",
                        affectedUri = null,
                        targetUri = target.toFileUriString(),
                        created = true,
                        displayPath = target.absolutePath,
                        parentDirectoryUri = destinationDirectory.toFileUriString(),
                    )
                )
            }

            is WorkspaceAccessCheck.SafTreeAccess -> {
                val destDir = access.targetFile
                    ?: return AgentFileOperationResult.Error("Unable to resolve SAF destination directory")
                val targetFile = File(destDir, fileName)
                val doc = SafAgentFileHelper.resolveOrCreateFile(
                    context = context,
                    treeUri = access.treeUri,
                    targetFile = targetFile,
                    mimeType = guessMimeType(targetFile),
                ) ?: return AgentFileOperationResult.Error("Unable to create file in authorized SAF folder")
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "create_file",
                        affectedUri = null,
                        targetUri = targetFile.toFileUriString(),
                        created = true,
                        displayPath = targetFile.absolutePath,
                        parentDirectoryUri = destDir.toFileUriString(),
                    )
                )
            }
        }
    }

    private fun createFolder(params: AgentManageFileParams): AgentFileOperationResult<AgentManageFileData> {
        val folderName = params.folderName?.takeIf { it.isNotBlank() }
            ?: return AgentFileOperationResult.Error("folder_name is blank")
        if (!isValidSinglePathSegment(folderName)) {
            return AgentFileOperationResult.Error("folder_name must be a single path segment")
        }
        val rawDest = resolveTargetUriOrDefault(params.destinationDirectoryUri)
        return when (val access = checkPathAccess(rawDest, requireWrite = true)) {
            is WorkspaceAccessCheck.PermissionDenied -> AgentFileOperationResult.Error(permissionDeniedMessage(access))

            is WorkspaceAccessCheck.DirectFileAccess -> {
                val destinationDirectory = access.file
                val target = File(destinationDirectory, folderName).canonicalFile
                if (!target.exists() && !target.mkdirs()) {
                    return AgentFileOperationResult.Error("Unable to create folder")
                }
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "create_folder",
                        affectedUri = null,
                        targetUri = target.toFileUriString(),
                        created = true,
                        displayPath = target.absolutePath,
                        parentDirectoryUri = destinationDirectory.toFileUriString(),
                    )
                )
            }

            is WorkspaceAccessCheck.SafTreeAccess -> {
                val destDir = access.targetFile
                    ?: return AgentFileOperationResult.Error("Unable to resolve SAF destination directory")
                val targetFile = File(destDir, folderName)
                SafAgentFileHelper.resolveOrCreateDirectory(
                    context = context,
                    treeUri = access.treeUri,
                    targetFile = targetFile,
                ) ?: return AgentFileOperationResult.Error("Unable to create folder in authorized SAF directory")
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "create_folder",
                        affectedUri = null,
                        targetUri = targetFile.toFileUriString(),
                        created = true,
                        displayPath = targetFile.absolutePath,
                        parentDirectoryUri = destDir.toFileUriString(),
                    )
                )
            }
        }
    }

    private fun writeFile(params: AgentManageFileParams): AgentFileOperationResult<AgentManageFileData> {
        val rawSource = params.sourceUri
            ?: return AgentFileOperationResult.Error("source_uri is blank")
        val content = params.content ?: return AgentFileOperationResult.Error("content is null")
        return when (val access = checkPathAccess(rawSource, requireWrite = true)) {
            is WorkspaceAccessCheck.PermissionDenied -> AgentFileOperationResult.Error(permissionDeniedMessage(access))

            is WorkspaceAccessCheck.DirectFileAccess -> {
                val source = access.file
                source.parentFile?.mkdirs()
                if (params.append) {
                    source.appendText(content, Charsets.UTF_8)
                } else {
                    source.writeText(content, Charsets.UTF_8)
                }
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "write_file",
                        affectedUri = source.toFileUriString(),
                        targetUri = source.toFileUriString(),
                        created = false,
                        displayPath = source.absolutePath,
                        parentDirectoryUri = source.parentFile?.toFileUriString(),
                    )
                )
            }

            is WorkspaceAccessCheck.SafTreeAccess -> {
                val targetFile = access.targetFile
                    ?: return AgentFileOperationResult.Error("Unable to resolve SAF target file path")
                val doc = SafAgentFileHelper.resolveOrCreateFile(
                    context = context,
                    treeUri = access.treeUri,
                    targetFile = targetFile,
                    mimeType = guessMimeType(targetFile),
                ) ?: return AgentFileOperationResult.Error("Unable to create or open file in authorized SAF folder")
                if (!SafAgentFileHelper.writeText(context, doc, content, append = params.append)) {
                    return AgentFileOperationResult.Error("Unable to write file in authorized SAF folder")
                }
                AgentFileOperationResult.Success(
                    AgentManageFileData(
                        action = "write_file",
                        affectedUri = targetFile.toFileUriString(),
                        targetUri = targetFile.toFileUriString(),
                        created = false,
                        displayPath = targetFile.absolutePath,
                        parentDirectoryUri = targetFile.parentFile?.toFileUriString(),
                    )
                )
            }
        }
    }

    private fun checkPathAccess(rawUriOrPath: String?, requireWrite: Boolean): WorkspaceAccessCheck {
        val target = resolveTargetUriOrDefault(rawUriOrPath)
        return appWorkspaceResolver.checkAccess(target, requireWrite)
    }

    private fun resolveTargetUriOrDefault(rawUri: String?): String {
        return rawUri?.takeIf { it.isNotBlank() } ?: appWorkspaceResolver.resolve().uri
    }

    private fun permissionDeniedMessage(denied: WorkspaceAccessCheck.PermissionDenied): String {
        val mode = if (denied.requireWrite) "write" else "read"
        return "Permission required: missing $mode access to '${denied.displayPath}'. " +
            "Call pick_folder to request SAF authorization or ask the user to authorize this directory from the workspace selector above the input box."
    }

    private fun replaceText(
        originalText: String,
        oldText: String?,
        newText: String?,
        replaceAll: Boolean,
    ): EditResult {
        val oldValue = oldText?.takeIf { it.isNotEmpty() } ?: return EditResult.Error("old_text is blank")
        val newValue = newText ?: return EditResult.Error("new_text is null")
        val occurrences = originalText.windowed(size = oldValue.length, step = 1, partialWindows = false)
            .count { it == oldValue }
        if (occurrences == 0) return EditResult.Error("old_text not found")
        val updated = if (replaceAll) {
            originalText.replace(oldValue, newValue)
        } else {
            originalText.replaceFirst(oldValue, newValue)
        }
        return EditResult.Success(
            updatedText = updated,
            replacedCount = if (replaceAll) occurrences else 1,
            preview = newValue,
        )
    }

    private fun replaceLines(
        originalText: String,
        newText: String?,
        startLine: Int?,
        endLine: Int?,
        lineSeparator: String,
    ): EditResult {
        val replacement = newText ?: return EditResult.Error("new_text is null")
        val lines = originalText.toMutableLineList()
        if (lines.isEmpty() && startLine != 1 && endLine != 1) {
            return EditResult.Error("line range out of bounds")
        }
        val start = startLine ?: return EditResult.Error("start_line is null")
        val end = endLine ?: return EditResult.Error("end_line is null")
        if (start <= 0 || end < start) return EditResult.Error("Invalid line range")
        val boundedStart = start.coerceAtMost(lines.size.coerceAtLeast(1))
        val boundedEnd = end.coerceAtMost(lines.size.coerceAtLeast(boundedStart))
        if (boundedStart > lines.size && lines.isNotEmpty()) return EditResult.Error("line range out of bounds")
        val replacementLines = replacement.splitToLinesPreserveEmpty()
        val newLines = buildList {
            addAll(lines.take((boundedStart - 1).coerceAtLeast(0)))
            addAll(replacementLines)
            addAll(lines.drop(boundedEnd))
        }
        return EditResult.Success(
            updatedText = newLines.joinToString(lineSeparator),
            replacedCount = boundedEnd - boundedStart + 1,
            preview = replacement,
        )
    }

    private fun insertAtLine(
        originalText: String,
        newText: String?,
        line: Int?,
        insertAfter: Boolean,
        lineSeparator: String,
    ): EditResult {
        val insertion = newText ?: return EditResult.Error("new_text is null")
        val targetLine = line ?: return EditResult.Error("line is null")
        if (targetLine <= 0) return EditResult.Error("line must be >= 1")
        val lines = originalText.toMutableLineList()
        val insertionLines = insertion.splitToLinesPreserveEmpty()
        val index = if (insertAfter) targetLine else targetLine - 1
        if (index > lines.size) {
            return EditResult.Error("line out of bounds")
        }
        lines.addAll(index, insertionLines)
        return EditResult.Success(
            updatedText = lines.joinToString(lineSeparator),
            replacedCount = insertionLines.size,
            preview = insertion,
        )
    }

    private fun appendOrPrepend(
        originalText: String,
        newText: String?,
        append: Boolean,
    ): EditResult {
        val value = newText ?: return EditResult.Error("new_text is null")
        return EditResult.Success(
            updatedText = if (append) originalText + value else value + originalText,
            replacedCount = 1,
            preview = value,
        )
    }

    private fun mergeRanges(ranges: List<IntRange>): List<IntRange> {
        if (ranges.isEmpty()) return emptyList()
        val sortedRanges = ranges.sortedBy { it.first }
        val merged = mutableListOf(sortedRanges.first())
        sortedRanges.drop(1).forEach { current ->
            val last = merged.last()
            if (current.first <= last.last + 1) {
                merged[merged.lastIndex] = last.first..maxOf(last.last, current.last)
            } else {
                merged += current
            }
        }
        return merged
    }

    private fun findMatches(
        lines: List<String>,
        keyword: String,
        caseSensitive: Boolean,
    ): List<LineMatch> {
        val searchKeyword = if (caseSensitive) keyword else keyword.lowercase()
        return buildList {
            lines.forEachIndexed { index, line ->
                val candidate = if (caseSensitive) line else line.lowercase()
                if (candidate.contains(searchKeyword)) {
                    add(LineMatch(index + 1, line.take(500)))
                }
            }
        }
    }

    private fun buildReadSnapshot(
        lines: List<String>,
        startLine: Int?,
        endLine: Int?,
        maxLength: Int,
    ): ReadSnapshot {
        val totalLines = lines.size
        val safeStartLine = startLine?.coerceAtLeast(1) ?: 1
        val resolvedStartLine = if (totalLines == 0) 1 else safeStartLine.coerceAtMost(totalLines)
        val safeEndLine = endLine ?: totalLines.coerceAtLeast(resolvedStartLine)
        val resolvedEndLine = if (totalLines == 0) {
            resolvedStartLine
        } else {
            safeEndLine.coerceIn(resolvedStartLine, totalLines)
        }
        val selectedLines = if (totalLines == 0) emptyList() else lines.subList(resolvedStartLine - 1, resolvedEndLine)
        val limitedLines = mutableListOf<AgentFileLine>()
        var remaining = maxLength.coerceAtLeast(1)
        var isTruncated = false

        selectedLines.forEachIndexed { index, line ->
            if (remaining <= 0) {
                isTruncated = true
                return@forEachIndexed
            }
            val separatorLength = if (limitedLines.isEmpty()) 0 else 1
            val budget = remaining - separatorLength
            if (budget <= 0) {
                isTruncated = true
                return@forEachIndexed
            }
            if (line.length <= budget) {
                limitedLines += AgentFileLine(
                    lineNumber = resolvedStartLine + index,
                    content = line,
                )
                remaining -= line.length + separatorLength
            } else {
                limitedLines += AgentFileLine(
                    lineNumber = resolvedStartLine + index,
                    content = line.take(budget),
                )
                remaining = 0
                isTruncated = true
            }
        }
        if (!isTruncated && limitedLines.size < selectedLines.size) {
            isTruncated = true
        }

        return ReadSnapshot(
            totalLines = totalLines,
            startLine = resolvedStartLine,
            endLine = resolvedEndLine,
            returnedLineCount = limitedLines.size,
            totalCharacters = selectedLines.sumOf { it.length },
            isTruncated = isTruncated,
            lines = limitedLines,
        )
    }

    private fun formatSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "${bytes}B"
            bytes < 1024 * 1024 -> String.format(Locale.US, "%.1fKB", bytes / 1024.0)
            bytes < 1024 * 1024 * 1024 -> String.format(Locale.US, "%.1fMB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.1fGB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    private fun looksLikeText(sample: ByteArray, mimeType: String?): Boolean {
        if (mimeType?.startsWith("text/") == true) return true
        if (mimeType in TEXT_MIME_TYPES) return true
        if (sample.isEmpty()) return true
        if (sample.any { it == 0.toByte() }) return false
        val suspicious = sample.count { byte ->
            val value = byte.toInt() and 0xFF
            value < 0x09 || (value in 0x0E..0x1F)
        }
        return suspicious * 5 < sample.size
    }

    private fun detectLineSeparator(text: String): String {
        return if (text.contains("\r\n")) "\r\n" else "\n"
    }

    private fun guessMimeType(file: File): String? {
        if (file.isDirectory) return null
        val extension = file.extension.lowercase(Locale.getDefault())
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: when (extension) {
                "json" -> "application/json"
                "md" -> "text/markdown"
                "kt" -> "text/x-kotlin"
                "java" -> "text/x-java"
                "xml" -> "application/xml"
                "yaml", "yml" -> "application/yaml"
                "csv" -> "text/csv"
                "properties" -> "text/plain"
                else -> null
            }
    }

    private fun resolveDirectoryOrDefault(rawUri: String?): File? {
        return if (rawUri.isNullOrBlank()) {
            appWorkspaceResolver.resolve().file.canonicalFile
        } else {
            resolveFile(rawUri)?.takeIf { !it.exists() || it.isDirectory }
        }
    }

    private fun resolveExistingFile(rawUri: String?): File? {
        return resolveFile(rawUri)?.takeIf { it.exists() }
    }

    private fun resolveFile(rawUri: String?): File? {
        return resolveLocalFile(rawUri)
    }

    private fun resolveLocalFile(rawUri: String?): File? {
        if (rawUri.isNullOrBlank()) return null
        val parsed = rawUri.toInputUri()
        return when (parsed.scheme) {
            null, "" -> File(rawUri).canonicalFile
            "file" -> parsed.path?.let(::File)?.canonicalFile
            "content" -> resolveContentUriToFile(parsed)
            else -> null
        }
    }

    private fun isSameOrDescendant(target: File, parent: File): Boolean {
        val parentPath = parent.absolutePath.trimEnd(File.separatorChar)
        val targetPath = target.absolutePath
        return targetPath == parentPath || targetPath.startsWith(parentPath + File.separator)
    }

    private fun isValidSinglePathSegment(name: String): Boolean {
        if (name == "." || name == "..") return false
        return name.none { it == '/' || it == '\\' }
    }

    override suspend fun resolveContentUriToFile(uri: String): String? {
        return withContext(Dispatchers.IO) {
            resolveLocalFile(uri)?.toFileUriString()
        }
    }

    private fun resolveContentUriToFile(uri: Uri): File? {
        val safUri = SafUriUtils.treeUriToFileUri(uri)
            ?: SafUriUtils.documentUriToFileUri(uri)
            ?: FileUtils.getPath(context, uri)?.let(::File)?.takeIf { it.exists() }?.toUri()
            ?: return null
        val path = safUri.path ?: return null
        return File(path).canonicalFile
    }

    private fun deleteRecursively(file: File) {
        if (file.isDirectory) {
            file.listFiles()?.forEach(::deleteRecursively)
        }
        if (file.exists() && !file.delete()) {
            error("Unable to delete ${file.absolutePath}")
        }
    }

    private fun copyRecursively(source: File, target: File) {
        if (source.isDirectory) {
            if (!target.exists() && !target.mkdirs()) {
                error("Unable to create directory ${target.absolutePath}")
            }
            source.listFiles()?.forEach { child ->
                copyRecursively(child, File(target, child.name))
            }
            return
        }
        target.parentFile?.mkdirs()
        source.inputStream().buffered().use { input ->
            target.outputStream().buffered().use { output ->
                input.copyTo(output)
            }
        }
        target.setLastModified(source.lastModified())
    }

    private fun DocumentFile.toAgentFileItem(itemFile: File?): AgentFileItem {
        val bytes = if (isDirectory) 0L else length()
        return AgentFileItem(
            uri = itemFile?.toFileUriString() ?: uri.toString(),
            name = name.orEmpty(),
            isDirectory = isDirectory,
            sizeBytes = bytes,
            formattedSize = formatSize(bytes),
            mimeType = type ?: itemFile?.let(::guessMimeType),
            path = itemFile?.absolutePath ?: name.orEmpty(),
            lastModified = timestampFormatter.format(lastModified()),
        )
    }

    private fun File.toFileUri(): Uri = Uri.fromFile(canonicalFile)

    private fun File.toFileUriString(): String = toFileUri().toString()

    private fun String.toInputUri(): Uri {
        val uri = toUri()
        return if (uri.scheme.isNullOrBlank()) Uri.fromFile(File(this)) else uri
    }

    private fun String.toLineList(): List<String> {
        if (isEmpty()) return emptyList()
        return split("\r\n", "\n")
    }

    private fun String.toMutableLineList(): MutableList<String> {
        return toLineList().toMutableList()
    }

    private fun String.splitToLinesPreserveEmpty(): List<String> {
        if (isEmpty()) return emptyList()
        return split("\r\n", "\n")
    }

    private fun InputStream.readSampleBytes(limit: Int): ByteArray {
        val buffer = ByteArray(limit)
        var total = 0
        while (total < limit) {
            val count = read(buffer, total, limit - total)
            if (count <= 0) break
            total += count
        }
        return if (total == buffer.size) buffer else buffer.copyOf(total)
    }

    private fun globToRegex(glob: String): String {
        val regex = StringBuilder("^")
        var index = 0
        while (index < glob.length) {
            val char = glob[index]
            when (char) {
                '*' -> {
                    val isDoubleStar = index + 1 < glob.length && glob[index + 1] == '*'
                    if (isDoubleStar) {
                        regex.append(".*")
                        index += 1
                    } else {
                        regex.append("[^/]*")
                    }
                }

                '?' -> regex.append("[^/]")
                '.', '(', ')', '+', '|', '^', '$', '@', '%', '{', '}', '[', ']', '\\' -> {
                    regex.append('\\').append(char)
                }

                else -> regex.append(char)
            }
            index += 1
        }
        regex.append('$')
        return regex.toString()
    }

    private fun FileItem.toPayload(): AgentFileItem {
        return AgentFileItem(
            uri = uri.toFileUriString(),
            name = name,
            isDirectory = isDirectory,
            sizeBytes = size,
            formattedSize = getFormattedSize(),
            mimeType = mimeType,
            path = path,
            lastModified = timestampFormatter.format(lastModified),
        )
    }

    private fun Uri.toFileUriString(): String {
        val converted = SafUriUtils.toFileUri(context, this)
        return (converted ?: this).toString()
    }

    private fun errorResult(message: String): AgentFileOperationResult.Error {
        return AgentFileOperationResult.Error(message)
    }

    private data class TextFileHandle(
        val fileUri: String,
        val displayPath: String,
        val parentDirectoryUri: String?,
        val mimeType: String?,
        val text: String,
        val lines: List<String>,
        val writer: (String) -> Boolean,
    )

    private sealed class EditResult {
        data class Success(
            val updatedText: String,
            val replacedCount: Int,
            val preview: String,
        ) : EditResult()

        data class Error(val message: String) : EditResult() {
            fun toOperationError(): AgentFileOperationResult.Error {
                return AgentFileOperationResult.Error(message)
            }
        }
    }

    private data class LineMatch(
        val lineNumber: Int,
        val content: String,
    )

    private data class ReadSnapshot(
        val totalLines: Int,
        val startLine: Int,
        val endLine: Int,
        val returnedLineCount: Int,
        val totalCharacters: Int,
        val isTruncated: Boolean,
        val lines: List<AgentFileLine>,
    )

    companion object {
        private val timestampFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US)
        private const val TEXT_SAMPLE_BYTES = 8 * 1024
        private const val MAX_UNZIP_ENTRIES = 5000
        private const val MAX_UNZIP_LIST_ITEMS = 200
        private val TEXT_MIME_TYPES = setOf(
            "application/json",
            "application/xml",
            "application/javascript",
            "application/x-sh",
            "application/yaml",
            "text/markdown",
            "text/csv",
        )
    }
}
