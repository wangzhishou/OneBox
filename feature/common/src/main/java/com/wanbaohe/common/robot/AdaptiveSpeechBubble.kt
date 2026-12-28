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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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

/** 气泡尖角所在边，与气泡相对助手的方位一一对应 */
enum class SpeechBubbleArrowSide {
    /** 尖端在底边朝下（气泡位于助手上方） */
    Bottom,

    /** 尖端在右边朝右（气泡位于助手左侧） */
    Right,

    /** 尖端在左边朝左（气泡位于助手右侧） */
    Left,

    /** 尖端在顶边朝上（气泡位于助手下方） */
    Top,
}

/**
 * 四向自适应说话气泡轮廓：
 * - [arrowSide] 决定尖角位于气泡哪一条边（上/下/左/右）；
 * - [arrowCenterFraction] 控制尖角在对应边上的比例，保证气泡贴边夹紧后仍精准指向助手。
 */
class DirectionalSpeechBubbleShape(
    private val arrowSize: Dp = 8.dp,
    private val cornerRadius: Dp = 14.dp,
    private val arrowSide: SpeechBubbleArrowSide = SpeechBubbleArrowSide.Bottom,
    private val arrowCenterFraction: Float = 0.5f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val arrowPx = with(density) { arrowSize.toPx() }
        val cornerPx = with(density) { cornerRadius.toPx() }
        val bodyPath = Path()
        val arrowPath = Path()

        when (arrowSide) {
            SpeechBubbleArrowSide.Bottom -> {
                val bodyBottom = (size.height - arrowPx).coerceAtLeast(0f)
                val radiusPx = cornerPx
                    .coerceAtMost(bodyBottom / 2f)
                    .coerceAtMost(size.width / 2f)
                val halfArrowW = (arrowPx * 1.15f)
                    .coerceAtMost((size.width / 2f - radiusPx * 0.4f).coerceAtLeast(arrowPx * 0.65f))
                val safeMinX = (radiusPx + halfArrowW).coerceAtMost(size.width / 2f)
                val safeMaxX = (size.width - radiusPx - halfArrowW).coerceAtLeast(safeMinX)
                val tipX = (size.width * arrowCenterFraction).coerceIn(safeMinX, safeMaxX)
                val baseY = (bodyBottom - 3f).coerceAtLeast(0f)

                bodyPath.addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = bodyBottom,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                    )
                )
                arrowPath.apply {
                    moveTo(tipX - halfArrowW, baseY)
                    lineTo(tipX, size.height)
                    lineTo(tipX + halfArrowW, baseY)
                    close()
                }
            }

            SpeechBubbleArrowSide.Top -> {
                val bodyTop = arrowPx.coerceAtMost(size.height)
                val bodyHeight = (size.height - bodyTop).coerceAtLeast(0f)
                val radiusPx = cornerPx
                    .coerceAtMost(bodyHeight / 2f)
                    .coerceAtMost(size.width / 2f)
                val halfArrowW = (arrowPx * 1.15f)
                    .coerceAtMost((size.width / 2f - radiusPx * 0.4f).coerceAtLeast(arrowPx * 0.65f))
                val safeMinX = (radiusPx + halfArrowW).coerceAtMost(size.width / 2f)
                val safeMaxX = (size.width - radiusPx - halfArrowW).coerceAtLeast(safeMinX)
                val tipX = (size.width * arrowCenterFraction).coerceIn(safeMinX, safeMaxX)
                val baseY = (bodyTop + 3f).coerceAtMost(size.height)

                bodyPath.addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = bodyTop,
                        right = size.width,
                        bottom = size.height,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                    )
                )
                arrowPath.apply {
                    moveTo(tipX - halfArrowW, baseY)
                    lineTo(tipX, 0f)
                    lineTo(tipX + halfArrowW, baseY)
                    close()
                }
            }

            SpeechBubbleArrowSide.Right -> {
                val bodyRight = (size.width - arrowPx).coerceAtLeast(0f)
                val radiusPx = cornerPx
                    .coerceAtMost(size.height / 2f)
                    .coerceAtMost(bodyRight / 2f)
                val halfArrowH = (arrowPx * 0.95f)
                    .coerceAtMost((size.height / 2f - radiusPx * 0.45f).coerceAtLeast(arrowPx * 0.6f))
                val safeMinY = (radiusPx + halfArrowH).coerceAtMost(size.height / 2f)
                val safeMaxY = (size.height - radiusPx - halfArrowH).coerceAtLeast(safeMinY)
                val tipY = (size.height * arrowCenterFraction).coerceIn(safeMinY, safeMaxY)
                val baseX = (bodyRight - 3f).coerceAtLeast(0f)

                bodyPath.addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = 0f,
                        right = bodyRight,
                        bottom = size.height,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                    )
                )
                arrowPath.apply {
                    moveTo(baseX, tipY - halfArrowH)
                    lineTo(size.width, tipY)
                    lineTo(baseX, tipY + halfArrowH)
                    close()
                }
            }

            SpeechBubbleArrowSide.Left -> {
                val bodyLeft = arrowPx.coerceAtMost(size.width)
                val bodyWidth = (size.width - bodyLeft).coerceAtLeast(0f)
                val radiusPx = cornerPx
                    .coerceAtMost(size.height / 2f)
                    .coerceAtMost(bodyWidth / 2f)
                val halfArrowH = (arrowPx * 0.95f)
                    .coerceAtMost((size.height / 2f - radiusPx * 0.45f).coerceAtLeast(arrowPx * 0.6f))
                val safeMinY = (radiusPx + halfArrowH).coerceAtMost(size.height / 2f)
                val safeMaxY = (size.height - radiusPx - halfArrowH).coerceAtLeast(safeMinY)
                val tipY = (size.height * arrowCenterFraction).coerceIn(safeMinY, safeMaxY)
                val baseX = (bodyLeft + 3f).coerceAtMost(size.width)

                bodyPath.addRoundRect(
                    RoundRect(
                        left = bodyLeft,
                        top = 0f,
                        right = size.width,
                        bottom = size.height,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                    )
                )
                arrowPath.apply {
                    moveTo(baseX, tipY - halfArrowH)
                    lineTo(0f, tipY)
                    lineTo(baseX, tipY + halfArrowH)
                    close()
                }
            }
        }

        val combined = Path.combine(PathOperation.Union, bodyPath, arrowPath)
        return Outline.Generic(combined)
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
    arrowSide: SpeechBubbleArrowSide = SpeechBubbleArrowSide.Bottom,
    arrowCenterFraction: Float = 0.5f,
    maxWidth: Dp = 248.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val arrowSize = 8.dp
    val shape = remember(arrowSide, arrowCenterFraction) {
        DirectionalSpeechBubbleShape(
            arrowSize = arrowSize,
            cornerRadius = 14.dp,
            arrowSide = arrowSide,
            arrowCenterFraction = arrowCenterFraction,
        )
    }

    // 非流式使用打字机；流式使用 55ms 轻量节流，零高频重组闪烁
    val displayedText = if (isStreaming) {
        rememberThrottledStreamingText(text)
    } else {
        rememberTypewriterText(text)
    }

    val leftPad = if (arrowSide == SpeechBubbleArrowSide.Left) 12.dp + arrowSize else 12.dp
    val rightPad = if (arrowSide == SpeechBubbleArrowSide.Right) 12.dp + arrowSize else 12.dp
    val topPad = if (arrowSide == SpeechBubbleArrowSide.Top) 9.dp + arrowSize else 9.dp
    val bottomPad = if (arrowSide == SpeechBubbleArrowSide.Bottom) 9.dp + arrowSize else 9.dp

    Box(
        modifier = modifier
            .widthIn(min = 64.dp, max = maxWidth)
            .glassBackground(
                style = GlassStyle.Thick,
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = shape,
            )
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(PaddingValues.Absolute(left = leftPad, top = topPad, right = rightPad, bottom = bottomPad)),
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
 * 机器人画布内视觉轮廓相对外框容器的内缩比例，使四向气泡尖角贴合角色头盔/侧颊而非透明外框边缘。
 */
const val ASSISTANT_VISUAL_HEAD_TOP_FRACTION = 0.16f
const val ASSISTANT_STREAMING_HEAD_TOP_FRACTION = 0.10f
const val ASSISTANT_VISUAL_BOTTOM_FRACTION = 0.90f
const val ASSISTANT_VISUAL_LEFT_FRACTION = 0.14f
const val ASSISTANT_VISUAL_RIGHT_FRACTION = 0.86f
const val ASSISTANT_VISUAL_SIDE_ARROW_Y_FRACTION = 0.44f

/** 四向气泡最终摆放结果（应用内与系统级悬浮窗共用） */
data class SpeechBubblePlacement(
    val x: Float,
    val y: Float,
    val arrowSide: SpeechBubbleArrowSide,
    val arrowCenterFraction: Float,
    val maxWidthPx: Float,
)

/**
 * 四向自适应气泡定位器（应用内浮层与跨 App 悬浮窗共享）：
 * 1. 上方在状态栏安全区下方有完整空间时优先放上方（[SpeechBubbleArrowSide.Bottom]）；
 * 2. 上方空间不足（例如首页默认右上角停靠位）时，优先左侧（[SpeechBubbleArrowSide.Right]）；
 * 3. 左侧空间不足（例如贴近左上角）时，其次右侧（[SpeechBubbleArrowSide.Left]）；
 * 4. 左右均不足时（如极窄分屏顶部居中），最后保底底部（[SpeechBubbleArrowSide.Top]）。
 */
fun resolveSpeechBubblePlacement(
    containerWidth: Float,
    safeTopY: Float,
    safeBottomY: Float,
    anchorLeft: Float,
    anchorTop: Float,
    anchorWidth: Float,
    anchorHeight: Float,
    measuredWidth: Float,
    measuredHeight: Float,
    previousArrowSide: SpeechBubbleArrowSide?,
    isStreaming: Boolean,
    arrowPx: Float,
    defaultBubbleWidthPx: Float,
    defaultBubbleHeightPx: Float,
    maxBubbleWidthPx: Float,
    minBubbleWidthPx: Float,
    minSideBubbleWidthPx: Float,
    edgeMarginPx: Float,
    verticalSafeMarginPx: Float,
    verticalGapPx: Float,
    horizontalGapPx: Float,
): SpeechBubblePlacement {
    val headTopFraction = if (isStreaming) {
        ASSISTANT_STREAMING_HEAD_TOP_FRACTION
    } else {
        ASSISTANT_VISUAL_HEAD_TOP_FRACTION
    }
    val visualHeadTopY = anchorTop + anchorHeight * headTopFraction
    val visualBottomY = anchorTop + anchorHeight * ASSISTANT_VISUAL_BOTTOM_FRACTION
    val visualLeftX = anchorLeft + anchorWidth * ASSISTANT_VISUAL_LEFT_FRACTION
    val visualRightX = anchorLeft + anchorWidth * ASSISTANT_VISUAL_RIGHT_FRACTION
    val anchorCenterX = anchorLeft + anchorWidth / 2f
    val sideArrowTargetY = anchorTop + anchorHeight * ASSISTANT_VISUAL_SIDE_ARROW_Y_FRACTION

    val clampedMaxWidth = maxBubbleWidthPx.coerceAtMost(
        (containerWidth - edgeMarginPx * 2f).coerceAtLeast(minBubbleWidthPx),
    )

    // 将实测尺寸归一化为不含尖角的主体宽高，消除水平/垂直尖角切换引起的 8dp 高度回弹震荡
    val hasMeasured = measuredWidth > 0f && measuredHeight > 0f
    val wasVertical = previousArrowSide == null ||
        previousArrowSide == SpeechBubbleArrowSide.Bottom ||
        previousArrowSide == SpeechBubbleArrowSide.Top
    val bodyHeight = if (hasMeasured) {
        if (wasVertical) (measuredHeight - arrowPx).coerceAtLeast(1f) else measuredHeight
    } else {
        (defaultBubbleHeightPx - arrowPx).coerceAtLeast(1f)
    }
    val bodyWidth = if (hasMeasured) {
        if (wasVertical) measuredWidth else (measuredWidth - arrowPx).coerceAtLeast(1f)
    } else {
        defaultBubbleWidthPx
    }

    val verticalBubbleW = bodyWidth.coerceAtMost(clampedMaxWidth)
    val verticalBubbleH = bodyHeight + arrowPx
    val sideBubbleW = if (hasMeasured && !wasVertical) {
        measuredWidth.coerceAtMost(clampedMaxWidth)
    } else {
        (bodyWidth + arrowPx).coerceAtMost(clampedMaxWidth)
    }
    val sideBubbleH = bodyHeight

    val minSafeY = safeTopY + verticalSafeMarginPx
    val aboveY = visualHeadTopY - verticalBubbleH - verticalGapPx
    val canPlaceAbove = aboveY >= minSafeY

    if (canPlaceAbove) {
        val maxBubbleX = (containerWidth - verticalBubbleW - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val bubbleX = (anchorCenterX - verticalBubbleW / 2f).coerceIn(edgeMarginPx, maxBubbleX)
        val maxBubbleY = (safeBottomY - verticalBubbleH - verticalSafeMarginPx).coerceAtLeast(minSafeY)
        val bubbleY = aboveY.coerceIn(minSafeY, maxBubbleY)
        val arrowFraction = if (verticalBubbleW > 0f) {
            ((anchorCenterX - bubbleX) / verticalBubbleW).coerceIn(0.14f, 0.86f)
        } else {
            0.5f
        }
        return SpeechBubblePlacement(
            x = bubbleX,
            y = bubbleY,
            arrowSide = SpeechBubbleArrowSide.Bottom,
            arrowCenterFraction = arrowFraction,
            maxWidthPx = clampedMaxWidth,
        )
    }

    val availableLeftW = visualLeftX - horizontalGapPx - edgeMarginPx
    if (availableLeftW >= minSideBubbleWidthPx) {
        val allowedMaxW = availableLeftW.coerceAtMost(clampedMaxWidth)
        val effectiveW = sideBubbleW.coerceAtMost(allowedMaxW)
        val bubbleX = (visualLeftX - horizontalGapPx - effectiveW).coerceAtLeast(edgeMarginPx)
        val maxBubbleY = (safeBottomY - sideBubbleH - verticalSafeMarginPx).coerceAtLeast(minSafeY)
        val bubbleY = (sideArrowTargetY - sideBubbleH / 2f).coerceIn(minSafeY, maxBubbleY)
        val arrowFraction = if (sideBubbleH > 0f) {
            ((sideArrowTargetY - bubbleY) / sideBubbleH).coerceIn(0.22f, 0.78f)
        } else {
            0.5f
        }
        return SpeechBubblePlacement(
            x = bubbleX,
            y = bubbleY,
            arrowSide = SpeechBubbleArrowSide.Right,
            arrowCenterFraction = arrowFraction,
            maxWidthPx = allowedMaxW,
        )
    }

    val availableRightW = (containerWidth - edgeMarginPx) - (visualRightX + horizontalGapPx)
    if (availableRightW >= minSideBubbleWidthPx) {
        val allowedMaxW = availableRightW.coerceAtMost(clampedMaxWidth)
        val effectiveW = sideBubbleW.coerceAtMost(allowedMaxW)
        val maxBubbleX = (containerWidth - edgeMarginPx - effectiveW).coerceAtLeast(edgeMarginPx)
        val bubbleX = (visualRightX + horizontalGapPx).coerceIn(edgeMarginPx, maxBubbleX)
        val maxBubbleY = (safeBottomY - sideBubbleH - verticalSafeMarginPx).coerceAtLeast(minSafeY)
        val bubbleY = (sideArrowTargetY - sideBubbleH / 2f).coerceIn(minSafeY, maxBubbleY)
        val arrowFraction = if (sideBubbleH > 0f) {
            ((sideArrowTargetY - bubbleY) / sideBubbleH).coerceIn(0.22f, 0.78f)
        } else {
            0.5f
        }
        return SpeechBubblePlacement(
            x = bubbleX,
            y = bubbleY,
            arrowSide = SpeechBubbleArrowSide.Left,
            arrowCenterFraction = arrowFraction,
            maxWidthPx = allowedMaxW,
        )
    }

    val maxBubbleX = (containerWidth - verticalBubbleW - edgeMarginPx).coerceAtLeast(edgeMarginPx)
    val bubbleX = (anchorCenterX - verticalBubbleW / 2f).coerceIn(edgeMarginPx, maxBubbleX)
    val maxBubbleY = (safeBottomY - verticalBubbleH - verticalSafeMarginPx).coerceAtLeast(minSafeY)
    val bubbleY = (visualBottomY + verticalGapPx).coerceIn(minSafeY, maxBubbleY)
    val arrowFraction = if (verticalBubbleW > 0f) {
        ((anchorCenterX - bubbleX) / verticalBubbleW).coerceIn(0.14f, 0.86f)
    } else {
        0.5f
    }
    return SpeechBubblePlacement(
        x = bubbleX,
        y = bubbleY,
        arrowSide = SpeechBubbleArrowSide.Top,
        arrowCenterFraction = arrowFraction,
        maxWidthPx = clampedMaxWidth,
    )
}

/**
 * 应用内独立浮层气泡锚定容器：
 * 与机器人碰撞框彻底解耦，按「上方安全区 → 左侧 → 右侧 → 保底底部」四向自适应避让状态栏与屏幕边缘。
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
    val edgeMarginPx = remember(density) { with(density) { 12.dp.toPx() } }
    val verticalSafeMarginPx = remember(density) { with(density) { 4.dp.toPx() } }
    val verticalGapPx = remember(density) { with(density) { 2.dp.toPx() } }
    val horizontalGapPx = remember(density) { with(density) { 4.dp.toPx() } }
    val arrowPx = remember(density) { with(density) { 8.dp.toPx() } }
    val defaultBubbleW = remember(density) { with(density) { 180.dp.toPx() } }
    val defaultBubbleH = remember(density) { with(density) { 52.dp.toPx() } }
    val maxBubbleW = remember(density) { with(density) { 248.dp.toPx() } }
    val minBubbleW = remember(density) { with(density) { 64.dp.toPx() } }
    val minSideBubbleW = remember(density) { with(density) { 148.dp.toPx() } }

    var bubbleSize by remember { mutableStateOf(IntSize.Zero) }
    var measuredArrowSide by remember { mutableStateOf<SpeechBubbleArrowSide?>(null) }

    val placement = resolveSpeechBubblePlacement(
        containerWidth = containerSize.width.toFloat(),
        safeTopY = safeTopPx,
        safeBottomY = (containerSize.height - safeBottomPx).coerceAtLeast(safeTopPx),
        anchorLeft = anchorTopLeft.x.toFloat(),
        anchorTop = anchorTopLeft.y.toFloat(),
        anchorWidth = anchorSize.width.toFloat(),
        anchorHeight = anchorSize.height.toFloat(),
        measuredWidth = bubbleSize.width.toFloat(),
        measuredHeight = bubbleSize.height.toFloat(),
        previousArrowSide = measuredArrowSide,
        isStreaming = isStreaming,
        arrowPx = arrowPx,
        defaultBubbleWidthPx = defaultBubbleW,
        defaultBubbleHeightPx = defaultBubbleH,
        maxBubbleWidthPx = maxBubbleW,
        minBubbleWidthPx = minBubbleW,
        minSideBubbleWidthPx = minSideBubbleW,
        edgeMarginPx = edgeMarginPx,
        verticalSafeMarginPx = verticalSafeMarginPx,
        verticalGapPx = verticalGapPx,
        horizontalGapPx = horizontalGapPx,
    )

    val transformOrigin = when (placement.arrowSide) {
        SpeechBubbleArrowSide.Bottom -> TransformOrigin(placement.arrowCenterFraction, 1f)
        SpeechBubbleArrowSide.Top -> TransformOrigin(placement.arrowCenterFraction, 0f)
        SpeechBubbleArrowSide.Right -> TransformOrigin(1f, placement.arrowCenterFraction)
        SpeechBubbleArrowSide.Left -> TransformOrigin(0f, placement.arrowCenterFraction)
    }

    Box(
        modifier = modifier.offset { IntOffset(placement.x.roundToInt(), placement.y.roundToInt()) },
    ) {
        AnimatedVisibility(
            visible = visible && text.isNotBlank(),
            enter = fadeIn(tween(180)) + scaleIn(
                initialScale = 0.88f,
                transformOrigin = transformOrigin,
                animationSpec = tween(200),
            ),
            exit = fadeOut(tween(140)) + scaleOut(
                targetScale = 0.92f,
                transformOrigin = transformOrigin,
                animationSpec = tween(140),
            ),
        ) {
            DisposableEffect(Unit) {
                onDispose {
                    bubbleSize = IntSize.Zero
                    measuredArrowSide = null
                }
            }

            AdaptiveSpeechBubble(
                text = text,
                isStreaming = isStreaming,
                arrowSide = placement.arrowSide,
                arrowCenterFraction = placement.arrowCenterFraction,
                maxWidth = with(density) { placement.maxWidthPx.toDp() },
                onClick = onClick,
                modifier = Modifier.onSizeChanged { size ->
                    bubbleSize = size
                    measuredArrowSide = placement.arrowSide
                },
            )
        }
    }
}
