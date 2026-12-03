/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.core.crop.model

import androidx.compose.runtime.Immutable

@Immutable
data class NormalizedPoint(
    val x: Float,
    val y: Float,
)

@Immutable
data class NormalizedRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    companion object {
        val Full = NormalizedRect()
    }
}

@Immutable
data class PerspectiveQuad(
    val topLeft: NormalizedPoint = NormalizedPoint(0f, 0f),
    val topRight: NormalizedPoint = NormalizedPoint(1f, 0f),
    val bottomRight: NormalizedPoint = NormalizedPoint(1f, 1f),
    val bottomLeft: NormalizedPoint = NormalizedPoint(0f, 1f),
) {
    fun points() = listOf(topLeft, topRight, bottomRight, bottomLeft)
}

@Immutable
sealed interface CropMaskSpec {
    data object Rect : CropMaskSpec
    data class RoundedRect(val radiusPercent: Int = 20) : CropMaskSpec
    data class CutCorner(val radiusPercent: Int = 20) : CropMaskSpec
    data class PresetShape(val id: String) : CropMaskSpec
    data class ImageMask(val uri: String) : CropMaskSpec
}

@Immutable
data class CropSpec(
    val rotationSteps: Int = 0,
    val freeRotation: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val aspectRatio: Float? = null,
    val cropRect: NormalizedRect = NormalizedRect.Full,
    val mask: CropMaskSpec = CropMaskSpec.Rect,
    val perspectiveQuad: PerspectiveQuad? = null,
)

@Immutable
data class CropAspectPreset(
    val id: String,
    val ratio: Float? = null,
    val useSourceRatio: Boolean = false,
) {
    companion object {
        val Free = CropAspectPreset(id = "free")
        val Original = CropAspectPreset(id = "original", useSourceRatio = true)
    }
}

val DefaultCropAspectPresets = listOf(
    CropAspectPreset.Free,
    CropAspectPreset.Original,
    CropAspectPreset("1:1", 1f),
    CropAspectPreset("3:4", 3f / 4f),
    CropAspectPreset("4:3", 4f / 3f),
    CropAspectPreset("9:16", 9f / 16f),
    CropAspectPreset("16:9", 16f / 9f),
    CropAspectPreset("5:4", 5f / 4f),
    CropAspectPreset("21:9", 21f / 9f),
)

@Immutable
data class CropCapabilities(
    val enableAspectRatio: Boolean = true,
    val enableRotateFlip: Boolean = true,
    val enableMask: Boolean = false,
    val enableFreeCorners: Boolean = false,
    val aspectRatioPresets: List<CropAspectPreset> = DefaultCropAspectPresets,
)
