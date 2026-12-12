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

package com.wanbaohe.ai.agent.tool.builtin.video

import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.ToolDeepLink
import com.shifenmiao.common.handle.navigation.AppNavigationRegistry
import com.shifenmiao.common.handle.navigation.AppNavigationTargetType
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.shifenmiao.model.file.AgentFileService
import com.wanbaohe.core.interfaces.video.VideoCodecOption
import com.wanbaohe.core.interfaces.video.VideoCompressPreset
import com.wanbaohe.core.interfaces.video.VideoExportSpec
import com.wanbaohe.core.interfaces.video.VideoFrameRateCap
import com.wanbaohe.core.interfaces.video.VideoProcessingService
import com.wanbaohe.core.interfaces.video.VideoResolutionCap
import com.wanbaohe.core.interfaces.video.VideoTaskState
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.Lazy
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.last
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

class CompressVideoTool @Inject constructor(
    private val videoProcessingService: Lazy<VideoProcessingService>,
    private val agentFileService: AgentFileService,
) : AgentTool {

    override val name: String = "compress_video"

    override val title: String = "压缩视频"

    override val summary: String = "本地硬件加速压缩视频，支持聊天快发、高清省空间或指定目标体积（如 25MB）"

    override val description: String =
        "Compress a local video on-device using hardware acceleration. Supports presets (chat, hd, target_size), target file size in MB, resolution cap, FPS cap, H.264/HEVC codec, optional audio mute, and optional time trim."

    override val category: ToolCategory = ToolCategory.MEDIA

    override val keywords: List<String> = listOf(
        "video", "compress", "shrink", "size", "mb", "wechat", "mp4", "hevc", "h264",
        "压缩视频", "视频压缩", "缩小体积", "压缩到25MB", "聊天发送"
    )

    override val examples: List<String> = listOf(
        "把这个视频压缩到 25MB 以内方便发微信",
        "用高清省空间模式压缩这段视频并去掉声音"
    )

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parallelizable: Boolean = false

    override val executionTimeoutMs: Long = 10L * 60L * 1000L

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "video_uri" to ToolParameterProperty(
                type = "string",
                description = "Local video file path or content:// URI."
            ),
            "preset" to ToolParameterProperty(
                type = "string",
                description = "Compression preset: 'chat' (720p fast sharing), 'hd' (1080p HEVC space saver), or 'target_size' (fit under target_size_mb). Defaults to 'target_size' when target_size_mb is set, else 'chat'."
            ),
            "target_size_mb" to ToolParameterProperty(
                type = "number",
                description = "Target maximum output size in MB (e.g. 25 or 10). Automatically computes bitrate and downgrades resolution if needed."
            ),
            "max_resolution" to ToolParameterProperty(
                type = "string",
                description = "Optional resolution cap: 'original', '1080p', '720p', or '480p'."
            ),
            "fps" to ToolParameterProperty(
                type = "string",
                description = "Optional frame rate cap: 'original', '30', or '24'."
            ),
            "codec" to ToolParameterProperty(
                type = "string",
                description = "Optional video codec: 'h264' (default for compatibility) or 'hevc' (smaller size, auto-falls back to h264 if unsupported)."
            ),
            "remove_audio" to ToolParameterProperty(
                type = "boolean",
                description = "Set true to strip the audio track."
            ),
            "start_ms" to ToolParameterProperty(
                type = "integer",
                description = "Optional trim start timestamp in milliseconds."
            ),
            "end_ms" to ToolParameterProperty(
                type = "integer",
                description = "Optional trim end timestamp in milliseconds."
            ),
        ),
        required = listOf("video_uri")
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        return try {
            val params = if (arguments.isBlank()) CompressVideoParams() else {
                AppJson.decodeFromString<CompressVideoParams>(arguments)
            }
            val rawUri = params.video_uri?.trim().takeIf { !it.isNullOrBlank() }
                ?: return AgentToolResult(content = "Missing required parameter: video_uri", isError = true)

            val resolvedUri = resolveVideoUri(agentFileService, rawUri)
            val targetMb = params.target_size_mb?.takeIf { it > 0.0 }
            val preset = when (params.preset?.trim()?.lowercase(Locale.ROOT)) {
                "hd", "hd_saver" -> VideoCompressPreset.HD_SAVER
                "target", "target_size" -> VideoCompressPreset.TARGET_SIZE
                "chat", "chat_fast" -> VideoCompressPreset.CHAT_FAST
                else -> if (targetMb != null) VideoCompressPreset.TARGET_SIZE else VideoCompressPreset.CHAT_FAST
            }
            val defaultRes = when (preset) {
                VideoCompressPreset.HD_SAVER -> VideoResolutionCap.P1080
                VideoCompressPreset.TARGET_SIZE -> VideoResolutionCap.P1080
                else -> VideoResolutionCap.P720
            }
            val defaultCodec = when (preset) {
                VideoCompressPreset.HD_SAVER -> VideoCodecOption.H265
                else -> VideoCodecOption.H264
            }
            val spec = VideoExportSpec(
                preset = preset,
                targetSizeMb = targetMb ?: if (preset == VideoCompressPreset.TARGET_SIZE) 25.0 else null,
                resolutionCap = parseResolutionCap(params.max_resolution) ?: defaultRes,
                frameRateCap = parseFpsCap(params.fps) ?: VideoFrameRateCap.FPS_30,
                codec = parseCodec(params.codec) ?: defaultCodec,
                muteAudio = params.remove_audio == true,
                trimStartMs = (params.start_ms ?: 0L).coerceAtLeast(0L),
                trimEndMs = params.end_ms?.takeIf { it > 0L },
            )

            val terminal = videoProcessingService.get()
                .processVideo(
                    inputUri = resolvedUri,
                    spec = spec,
                    actorType = "AI_AGENT",
                    runInForegroundService = false,
                )
                .last()

            when (terminal) {
                is VideoTaskState.Success -> {
                    val res = terminal.result
                    val playLink = AppNavigationRegistry.buildStructuredDeeplink(
                        targetType = AppNavigationTargetType.SCREEN,
                        routeKey = Screen.VideoPlayer().routeKey,
                        params = mapOf("url" to res.outputUri)
                    )
                    val response = CompressVideoResponse(
                        output_uri = res.outputUri,
                        display_name = res.displayName,
                        saving_path = res.savingPath,
                        original_size_bytes = res.originalSizeBytes,
                        output_size_bytes = res.outputSizeBytes,
                        saved_percent = res.savedRatioPercent,
                        duration_ms = res.durationMs,
                        used_codec = res.usedCodec,
                        fallback_to_h264 = res.fallbackToH264,
                        elapsed_ms = res.elapsedMs,
                        deepLinks = listOf(
                            ToolDeepLink(
                                uri = playLink,
                                label = "播放压缩后的视频",
                                primary = true,
                            )
                        )
                    )
                    AgentToolResult(content = AppJson.encodeToString(response))
                }

                is VideoTaskState.Failed -> AgentToolResult(
                    content = "Video compression failed (${terminal.code}): ${terminal.message}",
                    isError = true
                )

                VideoTaskState.Cancelled -> AgentToolResult(
                    content = "Video compression was cancelled.",
                    isError = true
                )

                else -> AgentToolResult(
                    content = "Video compression ended in unexpected state.",
                    isError = true
                )
            }
        } catch (e: Exception) {
            AgentToolResult(
                content = "Video compression failed: ${e.message ?: "unknown error"}",
                isError = true
            )
        }
    }

    private fun parseResolutionCap(raw: String?): VideoResolutionCap? =
        when (raw?.trim()?.lowercase(Locale.ROOT)) {
            "original", "source" -> VideoResolutionCap.ORIGINAL
            "1080", "1080p" -> VideoResolutionCap.P1080
            "720", "720p" -> VideoResolutionCap.P720
            "480", "480p" -> VideoResolutionCap.P480
            else -> null
        }

    private fun parseFpsCap(raw: String?): VideoFrameRateCap? =
        when (raw?.trim()?.lowercase(Locale.ROOT)) {
            "original", "source" -> VideoFrameRateCap.ORIGINAL
            "30", "30fps" -> VideoFrameRateCap.FPS_30
            "24", "24fps" -> VideoFrameRateCap.FPS_24
            else -> null
        }

    private fun parseCodec(raw: String?): VideoCodecOption? =
        when (raw?.trim()?.lowercase(Locale.ROOT)) {
            "h264", "avc" -> VideoCodecOption.H264
            "hevc", "h265" -> VideoCodecOption.H265
            else -> null
        }
}

@Serializable
private data class CompressVideoParams(
    val video_uri: String? = null,
    val preset: String? = null,
    val target_size_mb: Double? = null,
    val max_resolution: String? = null,
    val fps: String? = null,
    val codec: String? = null,
    val remove_audio: Boolean? = null,
    val start_ms: Long? = null,
    val end_ms: Long? = null,
)

@Serializable
private data class CompressVideoResponse(
    val output_uri: String,
    val display_name: String,
    val saving_path: String,
    val original_size_bytes: Long,
    val output_size_bytes: Long,
    val saved_percent: Int,
    val duration_ms: Long,
    val used_codec: String,
    val fallback_to_h264: Boolean,
    val elapsed_ms: Long,
    val deepLinks: List<ToolDeepLink> = emptyList(),
)
