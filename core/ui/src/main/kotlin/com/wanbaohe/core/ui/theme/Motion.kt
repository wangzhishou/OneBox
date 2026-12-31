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

@file:Suppress("unused", "UNCHECKED_CAST")

package com.wanbaohe.core.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.material3.MotionScheme
import com.t8rin.imagetoolbox.core.domain.utils.cast


/**
 * M3 Expressive 兼容的纯物理弹簧动效方案（融合 Deslopify 弹性过冲与丝滑阻尼手感）：
 * - FastSpatial（分段滑块/开关/图标弹出）：damping 0.68f 带来清脆利落的微过冲回弹；
 * - DefaultSpatial（卡片/面板切换）：damping 0.78f 保持丝滑减速与自然落定；
 * - Effects（颜色/透明度）：临界阻尼（1.0f）避免色彩抖动，保证手势打断时的速度连续性。
 */
internal val CustomMotionScheme: MotionScheme = object : MotionScheme {
    val SpringDefaultSpatialDamping = 0.78f
    val SpringDefaultSpatialStiffness = 420.0f
    val SpringDefaultEffectsDamping = 1.0f
    val SpringDefaultEffectsStiffness = 1600.0f
    val SpringFastSpatialDamping = 0.68f
    val SpringFastSpatialStiffness = 640.0f
    val SpringFastEffectsDamping = 1.0f
    val SpringFastEffectsStiffness = 3800.0f
    val SpringSlowSpatialDamping = 0.84f
    val SpringSlowSpatialStiffness = 240.0f
    val SpringSlowEffectsDamping = 1.0f
    val SpringSlowEffectsStiffness = 800.0f

    private val defaultSpatialSpec =
        spring<Any>(
            dampingRatio = SpringDefaultSpatialDamping,
            stiffness = SpringDefaultSpatialStiffness
        )

    private val fastSpatialSpec =
        spring<Any>(
            dampingRatio = SpringFastSpatialDamping,
            stiffness = SpringFastSpatialStiffness
        )

    private val slowSpatialSpec =
        spring<Any>(
            dampingRatio = SpringSlowSpatialDamping,
            stiffness = SpringSlowSpatialStiffness
        )

    private val defaultEffectsSpec =
        spring<Any>(
            dampingRatio = SpringDefaultEffectsDamping,
            stiffness = SpringDefaultEffectsStiffness
        )

    private val fastEffectsSpec =
        spring<Any>(
            dampingRatio = SpringFastEffectsDamping,
            stiffness = SpringFastEffectsStiffness
        )

    private val slowEffectsSpec =
        spring<Any>(
            dampingRatio = SpringSlowEffectsDamping,
            stiffness = SpringSlowEffectsStiffness
        )

    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = defaultSpatialSpec.cast()

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = fastSpatialSpec.cast()

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = slowSpatialSpec.cast()

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = defaultEffectsSpec.cast()

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = fastEffectsSpec.cast()

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = slowEffectsSpec.cast()
}