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

package com.shifenmiao.ai.agent.tool.builtin

import android.net.Uri
import com.shifenmiao.ai.R
import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.model.toJsonElement
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.file.AgentFileService
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.t8rin.imagetoolbox.core.domain.model.QrType
import com.wanbaohe.scanqrcode.domain.ImageBarcodeReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonElement

class ReadBarcodeFromImageTool @Inject constructor(
    private val imageBarcodeReader: ImageBarcodeReader,
    private val agentFileService: AgentFileService,
    private val textProvider: AgentToolTextProvider
) : AgentTool {

    override val name: String = "read_barcode_from_image"

    override val description: String = textProvider.raw(R.raw.agent_tool_description_read_barcode_from_image)

    override val title: String = textProvider.string(R.string.agent_tool_read_barcode_title)

    override val summary: String = textProvider.string(R.string.agent_tool_read_barcode_summary)

    override val category: ToolCategory = ToolCategory.IMAGE

    override val keywords: List<String> = textProvider.array(R.array.agent_tool_read_barcode_keywords)

    override val examples: List<String> = textProvider.array(R.array.agent_tool_read_barcode_examples)

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "image_uri" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_read_barcode_param_image_uri)
            )
        ),
        required = listOf("image_uri")
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        return try {
            val params = if (arguments.isBlank()) ReadBarcodeFromImageParams() else {
                AppJson.decodeFromString<ReadBarcodeFromImageParams>(arguments)
            }
            val imageUri = params.image_uri?.takeIf { it.isNotBlank() }
                ?: return AgentToolResult(
                    content = textProvider.string(R.string.agent_tool_read_barcode_missing_image_uri),
                    isError = true
                )
            val resolvedUri = resolveInputUri(imageUri)

            imageBarcodeReader.readBarcode(resolvedUri).fold(
                onSuccess = { qrType ->
                    val isSensitiveOtp = qrType is QrType.Otp || containsSensitiveOtpPayload(qrType.raw)
                    val safeRaw = if (isSensitiveOtp) REDACTED_OTP_RAW else qrType.raw
                    val safeStructured = if (isSensitiveOtp && qrType !is QrType.Otp) {
                        mapOf("redacted" to true, "reason" to "otp_secret")
                    } else {
                        qrType.toStructuredData()
                    }
                    AgentToolResult(
                        content = AppJson.encodeToString(
                            BarcodeReadResult(
                                type = toTypeName(qrType),
                                raw = safeRaw,
                                structured = safeStructured.toJsonElement()
                            )
                        )
                    )
                },
                onFailure = { error ->
                    AgentToolResult(
                        content = textProvider.string(
                            R.string.agent_tool_read_barcode_failed,
                            error.message ?: textProvider.string(R.string.agent_tool_unknown_error)
                        ),
                        isError = true
                    )
                }
            )
        } catch (e: Exception) {
            AgentToolResult(
                content = textProvider.string(
                    R.string.agent_tool_read_barcode_failed,
                    e.message ?: textProvider.string(R.string.agent_tool_unknown_error)
                ),
                isError = true
            )
        }
    }

    private suspend fun resolveInputUri(uri: String): String {
        return agentFileService.resolveContentUriToFile(uri) ?: uri
    }

    private fun toTypeName(qrType: QrType): String = when (qrType) {
        is QrType.Plain -> "plain"
        is QrType.Url -> "url"
        is QrType.Otp -> if (qrType.isMigration) "otp_migration" else "otp"
        is QrType.Wifi -> "wifi"
        is QrType.Sms -> "sms"
        is QrType.Geo -> "geo"
        is QrType.Email -> "email"
        is QrType.Phone -> "phone"
        is QrType.Contact -> "contact"
        is QrType.Calendar -> "calendar"
    }

    private fun QrType.toStructuredData(): Map<String, Any?> = when (this) {
        is QrType.Plain -> mapOf("text" to raw)
        is QrType.Url -> mapOf("title" to title, "url" to url)
        is QrType.Otp -> mapOf(
            "isMigration" to isMigration,
            "issuer" to issuer,
            "label" to label,
        )
        is QrType.Wifi -> mapOf(
            "ssid" to ssid,
            "password" to password,
            "encryptionType" to encryptionType.name
        )
        is QrType.Sms -> mapOf("phoneNumber" to phoneNumber, "message" to message)
        is QrType.Geo -> mapOf("latitude" to latitude, "longitude" to longitude)
        is QrType.Email -> mapOf(
            "address" to address,
            "subject" to subject,
            "body" to body,
            "type" to type
        )
        is QrType.Phone -> mapOf("number" to number, "type" to type)
        is QrType.Contact -> mapOf(
            "organization" to organization,
            "title" to title,
            "urls" to urls,
            "name" to mapOf(
                "formattedName" to name.formattedName,
                "first" to name.first,
                "last" to name.last,
                "middle" to name.middle,
                "prefix" to name.prefix,
                "suffix" to name.suffix
            ),
            "emails" to emails.map {
                mapOf(
                    "address" to it.address,
                    "subject" to it.subject,
                    "body" to it.body,
                    "type" to it.type
                )
            },
            "phones" to phones.map { mapOf("number" to it.number, "type" to it.type) },
            "addresses" to addresses.map { mapOf("lines" to it.addressLines, "type" to it.type) }
        )
        is QrType.Calendar -> mapOf(
            "summary" to summary,
            "description" to description,
            "location" to location,
            "organizer" to organizer,
            "status" to status,
            "start" to start.toIso(),
            "end" to end.toIso()
        )
    }

    private fun containsSensitiveOtpPayload(raw: String): Boolean {
        val lower = raw.lowercase()
        if (lower.startsWith("otpauth://") || lower.startsWith("otpauth-migration://")) return true
        if (lower.contains("otp_uri=") || lower.contains("otpauth://") || lower.contains("otpauth-migration://")) {
            return true
        }
        val decoded = runCatching { Uri.decode(raw) }.getOrDefault(raw).lowercase()
        return decoded.contains("otp_uri=") ||
            decoded.contains("otpauth://") ||
            decoded.contains("otpauth-migration://")
    }

    private fun Date?.toIso(): String? {
        if (this == null) return null
        return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.getDefault()).format(this)
    }

    private companion object {
        const val REDACTED_OTP_RAW = "[REDACTED_OTP_SECRET]"
    }
}

@Serializable
private data class ReadBarcodeFromImageParams(
    val image_uri: String? = null
)

@Serializable
private data class BarcodeReadResult(
    val type: String,
    val raw: String,
    val structured: JsonElement
)
