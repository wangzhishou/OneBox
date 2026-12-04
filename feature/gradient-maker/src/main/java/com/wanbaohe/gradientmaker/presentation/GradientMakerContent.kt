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

package com.wanbaohe.gradientmaker.presentation

import com.wanbaohe.core.ui.widget.glass.GlassIconButton

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAspectRatio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCasino
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGradientMaker
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMeshGradients
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePaletteTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.isPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.buttons.ShowOriginalButton
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.sheets.PickImageFromUrisSheet
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.gradientmaker.R
import com.wanbaohe.gradientmaker.presentation.components.GradientCanvasPanel
import com.wanbaohe.gradientmaker.presentation.components.GradientCanvasStage
import com.wanbaohe.gradientmaker.presentation.components.GradientColorsPanel
import com.wanbaohe.gradientmaker.presentation.components.GradientCompareSheet
import com.wanbaohe.gradientmaker.presentation.components.GradientExportSheet
import com.wanbaohe.gradientmaker.presentation.components.GradientMakerAppColorSchemeHandler
import com.wanbaohe.gradientmaker.presentation.components.GradientStylePanel
import com.wanbaohe.gradientmaker.presentation.screenLogic.GradientMakerComponent

private const val TAB_STYLE = "style"
private const val TAB_COLORS = "colors"
private const val TAB_CANVAS = "canvas"

@Composable
fun GradientMakerContent(
    component: GradientMakerComponent,
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    GradientMakerAppColorSchemeHandler(component)

    val immersiveModeState = rememberImmersiveModeState()
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_STYLE) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showCompareSheet by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var showPickImageFromUrisSheet by rememberSaveable { mutableStateOf(false) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val replaceImagePicker = rememberImagePicker(picker = Picker.Multiple) { uris: List<Uri> ->
        component.setUris(uris)
    }
    val addImagePicker = rememberImagePicker(picker = Picker.Multiple) { uris: List<Uri> ->
        component.addUris(uris)
    }

    val handleBack: () -> Unit = {
        when {
            activeBottomTab != null -> activeBottomTab = null
            component.haveChanges -> showExitDialog = true
            else -> component.onGoBack()
        }
    }
    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_STYLE,
            label = stringResource(R.string.gm_tab_style),
            icon = CoreIcons.Outlined.LineTune,
        ),
        GlassEditorTab(
            id = TAB_COLORS,
            label = stringResource(R.string.gm_tab_colors),
            icon = CoreIcons.Outlined.LinePaletteTools,
        ),
        GlassEditorTab(
            id = TAB_CANVAS,
            label = stringResource(R.string.gm_tab_canvas),
            icon = CoreIcons.Outlined.LineAspectRatio,
        ),
    )

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(
            if (component.isMeshMode) CoreRes.string.mesh_gradients
            else CoreRes.string.gradient_maker
        ),
        onGoBack = handleBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            Box {
                GlassIconButton(onClick = { showMoreMenu = true }) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.gm_more_options),
                    )
                }
                EnhancedDropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.gm_online_collection)) },
                        leadingIcon = {
                            Icon(CoreIcons.Outlined.LineMeshGradients, contentDescription = null)
                        },
                        onClick = {
                            showMoreMenu = false
                            component.onNavigate(Screen.MeshGradients)
                        },
                    )
                    if (component.hasOverlayImage) {
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.compare)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineCompare, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                showCompareSheet = true
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(CoreRes.string.reset)) },
                        leadingIcon = {
                            Icon(CoreIcons.Outlined.LineRestartAlt, contentDescription = null)
                        },
                        onClick = {
                            showMoreMenu = false
                            component.resetState()
                        },
                    )
                }
            }
        },
    ) {
        // 全画布主舞台 + 顶部可折叠悬浮工具条
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            GradientCanvasStage(
                isMeshMode = component.isMeshMode,
                showMeshHandles = component.showMeshHandles,
                selectedMeshNode = component.selectedMeshNode,
                brush = component.brush,
                meshGradientState = component.meshGradientState,
                gradientAlpha = component.gradientAlpha,
                showOriginal = component.showOriginal,
                hasOverlayImage = component.hasOverlayImage,
                canSwipeImages = component.uris.size > 1,
                gradientSize = component.gradientSize,
                imageAspectRatio = component.imageAspectRatio,
                selectedUri = component.selectedUri,
                onPreviewSizeChanged = component::setPreviewSize,
                onMeshNodeSelected = { row, col ->
                    component.selectMeshNode(row, col)
                },
                onMeshNodeMoved = component::updateMeshNodePosition,
                onSwipeLeft = component::selectRightUri,
                onSwipeRight = component::selectLeftUri,
                onCanvasEmptyTap = {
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
                    expandContentDescription = stringResource(R.string.gm_expand_toolbar),
                    collapseContentDescription = stringResource(R.string.gm_collapse_toolbar),
                    collapsedIcon = CoreIcons.Outlined.LineTune,
                    collapseIcon = CoreIcons.Outlined.LineKeyboardArrowUp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp),
                ) {
                // 模式快切（标准 / 网格）
                EnhancedIconButton(
                    onClick = { component.setMeshMode(!component.isMeshMode) },
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = if (component.isMeshMode) {
                            CoreIcons.Outlined.LineGradientMaker
                        } else {
                            CoreIcons.Outlined.LineMeshGradients
                        },
                        contentDescription = stringResource(
                            if (component.isMeshMode) R.string.gm_switch_to_standard else R.string.gm_switch_to_mesh
                        ),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }

                // 一键随机配色
                EnhancedIconButton(
                    onClick = component::randomizePalette,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        imageVector = CoreIcons.Outlined.LineCasino,
                        contentDescription = stringResource(R.string.gm_randomize),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }

                // 网格模式专属：隐藏/显示控制点
                if (component.isMeshMode) {
                    EnhancedIconButton(
                        onClick = component::toggleMeshHandles,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = if (component.showMeshHandles) {
                                CoreIcons.Outlined.LineVisibility
                            } else {
                                CoreIcons.Outlined.LineVisibilityOff
                            },
                            contentDescription = stringResource(
                                if (component.showMeshHandles) R.string.gm_hide_handles else R.string.gm_show_handles
                            ),
                            tint = if (component.showMeshHandles) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // 叠图专属：按住看原图、前后对比、多图计数、更换底图
                if (component.hasOverlayImage) {
                    ShowOriginalButton(
                        onStateChange = component::setShowOriginal,
                    )
                    EnhancedIconButton(
                        onClick = { showCompareSheet = true },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineCompare,
                            contentDescription = stringResource(CoreRes.string.compare),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (component.uris.size > 1) {
                        val currentIdx = (component.uris.indexOf(component.selectedUri) + 1)
                            .coerceIn(1, component.uris.size)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .clip(ShapeDefaults.circle)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .clickable { showPickImageFromUrisSheet = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "$currentIdx/${component.uris.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                    EnhancedIconButton(
                        onClick = replaceImagePicker::pickImage,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.AddPhotoAlt,
                            contentDescription = stringResource(R.string.gm_replace_image),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                }
            }
        }

        // 底部非模态 Glass 控制栏（自适应高度 + maxPanelHeight 上限 + Tab 切换平滑伸缩）
        AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
            GlassEditorBottomChrome(
                tabs = bottomTabs,
                activeTabId = activeBottomTab,
                panelVisible = activeBottomTab != null && !component.showOriginal,
                onTabClick = { tabId ->
                    activeBottomTab = if (activeBottomTab == tabId) null else tabId
                },
                maxPanelHeight = 240.dp,
                trailingAction = {
                    PrimaryButton(
                        text = stringResource(R.string.gm_export_action),
                        enable = !component.isSaving && (component.isMeshMode || component.brush != null),
                        onClick = { showExportSheet = true },
                        icon = {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineSave,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.width(16.dp),
                            )
                        },
                    )
                },
                panelContent = { tabId ->
                    when (tabId) {
                        TAB_STYLE -> GradientStylePanel(component = component)
                        TAB_COLORS -> GradientColorsPanel(component = component)
                        TAB_CANVAS -> GradientCanvasPanel(
                            component = component,
                            onPickImages = replaceImagePicker::pickImage,
                            onAddImages = addImagePicker::pickImage,
                            onOpenImageManager = { showPickImageFromUrisSheet = true },
                        )
                    }
                },
            )
        }
    }

    GradientExportSheet(
        visible = showExportSheet,
        component = component,
        onDismiss = { showExportSheet = false },
        onSave = { oneTimeLocation ->
            component.saveBitmaps(
                oneTimeSaveLocationUri = oneTimeLocation,
                onStandaloneGradientSaveResult = component::parseSaveResult,
                onResult = component::parseSaveResults,
            )
        },
        onShare = { component.shareBitmaps(showConfetti) },
        onCopy = { component.cacheCurrentImage(Clipboard::copy) },
        onContinueEdit = {
            component.cacheImages { cached ->
                editSheetData = cached
            }
        },
    )

    GradientCompareSheet(
        visible = showCompareSheet,
        component = component,
        onDismiss = { showCompareSheet = false },
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )

    val transformations by remember(
        component.brush,
        component.isMeshMode,
        component.meshPoints,
        component.meshResolutionX,
        component.meshResolutionY,
        component.gradientAlpha,
    ) {
        derivedStateOf {
            listOf(component.getGradientTransformation())
        }
    }
    val isPortrait by isPortraitOrientationAsState()

    PickImageFromUrisSheet(
        transformations = transformations,
        visible = showPickImageFromUrisSheet,
        onDismiss = { showPickImageFromUrisSheet = false },
        uris = component.uris,
        selectedUri = component.selectedUri,
        onUriPicked = component::updateSelectedUri,
        onUriRemoved = component::updateUrisSilently,
        columns = if (isPortrait) 2 else 4,
    )

    LoadingDialog(
        visible = component.isSaving || component.isImageLoading,
        done = component.done,
        left = component.left,
        onCancelLoading = component::cancelSaving,
        canCancel = component.isSaving,
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )
}
