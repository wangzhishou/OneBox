/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.ui.widget.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object TimelineDefaults {
    val RailWidth: Dp = 52.dp
    val DotSize: Dp = 8.dp
    val LineX: Dp = 42.dp
    val DotCenterY: Dp = 25.dp
}

/**
 * 单次测量时间轴行布局：先测量右侧卡片，再以卡片精确高度测量左侧时间轨，
 * 避免 `Row(Modifier.height(IntrinsicSize.Max))` 触发二次测量。
 */
@Composable
fun TimelineRowLayout(
    rail: @Composable () -> Unit,
    card: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    railWidth: Dp = TimelineDefaults.RailWidth,
) {
    Layout(
        content = {
            rail()
            card()
        },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val railWidthPx = railWidth.roundToPx().coerceAtMost(constraints.maxWidth)
        val cardMaxWidth = (constraints.maxWidth - railWidthPx).coerceAtLeast(0)
        val cardPlaceable = measurables[1].measure(
            constraints.copy(minWidth = cardMaxWidth, maxWidth = cardMaxWidth, minHeight = 0)
        )
        val rowHeight = cardPlaceable.height
        val railPlaceable = measurables[0].measure(
            Constraints.fixed(railWidthPx, rowHeight)
        )
        layout(constraints.maxWidth, rowHeight) {
            railPlaceable.placeRelative(0, 0)
            cardPlaceable.placeRelative(railWidthPx, 0)
        }
    }
}

/**
 * 时间轴左轨：时间文本 + 圆点 + 连接线（同日首/尾截断，中间自动跨过列表项间距 [itemGap]）。
 */
@Composable
fun TimelineRail(
    timeText: String,
    isFirstInDay: Boolean,
    isLastInDay: Boolean,
    itemGap: Dp,
    modifier: Modifier = Modifier,
    railWidth: Dp = TimelineDefaults.RailWidth,
    dotSize: Dp = TimelineDefaults.DotSize,
    lineX: Dp = TimelineDefaults.LineX,
    dotCenterY: Dp = TimelineDefaults.DotCenterY,
) {
    val railColor = MaterialTheme.colorScheme.onSurfaceVariant
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val dotColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
    Box(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .drawBehind {
                val x = lineX.toPx()
                val dotY = dotCenterY.toPx()
                val stroke = 1.dp.toPx()
                val bridge = itemGap.roundToPx().toFloat()
                if (!isFirstInDay) {
                    drawLine(lineColor, Offset(x, 0f), Offset(x, dotY), strokeWidth = stroke)
                }
                if (!isLastInDay) {
                    drawLine(lineColor, Offset(x, dotY), Offset(x, size.height + bridge), strokeWidth = stroke)
                }
            },
    ) {
        Text(
            text = timeText,
            style = MaterialTheme.typography.labelSmall,
            color = railColor,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = railWidth - lineX + dotSize / 2 + 4.dp, top = 16.dp),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(
                    end = railWidth - lineX - dotSize / 2,
                    top = dotCenterY - dotSize / 2,
                )
                .size(dotSize)
                .background(dotColor, CircleShape),
        )
    }
}
