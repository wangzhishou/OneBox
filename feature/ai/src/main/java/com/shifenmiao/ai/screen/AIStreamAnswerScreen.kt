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

package com.shifenmiao.ai.screen

import com.wanbaohe.core.ui.widget.glass.GlassIconButton

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.shifenmiao.ai.component.AIStreamAnswerComponent
import com.shifenmiao.ai.component.AIStreamAnswerStatus
import com.shifenmiao.common.markdown.oneBoxMarkdownComponents
import com.shifenmiao.common.markdown.rememberInAppLinkHandler
import com.wanbaohe.base.ui.AILoadingRow
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.shifenmiao.model.ai.AIConversationEntryType
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.text.ReasoningCollapseSection
import com.wanbaohe.markdown.OneBoxMarkdown
import kotlinx.coroutines.delay
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton

@Composable
fun AIStreamAnswerScreen(
    appComponent: AppComponent,
    component: AIStreamAnswerComponent,
) {
    val status by component.status.collectAsState()
    val accumulatedText by component.accumulatedText.collectAsState()
    val reasoningText by component.reasoningText.collectAsState()
    val errorMessage by component.errorMessage.collectAsState()
    val engineInfo by component.engineInfo.collectAsState()

    // 生成中（LOADING/STREAMING）时，退出/跳历史/重新生成都先弹确认
    val isBusy = status == AIStreamAnswerStatus.LOADING || status == AIStreamAnswerStatus.STREAMING
    var showInterruptDialog by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun runWithInterruptConfirm(action: () -> Unit) {
        if (isBusy) {
            pendingAction = action
            showInterruptDialog = true
        } else {
            action()
        }
    }

    // 系统返回手势/按键在生成中同样拦截
    BackHandler(enabled = isBusy) {
        runWithInterruptConfirm {
            component.cancelAnswer()
            appComponent.onGoBack()
        }
    }

    BaseScreen(
        title = component.displayTitle,
        onGoBack = {
            runWithInterruptConfirm {
                component.cancelAnswer()
                appComponent.onGoBack()
            }
        },
        actions = {
            GlassIconButton(
                onClick = { runWithInterruptConfirm { component.retry() } }
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.ai_stream_answer_regenerate),
                )
            }
            GlassIconButton(
                onClick = {
                    // 跳历史不中断生成（组件在返回栈中继续跑），只需提示
                    runWithInterruptConfirm {
                        appComponent.onNavigate(
                            Screen.AIHistoryCenter(
                                initialFilter = AIConversationEntryType.STREAM_QA
                            )
                        )
                    }
                }
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
                    contentDescription = stringResource(R.string.history),
                )
            }
        },
    ) {
        val enterFadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val exitFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        // STREAMING 与流式 SUCCESS 共用同一分支，避免流结束时 AnimatedContent 销毁重建
        // OneBoxMarkdown 与 ScrollState（造成闪烁、重解析与滚回顶部）。
        val uiPhase = when (status) {
            AIStreamAnswerStatus.LOADING -> StreamAnswerUiPhase.LOADING
            AIStreamAnswerStatus.STREAMING -> StreamAnswerUiPhase.STREAMING_CONTENT
            AIStreamAnswerStatus.SUCCESS -> if (component.useStreaming) {
                StreamAnswerUiPhase.STREAMING_CONTENT
            } else {
                StreamAnswerUiPhase.SYNC_TYPEWRITER
            }
            AIStreamAnswerStatus.ERROR -> StreamAnswerUiPhase.ERROR
        }

        AnimatedContent(
            targetState = uiPhase,
            transitionSpec = {
                fadeIn(enterFadeSpec)
                    .togetherWith(fadeOut(exitFadeSpec))
            },
            label = "AIStreamAnswerContent",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { phase ->
            when (phase) {
                StreamAnswerUiPhase.LOADING -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    ) {
                        AILoadingRow()
                    }
                }

                StreamAnswerUiPhase.STREAMING_CONTENT -> {
                    val isStreaming = status == AIStreamAnswerStatus.STREAMING
                    MarkdownScrollContainer(
                        modifier = Modifier.fillMaxSize(),
                        autoScroll = isStreaming,
                    ) {
                        if (reasoningText.isNotEmpty()) {
                            ReasoningCollapseSection(
                                reasoning = reasoningText,
                                isStreaming = isStreaming && accumulatedText.isEmpty(),
                            )
                        }
                        if (accumulatedText.isNotEmpty()) {
                            MarkdownBlocksContent(
                                text = accumulatedText,
                                isStreaming = isStreaming,
                            )
                        } else if (isStreaming) {
                            AILoadingRow()
                        }
                        if (!isStreaming && engineInfo.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = engineInfo,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            )
                        }
                    }
                }

                StreamAnswerUiPhase.SYNC_TYPEWRITER -> {
                    // 同步路径：一次性返回，需打字机动画
                    TypewriterMarkdownBlock(
                        targetText = accumulatedText,
                        engineInfo = engineInfo,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                StreamAnswerUiPhase.ERROR -> {
                    StreamAnswerErrorBlock(
                        error = errorMessage,
                        onRetry = component::retry,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    if (showInterruptDialog) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showInterruptDialog = false },
            confirmButton = {
                GlassTextButton(
                    onClick = {
                        showInterruptDialog = false
                        pendingAction?.invoke()
                        pendingAction = null
                    }
                ) {
                    Text(stringResource(R.string.ai_stream_answer_interrupt_confirm))
                }
            },
            dismissButton = {
                GlassTextButton(onClick = { showInterruptDialog = false }) {
                    Text(stringResource(R.string.button_cancel))
                }
            },
            title = { Text(stringResource(R.string.ai_stream_answer_interrupt_title)) },
            text = { Text(stringResource(R.string.ai_stream_answer_interrupt_message)) },
        )
    }
}

// ── 通用滚动容器 ──────────────────────────────────────────────────────

private enum class StreamAnswerUiPhase {
    LOADING,
    STREAMING_CONTENT,
    SYNC_TYPEWRITER,
    ERROR,
}

@Composable
private fun MarkdownScrollContainer(
    modifier: Modifier = Modifier,
    autoScroll: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scrollState = rememberScrollState()
    val isUserDragging by scrollState.interactionSource.collectIsDraggedAsState()
    val bottomThresholdPx = with(LocalDensity.current) { 48.dp.roundToPx() }
    var autoFollow by remember { mutableStateOf(true) }
    var isUserFlinging by remember { mutableStateOf(false) }

    // 兜底防 fling 被中断时 isUserFlinging 滞留为 true
    LaunchedEffect(scrollState.isScrollInProgress) {
        if (!scrollState.isScrollInProgress && isUserFlinging) {
            isUserFlinging = false
        }
    }

    // 流结束（autoScroll: true → false）后短暂保持跟底窗口，覆盖 endStream() 终态重排
    // 与底部 engineInfo 标签插入带来的 maxValue 增量；缓存直出页（初始 false）不触发跟底。
    var followActive by remember { mutableStateOf(autoScroll) }
    LaunchedEffect(autoScroll) {
        if (autoScroll) {
            followActive = true
        } else if (followActive) {
            delay(400L)
            followActive = false
        }
    }

    // 仅通过 NestedScrollConnection 感知真实用户滑动（程序 scrollTo 不触发），
    // 并按实际距底距离统一判定 autoFollow，避免底部微拉锁死或单帧增高误判。
    val userScrollObserver = remember(scrollState, bottomThresholdPx) {
        object : NestedScrollConnection {
            private fun updateAutoFollowFromPosition() {
                autoFollow = scrollState.maxValue - scrollState.value <= bottomThresholdPx
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput || source == NestedScrollSource.SideEffect) {
                    updateAutoFollowFromPosition()
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                isUserFlinging = true
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                isUserFlinging = false
                updateAutoFollowFromPosition()
                return Velocity.Zero
            }
        }
    }

    val shouldFollow = followActive && autoFollow && !isUserDragging && !isUserFlinging
    LaunchedEffect(shouldFollow) {
        if (!shouldFollow) return@LaunchedEffect
        snapshotFlow { scrollState.maxValue }
            .collect { max ->
                if (max > 0 && scrollState.value < max) {
                    scrollState.scrollTo(max)
                }
            }
    }

    Column(
        modifier = modifier
            .nestedScroll(userScrollObserver)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

@Composable
private fun MarkdownBlocksContent(
    text: String,
    isStreaming: Boolean,
) {
    // 正文里的网址与助手消息保持同一套打开方式：统一走内置浏览器。
    val onLinkClick = rememberInAppLinkHandler()
    OneBoxMarkdown(
        markdown = text,
        isStreaming = isStreaming,
        enableScroll = false,
        onLinkClick = onLinkClick,
        components = oneBoxMarkdownComponents(),
        textStyle = MaterialTheme.typography.bodyLarge,
        contentColor = MaterialTheme.colorScheme.onSurface,
    )
}

// ── 完成态：打字机步进动画 → Markdown 渲染（同步路径） ─────────────────

@Composable
private fun TypewriterMarkdownBlock(
    targetText: String,
    engineInfo: String,
    modifier: Modifier = Modifier,
) {
    // displayedLength 追踪当前已"打"出多少字
    var displayedLength by remember { mutableIntStateOf(0) }
    val isFullyTyped by remember(displayedLength) {
        derivedStateOf { displayedLength >= targetText.length }
    }

    // 打字机步进逻辑
    LaunchedEffect(targetText) {
        displayedLength = 0
        // 按总时长约 1s 反推步长：长内容不再逐字慢跑，短内容仍保留打字感
        val step = (targetText.length / 60).coerceIn(2, 48)
        while (displayedLength < targetText.length) {
            displayedLength = (displayedLength + step).coerceAtMost(targetText.length)
            delay(16L)
        }
    }

    // 打字期间光标
    val infiniteTransition = rememberInfiniteTransition(label = "typeCursor")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "type_cursor_blink",
    )

    val scrollState = rememberScrollState()
    LaunchedEffect(displayedLength) {
        if (!isFullyTyped) scrollState.animateScrollTo(scrollState.maxValue)
    }

    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!isFullyTyped) {
            // 正在打字 → 纯文本 + inline 闪烁光标
            Text(
                text = buildAnnotatedString {
                    append(targetText.take(displayedLength))
                    withStyle(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = cursorAlpha),
                        )
                    ) {
                        append("▎")
                    }
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            // 打字完成 → 分块渲染 Markdown（无 cursor）
            MarkdownBlocksContent(
                text = targetText,
                isStreaming = false,
            )
        }

        // 引擎信息标签（生成完成后展示）
        if (isFullyTyped && engineInfo.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = engineInfo,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            )
        }
    }
}

// ── 错误态：错误信息 + 重试按钮 ─────────────────────────────────────

@Composable
private fun StreamAnswerErrorBlock(
    error: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.ai_error),
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.titleMedium,
        )
        if (error.isNotEmpty()) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    text = error,
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        GlassTonalButton(
            onClick = onRetry,
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Refresh,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.ai_stream_answer_retry))
        }
    }
}
