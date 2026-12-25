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

package com.wanbaohe.scanqrcode.presentation.camera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

class BarcodeFrameAnalyzer(
    private val onBarcodeDecoded: (String) -> Unit,
) : ImageAnalysis.Analyzer {

    @Volatile
    var isPaused: Boolean = false

    private val reader = MultiFormatReader()
    private var lastAttemptAtMs: Long = 0L

    init {
        reader.setHints(
            mapOf(
                DecodeHintType.CHARACTER_SET to "UTF-8",
                DecodeHintType.POSSIBLE_FORMATS to listOf(
                    BarcodeFormat.QR_CODE,
                    BarcodeFormat.DATA_MATRIX,
                    BarcodeFormat.AZTEC,
                    BarcodeFormat.PDF_417,
                    BarcodeFormat.CODE_128,
                    BarcodeFormat.CODE_39,
                    BarcodeFormat.CODE_93,
                    BarcodeFormat.CODABAR,
                    BarcodeFormat.EAN_13,
                    BarcodeFormat.EAN_8,
                    BarcodeFormat.ITF,
                    BarcodeFormat.UPC_A,
                    BarcodeFormat.UPC_E,
                )
            )
        )
    }

    override fun analyze(image: ImageProxy) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (isPaused || now - lastAttemptAtMs < MIN_ATTEMPT_INTERVAL_MS) {
            image.close()
            return
        }
        lastAttemptAtMs = now

        try {
            val rawLuminance = extractLuminance(image) ?: return
            val (luminance, width, height) = rotateLuminance(
                data = rawLuminance,
                width = image.width,
                height = image.height,
                rotationDegrees = image.imageInfo.rotationDegrees,
            )
            val source = PlanarYUVLuminanceSource(
                luminance,
                width,
                height,
                0,
                0,
                width,
                height,
                false,
            )
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val result = try {
                reader.decodeWithState(binaryBitmap)
            } catch (_: NotFoundException) {
                null
            }
            val text = result?.text?.trim().orEmpty()
            if (text.isNotEmpty()) {
                onBarcodeDecoded(text)
            }
        } catch (_: Exception) {
            // 单帧解析异常不影响后续帧与相机预览
        } finally {
            runCatching { reader.reset() }
            image.close()
        }
    }

    private fun extractLuminance(image: ImageProxy): ByteArray? {
        val plane = image.planes.firstOrNull() ?: return null
        val width = image.width
        val height = image.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val buffer = plane.buffer
        val out = ByteArray(width * height)

        if (pixelStride == 1 && rowStride == width) {
            buffer.get(out, 0, out.size)
            return out
        }

        val rowBuffer = ByteArray(rowStride)
        for (row in 0 until height) {
            val rowStart = row * rowStride
            if (rowStart >= buffer.limit()) break
            buffer.position(rowStart)
            val available = minOf(rowStride, width * pixelStride, buffer.remaining())
            buffer.get(rowBuffer, 0, available)
            val dstOffset = row * width
            if (pixelStride == 1) {
                System.arraycopy(rowBuffer, 0, out, dstOffset, minOf(width, available))
            } else {
                for (col in 0 until width) {
                    if (col * pixelStride < available) {
                        out[dstOffset + col] = rowBuffer[col * pixelStride]
                    }
                }
            }
        }
        return out
    }

    private fun rotateLuminance(
        data: ByteArray,
        width: Int,
        height: Int,
        rotationDegrees: Int,
    ): Triple<ByteArray, Int, Int> {
        return when (((rotationDegrees % 360) + 360) % 360) {
            90 -> {
                val rotated = ByteArray(data.size)
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        val dstX = height - 1 - y
                        val dstY = x
                        rotated[dstY * height + dstX] = data[y * width + x]
                    }
                }
                Triple(rotated, height, width)
            }

            180 -> {
                val rotated = ByteArray(data.size)
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        rotated[(height - 1 - y) * width + (width - 1 - x)] = data[y * width + x]
                    }
                }
                Triple(rotated, width, height)
            }

            270 -> {
                val rotated = ByteArray(data.size)
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        val dstX = y
                        val dstY = width - 1 - x
                        rotated[dstY * height + dstX] = data[y * width + x]
                    }
                }
                Triple(rotated, height, width)
            }

            else -> Triple(data, width, height)
        }
    }

    private companion object {
        const val MIN_ATTEMPT_INTERVAL_MS = 90L
    }
}
