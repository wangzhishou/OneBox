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
 */

package com.t8rin.imagetoolbox.feature.image_stacking.domain

import com.t8rin.imagetoolbox.core.domain.model.IntegerSize

enum class StackingMode {
    REMOVE_PASSERSBY,
    DENOISE_AVERAGE,
    LIGHT_TRAILS,
    DARKEN,
    CUSTOM_LAYERS,
}

data class StackingParams(
    val size: IntegerSize? = null,
    val mode: StackingMode = StackingMode.REMOVE_PASSERSBY,
    val autoAlign: Boolean = true,
) {

    companion object {
        val Default by lazy {
            StackingParams(
                size = null,
                mode = StackingMode.REMOVE_PASSERSBY,
                autoAlign = true,
            )
        }
    }

}
