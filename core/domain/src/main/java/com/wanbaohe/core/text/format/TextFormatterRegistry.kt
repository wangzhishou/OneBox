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

import java.util.Locale

/**
 * 按文件扩展名或语言标识分发格式化器，供代码编辑器与外部模块一行复用。
 */
object TextFormatterRegistry {

    enum class Language {
        JSON,
        YAML,
    }

    fun resolveLanguage(extensionOrLang: String?): Language? =
        when (extensionOrLang?.trim()?.lowercase(Locale.ROOT)?.removePrefix(".")) {
            "json", "jsonc", "geojson", "har" -> Language.JSON
            "yaml", "yml" -> Language.YAML
            else -> null
        }

    fun supports(extensionOrLang: String?): Boolean = resolveLanguage(extensionOrLang) != null

    fun format(
        input: String,
        extensionOrLang: String?,
        indent: IndentStyle = IndentStyle.TWO_SPACES,
        sortKeys: Boolean = false,
    ): TextFormatResult = when (resolveLanguage(extensionOrLang)) {
        Language.JSON -> JsonFormatter.format(input, indent = indent, sortKeys = sortKeys)
        Language.YAML -> YamlFormatter.format(input, indentSpaces = indent.spaceWidth)
        null -> TextFormatResult.Error("Unsupported format: ${extensionOrLang.orEmpty()}")
    }

    fun minify(
        input: String,
        extensionOrLang: String?,
    ): TextFormatResult = when (resolveLanguage(extensionOrLang)) {
        Language.JSON -> JsonFormatter.minify(input)
        Language.YAML -> YamlFormatter.toJson(input, indent = IndentStyle.TWO_SPACES)
            .let { if (it is TextFormatResult.Success) JsonFormatter.minify(it.text) else it }
        null -> TextFormatResult.Error("Unsupported format: ${extensionOrLang.orEmpty()}")
    }
}
