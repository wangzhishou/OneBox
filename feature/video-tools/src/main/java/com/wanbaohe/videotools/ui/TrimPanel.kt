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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentCut
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlip
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateRight
import com.wanbaohe.core.interfaces.video.VideoExportSpec
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedButton
import com.wanbaohe.core.ui.widget.glass.GlassSwitch

@Composable
internal fun TrimPanel(
    spec: VideoExportSpec,
    durationMs: Long,
    onNudgeStart: (Long) -> Unit,
    onNudgeEnd: (Long) -> Unit,
    onRotateBy: (Int) -> Unit,
    onToggleFlip: () -> Unit,
    onMuteAudioChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val endMs = spec.trimEndMs ?: durationMs

    val headerTabs = listOf(
        EditorPanelTab(
            id = "trim",
            label = stringResource(R.string.video_tools_tab_trim),
            icon = Icons.Outlined.LineContentCut,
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 起点 / 终点 0.1s 微调行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TrimNudgeGroup(
                label = stringResource(R.string.video_tools_trim_start),
                timeText = formatDurationMs(spec.trimStartMs),
                onMinus = { onNudgeStart(-100L) },
                onPlus = { onNudgeStart(100L) },
                modifier = Modifier.weight(1f),
            )
            TrimNudgeGroup(
                label = stringResource(R.string.video_tools_trim_end),
                timeText = formatDurationMs(endMs),
                onMinus = { onNudgeEnd(-100L) },
                onPlus = { onNudgeEnd(100L) },
                modifier = Modifier.weight(1f),
            )
        }

        // 旋转 & 水平翻转
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassOutlinedButton(
                onClick = { onRotateBy(-90) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineRotateLeft,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("-90°", style = MaterialTheme.typography.labelMedium)
            }
            GlassOutlinedButton(
                onClick = { onRotateBy(90) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineRotateRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("+90°", style = MaterialTheme.typography.labelMedium)
            }
            GlassFilterChip(
                selected = spec.flipHorizontal,
                onClick = onToggleFlip,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.LineFlip,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.video_tools_flip_horizontal),
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
            )
        }

        // 去除原声开关
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.video_tools_mute_audio),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            GlassSwitch(
                checked = spec.muteAudio,
                onCheckedChange = onMuteAudioChange,
            )
        }
    }
    }
}

@Composable
private fun TrimNudgeGroup(
    label: String,
    timeText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            GlassOutlinedButton(
                onClick = onMinus,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("-0.1s", style = MaterialTheme.typography.labelSmall)
            }
            GlassOutlinedButton(
                onClick = onPlus,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("+0.1s", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
