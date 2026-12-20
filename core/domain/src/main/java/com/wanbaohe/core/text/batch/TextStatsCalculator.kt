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

import java.nio.charset.StandardCharsets

data class TextStats(
    val chars: Int = 0,
    val charsNoSpaces: Int = 0,
    val words: Int = 0,
    val lines: Int = 0,
    val nonEmptyLines: Int = 0,
    val utf8Bytes: Int = 0,
    val cjkChars: Int = 0,
    val estimatedTokens: Int = 0,
)

/**
 * 细粒度文本统计分析器（字符/去空白字符/词数/行数/字节数/CJK/Token 粗估）。
 */
object TextStatsCalculator {

    fun analyze(input: String): TextStats {
        if (input.isEmpty()) return TextStats()

        var charsNoSpaces = 0
        var cjkChars = 0
        var asciiWords = 0
        var inWord = false
        var lines = 1
        var nonEmptyLines = 0
        var currentLineHasNonSpace = false

        for (ch in input) {
            if (ch == '\n') {
                lines++
                if (currentLineHasNonSpace) nonEmptyLines++
                currentLineHasNonSpace = false
                inWord = false
                continue
            }
            if (!ch.isWhitespace()) {
                charsNoSpaces++
                currentLineHasNonSpace = true
            }
            if (isCjk(ch)) {
                cjkChars++
                inWord = false
            } else if (ch.isLetterOrDigit() || ch == '_' || ch == '\'') {
                if (!inWord) {
                    asciiWords++
                    inWord = true
                }
            } else {
                inWord = false
            }
        }
        if (currentLineHasNonSpace) nonEmptyLines++

        val words = asciiWords + cjkChars
        val utf8Bytes = input.toByteArray(StandardCharsets.UTF_8).size
        val nonCjkChars = (input.length - cjkChars).coerceAtLeast(0)
        // 经验估算：CJK 约 1.5 字/token，英文/代码约 4 字符/token
        val estimatedTokens = ((cjkChars * 2 + 2) / 3) + ((nonCjkChars + 3) / 4)

        return TextStats(
            chars = input.length,
            charsNoSpaces = charsNoSpaces,
            words = words,
            lines = lines,
            nonEmptyLines = nonEmptyLines,
            utf8Bytes = utf8Bytes,
            cjkChars = cjkChars,
            estimatedTokens = estimatedTokens,
        )
    }

    private fun isCjk(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x4E00..0x9FFF) ||
            (code in 0x3400..0x4DBF) ||
            (code in 0x3040..0x30FF) ||
            (code in 0xAC00..0xD7AF)
    }
}
