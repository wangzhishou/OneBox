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

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 细粒度 JSON 格式化、压缩、校验、键排序、转义与转 YAML 引擎。
 *
 * 纯 Kotlin 实现，不依赖 Android/Compose，可直接供文本工坊、代码编辑器与 AI Agent 复用。
 */
@OptIn(ExperimentalSerializationApi::class)
object JsonFormatter {

    private val compactJson = Json {
        prettyPrint = false
        isLenient = false
    }

    fun format(
        input: String,
        indent: IndentStyle = IndentStyle.TWO_SPACES,
        sortKeys: Boolean = false,
    ): TextFormatResult {
        val parsed = parseElement(input)
        return when (parsed) {
            is ParseOutcome.Failure -> parsed.error
            is ParseOutcome.Ok -> {
                val target = if (sortKeys) sortElementKeys(parsed.element) else parsed.element
                val printer = Json {
                    prettyPrint = true
                    prettyPrintIndent = indent.token
                }
                val formatted = printer.encodeToString(JsonElement.serializer(), target)
                TextFormatResult.Success(formatted)
            }
        }
    }

    fun minify(input: String): TextFormatResult {
        val parsed = parseElement(input)
        return when (parsed) {
            is ParseOutcome.Failure -> parsed.error
            is ParseOutcome.Ok -> {
                val minified = compactJson.encodeToString(JsonElement.serializer(), parsed.element)
                TextFormatResult.Success(minified)
            }
        }
    }

    fun validate(input: String): TextFormatResult {
        val parsed = parseElement(input)
        return when (parsed) {
            is ParseOutcome.Failure -> parsed.error
            is ParseOutcome.Ok -> TextFormatResult.Success(input)
        }
    }

    /** 将文本转义为合法的 JSON 字符串字面量（含首尾双引号）。 */
    fun escape(input: String): TextFormatResult {
        val encoded = compactJson.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(input))
        return TextFormatResult.Success(encoded)
    }

    /** 将 JSON 字符串字面量（或未包裹引号的转义序列）反转义为普通文本。 */
    fun unescape(input: String): TextFormatResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return TextFormatResult.Success("")
        val candidate = if (trimmed.startsWith('"') && trimmed.endsWith('"') && trimmed.length >= 2) {
            trimmed
        } else {
            "\"$trimmed\""
        }
        return try {
            val element = compactJson.parseToJsonElement(candidate)
            if (element is JsonPrimitive && element.isString) {
                TextFormatResult.Success(element.content)
            } else {
                TextFormatResult.Error("Input is not a JSON string")
            }
        } catch (e: Exception) {
            buildError(input, e)
        }
    }

    /** 将合法 JSON 转换为干净的 YAML 文本。 */
    fun toYaml(
        input: String,
        indentSpaces: Int = 2,
    ): TextFormatResult {
        val parsed = parseElement(input)
        return when (parsed) {
            is ParseOutcome.Failure -> parsed.error
            is ParseOutcome.Ok -> {
                val sb = StringBuilder()
                writeYaml(parsed.element, sb, level = 0, indentSpaces = indentSpaces.coerceIn(2, 8))
                TextFormatResult.Success(sb.toString().trimEnd())
            }
        }
    }

    internal fun parseElement(input: String): ParseOutcome {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return ParseOutcome.Failure(TextFormatResult.Error("Empty JSON input", line = 1, column = 1))
        }
        return try {
            ParseOutcome.Ok(compactJson.parseToJsonElement(trimmed))
        } catch (e: Exception) {
            ParseOutcome.Failure(buildError(trimmed, e))
        }
    }

    internal sealed interface ParseOutcome {
        data class Ok(val element: JsonElement) : ParseOutcome
        data class Failure(val error: TextFormatResult.Error) : ParseOutcome
    }

    private fun sortElementKeys(element: JsonElement): JsonElement = when (element) {
        is JsonObject -> JsonObject(
            element.entries
                .sortedBy { it.key }
                .associate { (k, v) -> k to sortElementKeys(v) }
        )

        is JsonArray -> JsonArray(element.map(::sortElementKeys))
        else -> element
    }

    private fun writeYaml(
        element: JsonElement,
        sb: StringBuilder,
        level: Int,
        indentSpaces: Int,
    ) {
        val indent = " ".repeat(level * indentSpaces)
        when (element) {
            is JsonNull -> sb.append("null")
            is JsonPrimitive -> sb.append(formatYamlScalar(element))
            is JsonObject -> {
                if (element.isEmpty()) {
                    sb.append("{}")
                    return
                }
                element.entries.forEachIndexed { index, (key, value) ->
                    if (index > 0) sb.append('\n').append(indent)
                    sb.append(formatYamlKey(key)).append(':')
                    when {
                        value is JsonObject && value.isNotEmpty() -> {
                            sb.append('\n').append(" ".repeat((level + 1) * indentSpaces))
                            writeYaml(value, sb, level + 1, indentSpaces)
                        }

                        value is JsonArray && value.isNotEmpty() -> {
                            sb.append('\n').append(" ".repeat((level + 1) * indentSpaces))
                            writeYaml(value, sb, level + 1, indentSpaces)
                        }

                        else -> {
                            sb.append(' ')
                            writeYaml(value, sb, level + 1, indentSpaces)
                        }
                    }
                }
            }

            is JsonArray -> {
                if (element.isEmpty()) {
                    sb.append("[]")
                    return
                }
                element.forEachIndexed { index, item ->
                    if (index > 0) sb.append('\n').append(indent)
                    sb.append('-')
                    when {
                        item is JsonObject && item.isNotEmpty() -> {
                            sb.append(' ')
                            writeYaml(item, sb, level + 1, indentSpaces)
                        }

                        item is JsonArray && item.isNotEmpty() -> {
                            sb.append('\n').append(" ".repeat((level + 1) * indentSpaces))
                            writeYaml(item, sb, level + 1, indentSpaces)
                        }

                        else -> {
                            sb.append(' ')
                            writeYaml(item, sb, level + 1, indentSpaces)
                        }
                    }
                }
            }
        }
    }

    private fun formatYamlKey(key: String): String {
        val safe = key.isNotEmpty() && key.all { it.isLetterOrDigit() || it == '_' || it == '-' || it == '.' }
        return if (safe && !isYamlKeyword(key)) key else quoteYamlString(key)
    }

    private fun formatYamlScalar(primitive: JsonPrimitive): String {
        if (!primitive.isString) return primitive.content
        val raw = primitive.content
        if (raw.contains('\n')) {
            return quoteYamlString(raw)
        }
        val needsQuotes = raw.isEmpty() ||
            raw.first().isWhitespace() ||
            raw.last().isWhitespace() ||
            raw.first() in "-?" ||
            isYamlKeyword(raw) ||
            raw.toDoubleOrNull() != null ||
            raw.any { it in ":#{}[]&*!|>'\"%@`," }
        return if (needsQuotes) quoteYamlString(raw) else raw
    }

    private fun isYamlKeyword(value: String): Boolean = when (value.lowercase()) {
        "true", "false", "null", "~", "yes", "no", "on", "off" -> true
        else -> false
    }

    private fun quoteYamlString(value: String): String =
        compactJson.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(value))

    private val OFFSET_REGEX = Regex("""offset\s+(\d+)""", RegexOption.IGNORE_CASE)

    private fun buildError(input: String, error: Exception): TextFormatResult.Error {
        val raw = error.message.orEmpty().ifBlank { "Invalid JSON syntax" }
        val offset = OFFSET_REGEX.find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (offset != null && offset in 0..input.length) {
            var line = 1
            var col = 1
            for (i in 0 until offset) {
                if (input[i] == '\n') {
                    line++
                    col = 1
                } else {
                    col++
                }
            }
            return TextFormatResult.Error(message = raw, line = line, column = col)
        }
        return TextFormatResult.Error(message = raw)
    }
}
