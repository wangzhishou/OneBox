/*
 * ImageToolbox is an image editor for android
 * Copyright (c) 2024 T8RIN (Malik Mukhametzyanov)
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

package com.wanbaohe.limitsresize.domain


sealed class LimitsResizeType(
    val autoRotateLimitBox: Boolean
) {

    fun copy(autoRotateLimitBox: Boolean) = when (this) {
        is Recode -> Recode(autoRotateLimitBox)
        is Skip -> Skip(autoRotateLimitBox)
        is Zoom -> Zoom(autoRotateLimitBox)
    }

    fun calculateOutputSize(
        imageWidth: Int,
        imageHeight: Int,
        width: Int,
        height: Int,
    ): Pair<Int, Int>? {
        if (imageWidth <= 0 || imageHeight <= 0) return null

        val limitWidth = width.takeIf { it > 0 } ?: Int.MAX_VALUE
        val limitHeight = height.takeIf { it > 0 } ?: Int.MAX_VALUE
        val (rotatedWidth, rotatedHeight) = if (autoRotateLimitBox && imageWidth < imageHeight) {
            limitHeight to limitWidth
        } else {
            limitWidth to limitHeight
        }
        val imageAspectRatio = imageWidth / imageHeight.toFloat()
        val limitAspectRatio = rotatedWidth / rotatedHeight.toFloat()

        if (imageHeight > rotatedHeight || imageWidth > rotatedWidth) {
            return when {
                imageAspectRatio > limitAspectRatio -> {
                    rotatedWidth to (rotatedWidth / imageAspectRatio).toInt()
                }
                imageAspectRatio < limitAspectRatio -> {
                    (rotatedHeight * imageAspectRatio).toInt() to rotatedHeight
                }
                else -> rotatedWidth to rotatedHeight
            }
        }

        return when (this) {
            is Recode -> imageWidth to imageHeight
            is Skip -> null
            is Zoom -> {
                when {
                    rotatedHeight == Int.MAX_VALUE -> {
                        rotatedWidth to (rotatedWidth / imageAspectRatio).toInt()
                    }
                    rotatedWidth == Int.MAX_VALUE -> {
                        (rotatedHeight * imageAspectRatio).toInt() to rotatedHeight
                    }
                    else -> {
                        val ratio = minOf(
                            rotatedWidth.toDouble() / imageWidth,
                            rotatedHeight.toDouble() / imageHeight,
                        )
                        (imageWidth * ratio).toInt() to (imageHeight * ratio).toInt()
                    }
                }
            }
        }
    }

    class Skip(
        autoRotateLimitBox: Boolean = false
    ) : LimitsResizeType(autoRotateLimitBox)

    class Recode(
        autoRotateLimitBox: Boolean = false
    ) : LimitsResizeType(autoRotateLimitBox)

    class Zoom(
        autoRotateLimitBox: Boolean = false
    ) : LimitsResizeType(autoRotateLimitBox)
}