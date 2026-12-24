package com.wanbaohe.constellation.ai

import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.common.ai.AiLanguagePrompt
import com.shifenmiao.database.chat_prompt.dao.PromptDao
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.wanbaohe.constellation.model.AiDirectorCue
import com.wanbaohe.core.interfaces.calendar.DailyAlmanacSnapshot
import com.wanbaohe.core.interfaces.constellation.BirthSkyProfile
import com.wanbaohe.core.interfaces.constellation.ConstellationService
import com.wanbaohe.core.interfaces.constellation.ConstellationStageMode
import com.wanbaohe.core.interfaces.constellation.MansionProfile
import com.wanbaohe.core.interfaces.constellation.SkySystem
import com.wanbaohe.core.interfaces.constellation.SynastryReport
import com.wanbaohe.core.interfaces.constellation.ZodiacProfile
import com.wanbaohe.interfaces.ai.AiReadingHistoryRecord
import com.wanbaohe.interfaces.ai.AiReadingHistoryRecorder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/**
 * 星座 3D 舞台页内 AI 星语解读服务：
 * 统一走 [AIPromptExecutor] 的 MANAGED 计费与门控闭环（直连/端侧自动放行，代理自动走登录/核验/积分），
 * 并内嵌 [ConstellationAiDirector] 实时把 AI 叙述转化为 3D 星空运镜、光年纵深、星云情绪与主星聚光指令，
 * 解读完成后通过 [AiReadingHistoryRecorder] 自动归档到「AI 历史中心」。
 */
@Singleton
class ConstellationAiService @Inject constructor(
    private val executor: AIPromptExecutor,
    private val constellationService: ConstellationService,
    private val promptDao: PromptDao,
    private val historyRecorder: AiReadingHistoryRecorder,
) {
    fun runWithAccessGate(source: String, onAllowed: () -> Unit) {
        executor.runWithAccessGate(source = source, mode = AIPromptExecutor.EngineMode.DEFAULT, onAllowed = onAllowed)
    }

    suspend fun streamReading(
        question: String,
        skySystem: SkySystem,
        mode: ConstellationStageMode,
        activeSign: ZodiacProfile,
        partnerSign: ZodiacProfile,
        activeMansion: MansionProfile,
        birthSky: BirthSkyProfile,
        synastry: SynastryReport,
        showingLiveTransit: Boolean = false,
        liveSky: BirthSkyProfile? = null,
        todayAlmanac: DailyAlmanacSnapshot? = null,
        personalNote: String = "",
        historyTitle: String = "",
        onCleanText: (String) -> Unit,
        onDirectorCue: (AiDirectorCue) -> Unit,
    ): Result<String> = try {
        val director = ConstellationAiDirector(activeSign)
        val systemPrompt = buildSystemPrompt(mode, skySystem)
        val userInput = buildUserInput(
            question = question,
            skySystem = skySystem,
            mode = mode,
            activeSign = activeSign,
            partnerSign = partnerSign,
            activeMansion = activeMansion,
            birthSky = birthSky,
            synastry = synastry,
            showingLiveTransit = showingLiveTransit,
            liveSky = liveSky,
            todayAlmanac = todayAlmanac,
            personalNote = personalNote,
        )

        val result = executor.executeStreaming(
            input = userInput,
            systemPrompt = systemPrompt,
            engineMode = AIPromptExecutor.EngineMode.DEFAULT,
            billing = AIPromptExecutor.PromptBilling.MANAGED,
            billingDesc = "constellation_3d_ai_oracle",
            onDelta = { rawAccumulated ->
                val parsed = director.processAccumulated(rawAccumulated)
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
                    title = historyTitle.ifBlank { "${activeSign.symbol} ${activeSign.key}" },
                    question = question.ifBlank { historyTitle.ifBlank { "${activeSign.symbol} ${activeSign.key}" } },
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

    private suspend fun buildSystemPrompt(mode: ConstellationStageMode, skySystem: SkySystem): String {
        val basePrompt = promptDao.getSystemPromptByKey(PromptEntity.SYSTEM_PROMPT_KEY_CONSTELLATION_ORACLE)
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
            appendLine("You can live-direct the user's 3D starfield behind this card by inserting 2 to 3 inline cue tags naturally inside your response (they are auto-hidden from the user):")
            appendLine("- [SCENE:focus_star=0] -> spotlight the primary alpha star with a golden halo")
            appendLine("- [SCENE:depth=0.92] -> expand stars into real 3D light-year depth parallax with a cinematic side sweep (great when mentioning light-years or perspective)")
            appendLine("- [SCENE:mood=fire|calm|mystic|gold|electric] -> morph the 3D nebula color atmosphere")
            if (mode == ConstellationStageMode.SYNASTRY) {
                appendLine("- [SCENE:synastry_pulse] -> send a gravitational resonance wave across the dual-constellation particle bridge")
            } else {
                appendLine("- [SCENE:burst] -> radiate a subtle stardust burst from the constellation")
            }
            if (mode == ConstellationStageMode.ZODIAC_RING) {
                appendLine("- [SCENE:orbit_ring] -> highlight the 360° holographic zodiac astrolabe ring")
            }
            if (skySystem == SkySystem.EASTERN_MANSIONS) {
                appendLine("The user is currently viewing the Chinese 28 Mansions sky overlay; weave both the Eastern Mansion symbolism and Western sky context gracefully.")
            }
            appendLine("Place cues right at the moment your text mentions that star, depth, emotion, or synergy. Never explain the tag syntax to the user.")
        }.trimEnd()
    }

    private fun buildUserInput(
        question: String,
        skySystem: SkySystem,
        mode: ConstellationStageMode,
        activeSign: ZodiacProfile,
        partnerSign: ZodiacProfile,
        activeMansion: MansionProfile,
        birthSky: BirthSkyProfile,
        synastry: SynastryReport,
        showingLiveTransit: Boolean,
        liveSky: BirthSkyProfile?,
        todayAlmanac: DailyAlmanacSnapshot?,
        personalNote: String,
    ): String {
        val moonSign = constellationService.zodiacByIndex(birthSky.moonSignIndex)
        val risingSign = constellationService.zodiacByIndex(birthSky.risingSignIndex)
        val starList = activeSign.stars.joinToString(", ") {
            "${it.nameZh}/${it.nameEn} (${it.distanceLy} ly, ${it.spectralClass})"
        }
        return buildString {
            appendLine("Stage Mode: ${mode.name} | Sky System: ${skySystem.name} | Ring View: ${if (showingLiveTransit) "LIVE_TRANSIT" else "BIRTH_SKY"}")
            appendLine("Active Zodiac: ${activeSign.symbol} ${activeSign.key} (${activeSign.element.name}, ${activeSign.modality.name}, ruler=${activeSign.rulingPlanetKey})")
            appendLine("Real 3D Stars: $starList")
            appendLine("Active Eastern Mansion: ${activeMansion.charZh}宿 (${activeMansion.pinyin}, ${activeMansion.symbol.name}, ${activeMansion.determinantStarZh}/${activeMansion.determinantStarEn}, ${activeMansion.distanceLy} ly)")
            appendLine("Birth Sky: ${birthSky.year}-${birthSky.month}-${birthSky.day} ${birthSky.hour}:00 -> Sun=${constellationService.zodiacByIndex(birthSky.sunSignIndex).key}, Moon≈${moonSign.key}, Rising≈${risingSign.key}")
            if (liveSky != null) {
                val nowSun = constellationService.zodiacByIndex(liveSky.sunSignIndex)
                val nowMoon = constellationService.zodiacByIndex(liveSky.moonSignIndex)
                appendLine("Current Transit Sky (${liveSky.year}-${liveSky.month}-${liveSky.day} ${liveSky.hour}:00): Sun in ${nowSun.key}, Moon in ${nowMoon.key}")
            }
            if (todayAlmanac != null) {
                appendLine("Today Almanac: ${todayAlmanac.ganZhiYear} ${todayAlmanac.ganZhiDay}, SolarTerm=${todayAlmanac.solarTerm.ifBlank { "none" }}, Duty Mansion=${todayAlmanac.mansionChar}宿")
            }
            if (mode == ConstellationStageMode.SYNASTRY) {
                appendLine("Synastry Partner: ${partnerSign.symbol} ${partnerSign.key} (${partnerSign.element.name}) | Aspect=${synastry.aspectDegrees}° (${synastry.harmonicType}) | Overall=${synastry.overallScore}/100, Chemistry=${synastry.chemistryScore}, Comm=${synastry.communicationScore}, Emotion=${synastry.emotionalScore}")
            }
            if (personalNote.isNotBlank()) {
                appendLine("User Local Profile Note (private context, weave gently if relevant): $personalNote")
            }
            appendLine("User Request: ${question.ifBlank { "Give an inspiring deep reading for my current 3D constellation stage." }}")
        }.trimEnd()
    }

    private companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "You are OneBox Star Oracle, a poetic yet grounded astronomy and astrology guide inside an interactive 3D celestial observatory. Blend real astronomical facts with insightful reflection and Eastern 28 Mansions symbolism when relevant. Keep answers vivid, structured in Markdown, and concise (180–320 words)."
    }
}
