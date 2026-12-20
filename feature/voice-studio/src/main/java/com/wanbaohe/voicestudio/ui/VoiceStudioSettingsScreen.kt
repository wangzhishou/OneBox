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

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.model.tts.TTSProviderType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.model.speech.SttProviderType
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import com.wanbaohe.voicestudio.component.VoiceStudioUiState

@Composable
internal fun VoiceStudioSettingsScreen(
    component: VoiceStudioComponent,
    state: VoiceStudioUiState,
) {
    val context = LocalContext.current
    val sttEntries = remember(state.sttProviders) {
        state.sttProviders.map { it.providerType }
    }
    val ttsEntries = remember(state.ttsProviders) {
        state.ttsProviders
            .sortedByDescending { it.type == TTSProviderType.SYSTEM }
            .map { it.type }
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
        ) {
            if (sttEntries.isNotEmpty()) {
                DataSelector(
                    value = state.selectedSttProvider,
                    onValueChange = { if (!state.isRecognizing) component.recognition.select(it) },
                    entries = sttEntries,
                    title = stringResource(R.string.voice_studio_tab_stt),
                    titleIcon = Icons.Outlined.LineMic,
                    itemContentText = { type ->
                        stringResource(
                            if (type == SttProviderType.CLOUD) R.string.voice_studio_cloud
                            else R.string.ai_input_system
                        )
                    },
                    canExpand = false,
                    wrapItems = true,
                    behaveAsContainer = false,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    titlePadding = PaddingValues(top = 14.dp, start = 16.dp, bottom = 4.dp),
                )
            }
            if (state.selectedSttProvider == SttProviderType.CLOUD) {
                Text(
                    text = stringResource(R.string.voice_studio_cloud_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        )
        SettingsNavRow(
            title = stringResource(R.string.profile_item_local_models),
            onClick = component::openModels,
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        )
        SettingsNavRow(
            title = stringResource(R.string.settings),
            onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }
                    .onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            },
        )
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
        ) {
            if (ttsEntries.isNotEmpty()) {
                DataSelector(
                    value = state.selectedTtsProvider,
                    onValueChange = { component.selectTtsProvider(it) },
                    entries = ttsEntries,
                    title = stringResource(R.string.voice_studio_tab_tts),
                    titleIcon = Icons.Outlined.LineVolumeUp,
                    itemContentText = { type ->
                        when (type) {
                            TTSProviderType.SYSTEM -> stringResource(R.string.ai_input_system)
                            TTSProviderType.MIMO -> "MiMo"
                            TTSProviderType.OPENAI_COMPATIBLE -> "OpenAI"
                        }
                    },
                    canExpand = false,
                    wrapItems = true,
                    behaveAsContainer = false,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    titlePadding = PaddingValues(top = 14.dp, start = 16.dp, bottom = 4.dp),
                )
            }
            if (state.proxy) {
                Text(
                    text = stringResource(R.string.voice_studio_proxy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        )
        SettingsNavRow(
            title = stringResource(R.string.profile_item_tts_settings),
            onClick = component::openSettings,
        )
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Icon(
            imageVector = Icons.Outlined.LineKeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
