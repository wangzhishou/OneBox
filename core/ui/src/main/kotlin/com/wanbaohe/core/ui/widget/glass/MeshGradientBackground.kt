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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.core.ui.widget.glass

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.MeshGradientPainter
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.core.graphics.ColorUtils
import coil3.compose.rememberAsyncImagePainter
import com.t8rin.imagetoolbox.core.settings.domain.model.GradientBackgroundStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState

@Composable
fun MeshGradientBackground(
    modifier: Modifier = Modifier,
    primaryAlpha: Float = 0.16f,
    tertiaryAlpha: Float = 0.20f,
    secondaryAlpha: Float = 0.14f,
    accentAlpha: Float = 0.08f,
    content: @Composable BoxScope.() -> Unit = { }
) {
    val settingsState = LocalSettingsState.current
    val scheme = MaterialTheme.colorScheme
    val surfaceColor = scheme.surface
    val shouldRenderMeshGradient = settingsState.isMeshGradientBackgroundEnabled
    val backgroundImageUri = settingsState.customBackgroundImageUri

    GlassBackdropFrame(
        modifier = modifier.fillMaxSize(),
        backdrop = {
            Box(
                Modifier
                    .matchParentSize()
                    .background(surfaceColor)
            ) {
                if (backgroundImageUri != null) {
                    Image(
                        painter = rememberAsyncImagePainter(model = backgroundImageUri),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                    val overlayAlpha = settingsState.customBackgroundOverlayAlpha
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(surfaceColor.copy(alpha = overlayAlpha))
                    )
                }

                if (shouldRenderMeshGradient) {
                    val style = settingsState.gradientBackgroundStyle
                    // 与 GlassMaterial 保持同一明暗判断口径，避免反转色或自定义深底色时前后台错位。
                    val isDark = surfaceColor.luminance() < 0.5f
                    val themePrimary = scheme.primary
                    val themeSecondary = scheme.secondary
                    val themeTertiary = scheme.tertiary
                    val primaryContainer = scheme.primaryContainer
                    val secondaryContainer = scheme.secondaryContainer
                    val tertiaryContainer = scheme.tertiaryContainer
                    val themeIntensity = (
                        (primaryAlpha + secondaryAlpha + tertiaryAlpha + accentAlpha) / 0.58f
                        ).coerceIn(0.8f, 1.25f)

                    val meshSpec = remember(
                        style,
                        isDark,
                        surfaceColor,
                        themePrimary,
                        themeSecondary,
                        themeTertiary,
                        primaryContainer,
                        secondaryContainer,
                        tertiaryContainer,
                        themeIntensity,
                    ) {
                        when (style) {
                            // 品牌色默认背景：保留原有的薄幕极光质感
                            GradientBackgroundStyle.Aurora -> auroraSpec(isDark = isDark)
                            GradientBackgroundStyle.Classic -> classicSilkSpec(
                                isDark = isDark,
                                surface = surfaceColor,
                                primary = themePrimary,
                                secondary = themeSecondary,
                                tertiary = themeTertiary,
                                primaryContainer = primaryContainer,
                                secondaryContainer = secondaryContainer,
                                tertiaryContainer = tertiaryContainer,
                            )
                            GradientBackgroundStyle.MorningMist -> morningMistSpec(
                                isDark = isDark,
                                surface = surfaceColor,
                                primary = themePrimary,
                                secondary = themeSecondary,
                                tertiary = themeTertiary,
                            )
                            GradientBackgroundStyle.Ethereal -> etherealSilkSpec(
                                isDark = isDark,
                                surface = surfaceColor,
                                primary = themePrimary,
                                secondary = themeSecondary,
                                tertiary = themeTertiary,
                                themeIntensity = themeIntensity,
                            )
                            else -> wallpaperMeshSpec(
                                style = style,
                                isDark = isDark,
                                surface = surfaceColor,
                            )
                        }
                    }
                    val meshPainter = remember(meshSpec) { meshSpec.toPainter() }
                    MeshGradientLayer(meshSpec, meshPainter)

                    // 顶部与底部极轻呼吸面纱：护住状态栏与底栏可读性，同时不把壁纸洗灰。
                    val veilBrush = remember(surfaceColor, isDark) {
                        Brush.verticalGradient(
                            0.0f to surfaceColor.copy(alpha = if (isDark) 0.12f else 0.10f),
                            0.24f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1.0f to surfaceColor.copy(alpha = if (isDark) 0.16f else 0.08f),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(veilBrush)
                    )
                }
            }
        },
        content = content,
    )
}

/**
 * 铺网格渐变。
 *
 * API 34 及以上交给平台的 Mesh API([MeshGradientPainter]);低版本自己铺三角网
 * (见 [MeshGradientSpec]):Compose 的回退实现会把顶点色乘成黑色,这里换白色 paint 画,
 * 颜色才是对的。
 */
@Composable
private fun MeshGradientLayer(spec: MeshGradientSpec, painter: MeshGradientPainter) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .paint(painter, contentScale = ContentScale.FillBounds)
        )
        return
    }
    val mesh = remember(spec) { spec.buildMesh() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                scale(size.width, size.height, pivot = Offset.Zero) {
                    with(mesh) { draw() }
                }
            }
    )
}

// ══════════════════════════════════════════════════════════════
//  Apple 壁纸风格雕塑感构图模板 (3×3 patch = 4×4 顶点)
//  核心原则：大尺度低频丝带/光晕 + 顺向连贯贝塞尔曲率 + Oklab 零脏色过渡
// ══════════════════════════════════════════════════════════════

private enum class WallpaperComposition {
    /** 对角丝绸流带：光带从右上斜拂过中左再收向右下，左上与左下留出清透呼吸感。 */
    SilkRibbon,
    /** 地平线光穹：上方沉静清透护住顶栏，中下方展开宽阔柔光弧带。 */
    HorizonArc,
    /** 非对称双光晕：右上主光晕与左下柔雾呼应，中央开阔通透。 */
    CornerHalo,
    /** 双重棱镜折浪：两条高通透流光波浪斜向交错，中间由珍珠亮脊隔开避免混脏。 */
    PrismFold,
    /** 静谧光涡：柔和流动的大气光场，深色下呈烟熏玻璃内发光感。 */
    VelvetFlow,
}

private fun compositionPositions(composition: WallpaperComposition): List<Offset> = when (composition) {
    WallpaperComposition.SilkRibbon -> listOf(
        Offset(0.00f, 0.00f), Offset(0.36f, 0.00f), Offset(0.72f, 0.00f), Offset(1.00f, 0.00f),
        Offset(0.00f, 0.30f), Offset(0.26f, 0.27f), Offset(0.66f, 0.34f), Offset(1.00f, 0.32f),
        Offset(0.00f, 0.66f), Offset(0.38f, 0.63f), Offset(0.76f, 0.69f), Offset(1.00f, 0.67f),
        Offset(0.00f, 1.00f), Offset(0.32f, 1.00f), Offset(0.68f, 1.00f), Offset(1.00f, 1.00f),
    )
    WallpaperComposition.HorizonArc -> listOf(
        Offset(0.00f, 0.00f), Offset(0.34f, 0.00f), Offset(0.68f, 0.00f), Offset(1.00f, 0.00f),
        Offset(0.00f, 0.35f), Offset(0.33f, 0.30f), Offset(0.67f, 0.31f), Offset(1.00f, 0.36f),
        Offset(0.00f, 0.68f), Offset(0.32f, 0.62f), Offset(0.68f, 0.64f), Offset(1.00f, 0.70f),
        Offset(0.00f, 1.00f), Offset(0.35f, 1.00f), Offset(0.66f, 1.00f), Offset(1.00f, 1.00f),
    )
    WallpaperComposition.CornerHalo -> listOf(
        Offset(0.00f, 0.00f), Offset(0.38f, 0.00f), Offset(0.70f, 0.00f), Offset(1.00f, 0.00f),
        Offset(0.00f, 0.34f), Offset(0.34f, 0.36f), Offset(0.72f, 0.28f), Offset(1.00f, 0.32f),
        Offset(0.00f, 0.66f), Offset(0.28f, 0.71f), Offset(0.66f, 0.65f), Offset(1.00f, 0.68f),
        Offset(0.00f, 1.00f), Offset(0.30f, 1.00f), Offset(0.66f, 1.00f), Offset(1.00f, 1.00f),
    )
    WallpaperComposition.PrismFold -> listOf(
        Offset(0.00f, 0.00f), Offset(0.32f, 0.00f), Offset(0.66f, 0.00f), Offset(1.00f, 0.00f),
        Offset(0.00f, 0.31f), Offset(0.28f, 0.25f), Offset(0.64f, 0.36f), Offset(1.00f, 0.29f),
        Offset(0.00f, 0.67f), Offset(0.36f, 0.72f), Offset(0.72f, 0.61f), Offset(1.00f, 0.69f),
        Offset(0.00f, 1.00f), Offset(0.34f, 1.00f), Offset(0.68f, 1.00f), Offset(1.00f, 1.00f),
    )
    WallpaperComposition.VelvetFlow -> listOf(
        Offset(0.00f, 0.00f), Offset(0.35f, 0.00f), Offset(0.70f, 0.00f), Offset(1.00f, 0.00f),
        Offset(0.00f, 0.33f), Offset(0.30f, 0.37f), Offset(0.68f, 0.29f), Offset(1.00f, 0.35f),
        Offset(0.00f, 0.68f), Offset(0.35f, 0.62f), Offset(0.71f, 0.71f), Offset(1.00f, 0.66f),
        Offset(0.00f, 1.00f), Offset(0.33f, 1.00f), Offset(0.67f, 1.00f), Offset(1.00f, 1.00f),
    )
}

/**
 * 构建 3×3 雕塑感壁纸网格。
 * 内部顶点使用顺向连贯的微曲切线（不再奇偶翻转造成搓衣板波纹），让色带呈丝绸/玻璃折射感。
 */
private fun sculptedWallpaperSpec(
    composition: WallpaperComposition,
    colors: List<Color>,
    bendX: Float = 0.036f,
    bendY: Float = -0.028f,
): MeshGradientSpec {
    val rows = 3
    val columns = 3
    val vertexRows = rows + 1
    val vertexColumns = columns + 1
    val positions = compositionPositions(composition)
    val rightTangents = MutableList(positions.size) { Offset.Unspecified }
    val bottomTangents = MutableList(positions.size) { Offset.Unspecified }

    for (row in 1 until vertexRows - 1) {
        for (column in 1 until vertexColumns - 1) {
            val index = row * vertexColumns + column
            val rightEdge = positions[index + 1] - positions[index]
            val bottomEdge = positions[index + vertexColumns] - positions[index]
            // 同一行保持同向弧度，形成宽阔丝绸折面而非锯齿抖动。
            val rowWave = if (row == 1) 1f else -0.75f
            rightTangents[index] = Offset(
                x = rightEdge.x / 3f,
                y = rightEdge.y / 3f + bendY * rowWave,
            )
            bottomTangents[index] = Offset(
                x = bottomEdge.x / 3f + bendX * rowWave,
                y = bottomEdge.y / 3f,
            )
        }
    }
    return MeshGradientSpec(
        rows = rows,
        columns = columns,
        positions = positions,
        colors = colors,
        rightTangents = rightTangents,
        bottomTangents = bottomTangents,
    )
}

// ══════════════════════════════════════════════════════════════
//  品牌色保留款：Aurora（极光薄幕）
// ══════════════════════════════════════════════════════════════

private fun auroraSpec(isDark: Boolean): MeshGradientSpec {
    val rows = 6
    val columns = 3
    val vertexRows = rows + 1
    val vertexColumns = columns + 1
    val hues = listOf(158f, 292f, 174f, 318f, 188f, 274f)
    val salt = GradientBackgroundStyle.Aurora.ordinal2
    val baseSaturation = if (isDark) 0.28f else 0.22f
    val baseLightness = if (isDark) 0.20f else 0.86f
    val alpha = if (isDark) 0.58f else 0.46f

    val positions = List(vertexRows * vertexColumns) { index ->
        val row = index / vertexColumns
        val col = index % vertexColumns
        Offset(
            x = auroraEdgeOrJitter(col, vertexColumns, salt, row),
            y = auroraEdgeOrJitter(row, vertexRows, salt * 3, col),
        )
    }
    val colors = List(vertexRows * vertexColumns) { index ->
        val row = index / vertexColumns
        val col = index % vertexColumns
        val hue = hues[(row * 2 + col + salt) % hues.size]
        val deep = row % 2 == 0
        val colNudge = if (col % 2 == 0) 0.06f else 0f
        val sat = baseSaturation + (if (deep) 0.10f else -0.10f) + colNudge
        val light = baseLightness + (if (deep) -0.08f else 0.08f)
        airyColor(
            hue = hue,
            saturation = sat,
            lightness = light,
            isDark = isDark,
            darkLuminanceCeiling = 0.30f,
            alpha = alpha,
        )
    }
    return legacyFlowSpec(
        rows = rows,
        columns = columns,
        positions = positions,
        colors = colors,
        flow = 0.20f,
        salt = salt,
    )
}

// ══════════════════════════════════════════════════════════════
//  主题跟随系列：Classic（主题丝光）、MorningMist（极简晨雾）、Ethereal（丝雾）
// ══════════════════════════════════════════════════════════════

/**
 * 经典主题丝光：不再直接把深色 primary/secondary 裸铺到白底上（容易出现脏灰斑块），
 * 而是提取当前 ColorScheme 的三组色相，在浅色下生成高明度珍珠丝光，在深色下生成
 * 丝绒暗底 + 主题内发光流带，像为当前自定义配色量身定制的苹果系统壁纸。
 */
private fun classicSilkSpec(
    isDark: Boolean,
    surface: Color,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    primaryContainer: Color,
    secondaryContainer: Color,
    tertiaryContainer: Color,
): MeshGradientSpec {
    val pHue = primary.stableHue()
    val sHue = secondary.stableHue().takeIf { hueDistance(pHue, it) > 14f }
        ?: ((pHue + 26f) % 360f)
    val tHue = tertiary.stableHue().takeIf { hueDistance(pHue, it) > 18f }
        ?: ((pHue - 34f + 360f) % 360f)

    val colors = if (isDark) {
        val canvas = lerp(surface, airyColor(pHue, 0.22f, 0.06f, isDark = true, darkLuminanceCeiling = 0.09f), 0.55f)
        val deepVelvet = airyColor(sHue, 0.26f, 0.09f, isDark = true, darkLuminanceCeiling = 0.13f)
        val primaryGlow = lerp(
            airyColor(pHue, 0.54f, 0.28f, isDark = true, darkLuminanceCeiling = 0.34f),
            primaryContainer,
            0.22f,
        )
        val secondaryGlow = lerp(
            airyColor(sHue, 0.44f, 0.22f, isDark = true, darkLuminanceCeiling = 0.28f),
            secondaryContainer,
            0.18f,
        )
        val tertiaryGlow = lerp(
            airyColor(tHue, 0.52f, 0.30f, isDark = true, darkLuminanceCeiling = 0.36f),
            tertiaryContainer,
            0.22f,
        )
        val crest = lerp(primaryGlow, tertiaryGlow, 0.45f)
        listOf(
            canvas,       deepVelvet,    tertiaryGlow,  lerp(canvas, tertiaryGlow, 0.55f),
            deepVelvet,   primaryGlow,   crest,         secondaryGlow,
            secondaryGlow,lerp(primaryGlow, deepVelvet, 0.45f), primaryGlow, deepVelvet,
            canvas,       deepVelvet,    secondaryGlow, canvas,
        )
    } else {
        // 浅色下全程保持高明度珍珠底 + 通透主题丝带，杜绝暗灰脏块。
        val pearl = lerp(surface, Color.White, 0.52f)
        val softMist = lerp(pearl, primaryContainer, 0.36f)
        val primarySilk = lerp(
            airyColor(pHue, 0.46f, 0.87f, isDark = false),
            primaryContainer,
            0.40f,
        )
        val secondarySilk = lerp(
            airyColor(sHue, 0.36f, 0.90f, isDark = false),
            secondaryContainer,
            0.35f,
        )
        val tertiarySilk = lerp(
            airyColor(tHue, 0.48f, 0.88f, isDark = false),
            tertiaryContainer,
            0.38f,
        )
        val brightBridge = lerp(pearl, tertiarySilk, 0.38f)
        listOf(
            pearl,         softMist,      tertiarySilk,  lerp(pearl, tertiarySilk, 0.72f),
            softMist,      primarySilk,   brightBridge,  secondarySilk,
            secondarySilk, pearl,         primarySilk,   softMist,
            pearl,         softMist,      tertiarySilk,  pearl,
        )
    }
    return sculptedWallpaperSpec(
        composition = WallpaperComposition.SilkRibbon,
        colors = colors,
        bendX = 0.040f,
        bendY = -0.032f,
    )
}

/**
 * 极简晨雾：苹果 Studio 级极简珍珠光场。
 * 浅色下保持 ~94% 以上清透冷暖雾白，仅在右上与左下留一抹克制的日光主题晕；
 * 深色下为沉静墨雾与右上柔和微光。
 */
private fun morningMistSpec(
    isDark: Boolean,
    surface: Color,
    primary: Color,
    secondary: Color,
    tertiary: Color,
): MeshGradientSpec {
    val pHue = primary.stableHue()
    val sHue = secondary.stableHue()
    val tHue = tertiary.stableHue()

    val colors = if (isDark) {
        val obsidian = lerp(surface, Color(0xFF07090F), 0.45f)
        val coolMist = airyColor(pHue, 0.20f, 0.11f, isDark = true, darkLuminanceCeiling = 0.14f)
        val halo = airyColor(tHue, 0.34f, 0.20f, isDark = true, darkLuminanceCeiling = 0.24f)
        val softBloom = airyColor(sHue, 0.26f, 0.15f, isDark = true, darkLuminanceCeiling = 0.18f)
        listOf(
            obsidian,  coolMist,  lerp(coolMist, halo, 0.65f), halo,
            obsidian,  obsidian,  coolMist,                    lerp(coolMist, halo, 0.50f),
            softBloom, coolMist,  obsidian,                    obsidian,
            lerp(obsidian, softBloom, 0.60f), obsidian, obsidian, obsidian,
        )
    } else {
        val pearl = lerp(surface, Color.White, 0.58f)
        val airyTint = lerp(pearl, airyColor(pHue, 0.14f, 0.93f, isDark = false), 0.45f)
        val topRightHalo = lerp(pearl, airyColor(tHue, 0.28f, 0.90f, isDark = false), 0.52f)
        val lowerLeftMist = lerp(pearl, airyColor(sHue, 0.22f, 0.91f, isDark = false), 0.44f)
        listOf(
            pearl,          airyTint,       lerp(airyTint, topRightHalo, 0.60f), topRightHalo,
            pearl,          pearl,          airyTint,                            lerp(pearl, topRightHalo, 0.55f),
            lowerLeftMist,  airyTint,       pearl,                               pearl,
            lerp(pearl, lowerLeftMist, 0.65f), pearl, pearl,                     pearl,
        )
    }
    return sculptedWallpaperSpec(
        composition = WallpaperComposition.CornerHalo,
        colors = colors,
        bendX = 0.026f,
        bendY = -0.022f,
    )
}

/**
 * 丝雾：跟随当前主题色的邻近色薄纱，半透明叠加在 surface 之上，存在感介于晨雾与经典之间。
 */
private fun etherealSilkSpec(
    isDark: Boolean,
    surface: Color,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    themeIntensity: Float,
): MeshGradientSpec {
    val baseHue = primary.stableHue()
    val warmNeighbor = (baseHue + 20f) % 360f
    val coolNeighbor = (baseHue - 22f + 360f) % 360f
    val secHue = secondary.stableHue().takeIf { hueDistance(baseHue, it) <= 45f } ?: warmNeighbor
    val terHue = tertiary.stableHue().takeIf { hueDistance(baseHue, it) <= 55f } ?: coolNeighbor
    val satScale = themeIntensity.coerceIn(0.85f, 1.15f)

    val colors = if (isDark) {
        val base = lerp(surface, Color(0xFF0A0C14), 0.35f)
        val veilA = airyColor(baseHue, 0.34f * satScale, 0.20f, isDark = true, darkLuminanceCeiling = 0.24f, alpha = 0.72f)
        val veilB = airyColor(secHue, 0.28f * satScale, 0.16f, isDark = true, darkLuminanceCeiling = 0.20f, alpha = 0.65f)
        val veilC = airyColor(terHue, 0.36f * satScale, 0.22f, isDark = true, darkLuminanceCeiling = 0.26f, alpha = 0.74f)
        listOf(
            base,  veilB, veilC, base,
            veilB, veilA, veilB, veilC,
            veilA, base,  veilA, veilB,
            base,  veilB, base,  base,
        )
    } else {
        val base = surface.copy(alpha = 0.15f)
        val veilA = airyColor(baseHue, 0.32f * satScale, 0.87f, isDark = false, alpha = 0.52f)
        val veilB = airyColor(secHue, 0.26f * satScale, 0.90f, isDark = false, alpha = 0.44f)
        val veilC = airyColor(terHue, 0.34f * satScale, 0.88f, isDark = false, alpha = 0.54f)
        listOf(
            base,  veilB, veilC, base,
            veilB, veilA, veilB, veilC,
            veilA, base,  veilA, veilB,
            base,  veilB, base,  base,
        )
    }
    return sculptedWallpaperSpec(
        composition = WallpaperComposition.VelvetFlow,
        colors = colors,
        bendX = 0.032f,
        bendY = -0.024f,
    )
}

// ══════════════════════════════════════════════════════════════
//  精调 Apple 壁纸色盘：9 套独立风格（浅/深双模式独立调色）
// ══════════════════════════════════════════════════════════════

private fun wallpaperMeshSpec(
    style: GradientBackgroundStyle,
    isDark: Boolean,
    surface: Color,
): MeshGradientSpec = when (style) {
    // 深海：macOS Catalina / Pacific Glass —— 浅色冰川海蓝与海沫白；深色深渊藏青与生物荧光青
    GradientBackgroundStyle.Ocean -> {
        val colors = if (isDark) {
            val abyss = Color(0xFF06111F)
            val deepNavy = Color(0xFF0B2240)
            val sapphire = Color(0xFF123B6D)
            val cyanGlow = Color(0xFF0F6482)
            val aquaCrest = Color(0xFF1D899E)
            listOf(
                abyss,    deepNavy,  deepNavy,  abyss,
                deepNavy, sapphire,  cyanGlow,  deepNavy,
                sapphire, aquaCrest, cyanGlow,  sapphire,
                abyss,    deepNavy,  sapphire,  abyss,
            )
        } else {
            val foam = lerp(surface, Color(0xFFF3FAFD), 0.65f)
            val iceSky = Color(0xFFDDF3FC)
            val glacialAqua = Color(0xFFB5E8FA)
            val cerulean = Color(0xFFC2DDFC)
            val turquoiseMist = Color(0xFFA8E6E8)
            listOf(
                foam,        iceSky,        cerulean,      foam,
                iceSky,      glacialAqua,   cerulean,      iceSky,
                cerulean,    turquoiseMist, glacialAqua,   iceSky,
                foam,        iceSky,        cerulean,      foam,
            )
        }
        sculptedWallpaperSpec(WallpaperComposition.HorizonArc, colors, bendX = 0.038f, bendY = -0.030f)
    }

    // 日落：macOS Monterey / Ventura Golden Hour —— 暖杏、柔玫与暮紫通过珍珠粉桥接，绝不混出脏褐
    GradientBackgroundStyle.Sunset -> {
        val colors = if (isDark) {
            val twilight = Color(0xFF120D1F)
            val plum = Color(0xFF2B183D)
            val roseEmber = Color(0xFF6B2847)
            val warmAmber = Color(0xFF8C462A)
            val goldenDusk = Color(0xFF7A3832)
            listOf(
                twilight,   plum,       plum,       twilight,
                plum,       roseEmber,  goldenDusk, plum,
                roseEmber,  warmAmber,  roseEmber,  plum,
                twilight,   goldenDusk, plum,       twilight,
            )
        } else {
            val pearlSky = lerp(surface, Color(0xFFFDF8F7), 0.62f)
            val duskLilac = Color(0xFFE7E2FB)
            val blushRose = Color(0xFFFCD9E2)
            val apricotGlow = Color(0xFFFFDEC2)
            val coralSilk = Color(0xFFFFCEBF)
            listOf(
                pearlSky,    duskLilac,   duskLilac,   pearlSky,
                duskLilac,   blushRose,   apricotGlow, blushRose,
                blushRose,   coralSilk,   apricotGlow, pearlSky,
                pearlSky,    apricotGlow, blushRose,   pearlSky,
            )
        }
        sculptedWallpaperSpec(WallpaperComposition.HorizonArc, colors, bendX = 0.042f, bendY = -0.030f)
    }

    // 樱花雾：Apple Spring Blossom —— 瓷白底上轻盈的樱花瓣粉、蜜桃柔光与一缕春丁香
    GradientBackgroundStyle.SakuraMist -> {
        val colors = if (isDark) {
            val nightPlum = Color(0xFF170E16)
            val mauveShadow = Color(0xFF2E1A2E)
            val roseQuartz = Color(0xFF5E2B45)
            val orchidMist = Color(0xFF43264F)
            val peachBlush = Color(0xFF5C313A)
            listOf(
                nightPlum,   mauveShadow, roseQuartz,  nightPlum,
                mauveShadow, roseQuartz,  peachBlush,  orchidMist,
                orchidMist,  mauveShadow, roseQuartz,  mauveShadow,
                nightPlum,   orchidMist,  mauveShadow, nightPlum,
            )
        } else {
            val porcelain = lerp(surface, Color(0xFFFDF9FA), 0.68f)
            val sakuraPetal = Color(0xFFFCD9E5)
            val peachSilk = Color(0xFFFEE5DD)
            val springLilac = Color(0xFFEDE3FB)
            val softBlush = Color(0xFFFCE9F0)
            listOf(
                porcelain,   softBlush,   sakuraPetal, porcelain,
                softBlush,   sakuraPetal, peachSilk,   springLilac,
                springLilac, porcelain,   sakuraPetal, softBlush,
                porcelain,   softBlush,   peachSilk,   porcelain,
            )
        }
        sculptedWallpaperSpec(WallpaperComposition.SilkRibbon, colors, bendX = 0.036f, bendY = -0.026f)
    }

    // 薄荷苏打：Apple Jade / Mint Dew —— 霜白底上清透海薄荷、冰川水蓝与日光嫩玉
    GradientBackgroundStyle.MintBreeze -> {
        val colors = if (isDark) {
            val obsidianJade = Color(0xFF071614)
            val deepPine = Color(0xFF0D2E29)
            val mintGlow = Color(0xFF155C50)
            val aquaMist = Color(0xFF134863)
            val jadeCrest = Color(0xFF1E6E58)
            listOf(
                obsidianJade, deepPine,  aquaMist,  obsidianJade,
                deepPine,     mintGlow,  jadeCrest, aquaMist,
                aquaMist,     deepPine,  mintGlow,  deepPine,
                obsidianJade, deepPine,  aquaMist,  obsidianJade,
            )
        } else {
            val frost = lerp(surface, Color(0xFFF4FBF9), 0.65f)
            val seaMint = Color(0xFFC5F2E4)
            val sodaAqua = Color(0xFFC9ECFC)
            val sunlitJade = Color(0xFFDDF6D8)
            val softDew = Color(0xFFE4F7F2)
            listOf(
                frost,      softDew,    sodaAqua,   frost,
                softDew,    seaMint,    sunlitJade, sodaAqua,
                sodaAqua,   frost,      seaMint,    softDew,
                frost,      sunlitJade, softDew,    frost,
            )
        }
        sculptedWallpaperSpec(WallpaperComposition.SilkRibbon, colors, bendX = 0.040f, bendY = -0.030f)
    }

    // 午夜星河：iPhone Pro Midnight —— 浅色为月光银靛与冰雾紫（不再灰黑）；深色为深邃星夜靛与星云紫
    GradientBackgroundStyle.StarryNight -> {
        val colors = if (isDark) {
            val midnight = Color(0xFF070A17)
            val deepIndigo = Color(0xFF131D42)
            val cobaltGlow = Color(0xFF1F3678)
            val nebulaViolet = Color(0xFF3A276E)
            val starlightBlue = Color(0xFF1B4573)
            listOf(
                midnight,     deepIndigo,    nebulaViolet, midnight,
                deepIndigo,   cobaltGlow,    nebulaViolet, starlightBlue,
                starlightBlue,deepIndigo,    cobaltGlow,   deepIndigo,
                midnight,     starlightBlue, deepIndigo,   midnight,
            )
        } else {
            val moonlight = lerp(surface, Color(0xFFF4F6FC), 0.65f)
            val silverMist = Color(0xFFE3E8FA)
            val periwinkle = Color(0xFFC9D5FC)
            val irisViolet = Color(0xFFDCD2FC)
            val iceBlue = Color(0xFFCBE4FC)
            listOf(
                moonlight,  silverMist,  irisViolet, moonlight,
                silverMist, periwinkle,  irisViolet, iceBlue,
                iceBlue,    moonlight,   periwinkle, silverMist,
                moonlight,  iceBlue,     silverMist, moonlight,
            )
        }
        sculptedWallpaperSpec(WallpaperComposition.VelvetFlow, colors, bendX = 0.038f, bendY = -0.028f)
    }

    // 薰衣草田：iPhone Purple Silk —— 珍珠丁香底上紫藤与长春花蓝的柔润光晕
    GradientBackgroundStyle.Lavender -> {
        val colors = if (isDark) {
            val royalObsidian = Color(0xFF0E0A1B)
            val deepViolet = Color(0xFF231742)
            val amethyst = Color(0xFF462B7A)
            val orchidGlow = Color(0xFF5E3173)
            val indigoMist = Color(0xFF2C2663)
            listOf(
                royalObsidian, deepViolet,  amethyst,    orchidGlow,
                royalObsidian, indigoMist,  amethyst,    deepViolet,
                indigoMist,    amethyst,    deepViolet,  royalObsidian,
                deepViolet,    indigoMist,  royalObsidian, royalObsidian,
            )
        } else {
            val pearlLilac = lerp(surface, Color(0xFFF9F6FE), 0.65f)
            val softWisteria = Color(0xFFE5DBFC)
            val lavenderSilk = Color(0xFFD7C8FC)
            val orchidBlush = Color(0xFFF0D7F7)
            val airyPeriwinkle = Color(0xFFD3DCFD)
            listOf(
                pearlLilac,     softWisteria,   lavenderSilk,   orchidBlush,
                pearlLilac,     airyPeriwinkle, lavenderSilk,   softWisteria,
                airyPeriwinkle, softWisteria,   pearlLilac,     pearlLilac,
                softWisteria,   pearlLilac,     pearlLilac,     pearlLilac,
            )
        }
        sculptedWallpaperSpec(WallpaperComposition.CornerHalo, colors, bendX = 0.034f, bendY = -0.026f)
    }

    // 焦糖余晖：iPhone Pro Desert Titanium —— 温润象牙白、香槟金、蜂蜜杏与柔沙玫瑰
    GradientBackgroundStyle.WarmGlow -> {
        val colors = if (isDark) {
            val espresso = Color(0xFF16100C)
            val roastedUmber = Color(0xFF2E1E15)
            val amberCaramel = Color(0xFF663E22)
            val warmCopper = Color(0xFF5C2F23)
            val honeyBronze = Color(0xFF734C2C)
            listOf(
                espresso,     roastedUmber, warmCopper,   espresso,
                roastedUmber, amberCaramel, honeyBronze,  roastedUmber,
                warmCopper,   honeyBronze,  amberCaramel, roastedUmber,
                espresso,     roastedUmber, warmCopper,   espresso,
            )
        } else {
            val warmIvory = lerp(surface, Color(0xFFFDF9F4), 0.65f)
            val champagne = Color(0xFFFAECDA)
            val honeyApricot = Color(0xFFF8D8BA)
            val desertRose = Color(0xFFF5DBD4)
            val sunlitSand = Color(0xFFF7E2C6)
            listOf(
                warmIvory,   champagne,    desertRose,   warmIvory,
                champagne,   honeyApricot, sunlitSand,   champagne,
                desertRose,  warmIvory,    honeyApricot, champagne,
                warmIvory,   champagne,    sunlitSand,   warmIvory,
            )
        }
        sculptedWallpaperSpec(WallpaperComposition.SilkRibbon, colors, bendX = 0.036f, bendY = -0.028f)
    }

    // 电子梦境：Apple Vision / Pro Display XDR 虹彩玻璃 —— 清脆电青、品红与电光紫，由亮脊分隔不脏不噪
    GradientBackgroundStyle.NeonCyber -> {
        val colors = if (isDark) {
            val spaceBlack = Color(0xFF080714)
            val cyberIndigo = Color(0xFF1B1545)
            val electricCyan = Color(0xFF0E6A85)
            val neonViolet = Color(0xFF4D228A)
            val laserMagenta = Color(0xFF7D2169)
            listOf(
                spaceBlack,   cyberIndigo,  electricCyan, spaceBlack,
                cyberIndigo,  neonViolet,   electricCyan, cyberIndigo,
                laserMagenta, neonViolet,   cyberIndigo,  laserMagenta,
                spaceBlack,   laserMagenta, cyberIndigo,  spaceBlack,
            )
        } else {
            val frostWhite = lerp(surface, Color(0xFFF5F7FE), 0.62f)
            val cyberCyan = Color(0xFFB3F0FC)
            val irisGlow = Color(0xFFC9CCFF)
            val orchidPink = Color(0xFFF6C8FA)
            val pearlRidge = Color(0xFFEEF2FF)
            listOf(
                frostWhite,  pearlRidge,  cyberCyan,   frostWhite,
                pearlRidge,  irisGlow,    cyberCyan,   pearlRidge,
                orchidPink,  irisGlow,    pearlRidge,  orchidPink,
                frostWhite,  orchidPink,  irisGlow,    frostWhite,
            )
        }
        sculptedWallpaperSpec(WallpaperComposition.PrismFold, colors, bendX = 0.046f, bendY = -0.036f)
    }

    // 流光溢彩：Apple iMac / iOS Liquid Prism —— 冰蓝→薰衣草→珊瑚粉→暖金→薄荷青的顺滑流光折浪
    GradientBackgroundStyle.PrismFlow -> {
        val colors = if (isDark) {
            val darkCanvas = Color(0xFF0B0B16)
            val prismBlue = Color(0xFF18497D)
            val prismViolet = Color(0xFF472B7A)
            val prismRose = Color(0xFF7A2D54)
            val prismGold = Color(0xFF7D5427)
            val prismMint = Color(0xFF17615A)
            listOf(
                darkCanvas, prismBlue,  prismMint,   darkCanvas,
                prismBlue,  prismViolet,prismMint,   prismGold,
                prismRose,  prismViolet,prismGold,   prismRose,
                darkCanvas, prismRose,  prismViolet, darkCanvas,
            )
        } else {
            val pearl = lerp(surface, Color(0xFFFBF9FE), 0.60f)
            val skyBlue = Color(0xFFC2E5FC)
            val mintAqua = Color(0xFFC2F2E6)
            val softLavender = Color(0xFFDBCFFC)
            val coralPink = Color(0xFFFDD0DF)
            val warmGold = Color(0xFFFFE4C2)
            listOf(
                pearl,        skyBlue,      mintAqua,     pearl,
                skyBlue,      softLavender, mintAqua,     warmGold,
                coralPink,    softLavender, warmGold,     coralPink,
                pearl,        coralPink,    softLavender, pearl,
            )
        }
        sculptedWallpaperSpec(WallpaperComposition.PrismFold, colors, bendX = 0.048f, bendY = -0.036f)
    }

    GradientBackgroundStyle.Classic,
    GradientBackgroundStyle.Aurora,
    GradientBackgroundStyle.MorningMist,
    GradientBackgroundStyle.Ethereal -> error("Handled by dedicated spec builders")
}

// ══════════════════════════════════════════════════════════════
//  通用辅助函数
// ══════════════════════════════════════════════════════════════

private fun legacyFlowSpec(
    rows: Int,
    columns: Int,
    positions: List<Offset>,
    colors: List<Color>,
    flow: Float,
    salt: Int,
): MeshGradientSpec {
    val vertexRows = rows + 1
    val vertexColumns = columns + 1
    val rightTangents = MutableList(positions.size) { Offset.Unspecified }
    val bottomTangents = MutableList(positions.size) { Offset.Unspecified }
    val maxBendX = (flow / columns).coerceAtMost(0.18f / columns)
    val maxBendY = (flow / rows).coerceAtMost(0.18f / rows)
    for (row in 1 until vertexRows - 1) {
        for (column in 1 until vertexColumns - 1) {
            val index = row * vertexColumns + column
            val sign = if ((salt + row + column) % 2 == 0) 1f else -1f
            val rightEdge = positions[index + 1] - positions[index]
            val bottomEdge = positions[index + vertexColumns] - positions[index]
            rightTangents[index] = Offset(
                x = rightEdge.x / 3f,
                y = rightEdge.y / 3f - maxBendY * 0.45f * sign,
            )
            bottomTangents[index] = Offset(
                x = bottomEdge.x / 3f - maxBendX * 0.45f * sign,
                y = bottomEdge.y / 3f,
            )
        }
    }
    return MeshGradientSpec(
        rows = rows,
        columns = columns,
        positions = positions,
        colors = colors,
        rightTangents = rightTangents,
        bottomTangents = bottomTangents,
    )
}

private fun auroraEdgeOrJitter(index: Int, count: Int, salt: Int, other: Int): Float {
    if (count <= 1) return 0f
    if (index == 0) return 0f
    if (index == count - 1) return 1f
    val base = index / (count - 1).toFloat()
    val jitter = (((salt * 13 + other * 17 + index * 11) % 9) - 4) * 0.014f
    return (base + jitter).coerceIn(0.06f, 0.94f)
}

private fun hueDistance(a: Float, b: Float): Float {
    val diff = kotlin.math.abs((a - b) % 360f)
    return if (diff > 180f) 360f - diff else diff
}

private fun airyColor(
    hue: Float,
    saturation: Float,
    lightness: Float,
    isDark: Boolean,
    darkLuminanceCeiling: Float = 0.24f,
    alpha: Float = 1f,
): Color {
    val hsl = floatArrayOf(
        (hue % 360f + 360f) % 360f,
        saturation.coerceIn(0.06f, 0.88f),
        lightness.coerceIn(0.05f, 0.96f),
    )
    var color = Color(ColorUtils.HSLToColor(hsl))
    var guard = 0
    if (isDark) {
        while (color.luminance() > darkLuminanceCeiling && guard++ < 5) {
            color = lerp(color, Color.Black, 0.12f)
        }
        guard = 0
        while (color.luminance() < 0.015f && guard++ < 4) {
            color = lerp(color, Color.White, 0.08f)
        }
    } else if (color.luminance() < 0.22f) {
        while (color.luminance() < 0.22f && guard++ < 4) {
            color = lerp(color, Color.White, 0.1f)
        }
    }
    return color.copy(alpha = alpha.coerceIn(0f, 1f))
}

private fun Color.stableHue(): Float {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(toArgb(), hsl)
    return if (hsl[1] < 0.06f) 216f else hsl[0]
}
