/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.ui.widget.media

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePauseBars
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import java.util.concurrent.TimeUnit

/** 进度/时长的统一格式：不到一小时 mm:ss，超过一小时 h:mm:ss。 */
fun formatMediaDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1000L
    val hours = TimeUnit.SECONDS.toHours(totalSeconds)
    val minutes = TimeUnit.SECONDS.toMinutes(totalSeconds) % 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

/**
 * 圆形播放/暂停按钮（音乐播放器、Markdown 内联音频、语音工坊等场景复用）。
 *
 * primaryContainer 填充 + onPrimaryContainer 图标，全量适配毛玻璃开关。
 */
@Composable
fun PlayPauseCircle(
    isPlaying: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
) {
    GlassSurface(
        onClick = onClick,
        shape = CircleShape,
        pressedShape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        style = GlassStyle.Dense,
        borderWidth = 0.dp,
        modifier = modifier
            .size(size)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            },
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Outlined.LinePauseBars else Icons.Outlined.LinePlay,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(size * 0.44f),
            )
        }
    }
}

/**
 * 轻量媒体进度条：4dp 圆头细轨 + 13dp 圆点 + 左右等宽时长。
 *
 * 按下事件先 consume，在滚动容器内横向拖动不会与纵向滚动冲突。
 */
@Composable
fun MediaSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    showTimes: Boolean = true,
    activeColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
    thumbColor: Color = activeColor,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val enabled = durationMs > 0L
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val progress = if (!enabled) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    val shownProgress = dragFraction ?: progress

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(shownProgress, 0f..1f)
                    setProgress { target ->
                        if (enabled) {
                            onSeek(target.coerceIn(0f, 1f))
                            true
                        } else {
                            false
                        }
                    }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    fun fractionOf(x: Float): Float =
                        (x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)

                    awaitEachGesture {
                        // 先消费按下事件，父级滚动容器就拿不到这次手势
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        dragFraction = fractionOf(down.position.x)
                        var pressed = true
                        while (pressed) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            pressed = change.pressed
                            if (pressed) {
                                dragFraction = fractionOf(change.position.x)
                                change.consume()
                            }
                        }
                        dragFraction?.let(onSeek)
                        dragFraction = null
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerY = size.height / 2f
                val trackHeight = 4.dp.toPx()
                val activeEnd = size.width * shownProgress
                drawLine(
                    color = inactiveColor,
                    start = Offset(0f, centerY),
                    end = Offset(size.width, centerY),
                    strokeWidth = trackHeight,
                    cap = StrokeCap.Round,
                )
                if (shownProgress > 0f) {
                    drawLine(
                        color = activeColor,
                        start = Offset(0f, centerY),
                        end = Offset(activeEnd, centerY),
                        strokeWidth = trackHeight,
                        cap = StrokeCap.Round,
                    )
                }
                drawCircle(
                    color = thumbColor,
                    radius = 6.5.dp.toPx(),
                    center = Offset(activeEnd.coerceIn(0f, size.width), centerY),
                )
            }
        }
        if (showTimes) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatMediaDuration(
                        (durationMs * shownProgress).toLong().takeIf { it > 0L } ?: positionMs
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = textColor,
                )
                Text(
                    text = formatMediaDuration(durationMs),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = textColor,
                )
            }
        }
    }
}

/**
 * 紧凑型内联音频播放卡片：左侧圆形播放键 + 右侧标题/扩展动作 + 细轨进度条。
 *
 * 供 Markdown 内联音频、语音工坊合成结果播放等跨模块复用。
 */
@Composable
fun CompactAudioPlayerCard(
    title: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    playPauseContentDescription: String,
    onTogglePlayPause: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
    isBuffering: Boolean = false,
    errorMessage: String? = null,
    shape: Shape = AutoCornersShape(20.dp),
    trailingActions: @Composable RowScope.() -> Unit = {},
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayPauseCircle(
                isPlaying = isPlaying,
                contentDescription = playPauseContentDescription,
                onClick = onTogglePlayPause,
                size = 52.dp,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isBuffering) {
                        GlassCircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                    trailingActions()
                }
                MediaSeekBar(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    onSeek = onSeekFraction,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
