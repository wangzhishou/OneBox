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

package com.wanbaohe.core.text.batch

import java.util.Locale

enum class LineSortMode {
    ASC,
    DESC,
    NATURAL_ASC,
    LENGTH_ASC,
    REVERSE,
}

enum class TextCaseMode {
    UPPER,
    LOWER,
    TITLE,
    CAMEL,
    SNAKE,
    KEBAB,
}

/**
 * 细粒度批量文本处理引擎（去重/排序/去空行/Trim/行号/命名风格转换）。
 */
object TextBatchProcessor {

    private fun splitLines(input: String): List<String> =
        if (input.isEmpty()) emptyList() else input.replace("\r\n", "\n").replace('\r', '\n').split('\n')

    fun deduplicateLines(
        input: String,
        ignoreCase: Boolean = false,
    ): String {
        val lines = splitLines(input)
        if (lines.isEmpty()) return ""
        val seen = HashSet<String>(lines.size)
        val out = ArrayList<String>(lines.size)
        for (line in lines) {
            val key = if (ignoreCase) line.lowercase(Locale.ROOT) else line
            if (seen.add(key)) out += line
        }
        return out.joinToString("\n")
    }

    fun sortLines(
        input: String,
        mode: LineSortMode,
    ): String {
        val lines = splitLines(input)
        if (lines.isEmpty()) return ""
        val sorted = when (mode) {
            LineSortMode.ASC -> lines.sorted()
            LineSortMode.DESC -> lines.sortedDescending()
            LineSortMode.NATURAL_ASC -> lines.sortedWith(NATURAL_COMPARATOR)
            LineSortMode.LENGTH_ASC -> lines.sortedWith(compareBy<String> { it.length }.thenBy { it })
            LineSortMode.REVERSE -> lines.asReversed()
        }
        return sorted.joinToString("\n")
    }

    fun trimLines(input: String): String =
        splitLines(input).joinToString("\n") { it.trim() }

    /** 将每行内连续的空格或制表符合并为单个空格，保留行结构。 */
    fun collapseSpaces(input: String): String =
        splitLines(input).joinToString("\n") { line ->
            line.replace(MULTI_SPACE_REGEX, " ")
        }

    fun removeBlankLines(input: String): String =
        splitLines(input).filter { it.isNotBlank() }.joinToString("\n")

    fun addLineNumbers(input: String, startAt: Int = 1): String {
        val lines = splitLines(input)
        if (lines.isEmpty()) return ""
        val width = (startAt + lines.size - 1).toString().length
        return lines.mapIndexed { idx, line ->
            "${(startAt + idx).toString().padStart(width, ' ')}. $line"
        }.joinToString("\n")
    }

    /** 按稳定流水线顺序一次性应用多项批量转换。 */
    fun applyPipeline(
        input: String,
        trimLines: Boolean = false,
        collapseSpaces: Boolean = false,
        removeBlankLines: Boolean = false,
        deduplicate: Boolean = false,
        ignoreCaseDedupe: Boolean = false,
        sortMode: LineSortMode? = null,
        caseMode: TextCaseMode? = null,
        addLineNumbers: Boolean = false,
    ): String {
        var current = input
        if (trimLines) current = trimLines(current)
        if (collapseSpaces) current = collapseSpaces(current)
        if (removeBlankLines) current = removeBlankLines(current)
        if (deduplicate) current = deduplicateLines(current, ignoreCase = ignoreCaseDedupe)
        if (sortMode != null) current = sortLines(current, sortMode)
        if (caseMode != null) current = convertCase(current, caseMode)
        if (addLineNumbers) current = addLineNumbers(current)
        return current
    }

    fun convertCase(input: String, mode: TextCaseMode): String = when (mode) {
        TextCaseMode.UPPER -> input.uppercase(Locale.ROOT)
        TextCaseMode.LOWER -> input.lowercase(Locale.ROOT)
        TextCaseMode.TITLE -> splitLines(input).joinToString("\n") { line ->
            line.split(' ').joinToString(" ") { word ->
                word.lowercase(Locale.ROOT).replaceFirstChar { ch -> ch.titlecase(Locale.ROOT) }
            }
        }

        TextCaseMode.CAMEL -> splitLines(input).joinToString("\n") { line ->
            val words = tokenizeIdentifier(line)
            if (words.isEmpty()) "" else buildString {
                append(words.first().lowercase(Locale.ROOT))
                for (i in 1 until words.size) {
                    append(words[i].lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) })
                }
            }
        }

        TextCaseMode.SNAKE -> splitLines(input).joinToString("\n") { line ->
            tokenizeIdentifier(line).joinToString("_") { it.lowercase(Locale.ROOT) }
        }

        TextCaseMode.KEBAB -> splitLines(input).joinToString("\n") { line ->
            tokenizeIdentifier(line).joinToString("-") { it.lowercase(Locale.ROOT) }
        }
    }

    private val MULTI_SPACE_REGEX = Regex("""[ \t]{2,}""")
    private val IDENT_SPLIT = Regex("""([a-z0-9])([A-Z])|([A-Z]+)([A-Z][a-z])""")

    private fun tokenizeIdentifier(line: String): List<String> {
        val spaced = IDENT_SPLIT.replace(line.trim()) { m ->
            if (m.groupValues[1].isNotEmpty()) {
                "${m.groupValues[1]} ${m.groupValues[2]}"
            } else {
                "${m.groupValues[3]} ${m.groupValues[4]}"
            }
        }
        return spaced.split(Regex("""[\s_\-./]+""")).filter { it.isNotEmpty() }
    }

    private val NATURAL_COMPARATOR = Comparator<String> { a, b ->
        var ia = 0
        var ib = 0
        while (ia < a.length && ib < b.length) {
            val ca = a[ia]
            val cb = b[ib]
            if (ca.isDigit() && cb.isDigit()) {
                val startA = ia
                while (ia < a.length && a[ia].isDigit()) ia++
                val startB = ib
                while (ib < b.length && b[ib].isDigit()) ib++
                val numA = a.substring(startA, ia).trimStart('0')
                val numB = b.substring(startB, ib).trimStart('0')
                if (numA.length != numB.length) return@Comparator numA.length - numB.length
                val cmp = numA.compareTo(numB)
                if (cmp != 0) return@Comparator cmp
            } else {
                if (ca != cb) return@Comparator ca.compareTo(cb)
                ia++
                ib++
            }
        }
        a.length - b.length
    }
}
