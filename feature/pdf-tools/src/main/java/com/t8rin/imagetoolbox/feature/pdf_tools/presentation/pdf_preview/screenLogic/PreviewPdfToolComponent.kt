/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.t8rin.imagetoolbox.feature.pdf_tools.presentation.preview.screenLogic

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.content.safeOpenInputStream
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.resources.R
import com.wanbaohe.core.ui.utils.helper.ContextUtils.isFromAppFileProvider
import com.wanbaohe.core.ui.utils.helper.ContextUtils.takePersistablePermission
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.t8rin.imagetoolbox.core.utils.fileProviderAuthority
import com.t8rin.imagetoolbox.core.utils.filename
import com.t8rin.imagetoolbox.feature.pdf_tools.domain.PdfManager
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.common.BasePdfToolComponent
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import kotlinx.coroutines.withContext

class PreviewPdfToolComponent @AssistedInject internal constructor(
    @Assisted val initialUri: Uri?,
    @Assisted componentContext: ComponentContext,
    @Assisted onGoBack: () -> Unit,
    @Assisted onNavigate: (Screen) -> Unit,
    @ApplicationContext private val context: Context,
    pdfManager: PdfManager,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val fileController: FileController,
    dispatchersHolder: DispatchersHolder
) : BasePdfToolComponent(
    onGoBack = onGoBack,
    onNavigate = onNavigate,
    dispatchersHolder = dispatchersHolder,
    componentContext = componentContext,
    pdfManager = pdfManager
) {
    override val _haveChanges: MutableState<Boolean> = mutableStateOf(false)
    override val haveChanges: Boolean by _haveChanges

    private val _uri: MutableState<Uri?> = mutableStateOf(null)
    val uri by _uri

    // initialUri 直开加载失败(如 file:// 无读权限)时置位,驱动授权引导;
    // 成功或用户另选文件时复位
    private val _loadFailed: MutableState<Boolean> = mutableStateOf(false)
    val loadFailed by _loadFailed

    private suspend fun normalizePreviewUri(uri: Uri): Uri = withContext(ioDispatcher) {
        val normalizedUri = uri.takePersistablePermission()
        if (!shouldCopyToAppStorage(normalizedUri)) return@withContext normalizedUri

        var targetFile: File? = null
        runCatching {
            val previewDir = File(context.cacheDir, "pdf-preview").apply {
                mkdirs()
            }
            val sourceName = normalizedUri.filename().orEmpty().ifBlank { "preview.pdf" }
            val targetName = sourceName.takeIf { it.endsWith(".pdf", ignoreCase = true) }
                ?: "$sourceName.pdf"
            val file = File(previewDir, "${System.currentTimeMillis()}_$targetName")
            targetFile = file

            context.contentResolver.safeOpenInputStream(normalizedUri)?.use { input ->
                file.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@runCatching normalizedUri

            FileProvider.getUriForFile(
                context,
                context.fileProviderAuthority,
                file
            )
        }.onFailure {
            targetFile?.delete()
        }.getOrElse { normalizedUri }
    }

    private fun shouldCopyToAppStorage(uri: Uri): Boolean {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT || uri.isFromAppFileProvider()) return false
        if (uri.authority == "com.android.providers.downloads.documents") return true
        // MediaStore 走运行时媒体权限即可长期读取,不必额外落缓存
        if (uri.authority == MediaStore.AUTHORITY) return false
        // 无持久化授权的临时 content://(如 WhatsApp)随时会被撤权,趁当前可读先复制到本地
        return !hasPersistedReadPermission(uri)
    }

    private fun hasPersistedReadPermission(uri: Uri): Boolean {
        return runCatching {
            val docId = if (DocumentsContract.isDocumentUri(context, uri)) {
                DocumentsContract.getDocumentId(uri)
            } else {
                null
            }
            context.contentResolver.persistedUriPermissions.any { grant ->
                grant.isReadPermission && runCatching {
                    when {
                        DocumentsContract.isTreeUri(grant.uri) && docId != null -> {
                            val treeDocId = DocumentsContract.getTreeDocumentId(grant.uri)
                            docId == treeDocId || docId.startsWith("$treeDocId/")
                        }

                        else -> grant.uri == uri
                    }
                }.getOrDefault(false)
            }
        }.getOrDefault(false)
    }

    private fun updatePreviewUri(uri: Uri) {
        componentScope.launch {
            _uri.value = normalizePreviewUri(uri)
        }
    }

    private val onLoadFailure: (Throwable) -> Unit = {
        if (initialUri != null) _loadFailed.update { true }
    }

    init {
        if (initialUri != null) {
            _loadFailed.update { false }
            checkPdf(
                uri = initialUri,
                onDecrypted = ::updatePreviewUri,
                onSuccess = ::updatePreviewUri,
                onFailure = onLoadFailure
            )
        }
    }

    fun setUri(uri: Uri?) {
        registerChangesCleared()
        _uri.update { null }
        if (uri == null) return
        _loadFailed.update { false }
        checkPdf(
            uri = uri,
            onDecrypted = ::updatePreviewUri,
            onSuccess = ::updatePreviewUri,
            onFailure = onLoadFailure
        )
    }

    override fun saveTo(
        uri: Uri
    ) = Unit

    override fun performSharing(
        onSuccess: () -> Unit,
        onFailure: (Throwable) -> Unit
    ) {
        prepareForSharing(
            onSuccess = {
                shareProvider.shareUris(it.map(Uri::toString))
                registerSave()
                onSuccess()
            },
            onFailure = onFailure
        )
    }

    override fun prepareForSharing(
        onSuccess: suspend (List<Uri>) -> Unit,
        onFailure: (Throwable) -> Unit
    ) {
        doSharing(
            action = {
                shareProvider.cacheData(
                    writeData = { writeable ->
                        fileController.transferBytes(
                            fromUri = _uri.value.toString(),
                            to = writeable
                        )
                    },
                    filename = _uri.value?.filename() ?: createTargetFilename()
                )?.let {
                    onSuccess(listOf(it.toUri()))
                    registerSave()
                }
            },
            onFailure = onFailure
        )
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            initialUri: Uri?,
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): PreviewPdfToolComponent
    }
}