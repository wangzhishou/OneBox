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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompress
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.wanbaohe.core.interfaces.video.VideoCodecOption
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.interfaces.video.VideoCompressPreset
import com.wanbaohe.core.interfaces.video.VideoEstimateResult
import com.wanbaohe.core.interfaces.video.VideoExportSpec
import com.wanbaohe.core.interfaces.video.VideoFrameRateCap
import com.wanbaohe.core.interfaces.video.VideoResolutionCap
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
internal fun CompressPanel(
    spec: VideoExportSpec,
    estimate: VideoEstimateResult?,
    showAdvanced: Boolean,
    onSelectPreset: (VideoCompressPreset) -> Unit,
    onTargetSizeMbChange: (Double?) -> Unit,
    onToggleAdvanced: () -> Unit,
    onSelectResolution: (VideoResolutionCap) -> Unit,
    onSelectFrameRate: (VideoFrameRateCap) -> Unit,
    onSelectCodec: (VideoCodecOption) -> Unit,
    onMuteAudioChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetInputState = rememberTextFieldState(
        initialText = spec.targetSizeMb?.let { formatTargetMb(it) } ?: "25",
    )

    LaunchedEffect(spec.targetSizeMb) {
        val desired = spec.targetSizeMb?.let { formatTargetMb(it) } ?: return@LaunchedEffect
        if (targetInputState.text.toString() != desired && targetInputState.text.toString().toDoubleOrNull() != spec.targetSizeMb) {
            targetInputState.setTextAndPlaceCursorAtEnd(desired)
        }
    }

    LaunchedEffect(targetInputState) {
        snapshotFlow { targetInputState.text.toString() }
            .distinctUntilChanged()
            .collect { raw ->
                if (spec.preset == VideoCompressPreset.TARGET_SIZE) {
                    val parsed = raw.trim().toDoubleOrNull()
                    if (parsed != null && parsed >= 1.0) {
                        onTargetSizeMbChange(parsed)
                    }
                }
            }
    }

    val headerTabs = listOf(
        EditorPanelTab(
            id = "compress",
            label = stringResource(R.string.video_tools_tab_compress),
            icon = Icons.Outlined.LineCompress,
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
        // 预设档位行
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassFilterChip(
                selected = spec.preset == VideoCompressPreset.CHAT_FAST,
                onClick = { onSelectPreset(VideoCompressPreset.CHAT_FAST) },
                label = { Text(stringResource(R.string.video_tools_preset_chat)) },
            )
            GlassFilterChip(
                selected = spec.preset == VideoCompressPreset.HD_SAVER,
                onClick = { onSelectPreset(VideoCompressPreset.HD_SAVER) },
                label = { Text(stringResource(R.string.video_tools_preset_hd)) },
            )
            GlassFilterChip(
                selected = spec.preset == VideoCompressPreset.TARGET_SIZE,
                onClick = { onSelectPreset(VideoCompressPreset.TARGET_SIZE) },
                label = { Text(stringResource(R.string.video_tools_preset_target_size)) },
            )
        }

        // 指定大小模式快捷胶囊 + 自定义输入
        AnimatedVisibility(visible = spec.preset == VideoCompressPreset.TARGET_SIZE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(10.0, 25.0, 50.0).forEach { mb ->
                    GlassFilterChip(
                        selected = spec.targetSizeMb == mb,
                        onClick = {
                            targetInputState.setTextAndPlaceCursorAtEnd(formatTargetMb(mb))
                            onTargetSizeMbChange(mb)
                        },
                        label = { Text("${mb.toInt()} MB") },
                    )
                }
                GlassOutlinedTextField(
                    state = targetInputState,
                    modifier = Modifier.width(104.dp),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    suffix = { Text("MB", style = MaterialTheme.typography.labelSmall) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        // 预估体积与提示行
        if (estimate != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(
                        R.string.video_tools_estimated_size,
                        formatFileSizeBytes(estimate.estimatedBytes),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                when {
                    estimate.alreadyUnderTarget -> {
                        Text(
                            text = stringResource(R.string.video_tools_already_under_target),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }

                    estimate.autoDowngradedResolution -> {
                        Text(
                            text = stringResource(
                                R.string.video_tools_auto_downgrade_hint,
                                resolutionLabel(estimate.effectiveResolutionCap),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }

                    estimate.alreadyCompact -> {
                        Text(
                            text = stringResource(R.string.video_tools_already_compact_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }

        // 高级参数折叠入口
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleAdvanced)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.video_tools_advanced_options),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = if (showAdvanced) Icons.Outlined.LineExpandLess else Icons.Outlined.LineExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
            )
        }

        AnimatedVisibility(visible = showAdvanced) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // 分辨率上限
                OptionChipRow(
                    title = stringResource(R.string.video_tools_resolution),
                    items = VideoResolutionCap.entries,
                    selected = spec.resolutionCap,
                    labelOf = { resolutionLabel(it) },
                    onSelect = onSelectResolution,
                )
                // 帧率上限
                OptionChipRow(
                    title = stringResource(R.string.video_tools_fps),
                    items = VideoFrameRateCap.entries,
                    selected = spec.frameRateCap,
                    labelOf = { frameRateLabel(it) },
                    onSelect = onSelectFrameRate,
                )
                // 编码格式
                OptionChipRow(
                    title = stringResource(R.string.video_tools_codec),
                    items = VideoCodecOption.entries,
                    selected = spec.codec,
                    labelOf = { codecLabel(it) },
                    onSelect = onSelectCodec,
                )
                // 去除音轨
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
    }
}

@Composable
private fun <T> OptionChipRow(
    title: String,
    items: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 4.dp),
        )
        items.forEach { item ->
            GlassFilterChip(
                selected = item == selected,
                onClick = { onSelect(item) },
                label = { Text(labelOf(item), style = MaterialTheme.typography.labelSmall) },
            )
        }
    }
}

@Composable
private fun resolutionLabel(cap: VideoResolutionCap): String = when (cap) {
    VideoResolutionCap.ORIGINAL -> stringResource(R.string.video_tools_original)
    VideoResolutionCap.P1080 -> "1080p"
    VideoResolutionCap.P720 -> "720p"
    VideoResolutionCap.P480 -> "480p"
}

@Composable
private fun frameRateLabel(cap: VideoFrameRateCap): String = when (cap) {
    VideoFrameRateCap.ORIGINAL -> stringResource(R.string.video_tools_original)
    VideoFrameRateCap.FPS_30 -> "30 fps"
    VideoFrameRateCap.FPS_24 -> "24 fps"
}

private fun codecLabel(codec: VideoCodecOption): String = when (codec) {
    VideoCodecOption.H264 -> "H.264"
    VideoCodecOption.H265 -> "H.265 (HEVC)"
}

private fun formatTargetMb(mb: Double): String {
    return if (mb % 1.0 == 0.0) mb.toInt().toString() else String.format(java.util.Locale.US, "%.1f", mb)
}
