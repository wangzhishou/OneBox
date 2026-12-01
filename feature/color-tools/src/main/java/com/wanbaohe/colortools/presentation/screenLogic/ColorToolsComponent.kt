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

package com.wanbaohe.colortools.presentation.screenLogic

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.colortools.domain.ColorPaletteService
import com.wanbaohe.colortools.domain.ColorSpaceConverter
import com.wanbaohe.colortools.domain.PaletteAddColorResult
import com.wanbaohe.colortools.domain.PaletteBatchAddResult
import com.wanbaohe.colortools.domain.PaletteCreateResult
import com.wanbaohe.colortools.domain.PaletteDeleteResult
import com.wanbaohe.colortools.domain.PaletteRenameResult
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.state.update
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.launch

class ColorToolsComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    /** 打开时落在哪个 tab，见 Screen.ColorTools.TAB_* */
    @Assisted val initialTab: Int,
    /** 深链直达时选中哪一组调色板（ColorPalette.id）；为空则沿用全局已选组 */
    @Assisted("initialPaletteId") val initialPaletteId: String?,
    /** 深链携带的初始颜色（十六进制）；为空则回退主题主色 */
    @Assisted("initialColor") val initialColor: String?,
    private val paletteService: ColorPaletteService,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _selectedColor: MutableState<Color> = mutableStateOf(
        ColorSpaceConverter.parseHexToColor(initialColor) ?: Color.Unspecified
    )
    val selectedColor: Color by _selectedColor

    fun updateSelectedColor(newColor: Color) {
        _selectedColor.update { newColor }
    }

    fun selectPalette(paletteId: String?) {
        componentScope.launch {
            paletteService.selectPalette(paletteId)
        }
    }

    fun createPalette(
        name: String,
        colors: List<Int> = emptyList(),
        onResult: (PaletteCreateResult) -> Unit = {}
    ) {
        componentScope.launch {
            val result = paletteService.createPalette(
                rawName = name,
                colors = colors,
                selectAfterCreate = true,
                actorType = ColorPaletteService.ACTOR_USER,
                source = ColorPaletteService.SOURCE_UI
            )
            onResult(result)
        }
    }

    fun renamePalette(
        paletteId: String,
        newName: String,
        onResult: (PaletteRenameResult) -> Unit = {}
    ) {
        componentScope.launch {
            val result = paletteService.renamePalette(
                paletteId = paletteId,
                rawName = newName,
                actorType = ColorPaletteService.ACTOR_USER,
                source = ColorPaletteService.SOURCE_UI
            )
            onResult(result)
        }
    }

    fun addColorToPalette(
        paletteId: String,
        argb: Int,
        onResult: (PaletteAddColorResult) -> Unit = {}
    ) {
        componentScope.launch {
            val result = paletteService.addColor(
                paletteId = paletteId,
                argb = argb,
                actorType = ColorPaletteService.ACTOR_USER,
                source = ColorPaletteService.SOURCE_UI
            )
            onResult(result)
        }
    }

    fun addColorsToPalette(
        paletteId: String,
        argbs: List<Int>,
        onResult: (PaletteBatchAddResult) -> Unit = {}
    ) {
        componentScope.launch {
            val result = paletteService.addColors(
                paletteId = paletteId,
                argbs = argbs,
                actorType = ColorPaletteService.ACTOR_USER,
                source = ColorPaletteService.SOURCE_UI
            )
            onResult(result)
        }
    }

    fun removeColorFromPalette(
        paletteId: String,
        argb: Int,
        onCompleted: () -> Unit = {}
    ) {
        componentScope.launch {
            paletteService.removeColor(
                paletteId = paletteId,
                argb = argb,
                actorType = ColorPaletteService.ACTOR_USER,
                source = ColorPaletteService.SOURCE_UI
            )
            onCompleted()
        }
    }

    fun deletePalette(
        paletteId: String,
        onResult: (PaletteDeleteResult) -> Unit = {}
    ) {
        componentScope.launch {
            val result = paletteService.deletePalette(
                id = paletteId,
                actorType = ColorPaletteService.ACTOR_USER,
                source = ColorPaletteService.SOURCE_UI
            )
            onResult(result)
        }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
            initialTab: Int,
            @Assisted("initialPaletteId") initialPaletteId: String?,
            @Assisted("initialColor") initialColor: String?,
        ): ColorToolsComponent
    }
}
