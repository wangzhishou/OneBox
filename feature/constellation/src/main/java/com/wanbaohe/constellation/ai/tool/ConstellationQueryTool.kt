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
import com.wanbaohe.core.interfaces.constellation.SkySystem
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString

/**
 * AI Agent 工具：3D 星座与出生星盘查询
 *
 * 支持按星座名或出生年月日时查询太阳/月亮/上升估算、真实主星光年距离、东方二十八星宿对应，
 * 并附带直达全屏 3D 星空舞台的 DeepLink。
 */
class ConstellationQueryTool @Inject constructor(
    private val service: ConstellationService,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "constellation_query"

    override val description: String =
        textProvider.string(R.string.agent_tool_constellation_query_desc)

    override val title: String =
        textProvider.string(R.string.agent_tool_constellation_query_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_constellation_query_summary)

    override val category: ToolCategory = ToolCategory.KNOWLEDGE

    override val keywords: List<String> = listOf(
        "constellation", "zodiac", "horoscope", "star", "mansion",
        "星座", "星盘", "二十八星宿", "星空", "运势",
    )

    override val examples: List<String> = listOf(
        textProvider.string(R.string.agent_tool_constellation_query_example_1),
        textProvider.string(R.string.agent_tool_constellation_query_example_2),
    )

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "sign" to ToolParameterProperty(
                type = "string",
                description = textProvider.string(R.string.agent_tool_constellation_param_sign),
            ),
            "year" to ToolParameterProperty(
                type = "integer",
                description = textProvider.string(R.string.agent_tool_constellation_param_year),
            ),
            "month" to ToolParameterProperty(
                type = "integer",
                description = textProvider.string(R.string.agent_tool_constellation_param_month),
            ),
            "day" to ToolParameterProperty(
                type = "integer",
                description = textProvider.string(R.string.agent_tool_constellation_param_day),
            ),
            "hour" to ToolParameterProperty(
                type = "integer",
                description = textProvider.string(R.string.agent_tool_constellation_param_hour),
            ),
        ),
        required = emptyList(),
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        val args = try {
            AppJson.decodeFromString<QueryArgs>(arguments)
        } catch (_: Exception) {
            return AgentToolResult(
                content = textProvider.string(R.string.agent_tool_constellation_error_params),
                isError = true,
            )
        }

        val birthSky = if (args.month != null && args.day != null) {
            service.computeBirthSky(
                year = args.year ?: 2000,
                month = args.month,
                day = args.day,
                hour = args.hour ?: 12,
            )
        } else {
            null
        }

        val zodiac = when {
            birthSky != null -> service.zodiacByIndex(birthSky.sunSignIndex)
            !args.sign.isNullOrBlank() -> service.zodiacByKeyOrName(args.sign)
            else -> null
        } ?: return AgentToolResult(
            content = textProvider.string(R.string.agent_tool_constellation_error_params),
            isError = true,
        )

        val mansion = birthSky?.let { service.mansionByIndex(it.mansionIndex) }
            ?: service.mansions.firstOrNull { it.correspondingZodiacIndex == zodiac.index }
            ?: service.mansionByIndex(0)

        val deeplink = service.buildDeepLink(
            signKey = zodiac.key,
            mode = if (birthSky != null) ConstellationStageMode.ZODIAC_RING else ConstellationStageMode.CONSTELLATION,
            system = SkySystem.WESTERN_ZODIAC,
            mansionIndex = mansion.index,
        )

        val starsSummary = zodiac.stars.joinToString("; ") { star ->
            "${star.nameZh}/${star.nameEn} (${star.bayer}, mag ${star.magnitude}, ${star.distanceLy} ly)"
        }

        val content = buildString {
            appendLine("Sign: ${zodiac.symbol} ${zodiac.key} (${zodiac.startMonth}/${zodiac.startDay}–${zodiac.endMonth}/${zodiac.endDay})")
            appendLine("Element: ${zodiac.element.name} | Modality: ${zodiac.modality.name} | Ruler: ${zodiac.rulingPlanetKey}")
            appendLine("Alpha Star: ${zodiac.alphaStar.nameZh}/${zodiac.alphaStar.nameEn} (${zodiac.alphaStar.distanceLy} light-years, ${zodiac.alphaStar.spectralClass})")
            appendLine("Key 3D Stars: $starsSummary")
            appendLine("Eastern 28 Mansion: ${mansion.charZh}宿 (${mansion.pinyin}, ${mansion.symbol.name}, ${mansion.determinantStarZh}/${mansion.determinantStarEn}, ${mansion.distanceLy} ly)")
            if (birthSky != null) {
                val moon = service.zodiacByIndex(birthSky.moonSignIndex)
                val rising = service.zodiacByIndex(birthSky.risingSignIndex)
                appendLine("Birth Sky (${birthSky.year}-${birthSky.month}-${birthSky.day} ${birthSky.hour}:00): Sun=${zodiac.key}, Moon≈${moon.key}, Rising≈${rising.key}, LunarPhase=${(birthSky.lunarPhaseFraction * 100).toInt()}%")
            }
            appendLine("3D Stage DeepLink: $deeplink")
        }.trimEnd()

        return AgentToolResult(content = content, isError = false)
    }

    @Serializable
    private data class QueryArgs(
        val sign: String? = null,
        val year: Int? = null,
        val month: Int? = null,
        val day: Int? = null,
        val hour: Int? = null,
    )
}
