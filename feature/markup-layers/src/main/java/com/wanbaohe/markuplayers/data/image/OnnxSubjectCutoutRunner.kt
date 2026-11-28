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

package com.wanbaohe.markuplayers.data.image

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import java.nio.FloatBuffer
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * 端侧 ONNX U²-Net-P 主体/人像抠图推理引擎。
 *
 * 模型约定（Apache-2.0 `u2netp.onnx`）：
 * - 输入：`[1, 3, 320, 320]` float32 NCHW，RGB 顺序，缩放至 `[0, 1]` 后按 ImageNet 均值方差归一化
 * - 输出：取首个融合显著性图 `d0`（`[1, 1, 320, 320]`），min-max 归一化后作为软 Alpha 蒙版
 *   经双线性过滤放大回原图分辨率，再以 `DST_IN` 合成透明底 ARGB_8888 位图（自动保留原图透明区域）。
 */
@Singleton
class OnnxSubjectCutoutRunner @Inject constructor(
    private val modelStore: OnnxCutoutModelStore,
) {
    private val environment = OrtEnvironment.getEnvironment()
    private val sessionLock = Any()
    private var cachedSession: OrtSession? = null
    private var cachedPath: String? = null

    fun removeBackground(source: Bitmap): Bitmap {
        val session = getOrCreateSession()
        val argb = if (source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false)
        }
        return try {
            val scaled = Bitmap.createScaledBitmap(argb, INPUT_SIZE, INPUT_SIZE, true)
            val inputTensorData = try {
                bitmapToNchwTensor(scaled)
            } finally {
                if (scaled !== argb) scaled.recycle()
            }

            val maskData = runInference(session, inputTensorData)
            val maskBitmap = buildAlphaMaskBitmap(maskData)
            try {
                applyAlphaMask(argb, maskBitmap)
            } finally {
                maskBitmap.recycle()
            }
        } finally {
            if (argb !== source) argb.recycle()
        }
    }

    fun closeSession() {
        synchronized(sessionLock) {
            cachedSession?.close()
            cachedSession = null
            cachedPath = null
        }
    }

    private fun getOrCreateSession(): OrtSession {
        synchronized(sessionLock) {
            check(modelStore.isReady()) { "ONNX cutout model is not downloaded" }
            val path = modelStore.modelPath()
            val existing = cachedSession
            if (existing != null && cachedPath == path) return existing
            existing?.close()
            val created = OrtSession.SessionOptions().use { options ->
                options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                options.setIntraOpNumThreads(INTRA_OP_THREADS)
                environment.createSession(path, options)
            }
            cachedSession = created
            cachedPath = path
            return created
        }
    }

    private fun runInference(session: OrtSession, inputData: FloatArray): FloatArray {
        val inputName = session.inputNames.firstOrNull()
            ?: error("ONNX cutout model has no input tensor")
        val shape = longArrayOf(1L, CHANNELS.toLong(), INPUT_SIZE.toLong(), INPUT_SIZE.toLong())
        val buffer = FloatBuffer.wrap(inputData)
        OnnxTensor.createTensor(environment, buffer, shape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                val output = result.get(0) as OnnxTensor
                val floats = output.floatBuffer
                return FloatArray(floats.remaining()).also { floats.get(it) }
            }
        }
    }

    private fun bitmapToNchwTensor(bitmap: Bitmap): FloatArray {
        val plane = INPUT_SIZE * INPUT_SIZE
        val pixels = IntArray(plane)
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        val tensor = FloatArray(CHANNELS * plane)
        for (i in 0 until plane) {
            val pixel = pixels[i]
            val r = ((pixel ushr 16) and 0xFF) / 255f
            val g = ((pixel ushr 8) and 0xFF) / 255f
            val b = (pixel and 0xFF) / 255f
            tensor[i] = (r - MEAN_R) / STD_R
            tensor[plane + i] = (g - MEAN_G) / STD_G
            tensor[plane * 2 + i] = (b - MEAN_B) / STD_B
        }
        return tensor
    }

    private fun buildAlphaMaskBitmap(maskData: FloatArray): Bitmap {
        val expected = INPUT_SIZE * INPUT_SIZE
        check(maskData.size >= expected) { "Unexpected mask size: ${maskData.size}" }
        var minVal = Float.POSITIVE_INFINITY
        var maxVal = Float.NEGATIVE_INFINITY
        for (i in 0 until expected) {
            val v = maskData[i]
            if (v < minVal) minVal = v
            if (v > maxVal) maxVal = v
        }
        val range = maxVal - minVal
        check(range > MIN_MASK_RANGE) { "Degenerate cutout saliency map" }

        val alphaPixels = IntArray(expected)
        for (i in 0 until expected) {
            val normalized = ((maskData[i] - minVal) / range).coerceIn(0f, 1f)
            // 轻微抑制极低背景噪点并保留发丝半透明过渡
            val polished = when {
                normalized < BACKGROUND_CUTOFF -> 0f
                normalized > FOREGROUND_SNAP -> 1f
                else -> (normalized - BACKGROUND_CUTOFF) / (FOREGROUND_SNAP - BACKGROUND_CUTOFF)
            }
            val alpha = (polished * 255f).roundToInt().coerceIn(0, 255)
            alphaPixels[i] = alpha shl 24
        }
        return Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888).apply {
            setPixels(alphaPixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        }
    }

    private fun applyAlphaMask(source: Bitmap, maskBitmap: Bitmap): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawBitmap(source, 0f, 0f, null)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        canvas.drawBitmap(
            maskBitmap,
            null,
            Rect(0, 0, source.width, source.height),
            maskPaint,
        )
        return output
    }

    private companion object {
        const val INPUT_SIZE = 320
        const val CHANNELS = 3
        const val INTRA_OP_THREADS = 2

        const val MEAN_R = 0.485f
        const val MEAN_G = 0.456f
        const val MEAN_B = 0.406f
        const val STD_R = 0.229f
        const val STD_G = 0.224f
        const val STD_B = 0.225f

        const val MIN_MASK_RANGE = 1e-5f
        const val BACKGROUND_CUTOFF = 0.08f
        const val FOREGROUND_SNAP = 0.92f
    }
}
