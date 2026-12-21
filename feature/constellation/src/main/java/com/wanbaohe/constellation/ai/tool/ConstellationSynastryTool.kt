package com.wanbaohe.constellation.ai.tool

import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.wanbaohe.constellation.R
import com.wanbaohe.core.interfaces.constellation.ConstellationService
import com.wanbaohe.core.interfaces.constellation.ConstellationStageMode
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString

/**
 * AI Agent 工具：双人星座合盘引力共振分析
 *
 * 计算两星座的相位几何、元素共振、默契/沟通/情感维度分，并给出直达 3D 双星引力场舞台的 DeepLink。
 */
class ConstellationSynastryTool @Inject constructor(
    private val service: ConstellationService,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "constellation_synastry"

    override val description: String =
        textProvider.string(R.string.agent_tool_constellation_synastry_desc)

    override val title: String =
        textProvider.string(R.string.agent_tool_constellation_synastry_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_constellation_synastry_summary)

    override val category: ToolCategory = ToolCategory.KNOWLEDGE

    override val keywords: List<String> = listOf(
        "synastry", "compatibility", "zodiac match", "couple",
        "星座配对", "双人合盘", "星座合盘", "契合度",
    )

    override val examples: List<String> = listOf(
        textProvider.string(R.string.agent_tool_constellation_synastry_example_1),
    )

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "primary_sign" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_constellation_param_primary),
            ),
            "partner_sign" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_constellation_param_partner),
            ),
        ),
        required = listOf("primary_sign", "partner_sign"),
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        val args = try {
            AppJson.decodeFromString<SynastryArgs>(arguments)
        } catch (_: Exception) {
            return AgentToolResult(
                content = textProvider.string(R.string.agent_tool_constellation_error_params),
                isError = true,
            )
        }
        val a = service.zodiacByKeyOrName(args.primary_sign)
        val b = service.zodiacByKeyOrName(args.partner_sign)
        if (a == null || b == null) {
            return AgentToolResult(
                content = textProvider.string(R.string.agent_tool_constellation_error_params),
                isError = true,
            )
        }
        val report = service.computeSynastry(a.index, b.index)
        val deeplink = service.buildDeepLink(
            signKey = a.key,
            partnerKey = b.key,
            mode = ConstellationStageMode.SYNASTRY,
        )
        val content = buildString {
            appendLine("Synastry: ${a.symbol} ${a.key} (${a.element.name}) × ${b.symbol} ${b.key} (${b.element.name})")
            appendLine("Aspect: ${report.aspectDegrees}° (${report.harmonicType})")
            appendLine("Scores: Overall=${report.overallScore}/100 | Chemistry=${report.chemistryScore} | Communication=${report.communicationScore} | Emotional=${report.emotionalScore}")
            appendLine("3D Synastry Gravity Field DeepLink: $deeplink")
        }.trimEnd()
        return AgentToolResult(content = content, isError = false)
    }

    @Serializable
    private data class SynastryArgs(
        val primary_sign: String,
        val partner_sign: String,
    )
}
