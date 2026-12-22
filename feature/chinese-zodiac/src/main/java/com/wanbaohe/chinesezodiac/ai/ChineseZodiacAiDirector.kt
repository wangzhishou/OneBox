package com.wanbaohe.chinesezodiac.ai

import com.wanbaohe.chinesezodiac.data.ChineseZodiacCatalog
import com.wanbaohe.chinesezodiac.model.ZodiacAiDirectorCue
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode

internal data class ParsedZodiacDirectorStream(
    val cleanText: String,
    val newCues: List<ZodiacAiDirectorCue>,
)

/**
 * 解析 AI 流式解读里的 `[SCENE:...]` 3D 舞台控屏导演指令，自动从展示文本中剥离标签并去重发射。
 */
internal class ChineseZodiacAiDirector {

    private val emittedIndices = mutableSetOf<Int>()

    fun processAccumulated(raw: String): ParsedZodiacDirectorStream {
        val newCues = mutableListOf<ZodiacAiDirectorCue>()
        var matchIndex = 0
        for (m in TAG_REGEX.findAll(raw)) {
            if (emittedIndices.add(matchIndex)) {
                parseCue(m.groupValues[1])?.let(newCues::add)
            }
            matchIndex++
        }
        val cleaned = raw
            .replace(TAG_REGEX, "")
            .replace(INCOMPLETE_TAIL_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
        return ParsedZodiacDirectorStream(cleanText = cleaned, newCues = newCues)
    }

    private fun parseCue(body: String): ZodiacAiDirectorCue? {
        val trimmed = body.trim().lowercase()
        return when {
            trimmed.startsWith("zodiac=") -> {
                val key = trimmed.substringAfter("zodiac=").trim()
                ChineseZodiacCatalog.resolve(key)?.let { ZodiacAiDirectorCue.FocusZodiac(it.index) }
            }
            trimmed.startsWith("mode=") -> {
                when (trimmed.substringAfter("mode=").trim()) {
                    "relations", "array", "sanhe" -> ZodiacAiDirectorCue.SwitchMode(ZodiacStageMode.RELATIONS)
                    "synastry", "match" -> ZodiacAiDirectorCue.SwitchMode(ZodiacStageMode.SYNASTRY)
                    "timeline", "calendar" -> ZodiacAiDirectorCue.SwitchMode(ZodiacStageMode.TIMELINE)
                    else -> ZodiacAiDirectorCue.SwitchMode(ZodiacStageMode.STAGE)
                }
            }
            trimmed == "burst" -> ZodiacAiDirectorCue.EnergyBurst
            trimmed == "spin" -> ZodiacAiDirectorCue.SpinShowcase
            trimmed == "pulse_relations" -> ZodiacAiDirectorCue.PulseRelations
            trimmed == "cheer" -> ZodiacAiDirectorCue.CheerJump
            else -> null
        }
    }

    private companion object {
        val TAG_REGEX = Regex("""\[SCENE:([^\]]+)]""", RegexOption.IGNORE_CASE)
        val INCOMPLETE_TAIL_REGEX = Regex("""\[SCENE:[^\]]*$""", RegexOption.IGNORE_CASE)
        val MULTI_SPACE_REGEX = Regex(""" {2,}""")
    }
}
