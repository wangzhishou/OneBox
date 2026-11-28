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

package com.wanbaohe.dailywhisper.service

import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.common.ai.AiLanguagePrompt
import com.shifenmiao.common.robot.AssistantAvatarRegistry
import com.shifenmiao.common.robot.AssistantBubbleMessage
import com.shifenmiao.common.robot.AssistantTipContext
import com.shifenmiao.common.robot.AssistantTipProvider
import com.shifenmiao.common.robot.AssistantTipRegistry
import com.shifenmiao.common.robot.RobotMotion
import com.wanbaohe.dailywhisper.data.DailyWhisperRepository
import com.wanbaohe.dailywhisper.model.DailyWhisper
import com.wanbaohe.dailywhisper.model.WhisperMood
import java.util.Calendar
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI 每日物语生成与悬浮助手气泡联动服务。
 *
 * 复用项目统一的 [AIPromptExecutor]（支持 BYOK 直连与代理路由），
 * 生成时自动附带近期历史避免重复，让助手可以源源不断说出不同的贴心话语。
 */
@Singleton
class DailyWhisperService @Inject constructor(
    private val aiExecutor: AIPromptExecutor,
    private val repository: DailyWhisperRepository,
) {
    private var lastTipShownDateKey: String? = null

    /**
     * 将“每日物语”注册到悬浮助手气泡插件系统。
     * 当机器人在首页标题栏展开处于默认位置时，自动说出今日最新物语或时段问候，点击气泡直达每日物语模块。
     */
    fun registerRobotTipPlugin(onOpenDailyWhisper: () -> Unit) {
        AssistantTipRegistry.register(
            object : AssistantTipProvider {
                override val id: String = "daily_whisper_tip"
                override val priority: Int = 20

                override suspend fun produce(context: AssistantTipContext): AssistantBubbleMessage? {
                    if (!context.isAtDefaultPosition) return null
                    val todayKey = repository.todayDateKey()
                    if (lastTipShownDateKey == todayKey) return null
                    lastTipShownDateKey = todayKey

                    val todayWhisper = repository.latestToday()
                    val text = todayWhisper?.content ?: defaultTimeGreeting()
                    return AssistantBubbleMessage(
                        text = text,
                        durationMillis = 4200L,
                        motion = RobotMotion.Waving,
                        onClick = onOpenDailyWhisper,
                    )
                }
            }
        )
    }

    suspend fun generateWhisper(
        mood: WhisperMood,
        onDelta: (String) -> Unit = {},
    ): Result<DailyWhisper> {
        val recent = repository.recentContents(limit = 6)
        val input = buildString {
            append("Time of day: ").append(currentTimePeriodLabel()).append('\n')
            append("Mood style: ").append(mood.label).append('\n')
            append("Task: Say the one sentence you most want to share with the user right now.")
            if (recent.isNotEmpty()) {
                append("\nAvoid repeating or paraphrasing these recent lines:\n")
                recent.forEach { line -> append("- ").append(line).append('\n') }
            }
        }
        val systemPrompt = buildString {
            append("You are the user's friendly desktop companion inside OneBox. ")
            append(mood.promptHint).append(' ')
            append("Keep it concise (1 to 2 short sentences, under 45 Chinese characters or 25 English words). ")
            append("Output ONLY the sentence itself, with no quotes, no title, and no preamble.\n\n")
            append(AiLanguagePrompt.outputInCurrentLanguage("the sentence"))
        }

        val result = aiExecutor.executeStreaming(
            input = input,
            systemPrompt = systemPrompt,
            onDelta = onDelta,
        )
        if (!result.isSuccess) {
            return Result.failure(IllegalStateException(result.errorMessage.orEmpty().ifBlank { "AI 生成失败，请检查模型配置" }))
        }
        val cleanText = result.content.trim().trim('"', '“', '”', '「', '」')
        if (cleanText.isBlank()) {
            return Result.failure(IllegalStateException("AI 未返回有效内容"))
        }

        val whisper = DailyWhisper(
            id = UUID.randomUUID().toString(),
            dateKey = repository.todayDateKey(),
            timestamp = System.currentTimeMillis(),
            moodTag = mood.label,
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
        return when (hour) {
            in 5..10 -> "早安！今天想听我说句什么呢？"
            in 11..13 -> "午安，记得起身活动一下喝口水呀"
            in 14..17 -> "下午好，点我看看今天的 AI 物语 ✨"
            in 18..22 -> "忙完一天辛苦啦，来听句轻松的话吧"
            else -> "夜深了，早点休息，明天继续陪你 🌙"
        }
    }
}
