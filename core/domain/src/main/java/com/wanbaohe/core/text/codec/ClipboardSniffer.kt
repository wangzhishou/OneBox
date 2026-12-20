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

package com.wanbaohe.core.text.codec

/**
 * 剪贴板开发者内容轻量嗅探器（只做无侵入识别，不修改任何内容）。
 */
enum class SniffedTextKind {
    JSON,
    JWT,
    TIMESTAMP,
    URL,
    NONE,
}

object ClipboardSniffer {

    private val JWT_REGEX = Regex("""^(?:Bearer\s+)?[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]*$""")
    private val TIMESTAMP_REGEX = Regex("""^\d{10}(\d{3})?(\d{3})?(\d{3})?$""")
    private val PERCENT_ENCODED_REGEX = Regex("""%[0-9A-Fa-f]{2}""")

    fun detect(raw: String?): SniffedTextKind {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text.length > 200_000) return SniffedTextKind.NONE
        if (JWT_REGEX.matches(text)) return SniffedTextKind.JWT
        if (TIMESTAMP_REGEX.matches(text)) return SniffedTextKind.TIMESTAMP
        if ((text.startsWith('{') && text.endsWith('}')) ||
            (text.startsWith('[') && text.endsWith(']'))
        ) {
            return SniffedTextKind.JSON
        }
        if (text.startsWith("http://", ignoreCase = true) ||
            text.startsWith("https://", ignoreCase = true) ||
            PERCENT_ENCODED_REGEX.containsMatchIn(text)
        ) {
            return SniffedTextKind.URL
        }
        return SniffedTextKind.NONE
    }
}
