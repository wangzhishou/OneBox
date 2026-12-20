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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.core.R
import com.shifenmiao.model.tts.TTSProviderType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGraphicEq
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePause
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SpeechVoiceOption
import com.wanbaohe.voicestudio.component.Playback
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import com.wanbaohe.voicestudio.component.VoiceStudioUiState
import java.util.Locale

@Composable
internal fun TextToSpeechScreen(component: VoiceStudioComponent, state: VoiceStudioUiState) {
    GlassOutlinedTextField(
        value = state.draft, onValueChange = component::updateDraft,
        label = { Text(stringResource(R.string.voice_studio_tab_tts)) },
        minLines = 5, maxLines = 12, modifier = Modifier.fillMaxWidth(),
    )
    val ready = state.ttsStatus == SpeechEngineStatus.Ready
    when {
        state.ttsStatus == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        !ready -> {
            StudioError(if (state.ttsStatus == SpeechEngineStatus.NeedsApiConfig)
                R.string.ai_chat_engine_unavailable_configure_connection else R.string.voice_studio_unavailable)
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    justifyContent(FlexJustifyContent.End)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                GlassTonalButton(onClick = component::openSettings) {
                    ButtonIconText(Icons.Outlined.LineSettings, stringResource(R.string.profile_item_tts_settings))
                }
            }
        }
        else -> {
            VoicePicker(component, state)
            if (state.selectedTtsProvider != TTSProviderType.MIMO) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.voice_studio_speed))
                    EnhancedSlider(
                        value = state.speed.toFloat(),
                        onValueChange = { component.updateSpeed((it * 20).toInt() / 20.0) },
                        valueRange = 0.5f..2f,
                        modifier = Modifier.weight(1f),
                    )
                    Text("%.2f×".format(state.speed))
                }
            }
        }
    }
    StudioError(state.ttsError)
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            justifyContent(FlexJustifyContent.End)
            columnGap(8.dp)
            rowGap(8.dp)
        },
    ) {
        if (ready) {
            val sample = stringResource(R.string.voice_studio_preview)
            GlassTonalButton(
                onClick = { component.synthesize(sample) },
                enabled = !state.isSynthesizing,
            ) {
                ButtonIconText(Icons.Outlined.LineVolumeUp, stringResource(R.string.voice_studio_listen))
            }
        }
        GlassButton(
            onClick = { component.synthesize() },
            enabled = ready && !state.isSynthesizing && state.draft.isNotBlank(),
        ) {
            ButtonIconText(Icons.Outlined.LineGraphicEq, stringResource(R.string.voice_studio_synthesize))
        }
    }
    if (state.isSynthesizing) LinearProgressIndicator(Modifier.fillMaxWidth())
    state.synthesizedAudioPath?.let { AudioResult(component, it, state.audioSize) }
}

@Composable
private fun AudioResult(component: VoiceStudioComponent, path: String, size: Long) {
    val latest by component.player.state.collectAsStateWithLifecycle()
    // 试听占用播放器时, 作品条不显示试听的进度
    val playback = latest.takeIf { it.path == path } ?: Playback()
    val extension = path.substringAfterLast('.')
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(
        if (extension == "wav") "audio/wav" else "audio/mpeg",
    )) { if (it != null) component.deliver(true, it) }
    val position = DateUtils.formatElapsedTime(playback.position / 1000)
    val duration = DateUtils.formatElapsedTime(playback.duration / 1000)
    val time = if (playback.duration > 0) "$position / $duration  ·  " else ""
    Text("$time${extension.uppercase()}  ·  ${Formatter.formatShortFileSize(LocalContext.current, size)}")
    if (playback.duration > 0) {
        EnhancedSlider(
            value = playback.position.toFloat().coerceIn(0f, playback.duration.toFloat()),
            onValueChange = { component.player.seek(it.toLong()) },
            valueRange = 0f..playback.duration.toFloat(),
            modifier = Modifier.fillMaxWidth(),
        )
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
        GlassTonalButton(onClick = component::togglePlayback) {
            ButtonIconText(
                if (playback.playing) Icons.Outlined.LinePause else Icons.Outlined.LinePlay,
                stringResource(if (playback.playing) R.string.ai_duel_pause else R.string.video_tools_play),
            )
        }
        GlassTonalButton(onClick = { save.launch("OneBox-${System.currentTimeMillis()}.$extension") }) {
            ButtonIconText(Icons.Outlined.LineSave, stringResource(R.string.save_file))
        }
        GlassTonalButton(onClick = { component.deliver(true) }) {
            ButtonIconText(Icons.Outlined.LineShare, stringResource(R.string.video_tools_share))
        }
    }
}

@Composable
private fun voiceLabel(voice: SpeechVoiceOption?): String {
    if (voice == null || voice.id == "system_default") return stringResource(R.string.ai_input_system)
    if (voice.languageTag.isBlank()) return voice.displayName
    return "${Locale.forLanguageTag(voice.languageTag).displayName} · ${voice.displayName}"
}

@Composable
private fun VoicePicker(component: VoiceStudioComponent, state: VoiceStudioUiState) {
    var visible by remember { mutableStateOf(false) }
    val current = state.ttsVoices.find { it.id == state.selectedVoiceId }
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            justifyContent(FlexJustifyContent.End)
            columnGap(8.dp)
            rowGap(8.dp)
        },
    ) {
        GlassTonalButton(onClick = { visible = true }) {
            ButtonIconText(
                Icons.Outlined.LineGraphicEq,
                "${stringResource(R.string.voice_studio_voice)} · ${voiceLabel(current)}",
            )
        }
    }
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { visible = it },
        title = stringResource(R.string.voice_studio_voice),
        nestedScrollEnabled = true,
    ) {
        var filter by remember { mutableStateOf("") }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            GlassOutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                label = { Text(stringResource(R.string.search)) },
                singleLine = true,
            )
            val indexedVoices = remember(state.ttsVoices) {
                val defaultLang = Locale.getDefault().language
                state.ttsVoices.map { voice ->
                    val locale = Locale.forLanguageTag(voice.languageTag)
                    val displayName = locale.displayName
                    Triple(
                        voice,
                        "$displayName ${voice.languageTag} ${voice.displayName} ${voice.id}".lowercase(Locale.ROOT),
                        locale.language == defaultLang,
                    )
                }.sortedByDescending { it.third }
            }
            val voices = remember(indexedVoices, filter) {
                val query = filter.trim().lowercase(Locale.ROOT)
                if (query.isEmpty()) indexedVoices.map { it.first }
                else indexedVoices.filter { it.second.contains(query) }.map { it.first }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
            ) {
                if (voices.isEmpty()) {
                    Text(
                        text = stringResource(R.string.load_empty_toast),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                    )
                } else {
                    DataSelector(
                        value = state.selectedVoiceId,
                        onValueChange = {
                            component.selectVoice(it)
                            visible = false
                        },
                        entries = voices.map { it.id },
                        title = null,
                        titleIcon = null,
                        itemContentText = { id ->
                            voiceLabel(voices.find { it.id == id })
                        },
                        canExpand = false,
                        wrapItems = true,
                        behaveAsContainer = false,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
