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

package com.t8rin.imagetoolbox.feature.compare.presentation.components

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoAwesomeMosaic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTouchApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewColumn

sealed class CompareType(
    val id: String,
    val icon: ImageVector,
    @StringRes val title: Int
) {
    data object Slide : CompareType(
        id = "slide",
        icon = Icons.Outlined.LineCompare,
        title = R.string.slide
    )

    data object Lens : CompareType(
        id = "lens",
        icon = Icons.Outlined.LineSearch,
        title = com.t8rin.imagetoolbox.core.resources.R.string.ui_compare_stage_mode_lens
    )

    data object Tap : CompareType(
        id = "tap",
        icon = Icons.Outlined.LineTouchApp,
        title = R.string.toggle_tap
    )

    data object SideBySide : CompareType(
        id = "side_by_side",
        icon = Icons.Outlined.LineViewColumn,
        title = R.string.side_by_side
    )

    data object Transparency : CompareType(
        id = "transparency",
        icon = Icons.Outlined.LineMarkupLayers,
        title = R.string.transparency
    )

    data object PixelByPixel : CompareType(
        id = "pixel_by_pixel",
        icon = Icons.Outlined.LineAutoAwesomeMosaic,
        title = R.string.pixel_by_pixel
    )

    companion object {
        val entries by lazy {
            listOf(Slide, Lens, Tap, SideBySide, Transparency, PixelByPixel)
        }

        fun fromId(id: String): CompareType? = entries.firstOrNull { it.id == id }
    }
}
