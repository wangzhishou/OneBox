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
import javax.inject.Inject
import kotlinx.coroutines.flow.last
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

class TrimVideoTool @Inject constructor(
    private val videoProcessingService: Lazy<VideoProcessingService>,
    private val agentFileService: AgentFileService,
) : AgentTool {

    override val name: String = "trim_video"

    override val title: String = "裁剪与旋转视频"

    override val summary: String = "按起止时间截取视频片段，并支持 90°/180°/270° 旋转、水平镜像与静音"

    override val description: String =
        "Trim a local video by start/end timestamps in milliseconds, with optional 90/180/270 degree rotation, horizontal flip, and audio muting."

    override val category: ToolCategory = ToolCategory.MEDIA

    override val keywords: List<String> = listOf(
        "video", "trim", "cut", "clip", "rotate", "flip", "mute",
        "视频裁剪", "剪辑", "截取片段", "视频旋转", "镜像", "静音"
    )

    override val examples: List<String> = listOf(
        "截取这段视频从第 10 秒到第 30 秒的片段",
        "把这个拍歪的视频顺时针旋转 90 度并静音"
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
            "start_ms" to ToolParameterProperty(
                type = "integer",
                description = "Trim start timestamp in milliseconds (default 0)."
            ),
            "end_ms" to ToolParameterProperty(
                type = "integer",
                description = "Trim end timestamp in milliseconds (omit or 0 to keep until end of video)."
            ),
            "rotation_degrees" to ToolParameterProperty(
                type = "integer",
                description = "Clockwise rotation degrees: 0, 90, 180, or 270."
            ),
            "flip_horizontal" to ToolParameterProperty(
                type = "boolean",
                description = "Set true to mirror the video horizontally."
            ),
            "remove_audio" to ToolParameterProperty(
                type = "boolean",
                description = "Set true to remove the audio track."
            ),
        ),
        required = listOf("video_uri")
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        return try {
            val params = if (arguments.isBlank()) TrimVideoParams() else {
                AppJson.decodeFromString<TrimVideoParams>(arguments)
            }
            val rawUri = params.video_uri?.trim().takeIf { !it.isNullOrBlank() }
                ?: return AgentToolResult(content = "Missing required parameter: video_uri", isError = true)

            val resolvedUri = resolveVideoUri(agentFileService, rawUri)
            val startMs = (params.start_ms ?: 0L).coerceAtLeast(0L)
            val endMs = params.end_ms?.takeIf { it > 0L }
            if (endMs != null && endMs <= startMs) {
                return AgentToolResult(
                    content = "Invalid trim range: end_ms ($endMs) must be greater than start_ms ($startMs).",
                    isError = true
                )
            }

            val spec = VideoExportSpec(
                preset = VideoCompressPreset.CUSTOM,
                resolutionCap = VideoResolutionCap.ORIGINAL,
                frameRateCap = VideoFrameRateCap.ORIGINAL,
                codec = VideoCodecOption.H264,
                muteAudio = params.remove_audio == true,
                trimStartMs = startMs,
                trimEndMs = endMs,
                rotationDegrees = params.rotation_degrees ?: 0,
                flipHorizontal = params.flip_horizontal == true,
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
                    val response = TrimVideoResponse(
                        output_uri = res.outputUri,
                        display_name = res.displayName,
                        saving_path = res.savingPath,
                        original_size_bytes = res.originalSizeBytes,
                        output_size_bytes = res.outputSizeBytes,
                        duration_ms = res.durationMs,
                        elapsed_ms = res.elapsedMs,
                        deepLinks = listOf(
                            ToolDeepLink(
                                uri = playLink,
                                label = "播放裁剪后的视频",
                                primary = true,
                            )
                        )
                    )
                    AgentToolResult(content = AppJson.encodeToString(response))
                }

                is VideoTaskState.Failed -> AgentToolResult(
                    content = "Video trim failed (${terminal.code}): ${terminal.message}",
                    isError = true
                )

                VideoTaskState.Cancelled -> AgentToolResult(
                    content = "Video trim was cancelled.",
                    isError = true
                )

                else -> AgentToolResult(
                    content = "Video trim ended in unexpected state.",
                    isError = true
                )
            }
        } catch (e: Exception) {
            AgentToolResult(
                content = "Video trim failed: ${e.message ?: "unknown error"}",
                isError = true
            )
        }
    }
}

@Serializable
private data class TrimVideoParams(
    val video_uri: String? = null,
    val start_ms: Long? = null,
    val end_ms: Long? = null,
    val rotation_degrees: Int? = null,
    val flip_horizontal: Boolean? = null,
    val remove_audio: Boolean? = null,
)

@Serializable
private data class TrimVideoResponse(
    val output_uri: String,
    val display_name: String,
    val saving_path: String,
    val original_size_bytes: Long,
    val output_size_bytes: Long,
    val duration_ms: Long,
    val elapsed_ms: Long,
    val deepLinks: List<ToolDeepLink> = emptyList(),
)
