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

package com.t8rin.imagetoolbox.feature.pdf_tools.presentation.split.screenLogic

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.core.net.toUri
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.model.ExtraDataType
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.utils.filename
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import com.t8rin.imagetoolbox.feature.pdf_tools.domain.PdfManager
import com.t8rin.imagetoolbox.feature.pdf_tools.presentation.common.BasePdfToolComponent
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.distinctUntilChanged

class SplitPdfToolComponent @AssistedInject internal constructor(
    @Assisted val initialUri: Uri?,
    @Assisted componentContext: ComponentContext,
    @Assisted onGoBack: () -> Unit,
    @Assisted onNavigate: (Screen) -> Unit,
    private val pdfManager: PdfManager,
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
    enum class SplitMode {
        Manual,
        ByInterval,
    }

    override val _haveChanges: MutableState<Boolean> = mutableStateOf(initialUri != null)
    override val haveChanges: Boolean by _haveChanges

    private val _uri: MutableState<Uri?> = mutableStateOf(initialUri)
    val uri by _uri

    private val _pages: MutableState<List<Int>?> = mutableStateOf(null)
    val pages by _pages

    private val _splitMode: MutableState<SplitMode> = mutableStateOf(SplitMode.Manual)
    val splitMode: SplitMode by _splitMode

    private val _pagesPerFile: MutableState<Int> = mutableStateOf(DEFAULT_PAGES_PER_FILE)
    val pagesPerFile: Int by _pagesPerFile

    private val _pagesCount: MutableState<Int> = mutableStateOf(0)

    val effectivePagesPerFile: Int
        get() = pagesPerFile.coerceIn(1, _pagesCount.value.coerceAtLeast(1))

    override val mimeType: MimeType.Single
        get() = when (splitMode) {
            SplitMode.Manual -> MimeType.Pdf
            SplitMode.ByInterval -> MimeType.Zip
        }

    override val extraDataType: ExtraDataType?
        get() = when (splitMode) {
            SplitMode.Manual -> ExtraDataType.Pdf
            SplitMode.ByInterval -> ExtraDataType.File
        }

    init {
        componentScope.launch {
            snapshotFlow { uri }
                .distinctUntilChanged()
                .collect {
                    _pages.update { null }
                }
        }
    }

    override fun getKey(): Pair<String, Uri?> = "split" to uri

    override fun createTargetFilename(): String = when (splitMode) {
        SplitMode.Manual -> super.createTargetFilename()
        SplitMode.ByInterval -> {
            val baseName = uri?.filename()?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                ?: "split"
            "${baseName}_split_${effectivePagesPerFile}p.zip"
        }
    }

    fun setUri(uri: Uri?) {
        if (uri == null) {
            registerChangesCleared()
        } else {
            registerChanges()
        }
        _uri.update { uri }
        checkPdf(
            uri = uri,
            onDecrypted = { _uri.value = it }
        )
    }

    fun updatePages(pages: List<Int>) {
        registerChanges()
        _pages.update { pages }
    }

    fun updatePagesCount(count: Int) {
        _pagesCount.update { count.coerceAtLeast(0) }
    }

    fun updateSplitMode(mode: SplitMode) {
        if (_splitMode.value == mode) return
        registerChanges()
        _splitMode.update { mode }
    }

    fun updatePagesPerFile(interval: Int) {
        val coerced = interval.coerceAtLeast(1)
        if (_pagesPerFile.value == coerced) return
        registerChanges()
        _pagesPerFile.update { coerced }
    }

    private suspend fun processPdf(): String {
        val currentUri = _uri.value.toString()
        return when (splitMode) {
            SplitMode.Manual -> pdfManager.splitPdf(
                uri = currentUri,
                pages = pages
            )

            SplitMode.ByInterval -> pdfManager.convertToZip(
                uri = currentUri,
                interval = effectivePagesPerFile
            )
        }
    }

    override fun saveTo(uri: Uri) {
        doSaving {
            val processed = processPdf()

            fileController.transferBytes(
                fromUri = processed,
                toUri = uri.toString()
            ).onSuccess(::registerSave)
        }
    }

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
                onSuccess(
                    listOf(
                        processPdf().toUri()
                    )
                )
                registerSave()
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
        ): SplitPdfToolComponent
    }

    private companion object {
        private const val DEFAULT_PAGES_PER_FILE = 10
    }
}
