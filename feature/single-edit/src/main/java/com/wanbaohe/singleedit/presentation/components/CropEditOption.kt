/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.singleedit.presentation.components

import android.graphics.Bitmap

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.wanbaohe.core.crop.ImageCropService
import com.wanbaohe.core.crop.ui.UnifiedCropEditor

@Composable
fun CropEditOption(
    visible: Boolean,
    onDismiss: () -> Unit,
    bitmap: Bitmap?,
    previewBitmap: Bitmap?,
    imageCropService: ImageCropService,
    onGetBitmap: (Bitmap) -> Unit,
) {
    if (!visible) return
    val source = bitmap ?: previewBitmap ?: return
    UnifiedCropEditor(
        bitmap = source,
        previewBitmap = previewBitmap ?: source,
        imageCropService = imageCropService,
        onCancel = onDismiss,
        onConfirmBitmap = {
            onGetBitmap(it)
            onDismiss()
        },

        modifier = Modifier,
    )
}
