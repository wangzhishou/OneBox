package com.wanbaohe.express.ai.tool

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

internal fun mdLink(label: String, deeplink: String): String = "[$label]($deeplink)"

internal fun mdSafe(value: String): String = value
    .replace('\n', ' ')
    .replace('\r', ' ')
    .replace("[", "（")
    .replace("]", "）")
    .trim()

internal fun encodeParam(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8.name())
