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

package com.wanbaohe.lifetime.rendering

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.random.Random

/** Local optical reflections only. The space around the vessel belongs to the app backdrop. */
internal class HourglassMaterial(scheme: ColorScheme) {
    private val dark = scheme.surface.luminance() < .4f
    private val light = if (dark) scheme.onSurface else scheme.surfaceBright
    private val shadow = if (dark) scheme.surfaceDim else scheme.onSurface
    private val rim = lerp(scheme.primary, scheme.onSurface, .46f)
    val sand = lerp(scheme.tertiary, scheme.primary, .16f)
    private val grain = lerp(scheme.tertiaryContainer, light, if (dark) .62f else .34f)
    private val shade = lerp(sand, shadow, .42f)
    private val gleam = light.copy(alpha = .94f)
    private val glint = light.copy(alpha = .65f)
    private val line = Stroke(1.2f, cap = StrokeCap.Round)
    private val reflection = Stroke(4.2f, cap = StrokeCap.Round)
    private val glass = Brush.horizontalGradient(
        0f to rim.copy(alpha = .62f),
        .025f to gleam,
        .065f to rim.copy(alpha = .19f),
        .135f to light.copy(alpha = .33f),
        .32f to light.copy(alpha = .07f),
        .54f to light.copy(alpha = .15f),
        .78f to rim.copy(alpha = .09f),
        .9f to rim.copy(alpha = .2f),
        .96f to glint,
        1f to rim.copy(alpha = .56f),
        startX = 54f, endX = 186f
    )
    private val lens = Brush.horizontalGradient(
        listOf(rim, gleam, rim.copy(alpha = .41f), gleam, rim.copy(alpha = .54f), gleam, rim),
        startX = 52f, endX = 188f
    )
    private val sandBody = Brush.linearGradient(
        listOf(shade, sand, grain, sand, shade), Offset(58f, 0f), Offset(182f, 2f)
    )
    private val sandTop = Brush.horizontalGradient(listOf(grain, light, grain, sand), 54f, 186f)
    private val contact = Brush.horizontalGradient(
        listOf(shadow.copy(alpha = 0f), rim.copy(alpha = .32f), shadow.copy(alpha = 0f)),
        22f, 218f
    )
    private val highlights = Path().apply {
        moveTo(66f, 36f)
        cubicTo(66f, 54f, 78f, 76f, 91f, 87f)
        moveTo(67f, 229f)
        cubicTo(67f, 216f, 77f, 195f, 85f, 187f)
    }
    private val inside = Path().apply {
        moveTo(59f, 31f)
        cubicTo(59f, 91f, 118f, 105f, 118f, 131f)
        moveTo(181f, 236f)
        cubicTo(181f, 182f, 131f, 164f, 123f, 141f)
        moveTo(73f, 37f)
        quadraticTo(73f, 54f, 81f, 68f)
        moveTo(176f, 35f)
        quadraticTo(175f, 56f, 166f, 71f)
    }

    fun draw(scope: DrawScope, fill: HourglassGeometry.Fill, progress: Float, future: Float) = with(scope) {
        drawOval(contact, Offset(22f, 247f), Size(196f, 9f))
        drawPath(HourglassGeometry.shell, glass)
        drawPath(HourglassGeometry.shell, rim, .48f, line)
        scale(1f, -1f, Offset(120f, 133f)) { drawCap() }
        if (progress < 1f) {
            drawPath(fill.upper, sandBody, .76f + .24f * future)
            val radius = fill.width
            drawOval(sandTop, Offset(120f - radius, fill.surface - radius * .12f),
                Size(radius * 2, radius * .24f), .84f)
            clipPath(fill.upper) { drawPoints(dust, PointMode.Points, gleam, .86f, alpha = .58f) }
        }
        if (progress > 0f) {
            drawPath(fill.lower, sandBody, 1f - .24f * future)
            clipPath(fill.lower) { drawPoints(dust, PointMode.Points, gleam, .94f, alpha = .72f) }
        }
        drawPath(highlights, glint, style = reflection)
        drawPath(inside, gleam, style = line)
        drawCap()
    }

    private fun DrawScope.drawCap() {
        drawOval(lens, Offset(52f, 14f), Size(136f, 20f))
        drawOval(gleam, Offset(52f, 12f), Size(136f, 19f), style = line)
        drawOval(glass, Offset(58f, 14f), Size(124f, 14f))
        drawOval(rim, Offset(58f, 14f), Size(124f, 14f), .42f, line)
        drawArc(glint, 59f, 93f, false, Offset(53f, 13f), Size(134f, 18f), style = line)
    }

    private companion object {
        val dust = Random(237).let { random ->
            List(1560) { Offset(58 + random.nextFloat() * 124, 29 + random.nextFloat() * 218) }
        }
    }
}
