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

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.shifenmiao.model.tts.TTSProviderType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.database.voicestudio.VoiceStudioRecordEntity
import com.wanbaohe.model.speech.SttProviderType
import com.wanbaohe.voicestudio.component.HistoryFilter
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import java.util.Locale

@Composable
internal fun VoiceStudioHistoryScreen(
    component: VoiceStudioComponent,
    initialFilter: HistoryFilter = HistoryFilter.ALL,
) {
    val allEntries by component.history.collectAsStateWithLifecycle(initialValue = emptyList())
    var filter by rememberSaveable(initialFilter) { mutableStateOf(initialFilter) }
    val filtered = remember(allEntries, filter) {
        when (filter) {
            HistoryFilter.ALL -> allEntries
            HistoryFilter.STT -> allEntries.filter { it.kind == VoiceStudioRecordEntity.KIND_STT }
            HistoryFilter.TTS -> allEntries.filter { it.kind == VoiceStudioRecordEntity.KIND_TTS }
        }
    }
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    val filters = remember { HistoryFilter.entries }

    BaseScreen(
        title = stringResource(R.string.history),
        onGoBack = component::closeHistory,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DataSelector(
                value = filter,
                onValueChange = { filter = it },
                entries = filters,
                title = null,
                titleIcon = null,
                itemContentText = { item ->
                    stringResource(
                        when (item) {
                            HistoryFilter.ALL -> R.string.voice_studio_history_all
                            HistoryFilter.STT -> R.string.voice_studio_tab_stt
                            HistoryFilter.TTS -> R.string.voice_studio_tab_tts
                        }
                    )
                },
                canExpand = false,
                wrapItems = true,
                behaveAsContainer = false,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            )
            if (filtered.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(
                            if (filter == HistoryFilter.TTS) R.string.voice_studio_history_empty
                            else R.string.voice_studio_history_empty_all
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    cacheWindow = cacheWindow,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }, contentType = { it.kind }) { record ->
                        HistoryRecordCard(
                            record = record,
                            onOpen = { component.restore(record) },
                            onDelete = { component.delete(record) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRecordCard(
    record: VoiceStudioRecordEntity,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val isStt = record.kind == VoiceStudioRecordEntity.KIND_STT
    val providerLabel = if (isStt) {
        when (runCatching { SttProviderType.valueOf(record.provider) }.getOrNull()) {
            SttProviderType.CLOUD -> stringResource(R.string.voice_studio_cloud)
            SttProviderType.LOCAL_MODEL -> stringResource(R.string.profile_item_local_models)
            else -> stringResource(R.string.ai_input_system)
        }
    } else {
        when (runCatching { TTSProviderType.valueOf(record.provider) }.getOrNull()) {
            TTSProviderType.MIMO -> "MiMo"
            TTSProviderType.OPENAI_COMPATIBLE -> "OpenAI"
            else -> stringResource(R.string.ai_input_system)
        }
    }
    val secondaryTag = if (isStt) {
        stringResource(
            if (record.voiceOrSource == VoiceStudioRecordEntity.SOURCE_FILE) R.string.voice_studio_history_source_file
            else R.string.voice_studio_history_source_mic
        )
    } else {
        String.format(Locale.getDefault(), "%.2f×", record.speed)
    }
    val time = remember(record.createdAt) {
        DateUtils.getRelativeTimeSpanString(
            record.createdAt,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE,
        ).toString()
    }
    val meta = remember(providerLabel, secondaryTag, time) {
        listOf(providerLabel, secondaryTag, time).joinToString(" · ")
    }

    GlassCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (isStt) Icons.Outlined.LineMic else Icons.Outlined.LineVolumeUp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = record.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = meta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GlassIconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.LineDeleteOutline,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
