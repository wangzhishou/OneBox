/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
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

package com.wanbaohe.asciiart.presentation.screenLogic

import android.graphics.Bitmap
import android.net.Uri
import com.t8rin.ascii.Gradient
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.imagetoolbox.core.domain.image.ImageGetter
import com.t8rin.imagetoolbox.core.domain.image.ShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.t8rin.imagetoolbox.core.domain.image.model.Quality
import com.t8rin.imagetoolbox.core.domain.saving.FileController
import com.t8rin.imagetoolbox.core.domain.saving.model.ImageSaveTarget
import com.t8rin.imagetoolbox.core.domain.saving.model.SaveResult
import com.t8rin.imagetoolbox.core.filters.domain.model.params.AsciiParams
import com.t8rin.imagetoolbox.core.settings.domain.SettingsProvider
import com.t8rin.imagetoolbox.core.settings.presentation.model.asFontType
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.asciiart.data.AsciiStageRenderer
import com.wanbaohe.asciiart.presentation.stage.AsciiColorMode
import com.wanbaohe.asciiart.presentation.stage.AsciiSampleGrid
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class AsciiArtComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val initialUri: Uri?,
    @Assisted val onGoBack: () -> Unit,
    private val imageGetter: ImageGetter<Bitmap>,
    private val settingsProvider: SettingsProvider,
    private val fileController: FileController,
    private val shareProvider: ShareProvider,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uri: MutableState<Uri> = mutableStateOf(Uri.EMPTY)
    val uri: Uri by _uri

    private val _asciiParams: MutableState<AsciiParams> =
        mutableStateOf(AsciiParams.Default.copy(isGrayscale = true, gradient = Gradient.NORMAL.value))
    val asciiParams: AsciiParams by _asciiParams

    val gradient: String get() = asciiParams.gradient
    val fontSize: Float get() = asciiParams.fontSize

    private val _contrast: MutableState<Float> = mutableFloatStateOf(0f)
    val contrast: Float by _contrast

    private val _colorMode: MutableState<AsciiColorMode> = mutableStateOf(AsciiColorMode.ThemeInk)
    val colorMode: AsciiColorMode by _colorMode

    private val _isInvertImage: MutableState<Boolean> = mutableStateOf(false)
    val isInvertImage: Boolean by _isInvertImage

    private val _sourceBitmap: MutableState<Bitmap?> = mutableStateOf(null)
    val sourceBitmap: Bitmap? by _sourceBitmap

    private val _sampleGrid: MutableState<AsciiSampleGrid?> = mutableStateOf(null)
    val sampleGrid: AsciiSampleGrid? by _sampleGrid

    private val _isSaving: MutableState<Boolean> = mutableStateOf(false)
    val isSaving: Boolean by _isSaving

    private var loadJob: Job? = null
    private var sampleJob: Job? = null
    private var exportJob: Job? = null

    private var lutCacheGradient: String? = null
    private var lutCache: CharArray? = null

    init {
        debounce {
            initialUri?.let(::setUri)
        }
        settingsProvider.settingsState.onEach { settings ->
            _asciiParams.value = _asciiParams.value.copy(font = settings.font.asFontType())
        }.launchIn(componentScope)
    }

    fun setUri(uri: Uri) {
        loadJob?.cancel()
        sampleJob?.cancel()
        _uri.value = uri
        _sourceBitmap.value = null
        _sampleGrid.value = null
        if (uri == Uri.EMPTY) return
        loadJob = componentScope.launch {
            _isImageLoading.value = true
            try {
                val decoded = withContext(ioDispatcher) {
                    imageGetter.getImage(data = uri, originalSize = true)
                }
                if (decoded == null) {
                    reportLoadFailure()
                    return@launch
                }
                val bounded = withContext(defaultDispatcher) { capBitmap(decoded, MAX_SOURCE_EDGE) }
                val grid = withContext(defaultDispatcher) {
                    AsciiStageRenderer.sampleGrid(bounded, fontSize)
                }
                _sourceBitmap.value = bounded
                _sampleGrid.value = grid
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                reportLoadFailure()
            } finally {
                _isImageLoading.value = false
            }
        }
    }

    private fun reportLoadFailure() {
        com.wanbaohe.core.ui.utils.helper.AppToastHost.showToast(
            CoreRes.string.ui_ascii_stage_render_failed
        )
    }

    @Synchronized
    private fun getLut(): CharArray {
        val g = gradient
        lutCache?.takeIf { lutCacheGradient == g }?.let { return it }
        return AsciiStageRenderer.buildLut(g).also {
            lutCache = it
            lutCacheGradient = g
        }
    }

    fun mapCharacters(sample: AsciiSampleGrid): CharArray = AsciiStageRenderer.mapCharacters(
        sample = sample,
        lut = getLut(),
        contrast = contrast,
        invert = isInvertImage
    )

    fun convertToAsciiString(onSuccess: (String) -> Unit) {
        val sample = sampleGrid ?: return
        val snapshotChars = mapCharacters(sample)
        val cols = sample.cols
        val rows = sample.rows
        componentScope.launch {
            val text = withContext(defaultDispatcher) {
                AsciiStageRenderer.toPlainText(snapshotChars, cols, rows)
            }
            withContext(Dispatchers.Main.immediate) {
                onSuccess(text)
            }
        }
    }

    fun resetParams() {
        _asciiParams.value = AsciiParams.Default.copy(
            isGrayscale = true,
            gradient = Gradient.NORMAL.value,
            font = _asciiParams.value.font
        )
        _contrast.value = 0f
        _isInvertImage.value = false
        _colorMode.value = AsciiColorMode.ThemeInk
        scheduleGridSample()
    }

    fun setGradient(gradient: String) {
        if (gradient == _asciiParams.value.gradient || gradient.isEmpty()) return
        _asciiParams.value = _asciiParams.value.copy(gradient = gradient)
    }

    fun setFontSize(fontSize: Float) {
        val target = fontSize.coerceIn(1f, 100f).roundToInt().toFloat()
        if (target == _asciiParams.value.fontSize) return
        _asciiParams.value = _asciiParams.value.copy(fontSize = target)
        scheduleGridSample()
    }

    fun setContrast(value: Float) {
        _contrast.value = value.coerceIn(-50f, 50f)
    }

    fun setColorMode(mode: AsciiColorMode) {
        _colorMode.value = mode
    }

    fun toggleIsInvertImage() {
        _isInvertImage.value = !_isInvertImage.value
    }

    private fun scheduleGridSample() {
        val bmp = sourceBitmap ?: return
        sampleJob?.cancel()
        val targetFont = fontSize
        sampleJob = componentScope.launch {
            delay(65L)
            val grid = withContext(defaultDispatcher) {
                AsciiStageRenderer.sampleGrid(bmp, targetFont)
            }
            _sampleGrid.value = grid
        }
    }

    fun savePng(
        targetWidth: Int,
        backgroundArgb: Int,
        inkColors: IntArray,
        oneTimeSaveLocationUri: String?,
        onComplete: (Boolean) -> Unit
    ) {
        val sample = sampleGrid ?: return
        val charsSnapshot = mapCharacters(sample)
        val modeSnapshot = colorMode
        exportJob?.cancel()
        exportJob = componentScope.launch {
            _isSaving.value = true
            var saved = false
            try {
                val result = withContext(ioDispatcher) {
                    val bitmap = AsciiStageRenderer.renderExportBitmap(
                        sample = sample,
                        chars = charsSnapshot,
                        colorMode = modeSnapshot,
                        inkColors = inkColors,
                        targetWidth = targetWidth,
                        backgroundArgb = backgroundArgb
                    )
                    val bytes = ByteArrayOutputStream().use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        out.toByteArray()
                    }
                    val info = ImageInfo(
                        imageFormat = ImageFormat.Png.Lossless,
                        quality = Quality.Base(100),
                        width = bitmap.width,
                        height = bitmap.height,
                        originalUri = uri.toString()
                    )
                    fileController.save(
                        saveTarget = ImageSaveTarget(
                            imageInfo = info,
                            originalUri = uri.toString(),
                            sequenceNumber = null,
                            data = bytes,
                            filename = "AsciiArt_${System.currentTimeMillis()}",
                            imageFormat = ImageFormat.Png.Lossless,
                            overwriteOriginal = false
                        ),
                        keepOriginalMetadata = false,
                        oneTimeSaveLocationUri = oneTimeSaveLocationUri
                    )
                }
                saved = result is SaveResult.Success
                parseSaveResult(result)
                if (saved) registerSave()
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                parseSaveResult(SaveResult.Error.Exception(t))
            } finally {
                _isSaving.value = false
                onComplete(saved)
            }
        }
    }

    fun sharePng(
        targetWidth: Int,
        backgroundArgb: Int,
        inkColors: IntArray,
        onComplete: (Boolean) -> Unit
    ) {
        val sample = sampleGrid ?: return
        val charsSnapshot = mapCharacters(sample)
        val modeSnapshot = colorMode
        componentScope.launch {
            _isSaving.value = true
            var shared = false
            try {
                val bytes = withContext(ioDispatcher) {
                    val bitmap = AsciiStageRenderer.renderExportBitmap(
                        sample = sample,
                        chars = charsSnapshot,
                        colorMode = modeSnapshot,
                        inkColors = inkColors,
                        targetWidth = targetWidth,
                        backgroundArgb = backgroundArgb
                    )
                    ByteArrayOutputStream().use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        out.toByteArray()
                    }
                }
                withContext(Dispatchers.Main.immediate) {
                    shareProvider.shareByteArray(
                        byteArray = bytes,
                        filename = "AsciiArt_${System.currentTimeMillis()}.png"
                    )
                }
                shared = true
            } catch (_: Throwable) {
            } finally {
                _isSaving.value = false
                onComplete(shared)
            }
        }
    }

    private fun capBitmap(source: Bitmap, maxEdge: Int): Bitmap {
        val m = maxOf(source.width, source.height)
        if (m <= maxEdge) return source
        val scale = maxEdge.toFloat() / m
        return Bitmap.createScaledBitmap(
            source,
            (source.width * scale).toInt().coerceAtLeast(1),
            (source.height * scale).toInt().coerceAtLeast(1),
            true
        )
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialUri: Uri?,
            onGoBack: () -> Unit,
        ): AsciiArtComponent
    }

    companion object {
        private const val MAX_SOURCE_EDGE = 2048
    }
}
