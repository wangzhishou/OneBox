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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.toBitmap
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.data.utils.safeAspectRatio
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.asciiart.presentation.components.AsciiArtControls
import com.wanbaohe.asciiart.presentation.screenLogic.AsciiArtComponent
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.ContextUtils.shareText
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.ImageNotPickedWidget
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.flatGlassContainer
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors

private const val TAB_PARAMS = "params"

@Composable
fun AsciiArtContent(
    component: AsciiArtComponent,
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    AutoContentBasedColors(component.uri)

    val imagePicker = rememberImagePicker(onSuccess = component::setUri)
    val pickImage = imagePicker::pickImage

    AutoFilePicker(
        onAutoPick = pickImage,
        isPickedAlready = component.initialUri != null,
    )

    val immersiveModeState = rememberImmersiveModeState()
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_PARAMS) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }

    val hasImage = component.uri != Uri.EMPTY
    val transformations by remember(
        component.uri,
        component.gradient,
        component.fontSize,
        component.isInvertImage,
    ) {
        derivedStateOf {
            component.getAsciiTransformations()
        }
    }

    val collapsePanel: () -> Unit = {
        keyboardController?.hide()
        activeBottomTab = null
    }

    val onBack: () -> Unit = {
        if (hasImage && activeBottomTab != null) {
            collapsePanel()
        } else {
            component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_PARAMS,
            label = stringResource(CoreRes.string.params),
            icon = CoreIcons.Outlined.LineTune,
        ),
    )

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(CoreRes.string.ascii_art),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            if (hasImage) {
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
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.share)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineShare, contentDescription = null)
                            },
                            enabled = !component.isImageLoading,
                            onClick = {
                                showMoreMenu = false
                                component.convertToAsciiString { context.shareText(it) }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.copy)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineCopy, contentDescription = null)
                            },
                            enabled = !component.isImageLoading,
                            onClick = {
                                showMoreMenu = false
                                component.convertToAsciiString(Clipboard::copy)
                            },
                        )
                    }
                }
            }
        },
    ) {
        if (!hasImage) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (!component.isImageLoading) {
                    ImageNotPickedWidget(onPickImage = pickImage)
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (activeBottomTab != null) {
                                collapsePanel()
                            } else {
                                immersiveModeState.toggle()
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                var aspectRatio by remember(component.uri) {
                    mutableFloatStateOf(1f)
                }
                val maxW = (maxWidth - 32.dp).coerceAtLeast(1.dp)
                val maxH = (maxHeight - 80.dp).coerceAtLeast(1.dp)
                val fittedModifier = if (maxW / maxH > aspectRatio) {
                    Modifier
                        .size(width = maxH * aspectRatio, height = maxH)
                } else {
                    Modifier
                        .size(width = maxW, height = maxW / aspectRatio)
                }

                Picture(
                    model = component.uri,
                    modifier = fittedModifier
                        .flatGlassContainer(MaterialTheme.shapes.medium)
                        .aspectRatio(aspectRatio),
                    onSuccess = {
                        aspectRatio = it.result.image.toBitmap().safeAspectRatio
                    },
                    isLoadingFromDifferentPlace = component.isImageLoading,
                    shape = MaterialTheme.shapes.medium,
                    contentScale = ContentScale.FillBounds,
                    transformations = transformations,
                )

                if (component.isImageLoading) {
                    EnhancedLoadingIndicator()
                }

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
                            onClick = pickImage,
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

            AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                GlassEditorBottomChrome(
                    tabs = bottomTabs,
                    activeTabId = activeBottomTab,
                    onTabClick = { tabId ->
                        if (activeBottomTab == tabId) {
                            collapsePanel()
                        } else {
                            activeBottomTab = tabId
                        }
                    },
                    maxPanelHeight = 260.dp,
                    trailingAction = {
                        PrimaryButton(
                            text = stringResource(CoreRes.string.copy),
                            enable = hasImage && !component.isImageLoading,
                            onClick = { component.convertToAsciiString(Clipboard::copy) },
                            icon = {
                                Icon(
                                    imageVector = CoreIcons.Outlined.LineCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.width(16.dp),
                                )
                            },
                        )
                    },
                    panelContent = {
                        val tabLabel = stringResource(CoreRes.string.params)
                        EditorPagedPanel(
                            tabs = remember(tabLabel) {
                                listOf(EditorPanelTab(id = TAB_PARAMS, label = tabLabel))
                            },
                            userScrollEnabled = false,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                AsciiArtControls(component = component)
                            }
                        }
                    },
                )
            }
        }
    }

    ZoomModalSheet(
        data = component.uri,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false },
        transformations = transformations,
    )
}
