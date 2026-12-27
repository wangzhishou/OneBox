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

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.model.tts.TTSProviderType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.SelectorField
import com.wanbaohe.model.speech.SttProviderType
import com.wanbaohe.voicestudio.component.VoiceStudioComponent
import com.wanbaohe.voicestudio.component.VoiceStudioUiState

@Composable
internal fun VoiceStudioSettingsScreen(
    component: VoiceStudioComponent,
    state: VoiceStudioUiState,
) {
    val context = LocalContext.current
    val sttEntries = remember(state.sttProviders, state.selectedSttProvider) {
        state.sttProviders.map { it.providerType }.ifEmpty { listOf(state.selectedSttProvider) }
    }
    val ttsEntries = remember(state.ttsProviders, state.selectedTtsProvider) {
        state.ttsProviders
            .sortedByDescending { it.type == TTSProviderType.SYSTEM }
            .map { it.type }
            .ifEmpty { listOf(state.selectedTtsProvider) }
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
                .padding(top = 16.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsSectionHeader(
                icon = Icons.Outlined.LineMic,
                title = stringResource(R.string.voice_studio_tab_stt),
            )
            SelectorField(
                selected = state.selectedSttProvider,
                options = sttEntries,
                optionLabel = { sttProviderLabel(it) },
                onSelect = { if (!state.isRecognizing) component.recognition.select(it) },
                leadingIcon = Icons.Outlined.LineSettings,
                enabled = !state.isRecognizing,
                style = GlassStyle.Thin,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (state.selectedSttProvider == SttProviderType.CLOUD) {
                Text(
                    text = stringResource(R.string.voice_studio_cloud_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }
            if (state.supportsLocalModels) {
                SettingsNavRow(
                    title = stringResource(R.string.profile_item_local_models),
                    onClick = component::openModels,
                )
            }
            SettingsNavRow(
                title = stringResource(R.string.voice_studio_system_voice_settings),
                onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }
                        .onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                },
            )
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
                .padding(top = 16.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsSectionHeader(
                icon = Icons.Outlined.LineVolumeUp,
                title = stringResource(R.string.voice_studio_tab_tts),
            )
            SelectorField(
                selected = state.selectedTtsProvider,
                options = ttsEntries,
                optionLabel = { ttsProviderLabel(it) },
                onSelect = { component.selectTtsProvider(it) },
                leadingIcon = Icons.Outlined.LineSettings,
                enabled = !state.isSynthesizing,
                style = GlassStyle.Thin,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (state.proxy) {
                Text(
                    text = stringResource(R.string.voice_studio_proxy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }
            SettingsNavRow(
                title = stringResource(R.string.profile_item_tts_settings),
                onClick = component::openSettings,
            )
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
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
            modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
        )
    }
}
