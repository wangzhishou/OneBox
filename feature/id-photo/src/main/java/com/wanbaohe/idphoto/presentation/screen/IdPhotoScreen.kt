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

package com.wanbaohe.idphoto.presentation.screen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.aiImageProcessPointsCost
import com.shifenmiao.common.R as CommonR
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.AddImagePickingDialogWithPicker
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ImagePickerList
import com.shifenmiao.common.ui.rememberAddImagePickerState
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.common.ui.rememberSafeImageBitmap
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.AddPhotoAlt
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAspectRatio
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFace5
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFormatColorFill
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.utils.getString
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.content_pickers.ImagePickerMode
import com.wanbaohe.core.ui.utils.content_pickers.Picker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.rememberClipboardImageReader
import com.wanbaohe.core.ui.widget.dialogs.ExitWithoutSavingDialog
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.idphoto.R
import com.wanbaohe.idphoto.domain.BEAUTY_PARAM_CATALOG
import com.wanbaohe.idphoto.domain.IdPhotoSize
import com.wanbaohe.idphoto.presentation.components.BackgroundPanel
import com.wanbaohe.idphoto.presentation.components.BeautyGroupPanel
import com.wanbaohe.idphoto.presentation.components.BeautyPanel
import com.wanbaohe.idphoto.presentation.components.IdPhotoCropper
import com.wanbaohe.idphoto.presentation.components.IdPhotoExportConfigPanel
import com.wanbaohe.idphoto.presentation.components.IdPhotoExportInfoRow
import com.wanbaohe.idphoto.presentation.components.IdPhotoHomeContent
import com.wanbaohe.idphoto.presentation.components.SizeCustomizer
import com.wanbaohe.idphoto.presentation.components.SizeEditor
import com.wanbaohe.idphoto.presentation.components.SizeSelector
import com.wanbaohe.idphoto.presentation.screenLogic.IdPhotoComponent

private const val AI_POINTS_SOURCE = "id_photo_ai"

private const val TAB_SIZE = "size"
private const val TAB_BACKGROUND = "background"
private const val TAB_BEAUTY = "beauty"
private const val TAB_IMAGES = "images"

/**
 * 证件照制作主屏幕（对齐「图片创作」：任务型引导首页 + 全画布裁剪预览 + Glass 底部可折叠面板）
 */
@Composable
fun IdPhotoScreen(
    component: IdPhotoComponent,
    appComponent: AppComponent,
) {
    val immersiveModeState = rememberImmersiveModeState()

    val selectedUris by component.selectedUris.collectAsState()
    val sizes by component.allSizes.collectAsState()

    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(TAB_SIZE) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showFaceGuide by rememberSaveable { mutableStateOf(true) }
    var showSizeCustomizer by remember { mutableStateOf(false) }
    var editingSize by remember { mutableStateOf<IdPhotoSize?>(null) }
    var showExportConfig by remember { mutableStateOf(false) }
    var showExitDialog by rememberSaveable { mutableStateOf(false) }
    var saveLocationUri by rememberSaveable { mutableStateOf<String?>(null) }

    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        saveLocationUri = uri?.toString() ?: saveLocationUri
    }

    val initialImagePicker = rememberImagePicker(
        picker = Picker.Multiple,
        onSuccess = component::setSelectedUris,
    )
    val cameraImagePicker = rememberImagePicker(
        mode = ImagePickerMode.CameraCapture,
        onSuccess = { uris ->
            if (uris.isNotEmpty()) component.setSelectedUris(uris)
        },
    )
    val readClipboardImages = rememberClipboardImageReader()
    val addImageState = rememberAddImagePickerState(
        picker = Picker.Multiple,
        onImagesPicked = { uris -> component.addUris(uris) },
    )

    var cropTrigger by remember { mutableLongStateOf(0L) }
    var pendingSaveToken by remember { mutableLongStateOf(0L) }
    var pendingSaveLocationUri by remember { mutableStateOf<String?>(null) }
    var pendingSaveAll by remember { mutableStateOf(false) }
    var isSavePending by remember { mutableStateOf(false) }

    val performSave: (oneTimeSaveLocationUri: String?, saveAll: Boolean) -> Unit = { uri, saveAll ->
        if (saveAll && selectedUris.size > 1) {
            component.saveAllBitmaps(
                oneTimeSaveLocationUri = uri,
                onComplete = component::parseSaveResults,
            )
        } else {
            component.saveBitmap(
                oneTimeSaveLocationUri = uri,
                onComplete = component::parseSaveResult,
            )
        }
    }

    val startCropSave: (saveAll: Boolean) -> Unit = { saveAll ->
        pendingSaveAll = saveAll
        pendingSaveToken = System.currentTimeMillis()
        isSavePending = true
        cropTrigger = pendingSaveToken
    }

    val requestSave: (oneTimeSaveLocationUri: String?) -> Unit = requestSave@{ uri ->
        if (component.isSaving) return@requestSave
        if (selectedUris.isEmpty()) return@requestSave
        pendingSaveLocationUri = uri
        showExportConfig = true
    }

    val onBack: () -> Unit = {
        when {
            selectedUris.isNotEmpty() && activeBottomTab != null -> activeBottomTab = null
            selectedUris.isNotEmpty() && component.haveChanges -> showExitDialog = true
            else -> appComponent.onGoBack()
        }
    }

    val resolutionTip = run {
        val imageSize = component.originalImageSize
        val targetSize = component.currentSize
        val isSufficient = component.isResolutionSufficient
        when {
            imageSize == null || isSufficient == null -> ""
            isSufficient -> stringResource(
                R.string.id_photo_resolution_sufficient,
                imageSize.first, imageSize.second,
            )
            else -> stringResource(
                R.string.id_photo_resolution_insufficient,
                imageSize.first, imageSize.second, targetSize.widthPx, targetSize.heightPx,
            )
        }
    }

    if (showExportConfig) {
        val dismissExportConfig = {
            showExportConfig = false
            pendingSaveLocationUri = null
        }
        EnhancedModalBottomSheet(
            visible = showExportConfig,
            onDismiss = { dismissExportConfig() },
            title = stringResource(R.string.id_photo_export_settings),
            onClose = dismissExportConfig,
            confirmButton = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CancelButton(
                        text = stringResource(CommonR.string.common_cancel),
                        onClick = dismissExportConfig,
                    )
                    if (selectedUris.size > 1) {
                        GlassTonalButton(
                            onClick = {
                                pendingSaveLocationUri = saveLocationUri
                                showExportConfig = false
                                startCropSave(true)
                            },
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.id_photo_save_all, selectedUris.size),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    ConfirmButton(
                        text = stringResource(CommonR.string.common_save),
                        onClick = {
                            pendingSaveLocationUri = saveLocationUri
                            showExportConfig = false
                            startCropSave(false)
                        },
                    )
                }
            },
            enableBackHandler = true,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IdPhotoExportInfoRow(
                    targetWidth = component.currentSize.widthPx,
                    targetHeight = component.currentSize.heightPx,
                    sourceSize = component.originalImageSize,
                    estimateBitmap = component.previewBitmap,
                    format = component.exportConfig.format,
                    quality = component.exportConfig.quality,
                )
                IdPhotoExportConfigPanel(
                    config = component.exportConfig,
                    onConfigChanged = component::updateExportConfig,
                    resolutionTip = resolutionTip,
                    isResolutionSufficient = component.isResolutionSufficient,
                )
                GlassSurface(
                    onClick = { saveLocationLauncher.launch(null) },
                    style = GlassStyle.Regular,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineFolder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = formatFolderDisplayName(saveLocationUri)
                                ?: stringResource(CoreRes.string.folder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showSizeCustomizer) {
        EnhancedModalBottomSheet(
            visible = showSizeCustomizer,
            onDismiss = { showSizeCustomizer = false },
            title = stringResource(R.string.id_photo_size_template),
            enableBackHandler = true,
        ) {
            SizeCustomizer(
                sizes = sizes,
                onSaveSize = component::saveOrUpdateSize,
                onDeleteSize = component::deleteSize,
                onBatchDeleteSizes = component::batchDeleteSizes,
                onResetPresets = component::resetPresetsToDefaults,
                modifier = Modifier.padding(16.dp),
            )
            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    val imageListState = rememberLazyListState()
    val sizeListState = rememberLazyListState()

    editingSize?.let { size ->
        EnhancedModalBottomSheet(
            visible = true,
            onDismiss = { editingSize = null },
            title = stringResource(R.string.id_photo_edit_size),
            enableBackHandler = true,
        ) {
            SizeEditor(
                size = size,
                isNew = false,
                onSave = { updatedSize ->
                    component.saveOrUpdateSize(updatedSize)
                    editingSize = null
                },
                onCancel = { editingSize = null },
            )
        }
    }

    AddImagePickingDialogWithPicker(
        visible = addImageState.showDialog,
        onDismiss = addImageState.onDismissDialog,
        picker = Picker.Multiple,
        onImagesPicked = { uris -> component.addUris(uris) },
    )

    val sizeTabLabel = stringResource(R.string.id_photo_tab_select_size)
    val bgTabLabel = stringResource(R.string.id_photo_background_color)
    val beautyTabLabel = stringResource(R.string.id_photo_tab_beauty)
    val imagesTabLabel = stringResource(R.string.id_photo_tab_selected_images, selectedUris.size)

    val bottomTabs = remember(sizeTabLabel, bgTabLabel, beautyTabLabel, imagesTabLabel) {
        listOf(
            GlassEditorTab(
                id = TAB_SIZE,
                label = sizeTabLabel,
                icon = CoreIcons.Outlined.LineAspectRatio,
            ),
            GlassEditorTab(
                id = TAB_BACKGROUND,
                label = bgTabLabel,
                icon = CoreIcons.Outlined.LineFormatColorFill,
            ),
            GlassEditorTab(
                id = TAB_BEAUTY,
                label = beautyTabLabel,
                icon = CoreIcons.Outlined.LineFace5,
            ),
            GlassEditorTab(
                id = TAB_IMAGES,
                label = imagesTabLabel,
                icon = CoreIcons.Outlined.LineImage,
            ),
        )
    }

    val beautySubTabs = buildList {
        add(EditorPanelTab(id = "beauty_presets", label = beautyTabLabel))
        BEAUTY_PARAM_CATALOG.forEachIndexed { idx, group ->
            add(EditorPanelTab(id = "beauty_group_$idx", label = stringResource(group.titleRes)))
        }
    }

    BaseScreen(
        title = { Text(stringResource(R.string.id_photo_title)) },
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        immersiveModeState = immersiveModeState,
        actions = null,
        content = {
            if (selectedUris.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!component.isImageLoading) {
                        IdPhotoHomeContent(
                            sizes = sizes,
                            selectedSize = component.currentSize,
                            onPickGallery = initialImagePicker::pickImage,
                            onTakePhoto = cameraImagePicker::pickImage,
                            onPasteClipboard = {
                                val uris = readClipboardImages()
                                if (uris.isNotEmpty()) {
                                    component.setSelectedUris(uris)
                                } else {
                                    AppToastHost.showFailureToast(
                                        getString(CoreRes.string.clipboard_paste_invalid_empty)
                                    )
                                }
                            },
                            onSelectSizeAndPick = { size ->
                                component.selectSize(size)
                                initialImagePicker.pickImage()
                            },
                            onManageSizes = { showSizeCustomizer = true },
                        )
                    } else {
                        EnhancedLoadingIndicator()
                    }
                }
            } else {
                val displayBitmap = if (component.isComparingOriginal) {
                    component.originalPreviewBitmap ?: component.previewBitmap
                } else {
                    component.previewBitmap
                }
                val safeImageBitmap = rememberSafeImageBitmap(displayBitmap)
                val isAiProcessing = component.isBeautifying || component.isBgProcessing
                val beautyDirty = component.beautyDraft != component.beautyParams

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (safeImageBitmap != null) {
                        IdPhotoCropper(
                            bitmap = safeImageBitmap,
                            aspectRatio = component.currentSize.aspectRatio,
                            isTransparentBackground = !component.isComparingOriginal &&
                                component.currentBackground.isTransparent,
                            showFaceGuide = showFaceGuide,
                            onUserTransform = component::markCropAreaEdited,
                            onCropped = { croppedBitmap, token ->
                                component.setCroppedBitmap(croppedBitmap)
                                if (isSavePending && token == pendingSaveToken) {
                                    isSavePending = false
                                    val uri = pendingSaveLocationUri
                                    val saveAll = pendingSaveAll
                                    pendingSaveLocationUri = null
                                    pendingSaveToken = 0L
                                    pendingSaveAll = false
                                    performSave(uri, saveAll)
                                }
                            },
                            cropTrigger = cropTrigger,
                            onTap = {
                                if (activeBottomTab != null) {
                                    activeBottomTab = null
                                } else {
                                    immersiveModeState.toggle()
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }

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
                            if (selectedUris.size > 1) {
                                val currentIdx = (component.currentIndex + 1).coerceIn(1, selectedUris.size)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .clip(ShapeDefaults.circle)
                                        .background(MaterialTheme.colorScheme.secondaryContainer)
                                        .clickable { activeBottomTab = TAB_IMAGES }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "$currentIdx/${selectedUris.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                            if (component.canCompareOriginal) {
                                EnhancedIconButton(
                                    onClick = {
                                        component.setComparingOriginal(!component.isComparingOriginal)
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(ShapeDefaults.circle)
                                        .background(
                                            if (component.isComparingOriginal) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                androidx.compose.ui.graphics.Color.Transparent
                                            }
                                        ),
                                ) {
                                    Icon(
                                        imageVector = CoreIcons.Outlined.LineCompare,
                                        contentDescription = stringResource(R.string.id_photo_compare_original),
                                        tint = if (component.isComparingOriginal) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            EnhancedIconButton(
                                onClick = { showFaceGuide = !showFaceGuide },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(ShapeDefaults.circle)
                                    .background(
                                        if (showFaceGuide) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            androidx.compose.ui.graphics.Color.Transparent
                                        }
                                    ),
                            ) {
                                Icon(
                                    imageVector = CoreIcons.Outlined.LineFace5,
                                    contentDescription = stringResource(R.string.id_photo_face_guide),
                                    tint = if (showFaceGuide) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            EnhancedIconButton(
                                onClick = { addImageState.pickImage() },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = CoreIcons.Outlined.AddPhotoAlt,
                                    contentDescription = stringResource(CoreRes.string.add_image),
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
                        panelVisible = activeBottomTab != null && !component.isComparingOriginal,
                        onTabClick = { tabId ->
                            activeBottomTab = if (activeBottomTab == tabId) null else tabId
                        },
                        maxPanelHeight = 264.dp,
                        trailingAction = {
                            AnimatedContent(
                                targetState = beautyDirty,
                                transitionSpec = {
                                    (fadeIn(animationSpec = tween(180)) + scaleIn(
                                        initialScale = 0.92f,
                                        animationSpec = tween(180),
                                    )).togetherWith(
                                        fadeOut(animationSpec = tween(120)) + scaleOut(
                                            targetScale = 0.92f,
                                            animationSpec = tween(120),
                                        )
                                    )
                                },
                                label = "idPhotoSaveBarAction",
                            ) { dirty ->
                                if (dirty) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        GlassTextButton(
                                            onClick = component::discardBeautyDraft,
                                            enabled = !isAiProcessing,
                                            modifier = Modifier.height(36.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                        ) {
                                            Icon(
                                                imageVector = CoreIcons.Outlined.LineClose,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(CommonR.string.common_cancel),
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        GlassTonalButton(
                                            onClick = {
                                                val draft = component.beautyDraft
                                                when {
                                                    draft.isEmpty() -> component.restoreBeauty()
                                                    component.beautyRequiresProxyPoints() -> {
                                                        ActionUtils.ensureLoginAndCheckPoints(
                                                            source = AI_POINTS_SOURCE,
                                                            point = aiImageProcessPointsCost(),
                                                        ) {
                                                            component.applyBeauty(draft)
                                                        }
                                                    }
                                                    else -> component.applyBeauty(draft)
                                                }
                                            },
                                            enabled = !isAiProcessing,
                                            modifier = Modifier.height(36.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                        ) {
                                            Icon(
                                                imageVector = CoreIcons.Outlined.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.id_photo_beauty_apply),
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                    }
                                } else {
                                    PrimaryButton(
                                        text = stringResource(CommonR.string.common_save),
                                        enable = !component.isSaving,
                                        onClick = { requestSave(null) },
                                        icon = {
                                            Icon(
                                                imageVector = CoreIcons.Outlined.LineSave,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.width(16.dp),
                                            )
                                        },
                                    )
                                }
                            }
                        },
                        panelContent = { tabId ->
                            when (tabId) {
                                TAB_SIZE -> {
                                    EditorPagedPanel(
                                        tabs = remember(sizeTabLabel) {
                                            listOf(EditorPanelTab(id = TAB_SIZE, label = sizeTabLabel))
                                        },
                                        userScrollEnabled = false,
                                    ) {
                                        SizeSelector(
                                            sizes = sizes,
                                            selectedSize = component.currentSize,
                                            onSizeSelected = component::selectSize,
                                            onSizeCustomize = { showSizeCustomizer = true },
                                            onEditSize = { size -> editingSize = size },
                                            listState = sizeListState,
                                        )
                                    }
                                }
                                TAB_BACKGROUND -> {
                                    EditorPagedPanel(
                                        tabs = remember(bgTabLabel) {
                                            listOf(EditorPanelTab(id = TAB_BACKGROUND, label = bgTabLabel))
                                        },
                                        userScrollEnabled = false,
                                    ) {
                                        BackgroundPanel(
                                            currentBackground = component.currentBackground,
                                            onLocalCutout = {
                                                component.applyLocalCutout()
                                                if (component.exportConfig.format == ImageFormat.Jpg) {
                                                    component.updateExportConfig(
                                                        component.exportConfig.copy(
                                                            format = ImageFormat.Png.Lossy
                                                        )
                                                    )
                                                }
                                            },
                                            isProcessing = isAiProcessing,
                                            onBackgroundSelected = { background ->
                                                val applyBackground = {
                                                    component.setBackground(background)
                                                    if (background.isTransparent &&
                                                        component.exportConfig.format == ImageFormat.Jpg
                                                    ) {
                                                        component.updateExportConfig(
                                                            component.exportConfig.copy(
                                                                format = ImageFormat.Png.Lossy
                                                            )
                                                        )
                                                    }
                                                }
                                                if (component.requiresSegment(background)) {
                                                    ActionUtils.ensureLoginAndCheckPoints(
                                                        source = AI_POINTS_SOURCE,
                                                        point = aiImageProcessPointsCost(),
                                                    ) {
                                                        applyBackground()
                                                    }
                                                } else {
                                                    applyBackground()
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                TAB_BEAUTY -> {
                                    EditorPagedPanel(
                                        tabs = beautySubTabs,
                                        userScrollEnabled = false,
                                    ) { pageIndex ->
                                        if (pageIndex == 0) {
                                            BeautyPanel(
                                                beautyDraft = component.beautyDraft,
                                                isProcessing = isAiProcessing,
                                                pointsCost = if (component.beautyRequiresProxyPoints()) {
                                                    aiImageProcessPointsCost()
                                                } else {
                                                    null
                                                },
                                                onLevelSelected = { level ->
                                                    component.setBeautyDraft(level.params)
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        } else {
                                            val group = BEAUTY_PARAM_CATALOG.getOrNull(pageIndex - 1)
                                            if (group != null) {
                                                BeautyGroupPanel(
                                                    group = group,
                                                    draft = component.beautyDraft,
                                                    isProcessing = isAiProcessing,
                                                    onLevelChange = component::setBeautyDraftLevel,
                                                    onSwitchChange = component::setBeautyDraftSwitch,
                                                    onChoiceChange = component::setBeautyDraftChoice,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            }
                                        }
                                    }
                                }
                                TAB_IMAGES -> {
                                    EditorPagedPanel(
                                        tabs = remember(imagesTabLabel) {
                                            listOf(EditorPanelTab(id = TAB_IMAGES, label = imagesTabLabel))
                                        },
                                        userScrollEnabled = false,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(80.dp),
                                        ) {
                                            ImagePickerList(
                                                selectedUris = selectedUris,
                                                currentIndex = component.currentIndex,
                                                onImageSelected = component::switchToIndex,
                                                onAddClick = { addImageState.pickImage() },
                                                onAddLongClick = { addImageState.onShowDialog() },
                                                onRemoveClick = component::removeUri,
                                                modifier = Modifier.fillMaxSize(),
                                                listState = imageListState,
                                            )
                                        }
                                    }
                                }
                            }
                        },
                    )
                }
            }
        },
    )

    ExitWithoutSavingDialog(
        onExit = appComponent.onGoBack,
        onDismiss = { showExitDialog = false },
        visible = showExitDialog,
    )

    LoadingDialog(
        visible = component.isSaving,
        done = component.done,
        left = component.left,
        onCancelLoading = component::cancelSaving,
    )

    LoadingDialog(
        visible = component.isBeautifying || component.isBgProcessing,
        onCancelLoading = component::cancelAiProcessing,
        isForSaving = false,
    )
}

/** 友好解析 SAF DocumentTree URI 的目录显示名 */
private fun formatFolderDisplayName(uriString: String?): String? {
    if (uriString.isNullOrBlank()) return null
    val decoded = runCatching { Uri.decode(Uri.parse(uriString).lastPathSegment.orEmpty()) }
        .getOrDefault("")
    return decoded
        .substringAfterLast(':')
        .trim('/')
        .takeIf { it.isNotBlank() }
}
