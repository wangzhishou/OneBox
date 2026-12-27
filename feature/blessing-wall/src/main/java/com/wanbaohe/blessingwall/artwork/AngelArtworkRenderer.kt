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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.blessingwall.R
import com.wanbaohe.blessingwall.model.BlessingType
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** 守护天使矢量原画渲染器：原生 SVG 路径直出，辅以封闭羽翼内腔象牙白背衬与舞台柔和外投影。 */
object AngelArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.ANGEL

    @Composable
    override fun Render(
        interactionTrigger: Int,
        modifier: Modifier,
        colorScheme: ColorScheme,
        interactive: Boolean,
    ) {
        val useGlBackdrop = LocalBlessingUseGlBackdrop.current
        val isDark = colorScheme.surface.luminance() < 0.5f
        val svgDoc = rememberParsedSvgDocument(R.raw.blessing_angel)
        val vectorTilt = LocalBlessingVectorTilt.current
        val stageLayers = rememberVectorStageLayers(R.raw.blessing_angel, svgDoc, isDark, fillInlays = true)
        val sampler = rememberBlessingMotionSampler(
            interactionTrigger = interactionTrigger,
            interactive = interactive,
            idleDurationMs = 3400,
            tapDurationMs = 780,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = size.figureSize(useGlBackdrop, thumbnailHeight = 0.62f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.44f
                val targetLeft = cx - s * 0.5f
                val targetTop = cy - s * 0.5f

                val shapes = svgDoc?.buildCachedShapes(targetLeft, targetTop, s, s).orEmpty()

                val centerPivot = Offset(cx, cy)
                val haloGold = Color(0xFFD9B262)
                val wingBackplate = Brush.radialGradient(
                    0.0f to if (isDark) Color(0xFF9AC2EE).copy(alpha = 0.22f) else Color(0xFFC2B29A).copy(alpha = 0.25f),
                    0.62f to if (isDark) Color(0xFFE6C478).copy(alpha = 0.08f) else Color(0xFFD4C8B8).copy(alpha = 0.13f),
                    1.0f to Color.Transparent,
                    center = Offset(cx, cy - s * 0.02f),
                    radius = s * 0.48f,
                )
                val ringStroke = Stroke(width = (s * 0.0042f).coerceAtLeast(1f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val floatY = sin(idle) * s * 0.011f - tapEnv * s * 0.020f
                    val swayDeg = sin(idle * 0.85f) * 1.6f
                    val angelScale = 1f + tapEnv * 0.030f

                    drawCircle(
                        brush = wingBackplate,
                        radius = s * 0.48f,
                        center = Offset(cx, cy - s * 0.02f),
                    )
                    if (!useGlBackdrop) {
                        drawCircle(
                            color = haloGold.copy(alpha = (if (isDark) 0.18f else 0.22f) + tapEnv * 0.14f),
                            radius = s * (0.36f + 0.004f * sin(idle)),
                            center = Offset(cx, cy - s * 0.02f),
                            style = ringStroke,
                        )
                        drawSanctuaryAlcove(
                            center = centerPivot,
                            radius = min(size.width, size.height) * 0.44f,
                            tint = haloGold,
                            isDark = isDark,
                            alphaScale = 0.70f,
                        )
                    }

                    translate(top = floatY) {
                        rotate(degrees = swayDeg, pivot = centerPivot) {
                            scale(scale = angelScale, pivot = centerPivot) {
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
                    }
                }
            },
        )
    }
}
