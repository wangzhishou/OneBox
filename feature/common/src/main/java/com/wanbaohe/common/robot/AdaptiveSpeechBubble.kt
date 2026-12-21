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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.common.robot

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** 流式输出气泡最大尾部字符窗口，保留足够上下文同时避免气泡过高 */
const val ASSISTANT_STREAMING_WINDOW_CHARS = 56

/**
 * 自适应方向说话气泡轮廓：
 * - [arrowOnBottom] = true：气泡在助手上方，尖端朝下；
 * - [arrowOnBottom] = false：助手贴近顶部状态栏时自动翻转到下方，尖端朝上；
 * - [arrowCenterXFraction]：气泡贴近屏幕左右边缘时，尖端依然精准指向助手中心。
 */
class DirectionalSpeechBubbleShape(
    private val arrowSize: Dp = 8.dp,
    private val cornerRadius: Dp = 14.dp,
    private val arrowOnBottom: Boolean = true,
    private val arrowCenterXFraction: Float = 0.5f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val arrowPx = with(density) { arrowSize.toPx() }
        val radiusPx = with(density) { cornerRadius.toPx() }
            .coerceAtMost((size.height - arrowPx).coerceAtLeast(0f) / 2f)
            .coerceAtMost(size.width / 2f)
        val halfArrowW = arrowPx * 1.15f
        val safeMinX = (radiusPx + halfArrowW).coerceAtMost(size.width / 2f)
        val safeMaxX = (size.width - radiusPx - halfArrowW).coerceAtLeast(safeMinX)
        val tipX = (size.width * arrowCenterXFraction).coerceIn(safeMinX, safeMaxX)

        val path = Path().apply {
            if (arrowOnBottom) {
                val bodyBottom = (size.height - arrowPx).coerceAtLeast(0f)
                addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = bodyBottom,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                    )
                )
                moveTo(tipX - halfArrowW, bodyBottom - 1f)
                lineTo(tipX, size.height)
                lineTo(tipX + halfArrowW, bodyBottom - 1f)
                close()
            } else {
                val bodyTop = arrowPx.coerceAtMost(size.height)
                addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = bodyTop,
                        right = size.width,
                        bottom = size.height,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                    )
                )
                moveTo(tipX - halfArrowW, bodyTop + 1f)
                lineTo(tipX, 0f)
                lineTo(tipX + halfArrowW, bodyTop + 1f)
                close()
            }
        }
        return Outline.Generic(path)
    }
}

/**
 * 统一说话气泡组件（应用内与跨 App 系统悬浮窗共享）：
 * - 非流式消息（AI 物语、时段问候、剪贴板洞察、完成提示）使用流畅打字机效果逐字呈现；
 * - 流式消息直接节流更新单个 Text，彻底避免每 token 重建 AnimatedContent 造成的闪烁与组合开销。
 */
@Composable
fun AdaptiveSpeechBubble(
    text: String,
    isStreaming: Boolean,
    arrowOnBottom: Boolean = true,
    arrowCenterXFraction: Float = 0.5f,
    maxWidth: Dp = 248.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val arrowSize = 8.dp
    val shape = remember(arrowOnBottom, arrowCenterXFraction) {
        DirectionalSpeechBubbleShape(
            arrowSize = arrowSize,
            cornerRadius = 14.dp,
            arrowOnBottom = arrowOnBottom,
            arrowCenterXFraction = arrowCenterXFraction,
        )
    }

    // 非流式使用打字机；流式使用 60ms 轻量节流，零高频重组闪烁
    val displayedText = if (isStreaming) {
        rememberThrottledStreamingText(text)
    } else {
        rememberTypewriterText(text)
    }

    val topPad = if (arrowOnBottom) 9.dp else 9.dp + arrowSize
    val bottomPad = if (arrowOnBottom) 9.dp + arrowSize else 9.dp

    Box(
        modifier = modifier
            .widthIn(min = 64.dp, max = maxWidth)
            .glassBackground(
                style = GlassStyle.Thick,
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = shape,
            )
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(start = 12.dp, end = 12.dp, top = topPad, bottom = bottomPad),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = displayedText,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun rememberTypewriterText(fullText: String): String {
    var revealedChars by remember(fullText) { mutableIntStateOf(0) }

    LaunchedEffect(fullText) {
        if (fullText.isEmpty()) {
            revealedChars = 0
            return@LaunchedEffect
        }
        val total = fullText.length
        // 动态控制字间间隔，确保长句也能在 ~1.2s 内自然打完不拖沓
        val stepDelayMs = (1150L / total.coerceAtLeast(1)).coerceIn(18L, 38L)
        revealedChars = 1
        while (revealedChars < total) {
            delay(stepDelayMs)
            revealedChars += 1
        }
    }

    return if (revealedChars >= fullText.length) {
        fullText
    } else {
        fullText.take(revealedChars.coerceAtLeast(1))
    }
}

@Composable
private fun rememberThrottledStreamingText(rawText: String): String {
    val formatted = remember(rawText) {
        val compact = rawText.replace('\n', ' ').trim()
        if (compact.length <= ASSISTANT_STREAMING_WINDOW_CHARS) {
            compact
        } else {
            "…${compact.takeLast(ASSISTANT_STREAMING_WINDOW_CHARS - 1)}"
        }
    }
    var throttled by remember { mutableStateOf(formatted) }
    val latestFormatted by androidx.compose.runtime.rememberUpdatedState(formatted)

    // 固定 55ms 时间窗采样最新值（真正节流而非防抖），持续高速吐 token 时也能稳定刷新
    LaunchedEffect(Unit) {
        var lastEmitMs = 0L
        androidx.compose.runtime.snapshotFlow { latestFormatted }.collect { incoming ->
            if (incoming.isEmpty() || incoming.length < throttled.length) {
                throttled = incoming
                lastEmitMs = android.os.SystemClock.uptimeMillis()
                return@collect
            }
            val now = android.os.SystemClock.uptimeMillis()
            val remaining = 55L - (now - lastEmitMs)
            if (remaining > 0L) {
                delay(remaining)
            }
            throttled = latestFormatted
            lastEmitMs = android.os.SystemClock.uptimeMillis()
        }
    }
    return throttled
}

/**
 * 机器人画布内头盔/耳尖视觉顶端相对容器高度的内缩比例（容器顶部原本留有约 16%~20% 的透明留白）。
 * 气泡尖角直接贴合视觉头顶而非外框顶边，既紧凑又能省出一段高度，避免误判空间不足而翻转到下方。
 */
const val ASSISTANT_VISUAL_HEAD_TOP_FRACTION = 0.16f
const val ASSISTANT_STREAMING_HEAD_TOP_FRACTION = 0.10f
const val ASSISTANT_VISUAL_BOTTOM_FRACTION = 0.90f

/**
 * 应用内独立浮层气泡锚定容器：
 * 与机器人碰撞框彻底解耦，允许头顶气泡向上探入系统状态栏留白区域（负向安全区），仅在触及屏幕物理顶边时才向下翻转。
 */
@Composable
fun AnchoredSpeechBubbleOverlay(
    visible: Boolean,
    text: String,
    isStreaming: Boolean,
    containerSize: IntSize,
    safeTopPx: Float,
    safeBottomPx: Float,
    anchorTopLeft: IntOffset,
    anchorSize: IntSize,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (containerSize.width <= 0 || containerSize.height <= 0 || anchorSize.width <= 0) return

    val density = LocalDensity.current
    val view = LocalView.current
    val edgeMarginPx = remember(density) { with(density) { 12.dp.toPx() } }
    val topScreenMarginPx = remember(density) { with(density) { 4.dp.toPx() } }
    val verticalGapPx = remember(density) { with(density) { 2.dp.toPx() } }
    val arrowSafeInsetPx = remember(density) { with(density) { 18.dp.toPx() } }
    val cutoutGapPx = remember(density) { with(density) { 6.dp.toPx() } }
    val defaultBubbleW = remember(density) { with(density) { 180.dp.toPx() } }
    val defaultBubbleH = remember(density) { with(density) { 52.dp.toPx() } }
    val cutoutRects = remember(view, containerSize, safeTopPx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            view.rootWindowInsets?.displayCutout?.boundingRects.orEmpty()
        } else {
            emptyList()
        }
    }
    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }

    val estimatedW = if (bubbleSize.width > 0) bubbleSize.width.toFloat() else defaultBubbleW
    val estimatedH = if (bubbleSize.height > 0) bubbleSize.height.toFloat() else defaultBubbleH

    val anchorCenterX = anchorTopLeft.x + anchorSize.width / 2f
    val maxBubbleX = (containerSize.width - estimatedW - edgeMarginPx).coerceAtLeast(edgeMarginPx)
    var bubbleX = (anchorCenterX - estimatedW / 2f).coerceIn(edgeMarginPx, maxBubbleX)

    val headTopFraction = if (isStreaming) {
        ASSISTANT_STREAMING_HEAD_TOP_FRACTION
    } else {
        ASSISTANT_VISUAL_HEAD_TOP_FRACTION
    }
    val visualHeadTopY = anchorTopLeft.y + anchorSize.height * headTopFraction
    val visualBottomY = anchorTopLeft.y + anchorSize.height * ASSISTANT_VISUAL_BOTTOM_FRACTION

    val aboveY = visualHeadTopY - estimatedH - verticalGapPx
    // 允许头顶气泡探入顶部状态栏区域（相对 safeTopPx 为负偏移），只有超出屏幕物理上边缘才翻转到下方
    val arrowOnBottom = aboveY >= topScreenMarginPx
    val maxBubbleY = (containerSize.height - safeBottomPx - estimatedH - 4f).coerceAtLeast(topScreenMarginPx)

    var bubbleY = if (arrowOnBottom) {
        aboveY.coerceIn(topScreenMarginPx, maxBubbleY)
    } else {
        (visualBottomY + verticalGapPx).coerceIn(safeTopPx + 4f, maxBubbleY)
    }

    // 若头顶气泡探入状态栏时恰好与居中/侧边挖孔重叠，优先横向微移避开挖孔，其次贴合挖孔下沿
    // getDisplayCutout()/getBoundingRects() 自 API 28 才有；minSdk 26/27 上直接调用会 NoSuchMethodError
    if (arrowOnBottom && cutoutRects.isNotEmpty()) {
        for (rect in cutoutRects) {
            val overlapsVertically = bubbleY < rect.bottom + 2f && (bubbleY + estimatedH) > rect.top - 2f
            val overlapsHorizontally = bubbleX < rect.right + 4f && (bubbleX + estimatedW) > rect.left - 4f
            if (overlapsVertically && overlapsHorizontally) {
                val shiftRightX = (rect.right + cutoutGapPx).coerceIn(edgeMarginPx, maxBubbleX)
                val shiftLeftX = (rect.left - cutoutGapPx - estimatedW).coerceIn(edgeMarginPx, maxBubbleX)
                val canShiftRight = shiftRightX >= rect.right + 2f &&
                    anchorCenterX in (shiftRightX + arrowSafeInsetPx)..(shiftRightX + estimatedW - arrowSafeInsetPx)
                val canShiftLeft = (shiftLeftX + estimatedW) <= rect.left - 2f &&
                    anchorCenterX in (shiftLeftX + arrowSafeInsetPx)..(shiftLeftX + estimatedW - arrowSafeInsetPx)

                when {
                    canShiftRight -> bubbleX = shiftRightX
                    canShiftLeft -> bubbleX = shiftLeftX
                    rect.bottom + estimatedH <= anchorTopLeft.y + anchorSize.height * 0.24f -> {
                        bubbleY = rect.bottom.toFloat().coerceIn(topScreenMarginPx, maxBubbleY)
                    }
                }
            }
        }
    }

    val arrowCenterXFraction = if (estimatedW > 0f) {
        ((anchorCenterX - bubbleX) / estimatedW).coerceIn(0.14f, 0.86f)
    } else {
        0.5f
    }

    Box(
        modifier = modifier.offset { IntOffset(bubbleX.roundToInt(), bubbleY.roundToInt()) },
    ) {
        AnimatedVisibility(
            visible = visible && text.isNotBlank(),
            enter = fadeIn(tween(180)) + scaleIn(
                initialScale = 0.88f,
                transformOrigin = TransformOrigin(arrowCenterXFraction, if (arrowOnBottom) 1f else 0f),
                animationSpec = tween(200),
            ),
            exit = fadeOut(tween(140)) + scaleOut(
                targetScale = 0.92f,
                transformOrigin = TransformOrigin(arrowCenterXFraction, if (arrowOnBottom) 1f else 0f),
                animationSpec = tween(140),
            ),
        ) {
            AdaptiveSpeechBubble(
                text = text,
                isStreaming = isStreaming,
                arrowOnBottom = arrowOnBottom,
                arrowCenterXFraction = arrowCenterXFraction,
                onClick = onClick,
                modifier = Modifier.onSizeChanged { bubbleSize = it },
            )
        }
    }
}
