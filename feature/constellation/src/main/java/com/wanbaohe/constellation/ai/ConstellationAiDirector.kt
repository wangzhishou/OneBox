package com.wanbaohe.constellation.ai

import com.wanbaohe.constellation.model.AiDirectorCue
import com.wanbaohe.core.interfaces.constellation.ZodiacProfile

/**
 * AI 反向控屏导演解析器：
 *
 * 在 LLM 流式输出过程中实时拦截并剥离形如 `[SCENE:focus_star=0]`、`[SCENE:depth=0.92]`、
 * `[SCENE:mood=fire]`、`[SCENE:orbit_ring]`、`[SCENE:synastry_pulse]`、`[SCENE:burst]` 的轻量导演指令，
 * 既避免未闭合指令闪烁到界面正文，又将每个新指令实时转成 C++ 3D 星空运镜与特效动作。
 */
class ConstellationAiDirector(
    private val activeSign: ZodiacProfile,
) {
    private val emittedTokens = HashSet<String>()

    data class ParseSnapshot(
        val cleanText: String,
        val newCues: List<AiDirectorCue>,
    )

    fun processAccumulated(rawAccumulated: String): ParseSnapshot {
        val newCues = mutableListOf<AiDirectorCue>()
        val matches = TAG_REGEX.findAll(rawAccumulated).toList()
        for ((idx, match) in matches.withIndex()) {
            val tokenKey = "$idx:${match.value}"
            if (emittedTokens.add(tokenKey)) {
                parseCue(match.groupValues[1])?.let(newCues::add)
            }
        }

        // 剥离完整标签 + 尾部尚未闭合的半截 `[SCENE:...` 防止流式闪烁
        var cleaned = TAG_REGEX.replace(rawAccumulated, "")
        val openIdx = cleaned.lastIndexOf("[SCENE")
        if (openIdx >= 0 && cleaned.indexOf(']', openIdx) < 0) {
            cleaned = cleaned.substring(0, openIdx)
        }
        cleaned = cleaned.replace(Regex("[ \\t]+\\n"), "\n").trimStart()
        return ParseSnapshot(cleanText = cleaned, newCues = newCues)
    }

    private fun parseCue(body: String): AiDirectorCue? {
        val raw = body.trim().lowercase()
        return when {
            raw.startsWith("focus_star=") -> {
                val arg = raw.removePrefix("focus_star=").trim()
                val byIndex = arg.toIntOrNull()
                val star = if (byIndex != null) {
                    activeSign.stars.firstOrNull { it.index == byIndex } ?: activeSign.stars.getOrNull(byIndex)
                } else {
                    activeSign.stars.firstOrNull {
                        it.code.equals(arg, ignoreCase = true) ||
                            it.nameEn.lowercase().contains(arg) ||
                            it.nameZh.contains(arg)
                    }
                } ?: activeSign.alphaStar
                AiDirectorCue.FocusStar(star.index, "${star.nameZh} · ${star.distanceLy} ly")
            }

            raw.startsWith("depth=") -> {
                val depth = raw.removePrefix("depth=").trim().toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.85f
                AiDirectorCue.MorphDepth(depth)
            }

            raw.startsWith("mood=") -> {
                val moodKey = raw.removePrefix("mood=").trim()
                val (moodId, energy) = when (moodKey) {
                    "fire", "passion", "warm" -> 1 to 0.90f
                    "calm", "water", "serene" -> 2 to 0.35f
                    "mystic", "violet", "dream" -> 3 to 0.70f
                    "gold", "harmony", "solar" -> 4 to 0.78f
                    "electric", "tension", "spark" -> 5 to 0.95f
                    else -> 0 to 0.50f
                }
                AiDirectorCue.SetMood(moodId = moodId, moodKey = moodKey, energy = energy)
            }

            raw == "orbit_ring" || raw == "ring" -> AiDirectorCue.OrbitRing
            raw == "synastry_pulse" || raw == "pulse" -> AiDirectorCue.SynastryPulse
            raw == "burst" || raw == "energy_burst" -> AiDirectorCue.EnergyBurst
            raw == "reset_mood" -> AiDirectorCue.ClearMood
            else -> null
        }
    }

    private companion object {
        val TAG_REGEX = Regex("\\[SCENE:([^\\]]+)\\]", RegexOption.IGNORE_CASE)
    }
}
