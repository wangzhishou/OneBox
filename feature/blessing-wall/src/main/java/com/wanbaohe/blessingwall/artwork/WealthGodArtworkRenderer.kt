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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 基于真实 SVG 路径驱动的「财神」全屏背景：
 * - 造型：直接解析 `res/raw/blessing_wealth_god.svg` 保留细腻官帽、铜钱帽翅、红金锦袍与大元宝。
 * - 交互动效：
 *   - 待机态：全屏金红柔光呼吸 + 柔和缓旋招财金光射线 + 轻盈微浮；
 *   - 点击态：底座 Q 弹压扁回弹与喜庆摇摆 + 元宝处亮起暖金光晕与星芒脉冲 + 全屏双层暖金波纹扩散。
 */
object WealthGodArtworkRenderer : BlessingArtworkRenderer {
    override val type: BlessingType = BlessingType.WEALTH_GOD

    @Composable
    override fun Render(
        interactionTrigger: Int,
        modifier: Modifier,
        colorScheme: ColorScheme,
        interactive: Boolean,
    ) {
        val svgDoc = rememberParsedSvgDocument(R.raw.blessing_wealth_god)
        val sampler = rememberBlessingMotionSampler(
            interactionTrigger = interactionTrigger,
            interactive = interactive,
            idleDurationMs = 3400,
            tapDurationMs = 740,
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

                val basePivot = Offset(cx, targetTop + s * 0.88f)
                val ingotCenter = Offset(cx, targetTop + s * 0.65f)
                val goldBright = Color(0xFFFFD44F)
                val sparklePath = buildWealthSparklePath(s * 0.038f)

                val ambientGlowBrush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0xFFFFC145).copy(alpha = 0.24f) else Color(0xFFFFD15C).copy(alpha = 0.32f),
                        if (isDark) Color(0xFFD92B2B).copy(alpha = 0.10f) else Color(0xFFFFE4A0).copy(alpha = 0.15f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = maxOf(size.width, size.height) * 0.56f,
                )
                val rippleStroke = Stroke(width = (s * 0.0085f).coerceAtLeast(2f))

                onDrawBehind {
                    val idle = sampler.idlePhase
                    val tap = sampler.tapProgress
                    val tapEnv = if (tap > 0f) sin(tap * PI).toFloat() else 0f

                    val squashWave = if (tap > 0f) sin(tap * PI * 2.5).toFloat() * (1f - tap) * (1f - tap) else 0f
                    val scaleX = 1f + squashWave * 0.065f
                    val scaleY = 1f - squashWave * 0.068f + tapEnv * 0.03f
                    val swayDeg = sin(idle * 0.9f) * 1.5f +
                        if (tap > 0f) sin(tap * PI * 3.0).toFloat() * 4.8f * (1f - tap * 0.25f) else 0f
                    val floatY = sin(idle) * s * 0.008f - tapEnv * s * 0.020f

                    // 1. 全屏金红招财氛围光晕
                    drawRect(brush = ambientGlowBrush, alpha = 0.85f + 0.15f * sin(idle) + tapEnv * 0.22f)

                    // 2. 背后缓慢旋转的招财金光射线
                    val rayCenter = Offset(cx, cy - s * 0.04f)
                    val rayR = s * (0.26f + 0.008f * sin(idle) + tapEnv * 0.04f)
                    rotate(degrees = (idle * 180f / PI.toFloat()) * 0.20f, pivot = rayCenter) {
                        repeat(12) { i ->
                            val a = (i * 30.0) * PI / 180.0
                            val innerR = rayR * 0.72f
                            val outerR = rayR * (1.18f + tapEnv * 0.22f)
                            drawLine(
                                color = goldBright.copy(alpha = 0.16f + tapEnv * 0.34f),
                                start = Offset(rayCenter.x + cos(a).toFloat() * innerR, rayCenter.y + sin(a).toFloat() * innerR),
                                end = Offset(rayCenter.x + cos(a).toFloat() * outerR, rayCenter.y + sin(a).toFloat() * outerR),
                                strokeWidth = (s * 0.007f).coerceAtLeast(1.4f),
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // 3. 点击扩散全屏暖金双波纹
                    if (tap > 0f) {
                        repeat(2) { idx ->
                            val phase = (tap * 1.25f - idx * 0.20f).coerceIn(0f, 1f)
                            if (phase > 0f && phase < 1f) {
                                val alpha = (1f - phase) * (1f - phase) * 0.58f
                                drawCircle(
                                    color = goldBright.copy(alpha = alpha),
                                    radius = s * (0.20f + phase * 0.60f),
                                    center = ingotCenter,
                                    style = rippleStroke,
                                )
                            }
                        }
                    }

                    // 4. SVG 细腻财神主体（Q 弹微浮 + 喜庆摇摆）
                    translate(top = floatY) {
                        rotate(degrees = swayDeg, pivot = basePivot) {
                            scale(scaleX = scaleX, scaleY = scaleY, pivot = basePivot) {
                                shapes.forEach { shape ->
                                    drawPath(path = shape.path, color = shape.fillColor)
                                }

                                // 5. 点击时在元宝位置亮起暖金光晕与闪烁星芒
                                if (tapEnv > 0.05f) {
                                    drawCircle(
                                        color = Color(0xFFFFF3BD).copy(alpha = tapEnv * 0.32f),
                                        radius = s * 0.15f,
                                        center = ingotCenter,
                                    )
                                    listOf(
                                        Offset(ingotCenter.x - s * 0.11f, ingotCenter.y - s * 0.07f),
                                        Offset(ingotCenter.x + s * 0.12f, ingotCenter.y - s * 0.05f),
                                        Offset(ingotCenter.x, ingotCenter.y - s * 0.11f),
                                    ).forEachIndexed { idx, pos ->
                                        translate(left = pos.x, top = pos.y) {
                                            rotate(degrees = tap * 90f * if (idx % 2 == 0) 1f else -1f, pivot = Offset.Zero) {
                                                scale(scale = (0.65f + tapEnv * 0.55f), pivot = Offset.Zero) {
                                                    drawPath(sparklePath, color = Color(0xFFFFF7D1).copy(alpha = tapEnv * 0.92f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}

private fun buildWealthSparklePath(r: Float): Path = Path().apply {
    val inner = r * 0.26f
    moveTo(0f, -r)
    quadraticTo(inner * 0.4f, -inner * 0.4f, r, 0f)
    quadraticTo(inner * 0.4f, inner * 0.4f, 0f, r)
    quadraticTo(-inner * 0.4f, inner * 0.4f, -r, 0f)
    quadraticTo(-inner * 0.4f, -inner * 0.4f, 0f, -r)
    close()
}
