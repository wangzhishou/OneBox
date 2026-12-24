package com.wanbaohe.chinesezodiac.ai

import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.common.ai.AiLanguagePrompt
import com.shifenmiao.database.chat_prompt.dao.PromptDao
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.wanbaohe.chinesezodiac.model.ZodiacAiDirectorCue
import com.wanbaohe.core.interfaces.calendar.DailyAlmanacSnapshot
import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacProfile
import com.wanbaohe.core.interfaces.chinesezodiac.SexagenaryYearInfo
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacSynastryReport
import com.wanbaohe.interfaces.ai.AiReadingHistoryRecord
import com.wanbaohe.interfaces.ai.AiReadingHistoryRecorder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/**
 * 十二生肖 3D 舞台 AI 文化与合盘解读服务：
 * 统一走 [AIPromptExecutor] 的 MANAGED 计费与门控闭环（端侧/BYOK 自动放行，代理自动门控），
 * 并内嵌 [ChineseZodiacAiDirector] 在流式解读时实时驱动 3D 萌兽动作，
 * 解读完成后通过 [AiReadingHistoryRecorder] 自动归档到「AI 历史中心」。
 */
@Singleton
class ChineseZodiacAiService @Inject constructor(
    private val executor: AIPromptExecutor,
    private val promptDao: PromptDao,
    private val historyRecorder: AiReadingHistoryRecorder,
) {
    fun runWithAccessGate(source: String, onAllowed: () -> Unit) {
        executor.runWithAccessGate(
            source = source,
            mode = AIPromptExecutor.EngineMode.DEFAULT,
            onAllowed = onAllowed,
        )
    }

    suspend fun streamReading(
        question: String,
        mode: ZodiacStageMode,
        activeZodiac: ChineseZodiacProfile,
        partnerZodiac: ChineseZodiacProfile,
        yearInfo: SexagenaryYearInfo,
        synastry: ZodiacSynastryReport,
        todayAlmanac: DailyAlmanacSnapshot? = null,
        personalNote: String = "",
        historyTitle: String = "",
        onCleanText: (String) -> Unit,
        onDirectorCue: (ZodiacAiDirectorCue) -> Unit,
    ): Result<String> = try {
        val director = ChineseZodiacAiDirector()
        val systemPrompt = buildSystemPrompt(mode)
        val userInput = buildUserInput(
            question = question,
            mode = mode,
            activeZodiac = activeZodiac,
            partnerZodiac = partnerZodiac,
            yearInfo = yearInfo,
            synastry = synastry,
            todayAlmanac = todayAlmanac,
            personalNote = personalNote,
        )

        val result = executor.executeStreaming(
            input = userInput,
            systemPrompt = systemPrompt,
            engineMode = AIPromptExecutor.EngineMode.DEFAULT,
            billing = AIPromptExecutor.PromptBilling.MANAGED,
            billingDesc = "chinese_zodiac_3d_ai_reading",
            onDelta = { accumulated ->
                val parsed = director.processAccumulated(accumulated)
                onCleanText(parsed.cleanText)
                parsed.newCues.forEach(onDirectorCue)
            },
        )

        if (!result.isSuccess || result.content.isBlank()) {
            Result.failure(IllegalStateException(result.errorMessage ?: "AI reading failed"))
        } else {
            val finalParsed = director.processAccumulated(result.content)
            val cleanAnswer = finalParsed.cleanText.trim()
            onCleanText(finalParsed.cleanText)
            finalParsed.newCues.forEach(onDirectorCue)
            // 不写入含 [SCENE:...] 3D 导演协议的 systemPrompt，避免历史详情页追问时模型输出裸指令。
            historyRecorder.recordAsync(
                AiReadingHistoryRecord(
                    title = historyTitle.ifBlank { "${activeZodiac.key} · ${yearInfo.ganZhi}" },
                    question = question.ifBlank { historyTitle.ifBlank { "${activeZodiac.key} · ${yearInfo.ganZhi}" } },
                    answer = cleanAnswer,
                    systemPrompt = "",
                    engineName = result.engineName,
                    modelName = result.modelName,
                    totalTokens = result.totalTokens,
                )
            )
            Result.success(cleanAnswer)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (t: Throwable) {
        Result.failure(t)
    }

    private suspend fun buildSystemPrompt(mode: ZodiacStageMode): String {
        val basePrompt = promptDao.getSystemPromptByKey(PromptEntity.SYSTEM_PROMPT_KEY_CHINESE_ZODIAC_GUIDE)
            ?.prompt
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: DEFAULT_SYSTEM_PROMPT
        val langRule = AiLanguagePrompt.outputInCurrentLanguage("all user-visible text")
        return buildString {
            appendLine(basePrompt)
            appendLine()
            appendLine(langRule)
            appendLine()
            appendLine("3D STAGE DIRECTOR PROTOCOL:")
            appendLine("You can trigger 2 to 3 live 3D effects on the cute zodiac figurine behind this panel by inserting inline cue tags (auto-hidden from user):")
            appendLine("- [SCENE:spin] -> perform a celebratory 360-degree showcase spin of the 3D mascot")
            appendLine("- [SCENE:cheer] -> make the cute 3D mascot bounce happily with pentatonic chimes")
            appendLine("- [SCENE:burst] -> trigger a sparkling particle burst")
            appendLine("- [SCENE:mode=relations|synastry|timeline|stage] -> switch 3D stage mode live (e.g., switch to relations dial when explaining San-He/Liu-He/Clash)")
            appendLine("- [SCENE:zodiac=rat|ox|tiger|rabbit|dragon|snake|horse|goat|monkey|rooster|dog|pig] -> spotlight a specific zodiac mascot when highlighting an ally or current year sign")
            if (mode == ZodiacStageMode.RELATIONS || mode == ZodiacStageMode.STAGE) {
                appendLine("- [SCENE:pulse_relations] -> celebrate San-He / Liu-He / Liu-Chong relations with a cheer and sparkles")
            }
            appendLine("Never explain or mention tag syntax to the user.")
        }.trimEnd()
    }

    private fun buildUserInput(
        question: String,
        mode: ZodiacStageMode,
        activeZodiac: ChineseZodiacProfile,
        partnerZodiac: ChineseZodiacProfile,
        yearInfo: SexagenaryYearInfo,
        synastry: ZodiacSynastryReport,
        todayAlmanac: DailyAlmanacSnapshot?,
        personalNote: String,
    ): String = buildString {
        appendLine("Current 3D Stage Context:")
        appendLine("- Mode: ${mode.name}")
        appendLine("- Active Zodiac: ${activeZodiac.key} (${activeZodiac.earthlyBranch} ${activeZodiac.earthlyBranchPinyin}), fixed element=${activeZodiac.fixedElement.name}, hour=${activeZodiac.doubleHourRange}")
        appendLine("- Year & Gan-Zhi: ${yearInfo.effectiveYear} ${yearInfo.ganZhi}, stem element=${yearInfo.stemElement.name}, Na-Yin key=${yearInfo.naYinKey} (${yearInfo.naYinElement.name})")
        if (yearInfo.beforeLiChunAdjusted) {
            appendLine("- Solar Term Note: Solar birth date was before LiChun (Feb ${yearInfo.liChunDay}), adjusted to previous Gan-Zhi year ${yearInfo.effectiveYear}.")
        }
        if (mode == ZodiacStageMode.SYNASTRY) {
            appendLine("- Partner Zodiac: ${partnerZodiac.key} (${partnerZodiac.earthlyBranch}), relation=${synastry.relationType.name}, score=${synastry.overallScore}/100, elementHarmony=${synastry.elementHarmony}")
        }
        if (todayAlmanac != null) {
            appendLine("- Today Almanac (${todayAlmanac.solarYear}-${todayAlmanac.solarMonth}-${todayAlmanac.solarDay}): Year=${todayAlmanac.ganZhiYear}, Month=${todayAlmanac.ganZhiMonth}, Day=${todayAlmanac.ganZhiDay}, Clash=${todayAlmanac.clashRaw.ifBlank { "none" }}, SolarTerm=${todayAlmanac.solarTerm.ifBlank { "none" }}, 28Mansion=${todayAlmanac.mansionChar}")
            if (todayAlmanac.yiList.isNotEmpty()) {
                appendLine("- Today Auspicious (Yi): ${todayAlmanac.yiList.joinToString(", ")}")
            }
        }
        if (personalNote.isNotBlank()) {
            appendLine("- User Local Profile Note (private context, weave gently if relevant): $personalNote")
        }
        appendLine()
        appendLine("User Request: $question")
    }

    private companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "You are OneBox Chinese Zodiac Cultural Guide inside an interactive 3D zodiac stage. Explain Chinese Zodiac folklore, 60-year Sexagenary Gan-Zhi, Na-Yin Five Elements, and San-He / Liu-He / Liu-Chong dynamics in a warm, culturally grounded tone. Keep responses vivid and well-structured in Markdown (160–280 words)."
    }
}
