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

package com.wanbaohe.textcard.data.render

import android.text.StaticLayout
import com.wanbaohe.textcard.domain.model.CanvasSpec
import com.wanbaohe.textcard.domain.model.CardTextAlignment
import com.wanbaohe.textcard.domain.model.TextBlock
import com.wanbaohe.textcard.domain.model.TextCardDocument
import com.wanbaohe.textcard.domain.model.TextCardRenderState
import com.wanbaohe.textcard.domain.model.TextCardSegment
import com.wanbaohe.textcard.domain.model.TextCardRole
import com.wanbaohe.textcard.domain.render.TextCardLayout
import com.wanbaohe.textcard.domain.render.TextCardLayoutEngine
import com.wanbaohe.textcard.domain.render.TextCardLayoutException
import javax.inject.Inject
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

class AndroidTextCardLayoutEngine @Inject internal constructor() : TextCardLayoutEngine {

    override suspend fun layout(document: TextCardDocument): TextCardLayout {
        val pages = paginate(document)
        currentCoroutineContext().ensureActive()
        val longImageResult = runCatching { layoutLongImage(document) }
        return TextCardLayout(
            pages = pages,
            longImage = longImageResult.getOrNull(),
            longImageRequiredHeight = (longImageResult.exceptionOrNull() as?
                TextCardLayoutException.LongImageTooLarge)?.requiredHeight
        )
    }

    private suspend fun paginate(document: TextCardDocument): List<TextCardRenderState> {
        val canvas = document.canvas
        val width = canvas.width
        val height = canvas.height
        val arch = document.archetype
        val insets = document.effectiveContentInsets()
        val paddingLeft = (width * insets.left).coerceAtMost(width * 0.3f)
        val paddingRight = (width * insets.right).coerceAtMost(width * 0.3f)
        val paddingTop = (height * insets.top).coerceAtMost(height * 0.3f)
        val paddingBottom = (height * insets.bottom).coerceAtMost(height * 0.3f)
        val extraBodyLeft = width * arch.bodyLeftExtraInset
        val contentWidth = (width - paddingLeft - paddingRight).toInt().coerceAtLeast(1)
        val bodyContentWidth = (width - paddingLeft - extraBodyLeft - paddingRight).toInt().coerceAtLeast(1)
        val availableHeight = height - paddingTop - paddingBottom
        val pageNumberSpace = if (document.showPageNumber) {
            (width * 0.045f).coerceAtMost(availableHeight / 3f)
        } else 0f
        val top = paddingTop
        val bottom = height - paddingBottom - pageNumberSpace
        require(bottom - top > 1f) { "Canvas height is too small for the current width" }
        val pages = mutableListOf<MutableList<TextCardSegment>>()
        var current = mutableListOf<TextCardSegment>()
        var y = top
        var segmentIndex = 0

        fun finishPage() {
            if (current.isNotEmpty()) {
                pages += current
                current = mutableListOf()
            }
            y = top
        }

        fun positioned(
            block: TextBlock,
            role: TextCardRole,
            start: Int,
            end: Int,
            topPx: Float,
        ): TextCardSegment {
            val maxRoleWidth = if (role == TextCardRole.Body) bodyContentWidth else contentWidth
            val blockWidth = (width * block.widthRatio).toInt().coerceIn(1, maxRoleWidth)
            return TextCardSegment(
                block = block.copy(
                    id = "${block.id}_page_${pages.size}_segment_${segmentIndex++}",
                    baseTopRatio = topPx / width,
                    widthRatio = blockWidth.toFloat() / width,
                    widthManuallySet = true,
                    heightRatio = 0f
                ),
                role = role,
                sourceStart = start,
                sourceEnd = end
            )
        }

        TextCardRole.entries.forEachIndexed { roleIndex, role ->
            val source = document.block(role)
            if (source.content.isBlank()) return@forEachIndexed
            val maxRoleWidth = if (role == TextCardRole.Body) bodyContentWidth else contentWidth
            val roleContentWidth = (width * source.widthRatio).toInt().coerceIn(1, maxRoleWidth)
            if (current.isNotEmpty()) {
                y += when (roleIndex) {
                    1 -> width * 0.045f
                    2 -> width * 0.062f
                    else -> width * 0.02f
                }
            }
            if (document.isMarkdownMode && role == TextCardRole.Body) {
                val firstAvailable = (bottom - y).coerceAtLeast(1f)
                val fullAvailable = (bottom - top).coerceAtLeast(1f)
                val markdownPages = MarkdownCardPaginator.paginate(
                    source = source,
                    canvasWidth = width,
                    contentWidth = roleContentWidth,
                    firstPageAvailablePx = firstAvailable,
                    fullPageAvailablePx = fullAvailable,
                )
                markdownPages.forEachIndexed { pageIdx, chunk ->
                    if (pageIdx > 0) finishPage()
                    val chunkBlock = source.copy(
                        content = chunk.content,
                        styleSpans = emptyList(),
                        fontSpans = emptyList(),
                    )
                    current += positioned(
                        block = chunkBlock,
                        role = role,
                        start = chunk.sourceStart,
                        end = chunk.sourceEnd,
                        topPx = y,
                    )
                    y += chunk.estimatedHeightPx
                }
                return@forEachIndexed
            }
            var start = 0
            while (start < source.content.length) {
                currentCoroutineContext().ensureActive()
                val available = bottom - y
                if (available <= 1f) {
                    check(current.isNotEmpty()) { "No layout progress is possible on this canvas" }
                    finishPage()
                    continue
                }
                val chunkEnd = source.content.indexOf(TextCardDocument.MANUAL_PAGE_BREAK, start)
                    .takeIf { it >= 0 } ?: source.content.length
                if (chunkEnd == start) {
                    finishPage()
                    start++
                    continue
                }
                var remaining = source.slice(start, chunkEnd)
                var layout = remaining.createTextLayout(width, roleContentWidth)
                var fittingLines = fittingLineCount(layout, available)
                if (fittingLines == 0 && current.isNotEmpty()) {
                    finishPage()
                    continue
                }
                if (fittingLines == 0) {
                    val firstLineHeight = layout.getLineBottom(0).coerceAtLeast(1)
                    val scale = (available / firstLineHeight * 0.92f).coerceIn(0.1f, 1f)
                    remaining = remaining.copy(
                        sizeScale = (remaining.sizeScale * scale).coerceAtLeast(0.1f),
                        lineSpacingMultiplier = remaining.lineSpacingMultiplier.coerceAtMost(2f)
                    )
                    layout = remaining.createTextLayout(width, roleContentWidth)
                    fittingLines = fittingLineCount(layout, available)
                    check(fittingLines > 0) { "Canvas is too small for the current text style" }
                }
                val end = if (fittingLines == layout.lineCount) {
                    remaining.content.length
                } else {
                    val visibleLines = if (layout.lineCount - fittingLines == 1 && fittingLines > 2) {
                        fittingLines - 1
                    } else fittingLines
                    preferredBreakEnd(remaining.content, layout.getLineEnd(visibleLines - 1))
                }
                val segment = remaining.slice(0, end)
                val segmentLayout = if (end == remaining.content.length) {
                    layout
                } else {
                    segment.createTextLayout(width, roleContentWidth)
                }
                current += positioned(segment, role, start, start + end, y)
                y += segmentLayout.height
                start += end
                if (start < chunkEnd) {
                    finishPage()
                } else if (chunkEnd < source.content.length) {
                    finishPage()
                    start = chunkEnd + 1
                }
            }
        }
        if (current.isNotEmpty() || pages.isEmpty()) pages += current

        // 单页短文且版式启用了黄金视觉重心居中时，将整组文字微移至 44% 光学重心，彻底消除底部大面积死白
        val finalContentHeight = (y - top).coerceAtLeast(0f)
        val verticalSpan = (bottom - top).coerceAtLeast(1f)
        val centeredPages = if (
            arch.opticalVerticalCenter &&
            pages.size == 1 &&
            pages.first().isNotEmpty() &&
            finalContentHeight > 0f &&
            finalContentHeight < verticalSpan * 0.68f
        ) {
            val opticalDelta = ((verticalSpan - finalContentHeight) * 0.42f).coerceAtLeast(0f)
            val deltaRatio = opticalDelta / width.toFloat()
            listOf(
                pages.first().map { seg ->
                    seg.copy(block = seg.block.copy(baseTopRatio = seg.block.baseTopRatio + deltaRatio))
                }
            )
        } else {
            pages
        }

        return centeredPages.mapIndexed { index, blocks ->
            val pageNumber = if (document.showPageNumber && centeredPages.size > 1) {
                TextBlock(
                    id = "${TextCardDocument.ROLE_PAGE_NUMBER}_$index",
                    content = "${index + 1} / ${centeredPages.size}",
                    baseSizeRatio = 0.021f,
                    baseTopRatio = (
                        height - paddingBottom - min(width * 0.032f, pageNumberSpace * 0.8f)
                        ) / width,
                    widthRatio = contentWidth.toFloat() / width,
                    widthManuallySet = true,
                    heightRatio = 0f,
                    alignment = CardTextAlignment.Center,
                    color = document.body.color,
                    font = document.body.font,
                    alpha = 0.56f
                )
            } else null
            document.renderState(canvas, blocks, listOfNotNull(pageNumber))
        }
    }

    private fun layoutLongImage(document: TextCardDocument): TextCardRenderState {
        val canvas = document.canvas
        val width = canvas.width
        val arch = document.archetype
        val insets = document.effectiveContentInsets()
        val paddingLeft = (width * insets.left).coerceAtMost(width * 0.3f)
        val paddingRight = (width * insets.right).coerceAtMost(width * 0.3f)
        val paddingTop = (canvas.height * insets.top).coerceAtMost(canvas.height * 0.3f)
        val paddingBottom = (canvas.height * insets.bottom).coerceAtMost(canvas.height * 0.3f)
        val extraBodyLeft = width * arch.bodyLeftExtraInset
        val contentWidth = (width - paddingLeft - paddingRight).toInt().coerceAtLeast(1)
        val bodyContentWidth = (width - paddingLeft - extraBodyLeft - paddingRight).toInt().coerceAtLeast(1)
        val blocks = mutableListOf<TextCardSegment>()
        var y = paddingTop
        var segmentIndex = 0

        TextCardRole.entries.forEachIndexed { roleIndex, role ->
            val block = document.block(role).let { source ->
                if (document.isMarkdownMode && role == TextCardRole.Body) {
                    source.copy(
                        content = MarkdownCardPaginator.stripManualPageBreaks(source.content),
                        styleSpans = emptyList(),
                        fontSpans = emptyList(),
                    )
                } else if (source.content.contains(TextCardDocument.MANUAL_PAGE_BREAK)) {
                    source.copy(
                        content = source.content.replace(TextCardDocument.MANUAL_PAGE_BREAK, '\n')
                    )
                } else source
            }
            if (block.content.isBlank()) return@forEachIndexed
            if (blocks.isNotEmpty()) {
                y += when (roleIndex) {
                    1 -> width * 0.045f
                    2 -> width * 0.062f
                    else -> width * 0.02f
                }
            }
            val maxRoleWidth = if (role == TextCardRole.Body) bodyContentWidth else contentWidth
            val blockWidth = (width * block.widthRatio).toInt().coerceIn(1, maxRoleWidth)
            val laidOut = block.copy(
                widthRatio = blockWidth.toFloat() / width,
                widthManuallySet = true
            )
            val height = if (document.isMarkdownMode && role == TextCardRole.Body) {
                ceil(MarkdownCardPaginator.estimateTotalHeightPx(laidOut, width, blockWidth)).toInt()
            } else {
                laidOut.createTextLayout(width, blockWidth).height
            }
            blocks += TextCardSegment(
                block = laidOut.copy(
                    id = "${block.id}_long_${segmentIndex++}",
                    baseTopRatio = y / width,
                    heightRatio = 0f
                ),
                role = role,
                sourceStart = 0,
                sourceEnd = block.content.length
            )
            y += height
        }

        val requiredHeight = max(canvas.height, ceil(y + paddingBottom).toInt())
        val pixels = width.toLong() * requiredHeight
        if (requiredHeight > TextCardDocument.MAX_LONG_IMAGE_SIDE ||
            pixels > TextCardDocument.MAX_LONG_IMAGE_PIXELS
        ) {
            throw TextCardLayoutException.LongImageTooLarge(requiredHeight)
        }
        val outputCanvas = if (requiredHeight == canvas.height) {
            canvas
        } else {
            CanvasSpec.Custom(width, requiredHeight)
        }
        return document.renderState(outputCanvas, blocks)
    }

    private fun fittingLineCount(layout: StaticLayout, availableHeight: Float): Int {
        if (layout.height <= availableHeight) return layout.lineCount
        var low = 0
        var high = layout.lineCount
        while (low < high) {
            val mid = (low + high + 1) ushr 1
            if (layout.getLineBottom(mid - 1) <= availableHeight) low = mid else high = mid - 1
        }
        return low
    }
}

private fun TextCardDocument.renderState(
    canvas: CanvasSpec,
    segments: List<TextCardSegment>,
    additionalBlocks: List<TextBlock> = emptyList(),
): TextCardRenderState = TextCardRenderState(
    canvas = canvas,
    background = background,
    backgroundOpacity = backgroundOpacity,
    contentMode = contentMode,
    archetype = archetype,
    contentInsets = effectiveContentInsets(),
    accentColor = com.wanbaohe.textcard.domain.model.EditorialPresets.accentFor(background),
    textBlocks = segments.map { it.block } + additionalBlocks,
    segments = segments
)

private fun TextBlock.slice(start: Int, end: Int): TextBlock {
    val value = content.substring(start, end)
    val spans = styleSpans.mapNotNull { span ->
        val sliceStart = max(start, span.start)
        val sliceEnd = min(end, span.end)
        if (sliceStart < sliceEnd) {
            span.copy(start = sliceStart - start, end = sliceEnd - start)
        } else null
    }
    val fonts = fontSpans.mapNotNull { span ->
        val sliceStart = max(start, span.start)
        val sliceEnd = min(end, span.end)
        if (sliceStart < sliceEnd) {
            span.copy(start = sliceStart - start, end = sliceEnd - start)
        } else null
    }
    return copy(content = value, styleSpans = spans, fontSpans = fonts)
}
