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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.TaijiBagua
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.base.ui.StreamingMarkdownContent
import com.wanbaohe.base.ui.card.TonalCardPalette
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.text.ReasoningCollapseSection
import com.wanbaohe.engine.android.surface.GameSurface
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
import com.wanbaohe.iching.ui.StaticCoinTripleRow
import com.wanbaohe.iching.ui.TossingCoinStage
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.tan

private val ClassicalLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Proportional,
    trim = LineHeightStyle.Trim.None,
    mode = LineHeightStyle.Mode.PerLine,
)

@Composable
fun IChingDivinationScreen(component: IChingDivinationComponent) {
    val state by component.uiState.collectAsState()
    val soundEnabled by component.soundEnabled.collectAsState()
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val copiedToast = stringResource(R.string.iching_copied)

    // 复用主列表卡片三色轮换（Primary / Secondary / Tertiary），让三枚 3D 铜钱与全站主题视觉统一
    val coinPalette0 = TonalCardPaletteDefaults.forIndex(0)
    val coinPalette1 = TonalCardPaletteDefaults.forIndex(1)
    val coinPalette2 = TonalCardPaletteDefaults.forIndex(2)
    val themePayload = remember(colorScheme, coinPalette0, coinPalette1, coinPalette2) {
        buildIChingThemePayload(colorScheme, coinPalette0, coinPalette1, coinPalette2)
    }
    LaunchedEffect(themePayload) {
        component.updateThemePayload(themePayload)
    }

    // 切到结果页时暂停 3D 引擎，零额外 GPU 开销
    LaunchedEffect(state.page) {
        component.setEnginePaused(state.page != IChingPage.CAST)
    }

    val title = when (state.page) {
        IChingPage.RESULT -> stringResource(R.string.iching_result_title)
        IChingPage.CAST -> when (state.stage) {
            is CastingStage.Tossing,
            is CastingStage.Casting,
            is CastingStage.Revealing,
            -> stringResource(R.string.iching_casting_title)
            else -> stringResource(R.string.iching_cast_title)
        }
    }

    val isCastPage = state.page == IChingPage.CAST

    BaseScreen(
        title = title,
        onGoBack = component::back,
        showNavigationBarsPadding = false,
        colors = topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = colorScheme.onSurface,
            navigationIconContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
        actions = {
            GlassIconButton(
                onClick = component::toggleSound,
                showBackground = false,
            ) {
                Icon(
                    imageVector = if (soundEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
                    contentDescription = stringResource(
                        if (soundEnabled) R.string.iching_sound_on else R.string.iching_sound_off
                    ),
                )
            }
            GlassIconButton(
                onClick = component::navigateToHistory,
                enabled = state.stage !is CastingStage.Tossing &&
                    state.stage !is CastingStage.Revealing &&
                    !state.isQuickCasting,
                showBackground = false,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineHistory,
                    contentDescription = stringResource(R.string.iching_history_title),
                )
            }
        },
        supportGlassEffect = true,
        background = {
            if (isCastPage) {
                val controller = component.engineController
                if (controller != null) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val viewportW = maxWidth.value.coerceAtLeast(1f)
                        val viewportH = maxHeight.value.coerceAtLeast(1f)
                        val isIdleDock = state.stage is CastingStage.Idle && state.lines.isEmpty()
                        LaunchedEffect(viewportW, viewportH, isIdleDock) {
                            val aspect = viewportW / viewportH
                            val tanHalfFovY = tan(Math.toRadians(19.0)).toFloat() *
                                max(1f, 0.56f / max(aspect, 0.01f))
                            val tanHalfFovX = tanHalfFovY * aspect
                            // 三枚铜钱外缘约 ±2.20，预留边距 2.66，确保 20:9 窄竖屏与抛飞均不裁边
                            val distForWidth = 2.66f / max(tanHalfFovX, 0.08f)
                            // 按实际视口估算底部操作坞与顶栏占比，将铜钱中心抬升至净空区域中央
                            val dockDp = if (isIdleDock) 154f else 102f
                            val dockFraction = (dockDp / viewportH).coerceIn(0.14f, 0.44f)
                            val topFraction = (if (isIdleDock) 0.11f else 0.19f).coerceAtMost(0.30f)
                            val clearHeightFraction = (1f - dockFraction - topFraction).coerceAtLeast(0.34f)
                            val distForHeight = (2.15f / (clearHeightFraction * tanHalfFovY)).coerceAtLeast(6.8f)
                            val desiredDist = max(distForWidth, distForHeight)
                            val distScale = (desiredDist / 6.25f).coerceIn(0.85f, 2.95f)
                            val desiredCenterNdc = (dockFraction - topFraction).coerceIn(-0.04f, 0.28f)
                            val halfHeightWorld = desiredDist * tanHalfFovY
                            // kCoinRestY = -0.40, cos(pitch=0.76) ≈ 0.725；target.y 越负，铜钱在画面中越靠上
                            val offsetY = (-0.40f - desiredCenterNdc * halfHeightWorld / 0.725f)
                                .coerceIn(-2.80f, -0.30f)
                            component.updateFraming(offsetX = 0f, offsetY = offsetY, distScale = distScale)
                        }
                        GameSurface(
                            controller = controller,
                            modifier = Modifier.fillMaxSize(),
                            onSnapshot = component::onEngineSnapshot,
                            translucent = true,
                            handleTouchInView = false,
                        )
                    }
                } else {
                    FallbackCoinStage(stage = state.stage)
                }
            }
        },
    ) {
        // 统一置于 BaseScreen.content 内，确保起卦 HUD 与结果页都在顶栏标题下方，绝不遮挡导航栏
        Crossfade(
            targetState = state.page,
            animationSpec = tween(280),
            label = "iching_page",
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            when (page) {
                IChingPage.CAST -> CastOverlayHud(
                    state = state,
                    hasEngine = component.engineController != null,
                    onOrbit3D = component::orbit3D,
                    onTapStage = component::nudge3D,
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
                        onStopAI = component::stopAIInterpretation,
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

/** 打包主题色与主列表卡片三色调色板（11 RGB + 明暗标识），供三枚 3D SDF 铜钱分槽着色 */
private fun buildIChingThemePayload(
    scheme: ColorScheme,
    coin0: TonalCardPalette,
    coin1: TonalCardPalette,
    coin2: TonalCardPalette,
): ByteArray {
    val isDark = if (scheme.surface.luminance() < 0.45f) 1f else 0f
    val colors = arrayOf(
        scheme.primary,
        coin0.containerColor,
        coin0.iconContentColor,
        scheme.secondary,
        coin1.containerColor,
        coin1.iconContentColor,
        scheme.tertiary,
        coin2.containerColor,
        coin2.iconContentColor,
        scheme.surfaceContainer,
        scheme.onSurface,
    )
    val buf = ByteBuffer.allocate(34 * 4).order(ByteOrder.LITTLE_ENDIAN)
    for (c in colors) {
        buf.putFloat(c.red)
        buf.putFloat(c.green)
        buf.putFloat(c.blue)
    }
    buf.putFloat(isDark)
    return buf.array()
}

@Composable
private fun IChingStageGestureLayer(
    onOrbit: (Float, Float, Float) -> Unit,
    onTapStage: () -> Unit,
) {
    val latestOrbit by rememberUpdatedState(onOrbit)
    val latestTap by rememberUpdatedState(onTapStage)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalMove = 0f
                    var multiTouch = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 2) multiTouch = true
                        val pan = event.calculatePan()
                        val zoom = event.calculateZoom()
                        totalMove += abs(pan.x) + abs(pan.y)
                        if (abs(pan.x) > 0.3f || abs(pan.y) > 0.3f || abs(zoom - 1f) > 0.002f) {
                            latestOrbit(
                                pan.x * 0.0062f,
                                pan.y * 0.0044f,
                                if (multiTouch) zoom else 1f,
                            )
                            event.changes.forEach { it.consume() }
                        }
                        if (pressed == 0) break
                    }
                    if (!multiTouch && totalMove < 18f) {
                        latestTap()
                    }
                    down.consume()
                }
            },
    )
}

@Composable
private fun FallbackCoinStage(stage: CastingStage) {
    Box(
        modifier = Modifier.fillMaxSize().padding(bottom = 120.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (stage) {
            is CastingStage.Tossing -> TossingCoinStage(
                pendingCoins = stage.pendingCoins,
                tossId = stage.tossId,
                durationMs = stage.durationMs,
                coinSize = 92.dp,
                spacing = 18.dp,
            )
            else -> StaticCoinTripleRow(coinSize = 100.dp, spacing = 20.dp)
        }
    }
}

/**
 * 起卦页 HUD（位于 BaseScreen 顶栏下方，零遮挡）：
 * - 底层：3D 舞台交互手势层（拖拽观赏 / 轻触弹跳）
 * - 顶部：无框化六爻生长标尺（起卦开始后浮现，Revealing 成卦高潮时自动淡出）
 * - 底部：单层去嵌套毛玻璃操作胶囊（Idle 态直接内嵌极简无框输入框，告别卡片套卡片）
 */
@Composable
private fun CastOverlayHud(
    state: IChingUiState,
    hasEngine: Boolean,
    onOrbit3D: (Float, Float, Float) -> Unit,
    onTapStage: () -> Unit,
    onQuestionChange: (String) -> Unit,
    onQuestionFocusChange: (Boolean) -> Unit,
    onCast: () -> Unit,
    onQuickCast: () -> Unit,
    onEditQuestion: () -> Unit,
) {
    val questionState = rememberTextFieldState(initialText = state.question)
    LaunchedEffect(state.question) {
        if (questionState.text.toString() != state.question) {
            questionState.setTextAndPlaceCursorAtEnd(state.question)
        }
    }
    LaunchedEffect(questionState) {
        snapshotFlow { questionState.text.toString() }.collect { text ->
            onQuestionChange(text)
        }
    }

    val isTossing = state.stage is CastingStage.Tossing
    val isRevealing = state.stage is CastingStage.Revealing
    val isIdle = state.stage is CastingStage.Idle && state.lines.isEmpty()
    val colorScheme = MaterialTheme.colorScheme

    Box(modifier = Modifier.fillMaxSize()) {
        if (hasEngine) {
            IChingStageGestureLayer(
                onOrbit = onOrbit3D,
                onTapStage = onTapStage,
            )
        }

        // 顶部实时生长卦画标尺（紧贴顶栏下方，Revealing 高潮期退场让舞台纯享）
        AnimatedVisibility(
            visible = !isIdle && !isRevealing,
            enter = fadeIn(tween(220)) + expandVertically(),
            exit = fadeOut(tween(200)) + shrinkVertically(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(top = 6.dp, start = AppTheme.dimens.pageHorizontal, end = AppTheme.dimens.pageHorizontal),
        ) {
            LiveHexagramHudBar(
                lines = state.lines,
                isTossing = isTossing,
            )
        }

        // 底部单层悬浮操作坞（Revealing 460ms 高潮期平滑退场；布局期消费导航栏+IME Inset 避免逐帧重组）
        AnimatedVisibility(
            visible = !isRevealing,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(
                    start = AppTheme.dimens.pageHorizontal,
                    end = AppTheme.dimens.pageHorizontal,
                    bottom = 10.dp,
                ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedVisibility(
                    visible = isIdle && hasEngine,
                    enter = fadeIn(tween(260)),
                    exit = fadeOut(tween(140)),
                ) {
                    Text(
                        text = stringResource(R.string.iching_cast_gesture_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                    )
                }

                GlassSurface(
                    style = GlassStyle.Thin,
                    shape = ThemeCorners(24.dp),
                    color = colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (state.stage is CastingStage.Error) {
                            Text(
                                text = state.stage.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onErrorContainer,
                            )
                        }

                        AnimatedContent(
                            targetState = isIdle,
                            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
                            label = "iching_dock_header",
                        ) { idleMode ->
                            if (idleMode) {
                                // 单层无框极简输入行，告别 GlassSurface 内嵌 OutlinedTextField 的双层边框
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ThemeCorners(14.dp))
                                        .background(colorScheme.surfaceContainerHigh)
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (questionState.text.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.iching_question_hint),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        BasicTextField(
                                            state = questionState,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                color = colorScheme.onSurface,
                                            ),
                                            cursorBrush = SolidColor(colorScheme.onPrimaryContainer),
                                            inputTransformation = InputTransformation.maxLengthTrim(100),
                                            lineLimits = TextFieldLineLimits.MultiLine(
                                                minHeightInLines = 1,
                                                maxHeightInLines = 3,
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { onQuestionFocusChange(it.isFocused) },
                                        )
                                    }
                                    if (questionState.text.isNotEmpty()) {
                                        Text(
                                            text = "${questionState.text.length}/100",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            } else if (state.question.isNotBlank()) {
                                val accentColor = colorScheme.primary
                                Text(
                                    text = state.question,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Serif,
                                    ),
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .drawBehind {
                                            val barW = 2.dp.toPx()
                                            drawRoundRect(
                                                color = accentColor,
                                                topLeft = Offset(0f, 2.dp.toPx()),
                                                size = Size(barW, (size.height - 4.dp.toPx()).coerceAtLeast(barW)),
                                                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                                            )
                                        }
                                        .padding(start = 10.dp),
                                )
                            }
                        }

                        FlexBox(
                            modifier = Modifier.fillMaxWidth(),
                            config = {
                                wrap(FlexWrap.Wrap)
                                justifyContent(FlexJustifyContent.End)
                                columnGap(10.dp)
                                rowGap(8.dp)
                            },
                        ) {
                            when {
                                state.stage is CastingStage.Error -> {
                                    PrimaryButton(
                                        text = stringResource(R.string.iching_retry),
                                        onClick = onCast,
                                        icon = Icons.Outlined.LineRestartAlt,
                                    )
                                }
                                isIdle -> {
                                    GlassTonalButton(
                                        onClick = onQuickCast,
                                        modifier = Modifier.heightIn(min = 44.dp),
                                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LineAutoFix,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.iching_quick_cast))
                                    }
                                    PrimaryButton(
                                        text = stringResource(R.string.iching_cast_button),
                                        onClick = onCast,
                                        icon = Icons.Outlined.TaijiBagua,
                                    )
                                }
                                else -> {
                                    if (!state.isQuickCasting && !isTossing && state.lines.size in 1..5) {
                                        GlassTextButton(onClick = onEditQuestion) {
                                            Text(stringResource(R.string.iching_edit_question))
                                        }
                                        GlassTonalButton(
                                            onClick = onQuickCast,
                                            modifier = Modifier.heightIn(min = 44.dp),
                                            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.LineAutoFix,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(stringResource(R.string.iching_quick_cast))
                                        }
                                    }
                                    PrimaryButton(
                                        text = stringResource(
                                            if (isTossing) R.string.iching_casting_status else R.string.iching_continue_cast
                                        ),
                                        onClick = onCast,
                                        enabled = !isTossing && !state.isQuickCasting,
                                        icon = Icons.Outlined.TaijiBagua,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 顶部轻量无重框实时生长标尺：左侧 6 爻自下而上点亮，右侧衬线进度数字 + 本爻精简读数 */
@Composable
private fun LiveHexagramHudBar(
    lines: List<HexagramLine>,
    isTossing: Boolean,
) {
    val latestLine = lines.lastOrNull()
    val newestAlpha = remember { Animatable(1f) }
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            newestAlpha.snapTo(0.25f)
            newestAlpha.animateTo(1f, tween(320))
        }
    }

    GlassSurface(
        style = GlassStyle.Thin,
        shape = ThemeCorners(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GrowingHexagramPreview(
                lines = lines,
                newestAlpha = newestAlpha.value,
                modifier = Modifier.size(width = 54.dp, height = 50.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.iching_casting_progress, lines.size),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Serif),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (latestLine != null && !isTossing) {
                    val (comboRes, nameRes) = lineComboAndNameRes(latestLine.value)
                    val symbol = stringResource(
                        if (latestLine.isYang) R.string.iching_line_yang else R.string.iching_line_yin
                    )
                    val changing = stringResource(
                        if (latestLine.isChanging) R.string.iching_line_changing else R.string.iching_line_steady
                    )
                    Text(
                        text = stringResource(
                            R.string.iching_line_summary,
                            linePositionName(lines.size),
                            stringResource(comboRes),
                            stringResource(nameRes),
                            symbol,
                            changing,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (latestLine.isChanging) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.iching_casting_status),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** 6 爻槽位实时生长画布（自下而上填充，未摇出的槽位以极淡轮廓占位，配色随主题变化） */
@Composable
private fun GrowingHexagramPreview(
    lines: List<HexagramLine>,
    newestAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val steadyColor = MaterialTheme.colorScheme.primary
    val changingColor = MaterialTheme.colorScheme.tertiary
    val placeholderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)

    Canvas(modifier = modifier) {
        val barH = 3.6.dp.toPx()
        val trigramGap = 3.2.dp.toPx()
        val gap = ((size.height - barH * 6f - trigramGap) / 5f).coerceAtLeast(2.dp.toPx())
        val yinGap = 6.5.dp.toPx()
        val radius = CornerRadius(barH / 2f, barH / 2f)

        for (slotFromTop in 0 until 6) {
            val lineIndex = 5 - slotFromTop // 0 = 初爻（最底）
            val y = slotFromTop * (barH + gap) + if (slotFromTop >= 3) trigramGap else 0f
            val line = lines.getOrNull(lineIndex)
            if (line == null) {
                drawRoundRect(
                    color = placeholderColor,
                    topLeft = Offset(0f, y),
                    size = Size(size.width, barH),
                    cornerRadius = radius,
                )
            } else {
                val isNewest = lineIndex == lines.lastIndex
                val baseColor = if (line.isChanging) changingColor else steadyColor
                val color = if (isNewest) baseColor.copy(alpha = newestAlpha) else baseColor
                if (line.isYang) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(0f, y),
                        size = Size(size.width, barH),
                        cornerRadius = radius,
                    )
                } else {
                    val segW = (size.width - yinGap) / 2f
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(0f, y),
                        size = Size(segW, barH),
                        cornerRadius = radius,
                    )
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(segW + yinGap, y),
                        size = Size(segW, barH),
                        cornerRadius = radius,
                    )
                }
            }
        }
    }
}

private fun lineComboAndNameRes(value: Int): Pair<Int, Int> = when (value) {
    6 -> R.string.iching_combo_6 to R.string.iching_line_name_6
    7 -> R.string.iching_combo_7 to R.string.iching_line_name_7
    8 -> R.string.iching_combo_8 to R.string.iching_line_name_8
    else -> R.string.iching_combo_9 to R.string.iching_line_name_9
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
    onStopAI: () -> Unit,
    onCopy: () -> Unit,
    onShareCard: () -> Unit,
    onAskFollowUp: () -> Unit,
    onReset: () -> Unit,
) {
    val primaryText = remember(result.primary.number, localeTag) { hexagramText(result.primary.number) }
    val changedText = remember(result.changed?.number, localeTag) {
        result.changed?.let { hexagramText(it.number) }
    }
    var selectedLinePos by remember(result) { mutableStateOf<Int?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                    top = 14.dp,
                    bottom = 28.dp,
                    start = AppTheme.dimens.pageHorizontal,
                    end = AppTheme.dimens.pageHorizontal,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 1. 去卡片化的典籍扉页式卦象主舞台（支持点击本卦任意一爻联动下方爻辞）
            HeroHexagramStage(
                result = result,
                primaryText = primaryText,
                changedText = changedText,
                trigramName = trigramName,
                selectedLinePos = selectedLinePos,
                onSelectLine = { pos ->
                    selectedLinePos = if (selectedLinePos == pos) null else pos
                },
            )

            // 2. 无分割线韵律阅读面：所问 + 关键词 + 速览与宜忌 + 衬线典籍卦辞与爻辞
            UnifiedReadingSurface(
                question = result.question,
                primaryText = primaryText,
                changingLineNumbers = result.changingLineNumbers,
                selectedLinePos = selectedLinePos,
            )

            // 3. AI 深度解卦区（支持流式中断停止）
            AIInterpretationSection(
                state = state,
                onSelectStyle = onSelectStyle,
                onGenerate = onGenerateAI,
                onStop = onStopAI,
                onAskFollowUp = onAskFollowUp,
            )

            // 4. 底部操作栏
            ResultActionBar(
                onCopy = onCopy,
                onShareCard = onShareCard,
                onReset = onReset,
            )
        }
    }
}

/**
 * 典籍扉页式卦象主舞台（直接落于干净画布，告别厚重外框卡片）：
 * - 有变卦时：本卦 ·「之」· 之卦并排演进，点击本卦各爻可联动高亮下方对应爻辞
 * - 无变卦时：大尺幅居中陈设本卦与上下经卦眉题
 */
@Composable
private fun HeroHexagramStage(
    result: DivinationResult,
    primaryText: HexagramText,
    changedText: HexagramText?,
    trigramName: (Int) -> String,
    selectedLinePos: Int?,
    onSelectLine: (Int) -> Unit,
) {
    val separator = stringResource(R.string.iching_list_separator)
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (result.changed != null && changedText != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HexagramColumn(
                    label = stringResource(R.string.iching_hexagram_number, result.primary.number),
                    info = result.primary,
                    lines = result.lines,
                    name = primaryText.name,
                    trigramName = trigramName,
                    compact = true,
                    selectedLinePos = selectedLinePos,
                    onSelectLine = onSelectLine,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(ThemeCorners(99.dp))
                        .background(colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.iching_changed_connector),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Serif),
                        color = colorScheme.onTertiaryContainer,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                HexagramColumn(
                    label = stringResource(R.string.iching_changed_hexagram),
                    info = result.changed,
                    lines = result.changedLines,
                    name = changedText.name,
                    trigramName = trigramName,
                    compact = true,
                    selectedLinePos = null,
                    onSelectLine = null,
                    modifier = Modifier.weight(1f),
                )
            }
            Box(
                modifier = Modifier
                    .clip(ThemeCorners(99.dp))
                    .background(colorScheme.tertiaryContainer)
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.iching_changing_lines,
                        result.changingLineNumbers.joinToString(separator),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onTertiaryContainer,
                )
            }
        } else {
            HexagramColumn(
                label = stringResource(R.string.iching_hexagram_number, result.primary.number),
                info = result.primary,
                lines = result.lines,
                name = primaryText.name,
                trigramName = trigramName,
                compact = false,
                selectedLinePos = selectedLinePos,
                onSelectLine = onSelectLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.iching_no_changing_lines),
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HexagramColumn(
    label: String,
    info: HexagramInfo,
    lines: List<HexagramLine>,
    name: String,
    trigramName: (Int) -> String,
    compact: Boolean,
    selectedLinePos: Int?,
    onSelectLine: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HexagramLines(
            lines = lines,
            compact = compact,
            selectedLinePos = selectedLinePos,
            onSelectLine = onSelectLine,
        )
        Text(
            text = name,
            style = (if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium)
                .copy(fontFamily = FontFamily.Serif),
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "${stringResource(R.string.iching_upper_trigram, trigramName(info.upperTrigramCode))} · " +
                stringResource(R.string.iching_lower_trigram, trigramName(info.lowerTrigramCode)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** 主题联动纯代码 Canvas 卦画：上下经卦自然分组，静爻走 primary 渐润釉色，动爻走 tertiary + ○/× 标记，支持点击选爻 */
@Composable
private fun HexagramLines(
    lines: List<HexagramLine>,
    compact: Boolean = false,
    selectedLinePos: Int? = null,
    onSelectLine: ((Int) -> Unit)? = null,
) {
    val maxBarWidth = if (compact) 106.dp else 164.dp
    val barHeight = if (compact) 8.dp else 10.dp
    val markerWidth = if (compact) 16.dp else 22.dp
    val innerGap = if (compact) 6.dp else 8.dp
    val trigramBreak = if (compact) 7.dp else 9.dp

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val barWidth = (maxWidth - markerWidth * 2).coerceIn(56.dp, maxBarWidth)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val reversed = lines.asReversed()
            reversed.forEachIndexed { idx, line ->
                val pos = lines.size - idx // 6..1（上爻到初爻）
                val isSelected = selectedLinePos == pos
                HexagramLineView(
                    line = line,
                    barWidth = barWidth,
                    barHeight = barHeight,
                    markerWidth = markerWidth,
                    isSelected = isSelected,
                    onClick = onSelectLine?.let { cb -> { cb(pos) } },
                )
                if (idx < reversed.lastIndex) {
                    Spacer(Modifier.height(if (idx == 2) innerGap + trigramBreak else innerGap))
                }
            }
        }
    }
}

@Composable
private fun HexagramLineView(
    line: HexagramLine,
    barWidth: Dp,
    barHeight: Dp,
    markerWidth: Dp,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
) {
    val colorScheme = MaterialTheme.colorScheme
    val mainColor = if (line.isChanging) colorScheme.onTertiaryContainer else colorScheme.onPrimaryContainer
    val sheenColor = lerp(
        mainColor,
        if (colorScheme.surface.luminance() < 0.45f) Color.White else colorScheme.primaryContainer,
        if (isSelected) 0.42f else 0.28f,
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(ThemeCorners(6.dp))
            .then(
                if (isSelected) {
                    Modifier.background(colorScheme.surfaceContainerHigh)
                } else {
                    Modifier
                }
            )
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(vertical = 2.dp),
    ) {
        // 左侧对称占位，让卦画主体视觉严格居中
        Spacer(Modifier.width(markerWidth))
        Canvas(modifier = Modifier.size(width = barWidth, height = barHeight)) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            val brush = Brush.verticalGradient(
                colors = listOf(sheenColor, mainColor),
            )
            if (line.isYang) {
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = radius,
                )
            } else {
                val yinGap = (size.width * 0.14f).coerceAtLeast(10.dp.toPx())
                val segW = (size.width - yinGap) / 2f
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset.Zero,
                    size = Size(segW, size.height),
                    cornerRadius = radius,
                )
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(segW + yinGap, 0f),
                    size = Size(segW, size.height),
                    cornerRadius = radius,
                )
            }
        }
        Text(
            text = when {
                line.isChanging && line.isYang -> stringResource(R.string.iching_marker_changing_yang)
                line.isChanging -> stringResource(R.string.iching_marker_changing_yin)
                else -> ""
            },
            color = colorScheme.onTertiaryContainer,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(markerWidth),
        )
    }
}

/** 典籍阅读面板：去分割线、去嵌套玻璃，以间距韵律 + 衬线排版 + 2dp 垂线强调呈现卦义与爻辞 */
@Composable
private fun UnifiedReadingSurface(
    question: String,
    primaryText: HexagramText,
    changingLineNumbers: List<Int>,
    selectedLinePos: Int?,
) {
    val hasInsight = primaryText.summary.isNotBlank() ||
        primaryText.advice.isNotBlank() ||
        primaryText.keywords.isNotEmpty()
    val hasJudgment = primaryText.judgment.isNotBlank()
    if (question.isBlank() && !hasInsight && !hasJudgment) return

    var expandAllLines by remember(primaryText.name) { mutableStateOf(changingLineNumbers.isEmpty()) }
    // 点击上方任意未展示的静爻时，自动展开全六爻便于定位对照
    LaunchedEffect(selectedLinePos) {
        if (selectedLinePos != null && selectedLinePos !in changingLineNumbers) {
            expandAllLines = true
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val scriptureBodyStyle = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = FontFamily.Serif,
        fontSize = 15.sp,
        lineHeight = 26.sp,
        lineHeightStyle = ClassicalLineHeightStyle,
    )

    GlassSurface(
        style = GlassStyle.Regular,
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        color = colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (question.isNotBlank()) {
                val questionBarColor = colorScheme.onPrimaryContainer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val barW = 2.5.dp.toPx()
                            drawRoundRect(
                                color = questionBarColor,
                                topLeft = Offset.Zero,
                                size = Size(barW, size.height),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                            )
                        }
                        .padding(start = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.iching_question_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = question,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            lineHeightStyle = ClassicalLineHeightStyle,
                        ),
                        color = colorScheme.onSurface,
                    )
                }
            }

            if (hasInsight) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (primaryText.keywords.isNotEmpty()) {
                        FlexBox(
                            config = {
                                wrap(FlexWrap.Wrap)
                                columnGap(8.dp)
                                rowGap(8.dp)
                            },
                        ) {
                            primaryText.keywords.forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .clip(ThemeCorners(99.dp))
                                        .background(colorScheme.surfaceContainerHigh)
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    if (primaryText.summary.isNotBlank()) {
                        Text(
                            text = primaryText.summary,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                lineHeight = 25.sp,
                                lineHeightStyle = ClassicalLineHeightStyle,
                            ),
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurface,
                        )
                    }
                    if (primaryText.advice.isNotBlank()) {
                        AdviceBlock(advice = primaryText.advice)
                    }
                }
            }

            if (hasJudgment) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.iching_judgment_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onPrimaryContainer,
                        )
                        if (primaryText.lines.isNotEmpty() && changingLineNumbers.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(ThemeCorners(99.dp))
                                    .clickable { expandAllLines = !expandAllLines }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (expandAllLines) R.string.iching_collapse_lines else R.string.iching_expand_all_lines
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onPrimaryContainer,
                                )
                                Icon(
                                    imageVector = if (expandAllLines) {
                                        Icons.Outlined.LineExpandLess
                                    } else {
                                        Icons.Outlined.LineExpandMore
                                    },
                                    contentDescription = null,
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                                )
                            }
                        }
                    }
                    Text(
                        text = primaryText.judgment,
                        style = scriptureBodyStyle,
                        color = colorScheme.onSurface,
                    )
                    if (primaryText.lines.isNotEmpty()) {
                        Column(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            primaryText.lines.forEachIndexed { idx, lineText ->
                                if (lineText.isBlank()) return@forEachIndexed
                                val pos = idx + 1
                                val isChanging = pos in changingLineNumbers
                                val isSelected = selectedLinePos == pos
                                if (!expandAllLines && !isChanging && !isSelected) return@forEachIndexed

                                val accentColor = when {
                                    isChanging -> colorScheme.onTertiaryContainer
                                    isSelected -> colorScheme.onPrimaryContainer
                                    else -> Color.Transparent
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ThemeCorners(10.dp))
                                        .then(
                                            if (isSelected) {
                                                Modifier
                                                    .background(colorScheme.surfaceContainerHigh)
                                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .then(
                                            if (accentColor != Color.Transparent) {
                                                Modifier
                                                    .drawBehind {
                                                        val barW = 2.dp.toPx()
                                                        drawRoundRect(
                                                            color = accentColor,
                                                            topLeft = Offset.Zero,
                                                            size = Size(barW, size.height),
                                                            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                                                        )
                                                    }
                                                    .padding(start = 10.dp)
                                            } else {
                                                Modifier
                                            }
                                        ),
                                ) {
                                    Text(
                                        text = "${linePositionName(pos)} · $lineText",
                                        style = scriptureBodyStyle,
                                        fontWeight = if (isChanging || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = when {
                                            isChanging -> colorScheme.onTertiaryContainer
                                            isSelected -> colorScheme.onSurface
                                            else -> colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 行动参考块：中文「宜…忌…」自动拆分双行对照，其余语种自然单段呈现 */
@Composable
private fun AdviceBlock(advice: String) {
    val colorScheme = MaterialTheme.colorScheme
    val yiJiPair = remember(advice) { parseYiJiAdvice(advice) }
    if (yiJiPair != null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ThemeCorners(14.dp))
                .background(colorScheme.surfaceContainerHigh)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AdviceTagRow(
                tag = yiJiPair.first.first,
                body = yiJiPair.first.second,
                tagBg = colorScheme.primaryContainer,
                tagFg = colorScheme.onPrimaryContainer,
            )
            AdviceTagRow(
                tag = yiJiPair.second.first,
                body = yiJiPair.second.second,
                tagBg = colorScheme.tertiaryContainer,
                tagFg = colorScheme.onTertiaryContainer,
            )
        }
    } else {
        Text(
            text = "${stringResource(R.string.iching_advice_label)} · $advice",
            style = MaterialTheme.typography.bodyMedium.copy(
                lineHeight = 22.sp,
                lineHeightStyle = ClassicalLineHeightStyle,
            ),
            color = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AdviceTagRow(
    tag: String,
    body: String,
    tagBg: Color,
    tagFg: Color,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .clip(ThemeCorners(6.dp))
                .background(tagBg)
                .padding(horizontal = 6.dp, vertical = 1.dp),
        ) {
            Text(
                text = tag,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = tagFg,
            )
        }
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium.copy(
                lineHeight = 22.sp,
                lineHeightStyle = ClassicalLineHeightStyle,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 识别「宜……，忌…… / 宜……；忌……」句式，返回 Pair(Pair("宜", text), Pair("忌", text)) */
private fun parseYiJiAdvice(advice: String): Pair<Pair<String, String>, Pair<String, String>>? {
    val trimmed = advice.trim()
    if (!trimmed.startsWith("宜")) return null
    val jiIndex = trimmed.indexOf("忌")
    if (jiIndex <= 1) return null
    val yiBody = trimmed.substring(1, jiIndex).trim().trimEnd('，', '；', '、', ',', ';', '。')
    val jiBody = trimmed.substring(jiIndex + 1).trim().trimEnd('。')
    if (yiBody.isBlank() || jiBody.isBlank()) return null
    return ("宜" to yiBody) to ("忌" to jiBody)
}

/** 爻位名(初爻…上爻),卦辞面板与顶部实时卦画共用 */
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
private fun AIInterpretationSection(
    state: IChingUiState,
    onSelectStyle: (InterpretationStyle) -> Unit,
    onGenerate: () -> Unit,
    onStop: () -> Unit,
    onAskFollowUp: () -> Unit,
) {
    GlassSurface(
        style = GlassStyle.Regular,
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.iching_ai_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )
            // 解读风格分段控件：古典义理 / 现代建议 / 简明决策
            GlassSegmentedButtonRow(
                options = InterpretationStyle.entries,
                selectedOption = state.selectedStyle,
                onOptionSelected = onSelectStyle,
                enabled = !state.isGeneratingAI,
                modifier = Modifier.fillMaxWidth(),
                label = { style ->
                    val labelRes = when (style) {
                        InterpretationStyle.CLASSICAL -> R.string.iching_style_classical
                        InterpretationStyle.MODERN -> R.string.iching_style_modern
                        InterpretationStyle.ACTION -> R.string.iching_style_action
                    }
                    Text(
                        text = stringResource(labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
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
                    GlassTonalButton(
                        onClick = onStop,
                        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineStop,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(com.shifenmiao.core.R.string.ai_duel_stop))
                    }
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
                    if (state.isGeneratingAI) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            GlassTonalButton(
                                onClick = onStop,
                                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineStop,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(com.shifenmiao.core.R.string.ai_duel_stop))
                            }
                        }
                    } else {
                        FlexBox(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            config = {
                                wrap(FlexWrap.Wrap)
                                justifyContent(FlexJustifyContent.End)
                                columnGap(10.dp)
                                rowGap(8.dp)
                            },
                        ) {
                            GlassTonalButton(
                                onClick = onGenerate,
                                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                            ) {
                                Icon(Icons.Outlined.LineRestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.iching_regenerate_ai))
                            }
                            GlassTonalButton(
                                onClick = onAskFollowUp,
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
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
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
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            justifyContent(FlexJustifyContent.End)
            columnGap(10.dp)
            rowGap(10.dp)
        },
    ) {
        GlassTonalButton(
            onClick = onCopy,
            modifier = Modifier.heightIn(min = 44.dp),
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        ) {
            Icon(Icons.Outlined.LineCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.iching_copy_result))
        }
        GlassTonalButton(
            onClick = onShareCard,
            modifier = Modifier.heightIn(min = 44.dp),
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        ) {
            Icon(Icons.Outlined.LineShare, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.iching_share_card))
        }
        PrimaryButton(
            text = stringResource(R.string.iching_new_cast),
            onClick = onReset,
            icon = Icons.Outlined.LineRestartAlt,
        )
    }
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
        modifier = Modifier.heightIn(min = 44.dp),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text)
    }
}
