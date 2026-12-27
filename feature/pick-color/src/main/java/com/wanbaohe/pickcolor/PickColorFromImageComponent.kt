/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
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

package com.wanbaohe.pickcolor

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.model.color.ColorPickHistoryEntry
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportConfig
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.feature.pick_color.domain.ColorPickHistoryRepository
import com.wanbaohe.core.resources.illustration.CampsiteIllustration
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.pickcolor.study.ColorStudyService
import com.wanbaohe.pickcolor.study.ExportResult
import com.wanbaohe.pickcolor.study.Output
import com.wanbaohe.pickcolor.study.StudyEditor
import com.wanbaohe.pickcolor.study.StudyExportService
import com.wanbaohe.pickcolor.study.StudySource
import dagger.Lazy
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal enum class PickColorTab { STUDY, PICK, HISTORY }

class PickColorFromImageComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUri: Uri?,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    private val imageGetter: ImageGetter<Bitmap>,
    private val repository: ColorPickHistoryRepository,
    private val analysis: ColorStudyService,
    private val exporter: Lazy<StudyExportService>,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    internal var editor by mutableStateOf<StudyEditor?>(null)
        private set
    internal var example by mutableStateOf<StudyEditor?>(null)
        private set
    internal var tab by mutableStateOf(PickColorTab.STUDY)
        private set
    internal var color by mutableStateOf(Color.Unspecified)
        private set
    internal var pickedPosition by mutableStateOf(Offset.Unspecified)
        private set
    internal var history by mutableStateOf(emptyList<ColorPickHistoryEntry>())
        private set
    internal var failed by mutableStateOf(false)
        private set
    internal var exporting by mutableStateOf(false)
        private set
    internal var config by mutableStateOf(ImageExportConfig(format = ImageFormat.Png.Lossless))
    internal var outputWidth by mutableStateOf(1080)

    private val historyLock = Mutex()
    private var loadJob: Job? = null
    private var beforeHistory = PickColorTab.STUDY

    init {
        historyAction { load() }
        initialUri?.let(::load)
    }

    internal fun loadExample(title: String, subtitle: String) {
        if (editor != null || isImageLoading) return
        if (example?.study?.let { it.title == title && it.subtitle == subtitle } == true) return
        load(null, title, subtitle)
    }

    internal fun load(uri: Uri) = load(uri, "", "")

    private fun load(uri: Uri?, title: String, subtitle: String) {
        loadJob?.cancel()
        _isImageLoading.value = uri != null
        loadJob = componentScope.launch {
            try {
                val next = withContext(defaultDispatcher) {
                    val image = if (uri == null) CampsiteIllustration.toBitmap(width = 864) else {
                        imageGetter.getImage(data = uri, size = 4000) ?: return@withContext null
                    }
                    val source = analysis.analyze(image)
                    val study = if (uri == null) {
                        source.campsiteStudy().copy(title = title, subtitle = subtitle)
                    } else source.generate()
                    StudyEditor(source, study, componentScope, defaultDispatcher)
                }
                if (next != null) (editor ?: example)?.let(next::inheritMarks)
                if (uri == null) example = next
                else if (next == null) failed = true
                else {
                    updateColor(Color.Unspecified)
                    editor = next
                    example = null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = uri != null
            } finally {
                if (kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == true) {
                    _isImageLoading.value = false
                }
            }
        }
    }

    // Leave the tent and the moon face clear. Read colours from the generated pixels.
    private fun StudySource.campsiteStudy() = generate(
        seeds = listOfNotNull(
            at(.756f, .348f),
            at(.128f, .484f),
            at(.535f, .216f),
            at(.872f, .704f),
            at(.605f, .859f)
        )
    )

    internal fun clearError() { failed = false }

    internal fun useExample() {
        editor = example ?: return
        example = null
    }

    internal fun selectTab(next: PickColorTab) {
        if (next == PickColorTab.HISTORY && tab != next) beforeHistory = tab
        tab = next
    }

    internal fun back() {
        when (tab) {
            PickColorTab.HISTORY -> tab = beforeHistory
            PickColorTab.PICK -> tab = PickColorTab.STUDY
            PickColorTab.STUDY -> onGoBack()
        }
    }

    internal fun updateColor(next: Color) {
        pickedPosition = Offset.Unspecified
        color = next
    }

    internal fun pickPixel(x: Float, y: Float) {
        val image = editor?.source?.image ?: return
        val col = (x * image.width).toInt().coerceIn(0, image.width - 1)
        val row = (y * image.height).toInt().coerceIn(0, image.height - 1)
        pickedPosition = Offset((col + .5f) / image.width, (row + .5f) / image.height)
        color = Color(image.getPixel(col, row))
    }

    private fun historyAction(action: ColorPickHistoryRepository.() -> List<ColorPickHistoryEntry>) {
        componentScope.launch {
            historyLock.withLock { history = withContext(ioDispatcher) { repository.action() } }
        }
    }

    internal fun recordColor(value: Color) {
        if (value.isSpecified) historyAction { record(value.toArgb()) }
    }

    internal fun toggleFavorite(argb: Int) = historyAction {
        setFavorite(argb, !history.any { it.argb == argb && it.isFavorite })
    }

    internal fun removeHistoryEntry(argb: Int) = historyAction { remove(argb) }
    internal fun clearHistory() = historyAction { clear(); emptyList() }

    internal fun applyHistoryColor(argb: Int) {
        updateColor(Color(argb))
        recordColor(color)
        if (editor != null) tab = PickColorTab.PICK
    }

    internal fun export(
        action: Output,
        location: String?,
        onComplete: (ExportResult) -> Unit,
        onFailure: (Throwable) -> Unit,
    ) {
        val current = editor ?: return
        if (exporting || current.busy || current.study.samples.isEmpty()) return
        exporting = true
        componentScope.launch {
            try {
                onComplete(exporter.get().export(current.source, current.study, config, outputWidth, action, location))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                onFailure(e)
            } finally {
                exporting = false
            }
        }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUri: Uri?,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): PickColorFromImageComponent
    }
}
