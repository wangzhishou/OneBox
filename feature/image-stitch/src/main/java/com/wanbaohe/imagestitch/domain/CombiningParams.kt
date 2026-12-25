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

package com.wanbaohe.imagestitch.domain

data class CombiningParams(
    val stitchMode: StitchMode = StitchMode.Vertical,
    val spacing: Int = 0,
    val scaleSmallImagesToLarge: Boolean = true,
    val backgroundColor: Int = 0x00000000,
    val fadingEdgesMode: Int? = 0,
    val alignment: StitchAlignment = StitchAlignment.Start,
    val autoDedupOverlap: Boolean = false,
    val seamAdjustments: List<Int> = emptyList(),
    val seamStyle: StitchSeamStyle = StitchSeamStyle.BREATHING,
    val seamBandColor: Int = 0xFFE2E2EA.toInt(),
    val seamHoleColor: Int = 0xFF5A5A64.toInt(),
    val seamLineColor: Int = 0xFF3D5AF1.toInt(),
) {
    fun isAutoDedupActive(): Boolean =
        autoDedupOverlap && stitchMode == StitchMode.Vertical

    fun effectiveSpacingPx(): Int =
        if (isAutoDedupActive()) 0 else seamStyle.gapPx(spacing)
}
