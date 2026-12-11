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

package com.wanbaohe.ocr.data

import android.graphics.Bitmap
import com.wanbaohe.ocr.domain.PixelPoint
import com.wanbaohe.ocr.domain.PpOcrSpec
import com.wanbaohe.ocr.domain.RecognizedLine
import com.wanbaohe.ocr.domain.orderReadingLines
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.GpuDelegate
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.min

/**
 * 基于 LiteRT 经典解释器(1.4.x, org.tensorflow.lite)的 PP-OCRv6 Small 端侧文字识别引擎(foss 变体)。
 *
 * foss 不带 LiteRT 2.x(litert-api:2.x 集成 Play 分发被 F-Droid 判为非自由);
 * 模型文件与其他渠道共用同一份 .tflite 模型包, 推理行为一致。
 *
 * - 检测:固定 `[1, 3, 640, 640]`(保持宽高比缩放,右侧/底部以归一化零值填充)
 * - 识别:固定高 48,按自然宽度自动落入 320 / 640 / 960 三档静态模型并按需懒加载;超宽行自动分段拼接
 * - 加速:所有模型绑定在单线程 Dispatcher 上保证 GPU 线程亲和性,GPU 关闭精度损失(FP32),失败回退 CPU
 */
@Singleton
class PpOcrV6Engine @Inject constructor(
    private val modelStore: OcrModelStore,
) {
    private val inferenceDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "tflite-ocr-worker").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    private val openCvLock = Any()
    private var openCvLoaded = false

    private var loadedPackId: String? = null
    private var detection: ModelHolder? = null
    private var orientation: ModelHolder? = null
    private var orientationChecked = false
    private val recognizers = HashMap<Int, ModelHolder>()
    private var labels: List<String> = emptyList()

    suspend fun recognize(bitmap: Bitmap): List<RecognizedLine> = withContext(inferenceDispatcher) {
        ensureOpenCv()
        ensureBaseModels()

        val argb = if (bitmap.config == Bitmap.Config.ARGB_8888) {
            bitmap
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        }
        val rgba = Mat()
        val bgr = Mat()
        Utils.bitmapToMat(argb, rgba)
        Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR)
        rgba.release()
        if (argb !== bitmap) argb.recycle()

        try {
            val detModel = detection ?: error("detection model missing")
            val found = detect(detModel, bgr)
            val lines = found.mapNotNull { box -> readLine(bgr, box.corners) }
            orderReadingLines(lines)
        } finally {
            bgr.release()
        }
    }

    suspend fun closeModels() = withContext(inferenceDispatcher) {
        closeModelsInternal()
    }

    private fun closeModelsInternal() {
        loadedPackId = null
        detection?.close()
        detection = null
        orientation?.close()
        orientation = null
        orientationChecked = false
        recognizers.values.forEach { it.close() }
        recognizers.clear()
        labels = emptyList()
    }

    private fun detect(detModel: ModelHolder, bgr: Mat): List<DetectedBox> {
        val targetSize = PpOcrSpec.DET_SIZE
        val ratio = min(
            targetSize.toDouble() / bgr.cols().coerceAtLeast(1),
            targetSize.toDouble() / bgr.rows().coerceAtLeast(1),
        )
        val scaledWidth = (bgr.cols() * ratio).toInt().coerceIn(1, targetSize)
        val scaledHeight = (bgr.rows() * ratio).toInt().coerceIn(1, targetSize)

        val resized = Mat()
        Imgproc.resize(bgr, resized, Size(scaledWidth.toDouble(), scaledHeight.toDouble()))
        val tensor = resized.toPaddedImageNetTensor(targetSize, targetSize)
        resized.release()

        val output = detModel.run(tensor)
        val scaleX = scaledWidth.toFloat() / bgr.cols()
        val scaleY = scaledHeight.toFloat() / bgr.rows()
        return DetectionDecoder.boxes(
            probability = output,
            mapWidth = targetSize,
            mapHeight = targetSize,
            scaleX = scaleX,
            scaleY = scaleY,
            imageWidth = bgr.cols(),
            imageHeight = bgr.rows(),
        )
    }

    private fun readLine(source: Mat, corners: FloatArray): RecognizedLine? {
        val crop = TextLineCropper.crop(source, corners) ?: return null
        return try {
            val oriented = correctOrientation(crop)
            try {
                val (text, confidence) = recognizeLineText(oriented)
                if (text.isBlank() || confidence < PpOcrSpec.MIN_CONFIDENCE) {
                    null
                } else {
                    RecognizedLine(
                        text = text,
                        confidence = confidence,
                        corners = List(CORNER_COUNT) { index ->
                            PixelPoint(corners[index * 2], corners[index * 2 + 1])
                        },
                    )
                }
            } finally {
                if (oriented !== crop) oriented.release()
            }
        } finally {
            crop.release()
        }
    }

    private fun correctOrientation(crop: Mat): Mat {
        val oriModel = orientation ?: return crop
        val resized = Mat()
        Imgproc.resize(
            crop,
            resized,
            Size(PpOcrSpec.ORI_WIDTH.toDouble(), PpOcrSpec.ORI_HEIGHT.toDouble()),
        )
        val scores = probabilities(
            oriModel.run(resized.toPaddedImageNetTensor(PpOcrSpec.ORI_WIDTH, PpOcrSpec.ORI_HEIGHT)),
        )
        resized.release()
        val flip = scores.size > PpOcrSpec.ORI_FLIP_INDEX &&
            scores[PpOcrSpec.ORI_FLIP_INDEX] > PpOcrSpec.ORI_FLIP_THRESH &&
            scores[PpOcrSpec.ORI_FLIP_INDEX] > scores[0]
        if (!flip) return crop
        val rotated = Mat()
        Core.rotate(crop, rotated, Core.ROTATE_180)
        return rotated
    }

    private fun recognizeLineText(crop: Mat): Pair<String, Float> {
        val naturalWidth = ceil(PpOcrSpec.REC_HEIGHT * crop.cols() / crop.rows().toFloat())
            .toInt()
            .coerceAtLeast(1)
        if (naturalWidth <= PpOcrSpec.REC_BUCKET_960) {
            return recognizeSegment(crop, naturalWidth)
        }
        // 超出 960 宽的长行按等宽窗口切片识别后拼接,避免强行压缩导致字形模糊
        val maxChunkCols = ((crop.rows().toLong() * PpOcrSpec.REC_BUCKET_960) / PpOcrSpec.REC_HEIGHT)
            .toInt()
            .coerceAtLeast(1)
        val combined = StringBuilder()
        var weightedConf = 0f
        var charCount = 0
        var offset = 0
        while (offset < crop.cols()) {
            val sliceWidth = min(maxChunkCols, crop.cols() - offset)
            val slice = Mat(crop, Rect(offset, 0, sliceWidth, crop.rows()))
            try {
                val segNaturalWidth = ceil(PpOcrSpec.REC_HEIGHT * sliceWidth / crop.rows().toFloat())
                    .toInt()
                    .coerceIn(1, PpOcrSpec.REC_BUCKET_960)
                val (segText, segConf) = recognizeSegment(slice, segNaturalWidth)
                if (segText.isNotEmpty()) {
                    combined.append(segText)
                    weightedConf += segConf * segText.length
                    charCount += segText.length
                }
            } finally {
                slice.release()
            }
            offset += sliceWidth
        }
        val avgConfidence = if (charCount == 0) 0f else weightedConf / charCount
        return combined.toString() to avgConfidence
    }

    private fun recognizeSegment(crop: Mat, naturalWidth: Int): Pair<String, Float> {
        val bucketWidth = when {
            naturalWidth <= PpOcrSpec.REC_BUCKET_320 -> PpOcrSpec.REC_BUCKET_320
            naturalWidth <= PpOcrSpec.REC_BUCKET_640 -> PpOcrSpec.REC_BUCKET_640
            else -> PpOcrSpec.REC_BUCKET_960
        }
        val targetWidth = naturalWidth.coerceIn(1, bucketWidth)
        val resized = Mat()
        Imgproc.resize(crop, resized, Size(targetWidth.toDouble(), PpOcrSpec.REC_HEIGHT.toDouble()))
        val tensor = resized.toPaddedRecognitionTensor(bucketWidth, PpOcrSpec.REC_HEIGHT)
        resized.release()

        val recModel = getOrCreateRecognizer(bucketWidth)
        val output = recModel.run(tensor)
        return decodeCtc(output, labels)
    }

    private fun ensureOpenCv() {
        if (openCvLoaded) return
        synchronized(openCvLock) {
            if (openCvLoaded) return
            check(OpenCVLoader.initLocal()) { "OpenCV native library failed to load" }
            openCvLoaded = true
        }
    }

    private fun ensureBaseModels() {
        val activePackId = modelStore.activePackId()
        if (loadedPackId != null && loadedPackId != activePackId) {
            closeModelsInternal()
        }
        loadedPackId = activePackId
        if (labels.isEmpty()) {
            labels = loadLabels()
        }
        if (detection == null) {
            detection = createModelHolder(PpOcrSpec.DET_FILE)
        }
        if (!orientationChecked) {
            orientationChecked = true
            if (modelStore.hasOptionalFile(PpOcrSpec.ORI_FILE)) {
                orientation = runCatching { createModelHolder(PpOcrSpec.ORI_FILE) }.getOrNull()
            }
        }
    }

    private fun getOrCreateRecognizer(bucketWidth: Int): ModelHolder {
        recognizers[bucketWidth]?.let { return it }
        val fileName = when (bucketWidth) {
            PpOcrSpec.REC_BUCKET_320 -> PpOcrSpec.REC_320_FILE
            PpOcrSpec.REC_BUCKET_640 -> PpOcrSpec.REC_640_FILE
            else -> PpOcrSpec.REC_960_FILE
        }
        return createModelHolder(fileName).also { recognizers[bucketWidth] = it }
    }

    private fun createModelHolder(fileName: String): ModelHolder {
        val path = modelStore.file(fileName).absolutePath
        // PP-OCRv6-Small 在 GPU 上必须关闭精度损失(默认 FP16 容忍会导致部分识别掉点)
        runCatching {
            val delegate = GpuDelegate(
                GpuDelegate.Options().setPrecisionLossAllowed(false),
            )
            val model = Interpreter(
                File(path),
                Interpreter.Options().apply { addDelegate(delegate) },
            )
            return ModelHolder(model, delegate)
        }
        return ModelHolder(Interpreter(File(path)), null)
    }

    private fun loadLabels(): List<String> {
        val raw = modelStore.file(PpOcrSpec.DICT_FILE).readText()
        return Json.decodeFromString<List<String>>(raw)
    }

    private class ModelHolder(
        private val model: Interpreter,
        private val gpuDelegate: GpuDelegate?,
    ) {
        // 用 direct ByteBuffer 做 I/O: run(FloatArray) 会按数组 rank 触发 resizeInput
        // reshape(模型 rank 4 vs 数组 rank 1), XNNPack 无法 reshape 直接分配失败;
        // ByteBuffer 不参与形状推断, 与 litert2 变体的 TensorBuffer 语义一致。
        private val inputBuffer: ByteBuffer =
            ByteBuffer.allocateDirect(model.getInputTensor(0).numBytes()).order(ByteOrder.nativeOrder())
        private val outputBuffer: ByteBuffer =
            ByteBuffer.allocateDirect(model.getOutputTensor(0).numBytes()).order(ByteOrder.nativeOrder())
        private val outputSize: Int = model.getOutputTensor(0).numElements()

        fun run(input: FloatArray): FloatArray {
            inputBuffer.clear()
            inputBuffer.asFloatBuffer().put(input)
            outputBuffer.clear()
            model.run(inputBuffer, outputBuffer)
            outputBuffer.rewind()
            return FloatArray(outputSize).also { outputBuffer.asFloatBuffer().get(it) }
        }

        fun close() {
            runCatching { model.close() }
            gpuDelegate?.let { runCatching { it.close() } }
        }
    }

    private companion object {
        const val CORNER_COUNT = 4
    }
}

private fun Mat.toPaddedImageNetTensor(targetWidth: Int, targetHeight: Int): FloatArray =
    fillPaddedChw(targetWidth, targetHeight) { channel, value ->
        val mean = when (channel) {
            0 -> PpOcrSpec.MEAN_B
            1 -> PpOcrSpec.MEAN_G
            else -> PpOcrSpec.MEAN_R
        }
        val std = when (channel) {
            0 -> PpOcrSpec.STD_B
            1 -> PpOcrSpec.STD_G
            else -> PpOcrSpec.STD_R
        }
        (value - mean) / std
    }

private fun Mat.toPaddedRecognitionTensor(targetWidth: Int, targetHeight: Int): FloatArray =
    fillPaddedChw(targetWidth, targetHeight) { _, value ->
        (value - PpOcrSpec.REC_SHIFT) / PpOcrSpec.REC_SHIFT
    }

private fun Mat.fillPaddedChw(
    targetWidth: Int,
    targetHeight: Int,
    normalize: (channel: Int, value: Float) -> Float,
): FloatArray {
    val srcHeight = min(rows(), targetHeight)
    val srcWidth = min(cols(), targetWidth)
    val plane = targetHeight * targetWidth
    val data = FloatArray(CHANNELS_INT * plane) // 默认 0f,即归一化零值填充右侧/底部
    val row = ByteArray(cols() * CHANNELS_INT)
    for (y in 0 until srcHeight) {
        get(y, 0, row)
        val rowOffset = y * targetWidth
        for (x in 0 until srcWidth) {
            val offset = rowOffset + x
            val base = x * CHANNELS_INT
            for (channel in 0 until CHANNELS_INT) {
                val sample = (row[base + channel].toInt() and 0xFF) / PpOcrSpec.BYTE_SCALE
                data[channel * plane + offset] = normalize(channel, sample)
            }
        }
    }
    return data
}

private fun decodeCtc(output: FloatArray, labels: List<String>): Pair<String, Float> {
    if (labels.isEmpty() || output.isEmpty()) return "" to 0f
    // characters.json 已包含索引 0 的 blank 及末尾空格
    val classes = labels.size
    if (output.size % classes != 0) return "" to 0f
    val steps = output.size / classes
    val text = StringBuilder()
    var confidenceSum = 0f
    var kept = 0
    var previous = -1
    for (step in 0 until steps) {
        val offset = step * classes
        var best = 0
        var bestValue = Float.NEGATIVE_INFINITY
        for (index in 0 until classes) {
            val value = output[offset + index]
            if (value > bestValue) {
                bestValue = value
                best = index
            }
        }
        if (best == previous) continue
        previous = best
        if (best == PpOcrSpec.BLANK_INDEX) continue
        val label = labels.getOrNull(best) ?: continue
        text.append(label)
        confidenceSum += bestValue
        kept += 1
    }
    val confidence = if (kept == 0) 0f else confidenceSum / kept
    return text.toString() to confidence
}

private fun probabilities(values: FloatArray): FloatArray {
    if (values.isEmpty()) return values
    val sum = values.sum()
    val already = values.all { it in 0f..1f } && kotlin.math.abs(sum - 1f) < PROBABILITY_TOLERANCE
    if (already) return values
    val peak = values.max()
    val shifted = FloatArray(values.size) { exp(values[it] - peak) }
    val normalizer = shifted.sum().coerceAtLeast(Float.MIN_VALUE)
    return FloatArray(values.size) { shifted[it] / normalizer }
}

private const val CHANNELS_INT = 3
private const val PROBABILITY_TOLERANCE = 0.05f
