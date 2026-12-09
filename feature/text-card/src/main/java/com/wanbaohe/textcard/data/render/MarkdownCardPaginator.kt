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

package com.wanbaohe.textcard.data.render

import com.hrm.markdown.parser.MarkdownParserConfig
import com.hrm.markdown.parser.ast.BlankLine
import com.hrm.markdown.parser.ast.Node
import com.wanbaohe.textcard.domain.model.TextBlock
import com.wanbaohe.textcard.domain.model.TextCardDocument
import kotlin.math.ceil
import kotlin.math.max

/**
 * 基于 Markdown AST 顶层块的图文卡片分页与高度估算器。
 *
 * 复用 `com.hrm.markdown.parser` 解析顶层块边界，确保代码块、流程图（Mermaid/PlantUML/DOT）、
 * 块级公式（`$$...$$`）、表格等原子块不会被腰斩；同时支持 `\u000C` 和 `<!-- pagebreak -->`
 * 手动分页标记。
 */
internal object MarkdownCardPaginator {

    data class PageChunk(
        val content: String,
        val sourceStart: Int,
        val sourceEnd: Int,
        val estimatedHeightPx: Float,
    )

    private data class AstBlockSlice(
        val start: Int,
        val end: Int,
        val raw: String,
        val estimatedHeightPx: Float,
        val isAtomic: Boolean,
    )

    private val HtmlPageBreakRegex = Regex("""(?m)^\s*<!--\s*page-?break\s*-->\s*$""")
    private val DiagramFenceRegex = Regex(
        """^\s*```+\s*(mermaid|mmd|plantuml|puml|uml|dot|gv|graphviz)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val CodeFenceRegex = Regex("""^\s*(```+|~~~+)""")
    private val HeadingRegex = Regex("""^\s*(#{1,6})\s+""")
    private val MathBlockRegex = Regex("""^\s*\$\$""")
    private val ThematicBreakRegex = Regex("""^\s*([-*_]\s*){3,}$""")

    /** 将长图模式中的手动分页符清理为空行。 */
    fun stripManualPageBreaks(markdown: String): String = markdown
        .replace(TextCardDocument.MANUAL_PAGE_BREAK.toString(), "\n\n")
        .replace(HtmlPageBreakRegex, "\n")

    /** 估算整篇 Markdown 在给定内容宽度下的总高度（px），用于长图画布初始尺寸计算。 */
    fun estimateTotalHeightPx(
        source: TextBlock,
        canvasWidth: Int,
        contentWidth: Int,
    ): Float {
        val cleaned = stripManualPageBreaks(source.content)
        if (cleaned.isBlank()) return 0f
        val blocks = parseTopLevelBlocks(cleaned, 0, source, canvasWidth, contentWidth)
        if (blocks.isEmpty()) {
            return source.copy(content = cleaned)
                .createTextLayout(canvasWidth, contentWidth).height.toFloat()
        }
        val blockSpacing = canvasWidth * BLOCK_SPACING_RATIO
        return blocks.sumOf { it.estimatedHeightPx.toDouble() }.toFloat() +
            blockSpacing * (blocks.size - 1).coerceAtLeast(0)
    }

    /**
     * 按页可用高度对 Markdown 正文进行 AST 块级装箱分页。
     *
     * @param firstPageAvailablePx 首页剩余可用高度（已扣除标题等前置块）
     * @param fullPageAvailablePx 后续整页可用高度
     */
    fun paginate(
        source: TextBlock,
        canvasWidth: Int,
        contentWidth: Int,
        firstPageAvailablePx: Float,
        fullPageAvailablePx: Float,
    ): List<PageChunk> {
        val text = source.content
        if (text.isBlank()) return emptyList()
        val sections = splitByManualPageBreaks(text)
        val blockSpacing = canvasWidth * BLOCK_SPACING_RATIO
        val result = mutableListOf<PageChunk>()
        var isFirstPage = true

        sections.forEach { (secStart, secEnd) ->
            val sectionText = text.substring(secStart, secEnd)
            if (sectionText.isBlank()) {
                return@forEach
            }
            val blocks = parseTopLevelBlocks(sectionText, secStart, source, canvasWidth, contentWidth)
            if (blocks.isEmpty()) {
                val est = estimateFallbackHeight(source, sectionText, canvasWidth, contentWidth)
                result += PageChunk(sectionText.trimEnd(), secStart, secEnd, est)
                isFirstPage = false
                return@forEach
            }

            var pageBlocks = mutableListOf<AstBlockSlice>()
            var usedHeight = 0f
            var currentLimit = if (isFirstPage) firstPageAvailablePx else fullPageAvailablePx

            fun flushPage() {
                if (pageBlocks.isEmpty()) return
                val start = pageBlocks.first().start
                val end = pageBlocks.last().end
                val content = text.substring(start, end).trim()
                if (content.isNotEmpty()) {
                    result += PageChunk(
                        content = content,
                        sourceStart = start,
                        sourceEnd = end,
                        estimatedHeightPx = usedHeight,
                    )
                }
                pageBlocks = mutableListOf()
                usedHeight = 0f
                isFirstPage = false
                currentLimit = fullPageAvailablePx
            }

            for (block in blocks) {
                val addition = if (pageBlocks.isEmpty()) {
                    block.estimatedHeightPx
                } else {
                    blockSpacing + block.estimatedHeightPx
                }

                if (pageBlocks.isNotEmpty() && usedHeight + addition > currentLimit) {
                    // 避免孤立标题停留在页尾：若页尾是标题且该页不止一个块，将标题顺延至下一页与正文同行
                    val willSplitOversized = !block.isAtomic && block.estimatedHeightPx > fullPageAvailablePx
                    val trailingHeading = if (!willSplitOversized &&
                        pageBlocks.size >= 2 &&
                        HeadingRegex.containsMatchIn(pageBlocks.last().raw)
                    ) {
                        pageBlocks.removeAt(pageBlocks.lastIndex)
                    } else null
                    if (trailingHeading != null) {
                        usedHeight = (usedHeight - blockSpacing - trailingHeading.estimatedHeightPx)
                            .coerceAtLeast(0f)
                    }
                    flushPage()
                    if (trailingHeading != null) {
                        pageBlocks += trailingHeading
                        usedHeight = trailingHeading.estimatedHeightPx
                    }
                }

                // 单个非原子纯文段落如果超过整页高度，按句子/换行柔和切分，避免内容裁切
                if (!block.isAtomic && block.estimatedHeightPx > currentLimit) {
                    val splitChunks = splitOversizedParagraph(
                        source = source,
                        block = block,
                        canvasWidth = canvasWidth,
                        contentWidth = contentWidth,
                        firstAvailablePx = currentLimit,
                        fullAvailablePx = fullPageAvailablePx,
                    )
                    splitChunks.forEachIndexed { idx, chunk ->
                        if (idx > 0) {
                            isFirstPage = false
                            currentLimit = fullPageAvailablePx
                        }
                        result += chunk
                    }
                    isFirstPage = false
                    currentLimit = fullPageAvailablePx
                } else {
                    pageBlocks += block
                    usedHeight += if (pageBlocks.size == 1) {
                        block.estimatedHeightPx
                    } else {
                        blockSpacing + block.estimatedHeightPx
                    }
                }
            }
            flushPage()
        }

        return result
    }

    private fun splitByManualPageBreaks(text: String): List<Pair<Int, Int>> {
        val breaks = mutableListOf<IntRange>()
        var idx = text.indexOf(TextCardDocument.MANUAL_PAGE_BREAK)
        while (idx >= 0) {
            breaks += idx..idx
            idx = text.indexOf(TextCardDocument.MANUAL_PAGE_BREAK, idx + 1)
        }
        HtmlPageBreakRegex.findAll(text).forEach { match ->
            breaks += match.range
        }
        if (breaks.isEmpty()) return listOf(0 to text.length)
        breaks.sortBy { it.first }

        val sections = mutableListOf<Pair<Int, Int>>()
        var cursor = 0
        for (range in breaks) {
            if (range.first > cursor) {
                sections += cursor to range.first
            }
            cursor = max(cursor, range.last + 1)
        }
        if (cursor < text.length) {
            sections += cursor to text.length
        }
        return sections
    }

    private fun parseTopLevelBlocks(
        section: String,
        baseOffset: Int,
        styleBlock: TextBlock,
        canvasWidth: Int,
        contentWidth: Int,
    ): List<AstBlockSlice> {
        val document = runCatching {
            MarkdownParserConfig.Default.newParser().parse(section)
        }.getOrNull() ?: return emptyList()

        val lineStarts = computeLineStarts(section)
        return document.children
            .filterNot { it is BlankLine }
            .mapNotNull { node ->
                val range = node.toCharRange(lineStarts, section.length) ?: return@mapNotNull null
                val raw = section.substring(range.first, range.last + 1)
                if (raw.isBlank()) return@mapNotNull null
                val trimmed = raw.trimEnd()
                val isAtomic = isAtomicBlock(trimmed)
                val height = estimateBlockHeightPx(
                    raw = trimmed,
                    styleBlock = styleBlock,
                    canvasWidth = canvasWidth,
                    contentWidth = contentWidth,
                )
                AstBlockSlice(
                    start = baseOffset + range.first,
                    end = baseOffset + range.last + 1,
                    raw = trimmed,
                    estimatedHeightPx = height,
                    isAtomic = isAtomic,
                )
            }
    }

    private fun isAtomicBlock(raw: String): Boolean = when {
        CodeFenceRegex.containsMatchIn(raw) -> true
        MathBlockRegex.containsMatchIn(raw) -> true
        ThematicBreakRegex.matches(raw.trim()) -> true
        HeadingRegex.containsMatchIn(raw) -> true
        isMarkdownTable(raw) -> true
        else -> false
    }

    private fun isMarkdownTable(raw: String): Boolean {
        val lines = raw.lines()
        return lines.size >= 2 &&
            lines[0].contains('|') &&
            lines[1].contains('|') &&
            lines[1].contains('-')
    }

    private fun estimateBlockHeightPx(
        raw: String,
        styleBlock: TextBlock,
        canvasWidth: Int,
        contentWidth: Int,
    ): Float {
        val baseFontPx = canvasWidth * styleBlock.baseSizeRatio * styleBlock.sizeScale
        val baseLinePx = baseFontPx * styleBlock.lineSpacingMultiplier

        // 1. 流程图代码块（Mermaid / PlantUML / DOT）
        if (DiagramFenceRegex.containsMatchIn(raw)) {
            val contentLines = (raw.lines().size - 2).coerceAtLeast(2)
            val ratio = (0.38f + contentLines * 0.04f).coerceIn(0.42f, 0.78f)
            return contentWidth * ratio + canvasWidth * 0.04f
        }

        // 2. 普通代码块
        if (CodeFenceRegex.containsMatchIn(raw)) {
            val codeLines = raw.lines().drop(1).dropLastWhile { it.trim().startsWith("```") || it.trim().startsWith("~~~") }
            val lineCount = codeLines.size.coerceAtLeast(1)
            val codeLinePx = baseLinePx * 0.92f
            val approxCharsPerLine = (contentWidth / (baseFontPx * 0.56f)).toInt().coerceAtLeast(18)
            val wrappedExtra = codeLines.sumOf { line ->
                ((line.length - 1).coerceAtLeast(0) / approxCharsPerLine)
            }
            return (lineCount + wrappedExtra) * codeLinePx + canvasWidth * 0.045f
        }

        // 3. 块级数学公式
        if (MathBlockRegex.containsMatchIn(raw)) {
            val innerLines = raw.lines().count { it.trim() != "$$" }.coerceAtLeast(1)
            return max(baseLinePx * 2.2f, innerLines * baseLinePx * 1.65f) + canvasWidth * 0.03f
        }

        // 4. 分隔线
        if (ThematicBreakRegex.matches(raw.trim())) {
            return baseLinePx * 0.9f
        }

        // 5. 表格
        if (isMarkdownTable(raw)) {
            val rowCount = raw.lines().count { it.contains('|') }.coerceAtLeast(2) - 1
            return (rowCount.coerceAtLeast(1)) * (baseLinePx * 1.45f) + canvasWidth * 0.03f
        }

        // 6. 标题
        val headingMatch = HeadingRegex.find(raw)
        if (headingMatch != null) {
            val level = headingMatch.groupValues[1].length
            val multiplier = when (level) {
                1 -> 1.42f
                2 -> 1.28f
                3 -> 1.16f
                4 -> 1.06f
                else -> 1.0f
            }
            val titleText = raw.substring(headingMatch.range.last + 1)
            val headingBlock = styleBlock.copy(
                content = titleText,
                sizeScale = styleBlock.sizeScale * multiplier,
                isBold = true,
            )
            return headingBlock.createTextLayout(canvasWidth, contentWidth).height.toFloat() * 1.08f
        }

        // 7. 段落 / 引用 / 列表（留 12% 富文本行内样式/公式/缩进余量）
        val indentPenalty = if (raw.trimStart().startsWith(">") ||
            raw.trimStart().startsWith("- ") ||
            raw.trimStart().startsWith("* ") ||
            raw.trimStart().firstOrNull()?.isDigit() == true
        ) {
            (contentWidth * 0.92f).toInt().coerceAtLeast(1)
        } else {
            contentWidth
        }
        val measured = styleBlock.copy(content = raw)
            .createTextLayout(canvasWidth, indentPenalty).height.toFloat()
        val inlineMathBoost = if (raw.contains('$')) 1.16f else 1.08f
        return measured * inlineMathBoost
    }

    private fun estimateFallbackHeight(
        styleBlock: TextBlock,
        text: String,
        canvasWidth: Int,
        contentWidth: Int,
    ): Float = styleBlock.copy(content = text)
        .createTextLayout(canvasWidth, contentWidth).height.toFloat() * 1.1f

    private fun splitOversizedParagraph(
        source: TextBlock,
        block: AstBlockSlice,
        canvasWidth: Int,
        contentWidth: Int,
        firstAvailablePx: Float,
        fullAvailablePx: Float,
    ): List<PageChunk> {
        val text = block.raw
        val chunks = mutableListOf<PageChunk>()
        var cursor = 0
        var limit = firstAvailablePx
        while (cursor < text.length) {
            val remaining = text.substring(cursor)
            val layout = source.copy(content = remaining).createTextLayout(canvasWidth, contentWidth)
            val safeLimit = (limit / 1.12f).coerceAtLeast(1f)
            var fitLines = 0
            while (fitLines < layout.lineCount && layout.getLineBottom(fitLines) <= safeLimit) {
                fitLines++
            }
            val takeLines = fitLines.coerceAtLeast(1)
            val endInRemaining = if (takeLines >= layout.lineCount) {
                remaining.length
            } else {
                val rawEnd = layout.getLineEnd(takeLines - 1).coerceIn(1, remaining.length)
                preferredBreakEnd(remaining, rawEnd)
            }
            val piece = remaining.substring(0, endInRemaining).trimEnd()
            if (piece.isNotEmpty()) {
                val pieceHeight = source.copy(content = piece)
                    .createTextLayout(canvasWidth, contentWidth).height.toFloat() * 1.1f
                chunks += PageChunk(
                    content = piece,
                    sourceStart = block.start + cursor,
                    sourceEnd = block.start + cursor + endInRemaining,
                    estimatedHeightPx = pieceHeight,
                )
            }
            cursor += endInRemaining
            while (cursor < text.length && text[cursor] == '\n') cursor++
            limit = fullAvailablePx
        }
        return chunks
    }

    private fun preferredBreakEnd(text: String, lineEnd: Int): Int {
        if (lineEnd <= 0 || lineEnd >= text.length) return lineEnd
        val searchEnd = lineEnd - 1
        val minimum = (lineEnd * 0.55f).toInt()
        val newline = text.lastIndexOf('\n', startIndex = searchEnd)
            .takeIf { it >= minimum }?.plus(1) ?: 0
        val sentence = text.lastIndexOfAny(
            chars = charArrayOf('。', '！', '？', '!', '?', '；', ';', '.'),
            startIndex = searchEnd,
        ).takeIf { it >= minimum }?.plus(1) ?: 0
        return maxOf(newline, sentence).takeIf { it >= minimum } ?: lineEnd
    }

    private fun computeLineStarts(source: String): IntArray {
        val starts = ArrayList<Int>(source.length / 32 + 1)
        starts.add(0)
        for (index in source.indices) {
            if (source[index] == '\n' && index + 1 <= source.length) {
                starts.add(index + 1)
            }
        }
        return starts.toIntArray()
    }

    private fun Node.toCharRange(lineStarts: IntArray, sourceLength: Int): IntRange? {
        val lines = lineRange ?: return null
        if (lines.startLine !in lineStarts.indices) return null
        val start = lineStarts[lines.startLine]
        val endExclusive = lineStarts.getOrNull(lines.endLine) ?: sourceLength
        return if (endExclusive > start) start until endExclusive else null
    }

    private const val BLOCK_SPACING_RATIO = 0.022f
}
