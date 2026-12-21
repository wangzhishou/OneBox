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

import com.wanbaohe.model.remote.LocalAsrModel
import com.wanbaohe.interfaces.ai.LocalAsrError
import com.wanbaohe.interfaces.ai.LocalAsrEvent
import com.wanbaohe.interfaces.ai.LocalAsrRequest
import com.wanbaohe.interfaces.ai.LocalAsrService
import com.wanbaohe.model.speech.SpeechEngineSource
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SttEvent
import com.wanbaohe.model.speech.SttInputSource
import com.wanbaohe.model.speech.SttProviderDescriptor
import com.wanbaohe.model.speech.SttProviderType
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * 端侧离线 ASR 模型适配器，复用既有 [LocalAsrService]（LiteRT-LM / Parakeet）。
 *
 * 豁免登录、核验与积分门控；支持音频文件离线转写。
 */
@Singleton
class LocalModelSttProvider @Inject constructor(
    private val localAsrService: LocalAsrService,
) : SttProvider {

    override val descriptor: SttProviderDescriptor = SttProviderDescriptor(
        providerType = SttProviderType.LOCAL_MODEL,
        source = SpeechEngineSource.LOCAL_DOWNLOADED,
        supportsOffline = true,
        supportsLiveMic = false,
        supportsAudioFile = true,
    )

    private fun installedModel(): String? =
        listOf(LocalAsrModel.RECOMMENDED_MODEL_NAME, LocalAsrModel.activeModelName)
            .distinct()
            .firstOrNull { localAsrService.isModelInstalled(it) }

    override suspend fun checkStatus(): SpeechEngineStatus {
        if (!localAsrService.isSupported()) {
            return SpeechEngineStatus.UnsupportedChannel
        }
        if (installedModel() == null) {
            return SpeechEngineStatus.ModelMissing(
                modelId = LocalAsrModel.RECOMMENDED_MODEL_NAME,
                sizeHintBytes = LocalAsrModel.RECOMMENDED_SIZE_BYTES,
            )
        }
        return SpeechEngineStatus.Ready
    }

    override fun recognize(
        sessionId: String,
        input: SttInputSource,
    ): Flow<SttEvent> = flow {
        if (input !is SttInputSource.AudioFile) {
            emit(SttEvent.Error("On-device ASR expects an audio file (WAV 16kHz PCM)"))
            return@flow
        }
        val wavFile = File(input.filePath)
        if (!wavFile.exists() || !wavFile.isFile) {
            emit(SttEvent.Error("Audio file not found"))
            return@flow
        }
        if (!localAsrService.isSupported()) {
            emit(SttEvent.Error("On-device ASR is not supported on this build channel"))
            return@flow
        }
        val model = installedModel()
        if (model == null) {
            emit(SttEvent.Error("Local ASR model is not installed"))
            return@flow
        }

        emit(SttEvent.Ready)
        val prompt = if (input.languageTag.isNotBlank()) {
            "Transcribe the following speech accurately. Language: ${input.languageTag}."
        } else {
            LocalAsrRequest.DEFAULT_TRANSCRIBE_PROMPT
        }

        val accumulated = StringBuilder()
        localAsrService.transcribe(
            LocalAsrRequest(
                sessionId = sessionId,
                wavFile = wavFile,
                modelName = model,
                prompt = prompt,
            ),
        ).collect { event ->
            when (event) {
                is LocalAsrEvent.Delta -> {
                    accumulated.append(event.text)
                    emit(SttEvent.Partial(accumulated.toString()))
                }

                is LocalAsrEvent.Completed -> {
                    val result = event.fullText.ifBlank { accumulated.toString() }
                    emit(SttEvent.Final(result))
                }

                is LocalAsrEvent.Failed -> {
                    emit(SttEvent.Error(event.error.toMessage()))
                }
            }
        }
    }

    override suspend fun finish(sessionId: String) {
        // 文件推理无需手动 stop，由 Flow 自然结束
    }

    override suspend fun cancel(sessionId: String) {
        localAsrService.cancel(sessionId)
    }

    private fun LocalAsrError.toMessage(): String = when (this) {
        LocalAsrError.UnsupportedChannel -> "Unsupported channel"
        LocalAsrError.ModelFileMissing -> "Local ASR model missing"
        LocalAsrError.InvalidAudioInput -> "Invalid audio file (use 16kHz mono PCM WAV)"
        LocalAsrError.RuntimeLoadFailed -> "Failed to load local ASR runtime"
        LocalAsrError.Cancelled -> "Cancelled"
        is LocalAsrError.Unknown -> message
    }
}
