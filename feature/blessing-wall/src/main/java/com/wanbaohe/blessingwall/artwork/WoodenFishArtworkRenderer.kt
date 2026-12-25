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

package com.wanbaohe.blessingwall.artwork

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.blessingwall.model.BlessingType
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * 原生 Canvas 自绘「木鱼」原型：
 * - 造型：明黄蒲团（带柔和弧线缝纹）+ 栗棕色圆润木鱼（温润渐变、弧形木纹、鱼口镂空）+ 右上角木鱼锤。
 * - 交互：待机轻柔微浮；敲击时木鱼锤快速下挥击中、木鱼弹性压扁回弹（Squash & Stretch）、击中点扩散金色音波光环。
 */
object WoodenFishArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.WOODEN_FISH

    @Composable
    override fun Render(
        interactionTrigger: Int,
        modifier: Modifier,
        colorScheme: ColorScheme,
        interactive: Boolean,
    ) {
        val useGlBackdrop = LocalBlessingUseGlBackdrop.current
        val sampler = rememberBlessingMotionSampler(
            interactionTrigger = interactionTrigger,
            interactive = interactive,
            idleDurationMs = 3400,
            tapDurationMs = 360,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 0.98f, size.height * 0.62f)
                val cx = size.width * 0.47f
                val cy = size.height * 0.44f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val shadowColor = if (isDark) {
                    Color.Black.copy(alpha = 0.42f)
                } else {
                    Color(0xFF8C6239).copy(alpha = 0.18f)
                }
                val cushionBrush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFCA4F), Color(0xFFF3A728), Color(0xFFDF8E1B)),
                    startY = cy + s * 0.08f,
                    endY = cy + s * 0.27f,
                )
                val cushionStitchColor = Color(0xFFD07C14).copy(alpha = 0.52f)

                val bodyPath = buildWoodenFishBodyPath(s)
                val slitPath = buildWoodenFishSlitPath(s)
                val bodyBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFD69A5B),
                        Color(0xFFB9773A),
                        Color(0xFF935723),
                    ),
                    center = Offset(-s * 0.05f, -s * 0.14f),
                    radius = s * 0.42f,
                )
                val bodyHighlightColor = Color(0xFFFFE5BD).copy(alpha = if (isDark) 0.24f else 0.30f)
                val grainColor = Color(0xFF7A4418).copy(alpha = 0.26f)
                val slitColor = Color(0xFF4A250C)
                val ringColor = if (isDark) Color(0xFFFFD573) else Color(0xFFE9A526)

                val hammerHandleBrush = Brush.linearGradient(
                    colors = listOf(Color(0xFFC88B4B), Color(0xFF9A5F28)),
                    start = Offset(0f, 0f),
                    end = Offset(s * 0.28f, 0f),
                )
                val hammerHeadBrush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF3DF), Color(0xFFE7C79C), Color(0xFFC99D6B)),
                    center = Offset(-s * 0.015f, -s * 0.015f),
                    radius = s * 0.075f,
                )

                val grainStroke = Stroke(width = (s * 0.006f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
                val stitchStroke = Stroke(width = (s * 0.008f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
                val ringStroke = Stroke(width = (s * 0.010f).coerceAtLeast(2f))
                val grainPaths = buildWoodGrainPaths(s)
                val cushionSeams = buildCushionSeamPaths(s)

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress

                    // 敲击动作曲线：0..0.28 锤子急速下落，0.28..1.0 弹性回抬
                    val hammerStrike = when {
                        tap <= 0f -> 0f
                        tap < 0.26f -> sin((tap / 0.26f) * (PI / 2.0)).toFloat()
                        else -> {
                            val returnT = ((tap - 0.26f) / 0.74f).coerceIn(0f, 1f)
                            (1f - returnT) * (1f - returnT)
                        }
                    }

                    // 击中瞬间（tap >= 0.22）触发木鱼弹性压扁与回弹
                    val impactWave = if (tap > 0.20f) {
                        val t = ((tap - 0.20f) / 0.80f).coerceIn(0f, 1f)
                        sin(t * PI * 2.0).toFloat() * (1f - t) * (1f - t)
                    } else {
                        0f
                    }
                    val squashX = 1f + impactWave * 0.085f
                    val squashY = 1f - impactWave * 0.095f
                    val idleBobY = sin(idle) * s * 0.008f

                    // 0. 圆形柔焦光龛（零方形裁切；接入 GLES 舞台时由 GPU 承担）
                    if (!useGlBackdrop) {
                        drawSanctuaryAlcove(
                            center = Offset(cx, cy),
                            radius = min(size.width, size.height) * 0.44f,
                            tint = Color(0xFFD99A44),
                            isDark = isDark,
                            alphaScale = 0.85f + 0.15f * sin(idle),
                        )
                    }

                    // 1. 底部柔和投影
                    val shadowW = s * (0.58f + impactWave * 0.04f)
                    val shadowH = s * 0.075f
                    drawOval(
                        color = shadowColor,
                        topLeft = Offset(cx - shadowW * 0.5f, cy + s * 0.215f - shadowH * 0.5f),
                        size = Size(shadowW, shadowH),
                    )

                    // 2. 金黄色圆润蒲团
                    drawCushion(
                        cx = cx,
                        cy = cy + s * 0.165f + impactWave * s * 0.008f,
                        s = s,
                        brush = cushionBrush,
                        stitchColor = cushionStitchColor,
                        stitchStroke = stitchStroke,
                        seamPaths = cushionSeams,
                    )

                    // 3. 敲击扩散的金色音波光环（位于木鱼后方偏上）
                    if (tap > 0.20f) {
                        val ringBase = ((tap - 0.20f) / 0.80f).coerceIn(0f, 1f)
                        val strikeOrigin = Offset(cx + s * 0.04f, cy - s * 0.12f)
                        repeat(2) { idx ->
                            val phase = (ringBase * 1.25f - idx * 0.22f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.65f
                                drawCircle(
                                    color = ringColor.copy(alpha = alpha),
                                    radius = s * (0.10f + phase * 0.34f),
                                    center = strikeOrigin,
                                    style = ringStroke,
                                )
                            }
                        }
                    }

                    // 4. 木鱼本体（围绕底部中心做压扁回弹）
                    val fishPivot = Offset(cx, cy + s * 0.13f)
                    translate(top = idleBobY) {
                        scale(scaleX = squashX, scaleY = squashY, pivot = fishPivot) {
                            translate(left = cx, top = cy) {
                                drawPath(path = bodyPath, brush = bodyBrush)

                                // 柔和顶部高光 + 木纹线条（裁切在木鱼轮廓内）
                                clipPath(bodyPath) {
                                    drawOval(
                                        color = bodyHighlightColor,
                                        topLeft = Offset(-s * 0.16f, -s * 0.26f),
                                        size = Size(s * 0.26f, s * 0.11f),
                                    )
                                    grainPaths.forEach { grain ->
                                        drawPath(
                                            path = grain,
                                            color = grainColor,
                                            style = grainStroke,
                                        )
                                    }
                                    // 击中瞬间柔光闪烁
                                    if (impactWave > 0.02f) {
                                        drawCircle(
                                            color = Color(0xFFFFF0C2).copy(alpha = impactWave * 0.35f),
                                            radius = s * 0.22f,
                                            center = Offset(s * 0.03f, -s * 0.12f),
                                        )
                                    }
                                }

                                // 鱼口镂空长槽 + 尾端小孔
                                drawPath(path = slitPath, color = slitColor)
                                drawOval(
                                    color = slitColor,
                                    topLeft = Offset(-s * 0.245f, s * 0.01f),
                                    size = Size(s * 0.036f, s * 0.056f),
                                )
                            }
                        }
                    }

                    // 5. 木鱼锤（绕右下握柄枢纽挥击）
                    val hammerPivot = Offset(cx + s * 0.36f, cy - s * 0.06f)
                    val idleHoverDeg = sin(idle * 1.2f) * 2.5f
                    val hammerDeg = 22f + idleHoverDeg - hammerStrike * 36f
                    translate(
                        left = -hammerStrike * s * 0.025f,
                        top = hammerStrike * s * 0.035f,
                    ) {
                        rotate(degrees = hammerDeg, pivot = hammerPivot) {
                            drawWoodenFishHammer(
                                pivot = hammerPivot,
                                s = s,
                                handleBrush = hammerHandleBrush,
                                headBrush = hammerHeadBrush,
                            )
                        }
                    }
                }
            },
        )
    }
}

private fun DrawScope.drawCushion(
    cx: Float,
    cy: Float,
    s: Float,
    brush: Brush,
    stitchColor: Color,
    stitchStroke: Stroke,
    seamPaths: List<Path>,
) {
    val w = s * 0.56f
    val h = s * 0.165f
    drawOval(
        brush = brush,
        topLeft = Offset(cx - w * 0.5f, cy - h * 0.5f),
        size = Size(w, h),
    )
    translate(left = cx, top = cy) {
        seamPaths.forEach { seam ->
            drawPath(seam, color = stitchColor, style = stitchStroke)
        }
    }
}

private fun buildCushionSeamPaths(s: Float): List<Path> {
    val w = s * 0.56f
    val h = s * 0.165f
    return listOf(
        Path().apply {
            moveTo(-w * 0.45f, h * 0.05f)
            quadraticTo(0f, h * 0.38f, w * 0.45f, h * 0.05f)
        },
        Path().apply {
            moveTo(-w * 0.17f, -h * 0.32f)
            quadraticTo(-w * 0.21f, h * 0.10f, -w * 0.16f, h * 0.46f)
        },
        Path().apply {
            moveTo(w * 0.18f, -h * 0.32f)
            quadraticTo(w * 0.22f, h * 0.10f, w * 0.17f, h * 0.46f)
        },
    )
}

private fun DrawScope.drawWoodenFishHammer(
    pivot: Offset,
    s: Float,
    handleBrush: Brush,
    headBrush: Brush,
) {
    val handleLen = s * 0.30f
    val handleThickness = s * 0.032f
    // 从握柄枢纽向左上方延伸至木鱼顶部
    translate(left = pivot.x, top = pivot.y) {
        rotate(degrees = 205f, pivot = Offset.Zero) {
            drawRoundRect(
                brush = handleBrush,
                topLeft = Offset(-s * 0.02f, -handleThickness * 0.5f),
                size = Size(handleLen, handleThickness),
                cornerRadius = CornerRadius(handleThickness * 0.5f),
            )
            // 敲击绒布圆头
            translate(left = handleLen, top = 0f) {
                drawCircle(
                    brush = headBrush,
                    radius = s * 0.056f,
                    center = Offset.Zero,
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.45f),
                    radius = s * 0.017f,
                    center = Offset(-s * 0.018f, -s * 0.018f),
                )
            }
        }
    }
}

private fun buildWoodenFishBodyPath(s: Float): Path = Path().apply {
    moveTo(-s * 0.24f, s * 0.09f)
    cubicTo(-s * 0.29f, -s * 0.08f, -s * 0.16f, -s * 0.27f, s * 0.01f, -s * 0.27f)
    cubicTo(s * 0.18f, -s * 0.27f, s * 0.27f, -s * 0.10f, s * 0.25f, s * 0.05f)
    cubicTo(s * 0.23f, s * 0.16f, s * 0.11f, s * 0.20f, -s * 0.02f, s * 0.20f)
    cubicTo(-s * 0.14f, s * 0.20f, -s * 0.21f, s * 0.15f, -s * 0.24f, s * 0.09f)
    close()
}

private fun buildWoodenFishSlitPath(s: Float): Path = Path().apply {
    // 右侧切口向左侧圆润水滴状鱼口延伸
    moveTo(s * 0.245f, -s * 0.08f)
    quadraticTo(s * 0.09f, -s * 0.07f, -s * 0.02f, -s * 0.01f)
    cubicTo(-s * 0.06f, -s * 0.045f, -s * 0.135f, -s * 0.02f, -s * 0.13f, s * 0.03f)
    cubicTo(-s * 0.125f, s * 0.07f, -s * 0.055f, s * 0.085f, -s * 0.015f, s * 0.028f)
    quadraticTo(s * 0.09f, -s * 0.038f, s * 0.245f, -s * 0.052f)
    close()
    // 延伸到左下角的细缝
    moveTo(-s * 0.125f, s * 0.038f)
    lineTo(-s * 0.235f, s * 0.105f)
    lineTo(-s * 0.228f, s * 0.115f)
    lineTo(-s * 0.118f, s * 0.048f)
    close()
}

private fun buildWoodGrainPaths(s: Float): List<Path> = listOf(
    Path().apply {
        moveTo(-s * 0.16f, -s * 0.16f)
        quadraticTo(0f, -s * 0.22f, s * 0.16f, -s * 0.15f)
    },
    Path().apply {
        moveTo(-s * 0.21f, -s * 0.08f)
        quadraticTo(-s * 0.01f, -s * 0.15f, s * 0.21f, -s * 0.10f)
    },
    Path().apply {
        moveTo(-s * 0.15f, s * 0.10f)
        quadraticTo(s * 0.04f, s * 0.14f, s * 0.21f, s * 0.06f)
    },
    Path().apply {
        moveTo(-s * 0.10f, s * 0.16f)
        quadraticTo(s * 0.03f, s * 0.18f, s * 0.16f, s * 0.13f)
    },
)
