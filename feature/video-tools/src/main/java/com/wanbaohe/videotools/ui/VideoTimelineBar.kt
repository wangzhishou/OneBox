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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.shifenmiao.core.R
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import java.io.File
import kotlin.math.roundToInt

/**
 * 预览舞台底部的紧凑型缩略图帧轨（Timeline Scrubber）：
 * - 展示异步采样缓存的帧缩略图；
 * - 支持左右双把手拖拽裁剪区间 + 点击跳转播放头；
 * - 包裹 [SoundEffectOnInteraction] 静音高频拖拽。
 */
@Composable
internal fun VideoTimelineBar(
    thumbnails: List<String>,
    durationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    currentPositionMs: Long,
    onRangeChange: (Long, Long) -> Unit,
    onSeekMs: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeDuration = durationMs.coerceAtLeast(1_000L)
    val startFraction = (trimStartMs.toFloat() / safeDuration).coerceIn(0f, 0.98f)
    val endFraction = (trimEndMs.toFloat() / safeDuration).coerceIn(startFraction + 0.02f, 1f)
    val playheadFraction = (currentPositionMs.toFloat() / safeDuration).coerceIn(0f, 1f)

    val currentStart by rememberUpdatedState(trimStartMs)
    val currentEnd by rememberUpdatedState(trimEndMs)

    val primaryColor = MaterialTheme.colorScheme.primary
    val scrimColor = MaterialTheme.colorScheme.scrim

    SoundEffectOnInteraction(enabled = false) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .glassBackground(
                    style = GlassStyle.Regular,
                    shape = ShapeDefaults.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                )
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDurationMs(trimStartMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        R.string.video_tools_selected_duration,
                        formatDurationMs((trimEndMs - trimStartMs).coerceAtLeast(0L)),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = formatDurationMs(trimEndMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(ShapeDefaults.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                val widthPx = with(LocalDensity.current) { maxWidth.toPx().coerceAtLeast(1f) }
                val handleWidth = 14.dp
                val handleWidthPx = with(LocalDensity.current) { handleWidth.toPx() }

                // 帧缩略图条
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(safeDuration) {
                            detectTapGestures { offset ->
                                val targetMs = ((offset.x / widthPx) * safeDuration).toLong()
                                onSeekMs(targetMs)
                            }
                        },
                ) {
                    if (thumbnails.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                    } else {
                        thumbnails.forEach { path ->
                            AsyncImage(
                                model = File(path),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }

                // 未选中区间的暗化遮罩 + 选区上下高亮边框 + 播放头竖线
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val leftX = startFraction * size.width
                    val rightX = endFraction * size.width
                    val playX = playheadFraction * size.width

                    if (leftX > 0f) {
                        drawRect(
                            color = scrimColor.copy(alpha = 0.52f),
                            topLeft = Offset.Zero,
                            size = androidx.compose.ui.geometry.Size(leftX, size.height),
                        )
                    }
                    if (rightX < size.width) {
                        drawRect(
                            color = scrimColor.copy(alpha = 0.52f),
                            topLeft = Offset(rightX, 0f),
                            size = androidx.compose.ui.geometry.Size(size.width - rightX, size.height),
                        )
                    }

                    // 选区上下边线
                    val stroke = 2.dp.toPx()
                    drawLine(
                        color = primaryColor,
                        start = Offset(leftX, stroke / 2f),
                        end = Offset(rightX, stroke / 2f),
                        strokeWidth = stroke,
                    )
                    drawLine(
                        color = primaryColor,
                        start = Offset(leftX, size.height - stroke / 2f),
                        end = Offset(rightX, size.height - stroke / 2f),
                        strokeWidth = stroke,
                    )

                    // 播放头指示线
                    drawLine(
                        color = Color.White,
                        start = Offset(playX, 0f),
                        end = Offset(playX, size.height),
                        strokeWidth = 2.dp.toPx(),
                    )
                }

                // 左把手
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (startFraction * (widthPx - handleWidthPx)).roundToInt(),
                                y = 0,
                            )
                        }
                        .width(handleWidth)
                        .fillMaxHeight()
                        .clip(ShapeDefaults.extraSmall)
                        .background(primaryColor)
                        .pointerInput(safeDuration, widthPx) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                change.consume()
                                val deltaMs = ((dragAmount / widthPx) * safeDuration).toLong()
                                val nextStart = (currentStart + deltaMs)
                                    .coerceIn(0L, (currentEnd - 200L).coerceAtLeast(0L))
                                onRangeChange(nextStart, currentEnd)
                                onSeekMs(nextStart)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(18.dp)
                            .background(MaterialTheme.colorScheme.onPrimary, ShapeDefaults.circle),
                    )
                }

                // 右把手
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (endFraction * (widthPx - handleWidthPx)).roundToInt(),
                                y = 0,
                            )
                        }
                        .width(handleWidth)
                        .fillMaxHeight()
                        .clip(ShapeDefaults.extraSmall)
                        .background(primaryColor)
                        .pointerInput(safeDuration, widthPx) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                change.consume()
                                val deltaMs = ((dragAmount / widthPx) * safeDuration).toLong()
                                val nextEnd = (currentEnd + deltaMs)
                                    .coerceIn((currentStart + 200L).coerceAtMost(safeDuration), safeDuration)
                                onRangeChange(currentStart, nextEnd)
                                onSeekMs(nextEnd)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(18.dp)
                            .background(MaterialTheme.colorScheme.onPrimary, ShapeDefaults.circle),
                    )
                }
            }
        }
    }
}
