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
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.imagestitch.domain

import com.t8rin.imagetoolbox.core.domain.model.IntegerSize
import kotlin.math.max

object StitchDimensionMath {

    fun calculateDimensions(
        bounds: List<IntegerSize>,
        params: CombiningParams,
    ): IntegerSize {
        if (bounds.isEmpty()) return IntegerSize(1, 1)
        val spacingPx = params.effectiveSpacingPx()
        val gridCells = params.stitchMode.gridCellsCount()
        if (gridCells == 0 || gridCells > bounds.size) {
            return calcStrip(bounds, params.stitchMode.isHorizontal(), params.scaleSmallImagesToLarge, spacingPx)
        }
        val isHorizontalGrid = params.stitchMode.isHorizontal()
        val cellBounds = distribute(bounds, gridCells).map { group ->
            calcStrip(group, isHorizontalGrid, params.scaleSmallImagesToLarge, spacingPx)
        }
        return calcStrip(cellBounds, !isHorizontalGrid, params.scaleSmallImagesToLarge, spacingPx)
    }

    fun calcStrip(
        bounds: List<IntegerSize>,
        isHorizontal: Boolean,
        scaleSmallToLarge: Boolean,
        spacingPx: Int,
    ): IntegerSize {
        if (bounds.isEmpty()) return IntegerSize(1, 1)
        var w = 0
        var h = 0
        val maxW = bounds.maxOf { it.width }.coerceAtLeast(1)
        val maxH = bounds.maxOf { it.height }.coerceAtLeast(1)
        bounds.forEachIndexed { index, b ->
            val spacing = if (index != bounds.lastIndex) spacingPx else 0
            val bw = b.width.coerceAtLeast(1)
            val bh = b.height.coerceAtLeast(1)
            val aspect = bw.toFloat() / bh.toFloat()
            val needsUpscale = scaleSmallToLarge && if (isHorizontal) bh != maxH else bw != maxW
            if (needsUpscale) {
                if (isHorizontal) {
                    w += ((maxH * aspect).toInt() + spacing).coerceAtLeast(1)
                } else {
                    h += ((maxW / aspect.coerceAtLeast(0.001f)).toInt() + spacing).coerceAtLeast(1)
                }
            } else {
                if (isHorizontal) {
                    w += (bw + spacing).coerceAtLeast(1)
                } else {
                    h += (bh + spacing).coerceAtLeast(1)
                }
            }
        }
        return if (isHorizontal) {
            IntegerSize(w.coerceAtLeast(1), maxH)
        } else {
            IntegerSize(maxW, h.coerceAtLeast(1))
        }
    }

    fun <T> distribute(items: List<T>, cellCount: Int): List<List<T>> {
        val perCell = items.size / cellCount
        val rem = items.size % cellCount
        val counts = MutableList(cellCount) { perCell }
        for (i in 0 until rem) counts[i] += 1
        var offset = 0
        return counts.map { count ->
            items.subList(offset, offset + count).also { offset += count }
        }
    }
}
