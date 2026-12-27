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

package com.wanbaohe.translator.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.t8rin.imagetoolbox.core.resources.icons.VolumeUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRobot
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.translator.R
import com.wanbaohe.translator.component.TranslatorComponent
import com.wanbaohe.translator.component.TranslatorUiState
import com.wanbaohe.translator.domain.TranslationLanguage
import com.wanbaohe.translator.domain.TranslationModelMode
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import java.text.Collator
import java.util.Locale
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar


@Composable
internal fun TranslationPane(
    state: TranslatorUiState,
    onInputChange: (String) -> Unit,
    onSwap: () -> Unit,
    onTranslate: () -> Unit,
    onModelSelect: (TranslationModelMode) -> Unit,
    onVoiceInput: () -> Unit,
    onCameraInput: () -> Unit,
    onGalleryInput: () -> Unit,
    onClear: () -> Unit,
    onSpeak: () -> Unit,
    onFavorite: () -> Unit,
    onOpenLocalModels: () -> Unit,
    onOpenLanguagePicker: (LanguagePickerRequest) -> Unit,
    isKeyboardOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currentRecord = state.history.firstOrNull { it.id == state.currentRecordId }
    // 键盘弹出时把空间让给输入卡；译文还没产生时整张输出卡收起，
    // 翻译中/已有译文时保留输出卡，避免流式结果被挤没。
    val collapseOutputCard = isKeyboardOpen && !state.isTranslating && state.outputText.isBlank()
    val inputState = rememberTextFieldState(initialText = state.inputText)
    val latestInputText by rememberUpdatedState(state.inputText)
    val latestOnInputChange by rememberUpdatedState(onInputChange)
    LaunchedEffect(inputState) {
        snapshotFlow { inputState.text.toString() }.collect { current ->
            if (current != latestInputText) latestOnInputChange(current)
        }
    }
    LaunchedEffect(state.inputText) {
        if (state.inputText != inputState.text.toString()) {
            inputState.setTextAndPlaceCursorAtEnd(state.inputText)
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = AppTheme.dimens.pageHorizontal),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LanguageSelector(
                selected = state.sourceLanguage,
                onClick = {
                    onOpenLanguagePicker(LanguagePickerRequest(state.sourceLanguage, isSource = true))
                },
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onSwap, enabled = !state.isTranslating) {
                Icon(
                    Icons.Outlined.LineSwapHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            LanguageSelector(
                selected = state.targetLanguage,
                onClick = {
                    onOpenLanguagePicker(LanguagePickerRequest(state.targetLanguage, isSource = false))
                },
                modifier = Modifier.weight(1f),
            )
        }

        GlassCard(
            style = GlassStyle.Thick,
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (isKeyboardOpen) 2.5f else 1f),
        ) {
            val maxLengthTransformation = remember {
                InputTransformation {
                    if (length > TranslatorComponent.MAX_INPUT_LENGTH) {
                        replace(TranslatorComponent.MAX_INPUT_LENGTH, length, "")
                    }
                }
            }
            BasicTextField(
                state = inputState,
                inputTransformation = maxLengthTransformation,
                enabled = !state.isTranslating && !state.isRecognizingImage,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
                scrollState = rememberScrollState(),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                decorator = { innerTextField ->
                    Box {
                        if (inputState.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.translation_input_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            Text(
                text = "${state.inputText.length}/${TranslatorComponent.MAX_INPUT_LENGTH}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                val imageBusy = state.isRecognizingImage || state.isTranslating
                TranslationAction(
                    icon = Icons.Outlined.LineMic,
                    label = stringResource(R.string.translation_voice_input),
                    enabled = !imageBusy,
                    onClick = onVoiceInput,
                    modifier = Modifier.weight(1f),
                )
                TranslationAction(
                    icon = Icons.Outlined.LineCameraAlt,
                    label = stringResource(R.string.translation_camera_input),
                    enabled = !imageBusy,
                    onClick = onCameraInput,
                    modifier = Modifier.weight(1f),
                )
                TranslationAction(
                    icon = Icons.Outlined.LinePhotoLibrary,
                    label = stringResource(R.string.translation_gallery_input),
                    enabled = !imageBusy,
                    onClick = onGalleryInput,
                    modifier = Modifier.weight(1f),
                )
                TranslationAction(
                    icon = Icons.Outlined.LineClose,
                    label = stringResource(R.string.translation_clear),
                    enabled = !state.isRecognizingImage,
                    onClick = onClear,
                    modifier = Modifier.weight(1f),
                )
            }
            if (state.isRecognizingImage) {
                val progress = state.ocrDownloadProgress
                if (progress == null) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        val showLocalModelAction = state.errorRes == R.string.translation_local_model_missing &&
            state.modelMode == TranslationModelMode.LOCAL && !state.isLocalModelInstalled
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModelSelector(
                selected = state.modelMode,
                modes = state.supportedModelModes,
                modelNames = state.modelNames,
                showLocalModelAction = showLocalModelAction,
                onSelect = onModelSelect,
                onOpenLocalModels = onOpenLocalModels,
                modifier = Modifier.weight(1f),
            )
            EnhancedButton(
                onClick = onTranslate,
                enabled = !state.isTranslating && !state.isRecognizingImage,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                glassStyle = GlassStyle.None,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                if (state.isTranslating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    text = stringResource(
                        if (state.isTranslating) R.string.translation_in_progress else R.string.translation_action
                    ),
                    maxLines = 1,
                )
            }
        }

        if (!collapseOutputCard) {
            GlassCard(
                style = GlassStyle.Regular,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    when {
                        state.isTranslating && state.outputText.isBlank() -> CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        state.errorRes != null -> Text(
                            text = stringResource(state.errorRes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        state.outputText.isNotBlank() -> Text(
                            text = state.outputText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        else -> Text(
                            text = stringResource(R.string.translation_output_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    TranslationAction(
                        icon = Icons.Outlined.ContentCopy,
                        label = stringResource(R.string.translation_copy),
                        enabled = state.outputText.isNotBlank(),
                        onClick = {
                            copyText(context, state.outputText)
                            AppToastHost.showToast(com.t8rin.imagetoolbox.core.resources.R.string.copied)
                        },
                    )
                    TranslationAction(
                        icon = Icons.Outlined.VolumeUp,
                        label = stringResource(R.string.translation_read_aloud),
                        enabled = state.outputText.isNotBlank() && !state.isSpeaking,
                        onClick = onSpeak,
                    )
                    TranslationAction(
                        icon = if (currentRecord?.isFavorite == true) Icons.Outlined.LineStar else Icons.Outlined.LineStar,
                        label = stringResource(
                            if (currentRecord?.isFavorite == true) R.string.translation_unfavorite
                            else R.string.translation_favorite
                        ),
                        enabled = currentRecord != null,
                        onClick = onFavorite,
                    )
                }
            }
        }

    }
}

private fun String.modelDisplayName(): String = replaceFirstChar { it.titlecase() }

@Composable
private fun ModelSelector(
    selected: TranslationModelMode,
    modes: List<TranslationModelMode>,
    modelNames: Map<TranslationModelMode, String>,
    showLocalModelAction: Boolean,
    onSelect: (TranslationModelMode) -> Unit,
    onOpenLocalModels: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedModelName = modelNames[selected].orEmpty().modelDisplayName()
    Box(modifier = modifier) {
        GlassCard(
            onClick = { expanded = true },
            style = GlassStyle.Thin,
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineRobot,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = selectedModelName.ifBlank { stringResource(selected.labelRes()) },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Outlined.LineExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                )
            }
        }
        EnhancedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.matchParentSize(),
            maxWidth = 280.dp,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        ) {
            modes.forEach { mode ->
                DropdownMenuItem(
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(mode.labelRes()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (mode == selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            modelNames[mode]?.takeIf { it.isNotBlank() }?.let { modelName ->
                                Text(
                                    text = modelName.modelDisplayName(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    trailingIcon = {
                        if (mode == selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        } else {
                            Spacer(Modifier.size(24.dp))
                        }
                    },
                    onClick = {
                        onSelect(mode)
                        expanded = false
                    },
                )
            }
            if (showLocalModelAction) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.translation_download_local_model),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    },
                    onClick = {
                        expanded = false
                        onOpenLocalModels()
                    },
                )
            }
        }
    }
}

internal data class LanguagePickerRequest(
    val selected: TranslationLanguage,
    val isSource: Boolean,
)

@Composable
private fun LanguageSelector(
    selected: TranslationLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        GlassCard(
            onClick = onClick,
            style = GlassStyle.Thin,
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(selected.labelRes()),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
            )
        }
    }
}

private data class LocalizedLanguage(
    val language: TranslationLanguage,
    val label: String,
)

@Composable
internal fun LanguagePickerDialog(
    selected: TranslationLanguage,
    includeAuto: Boolean,
    onDismiss: () -> Unit,
    onSelect: (TranslationLanguage) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val context = LocalContext.current
    val locales = LocalConfiguration.current.locales
    val locale = if (locales.isEmpty) Locale.getDefault() else locales[0]
    val languages = remember(includeAuto, locale) {
        val collator = Collator.getInstance(locale)
        TranslationLanguage.entries
            .filter { includeAuto || it != TranslationLanguage.AUTO }
            .map { LocalizedLanguage(it, context.getString(it.labelRes())) }
            .sortedWith(
                compareBy<LocalizedLanguage> { it.language != TranslationLanguage.AUTO }
                    .thenComparator { first, second -> collator.compare(first.label, second.label) }
            )
    }
    val selectedIndex = languages.indexOfFirst { it.language == selected }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    LaunchedEffect(query) {
        if (query.isNotBlank()) listState.scrollToItem(0)
    }
    val filteredLanguages = remember(languages, query) {
        val search = query.trim()
        if (search.isEmpty()) {
            languages
        } else {
            languages.filter {
                it.label.contains(search, ignoreCase = true) ||
                    it.language.promptName.contains(search, ignoreCase = true) ||
                    it.language.code.contains(search, ignoreCase = true)
            }
        }
    }

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.translation_select_language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassOutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.translation_search_language_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 360.dp),
                ) {
                    items(
                        items = filteredLanguages,
                        key = { it.language.name },
                        contentType = { "language" },
                    ) { item ->
                        val language = item.language
                        val isSelected = language == selected
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
                                .then(
                                    if (isSelected) {
                                        Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onSelect(language) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            } else {
                                Spacer(Modifier.size(24.dp))
                            }
                        }
                    }
                    if (filteredLanguages.isEmpty()) {
                        item(key = "empty", contentType = "empty") {
                            Text(
                                text = stringResource(R.string.translation_language_search_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(24.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(com.shifenmiao.core.R.string.close))
            }
        },
    )
}

@Composable
private fun TranslationAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun copyText(context: Context, text: String) {
    context.getSystemService<ClipboardManager>()?.setPrimaryClip(
        ClipData.newPlainText("translation", text)
    )
}
