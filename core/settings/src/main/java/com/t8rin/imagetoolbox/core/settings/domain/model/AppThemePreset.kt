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

        /**
         * 「单色」两套主题共用的唯一色种子(primary / secondary / tertiary / surface 全填它)。
         *
         * 换色只改这一处。刻意选中低彩度的玉青: surface 也用同一个种子时,
         * Material 会把它当成中性调色板的种子, 彩度太高会把整页底色染成一片实色,
         * 文字对比度跟着掉; 这个彩度下页面仍是"带一点青的浅底", 卡片与页面分得开。
         */
        private const val MONO_SEED = 0xFF3E9C7E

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

        // ── 内置主题 ──

        /**
         * 默认主题「千色千面」(壁纸动态取色)。
         * 刻意不带玻璃透明: 首启要的是流畅, 玻璃是用户自己到主题设置里打开的加特效。
         * 其余内置预设保留各自的玻璃观感(卡片上有透明角标提示), 由用户主动点选。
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
         * 品牌紫 + 冰青，背景用极光（青绿光幕和紫罗兰），跟这两色是同一族。
         * 磨砂玻璃开、液态玻璃关，日夜跟随系统。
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

        // ── 预制主题 ──
        // 性能优先：液态玻璃仅「星野」开启，卡片阴影仅「朝晖」开启，其余预置全部关闭以保证滚动流畅。
        // 每套均拉开背景流光与主/辅/三级容器色相区分度，避免单色相糊成一片。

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
            gradientBackgroundStyle = GradientBackgroundStyle.SakuraMist,
            glassBaseAlpha = 0.74f,
            glassBorderAlpha = 0.42f,
            drawContainerShadows = false,
            isBuiltin = true,
        )

        val MintFresh = AppThemePreset(
            id = "builtin_mint_fresh",
            name = "薄荷苏打",
            colorTupleString = colorTuple(
                primary   = 0xFF0E9F8B,
                secondary = 0xFF3A7BD5,
                tertiary  = 0xFFE59A3C,
                surface   = 0xFFF3FBF9,
            ),
            nightMode = NightMode.Light,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = true,
            gradientBackgroundStyle = GradientBackgroundStyle.MintBreeze,
            glassBaseAlpha = 0.76f,
            glassBorderAlpha = 0.40f,
            drawContainerShadows = false,
            isBuiltin = true,
        )

        /** 暗色 + 磨砂，不叠加液态玻璃。冷靛星夜背景配钴蓝/冰青/星云紫，层次清晰。 */
        val StarryBlue = AppThemePreset(
            id = "builtin_starry_blue",
            name = "晨雾蓝",
            colorTupleString = colorTuple(
                primary   = 0xFF6B8AFF,
                secondary = 0xFF47C1D6,
                tertiary  = 0xFFB88CFF,
                surface   = 0xFFEEF2FF,
            ),
            nightMode = NightMode.Dark,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = true,
            gradientBackgroundStyle = GradientBackgroundStyle.StarryNight,
            glassBaseAlpha = 0.78f,
            glassBorderAlpha = 0.44f,
            drawContainerShadows = false,
            isBuiltin = true,
        )

        /** 只有磨砂，没有渐变，用来看一块平的灰底。 */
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
            isBuiltin = true,
        )

        val PureGlassGray = AppThemePreset(
            id = "builtin_pure_glass_gray",
            name = "烟雾灰",
            colorTupleString = colorTuple(
                primary   = 0xFF4B6B8A,
                secondary = 0xFF8C7A6B,
                tertiary  = 0xFF5D8A82,
                surface   = 0xFFF4F6F9,
            ),
            nightMode = NightMode.System,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = true,
            gradientBackgroundStyle = GradientBackgroundStyle.MorningMist,
            glassBaseAlpha = 0.76f,
            glassBorderAlpha = 0.42f,
            drawContainerShadows = false,
            isBuiltin = true,
        )

        val LavenderDream = AppThemePreset(
            id = "builtin_lavender_dream",
            name = "薰衣草田",
            colorTupleString = colorTuple(
                primary   = 0xFF7C5CD6,
                secondary = 0xFF4A90C8,
                tertiary  = 0xFFD97296,
                surface   = 0xFFF8F5FE,
            ),
            nightMode = NightMode.Light,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = true,
            gradientBackgroundStyle = GradientBackgroundStyle.Lavender,
            glassBaseAlpha = 0.74f,
            glassBorderAlpha = 0.42f,
            drawContainerShadows = false,
            isBuiltin = true,
        )

        val SunsetWarm = AppThemePreset(
            id = "builtin_sunset_warm",
            name = "焦糖拿铁",
            colorTupleString = colorTuple(
                primary   = 0xFFC46D3B,
                secondary = 0xFF4D808A,
                tertiary  = 0xFFC9647A,
                surface   = 0xFFFDF8F3,
            ),
            nightMode = NightMode.Light,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = true,
            gradientBackgroundStyle = GradientBackgroundStyle.WarmGlow,
            glassBaseAlpha = 0.76f,
            glassBorderAlpha = 0.42f,
            drawContainerShadows = false,
            isBuiltin = true,
        )

        /** 暗色 + 磨砂，深渊蓝青背景配明亮海青、宝石蓝与暖珊瑚金点缀。 */
        val OceanDeep = AppThemePreset(
            id = "builtin_ocean_deep",
            name = "深海秘境",
            colorTupleString = colorTuple(
                primary   = 0xFF1AA6B7,
                secondary = 0xFF5C8CE6,
                tertiary  = 0xFFE3A857,
                surface   = 0xFFE8F7FA,
            ),
            nightMode = NightMode.Dark,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = true,
            gradientBackgroundStyle = GradientBackgroundStyle.Ocean,
            glassBaseAlpha = 0.74f,
            glassBorderAlpha = 0.46f,
            drawContainerShadows = false,
            isBuiltin = true,
        )

        /**
         * 星野：夜色湖面壁纸，图在 R2 `themes/starfield-night.jpg`。
         * 网格渐变关掉，否则会盖住照片。液态玻璃叠在图上，描边拉高一点，卡片边才站得住。
         * 配色取湖面那道月光金、地平线的青和雪峰的冷灰；surface 仍用浅种子，暗色由 [NightMode.Dark] 生成。
         */
        const val STARFIELD_BACKGROUND_URL =
            "https://images.oneboxable.com/themes/starfield-night.jpg"

        val StarField = AppThemePreset(
            id = "builtin_starfield",
            name = "星野",
            colorTupleString = colorTuple(
                primary   = 0xFFC9A36E,
                secondary = 0xFF6E929C,
                tertiary  = 0xFFA8B7BC,
                surface   = 0xFFE7EBED,
            ),
            nightMode = NightMode.Dark,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = true,
            isMeshGradientBackgroundEnabled = false,
            gradientBackgroundStyle = GradientBackgroundStyle.StarryNight,
            glassBaseAlpha = 0.68f,
            glassBorderAlpha = 0.46f,
            customBackgroundImageUri = STARFIELD_BACKGROUND_URL,
            isBuiltin = true,
        )

        /**
         * 朝晖：清晨湖面壁纸，图在 R2 `themes/daybreak.jpg`。
         * 和星野一对，这张给浅色。网格渐变关掉，否则会盖住照片。
         * 配色取日出的暖光、雾蓝的山和很浅的天；照片偏亮，玻璃比星野稍实一点。
         */
        const val DAYBREAK_BACKGROUND_URL =
            "https://images.oneboxable.com/themes/daybreak.jpg"

        val Daybreak = AppThemePreset(
            id = "builtin_daybreak",
            name = "朝晖",
            colorTupleString = colorTuple(
                primary   = 0xFFD4A48A,
                secondary = 0xFF7E9AA3,
                tertiary  = 0xFFC5D0D2,
                surface   = 0xFFF3F6F7,
            ),
            nightMode = NightMode.Light,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = false,
            gradientBackgroundStyle = GradientBackgroundStyle.WarmGlow,
            glassBaseAlpha = 0.76f,
            glassBorderAlpha = 0.38f,
            drawContainerShadows = true,
            customBackgroundImageUri = DAYBREAK_BACKGROUND_URL,
            isBuiltin = true,
        )

        /**
         * 单色流光：四个主题色**完全相同**（primary = secondary = tertiary = surface），
         * 卡片走玻璃透明，整页铺一层跟随该色相的网格渐变。
         *
         * 单一色相下 a1/a2/a3/n1 四条调色板同源，Material 推导出的容器色天然落在同一色阶，
         * 不会再出现"这张卡偏蓝那张卡偏粉"的拼贴感；背景用 Ethereal（丝雾）——
         * 它在主色相 ±20°~22° 取邻近色，与单色主题同族，不会引入第二个色相。
         *
         * 与 [MonoPlain] 是一组对照：同色、同玻璃，唯一差别是有没有整页背景层。
         */
        val MonoAurora = AppThemePreset(
            id = "builtin_mono_aurora",
            name = "单色流光",
            colorTupleString = colorTuple(
                primary   = MONO_SEED,
                secondary = MONO_SEED,
                tertiary  = MONO_SEED,
                surface   = MONO_SEED,
            ),
            nightMode = NightMode.System,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = true,
            gradientBackgroundStyle = GradientBackgroundStyle.Ethereal,
            glassBaseAlpha = 0.62f,
            glassBorderAlpha = 0.42f,
            drawContainerShadows = false,
            isBuiltin = true,
        )

        /**
         * 单色素底：与 [MonoAurora] 同色、同玻璃，但**没有整页背景层**
         * （网格渐变关、不带自定义背景图）。
         *
         * 用来验证"卡片透明"在纯色底上的表现：此时玻璃描边按设计不画
         * （见 GlassModifier.effectiveGlassBorderAlpha），卡片只靠填充色的明度差与页面分开，
         * 所以底色覆盖率比有背景层的那一套略高一点，卡片才不至于糊进页面。
         */
        val MonoPlain = AppThemePreset(
            id = "builtin_mono_plain",
            name = "单色素底",
            colorTupleString = colorTuple(
                primary   = MONO_SEED,
                secondary = MONO_SEED,
                tertiary  = MONO_SEED,
                surface   = MONO_SEED,
            ),
            nightMode = NightMode.System,
            isGlassmorphismEnabled = true,
            isLiquidGlassEnabled = false,
            isMeshGradientBackgroundEnabled = false,
            gradientBackgroundStyle = GradientBackgroundStyle.Classic,
            glassBaseAlpha = 0.70f,
            drawContainerShadows = false,
            isBuiltin = true,
        )

        /** 所有内置主题（按展示顺序）。第一项千色千面固定不动。 */
        val builtinThemes: List<AppThemePreset> = listOf(
            Default,
            LogoTheme,
            StarField,
            Daybreak,
            SakuraPink,
            PureGlassGray,
            MintFresh,
            StarryBlue,
            PureGray,
            LavenderDream,
            SunsetWarm,
            OceanDeep,
            MonoAurora,
            MonoPlain,
        )
    }
}
