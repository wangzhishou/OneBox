/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.asciiart.presentation.stage

import androidx.annotation.StringRes
import com.t8rin.ascii.Gradient
import com.t8rin.imagetoolbox.core.resources.R as CoreRes

enum class AsciiColorMode {
    ThemeInk,
    OriginalColor
}

enum class AsciiExportBackground {
    Transparent,
    PaperWhite,
    ThemeColor
}

class AsciiSampleGrid(
    val cols: Int,
    val rows: Int,
    val luma: FloatArray,
    val colors: IntArray,
    val sourceAspect: Float
) {
    val size: Int get() = cols * rows
}

data class AsciiRampPreset(
    @StringRes val labelRes: Int,
    val gradient: String
)

val DefaultAsciiRampPresets: List<AsciiRampPreset> = listOf(
    AsciiRampPreset(CoreRes.string.ui_ascii_stage_preset_classic, Gradient.NORMAL.value),
    AsciiRampPreset(CoreRes.string.ui_ascii_stage_preset_minimal, Gradient.MINIMAL.value),
    AsciiRampPreset(CoreRes.string.ui_ascii_stage_preset_blocks, Gradient.OLD.value),
    AsciiRampPreset(CoreRes.string.ui_ascii_stage_preset_extended, Gradient.EXTENDED_HIGH.value),
    AsciiRampPreset(CoreRes.string.ui_ascii_stage_preset_arrows, Gradient.ARROWS.value),
    AsciiRampPreset(CoreRes.string.ui_ascii_stage_preset_math, Gradient.MATH.value),
    AsciiRampPreset(CoreRes.string.ui_ascii_stage_preset_digits, Gradient.NUMERICAL.value),
    AsciiRampPreset(CoreRes.string.ui_ascii_stage_preset_standard, Gradient.NORMAL2.value),
)

fun sanitizeAsciiGradient(raw: String): String =
    raw.toList().distinct().filterNot { it.isWhitespace() }.joinToString("")

fun rampPreviewText(gradient: String): String {
    val denseFirst = gradient.reversed()
    return if (denseFirst.length <= 9) denseFirst else buildString {
        val step = denseFirst.lastIndex / 8f
        for (i in 0..8) append(denseFirst[(i * step).toInt()])
    }
}
