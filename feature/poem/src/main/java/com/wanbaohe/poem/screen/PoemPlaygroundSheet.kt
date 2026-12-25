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
 */

package com.wanbaohe.poem.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSend
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.coloredGlass
import com.wanbaohe.poem.R
import com.wanbaohe.poem.service.FeihuaRejectReason
import com.wanbaohe.poem.service.FeihuaSubmitResult
import com.wanbaohe.poem.service.FeihuaTurn
import com.wanbaohe.poem.service.PoemGameEngine
import com.wanbaohe.poem.service.VerseMosaicPuzzle
import kotlinx.coroutines.launch

private enum class PlaygroundMode(val labelRes: Int) {
    FEIHUA(R.string.poem_play_tab_feihua),
    MOSAIC(R.string.poem_play_tab_mosaic),
}

/**
 * 诗词「风雅游乐场」底抽屉：
 * 1. 飞花令雅集：选令字，人机轮流接诗，离线全库秒验出处，点任意回合直跳赏全诗；
 * 2. 点字成诗残卷：9/12 宫格拆字重拼，每点一字联动 Oboe 古琴五声音阶，成句绽放朱砂涟漪。
 */
@Composable
internal fun PoemPlaygroundSheet(
    visible: Boolean,
    gameEngine: PoemGameEngine,
    fontFamily: FontFamily,
    bestFeihuaStreak: Int,
    bestMosaicStreak: Int,
    onUpdateBestFeihua: (Int) -> Unit,
    onUpdateBestMosaic: (Int) -> Unit,
    onPlayNote: (pitchIndex: Int, isPing: Boolean, isRhyme: Boolean) -> Unit,
    onOpenPoemById: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableStateOf(PlaygroundMode.FEIHUA) }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 400.dp, max = 640.dp)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = AppTheme.dimens.pageHorizontal)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassSegmentedButtonRow(
                options = PlaygroundMode.entries,
                selectedOption = mode,
                onOptionSelected = { mode = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(it.labelRes)) },
            )

            when (mode) {
                PlaygroundMode.FEIHUA -> FeihuaGameTab(
                    gameEngine = gameEngine,
                    fontFamily = fontFamily,
                    bestStreak = bestFeihuaStreak,
                    onUpdateBest = onUpdateBestFeihua,
                    onPlayNote = onPlayNote,
                    onOpenPoemById = { id ->
                        onOpenPoemById(id)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f, fill = false),
                )

                PlaygroundMode.MOSAIC -> VerseMosaicGameTab(
                    gameEngine = gameEngine,
                    fontFamily = fontFamily,
                    bestStreak = bestMosaicStreak,
                    onUpdateBest = onUpdateBestMosaic,
                    onPlayNote = onPlayNote,
                    onOpenPoemById = { id ->
                        onOpenPoemById(id)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

@Composable
private fun FeihuaGameTab(
    gameEngine: PoemGameEngine,
    fontFamily: FontFamily,
    bestStreak: Int,
    onUpdateBest: (Int) -> Unit,
    onPlayNote: (Int, Boolean, Boolean) -> Unit,
    onOpenPoemById: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var keyword by remember { mutableStateOf(PoemGameEngine.FEIHUA_KEYWORDS.first()) }
    val turns = remember { mutableStateListOf<FeihuaTurn>() }
    var streak by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    val inputState = rememberTextFieldState()
    val scrollState = rememberScrollState()

    val errMissingKw = stringResource(R.string.poem_feihua_err_missing_kw, keyword)
    val errTooShort = stringResource(R.string.poem_feihua_err_short)
    val errDuplicate = stringResource(R.string.poem_feihua_err_duplicate)
    val botYieldMsg = stringResource(R.string.poem_feihua_bot_yield)

    LaunchedEffect(keyword) {
        isBusy = true
        turns.clear()
        streak = 0
        feedback = null
        turns += gameEngine.startFeihua(keyword)
        isBusy = false
    }

    LaunchedEffect(turns.size) {
        if (turns.isNotEmpty()) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    fun submitAnswer() {
        val raw = inputState.text.toString().trim()
        if (raw.isEmpty() || isBusy) return
        scope.launch {
            isBusy = true
            feedback = null
            when (val res = gameEngine.submitFeihua(keyword, raw, turns.toList())) {
                is FeihuaSubmitResult.Rejected -> {
                    feedback = when (res.reason) {
                        FeihuaRejectReason.EMPTY -> null
                        FeihuaRejectReason.MISSING_KEYWORD -> errMissingKw
                        FeihuaRejectReason.TOO_SHORT -> errTooShort
                        FeihuaRejectReason.DUPLICATE -> errDuplicate
                    }
                    onPlayNote(1, false, false)
                }

                is FeihuaSubmitResult.Accepted -> {
                    turns += res.userTurn
                    streak += 1
                    if (streak > bestStreak) onUpdateBest(streak)
                    inputState.setTextAndPlaceCursorAtEnd("")
                    onPlayNote(streak % 6, true, true)
                    if (res.botTurn != null) {
                        turns += res.botTurn
                    } else {
                        feedback = botYieldMsg
                    }
                }
            }
            isBusy = false
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 顶部状态：令字 + 当前连胜/最佳记录
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.poem_feihua_streak_fmt, streak, bestStreak),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GlassTextButton(
                onClick = {
                    if (isBusy) return@GlassTextButton
                    scope.launch {
                        val hint = gameEngine.hintFeihua(keyword, turns.toList())
                        if (hint != null) {
                            inputState.setTextAndPlaceCursorAtEnd(hint.verse)
                            onPlayNote(2, true, false)
                        }
                    }
                },
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineMagic,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(15.dp),
                )
                Text(text = stringResource(R.string.poem_feihua_hint))
            }
        }

        // 令字选择器（FlexBox 换行）
        FlexBox(
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(6.dp)
                rowGap(6.dp)
            },
        ) {
            PoemGameEngine.FEIHUA_KEYWORDS.forEach { kw ->
                GlassFilterChip(
                    selected = keyword == kw,
                    onClick = { if (keyword != kw) keyword = kw },
                    label = { Text(text = kw, fontFamily = fontFamily) },
                )
            }
        }

        // 对诗雅集记录流
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            turns.forEach { turn ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (turn.speakerIsUser) Arrangement.End else Arrangement.Start,
                ) {
                    GlassSurface(
                        style = if (turn.speakerIsUser) GlassStyle.Medium else GlassStyle.Thin,
                        borderWidth = 0.dp,
                        color = if (turn.speakerIsUser) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (turn.poemId != null) {
                                    Modifier.clickable { onOpenPoemById(turn.poemId) }
                                } else {
                                    Modifier
                                }
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = turn.verse,
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = fontFamily,
                                color = if (turn.speakerIsUser) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            val meta = listOf(turn.author, turn.title.takeIf { it.isNotBlank() }?.let { "《$it》" })
                                .filterNotNull()
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (turn.speakerIsUser) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = feedback != null, enter = fadeIn(), exit = fadeOut()) {
            feedback?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        // 输入接句行
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassOutlinedTextField(
                state = inputState,
                placeholder = { Text(stringResource(R.string.poem_feihua_input_hint, keyword)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                onKeyboardAction = { submitAnswer() },
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                onClick = ::submitAnswer,
                enabled = !isBusy && inputState.text.isNotBlank(),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Outlined.LineSend,
                        contentDescription = stringResource(R.string.poem_feihua_send),
                    )
                }
            }
        }
    }
}

@Composable
private fun VerseMosaicGameTab(
    gameEngine: PoemGameEngine,
    fontFamily: FontFamily,
    bestStreak: Int,
    onUpdateBest: (Int) -> Unit,
    onPlayNote: (Int, Boolean, Boolean) -> Unit,
    onOpenPoemById: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var puzzle by remember { mutableStateOf<VerseMosaicPuzzle?>(null) }
    val selectedIndices = remember { mutableStateListOf<Int>() }
    val solvedVerses = remember { mutableStateListOf<String>() }
    var streak by remember { mutableIntStateOf(0) }
    var solved by remember { mutableStateOf(false) }
    var wrongFlash by remember { mutableStateOf(false) }

    fun loadNext() {
        scope.launch {
            solved = false
            wrongFlash = false
            selectedIndices.clear()
            puzzle = gameEngine.nextMosaicPuzzle(solvedVerses.toSet())
        }
    }

    LaunchedEffect(Unit) {
        if (puzzle == null) loadNext()
    }

    val current = puzzle
    if (current == null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        }
        return
    }

    SoundEffectOnInteraction(enabled = false) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.poem_mosaic_streak_fmt, streak, bestStreak),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GlassTextButton(onClick = ::loadNext) {
                    Icon(
                        imageVector = Icons.Outlined.LineRestartAlt,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(15.dp),
                    )
                    Text(text = stringResource(R.string.poem_mosaic_skip))
                }
            }

            // 答案槽位
            GlassSurface(
                style = GlassStyle.Thin,
                borderWidth = 0.dp,
                color = if (solved) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        current.targetChars.indices.forEach { slotIdx ->
                            val pickedIdx = selectedIndices.getOrNull(slotIdx)
                            val ch = pickedIdx?.let { current.tiles.getOrNull(it) } ?: "·"
                            Text(
                                text = ch,
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = fontFamily,
                                fontWeight = if (pickedIdx != null) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (solved) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else if (pickedIdx != null) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                },
                            )
                        }
                    }

                    if (solved) {
                        Text(
                            text = "${current.dynasty}·${current.author}《${current.title}》",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                        )
                    } else if (wrongFlash) {
                        Text(
                            text = stringResource(R.string.poem_mosaic_wrong_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.poem_mosaic_clue_fmt, current.author, current.targetChars.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 九宫 / 十二宫宣纸字砖
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    justifyContent(FlexJustifyContent.Center)
                    columnGap(10.dp)
                    rowGap(10.dp)
                },
            ) {
                current.tiles.forEachIndexed { tileIndex, glyph ->
                    val isPicked = tileIndex in selectedIndices
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .coloredGlass(
                                color = if (isPicked) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                shape = RoundedCornerShape(14.dp),
                                borderWidth = 0.dp,
                            )
                            .clickable(enabled = !solved && !isPicked) {
                                val nextSlot = selectedIndices.size
                                val expected = current.targetChars.getOrNull(nextSlot)
                                if (glyph == expected) {
                                    wrongFlash = false
                                    selectedIndices += tileIndex
                                    val isFinished = selectedIndices.size == current.targetChars.size
                                    onPlayNote(nextSlot % 6, nextSlot % 2 == 0, isFinished)
                                    if (isFinished) {
                                        solved = true
                                        solvedVerses += current.targetVerse
                                        streak += 1
                                        if (streak > bestStreak) onUpdateBest(streak)
                                    }
                                } else {
                                    wrongFlash = true
                                    onPlayNote(1, false, false)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = glyph,
                            fontSize = 24.sp,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Medium,
                            color = if (isPicked) {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }

            // 通关操作组
            AnimatedVisibility(visible = solved, enter = fadeIn(), exit = fadeOut()) {
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                        columnGap(8.dp)
                    },
                ) {
                    if (current.poemId != null) {
                        GlassTextButton(onClick = { onOpenPoemById(current.poemId) }) {
                            Icon(
                                imageVector = Icons.Outlined.LineBook,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(16.dp),
                            )
                            Text(text = stringResource(R.string.poem_mosaic_open_poem))
                        }
                    }
                    GlassTonalButton(
                        onClick = ::loadNext,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(text = stringResource(R.string.poem_mosaic_next))
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
