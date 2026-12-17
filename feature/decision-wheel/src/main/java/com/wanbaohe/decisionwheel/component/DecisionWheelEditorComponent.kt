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

package com.wanbaohe.decisionwheel.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.ai.AIPromptExecutor
import com.shifenmiao.common.ai.AiLanguagePrompt
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.storage.TokenStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.decisionwheel.R
import com.wanbaohe.decisionwheel.data.WheelRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 转盘编辑页状态。
 *
 * 全程只改内存草稿，[save] 时一次性落库。
 */
@Immutable
data class WheelEditorUiState(
    val title: String = "",
    val options: List<WheelOption> = emptyList(),
    val loading: Boolean = true,
    val dirty: Boolean = false,
    val canSave: Boolean = false,
    /** AI 正在生成选项 */
    val aiGenerating: Boolean = false,
    /** AI 返回并解析出来的候选选项；为空表示还没生成或没解析出东西 */
    val aiSuggestions: List<String> = emptyList(),
    /** 上次生成失败的原因；null 表示没失败 */
    val aiError: String? = null
)

class DecisionWheelEditorComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted private val wheelId: String,
    @Assisted private val onGoBack: () -> Unit,
    @Assisted("onOpenAiAssistant") private val onOpenAiAssistant: (String) -> Unit,
    private val repository: WheelRepository,
    private val aiPromptExecutor: AIPromptExecutor,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(WheelEditorUiState())
    val uiState = _uiState.asStateFlow()

    /** 最近一次删除，供 Snackbar 撤销 */
    private var lastRemoved: Pair<Int, WheelOption>? = null

    private var original: DecisionWheel? = null

    init {
        componentScope.launch {
            val wheel = repository.getWheelById(wheelId)
            original = wheel
            _uiState.update {
                WheelEditorUiState(
                    title = wheel?.title.orEmpty(),
                    options = wheel?.options.orEmpty(),
                    loading = false,
                    dirty = false,
                    canSave = wheel != null && wheel.title.isNotBlank() && wheel.options.size >= 2
                )
            }
        }
    }

    fun updateTitle(title: String) {
        _uiState.update { it.copy(title = title, dirty = true).validated() }
    }

    fun addOption(name: String) {
        addOptionsBatch(listOf(name))
    }

    /**
     * 批量添加选项（支持换行或逗号粘贴）。
     */
    fun addOptionsFromText(rawText: String): Int {
        val names = rawText
            .replace("\r", "\n")
            .split('\n', ',', '，')
            .map { it.trim().take(MAX_OPTION_LENGTH) }
            .filter { it.isNotBlank() }
        if (names.isEmpty()) return 0
        return addOptionsBatch(names)
    }

    private fun addOptionsBatch(names: List<String>): Int {
        val cleaned = names.map { it.trim() }.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return 0

        val current = _uiState.value.options.toMutableList()
        val baseColor = current.firstOrNull { it.color != Color.Unspecified }?.color
            ?: ColorGenerator.generateSegmentBackgrounds(Color(0xFFA3B7F6), 1).first()
        val palette = ColorGenerator.generateSegmentBackgrounds(
            baseColor = baseColor,
            count = current.size + cleaned.size
        )

        cleaned.forEach { name ->
            val used = current.map { it.color }.toSet()
            val color = palette.firstOrNull { c ->
                used.none { u -> closeEnough(u, c) }
            } ?: palette.getOrNull(current.size) ?: baseColor
            current.add(WheelOption(name = name, color = color))
        }

        _uiState.update {
            it.copy(options = current, dirty = true).validated()
        }
        return cleaned.size
    }

    fun renameOption(optionId: String, name: String) {
        if (name.isBlank()) return
        _uiState.update {
            it.copy(
                options = it.options.map { o -> if (o.id == optionId) o.copy(name = name.trim()) else o },
                dirty = true
            )
        }
    }

    fun setWeight(optionId: String, weight: Float) {
        _uiState.update {
            it.copy(
                options = it.options.map { o ->
                    if (o.id == optionId) o.copy(weight = weight.coerceIn(0.25f, 10f)) else o
                },
                dirty = true
            )
        }
    }

    fun setOptionColor(optionId: String, color: Color) {
        _uiState.update {
            it.copy(
                options = it.options.map { o -> if (o.id == optionId) o.copy(color = color) else o },
                dirty = true
            )
        }
    }

    fun setOptionEnabled(optionId: String, enabled: Boolean) {
        _uiState.update {
            it.copy(
                options = it.options.map { o ->
                    if (o.id == optionId) o.copy(enabled = enabled) else o
                },
                dirty = true
            )
        }
    }

    fun restoreAllOptions() {
        if (_uiState.value.options.none { !it.enabled }) return
        _uiState.update {
            it.copy(
                options = it.options.map { o -> if (o.enabled) o else o.copy(enabled = true) },
                dirty = true
            )
        }
    }

    fun removeOption(optionId: String): Boolean {
        val current = _uiState.value.options
        if (current.size <= 2) return false
        val index = current.indexOfFirst { it.id == optionId }
        if (index < 0) return false
        lastRemoved = index to current[index]
        _uiState.update {
            it.copy(options = current.filterNot { o -> o.id == optionId }, dirty = true).validated()
        }
        return true
    }

    fun undoRemove() {
        val (index, option) = lastRemoved ?: return
        lastRemoved = null
        _uiState.update {
            val restored = it.options.toMutableList().apply {
                add(index.coerceIn(0, size), option)
            }
            it.copy(options = restored, dirty = true).validated()
        }
    }

    fun consumeUndo() {
        lastRemoved = null
    }

    fun moveOption(from: Int, to: Int) {
        val current = _uiState.value.options
        if (from !in current.indices || to !in current.indices) return
        _uiState.update {
            val moved = current.toMutableList().apply { add(to, removeAt(from)) }
            it.copy(options = moved, dirty = true)
        }
    }

    fun applyPalette(baseColor: Color) {
        val current = _uiState.value.options
        if (current.isEmpty()) return
        val backgrounds = ColorGenerator.generateSegmentBackgrounds(
            baseColor = baseColor,
            count = current.size
        )
        _uiState.update {
            it.copy(
                options = current.mapIndexed { i, o ->
                    o.copy(color = backgrounds.getOrNull(i) ?: o.color)
                },
                dirty = true
            )
        }
    }

    // ─── AI 生成选项 ────────────────────────────────────────────────────────

    fun prepareAiCreate(onReady: () -> Unit) {
        aiPromptExecutor.runWithAccessGate(source = AI_CREATE_SOURCE, onAllowed = onReady)
    }

    fun requestAiOptions(input: String) {
        val prompt = input.trim()
        if (prompt.isBlank() || _uiState.value.aiGenerating) return
        aiPromptExecutor.runWithAccessGate(source = AI_CREATE_SOURCE) {
            generateAiOptions(prompt)
        }
    }

    private fun generateAiOptions(prompt: String) {
        componentScope.launch {
            _uiState.update {
                it.copy(aiGenerating = true, aiError = null, aiSuggestions = emptyList())
            }
            val result = aiPromptExecutor.execute(
                input = prompt,
                systemPrompt = aiSystemPrompt(),
                billingDesc = AppContext.getString(R.string.ai_create_options),
            )
            if (result.isBlocked) {
                _uiState.update { it.copy(aiGenerating = false) }
                showAiBlocked(result.errorMessage)
                return@launch
            }
            val names = parseOptionNames(result.content)
            _uiState.update {
                it.copy(
                    aiGenerating = false,
                    aiSuggestions = names,
                    aiError = if (names.isEmpty()) {
                        result.errorMessage?.takeIf { msg -> msg.isNotBlank() }
                            ?: "empty result"
                    } else null
                )
            }
        }
    }

    private fun showAiBlocked(message: String?) {
        val fallback = ActionUtils.getString(com.shifenmiao.core.R.string.no_points)
        ActionUtils.showToast(message?.takeIf { it.isNotBlank() } ?: fallback)
        if (!TokenStorage.isLogin()) return
        AppEventBus.emit(
            MainClickEvent(
                from = MainClickEventFrom.DECISION_WHEEL,
                type = MainShowType.BUY_COFFEE,
            )
        )
    }

    fun applyAiSuggestions() {
        val names = _uiState.value.aiSuggestions
        if (names.isEmpty()) return
        addOptionsBatch(names)
        clearAiState()
    }

    fun openAiAssistant() {
        val title = _uiState.value.title.ifBlank {
            AppContext.getString(R.string.ai_assistant_fallback_topic)
        }
        val existing = _uiState.value.options
            .takeIf { it.isNotEmpty() }
            ?.joinToString("、") { it.name }
            ?: AppContext.getString(R.string.ai_assistant_no_options)
        val template = AppContext.getString(R.string.ai_assistant_filler)
        onOpenAiAssistant(String.format(java.util.Locale.getDefault(), template, title, existing))
    }

    fun clearAiState() {
        _uiState.update {
            it.copy(aiGenerating = false, aiSuggestions = emptyList(), aiError = null)
        }
    }

    fun save() {
        val state = _uiState.value
        if (!state.canSave) return
        componentScope.launch {
            val base = original ?: return@launch
            repository.updateWheel(
                base.copy(title = state.title.trim(), options = state.options)
            )
            _uiState.update { it.copy(dirty = false) }
            onGoBack()
        }
    }

    fun goBack() = onGoBack()

    private fun WheelEditorUiState.validated(): WheelEditorUiState = copy(
        canSave = title.isNotBlank() && options.size >= 2
    )

    private fun closeEnough(a: Color, b: Color): Boolean =
        kotlin.math.abs(a.red - b.red) < 0.01f &&
            kotlin.math.abs(a.green - b.green) < 0.01f &&
            kotlin.math.abs(a.blue - b.blue) < 0.01f

    private fun parseOptionNames(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()

        val parsed = linkedSetOf<String>()
        raw.replace("\r", "\n").split("\n").forEach { line ->
            var text = line.trim().trim('`')
            text = text.replaceFirst(LIST_PREFIX, "")
            text = text.trim()
                .trim('"', '“', '”', '「', '」', '\'', ',', '，', '。', '：', ':')
                .take(MAX_OPTION_LENGTH)
            if (text.isNotBlank()) parsed.add(text)
        }

        if (parsed.size == 1) {
            val single = parsed.first()
            if (single.contains("，") || single.contains(",")) {
                parsed.clear()
                single.split("，", ",").forEach { part ->
                    val cleaned = part.trim().trim('、', '。', '"', ' ').take(MAX_OPTION_LENGTH)
                    if (cleaned.isNotBlank()) parsed.add(cleaned)
                }
            }
        }

        return parsed.take(MAX_AI_OPTIONS)
    }

    companion object {
        private const val MAX_AI_OPTIONS = 20
        private const val MAX_OPTION_LENGTH = 24
        private const val AI_CREATE_SOURCE = "decision_wheel_ai_create"

        private val LIST_PREFIX = Regex("^([0-9]{1,2}\\s*[.、)．:]\\s*|[-•*·]\\s*)")

        private fun aiSystemPrompt(): String = """
You generate candidate options for a decision wheel. The user describes a scenario; you only supply the candidate options.
Requirements:
1. One option per line. No numbering, no quotes, no Markdown, no explanations.
2. Give 6-12 options that are clearly distinct from each other, each kept short (at most ~8 characters in Chinese, or 2-4 words in other languages).
3. Output only the options themselves, nothing else.

${AiLanguagePrompt.outputInCurrentLanguage("the options")}
""".trimIndent()
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            wheelId: String,
            onGoBack: () -> Unit,
            @Assisted("onOpenAiAssistant") onOpenAiAssistant: (String) -> Unit
        ): DecisionWheelEditorComponent
    }
}
