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

package com.wanbaohe.core.text.diff

import java.util.Locale
import kotlin.math.roundToInt

enum class DiffLineKind {
    UNCHANGED,
    ADDED,
    REMOVED,
}

data class DiffInlineSpan(
    val text: String,
    val emphasized: Boolean,
)

data class DiffLine(
    val kind: DiffLineKind,
    val oldLineNumber: Int?,
    val newLineNumber: Int?,
    val text: String,
    val spans: List<DiffInlineSpan> = listOf(DiffInlineSpan(text, false)),
)

data class DiffOptions(
    val ignoreCase: Boolean = false,
    val ignoreWhitespace: Boolean = false,
)

data class TextDiffResult(
    val lines: List<DiffLine>,
    val addedCount: Int,
    val removedCount: Int,
    val unchangedCount: Int,
    val oldHasTrailingNewline: Boolean = true,
    val newHasTrailingNewline: Boolean = true,
    val oldLineCount: Int = 0,
    val newLineCount: Int = 0,
    val usedFallback: Boolean = false,
) {
    /** 文本相似度百分比（0..100），综合未变更行与行内公共片段计算。 */
    val similarityPercent: Int by lazy(LazyThreadSafetyMode.NONE) {
        if (addedCount == 0 && removedCount == 0) return@lazy 100
        if (oldLineCount == 0 || newLineCount == 0) return@lazy 0
        var sameChars = 0.0
        var oldChars = 0.0
        var newChars = 0.0
        for (line in lines) {
            val weight = line.text.length + 1
            when (line.kind) {
                DiffLineKind.UNCHANGED -> {
                    sameChars += weight
                    oldChars += weight
                    newChars += weight
                }

                DiffLineKind.REMOVED -> {
                    oldChars += weight
                    // 行内未强调部分代表与配对新增行共享的公共子串（两侧各计 0.5）
                    if (line.spans.size > 1) {
                        for (span in line.spans) {
                            if (!span.emphasized) sameChars += span.text.length * 0.5
                        }
                    }
                }

                DiffLineKind.ADDED -> {
                    newChars += weight
                    if (line.spans.size > 1) {
                        for (span in line.spans) {
                            if (!span.emphasized) sameChars += span.text.length * 0.5
                        }
                    }
                }
            }
        }
        val denom = oldChars + newChars
        if (denom <= 0.0) 100 else ((2.0 * sameChars / denom) * 100.0).roundToInt().coerceIn(0, 99)
    }
}

/**
 * 纯 Kotlin Myers 行级 + 行内字符级文本 Diff 引擎（零第三方依赖）。
 *
 * 当两侧总行数超过 [MAX_COMBINED_MYERS_LINES] 或最短编辑距离 D 超过 [MAX_MYERS_EDIT_DISTANCE] 时，
 * 自动退化为头尾公共前后缀剥离策略，避免移动端内存峰值过高。
 */
object TextDiffEngine {

    private const val MAX_COMBINED_MYERS_LINES = 3_000
    private const val MAX_MYERS_EDIT_DISTANCE = 1_000
    private const val MAX_INLINE_CHARS = 400
    private const val MAX_INLINE_MYERS_D = 120

    fun diff(
        oldText: String,
        newText: String,
        options: DiffOptions = DiffOptions(),
    ): TextDiffResult {
        val (oldLines, oldTrailingNl) = splitLines(oldText)
        val (newLines, newTrailingNl) = splitLines(newText)
        val oldNorm = oldLines.map { normalize(it, options) }
        val newNorm = newLines.map { normalize(it, options) }

        var usedFallback = false
        val rawOps = if (oldLines.size + newLines.size <= MAX_COMBINED_MYERS_LINES) {
            computeMyers(oldNorm, newNorm, maxD = MAX_MYERS_EDIT_DISTANCE) ?: run {
                usedFallback = true
                computeFallback(oldNorm, newNorm)
            }
        } else {
            usedFallback = true
            computeFallback(oldNorm, newNorm)
        }

        var oldNo = 1
        var newNo = 1
        var added = 0
        var removed = 0
        var unchanged = 0
        val built = ArrayList<DiffLine>(rawOps.size)
        for (op in rawOps) {
            when (op) {
                Op.EQUAL -> {
                    built += DiffLine(DiffLineKind.UNCHANGED, oldNo, newNo, newLines[newNo - 1])
                    oldNo++
                    newNo++
                    unchanged++
                }

                Op.DELETE -> {
                    built += DiffLine(DiffLineKind.REMOVED, oldNo, null, oldLines[oldNo - 1])
                    oldNo++
                    removed++
                }

                Op.INSERT -> {
                    built += DiffLine(DiffLineKind.ADDED, null, newNo, newLines[newNo - 1])
                    newNo++
                    added++
                }
            }
        }

        enrichInlineHighlights(built)

        return TextDiffResult(
            lines = built,
            addedCount = added,
            removedCount = removed,
            unchangedCount = unchanged,
            oldHasTrailingNewline = oldTrailingNl,
            newHasTrailingNewline = newTrailingNl,
            oldLineCount = oldLines.size,
            newLineCount = newLines.size,
            usedFallback = usedFallback,
        )
    }

    /**
     * 生成标准 Unified Diff 补丁（含 `@@ -a,b +c,d @@` hunk 头与 `\ No newline at end of file`），
     * 可直接供 `git apply` / `patch` 应用。
     */
    fun toUnifiedPatch(
        result: TextDiffResult,
        oldLabel: String = "a/original",
        newLabel: String = "b/modified",
        contextLines: Int = 3,
    ): String {
        val lines = result.lines
        val trailingNlDiffers = result.oldLineCount > 0 &&
            result.newLineCount > 0 &&
            result.oldHasTrailingNewline != result.newHasTrailingNewline

        val changeIndices = mutableListOf<Int>()
        for (i in lines.indices) {
            if (lines[i].kind != DiffLineKind.UNCHANGED) {
                changeIndices += i
            }
        }
        if (changeIndices.isEmpty() && !trailingNlDiffers) {
            return ""
        }
        if (changeIndices.isEmpty() && trailingNlDiffers && lines.isNotEmpty()) {
            changeIndices += lines.lastIndex
        }

        val ctx = contextLines.coerceAtLeast(0)
        val hunkRanges = mutableListOf<IntRange>()
        var rangeStart = (changeIndices.first() - ctx).coerceAtLeast(0)
        var rangeEnd = (changeIndices.first() + ctx).coerceAtMost(lines.lastIndex)
        for (k in 1 until changeIndices.size) {
            val nextStart = (changeIndices[k] - ctx).coerceAtLeast(0)
            val nextEnd = (changeIndices[k] + ctx).coerceAtMost(lines.lastIndex)
            if (nextStart <= rangeEnd + 1) {
                rangeEnd = maxOf(rangeEnd, nextEnd)
            } else {
                hunkRanges += rangeStart..rangeEnd
                rangeStart = nextStart
                rangeEnd = nextEnd
            }
        }
        hunkRanges += rangeStart..rangeEnd

        return buildString {
            append("--- ").appendLine(oldLabel)
            append("+++ ").appendLine(newLabel)
            for (range in hunkRanges) {
                val slice = lines.subList(range.first, range.last + 1)
                val oldCount = slice.count { it.kind != DiffLineKind.ADDED }
                val newCount = slice.count { it.kind != DiffLineKind.REMOVED }

                val oldStart = computeHunkStart(
                    lines = lines,
                    rangeFirst = range.first,
                    slice = slice,
                    count = oldCount,
                    lineNum = { it.oldLineNumber },
                )
                val newStart = computeHunkStart(
                    lines = lines,
                    rangeFirst = range.first,
                    slice = slice,
                    count = newCount,
                    lineNum = { it.newLineNumber },
                )

                append("@@ -").append(oldStart).append(',').append(oldCount)
                append(" +").append(newStart).append(',').append(newCount).appendLine(" @@")

                for (line in slice) {
                    val isLastOld = line.oldLineNumber == result.oldLineCount && result.oldLineCount > 0
                    val isLastNew = line.newLineNumber == result.newLineCount && result.newLineCount > 0

                    if (line.kind == DiffLineKind.UNCHANGED && isLastOld && isLastNew && trailingNlDiffers) {
                        // 仅末尾换行不同的最后一行拆成 -/+ 以符合 patch 规范
                        append('-').appendLine(line.text)
                        if (!result.oldHasTrailingNewline) appendLine("\\ No newline at end of file")
                        append('+').appendLine(line.text)
                        if (!result.newHasTrailingNewline) appendLine("\\ No newline at end of file")
                        continue
                    }

                    val prefix = when (line.kind) {
                        DiffLineKind.UNCHANGED -> " "
                        DiffLineKind.ADDED -> "+"
                        DiffLineKind.REMOVED -> "-"
                    }
                    append(prefix).appendLine(line.text)

                    if (line.kind == DiffLineKind.REMOVED && isLastOld && !result.oldHasTrailingNewline) {
                        appendLine("\\ No newline at end of file")
                    } else if (line.kind == DiffLineKind.ADDED && isLastNew && !result.newHasTrailingNewline) {
                        appendLine("\\ No newline at end of file")
                    } else if (line.kind == DiffLineKind.UNCHANGED &&
                        isLastOld && !result.oldHasTrailingNewline && !result.newHasTrailingNewline
                    ) {
                        appendLine("\\ No newline at end of file")
                    }
                }
            }
        }
    }

    private fun computeHunkStart(
        lines: List<DiffLine>,
        rangeFirst: Int,
        slice: List<DiffLine>,
        count: Int,
        lineNum: (DiffLine) -> Int?,
    ): Int {
        val firstInSlice = slice.firstNotNullOfOrNull(lineNum)
        if (firstInSlice != null) return firstInSlice
        // 纯新增或纯删除 hunk（该侧 count == 0）：取该位置之前最近的行号（无则为 0）
        if (count == 0) {
            for (i in (rangeFirst - 1) downTo 0) {
                lineNum(lines[i])?.let { return it }
            }
            return 0
        }
        return 1
    }

    private enum class Op { EQUAL, DELETE, INSERT }

    /**
     * 按行拆分文本并保留末尾换行元信息：
     * `"a\n"` -> `["a"]` + `hasTrailingNewline = true`，不会凭空多出一条空行。
     */
    private fun splitLines(text: String): Pair<List<String>, Boolean> {
        if (text.isEmpty()) return emptyList<String>() to true
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        val hasTrailingNewline = normalized.endsWith('\n')
        val body = if (hasTrailingNewline) normalized.dropLast(1) else normalized
        return body.split('\n') to hasTrailingNewline
    }

    private fun normalize(line: String, options: DiffOptions): String {
        var out = line
        if (options.ignoreWhitespace) out = out.trim().replace(Regex("""\s+"""), " ")
        if (options.ignoreCase) out = out.lowercase(Locale.ROOT)
        return out
    }

    /**
     * 标准 Myers O((N+M)D) 最短编辑脚本算法（带编辑距离上限 [maxD]，超出时返回 null 交由退化路径处理）。
     * `v` 数组大小收紧至 `2 * effectiveMaxD + 1`，显著降低峰值临时内存。
     */
    private fun <T> computeMyers(a: List<T>, b: List<T>, maxD: Int): List<Op>? {
        val n = a.size
        val m = b.size
        if (n == 0) return List(m) { Op.INSERT }
        if (m == 0) return List(n) { Op.DELETE }

        val effectiveMaxD = minOf(n + m, maxD)
        val offset = effectiveMaxD
        var v = IntArray(2 * effectiveMaxD + 1)
        val trace = ArrayList<IntArray>()
        var found = false

        outer@ for (d in 0..effectiveMaxD) {
            trace += v.copyOf()
            val nextV = v.copyOf()
            var k = -d
            while (k <= d) {
                val idx = k + offset
                var x = if (k == -d || (k != d && v[idx - 1] < v[idx + 1])) {
                    v[idx + 1]
                } else {
                    v[idx - 1] + 1
                }
                var y = x - k
                while (x < n && y < m && a[x] == b[y]) {
                    x++
                    y++
                }
                nextV[idx] = x
                if (x >= n && y >= m) {
                    found = true
                    break@outer
                }
                k += 2
            }
            v = nextV
        }

        if (!found) return null

        val ops = ArrayList<Op>(n + m)
        var x = n
        var y = m
        for (d in trace.lastIndex downTo 1) {
            val prevV = trace[d]
            val k = x - y
            val prevK = if (k == -d || (k != d && prevV[k - 1 + offset] < prevV[k + 1 + offset])) {
                k + 1
            } else {
                k - 1
            }
            val prevX = prevV[prevK + offset]
            val prevY = prevX - prevK
            while (x > prevX && y > prevY) {
                ops += Op.EQUAL
                x--
                y--
            }
            if (x == prevX) {
                ops += Op.INSERT
                y--
            } else {
                ops += Op.DELETE
                x--
            }
        }
        while (x > 0 && y > 0) {
            ops += Op.EQUAL
            x--
            y--
        }
        ops.reverse()
        return ops
    }

    /** 超大文件或高差异度安全退化策略：头尾公共前后缀剥离后整块输出，避免 OOM/卡顿。 */
    private fun computeFallback(a: List<String>, b: List<String>): List<Op> {
        var prefix = 0
        val minSize = minOf(a.size, b.size)
        while (prefix < minSize && a[prefix] == b[prefix]) prefix++
        var suffix = 0
        while (suffix < minSize - prefix && a[a.lastIndex - suffix] == b[b.lastIndex - suffix]) suffix++
        val ops = ArrayList<Op>(a.size + b.size)
        repeat(prefix) { ops += Op.EQUAL }
        repeat(a.size - prefix - suffix) { ops += Op.DELETE }
        repeat(b.size - prefix - suffix) { ops += Op.INSERT }
        repeat(suffix) { ops += Op.EQUAL }
        return ops
    }

    /** 对相邻的 REMOVED + ADDED 块逐对计算字符级行内差异区间。 */
    private fun enrichInlineHighlights(lines: MutableList<DiffLine>) {
        var i = 0
        while (i < lines.size) {
            if (lines[i].kind != DiffLineKind.REMOVED) {
                i++
                continue
            }
            val delStart = i
            while (i < lines.size && lines[i].kind == DiffLineKind.REMOVED) i++
            val addStart = i
            while (i < lines.size && lines[i].kind == DiffLineKind.ADDED) i++
            val pairCount = minOf(addStart - delStart, i - addStart)
            for (p in 0 until pairCount) {
                val delLine = lines[delStart + p]
                val addLine = lines[addStart + p]
                if (delLine.text.length <= MAX_INLINE_CHARS && addLine.text.length <= MAX_INLINE_CHARS) {
                    val (delSpans, addSpans) = computeInlineSpans(delLine.text, addLine.text)
                    lines[delStart + p] = delLine.copy(spans = delSpans)
                    lines[addStart + p] = addLine.copy(spans = addSpans)
                }
            }
        }
    }

    /**
     * 先剥离公共前后缀缩窄区间，再对中段运行字符级 Myers Diff，
     * 精确高亮同一行内的多处独立改动；差异过大时平滑回退到中段整块高亮。
     */
    private fun computeInlineSpans(
        oldStr: String,
        newStr: String,
    ): Pair<List<DiffInlineSpan>, List<DiffInlineSpan>> {
        var prefix = 0
        val minLen = minOf(oldStr.length, newStr.length)
        while (prefix < minLen && oldStr[prefix] == newStr[prefix]) prefix++
        var suffix = 0
        while (suffix < minLen - prefix &&
            oldStr[oldStr.lastIndex - suffix] == newStr[newStr.lastIndex - suffix]
        ) {
            suffix++
        }

        val oldMid = oldStr.substring(prefix, oldStr.length - suffix)
        val newMid = newStr.substring(prefix, newStr.length - suffix)

        val charOps = if (oldMid.isNotEmpty() && newMid.isNotEmpty()) {
            computeMyers(oldMid.toList(), newMid.toList(), maxD = MAX_INLINE_MYERS_D)
        } else {
            null
        }

        if (charOps == null) {
            return buildSimpleSpans(oldStr, prefix, oldStr.length - suffix) to
                buildSimpleSpans(newStr, prefix, newStr.length - suffix)
        }

        val delSpans = mutableListOf<DiffInlineSpan>()
        val addSpans = mutableListOf<DiffInlineSpan>()
        if (prefix > 0) {
            val pre = oldStr.substring(0, prefix)
            delSpans += DiffInlineSpan(pre, false)
            addSpans += DiffInlineSpan(pre, false)
        }

        var oi = 0
        var ni = 0
        for (op in charOps) {
            when (op) {
                Op.EQUAL -> {
                    appendSpanChar(delSpans, oldMid[oi], emphasized = false)
                    appendSpanChar(addSpans, newMid[ni], emphasized = false)
                    oi++
                    ni++
                }

                Op.DELETE -> {
                    appendSpanChar(delSpans, oldMid[oi], emphasized = true)
                    oi++
                }

                Op.INSERT -> {
                    appendSpanChar(addSpans, newMid[ni], emphasized = true)
                    ni++
                }
            }
        }

        if (suffix > 0) {
            val suf = oldStr.substring(oldStr.length - suffix)
            appendSpanText(delSpans, suf, emphasized = false)
            appendSpanText(addSpans, suf, emphasized = false)
        }

        if (delSpans.isEmpty()) delSpans += DiffInlineSpan("", false)
        if (addSpans.isEmpty()) addSpans += DiffInlineSpan("", false)
        return delSpans to addSpans
    }

    private fun appendSpanChar(target: MutableList<DiffInlineSpan>, ch: Char, emphasized: Boolean) {
        val last = target.lastOrNull()
        if (last != null && last.emphasized == emphasized) {
            target[target.lastIndex] = last.copy(text = last.text + ch)
        } else {
            target += DiffInlineSpan(ch.toString(), emphasized)
        }
    }

    private fun appendSpanText(target: MutableList<DiffInlineSpan>, text: String, emphasized: Boolean) {
        if (text.isEmpty()) return
        val last = target.lastOrNull()
        if (last != null && last.emphasized == emphasized) {
            target[target.lastIndex] = last.copy(text = last.text + text)
        } else {
            target += DiffInlineSpan(text, emphasized)
        }
    }

    private fun buildSimpleSpans(str: String, midStart: Int, midEnd: Int): List<DiffInlineSpan> = buildList {
        if (midStart > 0) add(DiffInlineSpan(str.substring(0, midStart), false))
        if (midEnd > midStart) add(DiffInlineSpan(str.substring(midStart, midEnd), true))
        if (midEnd < str.length) add(DiffInlineSpan(str.substring(midEnd), false))
        if (isEmpty()) add(DiffInlineSpan("", false))
    }
}
