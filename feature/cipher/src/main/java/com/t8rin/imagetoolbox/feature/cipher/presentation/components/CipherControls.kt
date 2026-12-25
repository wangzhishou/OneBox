/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.t8rin.imagetoolbox.feature.cipher.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.domain.model.CipherType
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShuffle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWarning
import com.t8rin.imagetoolbox.feature.cipher.presentation.screenLogic.CipherComponent
import com.wanbaohe.cipher.algorithms.CipherAlgorithmCatalog
import com.wanbaohe.core.ui.utils.helper.ContextUtils.rememberFilename
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSearchTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import kotlinx.coroutines.flow.collectLatest

@Composable
internal fun CipherKeyControls(
    component: CipherComponent,
    onExecute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filename = component.uri?.let { rememberFilename(it) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        GlassSegmentedButtonRow(
            options = listOf(true, false),
            selectedOption = component.isEncrypt,
            onOptionSelected = { component.setIsEncrypt(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { encrypt ->
                Text(
                    text = stringResource(if (encrypt) CoreR.string.encryption else CoreR.string.decryption),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            rowStyle = GlassStyle.Regular,
            selectedStyle = GlassStyle.Medium,
            rowBorderWidth = 0.dp,
            buttonBorderWidth = 0.dp,
        )

        if (filename != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = filename,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        CipherPasswordField(
            component = component,
            onExecute = onExecute,
            compact = false,
            modifier = Modifier.fillMaxWidth(),
        )

        if (CipherAlgorithmCatalog.isLegacy(component.cipherType)) {
            LegacyCipherHint()
        }
    }
}

@Composable
internal fun CipherPasswordField(
    component: CipherComponent,
    onExecute: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val keyState = rememberTextFieldState(component.key)
    var keyVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(component.key) {
        if (keyState.text.toString() != component.key) {
            keyState.setTextAndPlaceCursorAtEnd(component.key)
        }
    }
    LaunchedEffect(keyState) {
        snapshotFlow { keyState.text.toString() }.collectLatest { text ->
            if (text != component.key) component.updateKey(text)
        }
    }

    val canExecute = component.key.isNotEmpty() && component.uri != null && !component.isSaving
    val keyLabel = stringResource(CoreR.string.key)

    GlassOutlinedTextField(
        state = keyState,
        label = if (compact) null else ({ Text(keyLabel) }),
        placeholder = if (compact) ({ Text(keyLabel) }) else null,
        leadingIcon = {
            Icon(
                imageVector = CoreIcons.Outlined.LineLock,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 18.dp else 20.dp),
            )
        },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!compact) {
                    GlassIconButton(
                        onClick = { component.updateKey(component.generateRandomPassword()) },
                        showBackground = false,
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineShuffle,
                            contentDescription = stringResource(CoreR.string.generate_password),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                GlassIconButton(
                    onClick = { keyVisible = !keyVisible },
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = if (keyVisible) CoreIcons.Outlined.LineVisibilityOff else CoreIcons.Outlined.LineVisibility,
                        contentDescription = stringResource(
                            if (keyVisible) CoreR.string.ui_cipher_stage_hide_password
                            else CoreR.string.ui_cipher_stage_show_password
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(if (compact) 18.dp else 20.dp),
                    )
                }
            }
        },
        outputTransformation = if (keyVisible) {
            null
        } else {
            OutputTransformation {
                if (length > 0) replace(0, length, "•".repeat(length))
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        onKeyboardAction = KeyboardActionHandler {
            if (canExecute) onExecute()
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        style = if (compact) GlassStyle.Regular else GlassStyle.Medium,
        contentPadding = if (compact) PaddingValues(horizontal = 10.dp, vertical = 4.dp) else null,
        modifier = modifier,
    )
}

@Composable
private fun LegacyCipherHint() {
    GlassSurface(
        style = GlassStyle.Thin,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = CircleShape,
        borderWidth = 0.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LineWarning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(CoreR.string.ui_cipher_stage_legacy_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun CipherAlgorithmControls(
    component: CipherComponent,
    onOpenAll: () -> Unit,
    onAlgorithmSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val curatedEntries = remember(component.cipherType) {
        CipherAlgorithmCatalog.commonWithSelected(component.cipherType)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = CoreIcons.Outlined.LineKey,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(CoreR.string.ui_cipher_stage_common_algorithms),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            GlassTextButton(
                onClick = onOpenAll,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineSearch,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text(text = stringResource(CoreR.string.all), maxLines = 1)
            }
        }

        SoundEffectOnInteraction(enabled = false) {
            DataSelector(
                value = component.cipherType,
                onValueChange = {
                    component.updateCipherType(it)
                    onAlgorithmSelected()
                },
                entries = curatedEntries,
                title = null,
                titleIcon = null,
                itemContentText = { CipherAlgorithmCatalog.chipLabel(it) },
                spanCount = 2,
                initialExpanded = true,
                canExpand = false,
                wrapItems = true,
                behaveAsContainer = false,
                selectedItemColor = MaterialTheme.colorScheme.primaryContainer,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = component.cipherType.name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (CipherAlgorithmCatalog.isLegacy(component.cipherType)) {
                Text(
                    text = stringResource(CoreR.string.legacy),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
internal fun CipherResultControls(
    component: CipherComponent,
    nameState: TextFieldState,
    onSave: (String) -> Unit,
    onShare: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = component.byteArray != null,
        modifier = modifier,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineCheckCircleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(CoreR.string.file_proceed),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }

            GlassOutlinedTextField(
                state = nameState,
                label = { Text(stringResource(CoreR.string.filename)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                style = GlassStyle.Medium,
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
                GlassTonalButton(onClick = { onSave(nameState.text.toString()) }) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineSave,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(text = stringResource(CoreR.string.save), maxLines = 1)
                }
                GlassTonalButton(
                    onClick = { onShare(nameState.text.toString()) },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineShare,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(text = stringResource(CoreR.string.share), maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun CipherAllAlgorithmsSheet(
    visible: Boolean,
    selected: CipherType,
    onSelect: (CipherType) -> Unit,
    onDismiss: () -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { dismissed -> if (!dismissed) onDismiss() },
        title = stringResource(CoreR.string.ui_cipher_stage_all_algorithms),
    ) {
        key(visible) {
            AllAlgorithmsContent(
                selected = selected,
                onSelect = onSelect,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun AllAlgorithmsContent(
    selected: CipherType,
    onSelect: (CipherType) -> Unit,
    onDismiss: () -> Unit,
) {
    val searchState = rememberTextFieldState()
    var selectedFamily by rememberSaveable { mutableStateOf("all") }
    val query = searchState.text.toString()
    val filterFamilies = remember { CipherAlgorithmCatalog.availableFilterFamilies() }

    val filtered = remember(query, selectedFamily) {
        CipherType.entries.filter { type ->
            (selectedFamily == "all" || CipherAlgorithmCatalog.familyIdOf(type) == selectedFamily) &&
                CipherAlgorithmCatalog.matchesQuery(type, query)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
    ) {
        GlassSearchTextField(
            state = searchState,
            placeholder = stringResource(CoreR.string.ui_cipher_stage_search_algorithms),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            GlassFilterChip(
                selected = selectedFamily == "all",
                onClick = { selectedFamily = "all" },
                label = { Text(stringResource(CoreR.string.all), maxLines = 1) },
            )
            filterFamilies.forEach { family ->
                GlassFilterChip(
                    selected = selectedFamily == family.id,
                    onClick = { selectedFamily = family.id },
                    label = { Text(family.label, maxLines = 1) },
                )
            }
        }

        if (filtered.isEmpty()) {
            Text(
                text = stringResource(CoreR.string.nothing_found_by_search),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
            )
        } else {
            SoundEffectOnInteraction(enabled = false) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp),
                ) {
                    items(
                        items = filtered,
                        key = { it.cipher },
                        contentType = { "cipher_algorithm" },
                    ) { type ->
                        AlgorithmGridItem(
                            type = type,
                            isSelected = type.cipher == selected.cipher,
                            onClick = {
                                onSelect(type)
                                onDismiss()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlgorithmGridItem(
    type: CipherType,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val title = CipherAlgorithmCatalog.sheetTitle(type)
    val detail = CipherAlgorithmCatalog.sheetSubtitle(
        type = type,
        title = title,
        fallbackDefaultMode = stringResource(CoreR.string.ui_cipher_stage_default_mode),
    )
    val subtitle = if (CipherAlgorithmCatalog.isLegacy(type)) {
        "${stringResource(CoreR.string.legacy)} · $detail"
    } else {
        detail
    }

    GlassSurface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        style = GlassStyle.Regular,
        color = containerColor,
        contentColor = contentColor,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
