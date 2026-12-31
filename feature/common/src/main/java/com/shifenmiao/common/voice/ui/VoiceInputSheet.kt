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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.voice.AsrState
import com.shifenmiao.common.voice.VoiceInputEngine
import com.shifenmiao.common.voice.VoiceRecognizer
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.wanbaohe.common.speech.SpeechAccess
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * 语音输入录音面板(百度 / 自建 FunASR)。百度门控已在入口 [rememberVoiceInputLauncher] 完成, 面板只负责成功后的计费结算。
 *
 * 布局遵循「顶栏状态 + 右上角关闭 → 中部实时转写文本 → 底部声波律动 + 明确完成按钮」：
 * - 右上角关闭 / 下滑 / 点遮罩 = 取消并关闭；
 * - 底部「完成」按钮（兼容点击声波区）= 结束收音并等待终帧回填，点击后立即进入收尾反馈态。
 */
@Composable
fun VoiceInputSheet(
    visible: Boolean,
    recognizer: VoiceRecognizer,
    onResult: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state by recognizer.state.collectAsState()
    // 已终结(成功/失败/取消)标记,防止重复回调 onResult/onDismiss
    var terminated by remember { mutableStateOf(false) }
    // 用户已点击完成、正在等待服务端返回终帧
    var isFinishing by remember { mutableStateOf(false) }
    // 录音已持续秒数(对应 60s 上限)
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    val isRecordingActive = visible && !isFinishing &&
        (state is AsrState.Listening || state is AsrState.SegmentFinal)
    val canFinish = isRecordingActive

    LaunchedEffect(visible) {
        if (!visible) {
            isFinishing = false
            elapsedSeconds = 0
            return@LaunchedEffect
        }
        terminated = false
        isFinishing = false
        elapsedSeconds = 0
        // 先作废并清掉上一轮残留状态(例如面板被划走之后最终结果才到), 再开新一轮
        recognizer.cancel()
        val auth = recognizer.prepare()
        if (auth == null) {
            terminated = true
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

    LaunchedEffect(isRecordingActive) {
        if (!isRecordingActive) return@LaunchedEffect
        while (true) {
            delay(1000L)
            elapsedSeconds++
        }
    }

    val dismissAndCancel: () -> Unit = {
        if (!terminated) {
            terminated = true
            isFinishing = false
            recognizer.cancel()
            onDismiss()
        }
    }

    val triggerFinish: () -> Unit = {
        if (canFinish) {
            isFinishing = true
            recognizer.finish()
        }
    }

    val headerTitle = stringResource(
        if (state is AsrState.Connecting || state is AsrState.Idle) {
            R.string.ai_voice_connecting
        } else {
            R.string.ai_voice_listening
        }
    )

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { isVisible ->
            if (!isVisible) dismissAndCancel()
        },
        title = headerTitle,
        showCloseButton = true,
        onClose = dismissAndCancel,
        startContent = {
            if (elapsedSeconds > 0 || isRecordingActive) {
                val minutes = elapsedSeconds / 60
                val seconds = elapsedSeconds % 60
                val timerText = remember(minutes, seconds) {
                    String.format(Locale.US, "%02d:%02d", minutes, seconds)
                }
                Text(
                    text = timerText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (elapsedSeconds >= WARN_SECONDS) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        },
    ) {
        val rmsState = recognizer.rms.collectAsState()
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 中部实时转写区：置于视觉中心，方便边说边核对
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                style = GlassStyle.Thin,
                shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 84.dp, max = 160.dp)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = if (displayText.isBlank()) {
                        Alignment.Center
                    } else {
                        Alignment.TopStart
                    },
                ) {
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 轻量水平声波律动：直观反映收音音量，同时兼容点击完成
            val finishDesc = stringResource(R.string.done)
            VoiceWaveformCanvas(
                isActive = isRecordingActive,
                rmsState = rmsState,
                activeColor = MaterialTheme.colorScheme.onPrimaryContainer,
                idleColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .semantics { contentDescription = finishDesc }
                    .clickable(
                        enabled = canFinish,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = triggerFinish,
                    ),
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 明确的主操作按钮：直接表达「完成」，点击后立刻切换为收尾中状态
            GlassButton(
                onClick = triggerFinish,
                enabled = canFinish,
                shape = ThemeCorners(999.dp),
                pressedShape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                modifier = Modifier.widthIn(min = 148.dp),
            ) {
                if (isFinishing) {
                    GlassCircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.LineCheckCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.done),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * 原生 Compose Canvas 水平声波条（对称律动 + 随实时 RMS 起伏）。
 * 动画与音量 State 均在 onDrawBehind 绘制阶段读取，零每帧重组。
 */
@Composable
private fun VoiceWaveformCanvas(
    isActive: Boolean,
    rmsState: State<Float>,
    activeColor: Color,
    idleColor: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "voiceWaveformLoop")
    val wavePhase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "voiceWavePhase",
    )
    val activeBlend = animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "voiceWaveActiveBlend",
    )
    val smoothRms = animateFloatAsState(
        targetValue = if (isActive) rmsState.value.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing),
        label = "voiceWaveRms",
    )

    Box(
        modifier = modifier.drawWithCache {
            val barCount = WAVE_BAR_COUNT
            val centerIndex = (barCount - 1) * 0.5f
            val barWidth = 4.dp.toPx()
            val barGap = 5.dp.toPx()
            val totalWidth = barCount * barWidth + (barCount - 1) * barGap
            val startX = (size.width - totalWidth) * 0.5f
            val centerY = size.height * 0.5f
            val minBarHeight = 5.dp.toPx()
            val maxBarHeight = (size.height * 0.92f).coerceAtLeast(minBarHeight)
            val cornerRadius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)

            onDrawBehind {
                val phase = wavePhase.value
                val active = activeBlend.value
                val rms = smoothRms.value

                for (i in 0 until barCount) {
                    val normDist = abs(i - centerIndex) / centerIndex
                    // 中间高、两侧柔和衰减的包络曲线
                    val envelope = 1f - normDist * normDist * 0.72f
                    val wave = (sin(phase + i * 0.55f) * 0.5f + 0.5f)
                    val idleBreath = 0.14f + 0.18f * wave
                    val voiceBoost = rms * (0.55f + 0.45f * wave)
                    val amplitude = ((idleBreath + voiceBoost) * envelope).coerceIn(0f, 1f) * active

                    val barHeight = minBarHeight + (maxBarHeight - minBarHeight) * amplitude
                    val x = startX + i * (barWidth + barGap)
                    val top = centerY - barHeight * 0.5f
                    val barColor = if (active > 0.05f) {
                        activeColor.copy(alpha = (0.35f + 0.65f * envelope) * active + 0.25f * (1f - active))
                    } else {
                        idleColor.copy(alpha = 0.28f)
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = cornerRadius,
                    )
                }
            }
        },
    )
}

private const val WAVE_BAR_COUNT = 21
private const val WARN_SECONDS = 50
