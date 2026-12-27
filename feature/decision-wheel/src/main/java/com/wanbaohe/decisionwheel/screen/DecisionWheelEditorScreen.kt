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

package com.wanbaohe.decisionwheel.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.core.ui.widget.other.DecisionWheelCanvas
import com.wanbaohe.core.ui.widget.other.DecisionWheelItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAssistant
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExitToApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinus
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.theme.DisabledAlpha
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.bottomBarBackground
import com.wanbaohe.core.ui.widget.system.OneBoxButtonIcon
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.core.ui.widget.system.OneBoxPillButton
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.decisionwheel.R
import com.wanbaohe.decisionwheel.component.DecisionWheelEditorComponent
import com.wanbaohe.decisionwheel.component.WheelOption
import com.wanbaohe.decisionwheel.ui.DecisionWheelPalettePickerSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Locale
import kotlin.math.roundToInt

private val SINGLE_OPTION_SWATCHES = listOf(
    Color(0xFF5A8FB8),
    Color(0xFF4D9A8D),
    Color(0xFF7B9B63),
    Color(0xFFC49253),
    Color(0xFFC8725E),
    Color(0xFFB7688A),
    Color(0xFF8A72B8),
    Color(0xFF5E74B6),
    Color(0xFF4F94A8),
    Color(0xFF9C8B5C),
    Color(0xFFA66B6B),
    Color(0xFF6B8A7A)
)

@Composable
fun DecisionWheelEditorScreen(
    component: DecisionWheelEditorComponent
) {
    val uiState by component.uiState.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var showPaletteSheet by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var colorEditingOption by remember { mutableStateOf<WheelOption?>(null) }
    var undoMessage by remember { mutableStateOf<String?>(null) }
    val removedTip = stringResource(R.string.option_removed)

    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    val listState = rememberLazyListState()

    val titleState = rememberTextFieldState(initialText = uiState.title)
    LaunchedEffect(uiState.loading) {
        if (!uiState.loading && titleState.text.toString() != uiState.title) {
            titleState.setTextAndPlaceCursorAtEnd(uiState.title)
        }
    }
    LaunchedEffect(titleState, uiState.loading) {
        if (uiState.loading) return@LaunchedEffect
        snapshotFlow { titleState.text.toString() }
            .distinctUntilChanged()
            .collect { text ->
                if (text != component.uiState.value.title) {
                    component.updateTitle(text)
                }
            }
    }

    val baseColor = uiState.options.firstOrNull { it.color != Color.Unspecified }?.color
        ?: MaterialTheme.colorScheme.primaryContainer
    val totalEnabledWeight = remember(uiState.options) {
        uiState.options.asSequence().filter { it.enabled }.sumOf { it.weight.toDouble() }.toFloat()
    }
    val removedCount = remember(uiState.options) { uiState.options.count { !it.enabled } }

    fun requestBack() {
        if (uiState.dirty) showDiscardConfirm = true else component.goBack()
    }

    BackHandler(enabled = uiState.dirty) {
        showDiscardConfirm = true
    }

    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val previewWheelItems = remember(uiState.options) {
        uiState.options.map {
            DecisionWheelItem(
                label = it.name,
                color = it.color,
                enabled = it.enabled,
                weight = it.weight
            )
        }
    }

    BaseScreen(
        title = stringResource(R.string.edit_wheel),
        onGoBack = ::requestBack,
        consumeImeInsets = true,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            navigationIconContentColor = colorScheme.onSurface,
            titleContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
        actions = {
            GlassIconButton(
                onClick = component::save,
                enabled = uiState.canSave
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineSave,
                    contentDescription = stringResource(R.string.save),
                )
            }
        },
        bottomBar = {
            EditorBottomActionBar(
                onAddClick = { showAddDialog = true },
                onAiCreateClick = { component.prepareAiCreate { showAiDialog = true } },
                onAiAssistantClick = component::openAiAssistant,
            )
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = OneBoxDesignSystem.screenPadding)
        ) {
            val isSplitEditor = maxWidth >= 720.dp && maxWidth > maxHeight * 1.05f

            val editorListColumn: @Composable (Modifier) -> Unit = { colModifier ->
                Column(
                    modifier = colModifier,
                    verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing)
                ) {
                    Spacer(modifier = Modifier.height(OneBoxDesignSystem.microSpacing))

                    Column(verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)) {
                        OneBoxSectionHeader(title = stringResource(R.string.wheel_title))
                        OneBoxOutlinedTextField(
                            state = titleState,
                            placeholder = { Text(stringResource(R.string.wheel_title)) },
                            modifier = Modifier.fillMaxWidth(),
                            lineLimits = TextFieldLineLimits.SingleLine,
                        )
                    }

                    // 手机竖屏：紧凑的实时权重色带预览
                    if (!isSplitEditor && uiState.options.isNotEmpty() && totalEnabledWeight > 0f) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(OneBoxDesignSystem.pillShape)
                                .background(colorScheme.surfaceContainerHigh),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            uiState.options.forEach { opt ->
                                if (opt.enabled && opt.weight > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .weight(opt.weight)
                                            .fillMaxHeight()
                                            .clip(OneBoxDesignSystem.pillShape)
                                            .background(ColorGenerator.harmonizeSectorForTheme(opt.color, isDark))
                                    )
                                }
                            }
                        }
                    }

                    OneBoxSectionHeader(
                        title = stringResource(R.string.options_list_count, uiState.options.size),
                        trailing = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (removedCount > 0) {
                                    GlassTextButton(
                                        onClick = component::restoreAllOptions,
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.restore_all_action),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                                OneSecondaryButton(
                                    text = stringResource(R.string.palette_scheme),
                                    onClick = { showPaletteSheet = true },
                                    leadingIcon = Icons.Outlined.LineTheme,
                                )
                            }
                        }
                    )

                    LazyColumn(
                        state = listState,
                        cacheWindow = cacheWindow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = OneBoxDesignSystem.itemSpacing),
                        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.blockSpacing)
                    ) {
                        itemsIndexed(
                            items = uiState.options,
                            key = { _, option -> option.id },
                            contentType = { _, _ -> "option_row" }
                        ) { index, option ->
                            val sharePercent = if (option.enabled && totalEnabledWeight > 0f) {
                                ((option.weight / totalEnabledWeight) * 100f).roundToInt()
                            } else null

                            OptionEditRow(
                                option = option,
                                sharePercent = sharePercent,
                                canDelete = uiState.options.size > 2,
                                canMoveUp = index > 0,
                                canMoveDown = index < uiState.options.lastIndex,
                                onColorClick = { colorEditingOption = option },
                                onRename = { component.renameOption(option.id, it) },
                                onWeightChange = { component.setWeight(option.id, it) },
                                onDelete = {
                                    if (component.removeOption(option.id)) {
                                        undoMessage = removedTip.format(option.name)
                                    }
                                },
                                onMoveUp = { component.moveOption(index, index - 1) },
                                onMoveDown = { component.moveOption(index, index + 1) },
                                onRestore = { component.setOptionEnabled(option.id, true) },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                    placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                    fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                ),
                            )
                        }
                    }

                    AnimatedVisibility(visible = undoMessage != null) {
                        Box(modifier = Modifier.padding(bottom = OneBoxDesignSystem.compactSpacing)) {
                            UndoBar(
                                text = undoMessage.orEmpty(),
                                onUndo = {
                                    component.undoRemove()
                                    undoMessage = null
                                },
                                onDismiss = {
                                    component.consumeUndo()
                                    undoMessage = null
                                }
                            )
                        }
                    }
                }
            }

            if (isSplitEditor) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewWheelItems.size >= 2) {
                            DecisionWheelCanvas(
                                items = previewWheelItems,
                                rotation = 0f,
                                modifier = Modifier
                                    .widthIn(max = 360.dp)
                                    .fillMaxWidth(0.92f)
                                    .aspectRatio(1f)
                            )
                        }
                    }
                    editorListColumn(
                        Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    )
                }
            } else {
                editorListColumn(Modifier.fillMaxSize())
            }
        }
    }

    AddOptionDialog(
        visible = showAddDialog,
        onDismiss = { showAddDialog = false },
        onAdd = { raw ->
            component.addOptionsFromText(raw)
            showAddDialog = false
        },
        onAddAndContinue = { raw ->
            component.addOptionsFromText(raw)
        }
    )

    colorEditingOption?.let { editing ->
        OptionColorDialog(
            visible = true,
            optionName = editing.name,
            selectedColor = editing.color,
            onDismiss = { colorEditingOption = null },
            onSelectColor = { color ->
                component.setOptionColor(editing.id, color)
                colorEditingOption = null
            }
        )
    }

    EnhancedAlertDialog(
        visible = showDiscardConfirm,
        containerColor = AppTheme.colors.getContainerSurfaceColor(),
        onDismissRequest = { showDiscardConfirm = false },
        title = {
            Text(stringResource(R.string.discard_changes_title), fontWeight = FontWeight.Bold)
        },
        text = {
            Text(stringResource(R.string.discard_changes_message))
        },
        confirmButton = {
            OneBoxDangerButton(
                text = stringResource(R.string.discard_action),
                leadingIcon = Icons.Outlined.LineExitToApp,
                onClick = {
                    showDiscardConfirm = false
                    component.goBack()
                },
            )
        },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(R.string.cancel),
                leadingIcon = Icons.Outlined.LineClose,
                onClick = { showDiscardConfirm = false },
            )
        }
    )

    if (showAiDialog) {
        val fallbackTopic = stringResource(R.string.ai_create_fallback_topic)
        val initialPrompt = stringResource(
            R.string.ai_create_filler,
            uiState.title.ifBlank { fallbackTopic }
        )
        AiCreateDialog(
            visible = true,
            initialPrompt = initialPrompt,
            generating = uiState.aiGenerating,
            suggestions = uiState.aiSuggestions,
            error = uiState.aiError,
            onDismiss = {
                showAiDialog = false
                component.clearAiState()
            },
            onGenerate = component::requestAiOptions,
            onApply = {
                component.applyAiSuggestions()
                showAiDialog = false
            }
        )
    }

    DecisionWheelPalettePickerSheet(
        visible = showPaletteSheet,
        onDismiss = { showPaletteSheet = false },
        initialBaseColor = baseColor,
        previewCount = uiState.options.size,
        onConfirm = { color ->
            component.applyPalette(color)
            showPaletteSheet = false
        }
    )
}

@Composable
private fun EditorBottomActionBar(
    onAddClick: () -> Unit,
    onAiCreateClick: () -> Unit,
    onAiAssistantClick: () -> Unit,
) {
    val actionLabelStyle = MaterialTheme.typography.labelLarge
    val actionLabelAutoSize = remember(actionLabelStyle.fontSize) {
        val maxSize = actionLabelStyle.fontSize.takeIf { it.isSpecified } ?: 14.sp
        val minSize = 11.sp
        TextAutoSize.StepBased(
            minFontSize = if (maxSize > minSize) minSize else maxSize,
            maxFontSize = maxSize,
            stepSize = 0.5.sp,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .bottomBarBackground(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
                .padding(
                    horizontal = OneBoxDesignSystem.screenPadding,
                    vertical = OneBoxDesignSystem.compactSpacing,
                ),
            horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OneSecondaryButton(
                text = stringResource(R.string.ai_assistant_action),
                onClick = onAiAssistantClick,
                leadingIcon = Icons.Outlined.LineAssistant,
                textAutoSize = actionLabelAutoSize,
                modifier = Modifier.weight(1f),
            )
            OneBoxPillButton(
                text = stringResource(R.string.ai_create_options),
                onClick = onAiCreateClick,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                textAutoSize = actionLabelAutoSize,
                leadingIcon = {
                    OneBoxButtonIcon(
                        imageVector = Icons.Outlined.LineAutoFix,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                },
                modifier = Modifier.weight(1f),
            )
            OnePrimaryButton(
                text = stringResource(R.string.add),
                onClick = onAddClick,
                leadingIcon = Icons.Outlined.Add,
                textAutoSize = actionLabelAutoSize,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun OptionEditRow(
    option: WheelOption,
    sharePercent: Int?,
    canDelete: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onColorClick: () -> Unit,
    onRename: (String) -> Unit,
    onWeightChange: (Float) -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nameState = rememberTextFieldState(initialText = option.name)
    LaunchedEffect(option.id) {
        if (nameState.text.toString() != option.name) {
            nameState.setTextAndPlaceCursorAtEnd(option.name)
        }
    }
    LaunchedEffect(nameState, option.id) {
        snapshotFlow { nameState.text.toString() }
            .distinctUntilChanged()
            .collect { text ->
                if (text.isNotBlank() && text != option.name) {
                    onRename(text)
                }
            }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)
    ) {
        OneBoxOutlinedTextField(
            state = nameState,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.option_name)) },
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
            ),
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(option.color)
                        .clickable(role = Role.Button, onClick = onColorClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    )
                }
            },
            trailingIcon = {
                IconButton(
                    onClick = onDelete,
                    enabled = canDelete,
                    modifier = Modifier.alpha(if (canDelete) 1f else DisabledAlpha),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.delete),
                        tint = if (canDelete) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp),
                    )
                }
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.option_weight),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            WeightStepper(
                weight = option.weight,
                onChange = onWeightChange
            )

            if (sharePercent != null) {
                Text(
                    text = "$sharePercent%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!option.enabled) {
                GlassTextButton(
                    onClick = onRestore,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    Text(
                        text = stringResource(R.string.option_removed_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            GlassSurface(
                shape = OneBoxDesignSystem.pillShape,
                style = GlassStyle.Thin,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                borderWidth = 0.dp,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                ) {
                    PillMiniIconButton(
                        onClick = onMoveUp,
                        enabled = canMoveUp,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineKeyboardArrowUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    PillMiniIconButton(
                        onClick = onMoveDown,
                        enabled = canMoveDown,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineKeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PillMiniIconButton(
    onClick: () -> Unit,
    enabled: Boolean,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .alpha(if (enabled) 1f else DisabledAlpha)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun WeightStepper(
    weight: Float,
    onChange: (Float) -> Unit
) {
    val canDecrease = weight > 0.25f
    val canIncrease = weight < 10f

    GlassSurface(
        shape = OneBoxDesignSystem.pillShape,
        style = GlassStyle.Thin,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        borderWidth = 0.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
        ) {
            PillMiniIconButton(
                onClick = { onChange(weight - 0.5f) },
                enabled = canDecrease,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineMinus,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = weight.trimText(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(min = 28.dp),
                textAlign = TextAlign.Center,
            )
            PillMiniIconButton(
                onClick = { onChange(weight + 0.5f) },
                enabled = canIncrease,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun UndoBar(
    text: String,
    onUndo: () -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(text) {
        delay(5000)
        onDismiss()
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = OneBoxDesignSystem.listRowShape,
        style = OneBoxDesignSystem.sectionGlassStyle,
        borderWidth = 0.dp,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.undo),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(
                    onClick = onUndo,
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                )
            )
        }
    }
}

@Composable
private fun AddOptionDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    onAddAndContinue: (String) -> Unit
) {
    val nameState = rememberTextFieldState()
    LaunchedEffect(visible) {
        if (visible) nameState.setTextAndPlaceCursorAtEnd("")
    }
    val hasText = nameState.text.isNotBlank()

    EnhancedAlertDialog(
        visible = visible,
        containerColor = AppTheme.colors.getContainerSurfaceColor(),
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.add_new_option), fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OneBoxOutlinedTextField(
                    state = nameState,
                    label = { Text(stringResource(R.string.option_name)) },
                    placeholder = { Text(stringResource(R.string.batch_add_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 5),
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OneSecondaryButton(
                    text = stringResource(R.string.add_and_continue),
                    leadingIcon = Icons.Outlined.Add,
                    onClick = {
                        val raw = nameState.text.toString()
                        if (raw.isNotBlank()) {
                            onAddAndContinue(raw)
                            nameState.setTextAndPlaceCursorAtEnd("")
                        }
                    },
                    enabled = hasText,
                )
                OnePrimaryButton(
                    text = stringResource(R.string.add),
                    leadingIcon = Icons.Outlined.Check,
                    onClick = {
                        val raw = nameState.text.toString()
                        if (raw.isNotBlank()) onAdd(raw)
                    },
                    enabled = hasText,
                )
            }
        },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(R.string.cancel),
                leadingIcon = Icons.Outlined.LineClose,
                onClick = onDismiss,
            )
        }
    )
}

@Composable
private fun OptionColorDialog(
    visible: Boolean,
    optionName: String,
    selectedColor: Color,
    onDismiss: () -> Unit,
    onSelectColor: (Color) -> Unit
) {
    EnhancedAlertDialog(
        visible = visible,
        containerColor = AppTheme.colors.getContainerSurfaceColor(),
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = optionName.ifBlank { stringResource(R.string.select_color) },
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(10.dp)
                    rowGap(10.dp)
                }
            ) {
                SINGLE_OPTION_SWATCHES.forEach { swatch ->
                    val isSelected = swatch == selectedColor
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .clickable(role = Role.Button) { onSelectColor(swatch) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = ColorGenerator.contentColorFor(swatch),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            OneSecondaryButton(
                text = stringResource(R.string.close),
                leadingIcon = Icons.Outlined.LineClose,
                onClick = onDismiss,
            )
        }
    )
}

@Composable
private fun AiCreateDialog(
    visible: Boolean,
    initialPrompt: String,
    generating: Boolean,
    suggestions: List<String>,
    error: String?,
    onDismiss: () -> Unit,
    onGenerate: (String) -> Unit,
    onApply: () -> Unit
) {
    val promptState = rememberTextFieldState(initialText = initialPrompt)
    LaunchedEffect(initialPrompt) {
        promptState.setTextAndPlaceCursorAtEnd(initialPrompt)
    }
    val engineMissing = error?.contains("engine", ignoreCase = true) == true

    EnhancedAlertDialog(
        visible = visible,
        containerColor = AppTheme.colors.getContainerSurfaceColor(),
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.ai_create_title), fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OneBoxOutlinedTextField(
                    state = promptState,
                    label = { Text(stringResource(R.string.ai_create_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                    lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
                )

                if (generating) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = stringResource(R.string.ai_generating),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!generating && error != null) {
                    Text(
                        text = stringResource(
                            if (engineMissing) R.string.ai_engine_not_configured
                            else R.string.ai_create_failed
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }

                if (suggestions.isNotEmpty()) {
                    FlexBox(
                        config = {
                            wrap(FlexWrap.Wrap)
                            columnGap(6.dp)
                            rowGap(6.dp)
                        },
                    ) {
                        suggestions.forEach { name ->
                            GlassSurface(
                                shape = OneBoxDesignSystem.chipShape,
                                style = GlassStyle.Medium,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                borderWidth = 0.dp,
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            OneBoxPillButton(
                text = if (suggestions.isEmpty()) {
                    stringResource(R.string.ai_create_options)
                } else {
                    stringResource(R.string.ai_add_count, suggestions.size)
                },
                onClick = {
                    if (suggestions.isEmpty()) onGenerate(promptState.text.toString()) else onApply()
                },
                enabled = !generating && promptState.text.isNotBlank(),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                leadingIcon = {
                    OneBoxButtonIcon(
                        imageVector = if (suggestions.isEmpty()) {
                            Icons.Outlined.LineAutoFix
                        } else {
                            Icons.Outlined.Add
                        },
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                },
            )
        },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(R.string.cancel),
                leadingIcon = Icons.Outlined.LineClose,
                onClick = onDismiss,
            )
        }
    )
}

private fun Float.trimText(): String =
    if (this % 1f == 0f) toInt().toString() else String.format(Locale.US, "%.1f", this)
