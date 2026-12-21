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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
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
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SttProviderType
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import com.wanbaohe.voicestudio.component.VoiceStudioTab
import com.wanbaohe.voicestudio.component.VoiceStudioUiState
import java.util.Locale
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

    // 顶部轻态上下文栏：当前识别引擎 + 语种切换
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
            onClick = { languageSheetVisible = true },
            enabled = !state.isRecognizing,
        ) {
            ButtonIconText(
                Icons.Outlined.LinePublic,
                sttLanguageLabel(state.sttLanguageTag),
            )
        }
        GlassTonalButton(
            onClick = { component.selectTab(VoiceStudioTab.SETTINGS) },
            enabled = !state.isRecognizing,
        ) {
            ButtonIconText(
                Icons.Outlined.LineSettings,
                stringResource(
                    if (state.selectedSttProvider == SttProviderType.CLOUD) R.string.voice_studio_cloud
                    else R.string.ai_input_system
                ),
            )
        }
    }

    if (state.sttStatus == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }

    if (state.sttStatus is SpeechEngineStatus.Unavailable) {
        Text(stringResource(R.string.ai_input_voice_unavailable))
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            GlassTonalButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }
                    .onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }) {
                ButtonIconText(Icons.Outlined.LineSettings, stringResource(R.string.voice_studio_system_voice_settings))
            }
        }
    }

    if (micPermanentlyDenied) {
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

    // 主操作区：导入音视频 + 开始/停止录音
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            justifyContent(FlexJustifyContent.End)
            columnGap(8.dp)
            rowGap(8.dp)
        },
    ) {
        if (!state.isRecognizing && state.fileStatus == SpeechEngineStatus.Ready) {
            GlassTonalButton(
                onClick = { picker.launch(arrayOf("audio/*", "video/*")) },
            ) {
                ButtonIconText(Icons.Outlined.LineFileOpen, stringResource(R.string.voice_studio_import_media))
            }
        }
        GlassButton(
            enabled = !state.finishing && (state.isRecognizing || state.sttStatus == SpeechEngineStatus.Ready),
            onClick = {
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
        ) {
            val actionIcon = when {
                state.importing -> Icons.Outlined.LineClose
                state.isRecognizing -> Icons.Outlined.LineStop
                else -> Icons.Outlined.LineMic
            }
            val actionLabel = stringResource(
                when {
                    state.importing -> R.string.cancel
                    state.isRecognizing -> R.string.voice_studio_stop
                    else -> R.string.voice_studio_record
                }
            )
            ButtonIconText(actionIcon, actionLabel)
        }
    }

    if (state.selectedSttProvider == SttProviderType.CLOUD && !state.isRecognizing) {
        Text(
            text = stringResource(R.string.voice_studio_cloud_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.End,
        )
    }

    if (state.isRecognizing) {
        state.recordingSince?.let {
            RecordingTimer(it, if (state.selectedSttProvider == SttProviderType.CLOUD) CLOUD_LIMIT_MS else null)
        }
        if (state.finishing || (state.importing && state.importProgress == 100)) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else if (state.importing) {
            LinearProgressIndicator(
                progress = { state.importProgress / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            MicLevelIndicator(recognition.rmsLevel)
        }
        if (state.sttPartialText.isNotBlank()) Text(state.sttPartialText)
    }

    StudioError(state.sttError)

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

    GlassOutlinedTextField(
        state = textFieldState,
        label = { Text(stringResource(R.string.voice_studio_tab_stt)) },
        supportingText = if (state.sttFinalText.isNotEmpty()) {
            { Text(state.sttFinalText.length.toString()) }
        } else {
            null
        },
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 6, maxHeightInLines = 14),
        modifier = Modifier.fillMaxWidth(),
    )

    val text = state.sttFinalText
    if (text.isBlank() && state.clearedSttSnapshot != null && !state.isRecognizing) {
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            GlassTonalButton(onClick = recognition::undoClear) {
                ButtonIconText(Icons.Outlined.LineUndo, stringResource(R.string.voice_studio_undo))
            }
        }
    } else if (text.isNotBlank() && !state.isRecognizing) {
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            GlassTonalButton(onClick = {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(null, text))
                AppToastHost.showToast(R.string.voice_studio_copied)
            }) { ButtonIconText(Icons.Outlined.LineCopy, stringResource(R.string.copy)) }
            GlassTonalButton(onClick = { save.launch("OneBox.txt") }) {
                ButtonIconText(Icons.Outlined.LineSave, stringResource(R.string.save_file))
            }
            GlassTonalButton(onClick = { component.deliver(false) }) {
                ButtonIconText(Icons.Outlined.LineShare, stringResource(R.string.voice_studio_share))
            }
            GlassTonalButton(onClick = recognition::clearWithUndo) {
                ButtonIconText(Icons.Outlined.LineClear, stringResource(R.string.clear))
            }
            GlassButton(onClick = {
                component.sendToSynthesis(text)
                component.selectTab(VoiceStudioTab.TTS)
            }) { ButtonIconText(Icons.Outlined.LineVolumeUp, stringResource(R.string.voice_studio_tab_tts)) }
        }
    }

    // 次级能力引导卡：置于正文区下方，避免喧宾夺主和按钮折行裁切
    val missingModel = state.fileStatus as? SpeechEngineStatus.ModelMissing
    if (!state.isRecognizing && missingModel != null) {
        val sizeText = missingModel.sizeHintBytes?.let { Formatter.formatShortFileSize(context, it) }
        val desc = listOfNotNull(
            stringResource(R.string.voice_studio_download_model_desc),
            sizeText,
        ).joinToString(" · ")
        GlassCard(
            onClick = component::openModels,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.voice_studio_download_model),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.LineKeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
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

@Composable
internal fun ButtonIconText(icon: ImageVector, label: String, maxLines: Int = 1) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(modifier = Modifier.width(6.dp))
    Text(text = label, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** 独立订阅音量流, 避免高频 RMS 触发整页重组 */
@Composable
private fun MicLevelIndicator(rmsLevel: StateFlow<Float>) {
    val level by rmsLevel.collectAsStateWithLifecycle()
    LinearProgressIndicator(
        progress = { level },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** 录音计时: 单独组合项按秒刷新, 不带动整页重组; 有上限时显示「已录 / 上限」 */
@Composable
private fun RecordingTimer(since: Long, limitMs: Long?) {
    var elapsed by remember(since) { mutableLongStateOf(0L) }
    LaunchedEffect(since) {
        while (true) {
            elapsed = SystemClock.elapsedRealtime() - since
            delay(1000 - elapsed % 1000)
        }
    }
    val shown = limitMs?.let { elapsed.coerceAtMost(it) } ?: elapsed
    val near = limitMs != null && limitMs - elapsed <= 10_000
    Text(
        listOfNotNull(DateUtils.formatElapsedTime(shown / 1000), limitMs?.let { DateUtils.formatElapsedTime(it / 1000) })
            .joinToString(" / "),
        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.titleMedium,
        color = if (near) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
}

/** 云端录音上限, 与 VoiceRecognizer.MAX_DURATION_MS / 网关 voiceSelfMaxSeconds 一致 */
private const val CLOUD_LIMIT_MS = 60_000L
