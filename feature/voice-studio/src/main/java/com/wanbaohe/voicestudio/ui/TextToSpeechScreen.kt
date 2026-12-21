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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.core.R
import com.shifenmiao.model.tts.TTSProviderType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePause
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.enhanced.EnhancedSlider
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassCustomSliderDefaults
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTextFieldVisualPreset
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SpeechVoiceOption
import com.wanbaohe.voicestudio.component.Playback
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import com.wanbaohe.voicestudio.component.VoiceStudioTab
import com.wanbaohe.voicestudio.component.VoiceStudioUiState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val SPEED_PRESETS = listOf(0.5, 1.0, 1.5, 2.0)

@Composable
internal fun TextToSpeechScreen(component: VoiceStudioComponent, state: VoiceStudioUiState) {
    val context = LocalContext.current
    val maxChars = remember(state.selectedTtsProvider) { component.maxTtsChars(state.selectedTtsProvider) }
    val overLimit = state.draft.length > maxChars
    val ready = state.ttsStatus == SpeechEngineStatus.Ready
    var voiceSheetVisible by remember { mutableStateOf(false) }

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
    val currentVoiceLabel = remember(indexedVoices, state.selectedVoiceId, systemDefaultLabel) {
        indexedVoices.firstOrNull { it.option.id == state.selectedVoiceId }?.label ?: systemDefaultLabel
    }

    // 顶部轻态上下文栏：当前音色 + 当前合成引擎
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            justifyContent(FlexJustifyContent.Start)
            columnGap(8.dp)
            rowGap(8.dp)
        },
    ) {
        if (ready) {
            StudioContextChip(
                icon = Icons.Outlined.LineTune,
                label = "${stringResource(R.string.voice_studio_voice)} · $currentVoiceLabel",
                onClick = { voiceSheetVisible = true },
            )
        }
        StudioContextChip(
            icon = Icons.Outlined.LineSettings,
            label = ttsProviderLabel(state.selectedTtsProvider),
            onClick = { component.selectTab(VoiceStudioTab.SETTINGS) },
        )
    }

    when {
        state.ttsStatus == null -> GlassLinearProgressIndicator(Modifier.fillMaxWidth())
        !ready -> TtsUnavailableCard(
            needsApiConfig = state.ttsStatus == SpeechEngineStatus.NeedsApiConfig,
            onOpenSettings = component::openSettings,
        )
    }

    // 文本输入卡片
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.voice_studio_tts_text_label),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            GlassOutlinedTextField(
                state = draftFieldState,
                placeholder = {
                    Text(
                        text = stringResource(R.string.voice_studio_tts_placeholder),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                isError = overLimit,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 5, maxHeightInLines = 12),
                style = GlassStyle.Thin,
                visualPreset = GlassTextFieldVisualPreset.Quiet,
                glassBorderWidth = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            )

            val countColor = if (overLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            val totalColor = MaterialTheme.colorScheme.onSurfaceVariant
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = countColor, fontWeight = FontWeight.Medium)) {
                        append(state.draft.length.toString())
                    }
                    withStyle(SpanStyle(color = totalColor)) {
                        append(" / $maxChars")
                    }
                },
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )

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
                    icon = Icons.Outlined.LineContentPaste,
                    label = stringResource(R.string.voice_studio_paste),
                    onClick = {
                        val clip = context.getSystemService(ClipboardManager::class.java)
                            ?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (clip.isNotBlank()) component.updateDraft(clip)
                    },
                )
                StudioContextChip(
                    icon = Icons.Outlined.LineClear,
                    label = stringResource(R.string.clear),
                    onClick = { component.updateDraft("") },
                    enabled = state.draft.isNotBlank(),
                )
            }
        }
    }

    // 语速控制卡片（MiMo 引擎不支持调速时隐藏）
    if (ready && state.selectedTtsProvider != TTSProviderType.MIMO) {
        SpeechRateCard(
            speed = state.speed,
            onSpeedChange = component::updateSpeed,
        )
    }

    StudioError(
        message = state.ttsError,
        modifier = Modifier.fillMaxWidth(),
    )

    if (ready && state.proxy) {
        Text(
            text = stringResource(R.string.voice_studio_proxy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // 底部主次操作条：试听 + 生成并播放
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ready) {
            val sample = stringResource(R.string.voice_studio_preview)
            GlassTonalButton(
                onClick = { component.synthesize(sample) },
                enabled = !state.isSynthesizing,
                shape = ThemeCorners(50),
                borderWidth = 0.dp,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            ) {
                ButtonIconText(Icons.Outlined.LineVolumeUp, stringResource(R.string.voice_studio_listen))
            }
        }
        GlassButton(
            onClick = { component.synthesize() },
            enabled = ready && !state.isSynthesizing && state.draft.isNotBlank() && !overLimit,
            modifier = Modifier.weight(1f),
            shape = ThemeCorners(50),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        ) {
            ButtonIconText(Icons.Outlined.LinePlay, stringResource(R.string.voice_studio_synthesize))
        }
    }

    if (state.isSynthesizing) {
        GlassLinearProgressIndicator(Modifier.fillMaxWidth())
    }

    state.synthesizedAudioPath?.let { AudioResultCard(component, it, state.audioSize) }

    VoicePickerSheet(
        visible = voiceSheetVisible,
        onDismiss = { voiceSheetVisible = it },
        indexedVoices = indexedVoices,
        selectedVoiceId = state.selectedVoiceId,
        onSelect = { id ->
            component.selectVoice(id)
            voiceSheetVisible = false
        },
    )
}

@Composable
private fun SpeechRateCard(
    speed: Double,
    onSpeedChange: (Double) -> Unit,
) {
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
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.voice_studio_speed),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = String.format(Locale.getDefault(), "%.2fx", speed),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            EnhancedSlider(
                value = speed.toFloat(),
                onValueChange = { onSpeedChange((it * 20).toInt() / 20.0) },
                valueRange = 0.5f..2f,
                modifier = Modifier.fillMaxWidth(),
            )

            val thumbInset = GlassCustomSliderDefaults.ThumbSize.width / 2
            Layout(
                modifier = Modifier.fillMaxWidth(),
                content = {
                    SPEED_PRESETS.forEach { preset ->
                        val isCurrent = abs(speed - preset) < 0.03
                        Column(
                            modifier = Modifier
                                .clip(ThemeCorners(8.dp))
                                .clickable { onSpeedChange(preset) }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                            Text(
                                text = String.format(Locale.getDefault(), "%.1fx", preset),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                },
            ) { measurables, constraints ->
                val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
                val placeables = measurables.map { it.measure(childConstraints) }
                val totalWidth = constraints.maxWidth
                val totalHeight = placeables.maxOfOrNull { it.height } ?: 0
                val insetPx = thumbInset.roundToPx()
                val usableWidth = (totalWidth - insetPx * 2).coerceAtLeast(0)
                layout(totalWidth, totalHeight) {
                    placeables.forEachIndexed { index, placeable ->
                        val preset = SPEED_PRESETS[index]
                        val fraction = ((preset - 0.5) / 1.5).toFloat().coerceIn(0f, 1f)
                        val centerX = insetPx + (usableWidth * fraction).roundToInt()
                        val x = (centerX - placeable.width / 2).coerceIn(0, (totalWidth - placeable.width).coerceAtLeast(0))
                        placeable.placeRelative(x, 0)
                    }
                }
            }
        }
    }
}

@Composable
private fun TtsUnavailableCard(
    needsApiConfig: Boolean,
    onOpenSettings: () -> Unit,
) {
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
            StudioError(
                if (needsApiConfig) R.string.ai_chat_engine_unavailable_configure_connection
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
                GlassTonalButton(
                    onClick = onOpenSettings,
                    borderWidth = 0.dp,
                ) {
                    ButtonIconText(Icons.Outlined.LineSettings, stringResource(R.string.profile_item_tts_settings))
                }
            }
        }
    }
}

@Composable
private fun AudioResultCard(component: VoiceStudioComponent, path: String, size: Long) {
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
                text = "$time${extension.uppercase(Locale.ROOT)}  ·  ${Formatter.formatShortFileSize(LocalContext.current, size)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
                GlassTonalButton(
                    onClick = component::togglePlayback,
                    borderWidth = 0.dp,
                ) {
                    ButtonIconText(
                        if (playback.playing) Icons.Outlined.LinePause else Icons.Outlined.LinePlay,
                        stringResource(if (playback.playing) R.string.voice_studio_pause else R.string.voice_studio_play),
                    )
                }
                GlassTonalButton(
                    onClick = { save.launch("OneBox-${System.currentTimeMillis()}.$extension") },
                    borderWidth = 0.dp,
                ) {
                    ButtonIconText(Icons.Outlined.LineSave, stringResource(R.string.save_file))
                }
                GlassTonalButton(
                    onClick = { component.deliver(true) },
                    borderWidth = 0.dp,
                ) {
                    ButtonIconText(Icons.Outlined.LineShare, stringResource(R.string.voice_studio_share))
                }
            }
        }
    }
}

@Composable
private fun ttsProviderLabel(type: TTSProviderType): String = when (type) {
    TTSProviderType.SYSTEM -> stringResource(R.string.ai_input_system)
    TTSProviderType.MIMO -> "MiMo"
    TTSProviderType.OPENAI_COMPATIBLE -> "OpenAI"
}

private data class IndexedVoice(
    val option: SpeechVoiceOption,
    val label: String,
    val searchKey: String,
    val matchesDefaultLang: Boolean,
)

@Composable
private fun VoicePickerSheet(
    visible: Boolean,
    onDismiss: (Boolean) -> Unit,
    indexedVoices: List<IndexedVoice>,
    selectedVoiceId: String,
    onSelect: (String) -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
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
                        val selected = item.option.id == selectedVoiceId
                        GlassCard(
                            onClick = { onSelect(item.option.id) },
                            style = if (selected) GlassStyle.Thick else GlassStyle.Thin,
                            borderWidth = 0.dp,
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
