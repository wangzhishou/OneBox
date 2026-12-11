/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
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

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.GpuDelegate
import java.io.File
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * 端侧 U²-Net 主体/人像抠图推理引擎(foss 变体)。
 *
 * foss 不带 LiteRT 2.x(litert-api:2.x 集成 Play 分发被 F-Droid 判为非自由),
 * 改用 LiteRT 经典解释器线 1.4.x(org.tensorflow.lite, SUSS 判定无 Play 引用);
 * 模型文件与其他渠道共用同一份 .tflite, 推理行为一致。
 *
 * 兼容 Apache-2.0 `litert-community/U-2-Net` FP16 `.tflite`(及同规格 U²-Net-P `.tflite`):
 * - 输入:`[1, 3, 320, 320]` float32 NCHW,RGB 顺序,按单图最大值归一化后应用 ImageNet 均值方差归一化
 * - 输出:首个融合显著性图 `[1, 1, 320, 320]`,min-max 归一化后作为软 Alpha 蒙版
 *   经双线性过滤放大回原图分辨率,再以 `DST_IN` 合成透明底 ARGB_8888 位图(自动保留原图透明区域)。
 * - 加速策略:固定在单线程 Dispatcher 上运行以保证 GPU 上下文线程亲和性,
 *   优先 GpuDelegate,创建失败回退 CPU。
 */
@Singleton
class OnnxSubjectCutoutRunner @Inject constructor(
    private val modelStore: OnnxCutoutModelStore,
) {
    // GPU 委托需在同一线程创建、推理与释放,避免跨线程 OpenCL/EGL 上下文失效
    private val inferenceDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "tflite-cutout-worker").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    private var cachedHolder: ModelHolder? = null

    suspend fun removeBackground(source: Bitmap): Bitmap {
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

            val maskData = runInference(inputTensorData)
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

    suspend fun closeSession() = withContext(inferenceDispatcher) {
        closeSessionInternal()
    }

    private suspend fun runInference(inputData: FloatArray): FloatArray =
        withContext(inferenceDispatcher) {
            val holder = getOrCreateHolder()
            holder.model.run(inputData, holder.outputData)
            holder.outputData
        }

    private suspend fun getOrCreateHolder(): ModelHolder {
        check(modelStore.isReady()) { "Cutout model is not downloaded" }
        val path = modelStore.modelPath()
        val existing = cachedHolder
        if (existing != null && existing.path == path) return existing

        closeSessionInternal()
        return createHolder(path).also { cachedHolder = it }
    }

    private fun createHolder(path: String): ModelHolder {
        runCatching {
            val delegate = GpuDelegate()
            val model = Interpreter(
                File(path),
                Interpreter.Options().apply { addDelegate(delegate) },
            )
            return ModelHolder(path, model, delegate)
        }
        return ModelHolder(path, Interpreter(File(path)), null)
    }

    private fun closeSessionInternal() {
        val existing = cachedHolder ?: return
        cachedHolder = null
        runCatching { existing.model.close() }
        existing.gpuDelegate?.let { runCatching { it.close() } }
    }

    private fun bitmapToNchwTensor(bitmap: Bitmap): FloatArray {
        val plane = INPUT_SIZE * INPUT_SIZE
        val pixels = IntArray(plane)
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)

        var maxChannel = 1
        for (i in 0 until plane) {
            val pixel = pixels[i]
            val r = (pixel ushr 16) and 0xFF
            val g = (pixel ushr 8) and 0xFF
            val b = pixel and 0xFF
            if (r > maxChannel) maxChannel = r
            if (g > maxChannel) maxChannel = g
            if (b > maxChannel) maxChannel = b
        }
        val scale = maxChannel.toFloat()

        val tensor = FloatArray(CHANNELS * plane)
        for (i in 0 until plane) {
            val pixel = pixels[i]
            val r = ((pixel ushr 16) and 0xFF) / scale
            val g = ((pixel ushr 8) and 0xFF) / scale
            val b = (pixel and 0xFF) / scale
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

    private class ModelHolder(
        val path: String,
        val model: Interpreter,
        val gpuDelegate: GpuDelegate?,
    ) {
        val outputData: FloatArray = FloatArray(model.getOutputTensor(0).numElements())
    }

    private companion object {
        const val INPUT_SIZE = 320
        const val CHANNELS = 3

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
