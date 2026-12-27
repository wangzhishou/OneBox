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
import android.graphics.Shader.TileMode
import kotlin.random.Random

/** A deterministic 4:5 landscape. Each draw uses its own paint and random sequence. */
object CampsiteIllustration : CanvasIllustration(viewportWidth = 1080f, viewportHeight = 1350f) {
    override fun onDraw(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        val random = Random(37)
        sky(canvas, paint, random)
        ridge(canvas, paint, random, 0xFF745168.toInt(),
            836, 852, 809, 818, 764, 798, 778, 805, 832, 814, 841, 857, 822, 847, 810, 841)
        ridge(canvas, paint, random, 0xFF47334F.toInt(),
            914, 933, 898, 920, 877, 850, 894, 907, 879, 920, 929, 957, 923, 904, 891, 870)
        ridge(canvas, paint, random, 0xFF30233E.toInt(),
            932, 965, 978, 996, 1004, 986, 1019, 1001, 979, 1024, 1050, 1029, 998, 987, 941, 912)
        ridge(canvas, paint, random, 0xFF1C1629.toInt(),
            1064, 1080, 1092, 1063, 1040, 1061, 1076, 1099, 1107, 1126, 1113, 1078, 1063, 1024, 1005, 988)
        camp(canvas, paint)
    }

    private fun sky(canvas: Canvas, paint: Paint, random: Random) {
        paint.shader = LinearGradient(
            0f, 0f, 0f, 886f,
            intArrayOf(0xFF241F4A.toInt(), 0xFF654561.toInt(), 0xFFA4666B.toInt(), 0xFFF1A274.toInt()),
            floatArrayOf(0f, .38f, .74f, 1f), TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, viewportWidth, viewportHeight, paint)
        paint.shader = null
        repeat(225) {
            val x = random.nextFloat() * viewportWidth
            val y = random.nextFloat() * 665f
            val strength = (1f - y / 760f) * (.24f + random.nextFloat() * .76f)
            paint.color = Color.argb((strength * 230).toInt(), 255, 243, 219)
            val radius = .9f + strength * 2f
            canvas.drawCircle(x, y, radius, paint)
            if (strength > .86f) {
                canvas.drawLine(x - 6f, y, x + 6f, y, paint)
                canvas.drawLine(x, y - 8f, x, y + 8f, paint)
            }
        }
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            782f, 518f, 378f,
            intArrayOf(0x72FFDA9A, 0x42FFD692, 0x00FFD692),
            floatArrayOf(0f, .35f, 1f), TileMode.CLAMP
        )
        canvas.drawCircle(782f, 518f, 378f, paint)
        paint.shader = LinearGradient(0f, 397f, 0f, 639f, 0xFFFFF2CC.toInt(), 0xFFFFD89B.toInt(), TileMode.CLAMP)
        canvas.drawCircle(782f, 518f, 121f, paint)
        paint.shader = null
    }

    private fun ridge(canvas: Canvas, paint: Paint, random: Random, color: Int, vararg heights: Int) {
        val path = Path()
        path.moveTo(0f, viewportHeight)
        val step = viewportWidth / heights.lastIndex
        for (i in 0 until heights.lastIndex) {
            for (j in 0 until 12) {
                val t = j / 12f
                val y = heights[i] + (heights[i + 1] - heights[i]) * t
                path.lineTo((i + t) * step, y + random.nextFloat() * 6f)
            }
        }
        path.lineTo(viewportWidth, heights.last().toFloat())
        path.lineTo(viewportWidth, viewportHeight)
        path.close()
        paint.color = color
        canvas.drawPath(path, paint)
    }

    private fun camp(canvas: Canvas, paint: Paint) {
        paint.shader = RadialGradient(312f, 1246f, 112f, 0x56FF9841, 0x00FF9841, TileMode.CLAMP)
        canvas.save()
        canvas.scale(1.55f, .36f, 312f, 1246f)
        canvas.drawCircle(312f, 1246f, 112f, paint)
        canvas.restore()
        paint.shader = null
        val tent = Path()
        fun triangle(color: Int, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            tent.rewind()
            tent.moveTo(x1, y1)
            tent.lineTo(x2, y2)
            tent.lineTo(x3, y3)
            tent.close()
            paint.color = color
            canvas.drawPath(tent, paint)
        }
        triangle(0xFF12101E.toInt(), 168f, 1248f, 311f, 1030f, 455f, 1248f)
        triangle(0xFF0B0B16.toInt(), 311f, 1030f, 455f, 1248f, 357f, 1248f)
        triangle(0xFF362333.toInt(), 311f, 1030f, 357f, 1248f, 230f, 1248f)
        triangle(0xFFFFAC53.toInt(), 229f, 1248f, 309f, 1156f, 371f, 1248f)
        triangle(0xFFFFCC78.toInt(), 229f, 1248f, 309f, 1156f, 275f, 1248f)
    }
}
