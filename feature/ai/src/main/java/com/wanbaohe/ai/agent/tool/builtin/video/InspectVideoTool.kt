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

import android.net.Uri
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
import com.wanbaohe.core.interfaces.video.VideoProcessingService
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.Lazy
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

class InspectVideoTool @Inject constructor(
    private val videoProcessingService: Lazy<VideoProcessingService>,
    private val agentFileService: AgentFileService,
) : AgentTool {

    override val name: String = "inspect_video"

    override val title: String = "读取视频信息"

    override val summary: String = "读取本地视频的分辨率、时长、体积、码率、帧率与音视频编码参数"

    override val description: String =
        "Inspect a local video file and return its resolution, duration, file size, bitrate, frame rate, video codec, and audio track details."

    override val category: ToolCategory = ToolCategory.MEDIA

    override val keywords: List<String> = listOf(
        "video", "inspect", "metadata", "info", "resolution", "duration", "bitrate",
        "视频信息", "视频参数", "分辨率", "时长", "码率"
    )

    override val examples: List<String> = listOf(
        "帮我看看这个视频有多大、分辨率和时长是多少",
        "检查这个视频有没有音轨"
    )

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "video_uri" to ToolParameterProperty(
                type = "string",
                description = "Local video file path or content:// URI to inspect."
            )
        ),
        required = listOf("video_uri")
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        return try {
            val params = if (arguments.isBlank()) InspectVideoParams() else {
                AppJson.decodeFromString<InspectVideoParams>(arguments)
            }
            val rawUri = params.video_uri?.trim().takeIf { !it.isNullOrBlank() }
                ?: return AgentToolResult(content = "Missing required parameter: video_uri", isError = true)

            val resolvedUri = resolveVideoUri(agentFileService, rawUri)
            val metadata = videoProcessingService.get().inspect(resolvedUri).getOrElse { error ->
                return AgentToolResult(
                    content = "Failed to inspect video: ${error.message ?: "unknown error"}",
                    isError = true
                )
            }

            val workbenchLink = AppNavigationRegistry.buildStructuredDeeplink(
                targetType = AppNavigationTargetType.SCREEN,
                routeKey = Screen.VideoTools().routeKey,
                params = mapOf("uri" to resolvedUri.toString())
            )
            val response = InspectVideoResponse(
                uri = metadata.uri,
                display_name = metadata.displayName,
                mime_type = metadata.mimeType,
                size_bytes = metadata.sizeBytes,
                duration_ms = metadata.durationMs,
                width = metadata.width,
                height = metadata.height,
                display_width = metadata.displayWidth,
                display_height = metadata.displayHeight,
                rotation_degrees = metadata.rotationDegrees,
                frame_rate = metadata.frameRate,
                bitrate_bps = metadata.bitrateBps,
                video_codec = metadata.videoCodec,
                audio_codec = metadata.audioCodec,
                audio_sample_rate = metadata.audioSampleRate,
                audio_channel_count = metadata.audioChannelCount,
                has_audio = metadata.hasAudio,
                deepLinks = listOf(
                    ToolDeepLink(
                        uri = workbenchLink,
                        label = "打开视频处理工作台",
                        primary = true,
                    )
                )
            )
            AgentToolResult(content = AppJson.encodeToString(response))
        } catch (e: Exception) {
            AgentToolResult(
                content = "Failed to inspect video: ${e.message ?: "unknown error"}",
                isError = true
            )
        }
    }
}

@Serializable
private data class InspectVideoParams(
    val video_uri: String? = null,
)

@Serializable
private data class InspectVideoResponse(
    val uri: String,
    val display_name: String,
    val mime_type: String,
    val size_bytes: Long,
    val duration_ms: Long,
    val width: Int,
    val height: Int,
    val display_width: Int,
    val display_height: Int,
    val rotation_degrees: Int,
    val frame_rate: Float,
    val bitrate_bps: Long,
    val video_codec: String,
    val audio_codec: String,
    val audio_sample_rate: Int,
    val audio_channel_count: Int,
    val has_audio: Boolean,
    val deepLinks: List<ToolDeepLink> = emptyList(),
)

internal suspend fun resolveVideoUri(
    agentFileService: AgentFileService,
    raw: String,
): Uri {
    val resolved = agentFileService.resolveContentUriToFile(raw) ?: raw
    return if (resolved.startsWith("/")) {
        Uri.fromFile(java.io.File(resolved))
    } else {
        Uri.parse(resolved)
    }
}
