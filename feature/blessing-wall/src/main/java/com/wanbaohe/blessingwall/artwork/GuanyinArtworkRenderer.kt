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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import com.wanbaohe.blessingwall.R
import com.wanbaohe.blessingwall.model.BlessingType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 基于真实 SVG 路径驱动的「观音」全屏背景：
 * - 造型：直接解析 `res/raw/blessing_guanyin.svg` 保留细腻慈颜、白衣披帛、杨柳枝与莲花座。
 * - 交互动效：
 *   - 待机态：全屏慈光呼吸 + 背后金色佛光射线缓旋 + 轻柔悬浮；
 *   - 点击态：全屏双层暖金慈光涟漪扩散 + 柔和微浮缩放 + 杨柳处洒出晶莹甘露光珠。
 */
object GuanyinArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.GUANYIN

    @Composable
    override fun Render(
        interactionTrigger: Int,
        modifier: Modifier,
        colorScheme: ColorScheme,
        interactive: Boolean,
    ) {
        val svgDoc = rememberParsedSvgDocument(R.raw.blessing_guanyin)
        val sampler = rememberBlessingMotionSampler(
            interactionTrigger = interactionTrigger,
            interactive = interactive,
            idleDurationMs = 3800,
            tapDurationMs = 820,
        )

        Box(
            modifier = modifier.drawWithCache {
                val s = min(size.width * 1.06f, size.height * 0.66f)
                val cx = size.width * 0.50f
                val cy = size.height * 0.42f
                val targetLeft = cx - s * 0.5f
                val targetTop = cy - s * 0.5f
                val isDark = colorScheme.surface.luminance() < 0.5f

                val shapes = svgDoc?.buildCachedShapes(
                    targetLeft = targetLeft,
                    targetTop = targetTop,
                    targetWidth = s,
                    targetHeight = s,
                ).orEmpty()

                val haloCenter = Offset(cx, targetTop + s * 0.30f)
                val basePivot = Offset(cx, targetTop + s * 0.82f)
                val goldBright = Color(0xFFF7BE4A)

                val ambientGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0xFFFFD8A8).copy(alpha = 0.24f) else Color(0xFFFFE5C2).copy(alpha = 0.34f),
                        if (isDark) Color(0xFFF6999E).copy(alpha = 0.08f) else Color(0xFFFFF0DD).copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = haloCenter,
                    radius = maxOf(size.width, size.height) * 0.56f,
                )
                val rippleStroke = Stroke(width = (s * 0.008f).coerceAtLeast(1.8f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val floatY = sin(idle) * s * 0.008f - tapEnv * s * 0.014f
                    val gentleScale = 1f + tapEnv * 0.035f

                    // 1. 全屏柔和慈光氛围底晕
                    drawRect(brush = ambientGlowBrush, alpha = 0.85f + 0.15f * sin(idle) + tapEnv * 0.22f)

                    // 2. 脑后缓慢旋转的金色佛光射线
                    val haloR = s * (0.19f + 0.006f * sin(idle) + tapEnv * 0.025f)
                    rotate(degrees = (idle * 180f / PI.toFloat()) * 0.22f, pivot = haloCenter) {
                        repeat(12) { i ->
                            val a = (i * 30.0) * PI / 180.0
                            val innerR = haloR * 0.85f
                            val outerR = haloR * (1.14f + tapEnv * 0.18f)
                            drawLine(
                                color = goldBright.copy(alpha = 0.20f + tapEnv * 0.38f),
                                start = Offset(haloCenter.x + cos(a).toFloat() * innerR, haloCenter.y + sin(a).toFloat() * innerR),
                                end = Offset(haloCenter.x + cos(a).toFloat() * outerR, haloCenter.y + sin(a).toFloat() * outerR),
                                strokeWidth = (s * 0.006f).coerceAtLeast(1.3f),
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // 3. 点击扩散全屏暖金慈光双波纹
                    if (tap > 0f) {
                        repeat(2) { idx ->
                            val phase = (tap * 1.25f - idx * 0.22f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.56f
                                drawCircle(
                                    color = goldBright.copy(alpha = alpha),
                                    radius = s * (0.18f + phase * 0.62f),
                                    center = haloCenter,
                                    style = rippleStroke,
                                )
                            }
                        }
                    }

                    // 4. SVG 细腻观音主体（呼吸轻浮 + 点击优雅微扬）
                    translate(top = floatY) {
                        scale(scale = gentleScale, pivot = basePivot) {
                            shapes.forEach { shape ->
                                drawPath(path = shape.path, color = shape.fillColor)
                            }
                        }

                        // 5. 点击时从杨柳枝处洒出晶莹甘露光珠
                        if (tap > 0.08f) {
                            val dropT = ((tap - 0.08f) / 0.92f).coerceIn(0f, 1f)
                            val willowOrigin = Offset(targetLeft + s * 0.35f, targetTop + s * 0.44f)
                            repeat(6) { idx ->
                                val dx = willowOrigin.x - dropT * s * (0.05f + idx * 0.028f)
                                val dy = willowOrigin.y + idx * s * 0.016f + dropT * dropT * s * 0.20f
                                val alpha = sin(dropT * PI).toFloat() * 0.88f
                                drawCircle(
                                    color = Color(0xFFFFF3CC).copy(alpha = alpha),
                                    radius = s * (0.008f + (idx % 2) * 0.004f),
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
