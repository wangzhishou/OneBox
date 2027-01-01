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

package com.wanbaohe.calendar.ai.tool

import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.wanbaohe.calendar.R
import com.wanbaohe.calendar.data.CalendarFestivalResolver
import com.wanbaohe.calendar.data.LunarCalendarCalculator
import com.wanbaohe.calendar.data.LunarJavaBridge
import com.wanbaohe.calendar.data.YiJiCalculator
import com.wanbaohe.core.interfaces.calendar.CalendarRegionService
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString

/**
 * AI Agent 工具：日历与农历查询
 *
 * 查询指定公历日期的地区节假日/调休状态，以及农历干支、生肖、节气、宜忌、时辰吉凶等。
 */
class LunarCalendarTool @Inject constructor(
    private val textProvider: AgentToolTextProvider,
    private val regions: dagger.Lazy<CalendarRegionService>,
) : AgentTool {

    override val name: String = "lunar_calendar_query"

    override val description: String =
        textProvider.raw(R.raw.agent_tool_description_lunar_calendar)

    override val title: String =
        textProvider.string(R.string.agent_tool_lunar_calendar_title)

    override val summary: String =
        textProvider.string(R.string.agent_tool_lunar_calendar_summary)

    override val category: ToolCategory = ToolCategory.KNOWLEDGE

    override val keywords: List<String> =
        textProvider.array(R.array.agent_tool_lunar_calendar_keywords)

    override val examples: List<String> =
        textProvider.array(R.array.agent_tool_lunar_calendar_examples)

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.SAFE

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "year" to ToolParameterProperty(
                type = "integer",
                description = textProvider.string(R.string.agent_tool_lunar_calendar_param_year)
            ),
            "month" to ToolParameterProperty(
                type = "integer",
                description = textProvider.string(R.string.agent_tool_lunar_calendar_param_month)
            ),
            "day" to ToolParameterProperty(
                type = "integer",
                description = textProvider.string(R.string.agent_tool_lunar_calendar_param_day)
            )
        ),
        required = listOf("year", "month", "day")
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        val args = try {
            AppJson.decodeFromString<LunarCalendarArgs>(arguments)
        } catch (_: Exception) {
            return AgentToolResult(
                content = textProvider.string(R.string.agent_tool_lunar_calendar_error_date),
                isError = true
            )
        }

        val year = args.year
        val month = args.month
        val day = args.day

        if (year < 1900 || year > 2100 || month < 1 || month > 12 || day < 1 || day > 31) {
            return AgentToolResult(
                content = textProvider.string(R.string.agent_tool_lunar_calendar_error_date),
                isError = true
            )
        }

        return try {
            val date = LocalDate.of(year, month, day)
            val calendar = regions.get().calendars.first()
            val regionalHoliday = calendar.holiday(date)
            val regionalEvents = CalendarFestivalResolver.events(calendar, date)
            val lunar = LunarCalendarCalculator.solarToLunar(year, month, day)
            val yiJi = YiJiCalculator.getYiJi(year, month, day)
            val timeSlots = LunarJavaBridge.getTimeSlots(year, month, day)

            val result = buildString {
                appendLine("# ${year}年${month}月${day}日 日历信息")
                appendLine()
                appendLine("## 地区日历")
                appendLine("- 地区：${calendar.region?.name ?: "GENERIC"}（${calendar.country}）")
                appendLine("- 星期：${date.dayOfWeek.name}（是否周末：${if (calendar.isWeekend(date)) "是" else "否"}）")
                if (regionalHoliday != null) {
                    val status = when {
                        regionalHoliday.workingWeekend -> "调休上班日"
                        regionalHoliday.publicHoliday -> "法定假日"
                        else -> "节日/纪念日"
                    }
                    appendLine("- 当日假日：${regionalHoliday.name.ifBlank { status }}（$status）")
                }
                if (regionalEvents.isNotEmpty()) {
                    appendLine("- 节日/节气：${regionalEvents.joinToString("、") { it.name }}")
                }
                appendLine()
                appendLine("## 农历日期")
                appendLine("- 农历：${lunar.year}年 ${lunar.monthName}${if (lunar.isLeapMonth) "(闰)" else ""} ${lunar.dayName}")
                appendLine("- 干支：${lunar.ganZhiYear}年 ${lunar.ganZhiMonth}月 ${lunar.ganZhiDay}日")
                appendLine("- 生肖：${lunar.zodiac}")
                appendLine("- 星座：${lunar.constellation}")
                appendLine()
                appendLine("## 节气与节日")
                lunar.solarTerm?.takeIf { it.isNotBlank() }?.let {
                    appendLine("- 今日节气：$it")
                }
                lunar.solarFestival?.takeIf { it.isNotBlank() }?.let {
                    appendLine("- 阳历节日：$it")
                }
                lunar.lunarFestival?.takeIf { it.isNotBlank() }?.let {
                    appendLine("- 农历节日：$it")
                }
                appendLine()
                appendLine("## 宜忌")
                appendLine("- 宜：${yiJi.yi.joinToString(", ")}")
                appendLine("- 忌：${yiJi.ji.joinToString(", ")}")
                appendLine()
                appendLine("## 时辰吉凶")
                timeSlots.take(6).forEach { slot ->
                    appendLine("- ${slot.ganZhi} (${slot.timeRange})：${slot.luck}")
                }
                appendLine()
                appendLine("## 其他信息")
                appendLine("- 二十八宿：${lunar.star28}")
                appendLine("- 建除十二值：${lunar.jianChu}")
                appendLine("- 纳音五行：${lunar.naYin}")
                appendLine("- 彭祖百忌：${lunar.pengZuGan} ${lunar.pengZuZhi}")
                appendLine("- 冲煞：${lunar.chong} ${lunar.sha}")
                appendLine("- 值神：${lunar.zhiShen}")
                appendLine("- 喜神方位：${lunar.xiShen}")
                appendLine("- 福神方位：${lunar.fuShen}")
                appendLine("- 财神方位：${lunar.caiShen}")
            }

            val deeplink = "onebox://screen/calendar?type=calendar&year=${args.year}&month=${args.month}&day=${args.day}"
            AgentToolResult(
                content = result.trim() + "\n\n---\n\n[打开万年历查看此日]($deeplink)"
            )
        } catch (e: Exception) {
            AgentToolResult(
                content = textProvider.string(R.string.agent_tool_lunar_calendar_error_date),
                isError = true
            )
        }
    }

    @Serializable
    private data class LunarCalendarArgs(
        val year: Int = 0,
        val month: Int = 0,
        val day: Int = 0
    )
}
