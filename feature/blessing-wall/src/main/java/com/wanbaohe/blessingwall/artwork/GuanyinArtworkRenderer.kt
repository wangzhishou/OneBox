/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.blessingwall.artwork

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.blessingwall.R
import com.wanbaohe.blessingwall.model.BlessingType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** 观音矢量原画渲染器：舞台与缩略图均以原生 SVG 路径直出原色细节，舞台叠加柔和外投影与背光氛围。 */
object GuanyinArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.GUANYIN

    @Composable
    override fun Render(
        interactionTrigger: Int,
        modifier: Modifier,
        colorScheme: ColorScheme,
        interactive: Boolean,
    ) {
        val useGlBackdrop = LocalBlessingUseGlBackdrop.current
        val isDark = colorScheme.surface.luminance() < 0.5f
        val svgDoc = rememberParsedSvgDocument(R.raw.blessing_guanyin)
        val vectorTilt = LocalBlessingVectorTilt.current
        val stageLayers = rememberVectorStageLayers(R.raw.blessing_guanyin, svgDoc, isDark)
        val sampler = rememberBlessingMotionSampler(
            interactionTrigger = interactionTrigger,
            interactive = interactive,
            idleDurationMs = 3800,
            tapDurationMs = 820,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = size.figureSize(useGlBackdrop)
                val cx = size.width * 0.50f
                val cy = size.height * 0.44f
                val targetLeft = cx - s * 0.5f
                val targetTop = cy - s * 0.5f

                val shapes = svgDoc?.buildCachedShapes(targetLeft, targetTop, s, s).orEmpty()

                val haloCenter = Offset(cx, targetTop + s * 0.44f)
                val basePivot = Offset(cx, targetTop + s * 0.82f)
                val goldSoft = Color(0xFFD9A852)
                val robeBackplate = Brush.radialGradient(
                    0.0f to if (isDark) Color(0xFFD9A852).copy(alpha = 0.22f) else Color(0xFFCFA76B).copy(alpha = 0.26f),
                    0.62f to if (isDark) Color(0xFFB3884D).copy(alpha = 0.08f) else Color(0xFFD8BC91).copy(alpha = 0.14f),
                    1.0f to Color.Transparent,
                    center = haloCenter,
                    radius = s * 0.48f,
                )
                val ringStroke = Stroke(width = (s * 0.0045f).coerceAtLeast(1f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val floatY = sin(idle) * s * 0.007f - tapEnv * s * 0.013f
                    val gentleScale = 1f + tapEnv * 0.032f

                    drawCircle(
                        brush = robeBackplate,
                        radius = s * 0.48f,
                        center = haloCenter,
                    )
                    if (!useGlBackdrop) {
                        drawCircle(
                            color = goldSoft.copy(alpha = (if (isDark) 0.20f else 0.24f) + tapEnv * 0.16f),
                            radius = s * (0.355f + 0.004f * sin(idle)),
                            center = haloCenter,
                            style = ringStroke,
                        )
                        drawSanctuaryAlcove(
                            center = haloCenter,
                            radius = min(size.width, size.height) * 0.45f,
                            tint = goldSoft,
                            isDark = isDark,
                            alphaScale = 0.72f,
                        )
                    }

                    // 2. SVG 细腻观音主体（原生矢量直出 + 柔和外投影）
                    translate(top = floatY) {
                        scale(scale = gentleScale, pivot = basePivot) {
                            drawVectorStageFigure(
                                shapes = shapes,
                                layers = stageLayers,
                                targetLeft = targetLeft,
                                targetTop = targetTop,
                                figureSize = s,
                                showShadow = useGlBackdrop,
                                tiltXDeg = vectorTilt?.effectiveRotX(useGlBackdrop && interactive) ?: 0f,
                                tiltYDeg = vectorTilt?.effectiveRotY(useGlBackdrop && interactive) ?: 0f,
                            )
                        }
                    }

                    // 3. 点击从杨柳枝洒出晶莹甘露光珠
                    if (tap > 0.05f) {
                        val origin = Offset(targetLeft + s * 0.30f, targetTop + s * 0.44f)
                        repeat(7) { i ->
                            val t = ((tap - i * 0.045f) / 0.72f).coerceIn(0f, 1f)
                            if (t > 0f && t < 1f) {
                                val angle = (-0.9 + i * 0.34).toFloat()
                                val dist = s * (0.04f + t * 0.28f)
                                val dx = origin.x + cos(angle) * dist
                                val dy = origin.y + sin(angle) * dist - t * s * 0.08f
                                val alpha = sin(t * PI).toFloat() * 0.85f
                                drawCircle(
                                    color = Color(0xFFFFF3CC).copy(alpha = alpha),
                                    radius = s * (0.011f - t * 0.004f).coerceAtLeast(0.004f),
                                    center = Offset(dx, dy),
                                )
                            }
                        }
                    }
                }
            },
        )
    }
}
