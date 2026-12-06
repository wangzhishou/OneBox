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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.network

import com.shifenmiao.model.ModelProvider.AppJson
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.Response

/**
 * 解析后的网关/上游 HTTP 错误结构（纯 Kotlin，无 Android 依赖，供各 Provider 与 Repository 复用）。
 */
data class ParsedHttpError(
    val statusCode: Int,
    val message: String,
    val code: String? = null,
    val name: String? = null,
    val rawBody: String = "",
    /** true 表示 message 来自响应体实际文案；false 表示仅回退到了 HTTP 状态码 */
    val hasServerMessage: Boolean = true,
) {
    /** 服务端 PointsGuard 返回的联系方式未核验拦截（403 ContactVerificationRequired） */
    val isContactVerificationRequired: Boolean
        get() = code.equals(CODE_CONTACT_VERIFICATION_REQUIRED, ignoreCase = true) ||
            name.equals(NAME_CONTACT_VERIFICATION_REQUIRED, ignoreCase = true)

    /** 服务端 PointsGuard 返回的积分不足拦截（402 POINTS_INSUFFICIENT） */
    val isPointsInsufficient: Boolean
        get() = statusCode == HTTP_PAYMENT_REQUIRED ||
            code.equals(CODE_POINTS_INSUFFICIENT, ignoreCase = true)

    companion object {
        const val HTTP_PAYMENT_REQUIRED = 402
        const val CODE_CONTACT_VERIFICATION_REQUIRED = "CONTACT_VERIFICATION_REQUIRED"
        const val NAME_CONTACT_VERIFICATION_REQUIRED = "ContactVerificationRequired"
        const val CODE_POINTS_INSUFFICIENT = "POINTS_INSUFFICIENT"
    }
}

/**
 * 携带结构化 [ParsedHttpError] 的 HTTP 异常：
 * - [message] 为可直接面向用户展示的干净提示文案（不含原始 JSON）；
 * - [error] 保留状态码与错误码，供 UI 层兜底识别联系方式核验/积分不足等业务门控。
 */
class GatewayHttpException(
    val error: ParsedHttpError,
) : IllegalStateException(error.message)

/**
 * 统一解析 Go 网关（Strapi 嵌套错误 / 平面错误）与上游 AI 服务（DashScope / 混元 / OpenAI）的错误响应体：
 * - `{"data":null,"error":{"status":403,"code":"...","name":"...","message":"..."}}`
 * - `{"error":{"type":"...","code":"...","message":"..."}}`
 * - `{"error":"..."}`
 * - `{"code":"...","message":"..."}`
 */
object HttpErrorBodyParser {

    private const val MAX_PLAIN_TEXT_LENGTH = 200

    fun parse(
        response: Response<*>,
        fallbackPrefix: String = "HTTP",
    ): ParsedHttpError {
        val statusCode = response.code()
        val raw = runCatching { response.errorBody()?.string().orEmpty() }.getOrDefault("")
        return parseRaw(statusCode = statusCode, raw = raw, fallbackPrefix = fallbackPrefix)
    }

    fun parseRaw(
        statusCode: Int,
        raw: String,
        fallbackPrefix: String = "HTTP",
    ): ParsedHttpError {
        val fallback = if (fallbackPrefix.equals("HTTP", ignoreCase = true)) {
            "HTTP $statusCode"
        } else {
            "$fallbackPrefix: HTTP $statusCode"
        }
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return ParsedHttpError(
                statusCode = statusCode,
                message = fallback,
                rawBody = raw,
                hasServerMessage = false,
            )
        }

        val parsed = runCatching {
            val obj = AppJson.parseToJsonElement(trimmed) as? JsonObject ?: return@runCatching null
            when (val errorNode = obj["error"]) {
                is JsonObject -> {
                    val errMsg = errorNode.str("message")
                    val errCode = errorNode.str("code")
                    val errName = errorNode.str("name")
                    val display = errMsg ?: errCode ?: errName
                    display?.let {
                        ParsedHttpError(
                            statusCode = statusCode,
                            message = it,
                            code = errCode,
                            name = errName,
                            rawBody = raw,
                        )
                    }
                }
                is JsonPrimitive -> {
                    errorNode.contentOrNull?.takeIf(String::isNotBlank)?.let {
                        ParsedHttpError(
                            statusCode = statusCode,
                            message = it,
                            code = obj.str("code"),
                            rawBody = raw,
                        )
                    }
                }
                null, is JsonNull -> {
                    val topMsg = obj.str("message")
                    val topCode = obj.str("code")
                    val topName = obj.str("name")
                    val display = topMsg ?: topCode ?: topName
                    display?.let {
                        ParsedHttpError(
                            statusCode = statusCode,
                            message = it,
                            code = topCode,
                            name = topName,
                            rawBody = raw,
                        )
                    }
                }
                else -> null
            }
        }.getOrNull()

        if (parsed != null) return parsed

        // 非 JSON 响应：排除 HTML 错误页与原始 JSON 片段，短纯文本直接透出，否则回退状态码
        val looksLikeMarkupOrJson = trimmed.startsWith("<") || trimmed.startsWith("{") || trimmed.startsWith("[")
        val display = if (looksLikeMarkupOrJson) fallback else trimmed.take(MAX_PLAIN_TEXT_LENGTH)
        return ParsedHttpError(
            statusCode = statusCode,
            message = display,
            rawBody = raw,
            hasServerMessage = !looksLikeMarkupOrJson,
        )
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
}
