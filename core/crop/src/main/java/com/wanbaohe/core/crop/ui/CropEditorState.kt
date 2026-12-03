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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.wanbaohe.core.crop.model.CropAspectPreset
import com.wanbaohe.core.crop.model.CropMaskSpec
import com.wanbaohe.core.crop.model.CropSpec
import com.wanbaohe.core.crop.model.NormalizedRect
import com.wanbaohe.core.crop.model.PerspectiveQuad
import kotlin.math.abs
import kotlin.math.roundToInt

@Stable
internal class CropEditorState(
    initialSpec: CropSpec,
    private val sourceWidth: Int,
    private val sourceHeight: Int,
    presets: List<CropAspectPreset> = emptyList(),
) {
    var spec by mutableStateOf(initialSpec)
        private set
    var aspectPresetId by mutableStateOf(
        resolveInitialAspectPresetId(initialSpec, presets, sourceWidth, sourceHeight),
    )
        private set
    var zoom by mutableStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)
    var outputCropRect by mutableStateOf(initialSpec.cropRect)
    var coercePointsToImage by mutableStateOf(true)
    var magnifierEnabled by mutableStateOf(true)

    val totalDegrees: Float get() = spec.rotationSteps * 90f + spec.freeRotation
    val outputSpec: CropSpec get() = spec.copy(cropRect = outputCropRect)
    val hasChanges: Boolean get() = outputSpec != CropSpec() || aspectPresetId != CropAspectPreset.Free.id

    fun setAspect(preset: CropAspectPreset) {
        aspectPresetId = preset.id
        val ratio = when {
            preset.useSourceRatio -> {
                val swapped = spec.rotationSteps % 2 != 0
                if (swapped) sourceHeight.toFloat() / sourceWidth else sourceWidth.toFloat() / sourceHeight
            }
            else -> preset.ratio
        }
        spec = spec.copy(aspectRatio = ratio)
        if (ratio != null) {
            val bounds = rotatedBounds(sourceWidth.toFloat(), sourceHeight.toFloat(), totalDegrees)
            spec = spec.copy(cropRect = centeredCropRect(bounds.width / bounds.height, ratio))
        }
        resetViewport()
    }

    fun rotateBy(delta: Int) {
        val steps = (spec.rotationSteps + delta % 4 + 4) % 4
        spec = spec.copy(rotationSteps = steps)
        spec.aspectRatio?.let { ratio ->
            val bounds = rotatedBounds(sourceWidth.toFloat(), sourceHeight.toFloat(), totalDegrees)
            spec = spec.copy(cropRect = centeredCropRect(bounds.width / bounds.height, ratio))
        }
        resetViewport()
    }

    fun setFreeRotation(value: Float) {
        spec = spec.copy(freeRotation = (value * 10f).roundToInt() / 10f)
        spec.aspectRatio?.let { ratio ->
            val bounds = rotatedBounds(sourceWidth.toFloat(), sourceHeight.toFloat(), totalDegrees)
            spec = spec.copy(cropRect = centeredCropRect(bounds.width / bounds.height, ratio))
        }
        resetViewport()
    }

    fun toggleFlip(horizontal: Boolean) {
        spec = if (horizontal) {
            spec.copy(flipHorizontal = !spec.flipHorizontal)
        } else {
            spec.copy(flipVertical = !spec.flipVertical)
        }
        resetViewport()
    }

    fun setCropRect(rect: NormalizedRect, boxSize: Size? = null) {
        spec = spec.copy(cropRect = rect)
        outputCropRect = boxSize?.let { effectiveCropRect(rect, zoom, pan, it) } ?: rect
    }

    fun setMask(mask: CropMaskSpec) {
        spec = spec.copy(mask = mask)
    }

    fun setPerspective(enabled: Boolean) {
        if ((spec.perspectiveQuad != null) == enabled) return
        spec = spec.copy(perspectiveQuad = if (enabled) PerspectiveQuad() else null)
        resetViewport()
    }

    fun setPerspectiveQuad(quad: PerspectiveQuad) {
        spec = spec.copy(perspectiveQuad = quad)
    }

    fun resetViewport() {
        zoom = 1f
        pan = Offset.Zero
        outputCropRect = spec.cropRect
    }

    fun reset() {
        spec = CropSpec()
        aspectPresetId = CropAspectPreset.Free.id
        resetViewport()
    }
}

private fun resolveInitialAspectPresetId(
    initialSpec: CropSpec,
    presets: List<CropAspectPreset>,
    sourceWidth: Int,
    sourceHeight: Int,
): String {
    val targetRatio = initialSpec.aspectRatio ?: return CropAspectPreset.Free.id
    val swapped = initialSpec.rotationSteps % 2 != 0
    val sourceRatio = if (swapped) {
        sourceHeight.toFloat() / sourceWidth.coerceAtLeast(1)
    } else {
        sourceWidth.toFloat() / sourceHeight.coerceAtLeast(1)
    }
    return presets.firstOrNull { preset ->
        val presetRatio = if (preset.useSourceRatio) sourceRatio else preset.ratio
        presetRatio != null && abs(presetRatio - targetRatio) < 0.005f
    }?.id ?: CropAspectPreset.Free.id
}
