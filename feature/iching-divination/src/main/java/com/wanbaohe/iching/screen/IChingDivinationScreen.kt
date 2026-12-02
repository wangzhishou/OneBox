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

package com.wanbaohe.iching.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.TaijiBagua
import com.t8rin.imagetoolbox.core.resources.icons.VolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.VolumeUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.base.ui.StreamingMarkdownContent
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.text.ReasoningCollapseSection
import com.wanbaohe.iching.R
import com.wanbaohe.iching.component.CastingStage
import com.wanbaohe.iching.component.IChingDivinationComponent
import com.wanbaohe.iching.component.IChingPage
import com.wanbaohe.iching.component.IChingUiState
import com.wanbaohe.iching.domain.HexagramText
import com.wanbaohe.iching.model.DivinationResult
import com.wanbaohe.iching.model.HexagramInfo
import com.wanbaohe.iching.model.HexagramLine
import com.wanbaohe.iching.model.InterpretationStyle
import com.wanbaohe.iching.ui.AncientCoin
import com.wanbaohe.iching.ui.CoinEmblem
import com.wanbaohe.iching.ui.StaticCoinTripleRow
import com.wanbaohe.iching.ui.TossingCoinStage

@Composable
fun IChingDivinationScreen(component: IChingDivinationComponent) {
    val state by component.uiState.collectAsState()
    val soundEnabled by component.soundEnabled.collectAsState()
    val context = LocalContext.current
    val copiedToast = stringResource(R.string.iching_copied)

    val title = when (state.page) {
        IChingPage.RESULT -> stringResource(R.string.iching_result_title)
        IChingPage.CAST -> when (state.stage) {
            is CastingStage.Tossing, is CastingStage.Casting -> stringResource(R.string.iching_casting_title)
            else -> stringResource(R.string.iching_cast_title)
        }
    }

    BaseScreen(
        title = title,
        onGoBack = component::back,
        actions = {
            EnhancedIconButton(
                onClick = component::toggleSound,
                containerColor = Color.Transparent,
                enableAutoShadowAndBorder = false,
            ) {
                Icon(
                    imageVector = if (soundEnabled) Icons.Outlined.VolumeUp else Icons.Outlined.VolumeOff,
                    contentDescription = stringResource(
                        if (soundEnabled) R.string.iching_sound_on else R.string.iching_sound_off
                    ),
                )
            }
            EnhancedIconButton(
                onClick = component::navigateToHistory,
                enabled = state.stage !is CastingStage.Tossing && !state.isQuickCasting,
                containerColor = Color.Transparent,
                enableAutoShadowAndBorder = false,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = stringResource(R.string.iching_history_title),
                )
            }
        },
        supportGlassEffect = true,
    ) {
        Crossfade(targetState = state.page, animationSpec = tween(250), label = "iching_page") { page ->
            when (page) {
                IChingPage.CAST -> CastContent(
                    state = state,
                    onQuestionChange = component::setQuestion,
                    onQuestionFocusChange = component::setQuestionFocused,
                    onCast = component::startCasting,
                    onQuickCast = component::quickCastAll,
                    onEditQuestion = component::editQuestion,
                )
                IChingPage.RESULT -> state.result?.let { result ->
                    ResultContent(
                        state = state,
                        result = result,
                        localeTag = component.currentLocaleTag,
                        hexagramText = component::hexagramText,
                        trigramName = component::trigramName,
                        onSelectStyle = component::selectStyle,
                        onGenerateAI = component::generateAIInterpretation,
                        onCopy = {
                            val text = component.buildShareText(result, state.aiContent)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("iching", text))
                            Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                        },
                        onShareCard = component::shareAsCard,
                        onAskFollowUp = component::askFollowUp,
                        onReset = component::reset,
                    )
                }
            }
        }
    }
}

@Composable
private fun CastContent(
    state: IChingUiState,
    onQuestionChange: (String) -> Unit,
    onQuestionFocusChange: (Boolean) -> Unit,
    onCast: () -> Unit,
    onQuickCast: () -> Unit,
    onEditQuestion: () -> Unit,
) {
    AnimatedContent(targetState = state.stage, label = "casting_stage") { stage ->
        when (stage) {
            CastingStage.Idle -> CastForm(
                question = state.question,
                onQuestionChange = onQuestionChange,
                onQuestionFocusChange = onQuestionFocusChange,
                onCast = onCast,
                onQuickCast = onQuickCast,
            )
            is CastingStage.Tossing -> TossingContent(
                completed = stage.completed,
                pendingCoins = stage.pendingCoins,
                tossId = stage.tossId,
                durationMs = stage.durationMs,
            )
            is CastingStage.Casting -> LandedContent(
                lines = state.lines,
                isQuickCasting = state.isQuickCasting,
                onContinue = onCast,
                onQuickFinish = onQuickCast,
                onEditQuestion = onEditQuestion,
            )
            is CastingStage.Error -> ErrorContent(stage.message, onCast)
            is CastingStage.Success -> LandedContent(
                lines = state.lines,
                isQuickCasting = false,
                onContinue = {},
                onQuickFinish = {},
                onEditQuestion = {},
            )
        }
    }
}

@Composable
private fun CastForm(
    question: String,
    onQuestionChange: (String) -> Unit,
    onQuestionFocusChange: (Boolean) -> Unit,
    onCast: () -> Unit,
    onQuickCast: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        StaticCoinTripleRow(
            modifier = Modifier.padding(top = 48.dp),
            coinSize = 108.dp,
            spacing = 22.dp,
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.iching_question_label),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            GlassOutlinedTextField(
                value = question,
                onValueChange = onQuestionChange,
                placeholder = { Text(stringResource(R.string.iching_question_hint)) },
                supportingText = {
                    Text(
                        text = "${question.length}/100",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                    )
                },
                minLines = 4,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { onQuestionFocusChange(it.isFocused) },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(
                text = stringResource(R.string.iching_cast_button),
                onClick = onCast,
                icon = Icons.Outlined.TaijiBagua,
            )
            GlassTonalButton(
                onClick = onQuickCast,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineAutoFix,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.iching_quick_cast))
            }
        }
    }
}

/** 摇卦中：3D 物理抛币舞台（错峰抛物线、90° 实时翻转、阻尼弹跳、动态阴影、震动反馈） */
@Composable
private fun TossingContent(
    completed: Int,
    pendingCoins: List<Boolean>,
    tossId: Int,
    durationMs: Long,
) {
    Column(
        modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TossingCoinStage(
                pendingCoins = pendingCoins,
                tossId = tossId,
                durationMs = durationMs,
                coinSize = 94.dp,
                spacing = 20.dp,
            )
            Text(
                text = stringResource(R.string.iching_casting_progress, completed),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.iching_casting_status),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            KnowledgeTipCard(tipIndex = completed)
        }
        PrimaryButton(
            text = stringResource(R.string.iching_casting_status),
            onClick = {},
            enabled = false,
            icon = Icons.Outlined.TaijiBagua,
        )
    }
}

/** 铜钱落地：按本爻真实三枚正反展示三角落定，下方自下而上累积已出爻 */
@Composable
private fun LandedContent(
    lines: List<HexagramLine>,
    isQuickCasting: Boolean,
    onContinue: () -> Unit,
    onQuickFinish: () -> Unit,
    onEditQuestion: () -> Unit,
) {
    val last = lines.lastOrNull()
    val coins = last?.coins ?: listOf(true, true, true)
    val emblems = remember { CoinEmblem.entries }
    val newestAlpha = remember { Animatable(1f) }
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            newestAlpha.snapTo(0f)
            newestAlpha.animateTo(1f, tween(350))
        }
    }
    Column(
        modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AncientCoin(isFront = coins[0], emblem = emblems[0], size = 80.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    AncientCoin(isFront = coins[1], emblem = emblems[1], size = 80.dp)
                    AncientCoin(isFront = coins[2], emblem = emblems[2], size = 80.dp)
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                lines.asReversed().forEachIndexed { index, line ->
                    Box(if (index == 0) Modifier.alpha(newestAlpha.value) else Modifier) {
                        HexagramLineView(line)
                    }
                }
            }
            Text(
                text = stringResource(R.string.iching_casting_progress, lines.size),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
            last?.let { LineExplanationCard(line = it, position = lines.size) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                text = stringResource(R.string.iching_continue_cast),
                onClick = onContinue,
                enabled = !isQuickCasting,
                icon = Icons.Outlined.TaijiBagua,
            )
            if (!isQuickCasting && lines.size in 1..5) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    GlassTextButton(onClick = onEditQuestion) {
                        Text(stringResource(R.string.iching_edit_question))
                    }
                    GlassTextButton(onClick = onQuickFinish) {
                        Text(stringResource(R.string.iching_quick_cast))
                    }
                }
            }
        }
    }
}

/** 本爻解释卡片:爻位 + 铜钱组合 + 老少阴阳 + 爻象 + 是否动爻 */
@Composable
private fun LineExplanationCard(line: HexagramLine, position: Int) {
    val positionName = linePositionName(position)
    val (combo, name) = when (line.value) {
        6 -> R.string.iching_combo_6 to R.string.iching_line_name_6
        7 -> R.string.iching_combo_7 to R.string.iching_line_name_7
        8 -> R.string.iching_combo_8 to R.string.iching_line_name_8
        else -> R.string.iching_combo_9 to R.string.iching_line_name_9
    }
    val symbol = stringResource(if (line.isYang) R.string.iching_line_yang else R.string.iching_line_yin)
    val changing = stringResource(if (line.isChanging) R.string.iching_line_changing else R.string.iching_line_steady)
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.iching_line_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(
                    R.string.iching_line_summary,
                    positionName,
                    stringResource(combo),
                    stringResource(name),
                    symbol,
                    changing,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** 易经小知识卡片:按已出爻数轮换展示铜钱摇卦法知识 */
@Composable
private fun KnowledgeTipCard(tipIndex: Int) {
    val tips = listOf(
        stringResource(R.string.iching_tip_1),
        stringResource(R.string.iching_tip_2),
        stringResource(R.string.iching_tip_3),
        stringResource(R.string.iching_tip_4),
        stringResource(R.string.iching_tip_5),
        stringResource(R.string.iching_tip_6),
    )
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.iching_tip_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Crossfade(targetState = tips[tipIndex % tips.size], label = "iching_tip") { tip ->
                Text(
                    text = tip,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ErrorContent(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.height(180.dp))
        Text(message, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
        PrimaryButton(
            text = stringResource(R.string.iching_retry),
            onClick = onRetry,
            icon = Icons.Outlined.LineRestartAlt,
        )
    }
}

@Composable
private fun ResultContent(
    state: IChingUiState,
    result: DivinationResult,
    localeTag: String,
    hexagramText: (Int) -> HexagramText,
    trigramName: (Int) -> String,
    onSelectStyle: (InterpretationStyle) -> Unit,
    onGenerateAI: () -> Unit,
    onCopy: () -> Unit,
    onShareCard: () -> Unit,
    onAskFollowUp: () -> Unit,
    onReset: () -> Unit,
) {
    val primaryText = remember(result.primary.number, localeTag) { hexagramText(result.primary.number) }
    val separator = stringResource(R.string.iching_list_separator)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (result.question.isNotBlank()) {
            QuestionCard(result.question)
        }
        HexagramCard(
            label = stringResource(R.string.iching_hexagram_number, result.primary.number),
            info = result.primary,
            lines = result.lines,
            name = primaryText.name,
            trigramName = trigramName,
        )
        InsightSummaryCard(primaryText = primaryText)
        JudgmentCard(primaryText = primaryText, changingLineNumbers = result.changingLineNumbers)
        result.changed?.let { changed ->
            val changedText = remember(changed.number, localeTag) { hexagramText(changed.number) }
            Text(
                text = stringResource(
                    R.string.iching_changing_lines,
                    result.changingLineNumbers.joinToString(separator),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            HexagramCard(
                label = stringResource(R.string.iching_changed_hexagram),
                info = changed,
                lines = result.changedLines,
                name = changedText.name,
                trigramName = trigramName,
            )
        } ?: Text(
            text = stringResource(R.string.iching_no_changing_lines),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AIInterpretationSection(
            state = state,
            onSelectStyle = onSelectStyle,
            onGenerate = onGenerateAI,
            onAskFollowUp = onAskFollowUp,
        )
        ResultActionBar(
            onCopy = onCopy,
            onShareCard = onShareCard,
            onReset = onReset,
        )
    }
}

/** 离线现代白话速览卡片：关键词标签 + 一句话白话寓意 + 宜/忌行动参考 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InsightSummaryCard(primaryText: HexagramText) {
    if (primaryText.summary.isBlank() && primaryText.advice.isBlank() && primaryText.keywords.isEmpty()) return
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.iching_summary_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (primaryText.keywords.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    primaryText.keywords.forEach { tag ->
                        GlassSurface(
                            style = GlassStyle.Thin,
                            shape = ThemeCorners(99.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
            if (primaryText.summary.isNotBlank()) {
                Text(
                    text = primaryText.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            if (primaryText.advice.isNotBlank()) {
                Text(
                    text = "${stringResource(R.string.iching_advice_label)} · ${primaryText.advice}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 卦辞 + 动爻爻辞卡片，并支持一键展开查看本卦全部六爻原文 */
@Composable
private fun JudgmentCard(primaryText: HexagramText, changingLineNumbers: List<Int>) {
    if (primaryText.judgment.isBlank()) return
    var showAllLines by remember(primaryText.name) { mutableStateOf(false) }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.iching_judgment_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(text = primaryText.judgment, style = MaterialTheme.typography.bodyMedium)
            if (!showAllLines) {
                changingLineNumbers.forEach { position ->
                    val lineText = primaryText.lines.getOrNull(position - 1)
                    if (!lineText.isNullOrBlank()) {
                        Text(
                            text = "${linePositionName(position)} · $lineText",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            AnimatedVisibility(visible = showAllLines) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    primaryText.lines.forEachIndexed { idx, lineText ->
                        val pos = idx + 1
                        val isChanging = pos in changingLineNumbers
                        Text(
                            text = "${linePositionName(pos)} · $lineText",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isChanging) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isChanging) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
            if (primaryText.lines.isNotEmpty()) {
                GlassTextButton(
                    onClick = { showAllLines = !showAllLines },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(
                        stringResource(
                            if (showAllLines) R.string.iching_all_lines_collapse else R.string.iching_all_lines_expand
                        )
                    )
                }
            }
        }
    }
}

/** 爻位名(初爻…上爻),卦辞卡片与摇卦解释卡片共用 */
@Composable
private fun linePositionName(position: Int): String = stringResource(
    when (position) {
        1 -> R.string.iching_line_pos_1
        2 -> R.string.iching_line_pos_2
        3 -> R.string.iching_line_pos_3
        4 -> R.string.iching_line_pos_4
        5 -> R.string.iching_line_pos_5
        else -> R.string.iching_line_pos_6
    }
)

@Composable
private fun QuestionCard(question: String) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.iching_question_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(text = question, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AIInterpretationSection(
    state: IChingUiState,
    onSelectStyle: (InterpretationStyle) -> Unit,
    onGenerate: () -> Unit,
    onAskFollowUp: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.iching_ai_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth(),
            )
            // 解读风格切换：古典义理 / 现代建议 / 简明决策
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                InterpretationStyle.entries.forEach { style ->
                    val labelRes = when (style) {
                        InterpretationStyle.CLASSICAL -> R.string.iching_style_classical
                        InterpretationStyle.MODERN -> R.string.iching_style_modern
                        InterpretationStyle.ACTION -> R.string.iching_style_action
                    }
                    GlassFilterChip(
                        selected = state.selectedStyle == style,
                        onClick = { onSelectStyle(style) },
                        enabled = !state.isGeneratingAI,
                        label = { Text(stringResource(labelRes)) },
                    )
                }
            }
            if (state.aiReasoning.isNotBlank()) {
                ReasoningCollapseSection(
                    reasoning = state.aiReasoning,
                    isStreaming = state.isGeneratingAI && state.aiContent.isBlank(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            when {
                state.isGeneratingAI && state.aiContent.isBlank() -> {
                    GlassCircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    Text(
                        text = stringResource(R.string.iching_ai_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.aiError != null -> {
                    Text(
                        text = stringResource(R.string.iching_ai_error),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = state.aiError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        textAlign = TextAlign.Center,
                    )
                    GlassButton(onClick = onGenerate) {
                        Text(stringResource(R.string.iching_ai_retry))
                    }
                }
                state.aiContent.isBlank() -> {
                    GlassButton(onClick = onGenerate) {
                        Text(stringResource(R.string.iching_view_ai))
                    }
                    if (state.aiPointsEstimate > 0) {
                        Text(
                            text = stringResource(R.string.iching_ai_points_estimate, state.aiPointsEstimate),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                else -> {
                    StreamingMarkdownContent(
                        content = state.aiContent,
                        isStreaming = state.isGeneratingAI,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!state.isGeneratingAI) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GlassTonalButton(
                                onClick = onGenerate,
                                modifier = Modifier.weight(1f),
                                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                            ) {
                                Icon(Icons.Outlined.LineRestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.iching_regenerate_ai))
                            }
                            GlassTonalButton(
                                onClick = onAskFollowUp,
                                modifier = Modifier.weight(1f),
                                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                            ) {
                                Icon(Icons.Outlined.LineAiChat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.iching_ask_followup))
                            }
                        }
                    }
                }
            }
            Text(
                text = stringResource(com.shifenmiao.core.R.string.ai_content_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun ResultActionBar(
    onCopy: () -> Unit,
    onShareCard: () -> Unit,
    onReset: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassTonalButton(
                onClick = onCopy,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            ) {
                Icon(Icons.Outlined.LineCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.iching_copy_result))
            }
            GlassTonalButton(
                onClick = onShareCard,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            ) {
                Icon(Icons.Outlined.LineShare, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.iching_share_card))
            }
        }
        GlassTonalButton(
            onClick = onReset,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineRestartAlt,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.iching_new_cast))
        }
    }
}

@Composable
private fun HexagramCard(
    label: String,
    info: HexagramInfo,
    lines: List<HexagramLine>,
    name: String,
    trigramName: (Int) -> String,
) {
    GlassCard(
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HexagramLines(lines)
            Text(name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = stringResource(R.string.iching_upper_trigram, trigramName(info.upperTrigramCode)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.iching_lower_trigram, trigramName(info.lowerTrigramCode)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HexagramLines(lines: List<HexagramLine>) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        lines.asReversed().forEach { line -> HexagramLineView(line) }
    }
}

/** 单爻:阳爻整段/阴爻断段;动爻(老阳/老阴)在右侧加 ○/× 传统标记,不只依赖颜色区分 */
@Composable
private fun HexagramLineView(line: HexagramLine) {
    val color = if (line.isChanging) MaterialTheme.colorScheme.onTertiaryContainer
    else MaterialTheme.colorScheme.onSecondaryContainer
    Row(modifier = Modifier.width(174.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(modifier = Modifier.width(150.dp), horizontalArrangement = Arrangement.Center) {
            if (line.isYang) {
                GlassLineSegment(Modifier.fillMaxWidth(), color)
            } else {
                GlassLineSegment(Modifier.weight(1f), color)
                Spacer(Modifier.width(18.dp))
                GlassLineSegment(Modifier.weight(1f), color)
            }
        }
        Text(
            text = when {
                line.isChanging && line.isYang -> stringResource(R.string.iching_marker_changing_yang)
                line.isChanging -> stringResource(R.string.iching_marker_changing_yin)
                else -> ""
            },
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(24.dp),
        )
    }
}

@Composable
private fun GlassLineSegment(modifier: Modifier, color: Color) {
    GlassSurface(
        modifier = modifier.height(9.dp),
        style = GlassStyle.Medium,
        shape = ThemeCorners(99.dp),
        color = color,
    ) {}
}

@Composable
private fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    GlassButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}
