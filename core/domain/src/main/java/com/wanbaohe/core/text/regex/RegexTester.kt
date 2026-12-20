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

package com.wanbaohe.core.text.regex

import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

data class RegexFlags(
    val ignoreCase: Boolean = false,
    val multiline: Boolean = false,
    val dotAll: Boolean = false,
) {
    fun toBitmask(): Int {
        var mask = 0
        if (ignoreCase) mask = mask or Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE
        if (multiline) mask = mask or Pattern.MULTILINE
        if (dotAll) mask = mask or Pattern.DOTALL
        return mask
    }
}

data class RegexMatchItem(
    val index: Int,
    val value: String,
    val start: Int,
    val end: Int,
    val groups: List<String?>,
)

sealed interface RegexTestResult {
    data class Success(
        val matches: List<RegexMatchItem>,
        val replacedText: String?,
        val truncated: Boolean,
        val elapsedMs: Long,
    ) : RegexTestResult

    data class SyntaxError(
        val message: String,
        val errorIndex: Int,
    ) : RegexTestResult

    data object Timeout : RegexTestResult
}

data class RegexPreset(
    val id: String,
    val pattern: String,
)

/**
 * 带 ReDoS 超时防护的细粒度正则测试与替换引擎。
 */
object RegexTester {

    val presets: List<RegexPreset> = listOf(
        RegexPreset("email", """[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}"""),
        RegexPreset("url", """https?://[^\s/$.?#].[^\s]*"""),
        RegexPreset("ipv4", """\b(?:(?:25[0-5]|2[0-4]\d|1?\d?\d)\.){3}(?:25[0-5]|2[0-4]\d|1?\d?\d)\b"""),
        RegexPreset("date", """\b\d{4}[-/]\d{2}[-/]\d{2}\b"""),
        RegexPreset("phone_cn", """\b1[3-9]\d{9}\b"""),
        RegexPreset("hex_color", """#(?:[0-9A-Fa-f]{3}|[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})\b"""),
        RegexPreset("uuid", """\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\b"""),
    )

    fun test(
        patternText: String,
        input: String,
        flags: RegexFlags = RegexFlags(),
        replacement: String? = null,
        maxMatches: Int = 500,
        timeoutMs: Long = 1_500L,
    ): RegexTestResult {
        if (patternText.isEmpty()) {
            return RegexTestResult.Success(
                matches = emptyList(),
                replacedText = replacement?.let { input },
                truncated = false,
                elapsedMs = 0L,
            )
        }
        val compiled = try {
            Pattern.compile(patternText, flags.toBitmask())
        } catch (e: PatternSyntaxException) {
            return RegexTestResult.SyntaxError(
                message = e.description ?: e.message.orEmpty(),
                errorIndex = e.index,
            )
        }

        val startNanos = System.nanoTime()
        val deadlineNanos = startNanos + timeoutMs * 1_000_000L
        val guardedInput = TimeoutCharSequence(input, deadlineNanos)
        return try {
            val matcher = compiled.matcher(guardedInput)
            val matches = mutableListOf<RegexMatchItem>()
            var truncated = false
            while (matcher.find()) {
                if (matches.size >= maxMatches) {
                    truncated = true
                    break
                }
                val groups = buildList {
                    for (g in 1..matcher.groupCount()) {
                        add(matcher.group(g))
                    }
                }
                matches += RegexMatchItem(
                    index = matches.size,
                    value = matcher.group().orEmpty(),
                    start = matcher.start(),
                    end = matcher.end(),
                    groups = groups,
                )
            }
            val replaced = if (replacement != null) {
                runCatching { compiled.matcher(TimeoutCharSequence(input, deadlineNanos)).replaceAll(replacement) }
                    .getOrElse { ex ->
                        if (ex is RegexTimeoutException) throw ex
                        return RegexTestResult.SyntaxError(ex.message ?: "Invalid replacement", -1)
                    }
            } else {
                null
            }
            val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)
            RegexTestResult.Success(
                matches = matches,
                replacedText = replaced,
                truncated = truncated,
                elapsedMs = elapsedMs,
            )
        } catch (_: RegexTimeoutException) {
            RegexTestResult.Timeout
        }
    }

    private class RegexTimeoutException : RuntimeException()

    /**
     * 通过每 4096 次字符读取检查截止时间与线程中断，阻止灾难性回溯（ReDoS）。
     */
    private class TimeoutCharSequence(
        private val delegate: CharSequence,
        private val deadlineNanos: Long,
    ) : CharSequence {
        private var ticks = 0

        override val length: Int get() = delegate.length

        override fun get(index: Int): Char {
            if ((++ticks and 0xFFF) == 0) {
                if (Thread.currentThread().isInterrupted || System.nanoTime() > deadlineNanos) {
                    throw RegexTimeoutException()
                }
            }
            return delegate[index]
        }

        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
            TimeoutCharSequence(delegate.subSequence(startIndex, endIndex), deadlineNanos)

        override fun toString(): String = delegate.toString()
    }
}
