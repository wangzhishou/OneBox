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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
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

/**
 * 基于真实 SVG 路径驱动的「丘比特」全屏背景：
 * - 造型：直接解析 `res/raw/blessing_cupid.svg` 保留细腻金色卷发、甜美表情、羽翼与粉金弓箭。
 * - 交互动效：
 *   - 待机态：全屏暖粉柔光呼吸 + 轻盈悬浮摆动；
 *   - 点击态：弹性后倾蓄力再 Q 弹前冲 + 从弓箭处射出一道发光粉色爱心箭飞跃右侧全屏，沿途散落小爱心与暖粉光环。
 */
object CupidArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.CUPID

    @Composable
    override fun Render(
        interactionTrigger: Int,
        modifier: Modifier,
        colorScheme: ColorScheme,
        interactive: Boolean,
    ) {
        val useGlBackdrop = LocalBlessingUseGlBackdrop.current
        val isDark = colorScheme.surface.luminance() < 0.5f
        val svgDoc = rememberParsedSvgDocument(R.raw.blessing_cupid)
        val vectorTilt = LocalBlessingVectorTilt.current
        val stageLayers = rememberVectorStageLayers(R.raw.blessing_cupid, svgDoc, isDark)
        val sampler = rememberBlessingMotionSampler(
            interactionTrigger = interactionTrigger,
            interactive = interactive,
            idleDurationMs = 3100,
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

                val centerPivot = Offset(cx, cy)
                val bowTipOrigin = Offset(targetLeft + s * 0.82f, targetTop + s * 0.44f)
                val sashPink = Color(0xFFF0738B)
                val arrowGold = Color(0xFFFFD166)
                val heartPath = buildCupidHeartPath(s * 0.040f)

                val rippleStroke = Stroke(width = (s * 0.008f).coerceAtLeast(1.8f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    // 0..0.28 蓄力微后倾，0.28..1.0 放箭回弹并射出全屏爱心光箭
                    val pullFactor = when {
                        tap <= 0f -> 0f
                        tap < 0.28f -> sin((tap / 0.28f) * (PI / 2.0)).toFloat()
                        tap < 0.44f -> 1f - ((tap - 0.28f) / 0.16f)
                        else -> 0f
                    }
                    val arrowFlight = if (tap >= 0.26f) ((tap - 0.26f) / 0.74f).coerceIn(0f, 1f) else 0f

                    val floatY = sin(idle) * s * 0.015f - tapEnv * s * 0.018f
                    val tiltDeg = sin(idle * 0.9f) * 2.4f - pullFactor * 6.5f + arrowFlight * (1f - arrowFlight) * 5f
                    val cupidScale = 1f + pullFactor * 0.03f + tapEnv * 0.025f

                    // 1. 圆形柔焦光龛（零方形裁切）
                    if (!useGlBackdrop) {
                        drawSanctuaryAlcove(
                            center = centerPivot,
                            radius = min(size.width, size.height) * 0.44f,
                            tint = sashPink,
                            isDark = isDark,
                            alphaScale = 0.85f + 0.15f * sin(idle),
                        )
                    }

                    // 2. 放箭光环（仅无 GLES 时补绘）
                    if (!useGlBackdrop && arrowFlight > 0f) {
                        repeat(2) { idx ->
                            val phase = (arrowFlight * 1.25f - idx * 0.20f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.56f
                                drawCircle(
                                    color = if (idx == 0) sashPink.copy(alpha = alpha) else arrowGold.copy(alpha = alpha),
                                    radius = s * (0.12f + phase * 0.58f),
                                    center = bowTipOrigin,
                                    style = rippleStroke,
                                )
                            }
                        }
                    }

                    // 3. SVG 细腻丘比特主体
                    translate(left = -pullFactor * s * 0.025f, top = floatY) {
                        rotate(degrees = tiltDeg, pivot = centerPivot) {
                            scale(scale = cupidScale, pivot = centerPivot) {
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

                    // 4. 点击放箭后从弓尖极速飞向右侧的发光爱心光箭 + 拖尾小爱心
                    if (arrowFlight > 0f) {
                        val arrowAlpha = if (arrowFlight > 0.72f) ((1f - arrowFlight) / 0.28f).coerceIn(0f, 1f) else 1f
                        val startX = bowTipOrigin.x + arrowFlight * size.width * 0.55f
                        val startY = bowTipOrigin.y - arrowFlight * s * 0.06f
                        val endX = startX + s * 0.20f
                        val endY = startY - s * 0.018f

                        drawLine(
                            color = arrowGold.copy(alpha = arrowAlpha * 0.92f),
                            start = Offset(startX, startY),
                            end = Offset(endX, endY),
                            strokeWidth = (s * 0.009f).coerceAtLeast(2f),
                            cap = StrokeCap.Round,
                        )
                        translate(left = endX, top = endY) {
                            rotate(degrees = 85f, pivot = Offset.Zero) {
                                drawPath(heartPath, color = sashPink.copy(alpha = arrowAlpha))
                            }
                        }
                        repeat(4) { i ->
                            val trailX = startX - i * s * 0.055f
                            val trailY = startY + sin(arrowFlight * 9f + i * 1.1f) * s * 0.022f
                            translate(left = trailX, top = trailY) {
                                scale(scale = (0.52f - i * 0.09f).coerceAtLeast(0.18f), pivot = Offset.Zero) {
                                    drawPath(heartPath, color = sashPink.copy(alpha = (1f - arrowFlight) * 0.80f))
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}

private fun buildCupidHeartPath(r: Float): Path = Path().apply {
    moveTo(0f, r * 0.85f)
    cubicTo(-r * 1.1f, r * 0.2f, -r * 0.95f, -r * 0.75f, 0f, -r * 0.25f)
    cubicTo(r * 0.95f, -r * 0.75f, r * 1.1f, r * 0.2f, 0f, r * 0.85f)
    close()
}
