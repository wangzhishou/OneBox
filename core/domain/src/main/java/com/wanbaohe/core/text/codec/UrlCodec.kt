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

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class UrlQueryParam(
    val key: String,
    val value: String,
)

data class ParsedUrl(
    val scheme: String,
    val host: String,
    val port: Int?,
    val path: String,
    val fragment: String,
    val queryParams: List<UrlQueryParam>,
)

/**
 * 细粒度 URL 编解码与结构化解析器。
 */
object UrlCodec {

    /**
     * 编码文本。
     * @param rfc3986 为 true 时将空格编码为 `%20`（适合 URL 路径/查询参数），否则按表单规范编码为 `+`。
     */
    fun encode(input: String, rfc3986: Boolean = true): String {
        val encoded = URLEncoder.encode(input, StandardCharsets.UTF_8.name())
        return if (rfc3986) encoded.replace("+", "%20") else encoded
    }

    fun decode(input: String): Result<String> = runCatching {
        URLDecoder.decode(input, StandardCharsets.UTF_8.name())
    }

    fun parse(input: String): Result<ParsedUrl> = runCatching {
        val trimmed = input.trim()
        require(trimmed.isNotEmpty()) { "Empty URL" }
        val uri = URI(trimmed)
        val rawQuery = uri.rawQuery.orEmpty()
        val params = if (rawQuery.isBlank()) {
            emptyList()
        } else {
            rawQuery.split('&')
                .filter { it.isNotEmpty() }
                .map { pair ->
                    val eq = pair.indexOf('=')
                    if (eq < 0) {
                        UrlQueryParam(decodeSafe(pair), "")
                    } else {
                        UrlQueryParam(
                            key = decodeSafe(pair.substring(0, eq)),
                            value = decodeSafe(pair.substring(eq + 1)),
                        )
                    }
                }
        }
        ParsedUrl(
            scheme = uri.scheme.orEmpty(),
            host = uri.host.orEmpty(),
            port = uri.port.takeIf { it >= 0 },
            path = uri.rawPath.orEmpty(),
            fragment = uri.rawFragment?.let(::decodeSafe).orEmpty(),
            queryParams = params,
        )
    }

    private fun decodeSafe(raw: String): String =
        runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }.getOrDefault(raw)
}
