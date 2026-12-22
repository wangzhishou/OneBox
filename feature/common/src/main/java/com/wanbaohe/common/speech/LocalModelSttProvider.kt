/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.common.speech

import com.shifenmiao.common.voice.PcmAudioRecorder
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.interfaces.ai.LocalAsrError
import com.wanbaohe.interfaces.ai.LocalAsrEvent
import com.wanbaohe.interfaces.ai.LocalAsrRequest
import com.wanbaohe.interfaces.ai.LocalAsrService
import com.wanbaohe.model.remote.LocalAsrModel
import com.wanbaohe.model.speech.SpeechEngineSource
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SttEvent
import com.wanbaohe.model.speech.SttInputSource
import com.wanbaohe.model.speech.SttProviderDescriptor
import com.wanbaohe.model.speech.SttProviderType
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/**
 * 端侧离线 ASR 模型适配器，复用既有 [LocalAsrService]（LiteRT-LM / Whisper Tiny）。
 *
 * 豁免登录、核验与积分门控；支持音频文件离线转写，并复用 [PcmAudioRecorder] 支持端侧离线麦克风录音转写。
 */
@Singleton
class LocalModelSttProvider @Inject constructor(
    private val localAsrService: LocalAsrService,
    private val storage: AppStorageRegistry,
) : SttProvider {

    private class LiveMicSession(
        val recorder: PcmAudioRecorder,
        val finishSignal: CompletableDeferred<Boolean>,
    )

    private val activeMicSessions = ConcurrentHashMap<String, LiveMicSession>()

    override val descriptor: SttProviderDescriptor = SttProviderDescriptor(
        providerType = SttProviderType.LOCAL_MODEL,
        source = SpeechEngineSource.LOCAL_DOWNLOADED,
        supportsOffline = true,
        supportsLiveMic = true,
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
    ): Flow<SttEvent> = when (input) {
        is SttInputSource.AudioFile -> recognizeFile(sessionId, input)
        is SttInputSource.Microphone -> recognizeMicrophone(sessionId, input)
    }

    private fun recognizeFile(
        sessionId: String,
        input: SttInputSource.AudioFile,
    ): Flow<SttEvent> = flow {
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
        transcribeWav(
            sessionId = sessionId,
            wavFile = wavFile,
            model = model,
            languageTag = input.languageTag,
            emitEvent = { emit(it) },
        )
    }

    private fun recognizeMicrophone(
        sessionId: String,
        input: SttInputSource.Microphone,
    ): Flow<SttEvent> = channelFlow {
        if (!localAsrService.isSupported()) {
            send(SttEvent.Error("On-device ASR is not supported on this build channel"))
            return@channelFlow
        }
        val model = installedModel()
        if (model == null) {
            send(SttEvent.Error("Local ASR model is not installed"))
            return@channelFlow
        }

        val tempWav = withContext(Dispatchers.IO) {
            val dir = storage.prepare(StorageDirectory.SPEECH_TEMP)
            File.createTempFile("stt-mic-", ".wav", dir)
        }
        val recorder = PcmAudioRecorder()
        val finishSignal = CompletableDeferred<Boolean>()
        val session = LiveMicSession(recorder = recorder, finishSignal = finishSignal)
        activeMicSessions[sessionId] = session

        val pcmBytes = AtomicLong(0L)
        val streamLock = Any()
        var output: BufferedOutputStream? = null
        try {
            withContext(Dispatchers.IO) {
                val stream = BufferedOutputStream(FileOutputStream(tempWav))
                // 预留 44 字节 WAV 头，录音结束后回填长度与 PCM 格式头
                stream.write(ByteArray(WAV_HEADER_SIZE))
                synchronized(streamLock) {
                    output = stream
                }
            }
            recorder.start(
                onChunk = { chunk ->
                    synchronized(streamLock) {
                        val currentOut = output ?: return@start
                        val currentBytes = pcmBytes.get()
                        if (currentBytes >= MAX_LIVE_MIC_BYTES) {
                            finishSignal.complete(true)
                            return@start
                        }
                        val writable = minOf(chunk.size.toLong(), MAX_LIVE_MIC_BYTES - currentBytes).toInt()
                        if (writable > 0) {
                            runCatching {
                                currentOut.write(chunk, 0, writable)
                                pcmBytes.addAndGet(writable.toLong())
                            }.onFailure {
                                finishSignal.complete(false)
                            }
                        }
                        if (pcmBytes.get() >= MAX_LIVE_MIC_BYTES) {
                            finishSignal.complete(true)
                        }
                    }
                },
                onRms = { rms ->
                    trySend(SttEvent.Rms(rms.toFloat()))
                },
            )
            send(SttEvent.Ready)

            val shouldTranscribe = finishSignal.await()
            withContext(Dispatchers.IO) {
                recorder.stop()
                synchronized(streamLock) {
                    try { output?.flush() } catch (_: Exception) {}
                    try { output?.close() } catch (_: Exception) {}
                    output = null
                }
            }
            activeMicSessions.remove(sessionId)

            if (!shouldTranscribe) return@channelFlow
            val recordedBytes = pcmBytes.get()
            if (recordedBytes <= 0L) {
                send(SttEvent.Error("No speech recorded"))
                return@channelFlow
            }
            withContext(Dispatchers.IO) {
                writeWavHeader(tempWav, recordedBytes)
            }
            transcribeWav(
                sessionId = sessionId,
                wavFile = tempWav,
                model = model,
                languageTag = input.languageTag,
                emitEvent = { send(it) },
            )
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            send(SttEvent.Error(e.message ?: "On-device recording failed"))
        } finally {
            activeMicSessions.remove(sessionId)
            recorder.stop()
            synchronized(streamLock) {
                try { output?.close() } catch (_: Exception) {}
                output = null
            }
            tempWav.delete()
        }
    }

    private suspend fun transcribeWav(
        sessionId: String,
        wavFile: File,
        model: String,
        languageTag: String,
        emitEvent: suspend (SttEvent) -> Unit,
    ) {
        // 静音前置判断:无声/近无声输入直接定稿为空,端侧模型对静音段会产生幻觉文本。
        if (isSilent(wavFile)) {
            emitEvent(SttEvent.Final(""))
            return
        }
        val prompt = if (languageTag.isNotBlank()) {
            "Transcribe the following speech accurately. Language: $languageTag."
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
                    emitEvent(SttEvent.Partial(accumulated.toString()))
                }

                is LocalAsrEvent.Completed -> {
                    val result = event.fullText.ifBlank { accumulated.toString() }
                    emitEvent(SttEvent.Final(result))
                }

                is LocalAsrEvent.Failed -> {
                    emitEvent(SttEvent.Error(event.error.toMessage()))
                }
            }
        }
    }

    override suspend fun finish(sessionId: String) {
        activeMicSessions[sessionId]?.finishSignal?.complete(true)
    }

    override suspend fun cancel(sessionId: String) {
        activeMicSessions.remove(sessionId)?.let { session ->
            session.finishSignal.complete(false)
            session.recorder.stop()
        }
        localAsrService.cancel(sessionId)
    }

    /** 按 100ms 窗口取全文最大 RMS,避免长录音前导静音掩盖后段语音;读文件失败时不拦截转写。 */
    private suspend fun isSilent(wavFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            RandomAccessFile(wavFile, "r").use { raf ->
                val pcmBytes = (raf.length() - WAV_HEADER_SIZE).coerceAtLeast(0L)
                if (pcmBytes <= 0L) return@runCatching true
                raf.seek(WAV_HEADER_SIZE.toLong())
                val window = ByteArray(SILENCE_WINDOW_BYTES)
                var maxRms = 0.0
                var remaining = pcmBytes
                while (remaining > 0) {
                    val read = raf.read(window, 0, minOf(window.size.toLong(), remaining).toInt())
                    if (read <= 0) break
                    remaining -= read
                    val samples = ByteBuffer.wrap(window, 0, read - read % 2).order(ByteOrder.LITTLE_ENDIAN)
                    var sumSquares = 0.0
                    var count = 0
                    while (samples.remaining() >= 2) {
                        val sample = samples.short.toInt()
                        sumSquares += sample * sample
                        count++
                    }
                    if (count > 0) maxRms = maxOf(maxRms, kotlin.math.sqrt(sumSquares / count))
                }
                maxRms < SILENCE_MAX_RMS
            }
        }.getOrDefault(false)
    }

    private fun writeWavHeader(file: File, pcmDataBytes: Long) {
        val sampleRate = PcmAudioRecorder.SAMPLE_RATE
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val dataSize = pcmDataBytes.coerceAtMost(Int.MAX_VALUE.toLong() - 36L).toInt()
        val header = ByteBuffer.allocate(WAV_HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0L)
            raf.write(header)
        }
    }

    private fun LocalAsrError.toMessage(): String = when (this) {
        LocalAsrError.UnsupportedChannel -> "Unsupported channel"
        LocalAsrError.ModelFileMissing -> "Local ASR model missing"
        LocalAsrError.InvalidAudioInput -> "Invalid audio file (use 16kHz mono PCM WAV)"
        LocalAsrError.RuntimeLoadFailed -> "Failed to load local ASR runtime"
        LocalAsrError.Cancelled -> "Cancelled"
        is LocalAsrError.Unknown -> message
    }

    private companion object {
        const val WAV_HEADER_SIZE = 44
        /** 端侧离线录音上限 3 分钟（16kHz * 2B * 180s ≈ 5.76 MB） */
        const val MAX_LIVE_MIC_BYTES = 16000L * 2L * 180L
        /** 静音探测窗口:16kHz 单声道 16bit 的 100ms 字节数 */
        const val SILENCE_WINDOW_BYTES = 3200
        /** 16bit PCM 满幅 32768 的约 1%,低于此 RMS 视为静音(环境底噪通常 < 200) */
        const val SILENCE_MAX_RMS = 350.0
    }
}
