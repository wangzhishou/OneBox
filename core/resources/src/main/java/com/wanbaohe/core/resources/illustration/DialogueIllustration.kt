/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source.
 *
 * Origin: OneBox original work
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

package com.wanbaohe.core.resources.illustration

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withSave

/** One half of a facing pair. The two voices share a light source, even in RTL. */
class DialogueIllustration(
    private val facesRight: Boolean,
    private val opening: Boolean,
    container: Int,
    ink: Int,
) : CanvasIllustration(120f, 120f) {
    private val light = if (ColorUtils.calculateLuminance(container) > ColorUtils.calculateLuminance(ink)) container else ink
    private val dark = if (light == container) ink else container
    private fun tone(depth: Float) = ColorUtils.blendARGB(light, dark, depth)
    private fun alpha(color: Int, opacity: Int) = ColorUtils.setAlphaComponent(color, opacity)
    private val white = Color.WHITE
    private val edge = if (facesRight) 1f else -1f
    private val clamp = Shader.TileMode.CLAMP

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun gradient(x: Float, y: Float, x2: Float, y2: Float, vararg colors: Int) =
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(x, y, x2, y2, colors, null, clamp)
        }

    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(60f, 109f, 39f, alpha(tone(.64f), 73), alpha(dark, 0), clamp)
    }
    private val base = gradient(60f - 36f * edge, 20f, 60f + 34f * edge, 101f,
        tone(.08f), tone(.32f), tone(.76f), tone(.43f))
    private val surface = gradient(60f - 24f * edge, 12f, 60f + 22f * edge, 91f,
        ColorUtils.blendARGB(light, white, .56f), tone(.16f), tone(.45f), tone(.28f))
    private val lip = gradient(44f, 10f, 72f, 90f, alpha(white, 245), alpha(white, 42), alpha(white, 160))
        .apply { style = Paint.Style.STROKE; strokeWidth = 1.15f }
    private val gleam = gradient(42f, 12f, 53f, 54f, alpha(white, 190), alpha(white, 0))
    private val inlay = gradient(48f, 29f, 57f, 70f, white, ColorUtils.blendARGB(light, white, .62f))
    private val relief = fill(alpha(dark, 96))
    private val glint = fill(tone(.41f))
    private val bubble = Path().apply {
        moveTo(58f, 11f)
        cubicTo(90f, 11f, 105f, 23f, 105f, 49f)
        cubicTo(105f, 65f, 100f, 73f, 91f, 80f)
        cubicTo(91f, 86f, 94f, 91f, 98f, 96f)
        cubicTo(100f, 99f, 98f, 101f, 94f, 100f)
        cubicTo(83f, 98f, 75f, 94f, 68f, 88f)
        cubicTo(33f, 92f, 14f, 82f, 14f, 50f)
        cubicTo(14f, 24f, 27f, 11f, 58f, 11f)
        close()
    }
    private val reflection = Path().apply {
        moveTo(19f, 47f)
        cubicTo(19f, 23f, 36f, 15f, 58f, 15f)
        cubicTo(74f, 15f, 87f, 18f, 95f, 29f)
        cubicTo(69f, 20f, 42f, 60f, 19f, 47f)
        close()
    }
    private val comma = Path().apply {
        moveTo(9f, 0f)
        cubicTo(15f, 0f, 19f, 4f, 19f, 11f)
        cubicTo(19f, 21f, 13f, 28f, 5f, 31f)
        cubicTo(2f, 32f, 0f, 29f, 3f, 26f)
        quadTo(8f, 22f, 8f, 18f)
        cubicTo(-3f, 17f, -3f, 0f, 9f, 0f)
        close()
    }
    private val star = Path().apply {
        moveTo(0f, -7f)
        quadTo(1f, -1f, 6f, 0f)
        quadTo(1f, 1f, 0f, 7f)
        quadTo(-1f, 1f, -6f, 0f)
        quadTo(-1f, -1f, 0f, -7f)
    }

    override fun onDraw(canvas: Canvas) = with(canvas) {
        withSave {
            scale(1f, .16f, 60f, 109f)
            drawCircle(60f, 109f, 39f, shadow)
        }
        scale(edge, 1f, 60f, 60f)
        withSave {
            translate(13f, if (opening) 17f else 25f)
            drawPath(star, glint)
            drawCircle(8f, -8f, 1.6f, glint)
        }
        rotate(if (opening) -9f else -5f, 60f, 52f)
        withSave {
            translate(0f, 4f)
            drawPath(bubble, base)
        }
        drawPath(bubble, surface)
        drawPath(bubble, lip)
        drawPath(reflection, gleam)
        // Keep opening and closing quotes typographically correct after mirroring the body.
        scale(edge, 1f, 60f, 50f)
        if (opening) rotate(180f, 60f, 50f)
        for (i in 0..1) withSave {
            translate(38f + i * 25f, 34f)
            withSave {
                translate(0f, if (opening) -2.2f else 2.2f)
                drawPath(comma, relief)
            }
            drawPath(comma, inlay)
        }
    }
}
