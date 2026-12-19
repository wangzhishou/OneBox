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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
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
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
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
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        state.ttsProviders.sortedByDescending { it.type == TTSProviderType.SYSTEM }.forEach { provider ->
            GlassFilterChip(
                selected = provider.type == state.selectedTtsProvider,
                onClick = { component.selectTtsProvider(provider.type) },
                label = {
                    Text(when (provider.type) {
                        TTSProviderType.SYSTEM -> stringResource(R.string.ai_input_system)
                        TTSProviderType.MIMO -> "MiMo"
                        TTSProviderType.OPENAI_COMPATIBLE -> "OpenAI"
                    })
                },
            )
        }
    }
    val ready = state.ttsStatus == SpeechEngineStatus.Ready
    when {
        state.ttsStatus == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        !ready -> {
            StudioError(if (state.ttsStatus == SpeechEngineStatus.NeedsApiConfig)
                R.string.ai_chat_engine_unavailable_configure_connection else R.string.voice_studio_unavailable)
            GlassTonalButton(onClick = component::openSettings) { Text(stringResource(R.string.profile_item_tts_settings)) }
        }
        else -> {
            if (state.proxy) Text(stringResource(R.string.voice_studio_proxy), style = MaterialTheme.typography.bodySmall)
            VoicePicker(component, state)
            if (state.selectedTtsProvider != TTSProviderType.MIMO) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.voice_studio_speed))
                    StudioSlider(state.speed.toFloat(), .5f..2f, Modifier.weight(1f)) {
                        component.updateSpeed((it * 20).toInt() / 20.0)
                    }
                    Text("%.2f×".format(state.speed))
                }
            }
        }
    }
    StudioError(state.ttsError)
    GlassButton(
        onClick = { component.synthesize() }, modifier = Modifier.fillMaxWidth(),
        enabled = ready && !state.isSynthesizing && state.draft.isNotBlank(),
    ) { Text(stringResource(R.string.voice_studio_synthesize)) }
    if (state.isSynthesizing) LinearProgressIndicator(Modifier.fillMaxWidth())
    state.synthesizedAudioPath?.let { AudioResult(component, it, state.audioSize) }
    StudioHistory(component)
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
    if (playback.duration > 0) StudioSlider(playback.position.toFloat(), 0f..playback.duration.toFloat()) {
        component.player.seek(it.toLong())
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassTonalButton(onClick = component::togglePlayback) {
            Text(stringResource(if (playback.playing) R.string.ai_duel_pause else R.string.video_tools_play))
        }
        GlassTonalButton(onClick = { save.launch("OneBox-${System.currentTimeMillis()}.$extension") }) {
            Text(stringResource(R.string.save_file))
        }
        GlassTonalButton(onClick = { component.deliver(true) }) { Text(stringResource(R.string.video_tools_share)) }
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
    val sample = stringResource(R.string.voice_studio_preview)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassTonalButton(onClick = { visible = true }, modifier = Modifier.weight(1f)) {
            Text("${stringResource(R.string.voice_studio_voice)} · ${voiceLabel(current)}")
        }
        GlassTonalButton(onClick = { component.synthesize(sample) }, enabled = !state.isSynthesizing) {
            Text(stringResource(R.string.voice_studio_listen))
        }
    }
    EnhancedModalBottomSheet(visible = visible, onDismiss = { visible = it }) {
        var filter by remember { mutableStateOf("") }
        GlassOutlinedTextField(filter, { filter = it }, Modifier.fillMaxWidth().padding(16.dp),
            label = { Text(stringResource(R.string.search)) }, singleLine = true)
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
        LazyColumn(Modifier.heightIn(max = 420.dp).padding(horizontal = 16.dp)) {
            if (voices.isEmpty()) item { Text(stringResource(R.string.load_empty_toast)) }
            items(voices, key = { it.id }, contentType = { "voice" }) { voice ->
                GlassFilterChip(
                    selected = voice.id == state.selectedVoiceId,
                    onClick = { component.selectVoice(voice.id); visible = false },
                    label = { Text(voiceLabel(voice)) },
                )
            }
        }
    }
}

@Composable
private fun StudioHistory(component: VoiceStudioComponent) {
    var visible by remember { mutableStateOf(false) }
    GlassTonalButton(onClick = { visible = true }) { Text(stringResource(R.string.history)) }
    EnhancedModalBottomSheet(visible = visible, onDismiss = { visible = it }) {
        val entries by component.history.collectAsStateWithLifecycle(initialValue = emptyList())
        if (entries.isEmpty()) Text(stringResource(R.string.ai_duel_history_empty), Modifier.padding(24.dp))
        LazyColumn(Modifier.heightIn(max = 460.dp).padding(horizontal = 16.dp)) {
            items(entries, key = { it.id }, contentType = { "recording" }) { entry ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    GlassTonalButton(onClick = { component.restore(entry); visible = false }, modifier = Modifier.weight(1f)) {
                        Text(entry.text, maxLines = 2)
                    }
                    GlassTonalButton(onClick = { component.delete(entry) }) { Text(stringResource(R.string.delete)) }
                }
            }
        }
    }
}

@Composable
private fun StudioSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    change: (Float) -> Unit,
) {
    val state = remember(range) { SliderState(value = value, trackRange = range) }
    state.value = value.coerceIn(range)
    Slider(state = state, onValueChange = change, onValueChangeFinished = {}, modifier = modifier)
}
