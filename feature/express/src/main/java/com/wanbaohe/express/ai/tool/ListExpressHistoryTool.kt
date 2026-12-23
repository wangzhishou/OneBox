package com.wanbaohe.express.ai.tool

import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.wanbaohe.express.R
import com.wanbaohe.express.model.ExpressHistoryFilter
import com.wanbaohe.express.model.ExpressStatusMapper
import com.wanbaohe.express.model.ExpressCarrierCatalog
import com.wanbaohe.express.service.ExpressService
import org.json.JSONObject
import javax.inject.Inject

class ListExpressHistoryTool @Inject constructor(
    private val service: ExpressService,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "list_express_history"

    override val description: String =
        textProvider.string(R.string.agent_tool_list_express_description)

    override val title: String = textProvider.string(R.string.agent_tool_list_express_title)

    override val summary: String = textProvider.string(R.string.agent_tool_list_express_summary)

    override val category: ToolCategory = ToolCategory.BUSINESS

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val keywords: List<String> =
        textProvider.array(R.array.agent_tool_list_express_keywords)

    override val examples: List<String> =
        textProvider.array(R.array.agent_tool_list_express_examples)

    override val requiresConfirmation: Boolean = false

    override val requiresLogin: Boolean = true

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "filter" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_list_express_param_filter),
            ),
            "keyword" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_list_express_param_keyword),
            ),
            "limit" to ToolParameterProperty(
                type = "integer",
                description = textProvider.string(R.string.agent_tool_list_express_param_limit),
            ),
        ),
        required = emptyList(),
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        val json = runCatching {
            if (arguments.isBlank()) JSONObject() else JSONObject(arguments)
        }.getOrNull() ?: JSONObject()
        val filter = when (json.optString("filter").lowercase()) {
            "active" -> ExpressHistoryFilter.ACTIVE
            "signed" -> ExpressHistoryFilter.SIGNED
            "exception" -> ExpressHistoryFilter.EXCEPTION
            else -> ExpressHistoryFilter.ALL
        }
        val keyword = json.optString("keyword").takeIf { it.isNotBlank() }
        val limit = if (json.has("limit")) json.optInt("limit", 10) else 10
        val items = service.findLocalHistory(filter = filter, keyword = keyword, limit = limit)

        return AgentToolResult(
            content = buildString {
                appendLine("# ${mdSafe(title)}")
                appendLine()
                if (items.isEmpty()) {
                    appendLine(textProvider.string(R.string.agent_tool_list_express_empty))
                } else {
                    items.forEach { item ->
                        val status = textProvider.string(
                            ExpressStatusMapper.labelRes(item.state, item.statusCode, item.isCheck)
                        )
                        val carrier = ExpressCarrierCatalog.byCode(item.com)
                            ?.let { textProvider.string(it.nameRes) } ?: item.com.uppercase()
                        val label = item.alias?.takeIf { it.isNotBlank() } ?: carrier
                        val link = mdLink(
                            mdSafe(label),
                            ExpressService.detailDeeplink(item.id),
                        )
                        appendLine(
                            "- $link · ${mdSafe(status)} · ${item.num} · ${mdSafe(item.latestTime.ifBlank { item.latestContext })}"
                        )
                    }
                    appendLine()
                    appendLine(textProvider.string(R.string.agent_tool_list_express_tip))
                }
            }.trimEnd(),
            isError = false,
        )
    }
}
