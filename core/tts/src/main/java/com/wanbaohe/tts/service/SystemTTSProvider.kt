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

package com.wanbaohe.tts.service

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.shifenmiao.model.tts.TTSConfig
import com.shifenmiao.model.tts.TTSProviderDescriptor
import com.shifenmiao.model.tts.TTSProviderType
import com.shifenmiao.model.tts.TTSSpeechRequest
import com.shifenmiao.tts.service.TTSProvider
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.model.speech.SpeechEngineSource
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SpeechVoiceOption
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 手机自带系统离线语音合成（基于 Android [TextToSpeech.synthesizeToFile]）。
 *
 * 特点：
 * - 零包体增量，离线可用，豁免登录、核验与积分门控；
 * - 临时 WAV 落在 [StorageDirectory.TTS_CACHE]，读取字节后立即清理；
 * - 支持动态发现设备已安装的语音包与语速调节。
 */
@Singleton
class SystemTTSProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageRegistry: AppStorageRegistry,
) : TTSProvider {

    override val descriptor = TTSProviderDescriptor(
        type = TTSProviderType.SYSTEM,
        defaultModel = DEFAULT_MODEL,
        defaultVoice = DEFAULT_VOICE,
        supportedVoices = listOf(DEFAULT_VOICE),
        isSelectable = true,
        source = SpeechEngineSource.SYSTEM,
        supportsOffline = true,
        outputExtension = "wav",
    )

    private val mutex = Mutex()
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var idleRelease: Job? = null
    private var cachedEngine: TextToSpeech? = null

    override fun isProxyRoute(config: TTSConfig): Boolean = false

    override suspend fun checkStatus(config: TTSConfig): SpeechEngineStatus =
        withContext(Dispatchers.IO) {
            try {
                mutex.withLock {
                    withEngine { engine ->
                        val voices = engine.voices.orEmpty()
                        if (voices.isNotEmpty() || engine.defaultVoice != null) SpeechEngineStatus.Ready
                        else SpeechEngineStatus.Unavailable("No installed voice")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (error: Throwable) {
                SpeechEngineStatus.Unavailable(error.message ?: "System TTS unavailable")
            }
        }

    override suspend fun listVoices(config: TTSConfig): List<SpeechVoiceOption> =
        withContext(Dispatchers.IO) {
            try {
                mutex.withLock {
                    withEngine { engine ->
                        val all = engine.voices.orEmpty()
                        val offline = all.filterNot { it.isNetworkConnectionRequired }
                        val source = offline.ifEmpty { all }
                            .sortedWith(compareBy<Voice>({ it.locale.toLanguageTag() }, { it.isNetworkConnectionRequired }, { -it.quality }, { it.name }))
                        buildList {
                            add(
                                SpeechVoiceOption(
                                    id = DEFAULT_VOICE,
                                    displayName = DEFAULT_VOICE,
                                    languageTag = Locale.getDefault().toLanguageTag(),
                                    isLocal = true,
                                )
                            )
                            val counts = mutableMapOf<Locale, Int>()
                            source.forEach { voice ->
                                val index = counts.getOrDefault(voice.locale, 0) + 1
                                counts[voice.locale] = index
                                val qualityTag = when {
                                    voice.quality >= Voice.QUALITY_VERY_HIGH -> "HQ"
                                    voice.quality >= Voice.QUALITY_HIGH -> "HD"
                                    else -> null
                                }
                                val label = listOfNotNull("#$index", qualityTag).joinToString(" ")
                                add(
                                    SpeechVoiceOption(
                                        id = voice.name,
                                        displayName = label,
                                        languageTag = voice.locale.toLanguageTag(),
                                        isLocal = !voice.isNetworkConnectionRequired,
                                    )
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                super.listVoices(config)
            }
        }

    override suspend fun synthesize(
        config: TTSConfig,
        request: TTSSpeechRequest,
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        storageRegistry.prepare(StorageDirectory.TTS_CACHE)
        val cacheDir = storageRegistry.dir(StorageDirectory.TTS_CACHE)
        val tempFile = File(cacheDir, "sys_tmp_${UUID.randomUUID()}.wav")
        try {
            synthesizeToFile(config, request, tempFile).getOrThrow()
            Result.success(tempFile.readBytes())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        } finally {
            tempFile.delete()
        }
    }

    override suspend fun synthesizeToFile(
        config: TTSConfig,
        request: TTSSpeechRequest,
        outputFile: File,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val text = request.input.trim()
        if (text.isEmpty()) return@withContext Result.failure(IllegalArgumentException("TTS input text is blank"))
        outputFile.parentFile?.mkdirs()
        val tempFile = File(outputFile.parentFile, "sys_tmp_${UUID.randomUUID()}.wav")
        try {
            mutex.withLock {
                withEngine { engine ->
                    applyVoiceAndSpeed(engine, request.voice, request.speed)
                    synthesizeToTempFile(engine, text, tempFile)
                }
            }
            check(tempFile.exists() && tempFile.length() > 0L) {
                "System TTS produced empty audio file"
            }
            if (outputFile.exists()) outputFile.delete()
            if (!tempFile.renameTo(outputFile)) {
                tempFile.copyTo(outputFile, overwrite = true)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    private fun applyVoiceAndSpeed(
        engine: TextToSpeech,
        voiceId: String,
        speed: Double,
    ) {
        val rate = speed.toFloat().coerceIn(0.25f, 3.0f)
        engine.setSpeechRate(rate)

        val allVoices = engine.voices.orEmpty()
        val preferredPool = allVoices.filterNot { it.isNetworkConnectionRequired }.ifEmpty { allVoices }
        val locale = Locale.getDefault()
        val voice = if (voiceId.isBlank() || voiceId == DEFAULT_VOICE) {
            preferredPool.firstOrNull { it.locale == locale }
                ?: preferredPool.firstOrNull { it.locale.language == locale.language }
                ?: engine.defaultVoice
                ?: preferredPool.firstOrNull()
        } else {
            allVoices.firstOrNull { it.name == voiceId }
        }
        if (voice != null) {
            check(engine.setVoice(voice) == TextToSpeech.SUCCESS)
        } else {
            val status = engine.setLanguage(locale)
            check(status != TextToSpeech.LANG_MISSING_DATA && status != TextToSpeech.LANG_NOT_SUPPORTED)
        }
    }

    private suspend fun synthesizeToTempFile(
        engine: TextToSpeech,
        text: String,
        outputFile: File,
    ) = withTimeout(SYNTHESIS_TIMEOUT_MS) {
        val utteranceId = UUID.randomUUID().toString()
        suspendCancellableCoroutine<Unit> { continuation ->
            engine.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                    override fun onStart(id: String?) = Unit

                    override fun onDone(id: String?) {
                        if (id == utteranceId && continuation.isActive) {
                            continuation.resume(Unit)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id == utteranceId && continuation.isActive) {
                            continuation.resumeWithException(
                                IllegalStateException("System TTS synthesis failed")
                            )
                        }
                    }

                    override fun onError(id: String?, errorCode: Int) {
                        if (id == utteranceId && continuation.isActive) {
                            continuation.resumeWithException(
                                IllegalStateException("System TTS synthesis failed (code=$errorCode)")
                            )
                        }
                    }
                }
            )
            continuation.invokeOnCancellation {
                engine.stop()
            }
            val result = engine.synthesizeToFile(text, Bundle(), outputFile, utteranceId)
            if (result != TextToSpeech.SUCCESS && continuation.isActive) {
                continuation.resumeWithException(
                    IllegalStateException("TextToSpeech.synthesizeToFile returned $result")
                )
            }
        }
    }

    // 仅在 mutex 内使用。连续查询、试听复用连接，空闲后释放 Binder 和系统资源。
    private suspend fun <T> withEngine(block: suspend (TextToSpeech) -> T): T {
        idleRelease?.cancel()
        val engine = cachedEngine ?: createEngine().also { cachedEngine = it }
        try {
            return block(engine)
        } catch (e: CancellationException) {
            // 正常协程取消只中止本次合成，不销毁复用的系统 TTS Binder 连接
            try {
                engine.stop()
            } catch (_: Exception) {
            }
            throw e
        } catch (failure: Throwable) {
            cachedEngine = null
            engine.shutdown()
            throw failure
        } finally {
            if (cachedEngine === engine) idleRelease = engineScope.launch {
                delay(20_000)
                mutex.withLock {
                    if (cachedEngine === engine) {
                        cachedEngine = null
                        engine.shutdown()
                    }
                }
            }
        }
    }

    private suspend fun createEngine(): TextToSpeech {
        var instance: TextToSpeech? = null
        try {
            return withTimeout(INIT_TIMEOUT_MS) {
                withContext(Dispatchers.Main.immediate) {
                    suspendCancellableCoroutine { continuation ->
                        val handler = android.os.Handler(android.os.Looper.getMainLooper())
                        instance = TextToSpeech(context) { status ->
                            handler.post {
                                if (!continuation.isActive) return@post
                                if (status == TextToSpeech.SUCCESS) continuation.resume(requireNotNull(instance))
                                else continuation.resumeWithException(IllegalStateException("TTS init: $status"))
                            }
                        }
                    }
                }
            }
        } catch (failure: Throwable) {
            instance?.shutdown()
            throw failure
        }
    }

    companion object {
        const val DEFAULT_MODEL = "android-tts"
        const val DEFAULT_VOICE = "system_default"
        private const val INIT_TIMEOUT_MS = 10_000L
        private const val SYNTHESIS_TIMEOUT_MS = 60_000L
    }
}
