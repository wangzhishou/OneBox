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

import android.content.ClipboardManager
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.core.R
import com.shifenmiao.model.tts.TTSProviderType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGraphicEq
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePause
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SpeechVoiceOption
import com.wanbaohe.voicestudio.component.Playback
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import com.wanbaohe.voicestudio.component.VoiceStudioUiState
import java.util.Locale

@Composable
internal fun TextToSpeechScreen(component: VoiceStudioComponent, state: VoiceStudioUiState) {
    val context = LocalContext.current
    val maxChars = remember(state.selectedTtsProvider) { component.maxTtsChars(state.selectedTtsProvider) }
    val overLimit = state.draft.length > maxChars

    val draftFieldState = rememberTextFieldState(initialText = state.draft)
    val latestDraft by rememberUpdatedState(state.draft)
    LaunchedEffect(state.draft) {
        if (draftFieldState.text.toString() != state.draft) {
            draftFieldState.setTextAndPlaceCursorAtEnd(state.draft)
        }
    }
    LaunchedEffect(draftFieldState) {
        snapshotFlow { draftFieldState.text.toString() }.collect { edited ->
            if (edited != latestDraft) component.updateDraft(edited)
        }
    }

    GlassOutlinedTextField(
        state = draftFieldState,
        label = { Text(stringResource(R.string.voice_studio_tab_tts)) },
        isError = overLimit,
        supportingText = {
            Text(
                text = "${state.draft.length} / $maxChars",
                color = if (overLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 5, maxHeightInLines = 12),
        modifier = Modifier.fillMaxWidth(),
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
        GlassTonalButton(onClick = {
            val clip = context.getSystemService(ClipboardManager::class.java)
                ?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
            if (clip.isNotBlank()) component.updateDraft(clip)
        }) {
            ButtonIconText(Icons.Outlined.LineContentPaste, stringResource(R.string.voice_studio_paste))
        }
        if (state.draft.isNotBlank()) {
            GlassTonalButton(onClick = { component.updateDraft("") }) {
                ButtonIconText(Icons.Outlined.LineClear, stringResource(R.string.clear))
            }
        }
    }

    val ready = state.ttsStatus == SpeechEngineStatus.Ready
    when {
        state.ttsStatus == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        !ready -> {
            StudioError(
                if (state.ttsStatus == SpeechEngineStatus.NeedsApiConfig)
                    R.string.ai_chat_engine_unavailable_configure_connection
                else R.string.voice_studio_unavailable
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
                    Text(String.format(Locale.getDefault(), "%.2f×", state.speed))
                }
            }
        }
    }
    StudioError(state.ttsError)
    if (ready && state.proxy) {
        Text(
            text = stringResource(R.string.voice_studio_proxy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.End,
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
            enabled = ready && !state.isSynthesizing && state.draft.isNotBlank() && !overLimit,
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
    val extension = remember(path) {
        path.substringAfterLast('.', missingDelimiterValue = "wav").lowercase(Locale.ROOT).ifBlank { "wav" }
    }
    val mimeType = remember(extension) {
        when (extension) {
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "m4a", "aac" -> "audio/mp4"
            else -> "audio/mpeg"
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) {
        if (it != null) component.deliver(true, it)
    }

    // 拖动期间本地预览位置，松手再 seek 避免 ExoPlayer 高频卡顿
    var dragging by remember(path) { mutableStateOf(false) }
    var dragPosition by remember(path) { mutableFloatStateOf(0f) }
    val displayPosMs = if (dragging) dragPosition.toLong() else playback.position

    val position = DateUtils.formatElapsedTime(displayPosMs / 1000)
    val duration = DateUtils.formatElapsedTime(playback.duration / 1000)
    val time = if (playback.duration > 0) "$position / $duration  ·  " else ""
    Text("$time${extension.uppercase(Locale.ROOT)}  ·  ${Formatter.formatShortFileSize(LocalContext.current, size)}")
    if (playback.duration > 0) {
        EnhancedSlider(
            value = displayPosMs.toFloat().coerceIn(0f, playback.duration.toFloat()),
            onValueChange = {
                dragging = true
                dragPosition = it
            },
            onValueChangeFinished = {
                component.player.seek(dragPosition.toLong())
                dragging = false
            },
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
                stringResource(if (playback.playing) R.string.voice_studio_pause else R.string.voice_studio_play),
            )
        }
        GlassTonalButton(onClick = { save.launch("OneBox-${System.currentTimeMillis()}.$extension") }) {
            ButtonIconText(Icons.Outlined.LineSave, stringResource(R.string.save_file))
        }
        GlassTonalButton(onClick = { component.deliver(true) }) {
            ButtonIconText(Icons.Outlined.LineShare, stringResource(R.string.voice_studio_share))
        }
    }
}

private data class IndexedVoice(
    val option: SpeechVoiceOption,
    val label: String,
    val searchKey: String,
    val matchesDefaultLang: Boolean,
)

@Composable
private fun VoicePicker(component: VoiceStudioComponent, state: VoiceStudioUiState) {
    var visible by remember { mutableStateOf(false) }
    val systemDefaultLabel = stringResource(R.string.ai_input_system)
    val indexedVoices = remember(state.ttsVoices, systemDefaultLabel) {
        val defaultLang = Locale.getDefault().language
        state.ttsVoices.map { voice ->
            val label = when {
                voice.id == "system_default" -> systemDefaultLabel
                voice.languageTag.isBlank() -> voice.displayName
                else -> "${Locale.forLanguageTag(voice.languageTag).displayName} · ${voice.displayName}"
            }
            val locale = if (voice.languageTag.isNotBlank()) Locale.forLanguageTag(voice.languageTag) else Locale.ROOT
            IndexedVoice(
                option = voice,
                label = label,
                searchKey = "$label ${voice.languageTag} ${voice.id}".lowercase(Locale.ROOT),
                matchesDefaultLang = voice.id == "system_default" || locale.language == defaultLang,
            )
        }.sortedByDescending { it.matchesDefaultLang }
    }
    val currentLabel = remember(indexedVoices, state.selectedVoiceId, systemDefaultLabel) {
        indexedVoices.firstOrNull { it.option.id == state.selectedVoiceId }?.label ?: systemDefaultLabel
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
        GlassTonalButton(onClick = { visible = true }) {
            ButtonIconText(
                Icons.Outlined.LineGraphicEq,
                "${stringResource(R.string.voice_studio_voice)} · $currentLabel",
            )
        }
    }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { visible = it },
        title = stringResource(R.string.voice_studio_voice),
        nestedScrollEnabled = true,
    ) {
        val searchState = rememberTextFieldState()
        val query = searchState.text.toString().trim().lowercase(Locale.ROOT)
        val filtered = remember(indexedVoices, query) {
            if (query.isEmpty()) indexedVoices
            else indexedVoices.filter { it.searchKey.contains(query) }
        }
        val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            GlassOutlinedTextField(
                state = searchState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                label = { Text(stringResource(R.string.search)) },
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            if (filtered.isEmpty()) {
                Text(
                    text = stringResource(R.string.load_empty_toast),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    cacheWindow = cacheWindow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.option.id }, contentType = { "voice" }) { item ->
                        val selected = item.option.id == state.selectedVoiceId
                        GlassCard(
                            onClick = {
                                component.selectVoice(item.option.id)
                                visible = false
                            },
                            style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
