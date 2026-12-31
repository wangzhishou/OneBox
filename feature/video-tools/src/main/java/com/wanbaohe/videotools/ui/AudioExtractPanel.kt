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

package com.wanbaohe.videotools.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAudioFile
import com.wanbaohe.core.interfaces.video.AudioExtractSpec
import com.wanbaohe.core.interfaces.video.AudioOutputFormat
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip

@Composable
internal fun AudioExtractPanel(
    spec: AudioExtractSpec,
    hasAudio: Boolean,
    estimatedBytes: Long,
    onSelectFormat: (AudioOutputFormat) -> Unit,
    onSelectBitrate: (Int) -> Unit,
    onSelectFadeMs: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val headerTabs = listOf(
        EditorPanelTab(
            id = "audio",
            label = stringResource(R.string.video_tools_tab_audio),
            icon = Icons.Outlined.LineAudioFile,
        )
    )

    EditorPagedPanel(
        tabs = headerTabs,
        userScrollEnabled = false,
        modifier = modifier.fillMaxWidth(),
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!hasAudio) {
            Text(
                text = stringResource(R.string.video_tools_no_audio_track),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        // 输出格式
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.video_tools_audio_format),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 4.dp),
            )
            GlassFilterChip(
                selected = spec.format == AudioOutputFormat.M4A,
                onClick = { onSelectFormat(AudioOutputFormat.M4A) },
                label = { Text("M4A (AAC)") },
            )
            GlassFilterChip(
                selected = spec.format == AudioOutputFormat.WAV,
                onClick = { onSelectFormat(AudioOutputFormat.WAV) },
                label = { Text("WAV (PCM)") },
            )
        }

        // M4A 码率档位
        AnimatedVisibility(visible = spec.format == AudioOutputFormat.M4A) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.video_tools_audio_bitrate),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 4.dp),
                )
                listOf(128, 192, 320).forEach { kbps ->
                    GlassFilterChip(
                        selected = spec.bitrateKbps == kbps,
                        onClick = { onSelectBitrate(kbps) },
                        label = { Text("${kbps}k") },
                    )
                }
            }
        }

        // 淡入淡出
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.video_tools_audio_fade),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 4.dp),
            )
            listOf(0L, 1_000L, 2_000L).forEach { fadeMs ->
                GlassFilterChip(
                    selected = spec.fadeInMs == fadeMs,
                    onClick = { onSelectFadeMs(fadeMs) },
                    label = {
                        Text(
                            if (fadeMs == 0L) stringResource(R.string.video_tools_fade_off)
                            else "${fadeMs / 1000L}s",
                        )
                    },
                )
            }
        }

        if (estimatedBytes > 0L) {
            Text(
                text = stringResource(
                    R.string.video_tools_estimated_size,
                    formatFileSizeBytes(estimatedBytes),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
    }
}
