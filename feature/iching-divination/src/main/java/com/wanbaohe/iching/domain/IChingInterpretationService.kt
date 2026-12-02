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

package com.wanbaohe.iching.domain

import android.content.Context
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.common.ai.AIPromptResult
import com.shifenmiao.common.ai.AiLanguagePrompt
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.database.chat_prompt.dao.PromptDao
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.wanbaohe.iching.R
import com.wanbaohe.iching.model.DivinationResult
import com.wanbaohe.iching.model.InterpretationStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class IChingInterpretationService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val executor: AIPromptExecutor,
    private val promptDao: PromptDao,
    private val textLibrary: IChingTextLibrary,
) {
    /**
     * 流式生成 AI 解读:[onDelta] 逐段回调累计全文快照供 UI 流式展示,
     * 结束后返回完整内容(成功时)。
     */
    suspend fun interpret(
        result: DivinationResult,
        style: InterpretationStyle = InterpretationStyle.CLASSICAL,
        onDelta: (String) -> Unit = {},
        onReasoningDelta: (String) -> Unit = {},
    ): Result<String> = try {
        Result.success(
            run {
                val input = buildInput(result)
                val response = executor.executeStreaming(
                    systemPrompt = systemPrompt(style),
                    input = input,
                    onDelta = onDelta,
                    onReasoningDelta = onReasoningDelta,
                    // 本 Service 自己按 chargePoints() 扣费,避免重复扣
                    billing = AIPromptExecutor.PromptBilling.EXTERNAL,
                )
                check(response.isSuccess && response.content.isNotBlank()) {
                    response.errorMessage?.takeIf(String::isNotBlank)
                        ?: context.getString(R.string.iching_ai_error)
                }
                chargePoints(response, input)
                response.content.trim()
            }
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (throwable: Throwable) {
        Result.failure(throwable)
    }

    /**
     * 解读请求输入文本(请求体、积分预估与追问上下文共用,保持一致口径)。
     * 语言跟随当前资源 locale;附上卦辞与动爻爻辞原文,让解读有所依据。
     */
    fun buildInput(result: DivinationResult): String =
        if (textLibrary.isChinese) buildInputZh(result) else buildInputEn(result)

    private fun buildInputZh(result: DivinationResult): String {
        val primary = textLibrary.hexagram(result.primary.number)
        val changing = result.changingLineNumbers
        val changingText = changing.mapNotNull { pos ->
            primary.lines.getOrNull(pos - 1)?.takeIf(String::isNotBlank)?.let { "第${pos}爻:$it" }
        }.joinToString("；")
        val changedText = result.changed?.let {
            val changed = textLibrary.hexagram(it.number)
            buildString {
                append("变卦:第${it.number}卦 ${changed.name}")
                if (changed.judgment.isNotBlank()) append("(卦辞:${changed.judgment})")
            }
        } ?: "无动爻,以本卦卦辞为准"
        return buildString {
            appendLine("所问:${result.question.ifBlank { "未指定具体事项" }}")
            appendLine("本卦:第${result.primary.number}卦 ${primary.name}")
            appendLine("上卦:${textLibrary.trigramName(result.primary.upperTrigramCode)};下卦:${textLibrary.trigramName(result.primary.lowerTrigramCode)}")
            if (primary.judgment.isNotBlank()) appendLine("卦辞:${primary.judgment}")
            appendLine("爻值(自下而上):${result.lines.joinToString(",") { it.value.toString() }}")
            appendLine("动爻:${changing.joinToString("、").ifBlank { "无" }}${if (changingText.isNotBlank()) "($changingText)" else ""}")
            append(changedText)
        }.trimEnd()
    }

    private fun buildInputEn(result: DivinationResult): String {
        val primary = textLibrary.hexagram(result.primary.number)
        val changing = result.changingLineNumbers
        val changingText = changing.mapNotNull { pos ->
            primary.lines.getOrNull(pos - 1)?.takeIf(String::isNotBlank)?.let { "line $pos: $it" }
        }.joinToString("; ")
        val changedText = result.changed?.let {
            val changed = textLibrary.hexagram(it.number)
            buildString {
                append("Changed hexagram: #${it.number} ${changed.name}")
                if (changed.judgment.isNotBlank()) append(" (judgment: ${changed.judgment})")
            }
        } ?: "No changing lines; read the judgment of the primary hexagram"
        return buildString {
            appendLine("Question: ${result.question.ifBlank { "Not specified" }}")
            appendLine("Primary hexagram: #${result.primary.number} ${primary.name}")
            appendLine("Upper trigram: ${textLibrary.trigramName(result.primary.upperTrigramCode)}; Lower trigram: ${textLibrary.trigramName(result.primary.lowerTrigramCode)}")
            if (primary.judgment.isNotBlank()) appendLine("Judgment: ${primary.judgment}")
            appendLine("Line values (bottom to top): ${result.lines.joinToString(",") { it.value.toString() }}")
            appendLine("Changing lines: ${changing.joinToString(", ").ifBlank { "none" }}${if (changingText.isNotBlank()) " ($changingText)" else ""}")
            append(changedText)
        }.trimEnd()
    }

    /**
     * 代理路由(我方服务器引擎)按量扣积分;BYOK 直连不扣。
     * 接口带 usage 时按 totalTokens,否则按输入+输出文本估算。失败不扣(此处只在成功后调用)。
     */
    private fun chargePoints(response: AIPromptResult, input: String) {
        if (!response.isProxyRoute) return
        val tokens = response.totalTokens.takeIf { it > 0 }
            ?: (StringUtils.calculateTokens(input) + StringUtils.calculateTokens(response.content))
        if (tokens <= 0) return
        runCatching {
            BaseUtils.consumePoints(
                degree = BaseUtils.tokenToPoints(tokens),
                desc = context.getString(R.string.iching_ai_title),
                source = response.engineName.ifBlank { "iching" },
            )
        }
    }

    /**
     * 优先读「系统提示词管理」中的预置提示词,取不到时按应用语言回退到内置默认值。
     * 无论走预置还是回退，非中文界面均统一追加界面语言指令，避免 14 种非中英语言用户在未填问题时拿到英文。
     */
    private suspend fun systemPrompt(style: InterpretationStyle): String {
        val base = promptDao.getSystemPromptByKey(PromptEntity.SYSTEM_PROMPT_KEY_ICHING_INTERPRETATION)
            ?.prompt
            ?.trim()
            ?.takeIf(String::isNotBlank)
            ?: if (textLibrary.isChinese) DEFAULT_SYSTEM_PROMPT else DEFAULT_SYSTEM_PROMPT_EN

        val styleAddon = styleInstruction(style, textLibrary.isChinese)
        return buildString {
            append(base)
            if (styleAddon.isNotBlank()) {
                append("\n\n")
                append(styleAddon)
            }
            if (!textLibrary.isChinese) {
                append("\n\n")
                append(
                    AiLanguagePrompt.outputInCurrentLanguage(
                        "the interpretation and its Markdown section headings"
                    )
                )
            }
        }
    }

    private fun styleInstruction(style: InterpretationStyle, isChinese: Boolean): String =
        when (style) {
            InterpretationStyle.CLASSICAL -> ""
            InterpretationStyle.MODERN -> if (isChinese) {
                "风格要求（现代建议）：弱化古文堆砌，用现代心理学与现实生活语言解读卦象意象，开头先用一句加粗的话点出核心洞察，再分小节给出温暖、接地气的处境分析与心态建议。"
            } else {
                "Style preference (Modern Advice): Translate the classical imagery into clear modern psychology and practical life reflection. Open with one bold takeaway sentence, then offer warm, grounded insight in each section."
            }
            InterpretationStyle.ACTION -> if (isChinese) {
                "风格要求（简明决策）：以高效决策为主，开头直接给出「核心判断」与 3 条可执行的「宜 / 忌」清单（使用无序列表），其余小节各浓缩为 1~2 句要点，直截了当不绕弯。"
            } else {
                "Style preference (Action Checklist): Focus on crisp decision-making. Start with a bold core verdict and 3 concrete Do / Avoid bullet points, then keep each remaining section to 1–2 direct sentences."
            }
        }

    private companion object {
        const val DEFAULT_SYSTEM_PROMPT = """你是一位严谨、温和的《易经》文化解读助手。请基于用户所问事项、本卦和变爻,用简体中文给出参考性解读,输出 Markdown 格式,依次包含"卦象总述""事业""感情""财运""健康"小节,各部分简洁清晰、紧扣所问。不得声称能预测确定未来,不得替代医疗、法律或投资专业意见。"""

        const val DEFAULT_SYSTEM_PROMPT_EN = """You are a rigorous and gentle I Ching cultural interpretation assistant. Based on the user's question, the primary hexagram, and the changing lines, give a reference interpretation in Markdown, with the sections "Overview", "Career", "Relationships", "Finances", and "Health" — each concise, clear, and tied to the question. Never claim to predict a certain future, and never replace professional medical, legal, or investment advice."""
    }
}
