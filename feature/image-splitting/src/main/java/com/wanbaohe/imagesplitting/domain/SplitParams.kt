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

package com.wanbaohe.imagesplitting.domain

import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.Quality

data class SplitParams(
    val rowsCount: Int,
    val columnsCount: Int,
    val rowPercentages: List<Float>,
    val columnPercentages: List<Float>,
    val imageFormat: ImageFormat,
    val quality: Quality,
) {
    companion object {
        val Default by lazy {
            SplitParams(
                rowsCount = 2,
                columnsCount = 2,
                rowPercentages = emptyList(),
                columnPercentages = emptyList(),
                imageFormat = ImageFormat.Default,
                quality = Quality.Base()
            )
        }
    }
}

/**
 * 统一的比例归一化函数（切图引擎与实时网格预览共用）：
 * - 空列表：均匀等分；
 * - 数量不足 [count]：按 100% 减去已输入之和后均分给剩余部分；
 * - 数量超出 [count]：截断取前 [count] 项；
 * - 总和非正时安全回落等分。
 */
internal fun normalizeSplitWeights(
    count: Int,
    percentages: List<Float>,
): List<Float> {
    if (count <= 0) return emptyList()
    if (percentages.isEmpty()) return List(count) { 1f / count }

    val adjusted = when {
        percentages.size < count -> {
            val remainingPercentage = 100f - percentages.sum()
            val remainingParts = count - percentages.size
            val equalPercentage = remainingPercentage / remainingParts
            percentages + List(remainingParts) { equalPercentage }
        }
        percentages.size > count -> percentages.take(count)
        else -> percentages
    }

    val total = adjusted.sum()
    if (total <= 0f) return List(count) { 1f / count }
    return adjusted.map { it / total }
}

/**
 * 根据归一化权重计算 0..1 区间内的切分线位置（共 count - 1 条）。
 */
internal fun computeSplitStops(
    count: Int,
    percentages: List<Float>,
): List<Float> {
    if (count <= 1) return emptyList()
    val weights = normalizeSplitWeights(count, percentages)
    val stops = mutableListOf<Float>()
    var acc = 0f
    for (i in 0 until count - 1) {
        acc += weights[i]
        stops.add(acc.coerceIn(0f, 1f))
    }
    return stops
}
