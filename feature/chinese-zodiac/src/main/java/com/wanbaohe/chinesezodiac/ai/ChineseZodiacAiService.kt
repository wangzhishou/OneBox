package com.wanbaohe.chinesezodiac.ai

import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.common.ai.AiLanguagePrompt
import com.wanbaohe.chinesezodiac.model.ZodiacAiDirectorCue
import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacProfile
import com.wanbaohe.core.interfaces.chinesezodiac.SexagenaryYearInfo
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacStageMode
import com.wanbaohe.core.interfaces.chinesezodiac.ZodiacSynastryReport
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/**
 * 十二生肖 3D 舞台 AI 文化与合盘解读服务：
 * 统一走 [AIPromptExecutor] 的 MANAGED 计费与门控闭环（端侧/BYOK 自动放行，代理自动门控），
 * 并内嵌 [ChineseZodiacAiDirector] 在流式解读时实时驱动 3D 萌兽与干支浑天罗盘特效。
 */
@Singleton
class ChineseZodiacAiService @Inject constructor(
    private val executor: AIPromptExecutor,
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
            onCleanText(finalParsed.cleanText)
            finalParsed.newCues.forEach(onDirectorCue)
            Result.success(finalParsed.cleanText.trim())
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (t: Throwable) {
        Result.failure(t)
    }

    private fun buildSystemPrompt(mode: ZodiacStageMode): String {
        val langRule = AiLanguagePrompt.outputInCurrentLanguage("all user-visible text")
        return buildString {
            appendLine("You are OneBox Chinese Zodiac Cultural Guide inside an interactive 3D Celestial Sexagenary Astrolabe stage.")
            appendLine(langRule)
            appendLine("Explain Chinese Zodiac folklore, 60-year Sexagenary Gan-Zhi (Heavenly Stems & Earthly Branches), Na-Yin Five Elements, and San-He / Liu-He / Liu-Chong dynamics in a warm, insightful, playful yet culturally grounded tone.")
            appendLine("Keep responses vivid and well-structured (160–280 words). Avoid fatalistic superstition; frame insights as cultural symbolism and self-reflection.")
            appendLine()
            appendLine("3D STAGE DIRECTOR PROTOCOL:")
            appendLine("You can trigger 2 to 3 live 3D effects on the cute zodiac figurine & astrolabe behind this panel by inserting inline cue tags (auto-hidden from user):")
            appendLine("- [SCENE:spin] -> perform a celebratory 360-degree showcase spin of the 3D mascot")
            appendLine("- [SCENE:cheer] -> make the cute 3D mascot bounce happily with pentatonic chimes")
            appendLine("- [SCENE:burst] -> trigger a Five-Element energy particle burst")
            if (mode == ZodiacStageMode.RELATIONS || mode == ZodiacStageMode.STAGE) {
                appendLine("- [SCENE:pulse_relations] -> highlight the 3D San-He / Liu-He / Liu-Chong energy array")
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
        appendLine()
        appendLine("User Request: $question")
    }
}
