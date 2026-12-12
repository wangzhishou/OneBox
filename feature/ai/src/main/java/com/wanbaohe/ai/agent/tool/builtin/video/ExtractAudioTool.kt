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
import com.wanbaohe.core.interfaces.video.AudioExtractSpec
import com.wanbaohe.core.interfaces.video.AudioOutputFormat
import com.wanbaohe.core.interfaces.video.VideoProcessingService
import com.wanbaohe.core.interfaces.video.VideoTaskState
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.Lazy
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.last
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

class ExtractAudioTool @Inject constructor(
    private val videoProcessingService: Lazy<VideoProcessingService>,
    private val agentFileService: AgentFileService,
) : AgentTool {

    override val name: String = "extract_audio"

    override val title: String = "提取视频音频"

    override val summary: String = "从视频中提取纯音频为 M4A（支持快速直封装）或无损 WAV，支持区间截取与淡入淡出"

    override val description: String =
        "Extract the audio track from a local video into M4A (AAC, fast transmux when possible) or lossless WAV, with optional trim range and fade-in/fade-out."

    override val category: ToolCategory = ToolCategory.MEDIA

    override val keywords: List<String> = listOf(
        "video", "audio", "extract", "m4a", "wav", "aac", "bgm", "sound",
        "提取音频", "视频转音频", "提取背景音乐", "音频提取"
    )

    override val examples: List<String> = listOf(
        "把这段视频的音频提取成 M4A 文件",
        "提取视频前 30 秒的音频为 WAV 并加 1 秒淡入淡出"
    )

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parallelizable: Boolean = false

    override val executionTimeoutMs: Long = 5L * 60L * 1000L

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "video_uri" to ToolParameterProperty(
                type = "string",
                description = "Local video file path or content:// URI."
            ),
            "format" to ToolParameterProperty(
                type = "string",
                description = "Output audio format: 'm4a' (default, AAC) or 'wav' (uncompressed PCM)."
            ),
            "bitrate_kbps" to ToolParameterProperty(
                type = "integer",
                description = "Audio bitrate in kbps for M4A (128, 192, or 256; default 192)."
            ),
            "start_ms" to ToolParameterProperty(
                type = "integer",
                description = "Optional start timestamp in milliseconds."
            ),
            "end_ms" to ToolParameterProperty(
                type = "integer",
                description = "Optional end timestamp in milliseconds."
            ),
            "fade_ms" to ToolParameterProperty(
                type = "integer",
                description = "Optional fade-in and fade-out duration in milliseconds (e.g. 0, 1000, or 2000)."
            ),
        ),
        required = listOf("video_uri")
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        return try {
            val params = if (arguments.isBlank()) ExtractAudioParams() else {
                AppJson.decodeFromString<ExtractAudioParams>(arguments)
            }
            val rawUri = params.video_uri?.trim().takeIf { !it.isNullOrBlank() }
                ?: return AgentToolResult(content = "Missing required parameter: video_uri", isError = true)

            val resolvedUri = resolveVideoUri(agentFileService, rawUri)
            val format = when (params.format?.trim()?.lowercase(Locale.ROOT)) {
                "wav" -> AudioOutputFormat.WAV
                else -> AudioOutputFormat.M4A
            }
            val fadeMs = (params.fade_ms ?: 0L).coerceIn(0L, 5000L)
            val spec = AudioExtractSpec(
                format = format,
                bitrateKbps = (params.bitrate_kbps ?: 192).coerceIn(64, 320),
                trimStartMs = (params.start_ms ?: 0L).coerceAtLeast(0L),
                trimEndMs = params.end_ms?.takeIf { it > 0L },
                fadeInMs = fadeMs,
                fadeOutMs = fadeMs,
            )

            val terminal = videoProcessingService.get()
                .extractAudio(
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
                        routeKey = Screen.AudioPlayer().routeKey,
                        params = mapOf("url" to res.outputUri)
                    )
                    val response = ExtractAudioResponse(
                        output_uri = res.outputUri,
                        display_name = res.displayName,
                        saving_path = res.savingPath,
                        output_size_bytes = res.outputSizeBytes,
                        duration_ms = res.durationMs,
                        fast_transmux = res.usedFastTransmux,
                        elapsed_ms = res.elapsedMs,
                        deepLinks = listOf(
                            ToolDeepLink(
                                uri = playLink,
                                label = "播放提取的音频",
                                primary = true,
                            )
                        )
                    )
                    AgentToolResult(content = AppJson.encodeToString(response))
                }

                is VideoTaskState.Failed -> AgentToolResult(
                    content = "Audio extraction failed (${terminal.code}): ${terminal.message}",
                    isError = true
                )

                VideoTaskState.Cancelled -> AgentToolResult(
                    content = "Audio extraction was cancelled.",
                    isError = true
                )

                else -> AgentToolResult(
                    content = "Audio extraction ended in unexpected state.",
                    isError = true
                )
            }
        } catch (e: Exception) {
            AgentToolResult(
                content = "Audio extraction failed: ${e.message ?: "unknown error"}",
                isError = true
            )
        }
    }
}

@Serializable
private data class ExtractAudioParams(
    val video_uri: String? = null,
    val format: String? = null,
    val bitrate_kbps: Int? = null,
    val start_ms: Long? = null,
    val end_ms: Long? = null,
    val fade_ms: Long? = null,
)

@Serializable
private data class ExtractAudioResponse(
    val output_uri: String,
    val display_name: String,
    val saving_path: String,
    val output_size_bytes: Long,
    val duration_ms: Long,
    val fast_transmux: Boolean,
    val elapsed_ms: Long,
    val deepLinks: List<ToolDeepLink> = emptyList(),
)
