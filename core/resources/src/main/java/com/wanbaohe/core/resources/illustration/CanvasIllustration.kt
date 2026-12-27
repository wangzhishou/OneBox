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

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import androidx.core.graphics.withSave
import kotlin.math.roundToInt

/** A resolution-independent illustration with its own design coordinates. */
abstract class CanvasIllustration(
    val viewportWidth: Float,
    val viewportHeight: Float,
) {
    init {
        require(viewportWidth > 0f && viewportWidth.isFinite())
        require(viewportHeight > 0f && viewportHeight.isFinite())
    }

    /** Fit the entire illustration inside [bounds], leaving the surrounding canvas untouched. */
    fun draw(canvas: Canvas, bounds: RectF) {
        if (bounds.isEmpty) return
        val scale = minOf(bounds.width() / viewportWidth, bounds.height() / viewportHeight)
        canvas.withSave {
            translate(
                bounds.centerX() - viewportWidth * scale / 2f,
                bounds.centerY() - viewportHeight * scale / 2f,
            )
            scale(scale, scale)
            clipRect(0f, 0f, viewportWidth, viewportHeight)
            onDraw(this)
        }
    }

    /** Render at the natural aspect ratio. The caller owns the bitmap and should cache it if reused. */
    fun toBitmap(width: Int): Bitmap {
        require(width > 0)
        val height = (width * viewportHeight / viewportWidth).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap), RectF(0f, 0f, width.toFloat(), height.toFloat()))
        return bitmap
    }

    protected abstract fun onDraw(canvas: Canvas)
}
