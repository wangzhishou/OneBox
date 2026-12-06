/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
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

package com.wanbaohe.core.ui.widget.glass

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults

/**
 * 顶栏选中标签、底栏选中胶囊、中间主按钮共用这一档。
 * 比内容卡的 Thin 厚两档，选中态才压得住；三处必须同档，否则明度和浓淡会岔开。
 */
val SelectedChromeStyle: GlassStyle = GlassStyle.Medium

/**
 * 选中底不走液态玻璃。液态镜片会把背后的网格渐变吸进来，
 * 加号正好压在蓝色光斑上时蓝色会顶满，和旁边的胶囊不再是同一明度、同一浓淡。
 * 先铺一层不透明的 surface，再叠同一档控件玻璃。
 */
@Composable
fun Modifier.glassSelectedChrome(
    shape: Shape,
    color: Color,
    style: GlassStyle = SelectedChromeStyle,
    borderWidth: Dp = 0.9.dp,
): Modifier = this
    .background(MaterialTheme.colorScheme.surface, shape)
    .glassMaterial(
        style = style,
        shape = shape,
        // 统一过 HCT 色阶：避免 Spec2025 / Fidelity 等高彩中明度 primaryContainer 压过内容卡
        color = TonalCardPaletteDefaults.tonedContainer(color),
        backgroundAlpha = glassSelectionBackgroundAlpha(style, selected = true),
        borderWidth = borderWidth,
        isLiquid = false,
        blurRadius = 0.dp,
        isControl = true,
    )

@Composable
fun Modifier.glassSelectionBackground(
    selected: Boolean,
    style: GlassStyle,
    shape: Shape,
    color: Color,
    borderWidth: Dp = 0.9.dp,
    enabled: Boolean = true,
): Modifier = glassControlStyle(
    style = style,
    backgroundAlpha = glassSelectionBackgroundAlpha(style, selected),
    shape = shape,
    color = color,
    borderWidth = borderWidth,
    enabled = enabled,
)

internal fun glassSelectionBackgroundAlpha(
    style: GlassStyle,
    selected: Boolean,
): Float = (style.backgroundAlpha + if (selected) 0.12f else 0.05f).coerceAtMost(1f)
