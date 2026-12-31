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

package com.wanbaohe.meshgradients.presentation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ZoomableImagePreview
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.common.ui.rememberSafeImageBitmap
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlbum
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCasino
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.ImageUtils.rememberHumanFileSize
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.meshgradients.presentation.screenLogic.MeshGradientsComponent
import kotlin.random.Random

private const val TAB_GALLERY = "gallery"

@Composable
fun MeshGradientsContent(
    component: MeshGradientsComponent,
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti
    val immersiveModeState = rememberImmersiveModeState()
    val safeImageBitmap = rememberSafeImageBitmap(component.previewBitmap)

    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_GALLERY) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val saveLocation = rememberExportSaveLocationState()

    val uris = component.meshGradientUris
    val hasData = uris.isNotEmpty()
    val isExportEnabled = hasData && component.selectedUri != null && !component.isSaving

    val onBack: () -> Unit = {
        if (hasData && activeBottomTab != null) {
            activeBottomTab = null
        } else {
            component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_GALLERY,
            label = stringResource(CoreRes.string.collection_mesh_gradients),
            icon = CoreIcons.Outlined.LineAlbum,
        ),
    )

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(CoreRes.string.collection_mesh_gradients),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = immersiveModeState,
        actions = {
            if (hasData) {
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
                            enabled = isExportEnabled,
                            onClick = {
                                showMoreMenu = false
                                component.shareSelected(showConfetti)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.copy)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineCopy, contentDescription = null)
                            },
                            enabled = isExportEnabled,
                            onClick = {
                                showMoreMenu = false
                                component.cacheSelected(Clipboard::copy)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.edit)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.ImageEdit, contentDescription = null)
                            },
                            enabled = isExportEnabled,
                            onClick = {
                                showMoreMenu = false
                                component.cacheSelected { editSheetData = listOf(it) }
                            },
                        )
                    }
                }
            }
        },
    ) {
        if (!hasData) {
            val progress = component.meshGradientDownloadProgress
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val currentPercent = progress?.currentPercent ?: 0f
                if (currentPercent > 0f) {
                    EnhancedLoadingIndicator(
                        progress = currentPercent / 100f,
                        loaderSize = 72.dp,
                    ) {
                        Column(
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                        ) {
                            Text(
                                text = progress?.run { "$itemsDownloaded/$itemsCount" } ?: "",
                                maxLines = 1,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                fontSize = 12.sp,
                                lineHeight = 12.sp,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = rememberHumanFileSize(progress?.currentTotalSize ?: 0),
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                                fontSize = 10.sp,
                                lineHeight = 10.sp,
                            )
                        }
                    }
                } else {
                    EnhancedLoadingIndicator()
                }
            }
        } else {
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clip(ShapeDefaults.circle)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .clickable { activeBottomTab = TAB_GALLERY }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${component.selectedIndex + 1}/${uris.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }

                        EnhancedIconButton(
                            onClick = {
                                if (uris.size > 1) {
                                    var next = Random.nextInt(uris.size)
                                    if (next == component.selectedIndex) {
                                        next = (next + 1) % uris.size
                                    }
                                    component.selectIndex(next)
                                }
                            },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = CoreIcons.Outlined.LineCasino,
                                contentDescription = stringResource(CoreRes.string.seed),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        if (component.selectedUri != null) {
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
                        }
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
                    maxPanelHeight = 250.dp,
                    trailingAction = {
                        PrimaryButton(
                            text = stringResource(CoreRes.string.save),
                            enable = isExportEnabled,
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
                    panelContent = {
                        val tabLabel = stringResource(CoreRes.string.collection_mesh_gradients)
                        EditorPagedPanel(
                            tabs = remember(tabLabel) {
                                listOf(EditorPanelTab(id = TAB_GALLERY, label = tabLabel))
                            },
                            userScrollEnabled = false,
                        ) {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 64.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                itemsIndexed(
                                    items = uris,
                                    key = { index, uri -> "${index}_$uri" },
                                ) { index, uri ->
                                    val selected = index == component.selectedIndex
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .clip(ShapeDefaults.small)
                                            .then(
                                                if (selected) {
                                                    Modifier.border(
                                                        width = 2.dp,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        shape = ShapeDefaults.small,
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable { component.selectIndex(index) },
                                    )
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    ImageExportSheet(
        visible = showExportSheet,
        config = imageExportConfigOf(
            format = component.imageFormat,
            quality = component.quality,
        ),
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
        ),
        summary = ImageExportSummary(
            itemCount = 1,
        ),
        estimateBitmap = component.previewBitmap,
        saveLocation = saveLocation.displayName,
        onChooseSaveLocation = saveLocation.choose,
        onConfigChange = { updated ->
            if (updated.format != component.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val nextQuality = updated.toQuality()
            if (nextQuality != component.quality) {
                component.setQuality(nextQuality)
            }
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveSelected(
                oneTimeSaveLocationUri = saveLocation.uri,
                onComplete = component::parseSaveResult,
            )
        },
        onShare = {
            showExportSheet = false
            component.shareSelected(showConfetti)
        },
        saveEnabled = isExportEnabled,
        shareEnabled = isExportEnabled,
    )

    ZoomModalSheet(
        data = component.selectedUri,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false },
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )

    LoadingDialog(
        visible = component.isSaving,
        onCancelLoading = component::cancelSaving,
    )
}
