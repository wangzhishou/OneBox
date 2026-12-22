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

package com.shifenmiao.common.voice.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.voice.AsrState
import com.shifenmiao.common.voice.VoiceInputEngine
import com.shifenmiao.common.voice.VoiceRecognizer
import com.shifenmiao.common.voice.resolveVoiceInputEngine
import com.shifenmiao.core.R
import com.shifenmiao.storage.RemoteConfigStorage
import com.wanbaohe.common.speech.SpeechAccess
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * 语音输入录音面板(讯飞 / 百度 / 自建 FunASR)。
 *
 * 打开后先经 [VoiceRecognizer.prepare] 获取本轮连接参数,再开始流式识别;
 * 中部麦克风按钮随 [VoiceRecognizer.rms] 做脉冲缩放,点击 = 提前说完;
 * 下滑/点外部 = 放弃(不回填);识别完成后结果经 [onResult] 回填并自动关闭。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceInputSheet(
    visible: Boolean,
    recognizer: VoiceRecognizer,
    onResult: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val state by recognizer.state.collectAsState()
    val rms by recognizer.rms.collectAsState()
    // 已终结(成功/失败)标记,防止重复回调 onResult/onDismiss
    var terminated by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // 先作废并清掉上一轮残留状态(例如面板被划走之后最终结果才到), 再开新一轮
        recognizer.cancel()
        val initialEngine = resolveVoiceInputEngine(RemoteConfigStorage.getRemoteConfig().voiceInput)
        if (initialEngine == VoiceInputEngine.BAIDU) {
            val granted = SpeechAccess.authorize(1, source = SpeechAccess.SOURCE_VOICE_ASR)
            if (!granted) {
                onDismiss()
                return@LaunchedEffect
            }
        }
        val auth = recognizer.prepare()
        if (auth == null) {
            AppToastHost.showToast(R.string.ai_voice_error)
            onDismiss()
            return@LaunchedEffect
        }
        val isBaiduSession = auth.engine == VoiceInputEngine.BAIDU
        recognizer.start(auth, scope)
        // 直接收集 start() 之后产生的状态: 不会再消费到打开瞬间捕获的旧值
        // (修 bug: 第二次打开面板时把上一次的识别结果又回填一遍)
        recognizer.state.collect { s ->
            if (terminated) return@collect
            when (s) {
                // 停顿处的本段定稿: 立刻回填输入框, 面板继续收音(继续说时前面的话不会被冲掉)
                is AsrState.SegmentFinal -> if (s.text.isNotBlank()) onResult(s.text)

                is AsrState.Finished -> {
                    terminated = true
                    if (s.text.isNotBlank()) onResult(s.text)
                    if (isBaiduSession && s.fullText.isNotBlank()) {
                        SpeechAccess.charge(
                            SpeechAccess.cost(s.fullText),
                            source = SpeechAccess.SOURCE_VOICE_ASR,
                        )
                    }
                    recognizer.cancel()
                    onDismiss()
                }

                is AsrState.TimedOut -> {
                    terminated = true
                    if (s.text.isNotBlank()) onResult(s.text)
                    recognizer.cancel()
                    AppToastHost.showToast(R.string.ai_chat_error_title_timeout)
                    onDismiss()
                }

                is AsrState.Error -> {
                    terminated = true
                    android.util.Log.w("VoiceInputSheet", "asr failed: ${s.message}")
                    recognizer.cancel()
                    AppToastHost.showToast(R.string.ai_voice_error)
                    onDismiss()
                }

                else -> Unit
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            recognizer.cancel()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(
                    if (state is AsrState.Connecting) R.string.ai_voice_connecting else R.string.ai_voice_listening
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(24.dp))

            // 大号语音按钮:原生 Compose Canvas 律动动画(96dp,与原圆形按钮同尺寸),
            // 不再叠加玻璃圆背景;直接读取 Material3 主题色(麦克风 → onPrimaryContainer,
            // 同心律动环 → 主题主色系),整体随录音音量做 1.0~1.25 倍脉冲缩放
            val targetScale = 1f + rms.coerceIn(0f, 1f) * 0.25f
            val pulseScale by animateFloatAsState(targetValue = targetScale, label = "rmsPulse")
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
                    .size(96.dp)
                    .clickable(enabled = state is AsrState.Listening) { recognizer.finish() },
                contentAlignment = Alignment.Center
            ) {
                VoiceRecordingCanvas(
                    isListening = state is AsrState.Listening,
                    colorScheme = MaterialTheme.colorScheme,
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics {
                            contentDescription = context.getString(R.string.ai_voice_tap_to_finish)
                        }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.ai_voice_tap_to_finish),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))

            // 累计已定稿 + 当前句中间结果, 说完一句停顿后前文仍保留在面板中
            val displayText = when (val s = state) {
                is AsrState.Listening -> s.committed + s.partialText
                is AsrState.SegmentFinal -> s.committed
                is AsrState.Finished -> s.fullText
                is AsrState.TimedOut -> s.fullText
                else -> ""
            }
            val scrollState = rememberScrollState()
            LaunchedEffect(displayText) {
                scrollState.animateScrollTo(scrollState.maxValue)
            }
            Text(
                text = displayText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp, max = 120.dp)
                    .verticalScroll(scrollState)
            )
        }
    }
}

/**
 * 原生 Compose Canvas 语音录制律动动画（替代原 voice_recording.json Lottie）。
 * 动画 State 仅在 onDrawBehind 绘制阶段读取，零每帧重组。
 */
@Composable
private fun VoiceRecordingCanvas(
    isListening: Boolean,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "voiceRecordingLoop")
    // 主律动相位（0..2π，约 1.5s 一个脉冲周期）
    val pulsePhase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "voicePulsePhase",
    )
    // 外圈扩散波纹进度（0..1）
    val rippleProgress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "voiceRipple",
    )
    // 录音中 / 等待中平滑过渡
    val activeBlend = animateFloatAsState(
        targetValue = if (isListening) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "voiceActiveBlend",
    )

    Box(
        modifier = modifier.drawWithCache {
            val s = min(size.width, size.height)
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val baseRadius = s * 0.194f
            val micStrokeWidth = (s * 0.016f).coerceAtLeast(2f)
            val micStroke = Stroke(width = micStrokeWidth, cap = StrokeCap.Round)

            onDrawBehind {
                val phase = pulsePhase.value
                val ripple = rippleProgress.value
                val active = activeBlend.value

                // 归一化正弦波 0..1，各同心环带轻微相位差以形成层叠律动感
                val wave01 = (sin(phase) * 0.5f + 0.5f) * active
                val wave02 = (sin(phase - 0.35f) * 0.5f + 0.5f) * active
                val wave03 = (sin(phase - 0.70f) * 0.5f + 0.5f) * active

                // 1. 最外层扩散淡出波纹（对应 transparent2：1.0x -> 2.34x）
                if (active > 0.01f) {
                    val outerRippleRadius = baseRadius * (1f + 1.34f * ripple)
                    val outerRippleAlpha = (1f - ripple) * 0.45f * active
                    if (outerRippleAlpha > 0.01f) {
                        drawCircle(
                            color = colorScheme.onTertiaryContainer.copy(alpha = outerRippleAlpha),
                            radius = outerRippleRadius,
                            center = Offset(cx, cy),
                        )
                    }

                    // 2. 次外层呼吸光晕（对应 transparent1：1.0x -> 2.24x）
                    val haloRadius = baseRadius * (1.10f + 1.14f * wave03)
                    val haloAlpha = (0.08f + 0.14f * wave03) * active
                    drawCircle(
                        color = colorScheme.primaryContainer.copy(alpha = haloAlpha),
                        radius = haloRadius,
                        center = Offset(cx, cy),
                    )
                }

                // 3. 第三层律动环（对应 03：1.0x -> 1.95x）
                drawCircle(
                    color = colorScheme.onSecondaryContainer.copy(alpha = 0.28f + 0.35f * active),
                    radius = baseRadius * (1f + 0.95f * wave03),
                    center = Offset(cx, cy),
                )

                // 4. 第二层律动环（对应 02：1.0x -> 1.62x）
                drawCircle(
                    color = colorScheme.onTertiaryContainer.copy(alpha = 0.55f + 0.30f * active),
                    radius = baseRadius * (1f + 0.62f * wave02),
                    center = Offset(cx, cy),
                )

                // 5. 核心背景实心圆（对应 01 / 04：1.0x -> 1.30x）
                drawCircle(
                    color = colorScheme.primaryContainer,
                    radius = baseRadius * (1f + 0.30f * wave01),
                    center = Offset(cx, cy),
                )

                // 6. 中心麦克风图标（对应 pill top / pill down / Half rign / base）
                val micColor = colorScheme.onPrimaryContainer
                val capsuleW = s * 0.092f
                val capsuleH = s * 0.165f
                val capsuleCenterY = cy - s * 0.032f
                // 麦克风胶囊本体
                drawRoundRect(
                    color = micColor,
                    topLeft = Offset(cx - capsuleW * 0.5f, capsuleCenterY - capsuleH * 0.5f),
                    size = Size(capsuleW, capsuleH),
                    cornerRadius = CornerRadius(capsuleW * 0.5f),
                    style = micStroke,
                )
                // 下方半圆托架（Half rign）
                val cradleDiameter = s * 0.155f
                val cradleCenterY = cy - s * 0.008f
                drawArc(
                    color = micColor,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - cradleDiameter * 0.5f, cradleCenterY - cradleDiameter * 0.5f),
                    size = Size(cradleDiameter, cradleDiameter),
                    style = micStroke,
                )
                // 底部支架竖线（base）
                val stemTop = cradleCenterY + cradleDiameter * 0.5f
                val stemBottom = stemTop + s * 0.048f
                drawLine(
                    color = micColor,
                    start = Offset(cx, stemTop),
                    end = Offset(cx, stemBottom),
                    strokeWidth = micStrokeWidth,
                    cap = StrokeCap.Round,
                )
                // 底座横线
                drawLine(
                    color = micColor,
                    start = Offset(cx - s * 0.042f, stemBottom),
                    end = Offset(cx + s * 0.042f, stemBottom),
                    strokeWidth = micStrokeWidth,
                    cap = StrokeCap.Round,
                )
            }
        },
    )
}
