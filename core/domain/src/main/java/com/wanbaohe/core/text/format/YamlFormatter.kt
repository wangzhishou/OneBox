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

package com.wanbaohe.core.text.format

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 轻量零依赖 YAML 格式化与 YAML → JSON 转换引擎。
 *
 * 覆盖常见配置文件（映射、列表、嵌套结构、引号/标量、注释、`|`/`>` 多行块与内联 `[]`/`{}`）；
 * 遇到锚点/别名（`&`/`*`）等高级 YAML 特性或非法混排时返回带行号的明确错误提示。
 */
object YamlFormatter {

    private data class RawLine(
        val lineNumber: Int,
        val raw: String,
    )

    private data class YamlLine(
        val lineNumber: Int,
        val indent: Int,
        val content: String,
    )

    fun format(
        input: String,
        indentSpaces: Int = 2,
    ): TextFormatResult {
        val elementResult = parseToJsonElement(input)
        return when (elementResult) {
            is ParseResult.Failure -> elementResult.error
            is ParseResult.Ok -> {
                val jsonText = kotlinx.serialization.json.Json.encodeToString(
                    JsonElement.serializer(),
                    elementResult.element,
                )
                JsonFormatter.toYaml(jsonText, indentSpaces = indentSpaces)
            }
        }
    }

    fun toJson(
        input: String,
        indent: IndentStyle = IndentStyle.TWO_SPACES,
        sortKeys: Boolean = false,
    ): TextFormatResult {
        val elementResult = parseToJsonElement(input)
        return when (elementResult) {
            is ParseResult.Failure -> elementResult.error
            is ParseResult.Ok -> {
                val rawJson = kotlinx.serialization.json.Json.encodeToString(
                    JsonElement.serializer(),
                    elementResult.element,
                )
                JsonFormatter.format(rawJson, indent = indent, sortKeys = sortKeys)
            }
        }
    }

    private sealed interface ParseResult {
        data class Ok(val element: JsonElement) : ParseResult
        data class Failure(val error: TextFormatResult.Error) : ParseResult
    }

    private fun parseToJsonElement(input: String): ParseResult {
        val normalized = input.replace("\r\n", "\n").replace('\r', '\n')
        val rawLines = normalized.split('\n').mapIndexed { idx, line ->
            RawLine(lineNumber = idx + 1, raw = line)
        }
        return try {
            val cursor = Cursor(rawLines)
            val first = cursor.peekYaml()
                ?: return ParseResult.Failure(TextFormatResult.Error("Empty YAML input", line = 1, column = 1))
            val element = parseNode(cursor)
            val trailing = cursor.peekYaml()
            if (trailing != null) {
                throw YamlSyntaxException(
                    "Unexpected content after root node (indent ${trailing.indent}, root indent ${first.indent})",
                    line = trailing.lineNumber,
                    column = trailing.indent + 1,
                )
            }
            ParseResult.Ok(element)
        } catch (e: YamlSyntaxException) {
            ParseResult.Failure(
                TextFormatResult.Error(e.message ?: "Invalid YAML syntax", line = e.line, column = e.column)
            )
        }
    }

    private class Cursor(val rawLines: List<RawLine>) {
        var index: Int = 0

        /** 跳过空行、纯注释行与文档分隔符，返回下一条有效逻辑行（不消耗）。 */
        fun peekYaml(): YamlLine? {
            var probe = index
            while (probe < rawLines.size) {
                val item = rawLines[probe]
                val leading = item.raw.takeWhile { it == ' ' || it == '\t' }
                val stripped = stripInlineComment(item.raw).trimEnd()
                if (stripped.isBlank()) {
                    probe++
                    continue
                }
                val trimmedStart = stripped.trimStart()
                if (trimmedStart == "---" || trimmedStart == "...") {
                    probe++
                    continue
                }
                if (leading.contains('\t')) {
                    throw YamlSyntaxException("YAML does not allow tabs for indentation", item.lineNumber, 1)
                }
                val indent = stripped.length - trimmedStart.length
                if (isAnchorOrAliasToken(trimmedStart)) {
                    throw YamlSyntaxException(
                        "YAML anchors/aliases are not supported in lightweight mode",
                        item.lineNumber,
                        indent + 1,
                    )
                }
                return YamlLine(lineNumber = item.lineNumber, indent = indent, content = trimmedStart)
            }
            return null
        }

        /** 消耗并返回下一条有效逻辑行。 */
        fun nextYaml(): YamlLine {
            while (index < rawLines.size) {
                val item = rawLines[index++]
                val leading = item.raw.takeWhile { it == ' ' || it == '\t' }
                val stripped = stripInlineComment(item.raw).trimEnd()
                if (stripped.isBlank()) continue
                val trimmedStart = stripped.trimStart()
                if (trimmedStart == "---" || trimmedStart == "...") continue
                if (leading.contains('\t')) {
                    throw YamlSyntaxException("YAML does not allow tabs for indentation", item.lineNumber, 1)
                }
                val indent = stripped.length - trimmedStart.length
                if (isAnchorOrAliasToken(trimmedStart)) {
                    throw YamlSyntaxException(
                        "YAML anchors/aliases are not supported in lightweight mode",
                        item.lineNumber,
                        indent + 1,
                    )
                }
                return YamlLine(lineNumber = item.lineNumber, indent = indent, content = trimmedStart)
            }
            throw YamlSyntaxException("Unexpected end of YAML input", rawLines.size.coerceAtLeast(1), 1)
        }

        fun hasRawNext(): Boolean = index < rawLines.size
        fun peekRaw(): RawLine = rawLines[index]
        fun nextRaw(): RawLine = rawLines[index++]
    }

    private class YamlSyntaxException(
        message: String,
        val line: Int,
        val column: Int = 1,
    ) : IllegalArgumentException(message)

    private fun parseNode(cursor: Cursor): JsonElement {
        val first = cursor.peekYaml()
            ?: throw YamlSyntaxException("Unexpected end of YAML input", 1, 1)
        return when {
            first.content == "-" || first.content.startsWith("- ") -> parseSequence(cursor, first.indent)
            findKeyValueSeparator(first.content) >= 0 -> parseMapping(cursor, first.indent)
            else -> {
                cursor.nextYaml()
                parseScalar(first.content, first.lineNumber, first.indent + 1)
            }
        }
    }

    private fun parseSequence(cursor: Cursor, baseIndent: Int): JsonArray {
        val items = mutableListOf<JsonElement>()
        while (true) {
            val line = cursor.peekYaml() ?: break
            if (line.indent < baseIndent) break
            if (line.indent > baseIndent) {
                throw YamlSyntaxException("Unexpected indentation in sequence", line.lineNumber, line.indent + 1)
            }
            if (line.content != "-" && !line.content.startsWith("- ")) break
            cursor.nextYaml()
            val rest = if (line.content == "-") "" else line.content.substring(2).trimStart()
            val item = when {
                rest.isEmpty() -> {
                    val next = cursor.peekYaml()
                    if (next != null && next.indent > baseIndent) {
                        parseNode(cursor)
                    } else {
                        JsonNull
                    }
                }

                isBlockScalarHeader(rest) -> {
                    parseBlockScalar(cursor, baseIndent, rest)
                }

                findKeyValueSeparator(rest) >= 0 -> {
                    parseInlineMappingItem(cursor, line.lineNumber, baseIndent + 2, rest)
                }

                else -> parseScalar(rest, line.lineNumber, baseIndent + 3)
            }
            items += item
        }
        return JsonArray(items)
    }

    private fun parseInlineMappingItem(
        cursor: Cursor,
        lineNumber: Int,
        itemIndent: Int,
        firstEntry: String,
    ): JsonObject {
        val map = linkedMapOf<String, JsonElement>()
        val sep = findKeyValueSeparator(firstEntry)
        val key = unquoteKey(firstEntry.substring(0, sep).trim())
        val afterColon = firstEntry.substring(sep + 1)
        val valuePart = afterColon.trimStart()
        val valueCol = itemIndent + sep + 2 + (afterColon.length - valuePart.length)
        map[key] = resolveMappingValue(cursor, lineNumber, itemIndent, valuePart, valueCol)
        while (true) {
            val next = cursor.peekYaml() ?: break
            if (next.indent < itemIndent) break
            if (next.indent > itemIndent) {
                throw YamlSyntaxException("Unexpected indentation in mapping item", next.lineNumber, next.indent + 1)
            }
            if (next.content == "-" || next.content.startsWith("- ")) break
            val nextSep = findKeyValueSeparator(next.content)
            if (nextSep < 0) {
                throw YamlSyntaxException("Expected key: value pair", next.lineNumber, next.indent + 1)
            }
            cursor.nextYaml()
            val k = unquoteKey(next.content.substring(0, nextSep).trim())
            val nextAfterColon = next.content.substring(nextSep + 1)
            val v = nextAfterColon.trimStart()
            val vCol = next.indent + nextSep + 2 + (nextAfterColon.length - v.length)
            map[k] = resolveMappingValue(cursor, next.lineNumber, itemIndent, v, vCol)
        }
        return JsonObject(map)
    }

    private fun parseMapping(cursor: Cursor, baseIndent: Int): JsonObject {
        val map = linkedMapOf<String, JsonElement>()
        while (true) {
            val line = cursor.peekYaml() ?: break
            if (line.indent < baseIndent) break
            if (line.indent > baseIndent) {
                throw YamlSyntaxException("Unexpected indentation in mapping", line.lineNumber, line.indent + 1)
            }
            if (line.content == "-" || line.content.startsWith("- ")) break
            val sep = findKeyValueSeparator(line.content)
            if (sep < 0) {
                throw YamlSyntaxException("Expected ':' in mapping entry", line.lineNumber, line.indent + 1)
            }
            cursor.nextYaml()
            val key = unquoteKey(line.content.substring(0, sep).trim())
            val afterColon = line.content.substring(sep + 1)
            val valuePart = afterColon.trimStart()
            val valueCol = line.indent + sep + 2 + (afterColon.length - valuePart.length)
            map[key] = resolveMappingValue(cursor, line.lineNumber, baseIndent, valuePart, valueCol)
        }
        return JsonObject(map)
    }

    private fun resolveMappingValue(
        cursor: Cursor,
        lineNumber: Int,
        parentIndent: Int,
        valuePart: String,
        valueColumn: Int,
    ): JsonElement = when {
        valuePart.isEmpty() -> {
            val next = cursor.peekYaml()
            if (next != null && next.indent > parentIndent) {
                parseNode(cursor)
            } else {
                JsonNull
            }
        }

        isBlockScalarHeader(valuePart) -> {
            parseBlockScalar(cursor, parentIndent, valuePart)
        }

        else -> parseScalar(valuePart, lineNumber, valueColumn)
    }

    private fun isBlockScalarHeader(value: String): Boolean =
        value == "|" || value == ">" || value == "|-" || value == ">-" || value == "|+" || value == ">+"

    /**
     * 原始行级解析块标量（`|`/`>`/`|-`/`>-`/`|+`/`>+`）：
     * 不剥离 `#` 注释，保留块内空行与缩进相对结构。
     */
    private fun parseBlockScalar(
        cursor: Cursor,
        parentIndent: Int,
        header: String,
    ): JsonPrimitive {
        val folded = header.startsWith('>')
        val chomp = when {
            header.endsWith('-') -> ChompMode.STRIP
            header.endsWith('+') -> ChompMode.KEEP
            else -> ChompMode.CLIP
        }

        val collected = mutableListOf<String>()
        var blockIndent: Int? = null
        val pendingBlankLines = mutableListOf<String>()

        while (cursor.hasRawNext()) {
            val rawLine = cursor.peekRaw()
            val raw = rawLine.raw
            if (raw.isBlank()) {
                cursor.nextRaw()
                val base = blockIndent
                if (base != null && raw.length > base) {
                    pendingBlankLines += raw.substring(base)
                } else {
                    pendingBlankLines += ""
                }
                continue
            }
            val leadingSpaces = raw.takeWhile { it == ' ' }.length
            if (leadingSpaces <= parentIndent) {
                break
            }
            val base = blockIndent ?: leadingSpaces.also { blockIndent = it }
            if (leadingSpaces < base) {
                break
            }
            cursor.nextRaw()
            if (pendingBlankLines.isNotEmpty()) {
                collected.addAll(pendingBlankLines)
                pendingBlankLines.clear()
            }
            collected += raw.substring(base)
        }

        val body = if (!folded) {
            collected.joinToString("\n")
        } else {
            foldBlockLines(collected)
        }

        val trailingNewlines = when (chomp) {
            ChompMode.STRIP -> ""
            ChompMode.CLIP -> if (collected.isNotEmpty()) "\n" else ""
            ChompMode.KEEP -> {
                val baseNewline = if (collected.isNotEmpty()) "\n" else ""
                baseNewline + "\n".repeat(pendingBlankLines.size)
            }
        }
        return JsonPrimitive(body + trailingNewlines)
    }

    private enum class ChompMode { STRIP, CLIP, KEEP }

    private fun foldBlockLines(lines: List<String>): String {
        if (lines.isEmpty()) return ""
        val sb = StringBuilder()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.isEmpty()) {
                sb.append('\n')
                i++
                continue
            }
            sb.append(line)
            val isMoreIndented = line.firstOrNull() == ' ' || line.firstOrNull() == '\t'
            val next = lines.getOrNull(i + 1)
            if (next != null) {
                val nextMoreIndented = next.firstOrNull() == ' ' || next.firstOrNull() == '\t'
                if (next.isEmpty() || isMoreIndented || nextMoreIndented) {
                    sb.append('\n')
                } else {
                    sb.append(' ')
                }
            }
            i++
        }
        return sb.toString()
    }

    private fun parseScalar(raw: String, lineNumber: Int, column: Int = 1): JsonElement {
        val trimmed = raw.trim()
        if (isAnchorOrAliasToken(trimmed)) {
            throw YamlSyntaxException(
                "YAML anchors/aliases are not supported in lightweight mode",
                line = lineNumber,
                column = column,
            )
        }
        if (trimmed == "[]" || trimmed == "{}" ||
            (trimmed.startsWith('[') && trimmed.endsWith(']')) ||
            (trimmed.startsWith('{') && trimmed.endsWith('}'))
        ) {
            return runCatching { kotlinx.serialization.json.Json.parseToJsonElement(trimmed) }
                .getOrElse { parseInlineCollection(trimmed, lineNumber) }
        }
        if (trimmed.length >= 2 && trimmed.startsWith('"') && trimmed.endsWith('"')) {
            return runCatching { kotlinx.serialization.json.Json.parseToJsonElement(trimmed) }
                .getOrElse { JsonPrimitive(trimmed.substring(1, trimmed.length - 1)) }
        }
        if (trimmed.length >= 2 && trimmed.startsWith('\'') && trimmed.endsWith('\'')) {
            return JsonPrimitive(trimmed.substring(1, trimmed.length - 1).replace("''", "'"))
        }
        return when (trimmed.lowercase()) {
            "null", "~" -> JsonNull
            "true" -> JsonPrimitive(true)
            "false" -> JsonPrimitive(false)
            else -> {
                trimmed.toLongOrNull()?.let { return JsonPrimitive(it) }
                trimmed.toDoubleOrNull()?.takeIf { it.isFinite() }?.let { return JsonPrimitive(it) }
                JsonPrimitive(trimmed)
            }
        }
    }

    private fun isAnchorOrAliasToken(trimmed: String): Boolean {
        if (trimmed.length < 2) return false
        val first = trimmed[0]
        if (first != '&' && first != '*') return false
        return !trimmed[1].isWhitespace()
    }

    private fun parseInlineCollection(raw: String, lineNumber: Int): JsonElement {
        if (raw.startsWith('[') && raw.endsWith(']')) {
            val inner = raw.substring(1, raw.length - 1).trim()
            if (inner.isEmpty()) return JsonArray(emptyList())
            val parts = splitTopLevel(inner, ',')
            return JsonArray(parts.map { parseScalar(it, lineNumber) })
        }
        if (raw.startsWith('{') && raw.endsWith('}')) {
            val inner = raw.substring(1, raw.length - 1).trim()
            if (inner.isEmpty()) return JsonObject(emptyMap())
            val parts = splitTopLevel(inner, ',')
            val map = linkedMapOf<String, JsonElement>()
            for (part in parts) {
                val sep = findKeyValueSeparator(part)
                if (sep < 0) throw YamlSyntaxException("Invalid inline mapping entry: $part", lineNumber)
                val k = unquoteKey(part.substring(0, sep).trim())
                val v = part.substring(sep + 1).trim()
                map[k] = parseScalar(v, lineNumber)
            }
            return JsonObject(map)
        }
        return JsonPrimitive(raw)
    }

    private fun splitTopLevel(text: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var depth = 0
        var inSingle = false
        var inDouble = false
        var escaped = false
        for (ch in text) {
            if (escaped) {
                current.append(ch)
                escaped = false
                continue
            }
            when {
                ch == '\\' && inDouble -> {
                    current.append(ch)
                    escaped = true
                }

                ch == '"' && !inSingle -> {
                    inDouble = !inDouble
                    current.append(ch)
                }

                ch == '\'' && !inDouble -> {
                    inSingle = !inSingle
                    current.append(ch)
                }

                !inSingle && !inDouble && (ch == '[' || ch == '{') -> {
                    depth++
                    current.append(ch)
                }

                !inSingle && !inDouble && (ch == ']' || ch == '}') -> {
                    depth--
                    current.append(ch)
                }

                !inSingle && !inDouble && depth == 0 && ch == delimiter -> {
                    result += current.toString().trim()
                    current.clear()
                }

                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) result += current.toString().trim()
        return result
    }

    private fun findKeyValueSeparator(line: String): Int {
        var inSingle = false
        var inDouble = false
        var escaped = false
        for (i in line.indices) {
            val ch = line[i]
            if (escaped) {
                escaped = false
                continue
            }
            when {
                ch == '\\' && inDouble -> escaped = true
                ch == '"' && !inSingle -> inDouble = !inDouble
                ch == '\'' && !inDouble -> inSingle = !inSingle
                ch == ':' && !inSingle && !inDouble -> {
                    if (i == line.lastIndex || line[i + 1].isWhitespace()) {
                        return i
                    }
                }
            }
        }
        return -1
    }

    private fun stripInlineComment(line: String): String {
        var inSingle = false
        var inDouble = false
        var escaped = false
        for (i in line.indices) {
            val ch = line[i]
            if (escaped) {
                escaped = false
                continue
            }
            when {
                ch == '\\' && inDouble -> escaped = true
                ch == '"' && !inSingle -> inDouble = !inDouble
                ch == '\'' && !inDouble -> inSingle = !inSingle
                ch == '#' && !inSingle && !inDouble && (i == 0 || line[i - 1].isWhitespace()) -> {
                    return line.substring(0, i)
                }
            }
        }
        return line
    }

    private fun unquoteKey(raw: String): String {
        if (raw.length >= 2 && raw.startsWith('"') && raw.endsWith('"')) {
            return raw.substring(1, raw.length - 1)
        }
        if (raw.length >= 2 && raw.startsWith('\'') && raw.endsWith('\'')) {
            return raw.substring(1, raw.length - 1).replace("''", "'")
        }
        return raw
    }
}
