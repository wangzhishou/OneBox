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

package com.wanbaohe.videotools.component

import androidx.compose.runtime.Immutable
import com.wanbaohe.core.interfaces.video.AudioExtractSpec
import com.wanbaohe.core.interfaces.video.VideoEstimateResult
import com.wanbaohe.core.interfaces.video.VideoExportSpec
import com.wanbaohe.core.interfaces.video.VideoMetadata
import com.wanbaohe.core.interfaces.video.VideoProcessingResult
import com.wanbaohe.core.interfaces.video.VideoTaskState

enum class VideoToolsTab(val key: String) {
    COMPRESS("compress"),
    TRIM("trim"),
    AUDIO("audio"),
    ;

    companion object {
        fun fromKey(key: String?): VideoToolsTab = when (key?.trim()?.lowercase()) {
            "trim", "rotate" -> TRIM
            "audio", "extract_audio" -> AUDIO
            else -> COMPRESS
        }
    }
}

@Immutable
data class VideoToolsUiState(
    val inputUri: String? = null,
    val metadata: VideoMetadata? = null,
    val isInspecting: Boolean = false,
    val inspectError: String? = null,
    val activeTab: VideoToolsTab = VideoToolsTab.COMPRESS,
    val panelExpanded: Boolean = true,
    val exportSpec: VideoExportSpec = VideoExportSpec(),
    val audioSpec: AudioExtractSpec = AudioExtractSpec(),
    val videoEstimate: VideoEstimateResult? = null,
    val audioEstimatedBytes: Long = 0L,
    val thumbnails: List<String> = emptyList(),
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val previewMuted: Boolean = false,
    val showAdvancedCompress: Boolean = false,
    val taskState: VideoTaskState? = null,
    val showExportSheet: Boolean = false,
    val showInfoDialog: Boolean = false,
    val showDeleteOriginalConfirm: Boolean = false,
    val deletedOriginal: Boolean = false,
) {
    val isExporting: Boolean
        get() = taskState is VideoTaskState.Preparing ||
            taskState is VideoTaskState.Progress ||
            taskState is VideoTaskState.Saving

    val lastResult: VideoProcessingResult?
        get() = (taskState as? VideoTaskState.Success)?.result
}
