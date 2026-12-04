/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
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

package com.wanbaohe.draw.domain

import androidx.compose.runtime.Immutable
import com.shifenmiao.model.editor.BrushType
import com.t8rin.imagetoolbox.feature.draw.domain.DrawLineStyle
import com.t8rin.imagetoolbox.feature.draw.domain.DrawMode
import com.t8rin.imagetoolbox.feature.draw.domain.DrawPathMode
import com.wanbaohe.core.ui.widget.editor.DrawBrushCapabilities
import com.wanbaohe.core.ui.widget.editor.DrawBrushCategory

/**
 * 统一画笔选择模型：
 * - [Ink]: 与图片创作 / 图文卡片共用的 androidx.ink 低延迟笔刷（铅笔 / 钢笔 / 毛笔 / 荧光笔）
 * - [Plugin]: Draw 可插拔扩展笔刷策略（霓虹 / 隐私模糊 / 马赛克 / 自定义滤镜 / 斑点修复 / 文字 / 贴图）
 */
@Immutable
sealed interface DrawBrush {
    val id: String
    val category: DrawBrushCategory
    val capabilities: DrawBrushCapabilities

    @Immutable
    data class Ink(
        val brushType: BrushType,
    ) : DrawBrush {
        override val id: String = when (brushType) {
            BrushType.Pencil -> ID_INK_PENCIL
            BrushType.Pen -> ID_INK_PEN
            BrushType.Brush -> ID_INK_BRUSH
            BrushType.Marker -> ID_INK_HIGHLIGHTER
            BrushType.Eraser -> ID_ERASER
        }
        override val category: DrawBrushCategory = DrawBrushCategory.INK
        override val capabilities: DrawBrushCapabilities = DrawBrushCapabilities(
            supportsColor = true,
            supportsAlpha = true,
            supportsStrokeWidth = true,
            supportsSoftness = brushType != BrushType.Marker,
            supportsPathModes = true,
            supportsLineStyle = true,
            isAsyncEffect = false,
            strokeWidthRange = 2f..100f,
        )
    }

    @Immutable
    data class Plugin(
        val mode: DrawMode,
    ) : DrawBrush {
        override val id: String = when (mode) {
            is DrawMode.Neon -> ID_NEON
            is DrawMode.PathEffect.PrivacyBlur -> ID_PRIVACY_BLUR
            is DrawMode.PathEffect.Pixelation -> ID_PIXELATION
            is DrawMode.PathEffect.Custom -> ID_CUSTOM_FILTER
            is DrawMode.SpotHeal -> ID_SPOT_HEAL
            is DrawMode.Text -> ID_TEXT
            is DrawMode.Image -> ID_IMAGE_STAMP
            else -> ID_VECTOR_PATH
        }
        override val category: DrawBrushCategory = when (mode) {
            is DrawMode.PathEffect, is DrawMode.SpotHeal -> DrawBrushCategory.EFFECT
            is DrawMode.Neon, is DrawMode.Text, is DrawMode.Image -> DrawBrushCategory.CREATIVE
            else -> DrawBrushCategory.INK
        }
        override val capabilities: DrawBrushCapabilities = when (mode) {
            is DrawMode.Neon -> DrawBrushCapabilities(
                supportsColor = true,
                supportsAlpha = false,
                supportsStrokeWidth = true,
                supportsSoftness = true,
                supportsPathModes = true,
                supportsLineStyle = true,
            )

            is DrawMode.PathEffect -> DrawBrushCapabilities(
                supportsColor = false,
                supportsAlpha = false,
                supportsStrokeWidth = true,
                supportsSoftness = false,
                supportsPathModes = true,
                supportsLineStyle = false,
                isAsyncEffect = true,
            )

            is DrawMode.SpotHeal -> DrawBrushCapabilities(
                supportsColor = false,
                supportsAlpha = false,
                supportsStrokeWidth = true,
                supportsSoftness = false,
                supportsPathModes = true,
                supportsLineStyle = false,
                isAsyncEffect = true,
            )

            is DrawMode.Text -> DrawBrushCapabilities(
                supportsColor = true,
                supportsAlpha = true,
                supportsStrokeWidth = true,
                supportsSoftness = true,
                supportsPathModes = true,
                supportsLineStyle = false,
            )

            is DrawMode.Image -> DrawBrushCapabilities(
                supportsColor = false,
                supportsAlpha = true,
                supportsStrokeWidth = true,
                supportsSoftness = true,
                supportsPathModes = true,
                supportsLineStyle = false,
                strokeWidthRange = 10f..120f,
            )

            else -> DrawBrushCapabilities()
        }
    }

    /**
     * 当前是否直走原生 androidx.ink 硬件前缓冲输入管线。
     * 仅在基础 Ink 笔刷 + 自由路径 + 实线 + 无柔边时直走 Ink；
     * 一旦切换形状/箭头/喷枪/填充、虚线/波浪线型或柔边，自动平滑切到可插拔路径策略。
     */
    fun shouldUseNativeInk(
        isEraser: Boolean,
        pathMode: DrawPathMode,
        lineStyle: DrawLineStyle,
        softnessPt: Float,
    ): Boolean = this is Ink &&
        !isEraser &&
        pathMode is DrawPathMode.Free &&
        lineStyle is DrawLineStyle.None &&
        softnessPt <= 0.01f

    /** 当走路径/插件渲染时映射为底层 DrawMode */
    fun toEffectiveDrawMode(): DrawMode = when (this) {
        is Ink -> when (brushType) {
            BrushType.Marker -> DrawMode.Highlighter
            else -> DrawMode.Pen
        }

        is Plugin -> mode
    }

    companion object {
        const val ID_INK_PENCIL = "ink_pencil"
        const val ID_INK_PEN = "ink_pen"
        const val ID_INK_BRUSH = "ink_brush"
        const val ID_INK_HIGHLIGHTER = "ink_highlighter"
        const val ID_NEON = "plugin_neon"
        const val ID_PRIVACY_BLUR = "plugin_privacy_blur"
        const val ID_PIXELATION = "plugin_pixelation"
        const val ID_CUSTOM_FILTER = "plugin_custom_filter"
        const val ID_SPOT_HEAL = "plugin_spot_heal"
        const val ID_TEXT = "plugin_text"
        const val ID_IMAGE_STAMP = "plugin_image_stamp"
        const val ID_VECTOR_PATH = "plugin_vector_path"
        const val ID_ERASER = "plugin_eraser"

        fun strategyIdForInk(brushType: BrushType): String = when (brushType) {
            BrushType.Pencil -> ID_INK_PENCIL
            BrushType.Pen -> ID_INK_PEN
            BrushType.Brush -> ID_INK_BRUSH
            BrushType.Marker -> ID_INK_HIGHLIGHTER
            BrushType.Eraser -> ID_ERASER
        }

        fun strategyIdForMode(mode: DrawMode): String = when (mode) {
            is DrawMode.Neon -> ID_NEON
            is DrawMode.PathEffect.PrivacyBlur -> ID_PRIVACY_BLUR
            is DrawMode.PathEffect.Pixelation -> ID_PIXELATION
            is DrawMode.PathEffect.Custom -> ID_CUSTOM_FILTER
            is DrawMode.SpotHeal -> ID_SPOT_HEAL
            is DrawMode.Text -> ID_TEXT
            is DrawMode.Image -> ID_IMAGE_STAMP
            else -> ID_VECTOR_PATH
        }

        val inkPresets: List<Ink> by lazy {
            listOf(
                Ink(BrushType.Pen),
                Ink(BrushType.Pencil),
                Ink(BrushType.Brush),
                Ink(BrushType.Marker),
            )
        }

        val pluginPresets: List<Plugin> by lazy {
            listOf(
                Plugin(DrawMode.Neon),
                Plugin(DrawMode.PathEffect.PrivacyBlur()),
                Plugin(DrawMode.PathEffect.Pixelation()),
                Plugin(DrawMode.SpotHeal()),
                Plugin(DrawMode.Text()),
                Plugin(DrawMode.Image()),
                Plugin(DrawMode.PathEffect.Custom()),
            )
        }
    }
}
