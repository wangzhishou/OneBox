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

import com.shifenmiao.common.voice.AsrState
import com.shifenmiao.common.voice.VoiceInputEngine
import com.shifenmiao.common.voice.VoiceRecognizer
import com.shifenmiao.common.voice.resolveVoiceInputEngine
import com.shifenmiao.storage.RemoteConfigStorage
import com.wanbaohe.model.speech.SpeechEngineSource
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SttEvent
import com.wanbaohe.model.speech.SttInputSource
import com.wanbaohe.model.speech.SttProviderDescriptor
import com.wanbaohe.model.speech.SttProviderType
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

/**
 * 云端流式 STT 适配器，复用既有 [VoiceRecognizer]（自建 FunASR 网关反代 / 讯飞大模型识别）。
 */
@Singleton
class CloudSttProvider @Inject constructor(
    private val voiceRecognizer: VoiceRecognizer,
) : SttProvider {

    private val currentId = AtomicReference<String?>(null)

    override val descriptor: SttProviderDescriptor = SttProviderDescriptor(
        providerType = SttProviderType.CLOUD,
        source = SpeechEngineSource.CLOUD_PROXY,
        supportsOffline = false,
        supportsLiveMic = true,
        supportsAudioFile = false,
    )

    override fun isProxyRoute(): Boolean = true

    override suspend fun checkStatus(): SpeechEngineStatus {
        val voiceConfig = RemoteConfigStorage.getRemoteConfig().voiceInput
        val engine = resolveVoiceInputEngine(voiceConfig)
        return when (engine) {
            VoiceInputEngine.SYSTEM -> SpeechEngineStatus.UnsupportedChannel
            VoiceInputEngine.SELF, VoiceInputEngine.IFLYTEK -> SpeechEngineStatus.Ready
        }
    }

    override fun recognize(
        sessionId: String,
        input: SttInputSource,
    ): Flow<SttEvent> {
        if (input !is SttInputSource.Microphone) {
            return flow {
                emit(SttEvent.Error("Cloud streaming ASR only supports live microphone input"))
            }
        }
        return callbackFlow {
            val prepared = voiceRecognizer.prepare()
            if (prepared == null) {
                trySend(SttEvent.Error("Cloud ASR service is unavailable or not configured"))
                close()
                return@callbackFlow
            }
            val (url, appId) = prepared

            currentId.set(sessionId)
            voiceRecognizer.start(url = url, appId = appId, scope = this)
            // 已定稿分段由 VoiceRecognizer 在生产侧累计(committed / fullText):
            // 自建引擎 Finished.text 只是尾段, 讯飞 Finished.text 已是全文, 两者 fullText 语义一致。
            val stateJob = launch {
                voiceRecognizer.state.collect { state ->
                    when (state) {
                        AsrState.Idle -> Unit
                        is AsrState.Listening -> trySend(SttEvent.Partial(state.committed + state.partialText))
                        is AsrState.SegmentFinal -> trySend(SttEvent.Partial(state.committed))

                        is AsrState.Finished -> {
                            send(SttEvent.Final(state.fullText))
                            close()
                        }

                        is AsrState.TimedOut -> {
                            send(SttEvent.TimedOut(state.fullText))
                            close()
                        }

                        is AsrState.Error -> {
                            trySend(SttEvent.Error(state.message))
                            close()
                        }
                    }
                }
            }

            val rmsJob = launch {
                voiceRecognizer.rms.collect { rms ->
                    trySend(SttEvent.Rms(rms))
                }
            }

            trySend(SttEvent.Ready)

            awaitClose {
                stateJob.cancel()
                rmsJob.cancel()
                stop(sessionId)
            }
        }
    }

    override suspend fun finish(sessionId: String) {
        if (currentId.get() == sessionId) voiceRecognizer.finish()
    }

    override suspend fun cancel(sessionId: String) {
        stop(sessionId)
    }

    private fun stop(sessionId: String) {
        if (!currentId.compareAndSet(sessionId, null)) return
        voiceRecognizer.cancel()
    }
}
