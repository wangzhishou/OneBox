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

package com.wanbaohe.common.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.wanbaohe.model.speech.SpeechEngineSource
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SttEvent
import com.wanbaohe.model.speech.SttInputSource
import com.wanbaohe.model.speech.SttProviderDescriptor
import com.wanbaohe.model.speech.SttProviderType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/**
 * 基于 Android 系统 `SpeechRecognizer` 的 STT 实现。
 *
 * 豁免登录与积分门控；仅支持实时麦克风输入，不支持本地文件直接转录。
 */
@Singleton
class SystemSttProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : SttProvider {

    override val descriptor: SttProviderDescriptor = SttProviderDescriptor(
        providerType = SttProviderType.SYSTEM,
        source = SpeechEngineSource.SYSTEM,
        supportsOffline = false,
        supportsLiveMic = true,
        supportsAudioFile = false,
    )

    private val activeRecognizers = ConcurrentHashMap<String, SpeechRecognizer>()

    override suspend fun checkStatus(): SpeechEngineStatus = withContext(Dispatchers.Main) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechEngineStatus.Ready
        } else {
            SpeechEngineStatus.Unavailable("System speech recognition service unavailable")
        }
    }

    override fun recognize(
        sessionId: String,
        input: SttInputSource,
    ): Flow<SttEvent> {
        if (input !is SttInputSource.Microphone) {
            return flow {
                emit(SttEvent.Error("System speech recognizer only supports live microphone input"))
            }
        }
        return callbackFlow {
            var recognizer: SpeechRecognizer? = null
            withContext(Dispatchers.Main) {
                if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                    trySend(SttEvent.Error("System speech recognition service unavailable"))
                    close()
                    return@withContext
                }
                val instance = SpeechRecognizer.createSpeechRecognizer(context)
                recognizer = instance
                activeRecognizers[sessionId] = instance
                instance.setRecognitionListener(
                    object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            trySend(SttEvent.Ready)
                        }

                        override fun onBeginningOfSpeech() = Unit

                        override fun onRmsChanged(rmsdB: Float) {
                            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                            trySend(SttEvent.Rms(normalized))
                        }

                        override fun onBufferReceived(buffer: ByteArray?) = Unit

                        override fun onEndOfSpeech() = Unit

                        override fun onError(error: Int) {
                            val message = errorMessage(error)
                            trySend(SttEvent.Error(message))
                            close()
                        }

                        override fun onResults(results: Bundle?) {
                            val text = results
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                .orEmpty()
                            trySend(SttEvent.Final(text))
                            close()
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            val text = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                .orEmpty()
                            if (text.isNotEmpty()) {
                                trySend(SttEvent.Partial(text))
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) = Unit
                    },
                )
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    val lang = input.languageTag.ifBlank { Locale.getDefault().toLanguageTag() }
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                }
                instance.startListening(intent)
            }

            awaitClose {
                val toDestroy = activeRecognizers.remove(sessionId) ?: recognizer
                if (toDestroy != null) {
                    toDestroy.postDestroyOnMain()
                }
            }
        }
    }

    override suspend fun finish(sessionId: String) {
        withContext(Dispatchers.Main) {
            activeRecognizers[sessionId]?.stopListening()
        }
    }

    override suspend fun cancel(sessionId: String) {
        withContext(Dispatchers.Main) {
            activeRecognizers.remove(sessionId)?.let { recognizer ->
                runCatching { recognizer.cancel() }
                runCatching { recognizer.destroy() }
            }
        }
    }

    private fun SpeechRecognizer.postDestroyOnMain() {
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        mainHandler.post {
            runCatching { cancel() }
            runCatching { destroy() }
        }
    }

    private fun errorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
        SpeechRecognizer.ERROR_CLIENT -> "Speech client error"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
        SpeechRecognizer.ERROR_NETWORK -> "Network error"
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
        SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy"
        SpeechRecognizer.ERROR_SERVER -> "Speech server error"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input"
        else -> "Speech recognition error ($code)"
    }
}
