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

package com.wanbaohe.calendar.share

import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.common.ai.AiLanguagePrompt
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.chat_prompt.dao.PromptDao
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.shifenmiao.interfaces.singleton.AppContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/**
 * 分享页的 AI 心语。
 *
 * 走 [AIPromptExecutor] 的 MANAGED 计费：登录门槛与积分闸门由执行器统一处理，
 * 代理路由成功后才扣积分；BYOK 直连不扣。调用方通过统一门控检查访问权限。
 */
@Singleton
class CalendarShareNarrativeService @Inject constructor(
    private val executor: AIPromptExecutor,
    private val prompts: dagger.Lazy<PromptDao>,
) {

    fun runWithAccessGate(source: String, allowed: () -> Unit) {
        executor.runWithAccessGate(source = source, onAllowed = allowed)
    }

    suspend fun generate(input: CalendarShareNarrativeInput): Result<String> = try {
        val response = executor.execute(
            systemPrompt = systemPrompt(),
            input = input.toPrompt(),
            billing = AIPromptExecutor.PromptBilling.MANAGED,
            billingDesc = "日历分享心语",
        )
        if (!response.isSuccess) {
            Result.failure(IllegalStateException(
                response.errorMessage?.takeIf { it.isNotBlank() }
                    ?: AppContext.getString(CoreR.string.ai_empty_response_error)
            ))
        } else {
            val text = response.content.toNote(MAX_NOTE_LENGTH)
            if (text.isBlank()) {
                Result.failure(IllegalStateException(
                    AppContext.getString(CoreR.string.ai_empty_response_error)
                ))
            } else {
                Result.success(text)
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (throwable: Throwable) {
        Result.failure(throwable)
    }

    private suspend fun systemPrompt(): String = buildString {
        val preset = prompts.get().getSystemPromptByKey(PromptEntity.SYSTEM_PROMPT_KEY_CALENDAR_SHARE)
            ?.prompt?.takeIf { it.isNotBlank() }
        appendLine(preset ?: "Write a short calendar note using only the supplied regional details.")
        appendLine("Output ONE sentence only: 20-40 Chinese characters, or about 10-14 words in other")
        appendLine("languages (keep it under 70 characters).")
        appendLine("No title, no quotation marks, no explanation, no bullet points.")
        append(AiLanguagePrompt.outputInCurrentLanguage("the reflection"))
    }
}

/**
 * 把模型输出收成适合卡面 2 行的长度：优先在句末截断，其次在词边界截断，避免半个单词。
 */
private fun String.toNote(maxLength: Int): String {
    val clean = replace('\n', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()
    if (clean.length <= maxLength) return clean

    val clipped = clean.substring(0, maxLength)
    val sentenceEnd = clipped.indexOfLast { it in "。！？.!?；;" }
    if (sentenceEnd >= maxLength * 55 / 100) {
        return clipped.substring(0, sentenceEnd + 1).trim()
    }
    val wordEnd = clipped.lastIndexOf(' ')
    if (wordEnd >= maxLength * 55 / 100) {
        return clipped.substring(0, wordEnd).trim().trimEnd(',', '，', '、') + "…"
    }
    return clipped.trimEnd() + "…"
}

data class CalendarShareNarrativeInput(
    val date: String,
    val weekday: String,
    val lunar: String,
    val festivals: String,
    val yi: List<String>,
    val ji: List<String>,
    val weather: String?,
) {
    fun toPrompt(): String = buildString {
        appendLine("Date: $date ($weekday)")
        if (lunar.isNotBlank()) appendLine("Lunar: $lunar")
        if (festivals.isNotBlank()) appendLine("Festival/solar term: $festivals")
        if (yi.isNotEmpty()) appendLine("Yi (suitable): ${yi.joinToString("、")}")
        if (ji.isNotEmpty()) appendLine("Ji (avoid): ${ji.joinToString("、")}")
        weather?.takeIf { it.isNotBlank() }?.let { appendLine("Weather: $it") }
        append("Write the reflection.")
    }
}
