/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.camera

import kotlin.math.max

internal fun CameraAspectRatio.resolveCropRatio(
    stageWidth: Float,
    stageHeight: Float,
): Float? = when (this) {
    CameraAspectRatio.ORIGINAL,
    CameraAspectRatio.FREE,
    -> null

    CameraAspectRatio.FULL_SCREEN -> stageWidth / stageHeight.coerceAtLeast(1f)
    CameraAspectRatio.RATIO_4_3 -> if (stageHeight >= stageWidth) 3f / 4f else 4f / 3f
    CameraAspectRatio.RATIO_1_1 -> 1f
    CameraAspectRatio.RATIO_16_9 -> if (stageHeight >= stageWidth) 9f / 16f else 16f / 9f
    CameraAspectRatio.RATIO_9_16 -> 9f / 16f
}

internal fun fitFrameSize(ratio: Float?, maxWidth: Float, maxHeight: Float): Pair<Float, Float> {
    if (ratio == null || ratio <= 0f || maxWidth <= 0f || maxHeight <= 0f) {
        return maxWidth.coerceAtLeast(1f) to maxHeight.coerceAtLeast(1f)
    }
    return if (ratio > maxWidth / maxHeight) {
        maxWidth to (maxWidth / ratio)
    } else {
        (maxHeight * ratio) to maxHeight
    }
}

internal fun exportDimensions(
    boundsWidth: Int,
    boundsHeight: Int,
    sampleSize: Int,
    exifOrientation: Int,
    cropRatio: Float?,
): Pair<Int, Int> {
    val decodedW = max(1, boundsWidth / sampleSize)
    val decodedH = max(1, boundsHeight / sampleSize)
    val swap = exifOrientation == 5 || exifOrientation == 6 ||
        exifOrientation == 7 || exifOrientation == 8
    val w = if (swap) decodedH else decodedW
    val h = if (swap) decodedW else decodedH
    return centerCropDimensions(w, h, cropRatio)
}

internal fun centerCropDimensions(width: Int, height: Int, targetRatio: Float?): Pair<Int, Int> {
    if (targetRatio == null || targetRatio <= 0f) return width to height
    val sourceRatio = width.toFloat() / height.coerceAtLeast(1)
    return if (sourceRatio > targetRatio) {
        val cropW = (height * targetRatio).toInt().coerceIn(1, width)
        cropW to height
    } else {
        val cropH = (width / targetRatio).toInt().coerceIn(1, height)
        width to cropH
    }
}

internal fun sampleSizeForMaxEdge(width: Int, height: Int, maxEdge: Int): Int {
    var sampleSize = 1
    while (max(width, height) / sampleSize > maxEdge) {
        sampleSize *= 2
    }
    return sampleSize
}
