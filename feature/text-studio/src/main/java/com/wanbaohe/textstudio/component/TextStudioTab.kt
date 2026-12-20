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

package com.wanbaohe.textstudio.component

import java.util.Locale

enum class TextStudioTab(val key: String) {
    FORMAT("format"),
    PARSE("parse"),
    REGEX("regex"),
    BATCH("batch"),
    DIFF("diff");

    companion object {
        fun fromKey(raw: String?): TextStudioTab =
            when (raw?.trim()?.lowercase(Locale.ROOT)) {
                "parse", "codec", "jwt", "url", "timestamp" -> PARSE
                "regex", "regexp" -> REGEX
                "batch", "stats", "dedupe", "sort" -> BATCH
                "diff", "compare", "text_diff" -> DIFF
                else -> FORMAT
            }
    }
}

enum class FormatToolMode {
    JSON,
    YAML,
}

enum class ParseToolMode {
    JWT,
    TIMESTAMP,
    URL,
}
