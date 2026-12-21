/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.voicestudio.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAudioFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePublic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextFieldVisualPreset
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalIconButton
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SttProviderType
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import com.wanbaohe.voicestudio.component.VoiceStudioTab
import com.wanbaohe.voicestudio.component.VoiceStudioUiState
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

private val STT_LANGUAGE_OPTIONS = listOf(
    "", "zh-CN", "en-US", "ja-JP", "ko-KR", "es-ES", "fr-FR", "de-DE", "hi-IN", "ar-SA", "ru-RU",
)

@Composable
internal fun SpeechToTextScreen(component: VoiceStudioComponent, state: VoiceStudioUiState) {
    val context = LocalContext.current
    val recognition = component.recognition
    var micPermanentlyDenied by remember { mutableStateOf(false) }
    var languageSheetVisible by remember { mutableStateOf(false) }
    var providerSheetVisible by remember { mutableStateOf(false) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            micPermanentlyDenied = false
            recognition.start()
        } else {
            val activity = context.findActivity()
            micPermanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
            AppToastHost.showToast(R.string.voice_studio_mic)
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(recognition::importAudio)
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) {
        if (it != null) component.deliver(false, it)
    }

    // 顶部轻态上下文栏：识别语种 + 当前识别引擎（左对齐，与原型一致）
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            justifyContent(FlexJustifyContent.Start)
            columnGap(8.dp)
            rowGap(8.dp)
        },
    ) {
        StudioContextChip(
            icon = Icons.Outlined.LinePublic,
            label = sttLanguageLabel(state.sttLanguageTag),
            onClick = { languageSheetVisible = true },
            enabled = !state.isRecognizing,
        )
        StudioContextChip(
            icon = Icons.Outlined.LineSettings,
            label = sttProviderLabel(state.selectedSttProvider),
            onClick = {
                if (state.sttProviders.size > 1) providerSheetVisible = true
                else component.selectTab(VoiceStudioTab.SETTINGS)
            },
            enabled = !state.isRecognizing,
        )
    }

    if (state.sttStatus == null) {
        GlassLinearProgressIndicator(Modifier.fillMaxWidth())
    }

    if (state.sttStatus is SpeechEngineStatus.Unavailable) {
        SttUnavailableCard(context)
    }

    val selectedMissingModel = state.sttStatus as? SpeechEngineStatus.ModelMissing
    if (!state.isRecognizing && selectedMissingModel != null) {
        val sizeText = selectedMissingModel.sizeHintBytes?.let { Formatter.formatShortFileSize(context, it) }
        val desc = listOfNotNull(
            stringResource(R.string.voice_studio_download_model_desc),
            sizeText,
        ).joinToString(" · ")
        StudioActionCard(
            icon = Icons.Outlined.LineDownload,
            title = stringResource(R.string.voice_studio_download_model),
            subtitle = desc,
            onClick = component::openModels,
        )
    }

    if (micPermanentlyDenied) {
        MicPermissionDeniedCard(context)
    }

    // 中央核心录音舞台：放射状音浪环 + 大圆录音按钮 + 状态提示与计时器
    VoiceRecordHero(
        state = state,
        rmsLevel = recognition.rmsLevel,
        onRecordClick = {
            when {
                state.isRecognizing -> recognition.finish()
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED -> {
                    micPermanentlyDenied = false
                    recognition.start()
                }
                else -> permission.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
    )

    StudioError(
        message = state.sttError,
        modifier = Modifier.fillMaxWidth(),
    )

    // 实时转写卡片：标题 + 快捷复制/清空(撤销) + 可编辑文本区 + 底部导出与送合成
    val textFieldState = rememberTextFieldState(initialText = state.sttFinalText)
    val latestText by rememberUpdatedState(state.sttFinalText)
    LaunchedEffect(state.sttFinalText) {
        if (textFieldState.text.toString() != state.sttFinalText) {
            textFieldState.setTextAndPlaceCursorAtEnd(state.sttFinalText)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { edited ->
            if (edited != latestText) recognition.edit(edited)
        }
    }

    LiveTranscriptCard(
        state = state,
        textFieldState = textFieldState,
        onCopy = {
            context.getSystemService(ClipboardManager::class.java)
                ?.setPrimaryClip(ClipData.newPlainText(null, state.sttFinalText))
            AppToastHost.showToast(R.string.voice_studio_copied)
        },
        onClear = recognition::clearWithUndo,
        onUndo = recognition::undoClear,
        onSave = { save.launch("OneBox.txt") },
        onShare = { component.deliver(false) },
        onSendToTts = {
            component.sendToSynthesis(state.sttFinalText)
            component.selectTab(VoiceStudioTab.TTS)
        },
    )

    // 底部次级能力卡：缺模型引导下载（若顶部已展示同类提示则避免重复），模型就绪后切换为音视频导入入口
    val missingModel = state.fileStatus as? SpeechEngineStatus.ModelMissing
    if (!state.isRecognizing && missingModel != null && selectedMissingModel == null) {
        val sizeText = missingModel.sizeHintBytes?.let { Formatter.formatShortFileSize(context, it) }
        val desc = listOfNotNull(
            stringResource(R.string.voice_studio_download_model_desc),
            sizeText,
        ).joinToString(" · ")
        StudioActionCard(
            icon = Icons.Outlined.LineDownload,
            title = stringResource(R.string.voice_studio_download_model),
            subtitle = desc,
            onClick = component::openModels,
        )
    } else if (!state.isRecognizing && state.fileStatus == SpeechEngineStatus.Ready) {
        StudioActionCard(
            icon = Icons.Outlined.LineAudioFile,
            title = stringResource(R.string.voice_studio_import_media),
            subtitle = stringResource(R.string.voice_studio_import),
            onClick = { picker.launch(arrayOf("audio/*", "video/*")) },
        )
    }

    val sttProviderEntries = remember(state.sttProviders) {
        state.sttProviders.map { it.providerType }
    }
    EnhancedModalBottomSheet(
        visible = providerSheetVisible,
        onDismiss = { providerSheetVisible = it },
        title = stringResource(R.string.voice_studio_tab_stt),
    ) {
        DataSelector(
            value = state.selectedSttProvider,
            onValueChange = {
                recognition.select(it)
                providerSheetVisible = false
            },
            entries = sttProviderEntries,
            title = null,
            titleIcon = null,
            itemContentText = { type -> sttProviderLabel(type) },
            canExpand = false,
            wrapItems = true,
            behaveAsContainer = false,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier.navigationBarsPadding(),
        )
    }

    EnhancedModalBottomSheet(
        visible = languageSheetVisible,
        onDismiss = { languageSheetVisible = it },
        title = stringResource(R.string.voice_studio_language_auto),
    ) {
        DataSelector(
            value = state.sttLanguageTag,
            onValueChange = {
                recognition.selectLanguage(it)
                languageSheetVisible = false
            },
            entries = STT_LANGUAGE_OPTIONS,
            title = null,
            titleIcon = null,
            itemContentText = { tag -> sttLanguageLabel(tag) },
            canExpand = false,
            wrapItems = true,
            behaveAsContainer = false,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier.navigationBarsPadding(),
        )
    }
}

@Composable
private fun VoiceRecordHero(
    state: VoiceStudioUiState,
    rmsLevel: StateFlow<Float>,
    onRecordClick: () -> Unit,
) {
    val enabled = !state.finishing && (state.isRecognizing || state.sttStatus == SpeechEngineStatus.Ready)
    val isLiveMic = state.liveMicActive && !state.finishing
    val buttonContainerColor by animateColorAsState(
        targetValue = if (state.isRecognizing) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        label = "recordHeroContainer",
    )
    val buttonContentColor by animateColorAsState(
        targetValue = if (state.isRecognizing) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        label = "recordHeroContent",
    )
    val actionDesc = stringResource(
        when {
            state.importing -> R.string.cancel
            state.isRecognizing -> R.string.voice_studio_stop
            else -> R.string.voice_studio_record
        }
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(196.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (state.importing) {
                if (state.importProgress in 1..99) {
                    GlassCircularProgressIndicator(
                        progress = { state.importProgress / 100f },
                        modifier = Modifier.size(160.dp),
                        strokeWidth = 5.dp,
                    )
                } else {
                    GlassCircularProgressIndicator(
                        modifier = Modifier.size(160.dp),
                        strokeWidth = 5.dp,
                    )
                }
            } else {
                RadialMicVisualizer(
                    rmsLevel = rmsLevel,
                    isActive = isLiveMic,
                    isErrorTone = state.isRecognizing,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            GlassSurface(
                onClick = onRecordClick,
                enabled = enabled,
                shape = CircleShape,
                pressedShape = CircleShape,
                color = buttonContainerColor,
                contentColor = buttonContentColor,
                style = GlassStyle.Dense,
                borderWidth = 0.dp,
                modifier = Modifier
                    .size(116.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = actionDesc
                    },
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.finishing) {
                        GlassCircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            color = buttonContentColor,
                            strokeWidth = 3.dp,
                        )
                    } else {
                        Icon(
                            imageVector = when {
                                state.importing -> Icons.Outlined.LineClose
                                state.isRecognizing -> Icons.Outlined.LineStop
                                else -> Icons.Outlined.LineMic
                            },
                            contentDescription = null,
                            tint = buttonContentColor,
                            modifier = Modifier.size(42.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(
                when {
                    state.importing || state.finishing -> R.string.voice_studio_fg_transcribing
                    state.isRecognizing -> R.string.ai_voice_tap_to_finish
                    else -> R.string.voice_studio_tap_to_record
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(4.dp))

        RecordingTimer(
            since = state.recordingSince,
            limitMs = if (state.selectedSttProvider == SttProviderType.CLOUD) CLOUD_LIMIT_MS else null,
        )

        if (state.selectedSttProvider == SttProviderType.CLOUD && !state.isRecognizing) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.voice_studio_cloud_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

/**
 * 放射状音浪刻度环：独立订阅高频 [rmsLevel]，仅在 onDrawBehind 阶段读动画值，零整页重组。
 */
@Composable
private fun RadialMicVisualizer(
    rmsLevel: StateFlow<Float>,
    isActive: Boolean,
    isErrorTone: Boolean,
    modifier: Modifier = Modifier,
) {
    val rawRms by rmsLevel.collectAsStateWithLifecycle()
    val smoothRms = animateFloatAsState(
        targetValue = if (isActive) rawRms.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 90),
        label = "radialRmsSmooth",
    )
    val activeBlend = animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "radialActiveBlend",
    )
    val wavePhase = if (isActive) {
        rememberInfiniteTransition(label = "radialWaveLoop").animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "radialWavePhase",
        )
    } else {
        remember { mutableStateOf(0f) }
    }
    val tickColor by animateColorAsState(
        targetValue = if (isErrorTone) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        label = "radialTickColor",
    )

    Box(
        modifier = modifier.drawWithCache {
            val count = RADIAL_TICK_COUNT
            val unitCos = FloatArray(count)
            val unitSin = FloatArray(count)
            val step = (2.0 * PI / count).toFloat()
            for (i in 0 until count) {
                val angle = i * step - (PI / 2.0).toFloat()
                unitCos[i] = cos(angle)
                unitSin[i] = sin(angle)
            }
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val half = min(size.width, size.height) * 0.5f
            val innerR = half * 0.70f
            val baseLen = half * 0.13f
            val extraLen = half * 0.15f
            val strokePx = 3.dp.toPx()

            onDrawBehind {
                val rms = smoothRms.value
                val active = activeBlend.value
                val phase = wavePhase.value

                for (i in 0 until count) {
                    val idleJitter = 0.85f + 0.15f * sin(i * 0.75f)
                    val dynamicWave = 0.35f + 0.65f * (sin(phase + i * 0.45f) * 0.5f + 0.5f)
                    val len = baseLen * idleJitter + extraLen * active * (0.28f + 0.72f * rms) * dynamicWave
                    val alpha = 0.24f + 0.52f * active * (0.35f + 0.65f * rms * dynamicWave)
                    val cosA = unitCos[i]
                    val sinA = unitSin[i]
                    drawLine(
                        color = tickColor.copy(alpha = alpha.coerceIn(0.18f, 0.86f)),
                        start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                        end = Offset(cx + cosA * (innerR + len), cy + sinA * (innerR + len)),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                    )
                }
            }
        },
    )
}

@Composable
private fun LiveTranscriptCard(
    state: VoiceStudioUiState,
    textFieldState: TextFieldState,
    onCopy: () -> Unit,
    onClear: () -> Unit,
    onUndo: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onSendToTts: () -> Unit,
) {
    val text = state.sttFinalText
    val canUndo = text.isBlank() && state.clearedSttSnapshot != null && !state.isRecognizing
    val iconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = studioCardShape(),
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.voice_studio_live_transcript),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (canUndo) {
                    GlassTonalIconButton(
                        onClick = onUndo,
                        colors = iconButtonColors,
                        style = GlassStyle.Regular,
                        glassBorderWidth = 0.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineUndo,
                            contentDescription = stringResource(R.string.voice_studio_undo),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                GlassTonalIconButton(
                    onClick = onCopy,
                    enabled = text.isNotBlank(),
                    colors = iconButtonColors,
                    style = GlassStyle.Regular,
                    glassBorderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineCopy,
                        contentDescription = stringResource(R.string.copy),
                        modifier = Modifier.size(18.dp),
                    )
                }
                GlassTonalIconButton(
                    onClick = onClear,
                    enabled = text.isNotBlank() && !state.isRecognizing,
                    colors = iconButtonColors,
                    style = GlassStyle.Regular,
                    glassBorderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineDeleteOutline,
                        contentDescription = stringResource(R.string.clear),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (state.isRecognizing && state.sttPartialText.isNotBlank()) {
                Text(
                    text = state.sttPartialText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            GlassOutlinedTextField(
                state = textFieldState,
                placeholder = {
                    Text(
                        text = stringResource(R.string.voice_studio_transcript_placeholder),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4, maxHeightInLines = 12),
                style = GlassStyle.Thin,
                visualPreset = GlassTextFieldVisualPreset.Quiet,
                glassBorderWidth = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = text.length.toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )

            if (text.isNotBlank() && !state.isRecognizing) {
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    GlassTonalButton(
                        onClick = onSave,
                        borderWidth = 0.dp,
                    ) {
                        ButtonIconText(Icons.Outlined.LineSave, stringResource(R.string.save_file))
                    }
                    GlassTonalButton(
                        onClick = onShare,
                        borderWidth = 0.dp,
                    ) {
                        ButtonIconText(Icons.Outlined.LineShare, stringResource(R.string.voice_studio_share))
                    }
                    GlassButton(onClick = onSendToTts) {
                        ButtonIconText(Icons.Outlined.LineVolumeUp, stringResource(R.string.voice_studio_tab_tts))
                    }
                }
            }
        }
    }
}

@Composable
private fun SttUnavailableCard(context: Context) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = studioCardShape(),
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.ai_input_voice_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    justifyContent(FlexJustifyContent.End)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                GlassTonalButton(
                    onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }
                            .onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                    },
                    borderWidth = 0.dp,
                ) {
                    ButtonIconText(Icons.Outlined.LineSettings, stringResource(R.string.voice_studio_system_voice_settings))
                }
            }
        }
    }
}

@Composable
private fun MicPermissionDeniedCard(context: Context) {
    GlassCard(
        onClick = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            )
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
            }
        },
        modifier = Modifier.fillMaxWidth(),
        shape = studioCardShape(),
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.voice_studio_mic),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.voice_studio_open_app_settings),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun sttLanguageLabel(tag: String): String {
    if (tag.isBlank()) return stringResource(R.string.voice_studio_language_auto)
    val locale = remember(tag) { Locale.forLanguageTag(tag) }
    return locale.getDisplayLanguage(Locale.getDefault()).ifBlank { tag }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** 录音计时: 单独组合项按秒刷新, 空闲时稳定占位 00:00 避免跳动 */
@Composable
private fun RecordingTimer(since: Long?, limitMs: Long?) {
    var elapsed by remember(since) { mutableLongStateOf(0L) }
    LaunchedEffect(since) {
        if (since == null) {
            elapsed = 0L
            return@LaunchedEffect
        }
        while (true) {
            elapsed = SystemClock.elapsedRealtime() - since
            delay(1000 - elapsed % 1000)
        }
    }
    val shown = if (since == null) 0L else (limitMs?.let { elapsed.coerceAtMost(it) } ?: elapsed)
    val near = since != null && limitMs != null && limitMs - elapsed <= 10_000
    val formatted = listOfNotNull(
        formatMmSs(shown / 1000),
        limitMs?.let { formatMmSs(it / 1000) },
    ).joinToString(" / ")

    Text(
        text = formatted,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = "tnum",
        ),
        color = if (near) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
}

private fun formatMmSs(seconds: Long): String {
    val raw = DateUtils.formatElapsedTime(seconds)
    return if (raw.length == 4 && raw[1] == ':') "0$raw" else raw
}

private const val RADIAL_TICK_COUNT = 40

/** 云端录音上限, 与 VoiceRecognizer.MAX_DURATION_MS / 网关 voiceSelfMaxSeconds 一致 */
private const val CLOUD_LIMIT_MS = 60_000L
