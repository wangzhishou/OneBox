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

/**
 * 缩进风格配置，供 JSON / YAML / 代码格式化复用。
 */
enum class IndentStyle(val token: String, val spaceWidth: Int) {
    TWO_SPACES("  ", 2),
    FOUR_SPACES("    ", 4),
    TAB("\t", 4),
}

/**
 * 结构化文本格式化/校验的统一返回结果（无 UI 依赖）。
 */
sealed interface TextFormatResult {
    data class Success(
        val text: String,
        val lineCount: Int = if (text.isEmpty()) 0 else text.count { it == '\n' } + 1,
    ) : TextFormatResult

    data class Error(
        val message: String,
        val line: Int? = null,
        val column: Int? = null,
    ) : TextFormatResult
}
