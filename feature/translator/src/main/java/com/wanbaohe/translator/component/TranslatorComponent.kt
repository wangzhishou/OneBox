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

package com.wanbaohe.translator.component

import android.net.Uri
import androidx.annotation.StringRes
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.shifenmiao.common.voice.VoiceRecognizer
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.interfaces.ocr.TextRecognitionService
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.review.ReviewPromptHost
import com.wanbaohe.core.ui.review.ReviewPromptTrigger
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.translator.R
import com.wanbaohe.translator.domain.SpeechOutcome
import com.wanbaohe.translator.domain.TranslationFailure
import com.wanbaohe.translator.domain.TranslationHistoryRepository
import com.wanbaohe.translator.domain.TranslationLanguage
import com.wanbaohe.translator.domain.TranslationModelMode
import com.wanbaohe.translator.domain.TranslationOutcome
import com.wanbaohe.translator.domain.TranslationRecord
import com.wanbaohe.translator.domain.TranslationService
import com.wanbaohe.translator.domain.TranslationSpeechService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class TranslatorComponent @AssistedInject constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted("initialText") initialText: String,
    @Assisted("initialRecordId") initialRecordId: String,
    @Assisted("onGoBack") val onGoBack: () -> Unit,
    @Assisted("onOpenLocalModels") val onOpenLocalModels: () -> Unit,
    private val translationService: TranslationService,
    private val historyRepository: TranslationHistoryRepository,
    private val speechService: TranslationSpeechService,
    private val textRecognitionService: TextRecognitionService,
    val voiceRecognizer: VoiceRecognizer,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val initialRecord = historyRepository.records.value.firstOrNull { it.id == initialRecordId }
    private val _uiState = MutableStateFlow(
        TranslatorUiState(
            inputText = initialRecord?.sourceText ?: initialText.take(MAX_INPUT_LENGTH),
            outputText = initialRecord?.translatedText.orEmpty(),
            sourceLanguage = initialRecord?.sourceLanguage ?: TranslationLanguage.CHINESE,
            targetLanguage = initialRecord?.targetLanguage ?: TranslationLanguage.ENGLISH,
            currentRecordId = initialRecord?.id,
            supportedModelModes = translationService.supportedModes,
            modelNames = translationService.supportedModes.associateWith(translationService::modelName),
            isLocalModelInstalled = translationService.isLocalModelInstalled(),
        )
    )
    val uiState: StateFlow<TranslatorUiState> = _uiState.asStateFlow()

    init {
        componentScope.launch {
            historyRepository.records.collect { records ->
                _uiState.update { it.copy(history = records) }
            }
        }
        lifecycle.doOnDestroy { speechService.stop() }
    }

    fun updateInput(text: String) {
        _uiState.update {
            it.copy(
                inputText = text.take(MAX_INPUT_LENGTH),
                currentRecordId = null,
                errorRes = null,
            )
        }
    }

    fun selectTab(tab: TranslatorTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun selectSourceLanguage(language: TranslationLanguage) {
        _uiState.update {
            it.copy(
                sourceLanguage = language,
                targetLanguage = if (language != TranslationLanguage.AUTO && language == it.targetLanguage) {
                    if (language == TranslationLanguage.CHINESE) TranslationLanguage.ENGLISH
                    else TranslationLanguage.CHINESE
                } else it.targetLanguage,
                currentRecordId = null,
            )
        }
    }

    fun selectTargetLanguage(language: TranslationLanguage) {
        if (language == TranslationLanguage.AUTO) return
        _uiState.update {
            it.copy(
                targetLanguage = language,
                sourceLanguage = if (language == it.sourceLanguage) TranslationLanguage.AUTO else it.sourceLanguage,
                currentRecordId = null,
            )
        }
    }

    fun swapLanguages() {
        _uiState.update { state ->
            val oldSource = state.sourceLanguage
            val oldTarget = state.targetLanguage
            val newSource = oldTarget
            val newTarget = when (oldSource) {
                TranslationLanguage.AUTO -> if (oldTarget == TranslationLanguage.CHINESE) {
                    TranslationLanguage.ENGLISH
                } else {
                    TranslationLanguage.CHINESE
                }
                else -> oldSource
            }
            state.copy(
                sourceLanguage = newSource,
                targetLanguage = newTarget,
                inputText = state.outputText.ifBlank { state.inputText },
                outputText = if (state.outputText.isBlank()) "" else state.inputText,
                currentRecordId = null,
                errorRes = null,
            )
        }
    }

    private fun refreshLocalModelState() {
        _uiState.update {
            it.copy(
                isLocalModelInstalled = translationService.isLocalModelInstalled(),
                modelNames = it.modelNames + (
                    TranslationModelMode.LOCAL to translationService.modelName(TranslationModelMode.LOCAL)
                ),
            )
        }
    }

    fun selectModel(mode: TranslationModelMode) {
        if (mode == TranslationModelMode.LOCAL) refreshLocalModelState()
        _uiState.update {
            it.copy(
                modelMode = mode,
                errorRes = null,
            )
        }
    }

    fun translate() {
        if (_uiState.value.modelMode == TranslationModelMode.LOCAL) refreshLocalModelState()
        val snapshot = _uiState.value
        val input = snapshot.inputText.trim()
        if (snapshot.isTranslating) return
        if (input.isBlank()) {
            AppToastHost.showToast(R.string.translation_input_required)
            return
        }
        if (snapshot.modelMode == TranslationModelMode.LOCAL) {
            val errorRes = when {
                TranslationModelMode.LOCAL !in snapshot.supportedModelModes ->
                    R.string.translation_local_model_unsupported

                !snapshot.isLocalModelInstalled -> R.string.translation_local_model_missing
                else -> null
            }
            if (errorRes != null) {
                _uiState.update { it.copy(errorRes = errorRes) }
                return
            }
        }
        componentScope.launch {
            _uiState.update {
                it.copy(isTranslating = true, outputText = "", errorRes = null, currentRecordId = null)
            }
            val outcome = try {
                translationService.translate(
                    text = input,
                    sourceLanguage = snapshot.sourceLanguage,
                    targetLanguage = snapshot.targetLanguage,
                    modelMode = snapshot.modelMode,
                    onDelta = { text ->
                        _uiState.update { it.copy(outputText = text) }
                    },
                )
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                TranslationOutcome.Failed(TranslationFailure.Message(""))
            }
            when (outcome) {
                is TranslationOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            isTranslating = false,
                            outputText = outcome.result.record.translatedText,
                            currentRecordId = outcome.result.record.id,
                            modelNames = it.modelNames + (
                                snapshot.modelMode to outcome.result.record.modelName
                            ),
                        )
                    }
                    AppToastHost.showToast(R.string.translation_success)
                    ReviewPromptHost.notifySuccess(ReviewPromptTrigger.TRANSLATION_SUCCESS)
                }
                is TranslationOutcome.Failed -> handleTranslationFailure(outcome.failure)
            }
        }
    }

    private fun handleTranslationFailure(failure: TranslationFailure) {
        _uiState.update {
            it.copy(
                isTranslating = false,
                errorRes = when (failure) {
                    TranslationFailure.LocalModelMissing -> R.string.translation_local_model_missing
                    TranslationFailure.LocalModelUnsupported -> R.string.translation_local_model_unsupported
                    is TranslationFailure.Message -> R.string.translation_failed
                    TranslationFailure.LoginRequired,
                    TranslationFailure.NoPoints -> null
                },
            )
        }
        when (failure) {
            TranslationFailure.LoginRequired -> ActionUtils.showLogin(source = LOGIN_SOURCE) { translate() }
            TranslationFailure.NoPoints -> AppToastHost.showToast(com.shifenmiao.core.R.string.no_points)
            is TranslationFailure.Message -> Unit
            TranslationFailure.LocalModelMissing,
            TranslationFailure.LocalModelUnsupported -> Unit
        }
    }

    fun clearInput() {
        speechService.stop()
        _uiState.update {
            it.copy(inputText = "", outputText = "", currentRecordId = null, errorRes = null)
        }
    }

    fun recognizeImage(uri: Uri) {
        if (_uiState.value.isRecognizingImage || _uiState.value.isTranslating) return
        componentScope.launch {
            _uiState.update {
                it.copy(
                    isRecognizingImage = true,
                    ocrDownloadProgress = null,
                    outputText = "",
                    currentRecordId = null,
                    errorRes = null,
                )
            }
            try {
                val modelReady = withContext(ioDispatcher) { textRecognitionService.isModelReady() }
                if (!modelReady) {
                    val prepared = textRecognitionService.prepareModel { progress ->
                        _uiState.update { it.copy(ocrDownloadProgress = progress) }
                    }
                    if (prepared.isFailure) {
                        _uiState.update { it.copy(errorRes = R.string.translation_ocr_download_failed) }
                        return@launch
                    }
                }
                val result = textRecognitionService.recognizeText(uri)
                val text = result.getOrNull().orEmpty()
                if (result.isFailure || text.isBlank()) {
                    _uiState.update { it.copy(errorRes = R.string.translation_ocr_failed) }
                    return@launch
                }
                if (text.length > MAX_INPUT_LENGTH) {
                    AppToastHost.showToast(R.string.translation_ocr_truncated)
                }
                updateInput(text)
                translate()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update { it.copy(errorRes = R.string.translation_ocr_failed) }
            } finally {
                _uiState.update { it.copy(isRecognizingImage = false, ocrDownloadProgress = null) }
            }
        }
    }

    fun speakOutput() {
        val text = _uiState.value.outputText.trim()
        if (text.isBlank() || _uiState.value.isSpeaking) return
        componentScope.launch {
            _uiState.update { it.copy(isSpeaking = true) }
            when (val outcome = speechService.speak(text)) {
                SpeechOutcome.Success -> Unit
                SpeechOutcome.LoginRequired -> ActionUtils.showLogin(source = TTS_LOGIN_SOURCE) { speakOutput() }
                SpeechOutcome.NoPoints -> AppToastHost.showToast(com.shifenmiao.core.R.string.no_points)
                is SpeechOutcome.Failed -> AppToastHost.showToast(R.string.translation_tts_failed)
            }
            _uiState.update { it.copy(isSpeaking = false) }
        }
    }

    fun openHistory(record: TranslationRecord) {
        speechService.stop()
        _uiState.update {
            it.copy(
                currentTab = TranslatorTab.TRANSLATE,
                inputText = record.sourceText,
                outputText = record.translatedText,
                sourceLanguage = record.sourceLanguage,
                targetLanguage = record.targetLanguage,
                currentRecordId = record.id,
                errorRes = null,
            )
        }
    }

    fun toggleFavorite(id: String) {
        componentScope.launch(ioDispatcher) { historyRepository.toggleFavorite(id) }
    }

    fun deleteHistory(id: String) {
        componentScope.launch(ioDispatcher) { historyRepository.delete(id) }
    }

    fun clearHistory() {
        componentScope.launch(ioDispatcher) { historyRepository.clear() }
    }

    fun updateHistoryQuery(query: String) {
        _uiState.update { it.copy(historyQuery = query) }
    }

    fun selectHistoryFilter(filter: HistoryFilter) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun filteredHistory(): List<TranslationRecord> {
        val state = _uiState.value
        val now = System.currentTimeMillis()
        return state.history.filter { record ->
            val matchesQuery = state.historyQuery.isBlank() ||
                record.sourceText.contains(state.historyQuery, ignoreCase = true) ||
                record.translatedText.contains(state.historyQuery, ignoreCase = true)
            matchesQuery && matchesFilter(record.createdAt, now, state.historyFilter)
        }
    }

    private fun matchesFilter(timestamp: Long, now: Long, filter: HistoryFilter): Boolean {
        val age = now - timestamp
        return when (filter) {
            HistoryFilter.ALL -> true
            HistoryFilter.TODAY -> isSameDay(timestamp, now)
            HistoryFilter.WEEK -> age in 0..WEEK_MILLIS
            HistoryFilter.MONTH -> age in 0..MONTH_MILLIS
        }
    }

    private fun isSameDay(first: Long, second: Long): Boolean {
        val a = Calendar.getInstance().apply { timeInMillis = first }
        val b = Calendar.getInstance().apply { timeInMillis = second }
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            @Assisted("initialText") initialText: String,
            @Assisted("initialRecordId") initialRecordId: String,
            @Assisted("onGoBack") onGoBack: () -> Unit,
            @Assisted("onOpenLocalModels") onOpenLocalModels: () -> Unit,
        ): TranslatorComponent
    }

    companion object {
        const val MAX_INPUT_LENGTH = 500
        private const val LOGIN_SOURCE = "translator_cloud"
        private const val TTS_LOGIN_SOURCE = "translator_tts"
        private const val WEEK_MILLIS = 7L * 24 * 60 * 60 * 1000
        private const val MONTH_MILLIS = 30L * 24 * 60 * 60 * 1000
    }
}

enum class TranslatorTab { TRANSLATE, HISTORY }
enum class HistoryFilter { ALL, TODAY, WEEK, MONTH }

data class TranslatorUiState(
    val inputText: String = "",
    val outputText: String = "",
    val sourceLanguage: TranslationLanguage = TranslationLanguage.CHINESE,
    val targetLanguage: TranslationLanguage = TranslationLanguage.ENGLISH,
    val modelMode: TranslationModelMode = TranslationModelMode.DEFAULT,
    val modelNames: Map<TranslationModelMode, String> = emptyMap(),
    val supportedModelModes: List<TranslationModelMode> = listOf(
        TranslationModelMode.FAST,
        TranslationModelMode.DEFAULT,
    ),
    val currentTab: TranslatorTab = TranslatorTab.TRANSLATE,
    val currentRecordId: String? = null,
    val isTranslating: Boolean = false,
    val isSpeaking: Boolean = false,
    val isRecognizingImage: Boolean = false,
    val ocrDownloadProgress: Float? = null,
    val isLocalModelInstalled: Boolean = false,
    @StringRes val errorRes: Int? = null,
    val history: List<TranslationRecord> = emptyList(),
    val historyQuery: String = "",
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
)
