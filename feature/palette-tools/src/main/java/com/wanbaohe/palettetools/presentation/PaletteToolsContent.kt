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

package com.wanbaohe.palettetools.presentation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ZoomableImagePreview
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.common.ui.rememberSafeImageBitmap
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.Eyedropper
import com.t8rin.imagetoolbox.core.resources.icons.PaletteSwatch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.t8rin.imagetoolbox.feature.pick_color.presentation.components.PickColorFromImageSheet
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.rememberFileCreator
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.preferences.PreferenceItemsGrid
import com.wanbaohe.core.ui.widget.preferences.TypeSelectionCard
import com.wanbaohe.core.ui.widget.saver.ColorSaver
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import com.wanbaohe.palettetools.presentation.components.PaletteToolsScreenControls
import com.wanbaohe.palettetools.presentation.components.PaletteType
import com.wanbaohe.palettetools.presentation.screenLogic.PaletteToolsComponent

private const val TAB_PALETTE = "palette"

@Composable
fun PaletteToolsContent(
    component: PaletteToolsComponent,
) {
    val paletteType = component.paletteType

    var showPreferencePicker by rememberSaveable(component.initialUri) {
        mutableStateOf(
            component.initialUri != null && paletteType == PaletteType.Default ||
                paletteType == PaletteType.MaterialYou
        )
    }

    AutoContentBasedColors(
        model = component.bitmap,
        allowChangeColor = paletteType == PaletteType.Default,
    )

    val imagePicker = rememberImagePicker { uri: Uri ->
        showPreferencePicker = true
        component.setUri(uri)
    }

    AutoFilePicker(
        onAutoPick = imagePicker::pickImage,
        isPickedAlready = component.initialUri != null,
    )

    val paletteImageLauncher = rememberImagePicker { uri: Uri ->
        component.setPaletteType(PaletteType.Default)
        component.setUri(uri)
    }

    val materialYouImageLauncher = rememberImagePicker { uri: Uri ->
        component.setPaletteType(PaletteType.MaterialYou)
        component.setUri(uri)
    }

    val paletteFormatPicker = rememberFilePicker { uri: Uri ->
        component.setPaletteType(PaletteType.Edit)
        component.setUri(uri)
    }

    val pickSource: () -> Unit = when (paletteType) {
        PaletteType.MaterialYou -> materialYouImageLauncher::pickImage
        PaletteType.Default -> paletteImageLauncher::pickImage
        PaletteType.Edit -> paletteFormatPicker::pickFile
        null -> imagePicker::pickImage
    }

    val paletteSaver = rememberFileCreator { uri ->
        component.savePaletteTo(
            uri = uri,
            onResult = component::parseFileSaveResult,
        )
    }

    val immersiveModeState = rememberImmersiveModeState()
    val safeImageBitmap = rememberSafeImageBitmap(component.bitmap)
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_PALETTE) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var showColorPickerSheet by rememberSaveable { mutableStateOf(false) }

    val hasScreenData = paletteType != null && (paletteType == PaletteType.Edit || component.bitmap != null)

    val onBack: () -> Unit = {
        when {
            paletteType == PaletteType.Default && activeBottomTab != null -> activeBottomTab = null
            paletteType != null -> component.setUri(null)
            else -> component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val screenTitle = when (paletteType) {
        PaletteType.MaterialYou -> stringResource(CoreRes.string.material_you)
        PaletteType.Default -> stringResource(CoreRes.string.generate_palette)
        PaletteType.Edit -> {
            val base = stringResource(CoreRes.string.edit_palette)
            val end = component.palette.colors.size.takeIf { it > 0 }?.let {
                ": " + pluralStringResource(CoreRes.plurals.color_count, it, it)
            }.orEmpty()
            base + end
        }
        null -> stringResource(CoreRes.string.palette_tools)
    }

    val preferences: @Composable () -> Unit = {
        PreferenceItemsGrid(
            spacing = 16.dp,
            items = listOf(
                @Composable {
                    TypeSelectionCard(
                        title = stringResource(CoreRes.string.generate_palette),
                        subtitle = stringResource(CoreRes.string.palette_sub),
                        icon = CoreIcons.Outlined.PaletteSwatch,
                        index = 0,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (component.bitmap == null) {
                                paletteImageLauncher.pickImage()
                            } else {
                                component.setPaletteType(PaletteType.Default)
                            }
                            showPreferencePicker = false
                        },
                    )
                },
                @Composable {
                    TypeSelectionCard(
                        title = stringResource(CoreRes.string.material_you),
                        subtitle = stringResource(CoreRes.string.material_you_sub),
                        icon = CoreIcons.Outlined.LineTheme,
                        index = 1,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (component.bitmap == null) {
                                materialYouImageLauncher.pickImage()
                            } else {
                                component.setPaletteType(PaletteType.MaterialYou)
                            }
                            showPreferencePicker = false
                        },
                    )
                },
                @Composable {
                    TypeSelectionCard(
                        title = stringResource(CoreRes.string.edit_palette),
                        subtitle = stringResource(CoreRes.string.edit_palette_sub),
                        icon = CoreIcons.Outlined.LineFile,
                        index = 2,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            component.setPaletteType(PaletteType.Edit)
                            showPreferencePicker = false
                        },
                    )
                },
            ),
        )
    }

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = screenTitle,
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            if (hasScreenData) {
                Box {
                    GlassIconButton(onClick = { showMoreMenu = true }) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineMore,
                            contentDescription = stringResource(CoreRes.string.edit),
                        )
                    }
                    EnhancedDropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        if (component.bitmap != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(CoreRes.string.pipette)) },
                                leadingIcon = {
                                    Icon(CoreIcons.Outlined.Eyedropper, contentDescription = null)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showColorPickerSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(CoreRes.string.zoom)) },
                                leadingIcon = {
                                    Icon(CoreIcons.Outlined.LineZoomIn, contentDescription = null)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showZoomSheet = true
                                },
                            )
                        }
                        if (paletteType == PaletteType.Edit) {
                            DropdownMenuItem(
                                text = { Text(stringResource(CoreRes.string.share)) },
                                leadingIcon = {
                                    Icon(CoreIcons.Outlined.LineShare, contentDescription = null)
                                },
                                enabled = component.palette.isNotEmpty(),
                                onClick = {
                                    showMoreMenu = false
                                    component.sharePalette(onComplete = AppToastHost::showConfetti)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (paletteType == PaletteType.Edit) CoreRes.string.pick_file
                                        else CoreRes.string.pick_image_alt
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.AddPhotoAlt, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                pickSource()
                            },
                        )
                    }
                }
            }
        },
    ) {
        if (!hasScreenData) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                preferences()
            }
        } else if (paletteType == PaletteType.Default) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                ZoomableImagePreview(
                    imageBitmap = safeImageBitmap,
                    isLoading = component.isImageLoading,
                    isImmersive = immersiveModeState.isImmersive,
                    contentPadding = PaddingValues(0.dp),
                    onTap = {
                        if (activeBottomTab != null) {
                            activeBottomTab = null
                        } else {
                            immersiveModeState.toggle()
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                if (immersiveModeState.isUiVisible) {
                    CollapsibleFloatingBar(
                        expanded = floatingBarExpanded,
                        onExpandedChange = { floatingBarExpanded = it },
                        expandContentDescription = stringResource(CoreRes.string.edit),
                        collapseContentDescription = stringResource(CoreRes.string.close),
                        collapsedIcon = CoreIcons.Outlined.LineTune,
                        collapseIcon = CoreIcons.Outlined.LineKeyboardArrowUp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp),
                    ) {
                        EnhancedIconButton(
                            onClick = { showColorPickerSheet = true },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.Eyedropper,
                                contentDescription = stringResource(CoreRes.string.pipette),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        EnhancedIconButton(
                            onClick = { showZoomSheet = true },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineZoomIn,
                                contentDescription = stringResource(CoreRes.string.zoom),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        EnhancedIconButton(
                            onClick = pickSource,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.AddPhotoAlt,
                                contentDescription = stringResource(CoreRes.string.pick_image_alt),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            val bottomTabs = listOf(
                GlassEditorTab(
                    id = TAB_PALETTE,
                    label = stringResource(CoreRes.string.palette),
                    icon = CoreIcons.Outlined.PaletteSwatch,
                ),
            )
            AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                GlassEditorBottomChrome(
                    tabs = bottomTabs,
                    activeTabId = activeBottomTab,
                    onTabClick = { tabId ->
                        activeBottomTab = if (activeBottomTab == tabId) null else tabId
                    },
                    maxPanelHeight = 280.dp,
                    trailingAction = {
                        PrimaryButton(
                            text = stringResource(CoreRes.string.pick_image_alt),
                            onClick = pickSource,
                            icon = {
                                Icon(
                                    imageVector = CoreIcons.Outlined.AddPhotoAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.width(16.dp),
                                )
                            },
                        )
                    },
                    panelContent = {
                        val label = stringResource(CoreRes.string.palette)
                        EditorPagedPanel(
                            tabs = remember(label) {
                                listOf(EditorPanelTab(id = TAB_PALETTE, label = label))
                            },
                            userScrollEnabled = false,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                PaletteToolsScreenControls(component = component)
                            }
                        }
                    },
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                PaletteToolsScreenControls(component = component)
            }

            GlassEditorBottomChrome(
                tabs = emptyList(),
                activeTabId = null,
                onTabClick = {},
                trailingAction = {
                    if (paletteType == PaletteType.Edit && component.palette.isNotEmpty()) {
                        PrimaryButton(
                            text = stringResource(CoreRes.string.save),
                            enable = !component.isSaving,
                            onClick = { paletteSaver.make(component.createPaletteFilename()) },
                            icon = {
                                Icon(
                                    imageVector = CoreIcons.Outlined.LineSave,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.width(16.dp),
                                )
                            },
                        )
                    } else {
                        PrimaryButton(
                            text = stringResource(
                                if (paletteType == PaletteType.Edit) CoreRes.string.pick_file
                                else CoreRes.string.pick_image_alt
                            ),
                            onClick = pickSource,
                            icon = {
                                Icon(
                                    imageVector = CoreIcons.Outlined.AddPhotoAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.width(16.dp),
                                )
                            },
                        )
                    }
                },
                panelContent = {},
            )
        }
    }

    ZoomModalSheet(
        data = component.bitmap,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false },
    )

    var colorPickerValue by rememberSaveable(stateSaver = ColorSaver) {
        mutableStateOf(Color.Black)
    }
    PickColorFromImageSheet(
        visible = showColorPickerSheet,
        onDismiss = { showColorPickerSheet = false },
        bitmap = component.bitmap,
        onColorChange = { colorPickerValue = it },
        color = colorPickerValue,
    )

    EnhancedModalBottomSheet(
        visible = showPreferencePicker,
        onDismiss = { showPreferencePicker = it },
        confirmButton = {
            EnhancedButton(onClick = { showPreferencePicker = false }) {
                Text(stringResource(CoreRes.string.close))
            }
        },
        title = stringResource(id = CoreRes.string.palette),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            preferences()
        }
    }

    LoadingDialog(
        visible = component.isImageLoading || component.isSaving,
        canCancel = false,
    )
}
