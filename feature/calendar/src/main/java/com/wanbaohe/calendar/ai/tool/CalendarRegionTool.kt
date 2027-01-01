package com.wanbaohe.calendar.ai.tool

import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.core.R
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.wanbaohe.core.interfaces.calendar.CalendarChange
import com.wanbaohe.core.interfaces.calendar.CalendarRegionService
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

class CalendarRegionTool @Inject constructor(
    private val service: dagger.Lazy<CalendarRegionService>,
    private val text: AgentToolTextProvider,
) : AgentTool {
    override val name = "calendar_region"
    override val title = text.string(R.string.calendar_region)
    override val summary = text.string(R.string.calendar_region_summary)
    override val description =
        "$summary. {} = get, {\"region\":\"IN\"} = set region (SYSTEM = follow device), {\"chineseAlmanac\":true} = toggle lunar/almanac overlay."
    override val category = ToolCategory.KNOWLEDGE
    override val keywords = listOf(title, "calendar region", "holidays", "almanac", "日历地区", "节假日", "农历")
    override val parallelizable = false
    override val parametersSchema = ToolParameters(
        properties = mapOf(
            "region" to ToolParameterProperty("string", title, CalendarRegionService.choices),
            "chineseAlmanac" to ToolParameterProperty("boolean", text.string(R.string.calendar_chinese_almanac)),
        ),
    )

    private fun parse(arguments: String) = runCatching { Json.parseToJsonElement(arguments) as? JsonObject }.getOrNull()

    override fun shouldRequireConfirmation(arguments: String): Boolean {
        val args = parse(arguments) ?: return false
        return args.containsKey("region") || args.containsKey("chineseAlmanac")
    }

    override suspend fun execute(arguments: String): AgentToolResult {
        val args = parse(arguments) ?: return unsupported()
        val allowedKeys = setOf("region", "chineseAlmanac")
        if (args.keys.any { it !in allowedKeys }) return unsupported()

        val region = if ("region" in args) {
            (args["region"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return unsupported()
        } else null
        val almanac = if ("chineseAlmanac" in args) {
            (args["chineseAlmanac"] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull ?: return unsupported()
        } else null

        var changed = false
        var calendar = service.get().calendars.first()
        if (region != null) {
            val res = service.get().select(region, byAgent = true)
            if (res.unsupported) return unsupported()
            changed = changed || res.changed
            calendar = res.calendar
        }
        if (almanac != null) {
            val res = service.get().setChineseAlmanac(almanac, byAgent = true)
            changed = changed || res.changed
            calendar = res.calendar
        }

        val result = CalendarChange(calendar, changed)
        return AgentToolResult(
            content = JSONObject()
                .put("selection", result.calendar.selection)
                .put("followSystem", result.calendar.followsSystem)
                .put("effectiveRegion", result.calendar.region?.name ?: "GENERIC")
                .put("firstDay", result.calendar.firstDay.name)
                .put("weekend", JSONArray(result.calendar.weekend.map { it.name }))
                .put("chineseAlmanac", result.calendar.chineseAlmanac)
                .put("supported", JSONArray(CalendarRegionService.choices))
                .put("changed", result.changed)
                .put("deeplink", "onebox://screen/calendar")
                .toString(),
        )
    }

    private fun unsupported() = AgentToolResult(
        content = text.string(R.string.calendar_region_error, CalendarRegionService.choices.joinToString()),
        isError = true,
    )
}
