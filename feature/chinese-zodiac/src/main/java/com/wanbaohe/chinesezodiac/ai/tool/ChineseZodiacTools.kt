package com.wanbaohe.chinesezodiac.ai.tool

import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.wanbaohe.chinesezodiac.R
import com.wanbaohe.chinesezodiac.data.DefaultChineseZodiacService
import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacService
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString

@Module
@InstallIn(SingletonComponent::class)
abstract class ChineseZodiacServiceModule {
    @Binds
    @Singleton
    abstract fun bindChineseZodiacService(impl: DefaultChineseZodiacService): ChineseZodiacService
}

@Module
@InstallIn(SingletonComponent::class)
object ChineseZodiacToolModule {

    @Provides
    @IntoMap
    @StringKey("chinese_zodiac_query")
    fun provideChineseZodiacQueryTool(tool: ChineseZodiacQueryTool): AgentTool = tool

    @Provides
    @IntoMap
    @StringKey("chinese_zodiac_match")
    fun provideChineseZodiacMatchTool(tool: ChineseZodiacMatchTool): AgentTool = tool
}

class ChineseZodiacQueryTool @Inject constructor(
    private val service: ChineseZodiacService,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "chinese_zodiac_query"
    override val description: String = textProvider.string(R.string.agent_tool_cz_query_desc)
    override val title: String = textProvider.string(R.string.agent_tool_cz_query_title)
    override val summary: String = textProvider.string(R.string.agent_tool_cz_query_summary)
    override val category: ToolCategory = ToolCategory.KNOWLEDGE
    override val keywords: List<String> = listOf(
        "chinese zodiac", "shengxiao", "ganzhi", "wuxing", "lunar",
        "十二生肖", "生肖", "属相", "天干地支", "纳音五行", "立春",
    )
    override val examples: List<String> = listOf(
        textProvider.string(R.string.agent_tool_cz_query_example_1),
        textProvider.string(R.string.agent_tool_cz_query_example_2),
    )
    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "zodiac" to ToolParameterProperty("string", textProvider.string(R.string.agent_tool_cz_param_zodiac)),
            "year" to ToolParameterProperty("integer", textProvider.string(R.string.agent_tool_cz_param_year)),
            "month" to ToolParameterProperty("integer", textProvider.string(R.string.agent_tool_cz_param_month)),
            "day" to ToolParameterProperty("integer", textProvider.string(R.string.agent_tool_cz_param_day)),
        ),
        required = emptyList(),
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        val args = try {
            AppJson.decodeFromString<QueryArgs>(arguments)
        } catch (_: Exception) {
            return AgentToolResult(textProvider.string(R.string.agent_tool_cz_error_params), isError = true)
        }
        val nowYear = Calendar.getInstance().get(Calendar.YEAR)
        val yearInfo = when {
            args.year != null && args.month != null && args.day != null ->
                service.computeBySolarDate(args.year, args.month, args.day)
            args.year != null -> service.computeByYear(args.year)
            !args.zodiac.isNullOrBlank() -> {
                val p = service.zodiacByKeyOrName(args.zodiac)
                    ?: return AgentToolResult(textProvider.string(R.string.agent_tool_cz_error_not_found), isError = true)
                service.computeByYear(p.sampleYears.last())
            }
            else -> service.computeByYear(nowYear)
        }
        val z = yearInfo.zodiac
        val sanHe = z.sanHeIndices.joinToString(", ") { service.zodiacByIndex(it).key }
        val liuHe = service.zodiacByIndex(z.liuHeIndex).key
        val liuChong = service.zodiacByIndex(z.liuChongIndex).key
        val link = service.buildDeepLink(zodiacKey = z.key, year = yearInfo.effectiveYear)

        val content = buildString {
            appendLine("Zodiac: ${z.key} (${z.earthlyBranch} ${z.earthlyBranchPinyin})")
            appendLine("Sexagenary Year: ${yearInfo.effectiveYear} ${yearInfo.ganZhi}")
            appendLine("Five Elements: Stem=${yearInfo.stemElement.name}, NaYin=${yearInfo.naYinKey} (${yearInfo.naYinElement.name}), Fixed=${z.fixedElement.name}")
            appendLine("LiChun Boundary: Feb ${yearInfo.liChunDay} (beforeLiChunAdjusted=${yearInfo.beforeLiChunAdjusted})")
            appendLine("Double-Hour: ${z.doubleHourRange}")
            appendLine("Relations: SanHe=[$sanHe], LiuHe=$liuHe, LiuChong=$liuChong")
            appendLine("Lucky Numbers: ${z.luckyNumbers.joinToString(", ")}")
            appendLine("DeepLink: $link")
        }
        return AgentToolResult(content = content.trim())
    }

    @Serializable
    private data class QueryArgs(
        val zodiac: String? = null,
        val year: Int? = null,
        val month: Int? = null,
        val day: Int? = null,
    )
}

class ChineseZodiacMatchTool @Inject constructor(
    private val service: ChineseZodiacService,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "chinese_zodiac_match"
    override val description: String = textProvider.string(R.string.agent_tool_cz_match_desc)
    override val title: String = textProvider.string(R.string.agent_tool_cz_match_title)
    override val summary: String = textProvider.string(R.string.agent_tool_cz_match_summary)
    override val category: ToolCategory = ToolCategory.KNOWLEDGE
    override val keywords: List<String> = listOf(
        "zodiac compatibility", "sanhe", "liuhe", "liuchong",
        "生肖配对", "生肖合盘", "三合", "六合", "六冲", "属相合不合",
    )
    override val examples: List<String> = listOf(
        textProvider.string(R.string.agent_tool_cz_match_example_1),
    )
    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "primary" to ToolParameterProperty("string", textProvider.string(R.string.agent_tool_cz_param_primary)),
            "partner" to ToolParameterProperty("string", textProvider.string(R.string.agent_tool_cz_param_partner)),
        ),
        required = listOf("primary", "partner"),
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        val args = try {
            AppJson.decodeFromString<MatchArgs>(arguments)
        } catch (_: Exception) {
            return AgentToolResult(textProvider.string(R.string.agent_tool_cz_error_params), isError = true)
        }
        val a = service.zodiacByKeyOrName(args.primary)
        val b = service.zodiacByKeyOrName(args.partner)
        if (a == null || b == null) {
            return AgentToolResult(textProvider.string(R.string.agent_tool_cz_error_not_found), isError = true)
        }
        val report = service.computeSynastry(a.index, b.index)
        val link = service.buildDeepLink(zodiacKey = a.key, partnerKey = b.key, mode = ZodiacStageMode.SYNASTRY)
        val content = buildString {
            appendLine("Pair: ${a.key}(${a.earthlyBranch}) + ${b.key}(${b.earthlyBranch})")
            appendLine("Relation: ${report.relationType.name}")
            appendLine("Overall Score: ${report.overallScore}/100 (Affinity=${report.affinityScore}, Communication=${report.communicationScore}, Synergy=${report.synergyScore})")
            appendLine("Element Harmony: ${report.elementHarmony}")
            appendLine("DeepLink: $link")
        }
        return AgentToolResult(content = content.trim())
    }

    @Serializable
    private data class MatchArgs(
        val primary: String,
        val partner: String,
    )
}
