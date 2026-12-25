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

package com.wanbaohe.asciiart.presentation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.asciiart.presentation.audio.rememberAsciiStageSound
import com.wanbaohe.asciiart.presentation.components.ASCII_TAB_STYLE
import com.wanbaohe.asciiart.presentation.components.ASCII_TAB_TONE
import com.wanbaohe.asciiart.presentation.components.AsciiArtControls
import com.wanbaohe.asciiart.presentation.components.AsciiExportSheet
import com.wanbaohe.asciiart.presentation.components.AsciiStageCanvas
import com.wanbaohe.asciiart.presentation.screenLogic.AsciiArtComponent
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.ContextUtils.shareText
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import kotlinx.coroutines.delay

@Composable
fun AsciiArtContent(
    component: AsciiArtComponent,
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val hasImage = component.uri != Uri.EMPTY

    var soundEnabled by rememberSaveable { mutableStateOf(true) }
    val sound = rememberAsciiStageSound(soundEnabled)
    val toggleSound: () -> Unit = {
        val next = !soundEnabled
        sound.setEnabled(next)
        soundEnabled = next
        if (next) sound.playTick()
    }

    val imagePicker = rememberImagePicker(
        onSuccess = { uri: Uri ->
            component.setUri(uri)
            sound.playTick()
        }
    )
    val pickImage = imagePicker::pickImage

    AutoFilePicker(
        onAutoPick = pickImage,
        isPickedAlready = component.initialUri != null,
    )

    val immersiveModeState = rememberImmersiveModeState()
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(null) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showCopiedPill by remember { mutableStateOf(false) }

    LaunchedEffect(showCopiedPill) {
        if (showCopiedPill) {
            delay(1800L)
            showCopiedPill = false
        }
    }

    val copyAsciiText: () -> Unit = {
        component.convertToAsciiString { text ->
            Clipboard.copy(text)
            showCopiedPill = true
            sound.playSuccess()
        }
    }

    val bottomTabs = listOf(
        GlassEditorTab(
            id = ASCII_TAB_STYLE,
            label = stringResource(CoreRes.string.ui_ascii_stage_tab_style),
            icon = CoreIcons.Outlined.LineText,
        ),
        GlassEditorTab(
            id = ASCII_TAB_TONE,
            label = stringResource(CoreRes.string.ui_ascii_stage_tab_tone),
            icon = CoreIcons.Outlined.LineTune,
        ),
    )

    BaseScreen(
        modifier = Modifier.fillMaxSize(),
        title = stringResource(CoreRes.string.ascii_art),
        onGoBack = {
            if (hasImage && activeBottomTab != null) {
                keyboardController?.hide()
                activeBottomTab = null
            } else {
                component.onGoBack()
            }
        },
        showNavigationBarsPadding = false,
        consumeImeInsets = true,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            if (hasImage) {
                Box {
                    GlassIconButton(onClick = { showMoreMenu = true }) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineMore,
                            contentDescription = stringResource(CoreRes.string.edit)
                        )
                    }
                    EnhancedDropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.share)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineShare, contentDescription = null)
                            },
                            enabled = component.sampleGrid != null,
                            onClick = {
                                showMoreMenu = false
                                component.convertToAsciiString { text ->
                                    context.shareText(text)
                                    sound.playTick()
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.copy)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineCopy, contentDescription = null)
                            },
                            enabled = component.sampleGrid != null,
                            onClick = {
                                showMoreMenu = false
                                copyAsciiText()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.ui_ascii_stage_change_image)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineImage, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                pickImage()
                            },
                        )
                    }
                }
            }
        },
    ) {
        if (!hasImage) {
            AsciiEmptyStage(
                onPickImage = pickImage,
                isLoading = component.isImageLoading,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val wide = this@BoxWithConstraints.maxWidth >= 640.dp && this@BoxWithConstraints.maxWidth > this@BoxWithConstraints.maxHeight
                Column(modifier = Modifier.fillMaxSize()) {
                    if (wide) {
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AsciiStageCanvas(
                                component = component,
                                sound = sound,
                                soundEnabled = soundEnabled,
                                showHud = immersiveModeState.isUiVisible,
                                isImmersive = immersiveModeState.isImmersive,
                                onToggleSound = toggleSound,
                                onPickImage = pickImage,
                                onEmptyTap = {
                                    if (immersiveModeState.isImmersive) {
                                        immersiveModeState.exitImmersive()
                                    } else {
                                        immersiveModeState.enterImmersive()
                                    }
                                },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                            if (immersiveModeState.isUiVisible) {
                                AsciiWideSidebar(
                                    component = component,
                                    sound = sound,
                                    onCopy = copyAsciiText,
                                    onExport = { showExportSheet = true },
                                    onPickImage = pickImage,
                                    modifier = Modifier
                                        .width(if (this@BoxWithConstraints.maxWidth >= 960.dp) 340.dp else 300.dp)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    } else {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AsciiStageCanvas(
                                component = component,
                                sound = sound,
                                soundEnabled = soundEnabled,
                                showHud = immersiveModeState.isUiVisible,
                                isImmersive = immersiveModeState.isImmersive,
                                onToggleSound = toggleSound,
                                onPickImage = pickImage,
                                onEmptyTap = {
                                    if (immersiveModeState.isImmersive) {
                                        immersiveModeState.exitImmersive()
                                    } else if (activeBottomTab != null) {
                                        activeBottomTab = null
                                    } else {
                                        immersiveModeState.enterImmersive()
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            androidx.compose.animation.AnimatedVisibility(
                                visible = showCopiedPill && immersiveModeState.isUiVisible,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 62.dp)
                            ) {
                                GlassSurface(style = GlassStyle.Regular, shape = CircleShape, borderWidth = 0.dp) {
                                    Text(
                                        text = stringResource(CoreRes.string.ui_ascii_stage_copy_done),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                        AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                            GlassEditorBottomChrome(
                                tabs = bottomTabs,
                                activeTabId = activeBottomTab,
                                onTabClick = { tabId ->
                                    activeBottomTab = if (activeBottomTab == tabId) null else tabId
                                },
                                maxPanelHeight = 272.dp,
                                navigationBarsPadding = true,
                                trailingAction = {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        GlassIconButton(
                                            onClick = copyAsciiText,
                                            style = GlassStyle.Thin,
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(
                                                imageVector = CoreIcons.Outlined.LineCopy,
                                                contentDescription = stringResource(CoreRes.string.copy),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        GlassButton(
                                            onClick = { showExportSheet = true },
                                            enabled = component.sampleGrid != null && !component.isSaving
                                        ) {
                                            Icon(
                                                imageVector = CoreIcons.Outlined.LineSave,
                                                contentDescription = null,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = stringResource(CoreRes.string.ui_ascii_stage_export_png),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                },
                                panelContent = { tabId ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 268.dp)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        AsciiArtControls(
                                            component = component,
                                            sound = sound,
                                            tab = tabId
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    AsciiExportSheet(
        visible = showExportSheet,
        component = component,
        sound = sound,
        onDismiss = { showExportSheet = false }
    )
}

@Composable
private fun AsciiWideSidebar(
    component: AsciiArtComponent,
    sound: com.wanbaohe.asciiart.presentation.audio.AsciiStageSound,
    onCopy: () -> Unit,
    onExport: () -> Unit,
    onPickImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.navigationBarsPadding()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            AsciiArtControls(component = component, sound = sound, tab = null)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(onClick = onCopy, style = GlassStyle.Thin, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineCopy,
                    contentDescription = stringResource(CoreRes.string.copy),
                    modifier = Modifier.size(19.dp)
                )
            }
            GlassButton(
                onClick = onExport,
                enabled = component.sampleGrid != null && !component.isSaving,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineSave,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(CoreRes.string.ui_ascii_stage_export_png),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge
                )
            }
            GlassIconButton(onClick = onPickImage, style = GlassStyle.Thin, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineImage,
                    contentDescription = stringResource(CoreRes.string.ui_ascii_stage_change_image),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun AsciiEmptyStage(
    onPickImage: () -> Unit,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val motifLines = remember {
        val chars = " .:-=+*#%@"
        (0 until 7).map { r ->
            buildString {
                for (c in 0 until 24) {
                    val dx = (c - 11.5f) / 11.5f
                    val dy = (r - 3f) / 3.4f
                    val wave = 1f - (dx * dx + dy * dy * 1.4f).coerceIn(0f, 1f)
                    val idx = (wave * (chars.length - 1)).toInt().coerceIn(0, chars.length - 1)
                    append(chars[idx])
                }
            }
        }
    }
    Box(
        modifier = modifier.padding(horizontal = 28.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            GlassCard(
                style = GlassStyle.Thin,
                shape = MaterialTheme.shapes.extraLarge,
                borderWidth = 0.5.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    motifLines.forEachIndexed { index, line ->
                        val color = when (index % 3) {
                            0 -> MaterialTheme.colorScheme.primary
                            1 -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.tertiary
                        }
                        Text(
                            text = line,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                            color = color,
                            maxLines = 1
                        )
                    }
                }
            }
            Text(
                text = stringResource(CoreRes.string.ui_ascii_stage_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(CoreRes.string.ui_ascii_stage_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(300.dp)
            )
            GlassButton(
                onClick = onPickImage,
                enabled = !isLoading,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Icon(
                    imageVector = CoreIcons.Outlined.LineImage,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(CoreRes.string.pick_image))
            }
            if (isLoading) {
                EnhancedLoadingIndicator(modifier = Modifier.size(36.dp))
            }
        }
    }
}
