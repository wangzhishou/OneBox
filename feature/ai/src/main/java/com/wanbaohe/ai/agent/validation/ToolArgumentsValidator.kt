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

package com.wanbaohe.ai.agent.validation

import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Unified pre-execution JSON Schema validator for AgentTool arguments.
 *
 * Runs before login/permission/confirmation dialogs and before tool business logic,
 * returning compact, actionable English recovery hints when LLM arguments are malformed.
 */
interface ToolArgumentsValidator {
    fun validate(
        toolName: String,
        schema: ToolParameters,
        rawArguments: String,
    ): ValidationOutcome
}

sealed interface ValidationOutcome {
    data object Valid : ValidationOutcome
    data class Invalid(val errorJson: String) : ValidationOutcome
}

@Singleton
class SchemaToolArgumentsValidator @Inject constructor() : ToolArgumentsValidator {

    override fun validate(
        toolName: String,
        schema: ToolParameters,
        rawArguments: String,
    ): ValidationOutcome {
        val trimmed = rawArguments.trim()
        val rootObject: JsonObject = if (trimmed.isEmpty()) {
            JsonObject(emptyMap())
        } else {
            val parsed = runCatching { AppJson.parseToJsonElement(trimmed) }.getOrElse { error ->
                return ValidationOutcome.Invalid(
                    encodeError(
                        toolName = toolName,
                        code = "invalid_json",
                        issues = listOf("Arguments must be a valid JSON object: ${error.message ?: "parse error"}"),
                        hint = "Resend valid JSON arguments matching the tool schema.",
                    )
                )
            }
            parsed as? JsonObject ?: return ValidationOutcome.Invalid(
                encodeError(
                    toolName = toolName,
                    code = "invalid_json",
                    issues = listOf("Top-level arguments must be a JSON object."),
                    hint = "Wrap parameters inside a JSON object {}.",
                )
            )
        }

        val missing = mutableListOf<String>()
        val issues = mutableListOf<String>()

        for (requiredKey in schema.required) {
            val value = rootObject[requiredKey]
            if (value == null || value is JsonNull) {
                missing += requiredKey
            }
        }

        for ((key, value) in rootObject) {
            if (value is JsonNull) continue
            val prop = schema.properties[key] ?: continue
            validateProperty(
                path = key,
                value = value,
                property = prop,
                missing = missing,
                issues = issues,
                depth = 0,
            )
        }

        if (missing.isEmpty() && issues.isEmpty()) {
            return ValidationOutcome.Valid
        }

        val hint = if (missing.isNotEmpty()) {
            "Provide missing required fields (${missing.joinToString(", ")}), or call ask_user if user input is needed."
        } else {
            "Fix invalid field types/enums matching the schema and retry once."
        }

        return ValidationOutcome.Invalid(
            encodeError(
                toolName = toolName,
                code = "invalid_arguments",
                missing = missing.distinct().take(MAX_REPORTED_ITEMS),
                issues = issues.distinct().take(MAX_REPORTED_ITEMS),
                hint = hint,
            )
        )
    }

    private fun validateProperty(
        path: String,
        value: JsonElement,
        property: ToolParameterProperty,
        missing: MutableList<String>,
        issues: MutableList<String>,
        depth: Int,
    ) {
        if (depth > MAX_DEPTH) return
        val expectedType = property.type.trim().lowercase()

        when (expectedType) {
            "string" -> {
                // Accept any non-null JSON primitive (string/number/boolean) to align with
                // AppJson(isLenient = true) and JSONObject.optString used across existing tools,
                // while still rejecting objects/arrays and enforcing enum constraints.
                val prim = value as? JsonPrimitive
                if (prim == null) {
                    issues += "$path: expected string"
                    return
                }
                val allowed = property.enum
                if (!allowed.isNullOrEmpty() && prim.content !in allowed) {
                    issues += "$path: must be one of ${allowed.joinToString(prefix = "[", postfix = "]")}"
                }
            }

            "integer" -> {
                val prim = value as? JsonPrimitive
                val isIntegral = prim != null && (
                    prim.longOrNull != null ||
                        prim.doubleOrNull?.let { d ->
                            d.isFinite() && d % 1.0 == 0.0 &&
                                d >= Long.MIN_VALUE.toDouble() && d <= Long.MAX_VALUE.toDouble()
                        } == true
                    )
                if (!isIntegral) {
                    issues += "$path: expected integer"
                }
            }

            "number" -> {
                val prim = value as? JsonPrimitive
                if (prim == null || prim.doubleOrNull == null) {
                    issues += "$path: expected number"
                }
            }

            "boolean" -> {
                val prim = value as? JsonPrimitive
                if (prim == null || prim.booleanOrNull == null) {
                    issues += "$path: expected boolean"
                }
            }

            "array" -> {
                val arr = value as? JsonArray
                if (arr == null) {
                    issues += "$path: expected array"
                    return
                }
                val itemSchema = property.items ?: return
                arr.forEachIndexed { idx, elem ->
                    if (elem !is JsonNull && idx < MAX_ARRAY_CHECK) {
                        validateProperty(
                            path = "$path[$idx]",
                            value = elem,
                            property = itemSchema,
                            missing = missing,
                            issues = issues,
                            depth = depth + 1,
                        )
                    }
                }
            }

            "object" -> {
                val obj = value as? JsonObject
                if (obj == null) {
                    issues += "$path: expected object"
                    return
                }
                property.required.orEmpty().forEach { req ->
                    val child = obj[req]
                    if (child == null || child is JsonNull) {
                        missing += "$path.$req"
                    }
                }
                val childProps = property.properties.orEmpty()
                for ((childKey, childVal) in obj) {
                    if (childVal is JsonNull) continue
                    val childSchema = childProps[childKey] ?: continue
                    validateProperty(
                        path = "$path.$childKey",
                        value = childVal,
                        property = childSchema,
                        missing = missing,
                        issues = issues,
                        depth = depth + 1,
                    )
                }
            }
        }
    }

    private fun encodeError(
        toolName: String,
        code: String,
        missing: List<String> = emptyList(),
        issues: List<String> = emptyList(),
        hint: String,
    ): String {
        return AppJson.encodeToString(
            ValidationErrorPayload(
                errorCode = code,
                tool = toolName,
                missing = missing.takeIf { it.isNotEmpty() },
                issues = issues.takeIf { it.isNotEmpty() },
                hint = hint,
            )
        )
    }

    @Serializable
    private data class ValidationErrorPayload(
        @SerialName("error_code")
        val errorCode: String,
        val tool: String,
        val missing: List<String>? = null,
        val issues: List<String>? = null,
        val hint: String,
    )

    private companion object {
        const val MAX_DEPTH = 4
        const val MAX_ARRAY_CHECK = 20
        const val MAX_REPORTED_ITEMS = 8
    }
}
