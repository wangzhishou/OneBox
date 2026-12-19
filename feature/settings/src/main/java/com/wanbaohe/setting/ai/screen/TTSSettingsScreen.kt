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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.setting.ai.screen

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.audio.NetworkAudioPlayer
import com.wanbaohe.common.speech.SpeechAccess
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.model.tts.TTSConfig
import com.shifenmiao.model.tts.TTSProviderDescriptor
import com.shifenmiao.model.tts.TTSProviderType
import com.wanbaohe.model.speech.SpeechEngineSource
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.tts.service.TTSService
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.core.ui.widget.system.SelectorField
import com.t8rin.imagetoolbox.core.utils.getString
import com.wanbaohe.settings.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff

@Composable
fun TTSSettingsScreen(
    ttsService: TTSService,
    networkAudioPlayer: NetworkAudioPlayer,
    onGoBack: () -> Unit,
) {
    val config by ttsService.observeConfig().collectAsState(initial = TTSConfig())

    BaseScreen(
        title = stringResource(com.shifenmiao.core.R.string.profile_item_tts_settings),
        onGoBack = onGoBack,
    ) {
        TTSSettingsContent(
            config = config,
            ttsService = ttsService,
            networkAudioPlayer = networkAudioPlayer,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TTSSettingsContent(
    config: TTSConfig,
    ttsService: TTSService,
    networkAudioPlayer: NetworkAudioPlayer,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val providerDescriptors = remember(ttsService) {
        ttsService.getProviderDescriptors().filter { it.isSelectable }
    }
    var providerType by remember(config.providerType) {
        mutableStateOf(config.providerType)
    }
    val baseUrlState = remember(config.baseUrl) { TextFieldState(config.baseUrl) }
    val apiTokenState = remember(config.apiToken) { TextFieldState(config.apiToken) }
    val modelState = remember(config.model) { TextFieldState(config.model) }
    val voiceState = remember(config.defaultVoice) { TextFieldState(config.defaultVoice) }
    val speedState = remember(config.defaultSpeed) { TextFieldState(config.defaultSpeed.toString()) }
    var isApiTokenVisible by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isResetting by remember { mutableStateOf(false) }
    var isPreviewing by remember { mutableStateOf(false) }
    var isClearingCache by remember { mutableStateOf(false) }
    var cacheSize by remember { mutableStateOf<Long?>(null) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    val isActionRunning = isSaving || isResetting || isPreviewing || isClearingCache
    val draftConfig = config.copy(
        providerType = providerType,
        baseUrl = baseUrlState.text.toString().trim(),
        apiToken = apiTokenState.text.toString().trim(),
        model = modelState.text.toString().trim(),
        defaultVoice = voiceState.text.toString().trim(),
        defaultSpeed = speedState.text.toString().toDoubleOrNull() ?: 1.0,
    )
    val providerDescriptor = providerDescriptors.firstOrNull { it.type == providerType }

    suspend fun refreshCacheSize() {
        cacheSize = withContext(Dispatchers.IO) { ttsService.getCacheSize() }
    }

    LaunchedEffect(Unit) {
        refreshCacheSize()
    }

    fun saveDraftConfig() {
        coroutineScope.launch {
            isSaving = true
            runCatching {
                withContext(Dispatchers.IO) {
                    ttsService.updateConfig(draftConfig)
                }
            }.onSuccess {
                AppToastHost.showToast(getString(R.string.tts_settings_save_success))
            }.onFailure {
                AppToastHost.showFailureToast(it)
            }
            isSaving = false
        }
    }

    fun runPreview() {
        coroutineScope.launch {
            isPreviewing = true
            runCatching {
                val file = SpeechAccess.synthesize(
                    ttsService, draftConfig, getString(R.string.tts_settings_preview_text), TTSService.PREVIEW_TAG,
                ) ?: return@runCatching
                networkAudioPlayer.playLocalFile(file)
                refreshCacheSize()
                AppToastHost.showToast(getString(R.string.tts_settings_preview_success))
            }.onFailure {
                AppToastHost.showToast(com.shifenmiao.core.R.string.created_by_ai_failed)
            }
            isPreviewing = false
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(AppTheme.dimens.pageHorizontal),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SettingsSection(title = stringResource(R.string.tts_settings_engine_section)) {
            ProviderSelector(
                descriptors = providerDescriptors,
                selected = providerType,
                onSelect = { selectedType ->
                    if (selectedType == providerType) return@ProviderSelector
                    providerType = selectedType
                    val defaults = if (config.providerType == selectedType) config
                        else ttsService.createDefaultConfig(selectedType)
                    baseUrlState.setTextAndPlaceCursorAtEnd(defaults.baseUrl)
                    apiTokenState.setTextAndPlaceCursorAtEnd(defaults.apiToken)
                    speedState.setTextAndPlaceCursorAtEnd(defaults.defaultSpeed.toString())
                    modelState.setTextAndPlaceCursorAtEnd(defaults.model)
                    voiceState.setTextAndPlaceCursorAtEnd(defaults.defaultVoice)
                },
            )
        }

        val isCloudProvider = providerDescriptor == null ||
            providerDescriptor.source == SpeechEngineSource.CLOUD_DIRECT ||
            providerDescriptor.source == SpeechEngineSource.CLOUD_PROXY
        if (isCloudProvider) {
            SettingsSection(title = stringResource(R.string.tts_settings_connection_section)) {
                GlassOutlinedTextField(
                    state = baseUrlState,
                    label = { Text(stringResource(R.string.tts_settings_api_url_label)) },
                    placeholder = {
                        Text(
                            text = stringResource(providerType.endpointPlaceholderRes()),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    supportingText = {
                        Text(stringResource(R.string.tts_settings_api_url_hint))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                GlassOutlinedTextField(
                    state = apiTokenState,
                    label = { Text(stringResource(R.string.tts_settings_api_token_label)) },
                    placeholder = { Text(stringResource(R.string.tts_settings_api_token_placeholder)) },
                    trailingIcon = {
                        GlassIconButton(
                            onClick = { isApiTokenVisible = !isApiTokenVisible },
                            showBackground = false,
                        ) {
                            Icon(
                                imageVector = if (isApiTokenVisible) {
                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibility
                                } else {
                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibilityOff
                                },
                                contentDescription = stringResource(
                                    if (isApiTokenVisible) {
                                        R.string.tts_settings_hide_token
                                    } else {
                                        R.string.tts_settings_show_token
                                    }
                                ),
                            )
                        }
                    },
                    outputTransformation = if (isApiTokenVisible) {
                        null
                    } else {
                        OutputTransformation {
                            val len = length
                            if (len > 0) replace(0, len, "\u2022".repeat(len))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                if (ttsService.isProxyRoute(draftConfig)) {
                    Text(
                        text = stringResource(com.shifenmiao.core.R.string.voice_studio_proxy),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SettingsSection(title = stringResource(R.string.tts_settings_model_section)) {
            if (isCloudProvider) {
                GlassOutlinedTextField(
                    state = modelState,
                    label = { Text(stringResource(R.string.tts_settings_model_label)) },
                    placeholder = {
                        Text(
                            text = providerDescriptor?.defaultModel.orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                GlassOutlinedTextField(
                    state = voiceState,
                    label = { Text(stringResource(R.string.tts_settings_voice_label)) },
                    placeholder = {
                        Text(
                            text = providerDescriptor?.defaultVoice.orEmpty(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
            }
            val supportedVoices = providerDescriptor?.supportedVoices.orEmpty().takeIf { isCloudProvider }.orEmpty()
            if (supportedVoices.isNotEmpty()) {
                VoicePresetPicker(
                    voices = supportedVoices,
                    selectedVoice = voiceState.text.toString(),
                    onSelect = { voiceState.setTextAndPlaceCursorAtEnd(it) },
                    action = {
                        PreviewActionButton(
                            onClick = ::runPreview,
                            enabled = !isActionRunning,
                            isPreviewing = isPreviewing,
                        )
                    },
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    PreviewActionButton(
                        onClick = ::runPreview,
                        enabled = !isActionRunning,
                        isPreviewing = isPreviewing,
                    )
                }
            }
            if (providerType != TTSProviderType.MIMO) {
                GlassOutlinedTextField(
                    state = speedState,
                    label = { Text(stringResource(R.string.tts_settings_speed_label)) },
                    placeholder = { Text("1.0") },
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassTonalButton(
                onClick = ::saveDraftConfig,
                enabled = !isActionRunning,
                modifier = Modifier.weight(1f),
            ) {
                Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSave, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    stringResource(
                        if (isSaving) R.string.tts_settings_save_loading
                        else R.string.tts_settings_save_action
                    )
                )
            }

            GlassTonalButton(
                onClick = { showResetConfirmDialog = true },
                enabled = !isActionRunning,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    stringResource(
                        if (isResetting) R.string.tts_settings_reset_loading
                        else R.string.tts_settings_reset_action
                    )
                )
            }
        }

        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            style = GlassStyle.Thin,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tts_settings_cache_size_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = cacheSize?.let {
                            stringResource(
                                R.string.tts_settings_cache_size_value,
                                Formatter.formatFileSize(context, it),
                            )
                        } ?: stringResource(R.string.tts_settings_cache_size_loading),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                GlassTonalButton(
                    onClick = {
                        coroutineScope.launch {
                            isClearingCache = true
                            runCatching {
                                val clearedSize = withContext(Dispatchers.IO) { ttsService.getCacheSize() }
                                withContext(Dispatchers.IO) { ttsService.clearAllCache() }
                                clearedSize
                            }.onSuccess { clearedSize ->
                                val message = if (clearedSize > 0L) {
                                    getString(
                                        R.string.tts_settings_clear_cache_success_with_size,
                                        Formatter.formatFileSize(context, clearedSize),
                                    )
                                } else {
                                    getString(R.string.tts_settings_clear_cache_success)
                                }
                                refreshCacheSize()
                                AppToastHost.showToast(message)
                            }.onFailure {
                                AppToastHost.showFailureToast(it)
                            }
                            isClearingCache = false
                        }
                    },
                    enabled = !isActionRunning,
                ) {
                    Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        stringResource(
                            if (isClearingCache) R.string.tts_settings_clear_cache_loading
                            else R.string.tts_settings_clear_cache_action
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showResetConfirmDialog) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text(stringResource(R.string.tts_settings_reset_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.tts_settings_reset_confirm_message,
                        stringResource(providerType.labelRes()),
                    )
                )
            },
            confirmButton = {
                OneBoxDangerButton(
                    text = stringResource(R.string.tts_settings_reset_action),
                    onClick = {
                        coroutineScope.launch {
                            showResetConfirmDialog = false
                            isResetting = true
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    ttsService.updateConfig(
                                        ttsService.createDefaultConfig(providerType)
                                    )
                                }
                            }.onSuccess {
                                AppToastHost.showToast(getString(R.string.tts_settings_reset_success))
                            }.onFailure {
                                AppToastHost.showFailureToast(it)
                            }
                            isResetting = false
                        }
                    },
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(CoreR.string.button_cancel),
                    onClick = { showResetConfirmDialog = false },
                )
            },
        )
    }
}

@Composable
private fun PreviewActionButton(
    onClick: () -> Unit,
    enabled: Boolean,
    isPreviewing: Boolean,
    modifier: Modifier = Modifier,
) {
    GlassTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
    ) {
        Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePlay, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            stringResource(
                if (isPreviewing) R.string.tts_settings_preview_loading
                else R.string.tts_settings_preview_action
            )
        )
    }
}

// 音色专名（冰糖、Mia 等）是接口音色 ID 对应的产品名，不翻译。
// 只把「默认 / 中文女」这类语言和性别说明走字符串资源。
private data class VoicePreset(
    val name: String,
    @StringRes val traitRes: Int,
)

private val VOICE_PRESETS = mapOf(
    "mimo_default" to VoicePreset("MiMo", R.string.tts_voice_trait_default),
    "冰糖" to VoicePreset("冰糖", R.string.tts_voice_trait_zh_female),
    "茉莉" to VoicePreset("茉莉", R.string.tts_voice_trait_zh_female),
    "苏打" to VoicePreset("苏打", R.string.tts_voice_trait_zh_male),
    "白桦" to VoicePreset("白桦", R.string.tts_voice_trait_zh_male),
    "Mia" to VoicePreset("Mia", R.string.tts_voice_trait_en_female),
    "Chloe" to VoicePreset("Chloe", R.string.tts_voice_trait_en_female),
    "Milo" to VoicePreset("Milo", R.string.tts_voice_trait_en_male),
    "Dean" to VoicePreset("Dean", R.string.tts_voice_trait_en_male),
)

@Composable
private fun voicePresetLabel(id: String): String {
    val preset = VOICE_PRESETS[id] ?: return id
    return stringResource(
        R.string.tts_voice_preset_format,
        preset.name,
        stringResource(preset.traitRes),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VoicePresetPicker(
    voices: List<String>,
    selectedVoice: String,
    onSelect: (String) -> Unit,
    action: (@Composable () -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.tts_settings_presets_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            action?.invoke()
        }
        FlexBox(
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            voices.forEach { id ->
                val isSelected = selectedVoice == id
                GlassFilterChip(
                    selected = isSelected,
                    onClick = { onSelect(id) },
                    label = {
                        Text(
                            text = voicePresetLabel(id),
                            style = if (isSelected) {
                                MaterialTheme.typography.labelMediumEmphasized
                            } else {
                                MaterialTheme.typography.labelMedium
                            },
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            }
        }
    }
}

@Composable
private fun ProviderSelector(
    descriptors: List<TTSProviderDescriptor>,
    selected: TTSProviderType,
    onSelect: (TTSProviderType) -> Unit,
) {
    SelectorField(
        selected = selected,
        options = descriptors.map { it.type },
        optionLabel = { stringResource(it.labelRes()) },
        onSelect = onSelect,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

private fun TTSProviderType.endpointPlaceholderRes(): Int = when (this) {
    TTSProviderType.MIMO -> R.string.tts_settings_mimo_endpoint_placeholder
    TTSProviderType.OPENAI_COMPATIBLE -> R.string.tts_settings_openai_endpoint_placeholder
    TTSProviderType.SYSTEM -> R.string.tts_settings_openai_endpoint_placeholder
}

private fun TTSProviderType.labelRes(): Int = when (this) {
    TTSProviderType.MIMO -> R.string.tts_settings_provider_mimo
    TTSProviderType.OPENAI_COMPATIBLE -> R.string.tts_settings_provider_openai
    TTSProviderType.SYSTEM -> R.string.tts_settings_provider_system
}

