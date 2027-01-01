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

package com.wanbaohe.aiassistant.service

import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.common.ai.AiLanguagePrompt
import com.shifenmiao.common.ai.EditorAiPromptKey
import com.shifenmiao.common.ai.EditorAiPrompts
import com.shifenmiao.common.robot.AssistantAvatarRegistry
import com.shifenmiao.common.robot.AssistantBubbleMessage
import com.shifenmiao.common.robot.AssistantTipContext
import com.shifenmiao.common.robot.AssistantTipProvider
import com.shifenmiao.common.robot.AssistantTipRegistry
import com.shifenmiao.common.robot.RobotMotion
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.utils.appContext
import com.wanbaohe.aiassistant.data.DailyWhisperRepository
import com.wanbaohe.aiassistant.model.DailyWhisper
import com.wanbaohe.core.interfaces.calendar.CalendarRegionService
import com.wanbaohe.core.interfaces.calendar.RegionalCalendar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.wanbaohe.core.interfaces.profile.LocalPersonalProfileStore
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI 每日物语生成与悬浮助手气泡联动服务。
 *
 * 复用项目统一的 [AIPromptExecutor]（支持 BYOK 直连与代理路由），
 * 生成时自动附带近期历史避免重复，让助手在屏幕任意位置都可以说出不同的贴心话语。
 */
@Singleton
class DailyWhisperService @Inject constructor(
    private val aiExecutor: Lazy<AIPromptExecutor>,
    private val repository: DailyWhisperRepository,
    private val editorAiPrompts: Lazy<EditorAiPrompts>,
    private val personalProfileStore: Lazy<LocalPersonalProfileStore>,
    private val regions: Lazy<CalendarRegionService>,
) {
    private val RegionalCalendar.key get() = "$country:$chineseAlmanac"
    val calendarKeys get() = regions.get().calendars.map { it.key }

    /**
     * 将“每日物语”注册到悬浮助手气泡插件系统。
     * 只要机器人显示在屏幕上且未处于拖动/流式状态，均可自动说出今日最新物语或时段问候，点击气泡直达 AI 助手中心。
     */
    fun registerRobotTipPlugin(onOpenAssistantHub: () -> Unit): () -> Unit =
        AssistantTipRegistry.register(
            object : AssistantTipProvider {
                override val id: String = "daily_whisper_tip"
                override val priority: Int = 20

                override suspend fun produce(context: AssistantTipContext): AssistantBubbleMessage? {
                    if (!repository.tryMarkTipShownToday()) return null

                    val todayWhisper = repository.latestToday(calendarKeys.first())
                    val text = todayWhisper?.content ?: defaultTimeGreeting()
                    return AssistantBubbleMessage(
                        text = text,
                        durationMillis = 4200L,
                        motion = RobotMotion.Waving,
                        onClick = onOpenAssistantHub,
                    )
                }
            }
        )

    /** 复用全局 AI 准入闸门：BYOK 直连直接放行，自有代理未登录时自动引导登录 */
    fun runWithAccessGate(
        source: String,
        onAllowed: () -> Unit,
    ) {
        aiExecutor.get().runWithAccessGate(source = source, onAllowed = onAllowed)
    }

    suspend fun generateWhisper(
        onDelta: (String) -> Unit = {},
    ): Result<DailyWhisper> {
        val calendar = regions.get().calendars.first()
        val recent = repository.recentContents(calendar.key, limit = 6)
        val profile = withContext(Dispatchers.IO) { personalProfileStore.get().profile.value }
        val label = withContext(Dispatchers.Default) { regions.get().dayLabel(calendar, calendar.today) }
        val input = buildString {
            append("Time of day: ").append(currentTimePeriodLabel()).append('\n')
            label?.let {
                append("Today's local calendar event: ").append(it).append('\n')
            }
            if (profile.hasBirthDate) {
                append("User local context (subtle inspiration only, do NOT explicitly mention zodiac/horoscope/profile unless natural): born ")
                    .append("%04d-%02d-%02d".format(profile.birthYear, profile.birthMonth, profile.birthDay))
                    .append('\n')
            }
            if (profile.note.isNotBlank()) {
                append("User personal note (subtle context): ").append(profile.note.take(80)).append('\n')
            }
            append("Task: Say the one sentence you most want to share with the user right now.")
            if (recent.isNotEmpty()) {
                append("\nAvoid repeating or paraphrasing these recent lines:\n")
                recent.forEach { line -> append("- ").append(line).append('\n') }
            }
        }
        val systemPrompt = buildString {
            append(editorAiPrompts.get().get(EditorAiPromptKey.WHISPER))
            append("\n\n")
            append(AiLanguagePrompt.outputInCurrentLanguage("the sentence"))
        }

        val result = aiExecutor.get().executeStreaming(
            input = input,
            systemPrompt = systemPrompt,
            onDelta = onDelta,
            billingDesc = "daily_whisper",
        )
        if (!result.isSuccess) {
            return Result.failure(
                IllegalStateException(
                    result.errorMessage.orEmpty().ifBlank {
                        appContext.getString(CoreR.string.ai_whisper_error_config)
                    }
                )
            )
        }
        val cleanText = result.content.trim().trim('"', '“', '”', '「', '」')
        if (cleanText.isBlank()) {
            return Result.failure(
                IllegalStateException(appContext.getString(CoreR.string.ai_whisper_error_empty))
            )
        }

        val whisper = DailyWhisper(
            id = UUID.randomUUID().toString(),
            calendarKey = calendar.key,
            dateKey = repository.todayDateKey(),
            timestamp = System.currentTimeMillis(),
            moodTag = "",
            content = cleanText,
            avatarId = AssistantAvatarRegistry.activeRenderer.id,
        )
        repository.save(whisper)
        return Result.success(whisper)
    }

    private fun currentTimePeriodLabel(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..10 -> "Morning"
            in 11..13 -> "Noon"
            in 14..17 -> "Afternoon"
            in 18..22 -> "Evening"
            else -> "Late Night"
        }
    }

    private fun defaultTimeGreeting(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val resId = when (hour) {
            in 5..10 -> CoreR.string.ai_whisper_greeting_morning
            in 11..13 -> CoreR.string.ai_whisper_greeting_noon
            in 14..17 -> CoreR.string.ai_whisper_greeting_afternoon
            in 18..22 -> CoreR.string.ai_whisper_greeting_evening
            else -> CoreR.string.ai_whisper_greeting_night
        }
        return appContext.getString(resId)
    }
}
