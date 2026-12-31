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

package com.wanbaohe.imagesplitting.presentation

import com.wanbaohe.core.ui.widget.glass.GlassIconButton

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.toBitmap
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImagePreview
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePercent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.ImageUtils.safeAspectRatio
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.image.AutoFilePicker
import com.wanbaohe.core.ui.widget.image.ImageNotPickedWidget
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.image.UrisPreview
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.modifier.animateContentSizeNoClip
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.imagesplitting.domain.SplitParams
import com.wanbaohe.imagesplitting.domain.computeSplitStops
import com.wanbaohe.imagesplitting.presentation.components.SplitGridPanel
import com.wanbaohe.imagesplitting.presentation.components.SplitRatioPanel
import com.wanbaohe.imagesplitting.presentation.screenLogic.ImageSplitterComponent

private const val TAB_GRID = "grid"
private const val TAB_RATIO = "ratio"

@Composable
fun ImageSplitterContent(
    component: ImageSplitterComponent,
) {
    val showConfetti: () -> Unit = AppToastHost::showConfetti
    val immersiveModeState = rememberImmersiveModeState()

    val imagePicker = rememberImagePicker(onSuccess = component::updateUri)
    val pickImage = imagePicker::pickImage

    AutoFilePicker(
        onAutoPick = pickImage,
        isPickedAlready = component.initialUri != null,
    )

    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_GRID) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showTilesPreview by rememberSaveable { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val hasImage = component.uri != null
    val canExport = component.isUrisSynced && !component.isSaving
    val hasRatioOptions = component.params.rowsCount > 1 || component.params.columnsCount > 1

    LaunchedEffect(hasRatioOptions) {
        if (!hasRatioOptions && activeBottomTab == TAB_RATIO) {
            activeBottomTab = TAB_GRID
        }
    }

    val onBack: () -> Unit = {
        when {
            hasImage && activeBottomTab != null -> activeBottomTab = null
            hasImage && component.haveChanges -> showExitDialog = true
            else -> component.onGoBack()
        }
    }
    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val bottomTabs = buildList {
        add(
            GlassEditorTab(
                id = TAB_GRID,
                label = stringResource(CoreRes.string.image_splitting),
                icon = CoreIcons.Outlined.LineGridOn,
            )
        )
        if (hasRatioOptions) {
            add(
                GlassEditorTab(
                    id = TAB_RATIO,
                    label = stringResource(CoreRes.string.part_percents),
                    icon = CoreIcons.Outlined.LinePercent,
                )
            )
        }
    }

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(CoreRes.string.image_splitting),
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
                            onClick = {
                                showMoreMenu = false
                                component.shareBitmaps(showConfetti)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.edit)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.ImageEdit, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                component.cacheImages { editSheetData = it }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.reset)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineRestartAlt, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                component.resetParams()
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
            // 全画布主舞台：支持「实时切分网格叠加」与「切块网格预览」一键切换
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (activeBottomTab != null) {
                                activeBottomTab = null
                            } else {
                                immersiveModeState.toggle()
                            }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (showTilesPreview) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        UrisPreview(
                            uris = component.uris.ifEmpty { listOf(Uri.EMPTY, Uri.EMPTY) },
                            modifier = Modifier.animateContentSizeNoClip(),
                            isPortrait = true,
                            onRemoveUri = null,
                            onAddUris = null,
                            isAddUrisVisible = component.isImageLoading,
                            addUrisContent = { width ->
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EnhancedLoadingIndicator(modifier = Modifier.size(width / 2))
                                }
                            },
                        )
                    }
                } else {
                    SplitGridOverlayPreview(
                        uri = component.uri,
                        params = component.params,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }

                if (component.isImageLoading && !showTilesPreview) {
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
                    // 网格徽章（实时显示当前行列切分数量）
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .clip(ShapeDefaults.circle)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable { showTilesPreview = !showTilesPreview }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${component.params.rowsCount}×${component.params.columnsCount}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }

                    // 切分线视图 / 切块结果视图切换
                    EnhancedIconButton(
                        onClick = { showTilesPreview = !showTilesPreview },
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = if (showTilesPreview) {
                                CoreIcons.Outlined.LineGridOn
                            } else {
                                CoreIcons.Outlined.LineImagePreview
                            },
                            contentDescription = stringResource(CoreRes.string.image_preview),
                            tint = if (showTilesPreview) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    // 更换底图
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

            // 底部通栏 Glass 控制栏
            AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                GlassEditorBottomChrome(
                    tabs = bottomTabs,
                    activeTabId = activeBottomTab,
                    onTabClick = { tabId ->
                        activeBottomTab = if (activeBottomTab == tabId) null else tabId
                    },
                    maxPanelHeight = 240.dp,
                    trailingAction = {
                        PrimaryButton(
                            text = stringResource(CoreRes.string.save),
                            enable = canExport,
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
                            TAB_GRID -> SplitGridPanel(
                                value = component.params,
                                onValueChange = component::updateParams,
                            )
                            TAB_RATIO -> SplitRatioPanel(
                                value = component.params,
                                onValueChange = component::updateParams,
                            )
                        }
                    },
                )
            }
        }
    }

    val exportConfig = imageExportConfigOf(
        format = component.params.imageFormat,
        quality = component.params.quality,
    )

    ImageExportSheet(
        visible = showExportSheet,
        config = exportConfig,
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
            respectOverwriteLock = true,
        ),
        summary = ImageExportSummary(
            itemCount = component.uris.size.coerceAtLeast(
                component.params.rowsCount * component.params.columnsCount
            ),
        ),
        saveLocation = saveLocationUri?.let {
            Uri.parse(it).lastPathSegment?.substringAfterLast(':')
        },
        onChooseSaveLocation = { saveLocationLauncher.launch(null) },
        onConfigChange = component::updateExportConfig,
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveBitmaps(
                oneTimeSaveLocationUri = saveLocationUri,
                onComplete = component::parseSaveResults,
            )
        },
        onShare = {
            showExportSheet = false
            component.shareBitmaps(showConfetti)
        },
        saveEnabled = canExport,
        shareEnabled = canExport,
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )

    ExitWithoutSavingDialog(
        onExit = component.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )

    LoadingDialog(
        visible = component.isSaving,
        done = component.done,
        left = component.uris.size,
        onCancelLoading = component::cancelSaving,
    )
}

/**
 * 所见即所得实时切分网格叠加预览：直接在原图上绘制行列切分虚线，无需等待后台切图即可即时预览。
 */
@Composable
private fun SplitGridOverlayPreview(
    uri: Uri?,
    params: SplitParams,
    modifier: Modifier = Modifier,
) {
    var aspectRatio by remember(uri) { mutableFloatStateOf(1f) }
    val lineColor = MaterialTheme.colorScheme.primary
    val shadowColor = Color.Black.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .clip(MaterialTheme.shapes.medium),
    ) {
        Picture(
            model = uri,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
            onSuccess = {
                aspectRatio = it.result.image.toBitmap().safeAspectRatio
            },
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rowStops = computeSplitStops(params.rowsCount, params.rowPercentages)
            val colStops = computeSplitStops(params.columnsCount, params.columnPercentages)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)

            rowStops.forEach { fraction ->
                val y = size.height * fraction
                drawLine(
                    color = shadowColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 3.5.dp.toPx(),
                )
                drawLine(
                    color = lineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.8.dp.toPx(),
                    pathEffect = dashEffect,
                )
            }
            colStops.forEach { fraction ->
                val x = size.width * fraction
                drawLine(
                    color = shadowColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 3.5.dp.toPx(),
                )
                drawLine(
                    color = lineColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.8.dp.toPx(),
                    pathEffect = dashEffect,
                )
            }
        }
    }
}


