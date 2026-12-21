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

package com.wanbaohe.textstudio.ui

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.wanbaohe.core.text.regex.RegexMatchItem
import java.text.NumberFormat
import java.util.Locale

private const val MAX_SYNTAX_HIGHLIGHT_CHARS = 16_000

internal data class StudioSyntaxPalette(
    val keyColor: Color,
    val stringColor: Color,
    val numberColor: Color,
    val punctuationColor: Color,
    val jwtHeaderColor: Color,
    val jwtPayloadColor: Color,
    val jwtSignatureColor: Color,
)

internal fun formatGroupedNumber(value: Int): String =
    NumberFormat.getIntegerInstance(Locale.US).format(value)

internal fun countLines(text: CharSequence): Int {
    if (text.isEmpty()) return 0
    var count = 1
    for (i in 0 until text.length) {
        if (text[i] == '\n') count++
    }
    return count
}

/** 构造带语法着色的 JSON AnnotatedString（用于只读结果卡片，超长文本自动降级为纯文本）。 */
internal fun highlightJsonAnnotated(
    text: String,
    palette: StudioSyntaxPalette,
): AnnotatedString = buildAnnotatedString {
    append(text)
    if (text.length > MAX_SYNTAX_HIGHLIGHT_CHARS) return@buildAnnotatedString
    scanJsonSpans(text, palette) { start, end, style ->
        addStyle(style, start, end)
    }
}

/** 输入框实时 JSON/YAML 语法着色 OutputTransformation（零文本修改、超长自动跳过）。 */
internal fun createFormatSyntaxTransformation(
    isJson: Boolean,
    palette: StudioSyntaxPalette,
): OutputTransformation = OutputTransformation {
    if (length == 0 || length > MAX_SYNTAX_HIGHLIGHT_CHARS) return@OutputTransformation
    val text = asCharSequence()
    if (isJson) {
        scanJsonSpans(text, palette) { start, end, style ->
            addStyleSafe(style, start, end)
        }
    } else {
        scanYamlSpans(text, palette) { start, end, style ->
            addStyleSafe(style, start, end)
        }
    }
}

/** JWT 三段式（header.payload.signature）原位着色 OutputTransformation。 */
internal fun createJwtSyntaxTransformation(
    palette: StudioSyntaxPalette,
): OutputTransformation = OutputTransformation {
    if (length == 0 || length > MAX_SYNTAX_HIGHLIGHT_CHARS) return@OutputTransformation
    val text = asCharSequence()
    val firstDot = text.indexOf('.')
    if (firstDot < 0) return@OutputTransformation
    val secondDot = text.indexOf('.', startIndex = firstDot + 1)

    addStyleSafe(SpanStyle(color = palette.jwtHeaderColor), 0, firstDot)
    addStyleSafe(SpanStyle(color = palette.punctuationColor), firstDot, firstDot + 1)

    if (secondDot < 0) {
        addStyleSafe(SpanStyle(color = palette.jwtPayloadColor), firstDot + 1, length)
    } else {
        addStyleSafe(SpanStyle(color = palette.jwtPayloadColor), firstDot + 1, secondDot)
        addStyleSafe(SpanStyle(color = palette.punctuationColor), secondDot, secondDot + 1)
        addStyleSafe(SpanStyle(color = palette.jwtSignatureColor), secondDot + 1, length)
    }
}

/** 正则测试文本原位匹配高亮 OutputTransformation。 */
internal fun createRegexHighlightTransformation(
    matches: List<RegexMatchItem>,
    highlightBg: Color,
    highlightFg: Color,
): OutputTransformation = OutputTransformation {
    if (matches.isEmpty() || length == 0) return@OutputTransformation
    val style = SpanStyle(
        background = highlightBg,
        color = highlightFg,
        fontWeight = FontWeight.Medium,
    )
    for (m in matches) {
        if (m.start < m.end && m.start >= 0 && m.end <= length) {
            addStyleSafe(style, m.start, m.end)
        }
    }
}

private fun TextFieldBuffer.addStyleSafe(style: SpanStyle, start: Int, end: Int) {
    if (start in 0 until end && end <= length) {
        addStyle(style, start, end)
    }
}

private inline fun scanJsonSpans(
    text: CharSequence,
    palette: StudioSyntaxPalette,
    onSpan: (start: Int, end: Int, style: SpanStyle) -> Unit,
) {
    val keyStyle = SpanStyle(color = palette.keyColor)
    val stringStyle = SpanStyle(color = palette.stringColor)
    val numberStyle = SpanStyle(color = palette.numberColor)
    val punctStyle = SpanStyle(color = palette.punctuationColor)

    val n = text.length
    var i = 0
    while (i < n) {
        when (val ch = text[i]) {
            '"' -> {
                val start = i
                i++
                var escaped = false
                while (i < n) {
                    val c = text[i]
                    if (escaped) {
                        escaped = false
                    } else if (c == '\\') {
                        escaped = true
                    } else if (c == '"') {
                        i++
                        break
                    }
                    i++
                }
                val end = i
                var look = end
                while (look < n && text[look].isWhitespace()) look++
                val isKey = look < n && text[look] == ':'
                onSpan(start, end, if (isKey) keyStyle else stringStyle)
            }

            '{', '}', '[', ']', ':', ',' -> {
                onSpan(i, i + 1, punctStyle)
                i++
            }

            '-', in '0'..'9' -> {
                val start = i
                i++
                while (i < n && (text[i].isDigit() || text[i] in ".eE+-")) i++
                onSpan(start, i, numberStyle)
            }

            't', 'f', 'n' -> {
                val kw = when {
                    text.startsWithAt("true", i) -> 4
                    text.startsWithAt("false", i) -> 5
                    text.startsWithAt("null", i) -> 4
                    else -> 0
                }
                if (kw > 0 && (i + kw == n || !text[i + kw].isLetterOrDigit())) {
                    onSpan(i, i + kw, numberStyle)
                    i += kw
                } else {
                    i++
                }
            }

            else -> i++
        }
    }
}

private inline fun scanYamlSpans(
    text: CharSequence,
    palette: StudioSyntaxPalette,
    onSpan: (start: Int, end: Int, style: SpanStyle) -> Unit,
) {
    val keyStyle = SpanStyle(color = palette.keyColor)
    val commentStyle = SpanStyle(color = palette.punctuationColor)

    val n = text.length
    var lineStart = 0
    while (lineStart < n) {
        var lineEnd = lineStart
        while (lineEnd < n && text[lineEnd] != '\n') lineEnd++

        var p = lineStart
        while (p < lineEnd && text[p] == ' ') p++
        if (p < lineEnd && text[p] == '#') {
            onSpan(p, lineEnd, commentStyle)
        } else {
            if (p + 1 < lineEnd && text[p] == '-' && text[p + 1] == ' ') {
                onSpan(p, p + 1, commentStyle)
                p += 2
                while (p < lineEnd && text[p] == ' ') p++
            }
            var colon = p
            while (colon < lineEnd && text[colon] != ':' && text[colon] != '#') colon++
            if (colon in (p + 1) until lineEnd && text[colon] == ':') {
                onSpan(p, colon, keyStyle)
                onSpan(colon, colon + 1, commentStyle)
            }
        }
        lineStart = lineEnd + 1
    }
}

private fun CharSequence.startsWithAt(prefix: String, offset: Int): Boolean {
    if (offset + prefix.length > length) return false
    for (k in prefix.indices) {
        if (this[offset + k] != prefix[k]) return false
    }
    return true
}
