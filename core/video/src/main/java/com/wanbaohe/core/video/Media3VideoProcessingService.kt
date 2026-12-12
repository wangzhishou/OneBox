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
 */

package com.wanbaohe.core.video

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.InAppMp4Muxer
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.shifenmiao.core.R
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.wanbaohe.core.interfaces.video.AudioExtractSpec
import com.wanbaohe.core.interfaces.video.AudioOutputFormat
import com.wanbaohe.core.interfaces.video.VideoCodecOption
import com.wanbaohe.core.interfaces.video.VideoEstimateResult
import com.wanbaohe.core.interfaces.video.VideoExportSpec
import com.wanbaohe.core.interfaces.video.VideoMetadata
import com.wanbaohe.core.interfaces.video.VideoProcessingErrorCode
import com.wanbaohe.core.interfaces.video.VideoProcessingResult
import com.wanbaohe.core.interfaces.video.VideoProcessingService
import com.wanbaohe.core.interfaces.video.VideoTaskState
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@OptIn(UnstableApi::class)
@Singleton
class Media3VideoProcessingService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val metadataExtractor: VideoMetadataExtractor,
    private val thumbnailSampler: VideoThumbnailSampler,
    private val wavAudioExtractor: WavAudioExtractor,
    private val mediaStoreSaver: VideoMediaStoreSaver,
    private val storageRegistry: AppStorageRegistry,
    private val activityLogRecorder: ActivityLogRecorder,
) : VideoProcessingService {

    override suspend fun inspect(uri: Uri): Result<VideoMetadata> {
        return metadataExtractor.extract(uri)
    }

    override fun estimateOutput(
        metadata: VideoMetadata,
        spec: VideoExportSpec,
    ): VideoEstimateResult {
        return VideoBitrateCalculator.estimateVideo(metadata, spec)
    }

    override fun estimateAudioOutputSizeBytes(
        metadata: VideoMetadata,
        spec: AudioExtractSpec,
    ): Long {
        return VideoBitrateCalculator.estimateAudioBytes(metadata, spec)
    }

    override suspend fun sampleThumbnails(
        uri: Uri,
        count: Int,
        targetHeightPx: Int,
    ): List<String> {
        return thumbnailSampler.sample(uri = uri, count = count, targetHeightPx = targetHeightPx)
    }

    override fun processVideo(
        inputUri: Uri,
        spec: VideoExportSpec,
        actorType: String,
        runInForegroundService: Boolean,
    ): Flow<VideoTaskState> = callbackFlow {
        val cancelled = AtomicBoolean(false)
        val completed = AtomicBoolean(false)
        val startElapsed = SystemClock.elapsedRealtime()
        var tempFile: File? = null
        val fgTitle = spec.outputFileName?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.video_tools_title)

        val job = launch(Dispatchers.IO) {
            try {
                trySend(VideoTaskState.Preparing)
                val metadata = metadataExtractor.extract(inputUri).getOrElse { err ->
                    trySend(
                        VideoTaskState.Failed(
                            code = VideoProcessingErrorCode.SOURCE_UNAVAILABLE,
                            message = err.message ?: context.getString(R.string.attachment_read_failed),
                        )
                    )
                    close()
                    return@launch
                }

                val trimStart = spec.trimStartMs.coerceAtLeast(0L)
                val rawTrimEnd = spec.trimEndMs?.coerceAtMost(metadata.durationMs.coerceAtLeast(1L))
                val trimEnd = rawTrimEnd?.takeIf { metadata.durationMs <= 0L || it < metadata.durationMs - 100L }
                if (rawTrimEnd != null && rawTrimEnd <= trimStart + 100L) {
                    trySend(
                        VideoTaskState.Failed(
                            code = VideoProcessingErrorCode.INVALID_TRIM_RANGE,
                            message = context.getString(R.string.video_tools_export_failed),
                        )
                    )
                    close()
                    return@launch
                }

                if (runInForegroundService) {
                    VideoExportForegroundService.start(context, fgTitle) {
                        cancelled.set(true)
                        channel.close()
                    }
                }

                val estimate = VideoBitrateCalculator.estimateVideo(metadata, spec)
                val tempDir = storageRegistry.prepare(StorageDirectory.VIDEO_TOOLS_TEMP)
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val baseName = buildBaseName(spec.outputFileName ?: metadata.displayName)
                val outFileName = "${baseName}_onebox_${stamp}.mp4"
                tempFile = File(tempDir, outFileName)

                val requestedHevc = spec.codec == VideoCodecOption.H265
                val hevcAvailable = requestedHevc && isEncoderSupported(MimeTypes.VIDEO_H265)
                var fallbackToH264 = requestedHevc && !hevcAvailable
                var chosenMime = if (hevcAvailable) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264

                val exportResult: ExportResult = try {
                    runTransformer(
                        inputUri = inputUri,
                        outputFile = tempFile!!,
                        trimStartMs = trimStart,
                        trimEndMs = trimEnd,
                        videoMimeType = chosenMime,
                        audioMimeType = null,
                        targetVideoBitrateBps = estimate.targetVideoBitrateBps,
                        targetAudioBitrateBps = null,
                        shortEdgeCapPx = estimate.effectiveResolutionCap.shortEdgePx,
                        frameRateCap = spec.frameRateCap.fps,
                        rotationDegrees = spec.normalizedRotationDegrees,
                        flipHorizontal = spec.flipHorizontal,
                        removeVideo = false,
                        removeAudio = spec.muteAudio,
                        audioProcessors = emptyList(),
                        cancelled = cancelled,
                        startElapsed = startElapsed,
                        onProgress = { pct, elapsed, remaining ->
                            trySend(VideoTaskState.Progress(pct, elapsed, remaining))
                            if (runInForegroundService) {
                                VideoExportForegroundService.updateProgress(context, fgTitle, pct)
                            }
                        },
                    )
                } catch (e: ExportException) {
                    if (chosenMime == MimeTypes.VIDEO_H265 && !cancelled.get()) {
                        tempFile?.delete()
                        chosenMime = MimeTypes.VIDEO_H264
                        fallbackToH264 = true
                        runTransformer(
                            inputUri = inputUri,
                            outputFile = tempFile!!,
                            trimStartMs = trimStart,
                            trimEndMs = trimEnd,
                            videoMimeType = chosenMime,
                            audioMimeType = null,
                            targetVideoBitrateBps = estimate.targetVideoBitrateBps,
                            shortEdgeCapPx = estimate.effectiveResolutionCap.shortEdgePx,
                            frameRateCap = spec.frameRateCap.fps,
                            rotationDegrees = spec.normalizedRotationDegrees,
                            flipHorizontal = spec.flipHorizontal,
                            removeVideo = false,
                            removeAudio = spec.muteAudio,
                            audioProcessors = emptyList(),
                            cancelled = cancelled,
                            startElapsed = startElapsed,
                            onProgress = { pct, elapsed, remaining ->
                                trySend(VideoTaskState.Progress(pct, elapsed, remaining))
                                if (runInForegroundService) {
                                    VideoExportForegroundService.updateProgress(context, fgTitle, pct)
                                }
                            },
                        )
                    } else {
                        throw e
                    }
                }

                if (cancelled.get()) {
                    trySend(VideoTaskState.Cancelled)
                    close()
                    return@launch
                }

                trySend(VideoTaskState.Saving)
                // 从输出文件读取包含 rotation 矩阵的真实展示宽高，避免横屏帧+旋转标记被误报为未旋转宽高
                val (measuredWidth, measuredHeight) = readDisplayDimensions(tempFile!!)
                val fallbackSwap = spec.normalizedRotationDegrees % 180 != 0
                val fallbackWidth = exportResult.width.takeIf { it > 0 } ?: metadata.displayWidth
                val fallbackHeight = exportResult.height.takeIf { it > 0 } ?: metadata.displayHeight
                val outWidth = measuredWidth.takeIf { it > 0 }
                    ?: if (fallbackSwap) fallbackHeight else fallbackWidth
                val outHeight = measuredHeight.takeIf { it > 0 }
                    ?: if (fallbackSwap) fallbackWidth else fallbackHeight

                val saved = mediaStoreSaver.saveVideo(
                    tempFile = tempFile!!,
                    displayName = outFileName,
                    mimeType = "video/mp4",
                )
                val elapsedMs = SystemClock.elapsedRealtime() - startElapsed
                val outDuration = exportResult.approximateDurationMs.takeIf { it > 0L }
                    ?: VideoBitrateCalculator.effectiveDurationMs(metadata, trimStart, trimEnd)

                val result = VideoProcessingResult(
                    outputUri = saved.uri.toString(),
                    displayName = saved.displayName,
                    savingPath = saved.savingPath,
                    mimeType = "video/mp4",
                    isAudio = false,
                    originalSizeBytes = metadata.sizeBytes,
                    outputSizeBytes = saved.sizeBytes,
                    durationMs = outDuration,
                    width = outWidth,
                    height = outHeight,
                    usedCodec = if (chosenMime == MimeTypes.VIDEO_H265) "H.265" else "H.264",
                    fallbackToH264 = fallbackToH264,
                    usedFastTransmux = false,
                    elapsedMs = elapsedMs,
                    isPureCompression = !spec.hasTransformOrTrim(metadata.durationMs),
                )

                recordLogSafely(
                    actionType = "VIDEO_EXPORT",
                    result = result,
                    actorType = actorType,
                )

                completed.set(true)
                if (runInForegroundService) {
                    val deepLink = "onebox://screen/VideoPlayer?url=${Uri.encode(saved.uri.toString())}"
                    VideoExportForegroundService.complete(
                        context = context,
                        title = saved.displayName,
                        text = saved.savingPath,
                        deepLink = deepLink,
                    )
                }

                trySend(VideoTaskState.Success(result))
                close()
            } catch (ce: CancellationException) {
                cancelled.set(true)
                trySend(VideoTaskState.Cancelled)
                close()
            } catch (e: Exception) {
                if (cancelled.get()) {
                    trySend(VideoTaskState.Cancelled)
                } else {
                    trySend(
                        VideoTaskState.Failed(
                            code = mapErrorCode(e),
                            message = e.message ?: context.getString(R.string.video_tools_export_failed),
                        )
                    )
                }
                if (runInForegroundService) {
                    VideoExportForegroundService.stop(context)
                }
                close()
            } finally {
                runCatching { tempFile?.delete() }
            }
        }

        awaitClose {
            cancelled.set(true)
            job.cancel()
            if (runInForegroundService && !completed.get()) {
                VideoExportForegroundService.stop(context)
            }
        }
    }.flowOn(Dispatchers.IO)

    override fun extractAudio(
        inputUri: Uri,
        spec: AudioExtractSpec,
        actorType: String,
        runInForegroundService: Boolean,
    ): Flow<VideoTaskState> = callbackFlow {
        val cancelled = AtomicBoolean(false)
        val completed = AtomicBoolean(false)
        val startElapsed = SystemClock.elapsedRealtime()
        var tempFile: File? = null
        val fgTitle = spec.outputFileName?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.video_tools_action_extract_audio)

        val job = launch(Dispatchers.IO) {
            try {
                trySend(VideoTaskState.Preparing)
                val metadata = metadataExtractor.extract(inputUri).getOrElse { err ->
                    trySend(
                        VideoTaskState.Failed(
                            code = VideoProcessingErrorCode.SOURCE_UNAVAILABLE,
                            message = err.message ?: context.getString(R.string.attachment_read_failed),
                        )
                    )
                    close()
                    return@launch
                }
                if (!metadata.hasAudio) {
                    trySend(
                        VideoTaskState.Failed(
                            code = VideoProcessingErrorCode.NO_AUDIO_TRACK,
                            message = context.getString(R.string.video_tools_no_audio_track),
                        )
                    )
                    close()
                    return@launch
                }

                val trimStart = spec.trimStartMs.coerceAtLeast(0L)
                val rawTrimEnd = spec.trimEndMs?.coerceAtMost(metadata.durationMs.coerceAtLeast(1L))
                val trimEnd = rawTrimEnd?.takeIf { metadata.durationMs <= 0L || it < metadata.durationMs - 100L }
                if (rawTrimEnd != null && rawTrimEnd <= trimStart + 100L) {
                    trySend(
                        VideoTaskState.Failed(
                            code = VideoProcessingErrorCode.INVALID_TRIM_RANGE,
                            message = context.getString(R.string.video_tools_export_failed),
                        )
                    )
                    close()
                    return@launch
                }

                if (runInForegroundService) {
                    VideoExportForegroundService.start(context, fgTitle) {
                        cancelled.set(true)
                        channel.close()
                    }
                }

                val tempDir = storageRegistry.prepare(StorageDirectory.VIDEO_TOOLS_TEMP)
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val baseName = buildBaseName(spec.outputFileName ?: metadata.displayName)
                val outFileName = "${baseName}_audio_${stamp}.${spec.format.extension}"
                tempFile = File(tempDir, outFileName)

                val effectiveDurationMs = VideoBitrateCalculator.effectiveDurationMs(metadata, trimStart, trimEnd)
                var usedFastTransmux = false
                var actualDurationMs = effectiveDurationMs

                when (spec.format) {
                    AudioOutputFormat.WAV -> {
                        actualDurationMs = wavAudioExtractor.extractToWav(
                            inputUri = inputUri,
                            outputFile = tempFile!!,
                            trimStartMs = trimStart,
                            trimEndMs = trimEnd,
                            fadeInMs = spec.fadeInMs,
                            fadeOutMs = spec.fadeOutMs,
                            isCancelled = { cancelled.get() },
                            onProgress = { pct ->
                                val elapsed = SystemClock.elapsedRealtime() - startElapsed
                                val remaining = if (pct in 5..99) (elapsed * (100 - pct)) / pct else null
                                trySend(VideoTaskState.Progress(pct, elapsed, remaining))
                                if (runInForegroundService) {
                                    VideoExportForegroundService.updateProgress(context, fgTitle, pct)
                                }
                            },
                        )
                    }

                    AudioOutputFormat.M4A -> {
                        val hasFade = spec.fadeInMs > 0L || spec.fadeOutMs > 0L
                        usedFastTransmux = VideoBitrateCalculator.shouldUseFastAudioTransmux(metadata, spec)
                        val targetAudioBitrateBps = if (usedFastTransmux) {
                            null
                        } else {
                            spec.bitrateKbps.coerceIn(64, 320) * 1000
                        }
                        val audioProcessors: List<AudioProcessor> = if (hasFade) {
                            listOf(
                                FadeAudioProcessor(
                                    totalDurationMs = effectiveDurationMs,
                                    fadeInMs = spec.fadeInMs,
                                    fadeOutMs = spec.fadeOutMs,
                                )
                            )
                        } else {
                            emptyList()
                        }

                        val exportResult = runTransformer(
                            inputUri = inputUri,
                            outputFile = tempFile!!,
                            trimStartMs = trimStart,
                            trimEndMs = trimEnd,
                            videoMimeType = null,
                            audioMimeType = if (usedFastTransmux) null else MimeTypes.AUDIO_AAC,
                            targetVideoBitrateBps = null,
                            targetAudioBitrateBps = targetAudioBitrateBps,
                            shortEdgeCapPx = null,
                            frameRateCap = null,
                            rotationDegrees = 0,
                            flipHorizontal = false,
                            removeVideo = true,
                            removeAudio = false,
                            audioProcessors = audioProcessors,
                            cancelled = cancelled,
                            startElapsed = startElapsed,
                            onProgress = { pct, elapsed, remaining ->
                                trySend(VideoTaskState.Progress(pct, elapsed, remaining))
                                if (runInForegroundService) {
                                    VideoExportForegroundService.updateProgress(context, fgTitle, pct)
                                }
                            },
                        )
                        actualDurationMs = exportResult.approximateDurationMs.takeIf { it > 0L } ?: effectiveDurationMs
                    }
                }

                if (cancelled.get()) {
                    trySend(VideoTaskState.Cancelled)
                    close()
                    return@launch
                }

                trySend(VideoTaskState.Saving)
                val saved = mediaStoreSaver.saveAudio(
                    tempFile = tempFile!!,
                    displayName = outFileName,
                    mimeType = spec.format.mimeType,
                )
                val elapsedMs = SystemClock.elapsedRealtime() - startElapsed

                val result = VideoProcessingResult(
                    outputUri = saved.uri.toString(),
                    displayName = saved.displayName,
                    savingPath = saved.savingPath,
                    mimeType = spec.format.mimeType,
                    isAudio = true,
                    originalSizeBytes = metadata.sizeBytes,
                    outputSizeBytes = saved.sizeBytes,
                    durationMs = actualDurationMs,
                    usedCodec = if (spec.format == AudioOutputFormat.WAV) "PCM WAV" else "AAC M4A",
                    fallbackToH264 = false,
                    usedFastTransmux = usedFastTransmux,
                    elapsedMs = elapsedMs,
                )

                recordLogSafely(
                    actionType = "AUDIO_EXTRACT",
                    result = result,
                    actorType = actorType,
                )

                completed.set(true)
                if (runInForegroundService) {
                    val deepLink = "onebox://screen/AudioPlayer?url=${Uri.encode(saved.uri.toString())}"
                    VideoExportForegroundService.complete(
                        context = context,
                        title = saved.displayName,
                        text = saved.savingPath,
                        deepLink = deepLink,
                    )
                }

                trySend(VideoTaskState.Success(result))
                close()
            } catch (ce: CancellationException) {
                cancelled.set(true)
                trySend(VideoTaskState.Cancelled)
                close()
            } catch (e: Exception) {
                if (cancelled.get() || e is InterruptedException) {
                    trySend(VideoTaskState.Cancelled)
                } else {
                    trySend(
                        VideoTaskState.Failed(
                            code = mapErrorCode(e),
                            message = e.message ?: context.getString(R.string.video_tools_export_failed),
                        )
                    )
                }
                if (runInForegroundService) {
                    VideoExportForegroundService.stop(context)
                }
                close()
            } finally {
                runCatching { tempFile?.delete() }
            }
        }

        awaitClose {
            cancelled.set(true)
            job.cancel()
            if (runInForegroundService && !completed.get()) {
                VideoExportForegroundService.stop(context)
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun runTransformer(
        inputUri: Uri,
        outputFile: File,
        trimStartMs: Long,
        trimEndMs: Long?,
        videoMimeType: String?,
        audioMimeType: String?,
        targetVideoBitrateBps: Int?,
        targetAudioBitrateBps: Int? = null,
        shortEdgeCapPx: Int?,
        frameRateCap: Int?,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        removeVideo: Boolean,
        removeAudio: Boolean,
        audioProcessors: List<AudioProcessor>,
        cancelled: AtomicBoolean,
        startElapsed: Long,
        onProgress: (percent: Int, elapsedMs: Long, remainingMs: Long?) -> Unit,
    ): ExportResult {
        val workerThread = HandlerThread("OneBoxVideoTransformer").apply { start() }
        val handler = Handler(workerThread.looper)
        val threadQuit = AtomicBoolean(false)

        fun quitWorkerSafely() {
            if (threadQuit.compareAndSet(false, true)) {
                workerThread.quitSafely()
            }
        }

        return suspendCancellableCoroutine { cont ->
            var transformerRef: Transformer? = null
            var pollRunnable: Runnable? = null

            fun stopPolling() {
                pollRunnable?.let { handler.removeCallbacks(it) }
                pollRunnable = null
            }

            cont.invokeOnCancellation {
                cancelled.set(true)
                val posted = handler.post {
                    stopPolling()
                    runCatching { transformerRef?.cancel() }
                    quitWorkerSafely()
                }
                if (!posted) {
                    quitWorkerSafely()
                }
            }

            handler.post {
                try {
                    if (cancelled.get()) {
                        quitWorkerSafely()
                        return@post
                    }
                    val mediaItemBuilder = MediaItem.Builder().setUri(inputUri)
                    if (trimStartMs > 0L || trimEndMs != null) {
                        val clipBuilder = MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(trimStartMs)
                        if (trimEndMs != null) {
                            clipBuilder.setEndPositionMs(trimEndMs)
                        }
                        mediaItemBuilder.setClippingConfiguration(clipBuilder.build())
                    }

                    val videoEffects = mutableListOf<Effect>()
                    if (!removeVideo) {
                        if (shortEdgeCapPx != null) {
                            videoEffects += Presentation.createForShortSide(shortEdgeCapPx)
                        }
                        if (frameRateCap != null) {
                            videoEffects += FrameDropEffect.createDefaultFrameDropEffect(frameRateCap.toFloat())
                        }
                        if (rotationDegrees != 0 || flipHorizontal) {
                            videoEffects += ScaleAndRotateTransformation.Builder()
                                .setRotationDegrees((-rotationDegrees).toFloat())
                                .setScale(if (flipHorizontal) -1f else 1f, 1f)
                                .build()
                        }
                    }

                    val editedMediaItem = EditedMediaItem.Builder(mediaItemBuilder.build())
                        .setRemoveVideo(removeVideo)
                        .setRemoveAudio(removeAudio)
                        .setEffects(Effects(audioProcessors, videoEffects))
                        .build()

                    val transformerBuilder = Transformer.Builder(context)
                        .setLooper(workerThread.looper)

                    if (removeVideo) {
                        // 纯音频 M4A 离线导出关闭 400 KB fast-start 预留缓冲，避免短音频残留近 400 KB 的 free 空块
                        transformerBuilder.setMuxerFactory(
                            InAppMp4Muxer.Factory()
                                .setAttemptStreamableOutputEnabled(false)
                        )
                    }

                    if (videoMimeType != null) {
                        transformerBuilder.setVideoMimeType(videoMimeType)
                    }
                    if (audioMimeType != null) {
                        transformerBuilder.setAudioMimeType(audioMimeType)
                    }
                    val needCustomVideoBitrate = targetVideoBitrateBps != null && !removeVideo
                    val needCustomAudioBitrate = targetAudioBitrateBps != null && !removeAudio
                    if (needCustomVideoBitrate || needCustomAudioBitrate) {
                        val encoderFactoryBuilder = DefaultEncoderFactory.Builder(context)
                        if (needCustomVideoBitrate) {
                            encoderFactoryBuilder.setRequestedVideoEncoderSettings(
                                VideoEncoderSettings.Builder()
                                    .setBitrate(targetVideoBitrateBps!!)
                                    .build()
                            )
                        }
                        if (needCustomAudioBitrate) {
                            encoderFactoryBuilder.setRequestedAudioEncoderSettings(
                                AudioEncoderSettings.Builder()
                                    .setBitrate(targetAudioBitrateBps!!)
                                    .build()
                            )
                        }
                        transformerBuilder.setEncoderFactory(encoderFactoryBuilder.build())
                    }

                    transformerBuilder.addListener(
                        object : Transformer.Listener {
                            override fun onCompleted(
                                composition: Composition,
                                exportResult: ExportResult,
                            ) {
                                stopPolling()
                                quitWorkerSafely()
                                if (cont.isActive) {
                                    cont.resume(exportResult)
                                }
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException,
                            ) {
                                stopPolling()
                                quitWorkerSafely()
                                if (cont.isActive) {
                                    cont.resumeWithException(exportException)
                                }
                            }
                        }
                    )

                    val transformer = transformerBuilder.build()
                    transformerRef = transformer

                    val progressHolder = ProgressHolder()
                    val poller = object : Runnable {
                        override fun run() {
                            if (cancelled.get()) {
                                stopPolling()
                                runCatching { transformer.cancel() }
                                quitWorkerSafely()
                                return
                            }
                            val state = transformer.getProgress(progressHolder)
                            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                val pct = progressHolder.progress.coerceIn(0, 99)
                                val elapsed = SystemClock.elapsedRealtime() - startElapsed
                                val remaining = if (pct in 5..99) {
                                    (elapsed * (100 - pct)) / pct
                                } else {
                                    null
                                }
                                onProgress(pct, elapsed, remaining)
                            }
                            handler.postDelayed(this, 200L)
                        }
                    }
                    pollRunnable = poller
                    transformer.start(editedMediaItem, outputFile.absolutePath)
                    handler.postDelayed(poller, 200L)
                } catch (e: Exception) {
                    stopPolling()
                    quitWorkerSafely()
                    if (cont.isActive) {
                        cont.resumeWithException(e)
                    }
                }
            }
        }
    }

    private fun isEncoderSupported(mimeType: String): Boolean {
        return runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(mimeType, ignoreCase = true) }
            }
        }.getOrDefault(false)
    }

    private fun mapErrorCode(error: Throwable): VideoProcessingErrorCode {
        if (error is NoAudioTrackException) return VideoProcessingErrorCode.NO_AUDIO_TRACK
        if (error is ExportException) {
            return when (error.errorCode) {
                ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
                ExportException.ERROR_CODE_DECODER_INIT_FAILED,
                ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED,
                ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> VideoProcessingErrorCode.UNSUPPORTED_CODEC

                ExportException.ERROR_CODE_IO_FILE_NOT_FOUND,
                ExportException.ERROR_CODE_IO_NO_PERMISSION -> VideoProcessingErrorCode.SOURCE_UNAVAILABLE

                ExportException.ERROR_CODE_MUXING_FAILED -> VideoProcessingErrorCode.INSUFFICIENT_STORAGE
                else -> VideoProcessingErrorCode.UNKNOWN
            }
        }
        val msg = error.message.orEmpty().lowercase(Locale.ROOT)
        return when {
            msg.contains("enospc") || msg.contains("no space") -> VideoProcessingErrorCode.INSUFFICIENT_STORAGE
            error is IOException -> VideoProcessingErrorCode.SOURCE_UNAVAILABLE
            else -> VideoProcessingErrorCode.UNKNOWN
        }
    }

    private fun readDisplayDimensions(file: File): Pair<Int, Int> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rotation % 180 != 0) h to w else w to h
        } catch (_: Exception) {
            0 to 0
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun buildBaseName(rawName: String): String {
        val noExt = rawName.substringBeforeLast('.').ifBlank { "video" }
        // Android 13+ Photo Picker 会返回纯数字 MediaStore ID 作为文件名，导出名改用更友好的默认前缀
        if (noExt.length >= 6 && noExt.all { it.isDigit() }) {
            return "video"
        }
        return noExt.replace(Regex("[^A-Za-z0-9_\\-\\u4e00-\\u9fa5]"), "_")
            .take(40)
            .ifBlank { "video" }
    }

    private suspend fun recordLogSafely(
        actionType: String,
        result: VideoProcessingResult,
        actorType: String,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val sizeDesc = "${formatBytesShort(result.originalSizeBytes)} → ${formatBytesShort(result.outputSizeBytes)}"
            activityLogRecorder.recordVideoTools(
                actionType = actionType,
                outputUri = result.outputUri,
                fileName = result.displayName,
                isAudio = result.isAudio,
                title = result.displayName,
                description = sizeDesc,
                appTitle = context.getString(R.string.video_tools_title),
                actorType = actorType,
            )
        }
    }

    private fun formatBytesShort(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }
}
