package com.wanbaohe.express.ai.tool

import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.wanbaohe.express.R
import com.wanbaohe.express.model.ExpressErrorCode
import com.wanbaohe.express.model.ExpressQueryRequest
import com.wanbaohe.express.model.ExpressQueryResult
import com.wanbaohe.express.model.ExpressStatusMapper
import com.wanbaohe.express.model.shortRegionName
import com.wanbaohe.express.service.ExpressService
import org.json.JSONObject
import javax.inject.Inject

class QueryExpressTool @Inject constructor(
    private val service: ExpressService,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "query_express"

    override val description: String =
        textProvider.string(R.string.agent_tool_query_express_description)

    override val title: String = textProvider.string(R.string.agent_tool_query_express_title)

    override val summary: String = textProvider.string(R.string.agent_tool_query_express_summary)

    override val category: ToolCategory = ToolCategory.NETWORK

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SENSITIVE

    override val keywords: List<String> =
        textProvider.array(R.array.agent_tool_query_express_keywords)

    override val examples: List<String> =
        textProvider.array(R.array.agent_tool_query_express_examples)

    override val requiresConfirmation: Boolean = true

    override val requiresLogin: Boolean = true

    override val reuseResultWithinTurn: Boolean = true

    override val parallelizable: Boolean = false

    override val executionTimeoutMs: Long = 25_000L

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "num" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_query_express_param_num),
            ),
            "com" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_query_express_param_com),
            ),
            "phone" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_query_express_param_phone),
            ),
            "to" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_query_express_param_to),
            ),
        ),
        required = listOf("num"),
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        val json = runCatching {
            if (arguments.isBlank()) JSONObject() else JSONObject(arguments)
        }.getOrNull() ?: return errorResult(R.string.agent_tool_query_express_err_invalid_num)

        val num = json.optString("num").trim()
        if (num.isBlank()) return errorResult(R.string.agent_tool_query_express_err_invalid_num)
        val com = json.optString("com").trim().takeIf { it.isNotEmpty() }
        val phone = json.optString("phone").trim().takeIf { it.isNotEmpty() }
        val to = json.optString("to").trim().takeIf { it.isNotEmpty() }

        return when (val result = service.query(ExpressQueryRequest(num = num, com = com, phone = phone, to = to, withEta = to != null))) {
            is ExpressQueryResult.Success -> {
                val d = result.detail
                val statusText = textProvider.string(
                    ExpressStatusMapper.labelRes(d.state, d.latestTraceStatusCode, d.isCheck)
                )
                val localLink = mdLink(
                    textProvider.string(R.string.agent_tool_open_detail),
                    ExpressService.detailDeeplink(d.id),
                )
                AgentToolResult(
                    content = buildString {
                        appendLine("# ${mdSafe(title)}")
                        appendLine()
                        appendLine("- ${textProvider.string(R.string.agent_tool_label_carrier)}: ${mdSafe(carrierLabel(d.com))}")
                        appendLine("- ${textProvider.string(R.string.agent_tool_label_num)}: ${d.num}")
                        appendLine("- ${textProvider.string(R.string.agent_tool_label_status)}: ${mdSafe(statusText)}")
                        if (d.location.isNotBlank()) {
                            appendLine("- ${textProvider.string(R.string.agent_tool_label_location)}: ${mdSafe(d.location)}")
                        }
                        val from = shortRegionName(d.fromName)
                        val toCity = shortRegionName(d.toName)
                        if (from.isNotEmpty() && toCity.isNotEmpty()) {
                            appendLine("- ${textProvider.string(R.string.agent_tool_label_route)}: ${mdSafe(from)} → ${mdSafe(toCity)}")
                        }
                        if (!d.etaText.isNullOrBlank()) {
                            appendLine("- ${textProvider.string(R.string.agent_tool_label_eta)}: ${mdSafe(d.etaText)}")
                        }
                        if (result.pointsCharged > 0) {
                            appendLine(
                                "- " + textProvider.string(R.string.agent_tool_points_charged, result.pointsCharged)
                            )
                        }
                        appendLine()
                        appendLine(textProvider.string(R.string.agent_tool_latest_traces_header))
                        d.traces.take(8).forEach { t ->
                            val tm = t.ftime.ifBlank { t.time }
                            appendLine("- ${mdSafe(tm)} ${mdSafe(t.context)}")
                        }
                        appendLine()
                        appendLine("- $localLink")
                    }.trimEnd(),
                    isError = false,
                )
            }
            is ExpressQueryResult.Failure -> when (result.code) {
                ExpressErrorCode.LOGIN_REQUIRED -> errorResult(R.string.agent_tool_query_express_err_login)
                ExpressErrorCode.CONTACT_VERIFICATION -> errorResult(R.string.agent_tool_query_express_err_verify)
                ExpressErrorCode.INSUFFICIENT_POINTS -> AgentToolResult(
                    content = textProvider.string(
                        R.string.agent_tool_query_express_err_points,
                        result.requiredPoints.coerceAtLeast(50),
                    ),
                    isError = true,
                )
                ExpressErrorCode.PHONE_REQUIRED -> errorResult(R.string.agent_tool_query_express_err_phone)
                ExpressErrorCode.CARRIER_REQUIRED -> errorResult(R.string.agent_tool_query_express_err_carrier)
                ExpressErrorCode.INVALID_NUMBER -> errorResult(R.string.agent_tool_query_express_err_invalid_num)
                ExpressErrorCode.NO_RESULT -> errorResult(R.string.agent_tool_query_express_err_no_result)
                ExpressErrorCode.RATE_LIMITED, ExpressErrorCode.COOLDOWN ->
                    errorResult(R.string.agent_tool_query_express_err_rate)
                ExpressErrorCode.FEATURE_DISABLED, ExpressErrorCode.SERVICE_UNAVAILABLE ->
                    errorResult(R.string.agent_tool_query_express_err_service)
                else -> errorResult(R.string.agent_tool_query_express_err_generic)
            }
        }
    }

    private fun errorResult(resId: Int) = AgentToolResult(
        content = textProvider.string(resId),
        isError = true,
    )

    private fun carrierLabel(code: String): String {
        val info = com.wanbaohe.express.model.ExpressCarrierCatalog.byCode(code)
        return if (info != null) textProvider.string(info.nameRes) else code.uppercase()
    }
}
