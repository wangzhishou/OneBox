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

package com.wanbaohe.voicestudio.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUpload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SttProviderType
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import com.wanbaohe.voicestudio.component.VoiceStudioTab
import com.wanbaohe.voicestudio.component.VoiceStudioUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun SpeechToTextScreen(component: VoiceStudioComponent, state: VoiceStudioUiState) {
    val context = LocalContext.current
    val recognition = component.recognition
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) recognition.start() else AppToastHost.showToast(R.string.voice_studio_mic)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(recognition::importAudio)
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) {
        if (it != null) component.deliver(false, it)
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
                ButtonIconText(Icons.Outlined.LineSettings, stringResource(R.string.settings))
            }
        }
    }
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            justifyContent(FlexJustifyContent.End)
            columnGap(8.dp)
            rowGap(8.dp)
        },
    ) {
        if (!state.isRecognizing) {
            when (state.fileStatus) {
                SpeechEngineStatus.Ready -> GlassTonalButton(
                    onClick = { picker.launch(arrayOf("audio/*")) },
                ) {
                    ButtonIconText(Icons.Outlined.LineFileOpen, stringResource(R.string.voice_studio_import))
                }
                is SpeechEngineStatus.ModelMissing -> GlassTonalButton(
                    onClick = component::openModels,
                ) {
                    val size = state.fileStatus.sizeHintBytes?.let { Formatter.formatShortFileSize(context, it) }
                    ButtonIconText(
                        icon = Icons.Outlined.LineUpload,
                        label = listOfNotNull(stringResource(R.string.voice_studio_download), size).joinToString(" · "),
                        maxLines = 2,
                    )
                }
                else -> Unit
            }
        }
        GlassButton(
            enabled = !state.finishing && (state.isRecognizing || state.sttStatus == SpeechEngineStatus.Ready),
            onClick = {
                when {
                    state.isRecognizing -> recognition.finish()
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED -> recognition.start()
                    else -> permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
        ) {
            ButtonIconText(
                Icons.Outlined.LineMic,
                stringResource(when {
                    state.importing -> R.string.cancel
                    state.isRecognizing -> R.string.ai_duel_stop
                    else -> R.string.voice_studio_record
                }),
            )
        }
    }
    if (state.isRecognizing) {
        state.recordingSince?.let {
            RecordingTimer(it, if (state.selectedSttProvider == SttProviderType.CLOUD) CLOUD_LIMIT_MS else null)
        }
        if (state.finishing || (state.importing && state.importProgress == 100)) LinearProgressIndicator(Modifier.fillMaxWidth())
        else if (state.importing) LinearProgressIndicator(
            progress = { state.importProgress / 100f },
            modifier = Modifier.fillMaxWidth(),
        ) else MicLevelIndicator(recognition.rmsLevel)
        if (state.sttPartialText.isNotBlank()) Text(state.sttPartialText)
    }
    StudioError(state.sttError)
    GlassOutlinedTextField(
        value = state.sttFinalText, onValueChange = recognition::edit,
        label = { Text(stringResource(R.string.voice_studio_tab_stt)) },
        minLines = 6, maxLines = 14, modifier = Modifier.fillMaxWidth(),
    )
    val text = state.sttFinalText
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
            GlassTonalButton(onClick = {
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(null, text))
                AppToastHost.showToast(R.string.ai_chat_error_copied)
            }) { ButtonIconText(Icons.Outlined.LineCopy, stringResource(R.string.copy)) }
            GlassTonalButton(onClick = { save.launch("OneBox.txt") }) {
                ButtonIconText(Icons.Outlined.LineSave, stringResource(R.string.save_file))
            }
            GlassTonalButton(onClick = { component.deliver(false) }) {
                ButtonIconText(Icons.Outlined.LineShare, stringResource(R.string.video_tools_share))
            }
            GlassTonalButton(onClick = { recognition.edit("") }) {
                ButtonIconText(Icons.Outlined.LineClear, stringResource(R.string.clear))
            }
            GlassButton(onClick = {
                component.sendToSynthesis(text)
                component.selectTab(VoiceStudioTab.TTS)
            }) { ButtonIconText(Icons.Outlined.LineVolumeUp, stringResource(R.string.voice_studio_tab_tts)) }
        }
    }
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
