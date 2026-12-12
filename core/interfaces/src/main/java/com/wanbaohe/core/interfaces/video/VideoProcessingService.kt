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

package com.wanbaohe.core.interfaces.video

import android.net.Uri
import kotlinx.coroutines.flow.Flow

/**
 * 纯本地视频轻处理服务契约，供 UI（`feature/video-tools`）与 AI Agent（`feature/ai`）共享。
 * 实现位于 `:core:video`，通过 Hilt `@Binds` 绑定。
 */
interface VideoProcessingService {

    /** 读取视频元数据（分辨率、时长、码率、体积、编码、音轨等）。 */
    suspend fun inspect(uri: Uri): Result<VideoMetadata>

    /** 按当前参数实时估算输出文件大小与目标码率，纯计算、不触发转码。 */
    fun estimateOutput(
        metadata: VideoMetadata,
        spec: VideoExportSpec,
    ): VideoEstimateResult

    /** 实时估算视频输出大小（字节）。 */
    fun estimateOutputSizeBytes(
        metadata: VideoMetadata,
        spec: VideoExportSpec,
    ): Long = estimateOutput(metadata, spec).estimatedBytes

    /** 实时估算音频提取输出大小（字节）。 */
    fun estimateAudioOutputSizeBytes(
        metadata: VideoMetadata,
        spec: AudioExtractSpec,
    ): Long

    /**
     * 执行单通道视频压缩 / 裁剪 / 旋转镜像 / 静音处理。
     * 取消收集 Flow 时会自动安全取消底层转码并清理临时文件。
     */
    fun processVideo(
        inputUri: Uri,
        spec: VideoExportSpec,
        actorType: String = "USER",
        runInForegroundService: Boolean = false,
    ): Flow<VideoTaskState>

    /**
     * 从视频中提取音频（支持时间区间截取、M4A 直封装快路径、WAV PCM 导出与淡入淡出）。
     */
    fun extractAudio(
        inputUri: Uri,
        spec: AudioExtractSpec,
        actorType: String = "USER",
        runInForegroundService: Boolean = false,
    ): Flow<VideoTaskState>

    /**
     * 按需限尺寸异步采样缩略图帧轨并缓存到 `VIDEO_THUMBNAILS`，返回本地图片路径列表。
     */
    suspend fun sampleThumbnails(
        uri: Uri,
        count: Int = 10,
        targetHeightPx: Int = 96,
    ): List<String>
}
