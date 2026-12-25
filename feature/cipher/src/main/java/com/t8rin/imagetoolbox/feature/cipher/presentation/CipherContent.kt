/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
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

package com.t8rin.imagetoolbox.feature.cipher.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ImmersiveBottomContent
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHelp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShieldKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShieldOpen
import com.t8rin.imagetoolbox.core.utils.getString
import com.t8rin.imagetoolbox.feature.cipher.domain.WrongKeyException
import com.t8rin.imagetoolbox.feature.cipher.presentation.components.CipherAllAlgorithmsSheet
import com.t8rin.imagetoolbox.feature.cipher.presentation.components.CipherAlgorithmControls
import com.t8rin.imagetoolbox.feature.cipher.presentation.components.CipherKeyControls
import com.t8rin.imagetoolbox.feature.cipher.presentation.components.CipherPasswordField
import com.t8rin.imagetoolbox.feature.cipher.presentation.components.CipherResultControls
import com.t8rin.imagetoolbox.feature.cipher.presentation.components.CipherTipSheet
import com.t8rin.imagetoolbox.feature.cipher.presentation.screenLogic.CipherComponent
import com.wanbaohe.cipher.audio.rememberCipherStageSound
import com.wanbaohe.cipher.stage.CipherStage
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.ContextUtils.rememberFilename
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.AutoFilePicker

private const val TAB_KEY = "key"
private const val TAB_ALGORITHMS = "algorithms"

@Composable
fun CipherContent(
    component: CipherComponent
) {
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_KEY) }
    var showAllAlgorithms by rememberSaveable { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var soundEnabled by rememberSaveable { mutableStateOf(true) }

    val sound = rememberCipherStageSound(enabled = soundEnabled)
    val immersiveModeState = rememberImmersiveModeState()
    val canGoBack = component.canGoBack

    val filePicker = rememberFilePicker(onSuccess = component::setUri)
    val saveLauncher = rememberFileCreator(
        onSuccess = { uri ->
            component.saveCryptographyTo(
                uri = uri,
                onResult = component::parseFileSaveResult
            )
        }
    )

    AutoFilePicker(
        onAutoPick = filePicker::pickFile,
        isPickedAlready = component.initialUri != null
    )

    val filename = component.uri?.let { rememberFilename(it) }
    val suggestedName = remember(component.isEncrypt, filename, component.uri) {
        val base = filename ?: component.uri?.lastPathSegment ?: "file"
        (if (component.isEncrypt) "enc-" else "dec-") + base
    }
    val resultNameState = rememberTextFieldState(suggestedName)
    LaunchedEffect(suggestedName) {
        if (resultNameState.text.toString() != suggestedName) {
            resultNameState.setTextAndPlaceCursorAtEnd(suggestedName)
        }
    }

    val showConfetti: () -> Unit = AppToastHost::showConfetti

    val runCryptography: () -> Unit = {
        if (component.uri != null && component.key.isNotEmpty()) {
            component.startCryptography { throwable ->
                when {
                    throwable is WrongKeyException -> {
                        AppToastHost.showToast(
                            message = getString(CoreR.string.invalid_password_or_not_encrypted),
                            icon = CoreIcons.Outlined.LineError
                        )
                    }
                    throwable != null -> AppToastHost.showFailureToast(throwable = throwable)
                    else -> Unit
                }
            }
        }
    }

    val onSaveResult: (String) -> Unit = { name ->
        saveLauncher.make(name.ifBlank { suggestedName })
    }
    val onShareResult: (String) -> Unit = { name ->
        component.byteArray?.let { bytes ->
            component.shareFile(
                it = bytes,
                filename = name.ifBlank { suggestedName },
                onComplete = showConfetti
            )
        }
    }

    var lastSoundOperation by remember { mutableLongStateOf(component.operationCount) }
    LaunchedEffect(component.operationCount, sound) {
        if (component.operationCount == lastSoundOperation) return@LaunchedEffect
        lastSoundOperation = component.operationCount
        if (component.lastOperationSuccess == true) sound.playSuccess() else sound.playFailure()
    }

    val onBack: () -> Unit = {
        when {
            showAllAlgorithms -> showAllAlgorithms = false
            activeBottomTab != null -> activeBottomTab = null
            !canGoBack -> showExitDialog = true
            else -> component.onGoBack()
        }
    }

    BaseScreen(
        modifier = Modifier.fillMaxSize(),
        title = stringResource(
            when {
                component.uri == null -> CoreR.string.cipher
                component.isEncrypt -> CoreR.string.encryption
                else -> CoreR.string.decryption
            }
        ),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        consumeImeInsets = true,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        isBackHandler = !showAllAlgorithms,
        actions = {
            Box {
                GlassIconButton(onClick = { moreMenuExpanded = true }) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineMore,
                        contentDescription = stringResource(CoreR.string.actions),
                    )
                }
                CipherOverflowMenu(
                    expanded = moreMenuExpanded,
                    onDismiss = { moreMenuExpanded = false },
                    hasResult = component.byteArray != null,
                    onPickFile = filePicker::pickFile,
                    onReset = {
                        component.clearUri()
                        component.updateKey("")
                    },
                    onSave = { onSaveResult(resultNameState.text.toString()) },
                    onShare = { onShareResult(resultNameState.text.toString()) },
                    onAbout = component::showTip,
                )
            }
        },
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val contentMaxHeight = maxHeight
            val sidePanelWidth = if (maxWidth >= 960.dp) 320.dp else 280.dp
            val useSidePanel = maxWidth >= 640.dp && maxWidth > maxHeight
            LaunchedEffect(useSidePanel) {
                if (useSidePanel) activeBottomTab = null
            }

            val executeLabel = stringResource(if (component.isEncrypt) CoreR.string.encrypt else CoreR.string.decrypt)
            val executeIcon = if (component.isEncrypt) CoreIcons.Outlined.LineShieldKey else CoreIcons.Outlined.LineShieldOpen
            val executeEnabled = component.key.isNotEmpty() && component.uri != null && !component.isSaving
            val executeContent: @Composable () -> Unit = {
                Icon(imageVector = executeIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = executeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (useSidePanel) {
                Row(modifier = Modifier.fillMaxSize()) {
                    CipherStage(
                        component = component,
                        isImmersive = immersiveModeState.isImmersive,
                        soundEnabled = soundEnabled,
                        onToggleSound = { soundEnabled = !soundEnabled },
                        onPickFile = filePicker::pickFile,
                        onDialSettle = { sound.playRatchet() },
                        onBackgroundTap = { immersiveModeState.toggle() },
                        padBottomInset = true,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    CipherSidePanel(
                        width = sidePanelWidth,
                        compactLayout = contentMaxHeight < 220.dp,
                        isImmersive = immersiveModeState.isImmersive,
                        component = component,
                        resultNameState = resultNameState,
                        onExecute = runCryptography,
                        onSave = onSaveResult,
                        onShare = onShareResult,
                        onOpenAllAlgorithms = { showAllAlgorithms = true },
                        onAlgorithmSelected = { sound.playRatchet() },
                        executeEnabled = executeEnabled,
                        executeContent = executeContent,
                    )
                }
            } else {
                val tabs = listOf(
                    GlassEditorTab(
                        id = TAB_KEY,
                        label = stringResource(CoreR.string.key),
                        icon = CoreIcons.Outlined.LineKey,
                    ),
                    GlassEditorTab(
                        id = TAB_ALGORITHMS,
                        label = stringResource(CoreR.string.algorithms),
                        icon = CoreIcons.Outlined.LineSettings,
                    ),
                )

                Column(modifier = Modifier.fillMaxSize()) {
                    CipherStage(
                        component = component,
                        isImmersive = immersiveModeState.isImmersive,
                        soundEnabled = soundEnabled,
                        onToggleSound = { soundEnabled = !soundEnabled },
                        onPickFile = filePicker::pickFile,
                        onDialSettle = { sound.playRatchet() },
                        onBackgroundTap = {
                            if (activeBottomTab != null) activeBottomTab = null else immersiveModeState.toggle()
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    ImmersiveBottomContent(visible = immersiveModeState.isUiVisible) {
                        GlassEditorBottomChrome(
                            tabs = tabs,
                            activeTabId = activeBottomTab,
                            onTabClick = { id -> activeBottomTab = if (activeBottomTab == id) null else id },
                            trailingAction = {
                                GlassButton(
                                    onClick = runCryptography,
                                    enabled = executeEnabled,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ) {
                                    executeContent()
                                }
                            },
                            maxPanelHeight = (contentMaxHeight - 100.dp).coerceIn(0.dp, 270.dp),
                            navigationBarsPadding = true,
                            panelContent = { tabId ->
                                Column(
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 4.dp)
                                ) {
                                    if (tabId == TAB_KEY) {
                                        CipherKeyControls(
                                            component = component,
                                            onExecute = runCryptography,
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        CipherResultControls(
                                            component = component,
                                            nameState = resultNameState,
                                            onSave = onSaveResult,
                                            onShare = onShareResult,
                                        )
                                    } else {
                                        CipherAlgorithmControls(
                                            component = component,
                                            onOpenAll = { showAllAlgorithms = true },
                                            onAlgorithmSelected = { sound.playRatchet() },
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    CipherAllAlgorithmsSheet(
        visible = showAllAlgorithms,
        selected = component.cipherType,
        onSelect = {
            component.updateCipherType(it)
            sound.playRatchet()
        },
        onDismiss = { showAllAlgorithms = false },
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog
    )

    CipherTipSheet(
        visible = component.showTip,
        onDismiss = component::hideTip
    )

    LoadingDialog(
        visible = component.isSaving,
        onCancelLoading = component::cancelSaving
    )
}

@Composable
private fun CipherOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    hasResult: Boolean,
    onPickFile: () -> Unit,
    onReset: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onAbout: () -> Unit,
) {
    EnhancedDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(CoreR.string.pick_file)) },
            leadingIcon = { Icon(CoreIcons.Outlined.LineFileOpen, contentDescription = null) },
            onClick = {
                onDismiss()
                onPickFile()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(CoreR.string.reset)) },
            leadingIcon = { Icon(CoreIcons.Outlined.LineRestartAlt, contentDescription = null) },
            onClick = {
                onDismiss()
                onReset()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(CoreR.string.save)) },
            enabled = hasResult,
            leadingIcon = { Icon(CoreIcons.Outlined.LineSave, contentDescription = null) },
            onClick = {
                onDismiss()
                onSave()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(CoreR.string.share)) },
            enabled = hasResult,
            leadingIcon = { Icon(CoreIcons.Outlined.LineShare, contentDescription = null) },
            onClick = {
                onDismiss()
                onShare()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(CoreR.string.ui_cipher_stage_about)) },
            leadingIcon = { Icon(CoreIcons.Outlined.LineHelp, contentDescription = null) },
            onClick = {
                onDismiss()
                onAbout()
            },
        )
    }
}

@Composable
private fun CipherSidePanel(
    width: Dp,
    compactLayout: Boolean,
    isImmersive: Boolean,
    component: CipherComponent,
    resultNameState: TextFieldState,
    onExecute: () -> Unit,
    onSave: (String) -> Unit,
    onShare: (String) -> Unit,
    onOpenAllAlgorithms: () -> Unit,
    onAlgorithmSelected: () -> Unit,
    executeEnabled: Boolean,
    executeContent: @Composable () -> Unit,
) {
    GlassSurface(
        modifier = Modifier
            .fillMaxHeight()
            .width(width)
            .padding(start = 4.dp),
        shape = MaterialTheme.shapes.large,
        style = GlassStyle.Thin,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (compactLayout) Modifier else Modifier.navigationBarsPadding())
                .then(if (isImmersive) Modifier.statusBarsPadding() else Modifier),
            verticalArrangement = if (compactLayout) Arrangement.Center else Arrangement.Top,
        ) {
            if (compactLayout) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CipherPasswordField(
                        component = component,
                        onExecute = onExecute,
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                    GlassButton(
                        onClick = onExecute,
                        enabled = executeEnabled,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        executeContent()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CipherKeyControls(
                        component = component,
                        onExecute = onExecute,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    CipherAlgorithmControls(
                        component = component,
                        onOpenAll = onOpenAllAlgorithms,
                        onAlgorithmSelected = onAlgorithmSelected,
                    )
                    CipherResultControls(
                        component = component,
                        nameState = resultNameState,
                        onSave = onSave,
                        onShare = onShare,
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    GlassButton(
                        onClick = onExecute,
                        enabled = executeEnabled,
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        executeContent()
                    }
                }
            }
        }
    }
}
