/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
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

import kotlinx.serialization.Serializable

@Serializable
data class SavableCombiningParams(
    val stitchMode: Int,
    val spacing: Int,
    val scaleSmallImagesToLarge: Boolean,
    val backgroundColor: Int,
    val fadingEdgesMode: Int?,
    val alignment: StitchAlignment,
    val autoDedupOverlap: Boolean = false,
    val seamStyle: Int = StitchSeamStyle.BREATHING.ordinal,
)

fun CombiningParams.toSavable() = SavableCombiningParams(
    stitchMode = stitchMode.ordinal,
    spacing = spacing,
    scaleSmallImagesToLarge = scaleSmallImagesToLarge,
    backgroundColor = backgroundColor,
    fadingEdgesMode = fadingEdgesMode,
    alignment = alignment,
    autoDedupOverlap = autoDedupOverlap,
    seamStyle = seamStyle.ordinal,
)

fun SavableCombiningParams.toParams() = CombiningParams(
    stitchMode = StitchMode.fromOrdinal(stitchMode),
    spacing = spacing,
    scaleSmallImagesToLarge = scaleSmallImagesToLarge,
    backgroundColor = backgroundColor,
    fadingEdgesMode = fadingEdgesMode,
    alignment = alignment,
    autoDedupOverlap = autoDedupOverlap,
    seamStyle = StitchSeamStyle.fromOrdinal(seamStyle),
)
