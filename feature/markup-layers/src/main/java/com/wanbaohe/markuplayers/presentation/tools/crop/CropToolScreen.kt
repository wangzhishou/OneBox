/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.markuplayers.presentation.tools.crop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.stringResource
import com.wanbaohe.core.crop.model.CropCapabilities
import com.wanbaohe.core.crop.model.CropSpec
import com.wanbaohe.core.crop.ui.UnifiedCropEditor
import com.wanbaohe.markuplayers.R
import com.wanbaohe.markuplayers.presentation.screenLogic.MarkupLayersComponent
import com.wanbaohe.markuplayers.presentation.tools.adjust.toColorMatrixValues
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix

@Composable
fun CropToolScreen(component: MarkupLayersComponent) {
    val bitmap = component.bitmap ?: return
    val adjustments = component.baseAdjustments
    val colorFilter = remember(adjustments) {
        if (adjustments.isNeutral) null
        else ColorFilter.colorMatrix(ComposeColorMatrix(adjustments.toColorMatrixValues()))
    }
    val close = { component.setActiveTool(null) }
    UnifiedCropEditor(
        bitmap = bitmap,
        previewBitmap = component.displayBitmap ?: bitmap,
        title = stringResource(R.string.markup_crop_title),
        colorFilter = colorFilter,
        capabilities = CropCapabilities(),
        onCancel = close,
        onConfirmSpec = { spec ->
            if (spec != CropSpec()) {
                component.applyBaseTransform(
                    rotationSteps = spec.rotationSteps,
                    freeRotation = spec.freeRotation,
                    flipHorizontal = spec.flipHorizontal,
                    flipVertical = spec.flipVertical,
                    cropRect = spec.cropRect,
                )
            }
            close()
        },
    )
}
