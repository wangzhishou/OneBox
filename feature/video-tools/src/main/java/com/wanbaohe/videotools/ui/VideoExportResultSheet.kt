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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.core.interfaces.video.VideoProcessingResult
import com.wanbaohe.core.interfaces.video.VideoTaskState
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.GlassWavyLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors

@Composable
internal fun VideoExportResultSheet(
    visible: Boolean,
    taskState: VideoTaskState?,
    deletedOriginal: Boolean,
    canDeleteOriginal: Boolean,
    onDismiss: () -> Unit,
    onCancelExport: () -> Unit,
    onRetryExport: () -> Unit,
    onShare: (VideoProcessingResult) -> Unit,
    onOpenPlayer: (VideoProcessingResult) -> Unit,
    onOpenFolder: (VideoProcessingResult) -> Unit,
    onRequestDeleteOriginal: () -> Unit,
) {
    val isRunning = taskState is VideoTaskState.Preparing ||
        taskState is VideoTaskState.Progress ||
        taskState is VideoTaskState.Saving

    val title = when (taskState) {
        is VideoTaskState.Success -> stringResource(R.string.video_tools_export_done)
        is VideoTaskState.Failed -> stringResource(R.string.video_tools_export_failed)
        else -> stringResource(R.string.video_tools_exporting_title)
    }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!isRunning) onDismiss() },
        title = title,
        cancelable = !isRunning,
        dragToDismissEnabled = !isRunning,
        closeEnabled = !isRunning,
        onClose = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (taskState) {
                is VideoTaskState.Preparing -> {
                    GlassWavyLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = stringResource(R.string.video_tools_state_preparing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GlassOutlinedButton(
                        onClick = onCancelExport,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }

                is VideoTaskState.Progress -> {
                    GlassWavyLinearProgressIndicator(
                        progress = { (taskState.percent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${taskState.percent}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        val remaining = taskState.estimatedRemainingMs
                        Text(
                            text = if (remaining != null && remaining > 0L) {
                                stringResource(
                                    R.string.video_tools_remaining_time,
                                    formatDurationMs(remaining),
                                )
                            } else {
                                stringResource(
                                    R.string.video_tools_elapsed_time,
                                    formatDurationMs(taskState.elapsedMs),
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    GlassOutlinedButton(
                        onClick = onCancelExport,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }

                is VideoTaskState.Saving -> {
                    GlassWavyLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = stringResource(R.string.video_tools_state_saving),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                is VideoTaskState.Success -> {
                    ExportResultContent(
                        result = taskState.result,
                        deletedOriginal = deletedOriginal,
                        canDeleteOriginal = canDeleteOriginal,
                        onShare = { onShare(taskState.result) },
                        onOpenPlayer = { onOpenPlayer(taskState.result) },
                        onOpenFolder = { onOpenFolder(taskState.result) },
                        onRequestDeleteOriginal = onRequestDeleteOriginal,
                    )
                }

                is VideoTaskState.Failed -> {
                    GlassCard(
                        style = GlassStyle.Regular,
                        colors = tintedGlassCardColors(MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = taskState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassOutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.close))
                        }
                        GlassButton(
                            onClick = onRetryExport,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.video_tools_retry))
                        }
                    }
                }

                VideoTaskState.Cancelled, null -> Unit
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ExportResultContent(
    result: VideoProcessingResult,
    deletedOriginal: Boolean,
    canDeleteOriginal: Boolean,
    onShare: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenFolder: () -> Unit,
    onRequestDeleteOriginal: () -> Unit,
) {
    GlassCard(
        style = GlassStyle.Regular,
        colors = tintedGlassCardColors(MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = result.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${formatFileSizeBytes(result.originalSizeBytes)} → ${formatFileSizeBytes(result.outputSizeBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                when {
                    result.savedRatioPercent > 0 -> {
                        Text(
                            text = "-${result.savedRatioPercent}%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    result.isLargerThanOriginal && result.grewRatioPercent > 0 -> {
                        Text(
                            text = "+${result.grewRatioPercent}%",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            val metaLine = buildList {
                if (!result.isAudio && result.width > 0 && result.height > 0) {
                    add("${result.width}×${result.height}")
                }
                add(formatDurationMs(result.durationMs))
                if (result.usedCodec.isNotBlank()) {
                    add(result.usedCodec)
                }
            }.joinToString(" · ")

            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (result.usedFastTransmux) {
                Text(
                    text = stringResource(R.string.video_tools_fast_transmux_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            if (result.fallbackToH264) {
                Text(
                    text = stringResource(R.string.video_tools_hevc_fallback_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            Text(
                text = result.savingPath,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (result.isLargerThanOriginal && result.grewRatioPercent > 0) {
        GlassCard(
            style = GlassStyle.Regular,
            colors = tintedGlassCardColors(MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.video_tools_size_increased_warning, result.grewRatioPercent),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp),
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassButton(
            onClick = onShare,
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Outlined.LineShare, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.video_tools_share))
        }
        GlassTonalButton(
            onClick = onOpenPlayer,
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Outlined.LinePlay, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.video_tools_open_player))
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassOutlinedButton(
            onClick = onOpenFolder,
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Outlined.LineFolder, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.video_tools_open_folder))
        }
        if (!deletedOriginal && canDeleteOriginal && !result.isLargerThanOriginal) {
            GlassOutlinedButton(
                onClick = onRequestDeleteOriginal,
                contentColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Outlined.LineDeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.video_tools_delete_original))
            }
        }
    }
}
