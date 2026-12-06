/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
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

package com.t8rin.imagetoolbox.core.settings.domain.model

import com.shifenmiao.model.theme.ThemeDefaults

/**
 * 主题预设 —— 将颜色方案 + 玻璃效果 + 背景风格 + 透明度基准值 + 日夜模式打包为一个可切换的完整"主题"。
 *
 * @param id                         唯一标识符
 * @param name                       显示名称（中文）
 * @param colorTupleString           四色元组字符串: "primary*secondary*tertiary*surface" (ARGB int)。
 * @param nightMode                  该主题预设绑定的日夜模式
 * @param isDynamicColors            是否使用壁纸动态取色（"千色千面"模式）
 * @param isGlassmorphismEnabled     是否开启玻璃透明（默认关闭：玻璃是重特效，
 *                                   默认给实心 M3 界面保流畅，需要的人在主题设置里主动开）
 * @param isLiquidGlassEnabled       是否开启液态玻璃
 * @param isMeshGradientBackgroundEnabled 是否开启渐变背景
 * @param gradientBackgroundStyle    渐变背景风格
 * @param glassBaseAlpha             玻璃特效透明度基准值 (0f..1f)，
 *                                   所有 GlassStyle 的 backgroundAlpha 按此基准缩放
 * @param glassBorderAlpha           玻璃描边可见度 (0f..1f)，0 隐藏，1 为完整强度，
 *                                   默认 [ThemeDefaults.DEFAULT_GLASS_BORDER_ALPHA]
 * @param drawContainerShadows       是否开启卡片柔和环境投影（随主题预设切换与保存）
 * @param cornerRadiusScale          组件圆角缩放 (0f 直角 ~ 2f 两倍圆角, 1f 为默认)。
 *                                   **随主题预设切换**: 之前它是全局外观设置, 切主题不会跟着变,
 *                                   只能记住"上次调的那个值"; 现在归入预设, 每个主题自带自己的圆角性格。
 *                                   历史主题(内置与已存的用户主题)一律默认 1f, 即标准圆角。
 * @param customBackgroundImageUri   自定义背景图片 URI（可为 null）
 * @param isBuiltin                  是否为内置主题（内置主题不可删除）
 */
data class AppThemePreset(
    val id: String,
    val name: String,
    val colorTupleString: String,
    val nightMode: NightMode = NightMode.System,
    val isDynamicColors: Boolean = false,
    val isGlassmorphismEnabled: Boolean = false,
    val isLiquidGlassEnabled: Boolean = false,
    val isMeshGradientBackgroundEnabled: Boolean = true,
    val gradientBackgroundStyle: GradientBackgroundStyle = GradientBackgroundStyle.Sunset,
    val glassBaseAlpha: Float = 1.0f,
    val customBackgroundImageUri: String? = null,
    val isBuiltin: Boolean = true,
    val glassBorderAlpha: Float = ThemeDefaults.DEFAULT_GLASS_BORDER_ALPHA,
    val drawContainerShadows: Boolean = false,
    val cornerRadiusScale: Float = DEFAULT_CORNER_RADIUS_SCALE,
) {
    companion object {

        /** 组件圆角缩放默认值(100%)。所有历史主题都落在这个值上。 */
        const val DEFAULT_CORNER_RADIUS_SCALE = 1f

        /** 组件圆角缩放下限(0% = 直角) */
        const val MIN_CORNER_RADIUS_SCALE = 0f

        /** 组件圆角缩放上限(200%) */
        const val MAX_CORNER_RADIUS_SCALE = 2f

        /** 锐紫单色种子：四色全同 #A63AE1，配 0% 直角与实心无背景。 */
        private const val SHARP_VIOLET_SEED = 0xFFA63AE1

        /** 云线主题壁纸（R2 `themes/cloud-pastel.webp`） */
        const val CLOUD_LINE_BACKGROUND_URL =
            "https://images.oneboxable.com/themes/cloud-pastel.webp"

        /** 昴星团主题壁纸（R2 `themes/nebula-purple.webp`） */
        const val PLEIADES_BACKGROUND_URL =
            "https://images.oneboxable.com/themes/nebula-purple.webp"

        /**
         * "自定义/未保存"哨兵 id —— 当实际生效的主题配置偏离任何已存预设时使用
         * (AI 工具直接改字段、旧版本预览草稿的 "__editing__" 残留)。
         * 选择器匹配不到该 id 时不高亮任何卡片, 语义上诚实。
         */
        const val CUSTOM_ID = "__custom__"

        /** 将 [colorTupleString] 拆分为 ARGB 颜色列表。 */
        fun parseColorTuple(colorTupleString: String): List<Int> {
            if (colorTupleString.isBlank()) return emptyList()
            return colorTupleString.split("*").mapNotNull { it.toIntOrNull() }
        }

        /**
         * 将 4 个 ARGB 十六进制颜色值转换为 colorTupleString。
         * 用法: `colorTuple(0xFFF2BED1, 0xFFFDCEDF, 0xFFF8E8EE, 0xFFF9F5F6)`
         * 比手写 `"-873775*-147233*-460562*-68874"` 直观得多。
         */
        private fun colorTuple(
            primary: Long,
            secondary: Long,
            tertiary: Long,
            surface: Long,
        ): String = listOf(primary.toInt(), secondary.toInt(), tertiary.toInt(), surface.toInt())
            .joinToString("*")

        // ── 精品内置主题（7 套，定位互不重叠）──

        /**
         * 1. 千色千面（默认主题，壁纸动态取色）。
         * 刻意不带玻璃透明与背景层，首启优先保证极速流畅。
         */
        val Default = AppThemePreset(
            id = "builtin_dynamic",
            name = "千色千面",
            colorTupleString = "",
            isDynamicColors = true,
            isGlassmorphismEnabled = false,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = false,
            gradientBackgroundStyle = GradientBackgroundStyle.Classic,
            glassBaseAlpha = 1.0f,
            isBuiltin = true,
        )

        /**
         * 2. 品牌色：紫青双色 + 极光流光 + 磨砂玻璃，日夜跟随系统。
         */
        val LogoTheme = AppThemePreset(
            id = "builtin_logo",
            name = "品牌色",
            colorTupleString = colorTuple(
                primary   = 0xFF8B88E8,
                secondary = 0xFF6BC4E8,
                tertiary  = 0xFFCDB8F0,
                surface   = 0xFFF4F6FB,
            ),
            nightMode = NightMode.System,
            isDynamicColors = false,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = true,
            gradientBackgroundStyle = GradientBackgroundStyle.Aurora,
            glassBaseAlpha = 0.80f,
            glassBorderAlpha = 0.38f,
            drawContainerShadows = false,
            isBuiltin = true,
        )

        /**
         * 3. 锐紫：四色全同 #A63AE1 + 0% 直角 + 实心无玻璃无背景，极简利落风格。
         */
        val SharpViolet = AppThemePreset(
            id = "builtin_sharp_violet",
            name = "锐紫",
            colorTupleString = colorTuple(
                primary   = SHARP_VIOLET_SEED,
                secondary = SHARP_VIOLET_SEED,
                tertiary  = SHARP_VIOLET_SEED,
                surface   = SHARP_VIOLET_SEED,
            ),
            nightMode = NightMode.System,
            isDynamicColors = false,
            isGlassmorphismEnabled = false,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = false,
            gradientBackgroundStyle = GradientBackgroundStyle.Classic,
            glassBaseAlpha = 1.0f,
            drawContainerShadows = false,
            cornerRadiusScale = 0f,
            isBuiltin = true,
        )

        /**
         * 4. 樱花粉：浅色暖调流光 + 磨砂玻璃 + 柔和微大圆角。
         */
        val SakuraPink = AppThemePreset(
            id = "builtin_sakura_pink",
            name = "樱花粉",
            colorTupleString = colorTuple(
                primary   = 0xFFD95B82,
                secondary = 0xFF4F9D8C,
                tertiary  = 0xFF7E6BC4,
                surface   = 0xFFFFF8FA,
            ),
            nightMode = NightMode.Light,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = true,
            gradientBackgroundStyle = GradientBackgroundStyle.MorningMist,
            glassBaseAlpha = 0.74f,
            glassBorderAlpha = 0.42f,
            drawContainerShadows = false,
            cornerRadiusScale = 1.15f,
            isBuiltin = true,
        )

        /**
         * 5. 云线：浅色粉蓝云朵壁纸 + 磨砂玻璃（网格渐变关闭以免遮挡壁纸）。
         */
        val CloudLine = AppThemePreset(
            id = "builtin_cloud_line",
            name = "云线",
            colorTupleString = colorTuple(
                primary   = 0xFFB7E3FB,
                secondary = 0xFFABE0FD,
                tertiary  = 0xFFB7CAFA,
                surface   = 0xFFE4C3EA,
            ),
            nightMode = NightMode.Light,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = false,
            gradientBackgroundStyle = GradientBackgroundStyle.MorningMist,
            glassBaseAlpha = 0.72f,
            glassBorderAlpha = 0.42f,
            drawContainerShadows = false,
            customBackgroundImageUri = CLOUD_LINE_BACKGROUND_URL,
            isBuiltin = true,
        )

        /**
         * 6. 昴星团：深空紫靛星云壁纸 + 磨砂玻璃（暗色模式，与「云线」成一浅一深一对）。
         */
        val Pleiades = AppThemePreset(
            id = "builtin_pleiades",
            name = "昴星团",
            colorTupleString = colorTuple(
                primary   = 0xFF443784,
                secondary = 0xFF322B71,
                tertiary  = 0xFF252266,
                surface   = 0xFF1C1B5A,
            ),
            nightMode = NightMode.Dark,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = false,
            gradientBackgroundStyle = GradientBackgroundStyle.StarryNight,
            glassBaseAlpha = 0.68f,
            glassBorderAlpha = 0.46f,
            drawContainerShadows = false,
            customBackgroundImageUri = PLEIADES_BACKGROUND_URL,
            isBuiltin = true,
        )

        /**
         * 7. 简约灰：中性素底磨砂（无渐变背景），适合偏好干净无干扰观感的用户。
         */
        val PureGray = AppThemePreset(
            id = "builtin_pure_gray",
            name = "简约灰",
            colorTupleString = colorTuple(
                primary   = 0xFF9E9E9E,
                secondary = 0xFFBDBDBD,
                tertiary  = 0xFFE0E0E0,
                surface   = 0xFFF5F5F5,
            ),
            nightMode = NightMode.System,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = false,
            gradientBackgroundStyle = GradientBackgroundStyle.Classic,
            glassBaseAlpha = 0.86f,
            drawContainerShadows = false,
            cornerRadiusScale = 0.85f,
            isBuiltin = true,
        )

        /** 所有内置主题（按展示顺序）。第一项千色千面固定不动。 */
        val builtinThemes: List<AppThemePreset> = listOf(
            Default,
            LogoTheme,
            SharpViolet,
            SakuraPink,
            CloudLine,
            Pleiades,
            PureGray,
        )
    }
}
