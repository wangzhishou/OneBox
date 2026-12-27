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
import android.graphics.Shader.TileMode.CLAMP
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave

/** Persist the ID, never the ordinal. The illustration can be drawn directly or rendered to a bitmap. */
enum class AvatarPreset(val id: String) {
    Dialogue("preset:dialogue"),
    Cat("preset:cat"),
    Robot("preset:robot"),
    Planet("preset:planet"),
    Sprout("preset:sprout");

    fun illustration(
        container: Int,
        ink: Int,
        facesRight: Boolean = true,
        opening: Boolean = true,
    ): CanvasIllustration = when (this) {
        Dialogue -> DialogueIllustration(facesRight, opening, container, ink)
        Cat -> CatPortrait(container, ink, facesRight)
        Robot -> RobotPortrait(container, ink, facesRight)
        Planet -> PlanetPortrait(container, ink, facesRight)
        Sprout -> SproutPortrait(container, ink, facesRight)
    }

    companion object {
        fun fromId(id: String): AvatarPreset? = entries.firstOrNull { it.id == id }
    }
}

private fun path(data: String): Path = PathParser.createPathFromPathData(data)
private fun paint(tint: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint }

private abstract class Portrait(container: Int, ink: Int, facesRight: Boolean) :
    CanvasIllustration(120f, 120f) {
    private val light = if (ColorUtils.calculateLuminance(container) > ColorUtils.calculateLuminance(ink)) container else ink
    private val dark = if (light == container) ink else container
    private val edge = if (facesRight) 1f else -1f
    protected fun tone(depth: Float) = ColorUtils.blendARGB(light, dark, depth)
    protected val pearl = ColorUtils.blendARGB(light, Color.WHITE, .72f)
    protected val white = paint(Color.WHITE)
    protected val detail = paint(dark)
    protected val accent = paint(tone(.53f))
    protected val line = paint(dark).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
    }
    protected val enamel = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        shader = RadialGradient(60f - 19f * edge, 33f, 76f,
            intArrayOf(pearl, tone(.07f), tone(.35f), tone(.56f), tone(.29f)), null, CLAMP)
    }
    protected val rim = paint(ColorUtils.setAlphaComponent(Color.WHITE, 180)).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f
    }
    private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(60f, 109f, 39f, ColorUtils.setAlphaComponent(dark, 62),
            ColorUtils.setAlphaComponent(dark, 0), CLAMP)
    }

    final override fun onDraw(canvas: Canvas) = with(canvas) {
        withSave {
            scale(1f, .16f, 60f, 109f)
            drawCircle(60f, 109f, 39f, shadow)
        }
        scale(edge, 1f, 60f, 60f)
        drawPortrait()
    }

    protected abstract fun Canvas.drawPortrait()

    protected fun Canvas.eyes(x: Float, y: Float, distance: Float, color: Paint = detail) {
        for (i in 0..1) {
            val cx = x + i * distance
            drawOval(cx - 4f, y - 7f, cx + 4f, y + 7f, color)
            if (color == detail) drawCircle(cx + 1f, y - 3f, 1.6f, white)
        }
    }
}

private class CatPortrait(container: Int, ink: Int, right: Boolean) : Portrait(container, ink, right) {
    private val head = path("M15 59 Q13 34 19 16 Q22 9 45 30 Q60 26 76 30 Q99 9 101 19 Q107 40 104 59 C117 116 0 116 15 59Z")
    private val ears = path("M22 45 Q21 33 24 23 L38 34Z M84 34 L96 23 Q99 35 98 45Z")
    private val whiskers = path("M29 69 L11 66 M30 75 L13 80 M96 69 L110 65 M96 75 L109 79")
    private val smile = path("M55 73 Q60 79 65 71 Q70 79 75 73")
    private val muzzle = paint(pearl)

    override fun Canvas.drawPortrait() {
        rotate(-6f, 60f, 60f)
        drawPath(head, enamel)
        drawPath(head, rim)
        drawPath(ears, accent)
        drawOval(43f, 62f, 87f, 88f, muzzle)
        eyes(45f, 58f, 39f)
        drawOval(61f, 66f, 69f, 71f, detail)
        drawPath(smile, line)
        drawPath(whiskers, line)
    }
}

private class RobotPortrait(container: Int, ink: Int, right: Boolean) : Portrait(container, ink, right) {
    private val visor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(60f, 42f, 60f, 87f, tone(.97f), tone(.67f), CLAMP)
    }

    override fun Canvas.drawPortrait() {
        rotate(5f, 60f, 60f)
        drawLine(60f, 30f, 60f, 15f, line)
        drawCircle(60f, 14f, 8f, accent)
        drawCircle(58f, 12f, 3f, white)
        drawRoundRect(7f, 48f, 113f, 80f, 10f, 10f, accent)
        drawRoundRect(15f, 26f, 105f, 100f, 29f, 29f, enamel)
        drawRoundRect(15f, 26f, 105f, 100f, 29f, 29f, rim)
        drawRoundRect(28f, 40f, 99f, 84f, 20f, 20f, visor)
        eyes(50f, 61f, 30f, white)
        drawRoundRect(55f, 89f, 73f, 92f, 1.5f, 1.5f, white)
    }
}

private class PlanetPortrait(container: Int, ink: Int, right: Boolean) : Portrait(container, ink, right) {
    private val orbit = paint(pearl).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    private val underside = Paint(orbit).apply { color = tone(.58f) }
    private val glint = path("M97 8 Q98 19 108 20 Q98 21 97 32 Q96 21 86 20 Q96 19 97 8Z")

    override fun Canvas.drawPortrait() {
        withSave {
            rotate(-24f, 60f, 60f)
            drawOval(4f, 45f, 116f, 77f, underside)
            drawCircle(60f, 60f, 41f, enamel)
            drawCircle(60f, 60f, 41f, rim)
            drawArc(4f, 47f, 116f, 79f, 0f, 180f, false, underside)
            drawArc(4f, 44f, 116f, 76f, 0f, 180f, false, orbit)
        }
        drawCircle(38f, 45f, 6f, white)
        drawCircle(47f, 36f, 2.5f, white)
        drawPath(glint, accent)
        drawCircle(20f, 26f, 4f, accent)
    }
}

private class SproutPortrait(container: Int, ink: Int, right: Boolean) : Portrait(container, ink, right) {
    private val leaves = path("M60 41 Q25 43 19 13 Q54 9 60 41Z M60 41 Q60 5 103 8 Q96 41 60 41Z")
    private val smile = path("M59 77 Q65 84 71 77")
    private val leaf = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(60f, 8f, 60f, 41f, tone(.26f), tone(.77f), CLAMP)
    }

    override fun Canvas.drawPortrait() {
        drawPath(leaves, leaf)
        drawPath(leaves, rim)
        drawOval(19f, 40f, 101f, 102f, enamel)
        drawOval(19f, 40f, 101f, 102f, rim)
        eyes(48f, 67f, 34f)
        drawPath(smile, line)
    }
}
