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

enum class StitchSeamStyle {
    SEAMLESS,
    BREATHING,
    FILM,
    LINE;

    fun next(): StitchSeamStyle = entries[(ordinal + 1) % entries.size]

    fun gapPx(spacing: Int): Int = when (this) {
        SEAMLESS -> 0
        BREATHING -> spacing
        FILM -> FILM_BAND_PX
        LINE -> LINE_BAND_PX
    }

    companion object {
        const val FILM_BAND_PX = 64
        const val LINE_BAND_PX = 12

        fun fromOrdinal(ordinal: Int): StitchSeamStyle =
            entries.getOrElse(ordinal) { BREATHING }
    }
}
