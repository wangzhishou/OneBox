/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.markuplayers.data.image

import android.graphics.Bitmap
import com.wanbaohe.core.crop.ImageCropService
import com.wanbaohe.core.crop.model.CropSpec
import com.wanbaohe.markuplayers.domain.model.BaseTransformSpec
import javax.inject.Inject

class BaseImageTransformer @Inject constructor(
    private val imageCropService: ImageCropService,
) {
    suspend fun apply(image: Bitmap, spec: BaseTransformSpec): Bitmap = imageCropService.apply(
        image = image,
        spec = CropSpec(
            rotationSteps = spec.rotationSteps,
            freeRotation = spec.freeRotation,
            flipHorizontal = spec.flipHorizontal,
            flipVertical = spec.flipVertical,
            cropRect = spec.cropRect,
        ),
    )
}
