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

/**
 * 基于真实 SVG 路径驱动的「守护天使」全屏背景：
 * - 造型：直接解析 `res/raw/blessing_angel.svg` 保留细腻金色卷发、洁白大羽翼、金色光环与合十祈祷神态；
 * - 交互动效：
 *   - 待机态：全屏暖金圣洁柔光呼吸 + 轻盈悬浮微摆；
 *   - 点击态：轻盈上浮微放 + 暖金双守护光环向外扩散。
 */
object AngelArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.ANGEL

    @Composable
    override fun Render(
        interactionTrigger: Int,
        modifier: Modifier,
        colorScheme: ColorScheme,
        interactive: Boolean,
    ) {
        val svgDoc = rememberParsedSvgDocument(R.raw.blessing_angel)
        val sampler = rememberBlessingMotionSampler(
            interactionTrigger = interactionTrigger,
            interactive = interactive,
            idleDurationMs = 3400,
            tapDurationMs = 780,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 1.06f, size.height * 0.64f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.44f
                val targetLeft = cx - s * 0.5f
                val targetTop = cy - s * 0.5f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val shapes = svgDoc?.buildCachedShapes(
                    targetLeft = targetLeft,
                    targetTop = targetTop,
                    targetWidth = s,
                    targetHeight = s,
                ).orEmpty()

                val centerPivot = Offset(cx, cy)
                val haloGold = Color(0xFFF6CA5B)

                val ambientGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0xFFFFDF8E).copy(alpha = 0.22f) else Color(0xFFFFEBB8).copy(alpha = 0.34f),
                        if (isDark) Color(0xFF9AC8FF).copy(alpha = 0.10f) else Color(0xFFEAF4FF).copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy - s * 0.06f),
                    radius = maxOf(size.width, size.height) * 0.56f,
                )
                val rippleStroke = Stroke(width = (s * 0.008f).coerceAtLeast(1.8f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val floatY = sin(idle) * s * 0.013f - tapEnv * s * 0.022f
                    val swayDeg = sin(idle * 0.85f) * 1.8f
                    val angelScale = 1f + tapEnv * 0.032f

                    // 1. 全屏圣洁柔光底晕
                    drawRect(brush = ambientGlowBrush, alpha = 0.85f + 0.15f * sin(idle) + tapEnv * 0.22f)

                    // 2. 点击扩散全屏暖金守护光环
                    if (tap > 0f) {
                        repeat(2) { idx ->
                            val phase = (tap * 1.25f - idx * 0.22f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.55f
                                drawCircle(
                                    color = haloGold.copy(alpha = alpha),
                                    radius = s * (0.18f + phase * 0.62f),
                                    center = Offset(cx, cy - s * 0.06f),
                                    style = rippleStroke,
                                )
                            }
                        }
                    }

                    // 3. SVG 细腻守护天使主体
                    translate(top = floatY) {
                        rotate(degrees = swayDeg, pivot = centerPivot) {
                            scale(scale = angelScale, pivot = centerPivot) {
                                shapes.forEach { shape ->
                                    drawPath(path = shape.path, color = shape.fillColor)
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}
