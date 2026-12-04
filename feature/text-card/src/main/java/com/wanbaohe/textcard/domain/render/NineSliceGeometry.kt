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
 */

package com.wanbaohe.textcard.domain.render

import com.wanbaohe.textcard.domain.model.NineSliceSpec
import kotlin.math.roundToInt

/**
 * 单图纵向三段切片几何结果，预览（Compose）与导出（Android Canvas）共用同一套坐标计算，
 * 确保所见即所得无偏移。
 */
internal data class NineSliceLayout(
    val srcWidth: Int,
    val srcHeight: Int,
    val srcTopHeight: Int,
    val srcMiddleTop: Int,
    val srcMiddleBottom: Int,
    val srcBottomTop: Int,
    val dstTopHeight: Float,
    val dstMiddleTop: Float,
    val dstMiddleBottom: Float,
    val dstBottomHeight: Float,
    val middleTileHeight: Float,
) {
    val hasMiddle: Boolean
        get() = dstMiddleBottom - dstMiddleTop > 0.5f && srcMiddleBottom > srcMiddleTop
}

internal object NineSliceGeometry {

    fun compute(
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Float,
        dstHeight: Float,
        spec: NineSliceSpec,
    ): NineSliceLayout? {
        if (srcWidth <= 0 || srcHeight <= 0 || dstWidth <= 0f || dstHeight <= 0f) return null
        val srcTopHeight = (srcHeight * spec.topRatio).roundToInt().coerceIn(0, srcHeight)
        val srcBottomHeight = (srcHeight * spec.bottomRatio).roundToInt()
            .coerceIn(0, (srcHeight - srcTopHeight).coerceAtLeast(0))
        val srcBottomTop = (srcHeight - srcBottomHeight).coerceIn(srcTopHeight, srcHeight)
        val scale = dstWidth / srcWidth.toFloat()

        var dstTopHeight = srcTopHeight * scale
        var dstBottomHeight = srcBottomHeight * scale
        val edgeSum = dstTopHeight + dstBottomHeight
        if (edgeSum > dstHeight && edgeSum > 0f) {
            val shrink = dstHeight / edgeSum
            dstTopHeight *= shrink
            dstBottomHeight *= shrink
        }

        val dstMiddleTop = dstTopHeight
        val dstMiddleBottom = (dstHeight - dstBottomHeight).coerceAtLeast(dstMiddleTop)
        val middleTileHeight = ((srcBottomTop - srcTopHeight) * scale).coerceAtLeast(1f)

        return NineSliceLayout(
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            srcTopHeight = srcTopHeight,
            srcMiddleTop = srcTopHeight,
            srcMiddleBottom = srcBottomTop,
            srcBottomTop = srcBottomTop,
            dstTopHeight = dstTopHeight,
            dstMiddleTop = dstMiddleTop,
            dstMiddleBottom = dstMiddleBottom,
            dstBottomHeight = dstBottomHeight,
            middleTileHeight = middleTileHeight,
        )
    }
}
