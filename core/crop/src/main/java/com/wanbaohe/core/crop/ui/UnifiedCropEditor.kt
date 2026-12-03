/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.core.crop.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.R
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.crop.ImageCropService
import com.wanbaohe.core.crop.model.CropCapabilities
import com.wanbaohe.core.crop.model.CropSpec
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedLoadingIndicator
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBar
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBarType
import com.wanbaohe.core.ui.widget.glass.glassDense
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.text.marquee
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun UnifiedCropEditor(
    bitmap: Bitmap,
    onCancel: () -> Unit,
    onConfirmSpec: (CropSpec) -> Unit,
    modifier: Modifier = Modifier,
    previewBitmap: Bitmap = bitmap,
    initialSpec: CropSpec = CropSpec(),
    capabilities: CropCapabilities = CropCapabilities(),
    title: String = stringResource(R.string.crop),
    colorFilter: ColorFilter? = null,

    onSessionSpecChange: (CropSpec) -> Unit = {},
    topBarActions: @Composable RowScope.() -> Unit = {},
    bottomTrailingAction: @Composable () -> Unit = {},
    extraTabs: List<CropEditorExtraTab> = emptyList(),
) {
    UnifiedCropEditorContent(
        bitmap = bitmap,
        previewBitmap = previewBitmap,
        initialSpec = initialSpec,
        capabilities = capabilities,
        title = title,
        colorFilter = colorFilter,
        imageCropService = null,
        onCancel = onCancel,
        onConfirm = onConfirmSpec,
        onSessionSpecChange = onSessionSpecChange,
        topBarActions = topBarActions,
        bottomTrailingAction = bottomTrailingAction,
        extraTabs = extraTabs,
        processing = false,
        modifier = modifier,
    )
}

@Composable
fun UnifiedCropEditor(
    bitmap: Bitmap,
    imageCropService: ImageCropService,
    onCancel: () -> Unit,
    onConfirmBitmap: (Bitmap) -> Unit,
    modifier: Modifier = Modifier,
    previewBitmap: Bitmap = bitmap,
    initialSpec: CropSpec = CropSpec(),
    capabilities: CropCapabilities = CropCapabilities(enableMask = true, enableFreeCorners = true),
    title: String = stringResource(R.string.crop),
    colorFilter: ColorFilter? = null,

    onSessionSpecChange: (CropSpec) -> Unit = {},
    onError: (Throwable) -> Unit = AppToastHost::showFailureToast,
    topBarActions: @Composable RowScope.() -> Unit = {},
    bottomTrailingAction: @Composable () -> Unit = {},
    extraTabs: List<CropEditorExtraTab> = emptyList(),
) {
    val scope = rememberCoroutineScope()
    var processing by remember { mutableStateOf(false) }
    var renderJob by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(bitmap) {
        renderJob?.cancel()
        processing = false
    }

    UnifiedCropEditorContent(
        bitmap = bitmap,
        previewBitmap = previewBitmap,
        initialSpec = initialSpec,
        capabilities = capabilities,
        title = title,
        colorFilter = colorFilter,
        imageCropService = imageCropService,
        onCancel = onCancel,
        onConfirm = { spec ->
            if (!processing) {
                renderJob = scope.launch {
                    processing = true
                    try {
                        onConfirmBitmap(imageCropService.apply(bitmap, spec))
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Throwable) {
                        onError(error)
                    } finally {
                        processing = false
                    }
                }
            }
        },
        onSessionSpecChange = onSessionSpecChange,
        topBarActions = topBarActions,
        bottomTrailingAction = bottomTrailingAction,
        extraTabs = extraTabs,
        processing = processing,
        modifier = modifier,
    )
}

@Composable
private fun UnifiedCropEditorContent(
    bitmap: Bitmap,
    previewBitmap: Bitmap,
    initialSpec: CropSpec,
    capabilities: CropCapabilities,
    title: String,
    colorFilter: ColorFilter?,
    imageCropService: ImageCropService?,
    onCancel: () -> Unit,
    onConfirm: (CropSpec) -> Unit,
    onSessionSpecChange: (CropSpec) -> Unit,
    topBarActions: @Composable RowScope.() -> Unit,
    bottomTrailingAction: @Composable () -> Unit,
    extraTabs: List<CropEditorExtraTab>,
    processing: Boolean,
    modifier: Modifier = Modifier,
) {
    val state = remember(bitmap, previewBitmap, initialSpec, capabilities.aspectRatioPresets) {
        CropEditorState(initialSpec, bitmap.width, bitmap.height, capabilities.aspectRatioPresets)
    }
    LaunchedEffect(state.spec) {
        onSessionSpecChange(state.spec)
    }
    BackHandler(enabled = !processing, onBack = onCancel)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            EnhancedTopAppBar(
                title = { Text(title, modifier = Modifier.marquee()) },
                type = EnhancedTopAppBarType.Center,
                navigationIcon = {
                    CancelButton(
                        text = stringResource(R.string.cancel),
                        enabled = !processing,
                        onClick = onCancel,
                    )
                },
                actions = {
                    topBarActions()
                    TextButton(
                        enabled = state.hasChanges && !processing,
                        onClick = state::reset,
                    ) {
                        Text(stringResource(R.string.reset))
                    }
                    ConfirmButton(
                        text = stringResource(R.string.apply),
                        enabled = !processing,
                        onClick = { onConfirm(state.outputSpec) },
                    )
                },
            )
            CropCanvas(
                bitmap = previewBitmap,
                state = state,
                colorFilter = colorFilter,
                imageCropService = imageCropService,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            CropBottomControls(
                state = state,
                capabilities = capabilities,
                extraTabs = extraTabs,
                trailingAction = bottomTrailingAction,
            )
        }
        if (processing) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.48f))
                    .clickable(enabled = true) {},
            ) {
                EnhancedLoadingIndicator(
                    modifier = Modifier
                        .glassDense(ShapeDefaults.extraLarge)
                        .padding(24.dp),
                )
            }
        }
    }
}
