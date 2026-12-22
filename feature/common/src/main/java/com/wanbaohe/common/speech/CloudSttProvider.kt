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
import com.shifenmiao.common.voice.appendAsrText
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
 * 云端流式 STT 适配器，复用既有 [VoiceRecognizer]（自建 FunASR / 讯飞 / 百度）。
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
            VoiceInputEngine.SELF,
            VoiceInputEngine.IFLYTEK,
            VoiceInputEngine.BAIDU -> SpeechEngineStatus.Ready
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
            currentId.set(sessionId)
            var readySent = false
            voiceRecognizer.start(auth = prepared, scope = this)
            // 已定稿分段由 VoiceRecognizer 在生产侧累计(committed / fullText):
            // 自建/百度的 Finished.text 可能只是尾段, 讯飞已是全文, 各引擎 fullText 语义一致。
            val stateJob = launch {
                voiceRecognizer.state.collect { state ->
                    when (state) {
                        AsrState.Idle, AsrState.Connecting -> Unit
                        is AsrState.Listening -> {
                            if (!readySent) {
                                readySent = true
                                trySend(SttEvent.Ready)
                            }
                            trySend(SttEvent.Partial(appendAsrText(state.committed, state.partialText)))
                        }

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

            // Ready 在首个 Listening(录音已真正开始)时发出, 保证工坊计时与 finish 状态对齐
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
