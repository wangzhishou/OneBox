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

package com.wanbaohe.ai.asr

import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.TensorBuffer
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.interfaces.ai.LocalAsrRequest
import com.wanbaohe.litert.LiteRtEnvironmentProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.InflaterInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONObject

/** 仅适配仓库列出的 Whisper Tiny 30s i8 容器。该模型暴露 encode/decode，不能创建聊天会话。 */
@Singleton
class WhisperTranscriber @Inject constructor(
    private val storage: AppStorageRegistry,
    private val environment: LiteRtEnvironmentProvider,
) {
    private val lock = Mutex()
    private var cachedSignature: String? = null
    private var cachedGraphFile: File? = null
    private var cachedVocab: Array<String>? = null

    fun segments(path: String, request: LocalAsrRequest, cancelled: () -> Boolean): Flow<String> = flow {
        lock.withLock {
            val source = File(path)
            val dir = storage.prepare(StorageDirectory.LLM_INFERENCE_CACHE)
            val (graph, vocabulary) = resolveUnpacked(source, dir)
            val env = environment.getEnvironment()
            CompiledModel.create(graph.path, CompiledModel.Options(Accelerator.CPU), env).use { model ->
                Decoder(model).use { decoder ->
                    readWindows(request, cancelled) { pcm ->
                        val text = decoder.decode(WhisperFeatures.extract(pcm), vocabulary, cancelled)
                        if (text.isNotBlank()) emit(text)
                    }
                }
            }
        }
    }.flowOn(Dispatchers.Default)

    /** 复用已解包的 `.tflite` 与词表，避免每次转写重复拷贝 40MB+ 临时图文件。 */
    private fun resolveUnpacked(source: File, dir: File): Pair<File, Array<String>> {
        val signature = "${source.name}_${source.length()}_${source.lastModified()}"
        val cachedGraph = cachedGraphFile
        val cachedTokens = cachedVocab
        if (cachedSignature == signature && cachedGraph != null && cachedGraph.isFile && cachedTokens != null) {
            return cachedGraph to cachedTokens
        }
        val target = File(dir, "whisper_cache_${signature.hashCode().toUInt().toString(16)}.tflite")
        // 清理历史版本的解包缓存
        dir.listFiles()?.forEach { existing ->
            if (existing.name.startsWith("whisper-") ||
                (existing.name.startsWith("whisper_cache_") && existing != target)
            ) {
                existing.delete()
            }
        }
        val vocabulary = unpack(source, target, skipGraphCopy = target.isFile && target.length() > 0L)
        cachedSignature = signature
        cachedGraphFile = target
        cachedVocab = vocabulary
        return target to vocabulary
    }

    // 工坊预处理输出固定 44 字节 WAV 头。分段读取，避免长录音一次性进入内存。
    private suspend fun readWindows(
        request: LocalAsrRequest,
        cancelled: () -> Boolean,
        process: suspend (ShortArray) -> Unit,
    ) {
        val audio = request.wavFile?.inputStream() ?: requireNotNull(request.audioBytes).inputStream()
        java.io.DataInputStream(audio.buffered()).use { input ->
            val header = ByteArray(44)
            input.readFully(header)
            val wav = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            require(wav.getInt(24) == 16000 && wav.getShort(22).toInt() == 1 && wav.getShort(34).toInt() == 16)
            val bytes = ByteArray(16000 * 2 * 20)
            while (!cancelled()) {
                currentCoroutineContext().ensureActive()
                var used = 0
                while (used < bytes.size) {
                    val read = input.read(bytes, used, bytes.size - used)
                    if (read <= 0) break
                    used += read
                }
                if (used == 0) break
                val pcm = ShortArray(used / 2)
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm)
                if (pcm.any { kotlin.math.abs(it.toInt()) > 64 }) process(pcm)
            }
        }
    }

    // 校验 LITERTLM 容器结构与 TFL3 魔数，避免硬编码特定版本字节数在模型小更新时崩溃。
    private fun unpack(source: File, target: File, skipGraphCopy: Boolean): Array<String> {
        val compressed = RandomAccessFile(source, "r").use { input ->
            val fileLen = input.length()
            require(fileLen > 280L) { "Invalid LiteRT-LM container size" }
            val header = ByteArray(280)
            input.readFully(header)
            val fields = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            require(String(header, 0, 8) == "LITERTLM" && fields.getLong(88) == fileLen)
            val start = fields.getLong(96)
            val tokens = fields.getLong(216)
            val end = fields.getLong(208)
            val compressedSize = end - tokens - 8L
            require(
                start in 280L until fileLen &&
                    tokens in 280L until start &&
                    compressedSize in 1L..(4L * 1024 * 1024) &&
                    end <= start
            ) { "Unexpected LiteRT-LM section offsets" }
            input.seek(start + 4)
            require(input.readInt() == 0x54464c33) { "Missing TFL3 flatbuffer magic" }
            if (!skipGraphCopy) {
                val tmp = File(target.parentFile, "${target.name}.tmp")
                try {
                    input.seek(start)
                    tmp.outputStream().use { out ->
                        val buffer = ByteArray(65536)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            out.write(buffer, 0, count)
                        }
                    }
                    if (target.exists()) target.delete()
                    check(tmp.renameTo(target)) { "Failed to persist unpacked whisper graph" }
                } finally {
                    if (tmp.exists()) tmp.delete()
                }
            }
            input.seek(tokens + 8)
            ByteArray(compressedSize.toInt()).also(input::readFully)
        }
        val json = InflaterInputStream(compressed.inputStream()).use { stream ->
            val data = ByteArrayOutputStream()
            val buffer = ByteArray(16384)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                require(data.size() + count < 4 * 1024 * 1024)
                data.write(buffer, 0, count)
            }
            JSONObject(data.toString("UTF-8"))
        }
        val vocab = json.getJSONObject("model").getJSONObject("vocab")
        val tokens = Array(EOT + 1) { "" }
        for (key in vocab.keys()) {
            val id = vocab.getInt(key)
            if (id in tokens.indices) tokens[id] = key
        }
        return tokens
    }

    /** 同一文件复用输入输出张量、因果掩码和约 25 MiB 的解码缓冲。 */
    private class Decoder(private val model: CompiledModel) : AutoCloseable {
        private val buffers = mutableListOf<TensorBuffer>()
        private val data = ByteBuffer.allocateDirect(CONTEXT * VOCAB * 4).order(ByteOrder.nativeOrder())
        private val causalMask = FloatArray(CONTEXT * CONTEXT) {
            if (it % CONTEXT > it / CONTEXT) -10000f else 0f
        }
        private val audio by lazy { model.createInputBuffers("encode").also { buffers.addAll(it) } }
        private val encoded by lazy { model.createOutputBuffers("encode").also { buffers.addAll(it) } }
        private val inputs by lazy { model.createInputBuffers("decode").also { buffers.addAll(it) } }
        private val output by lazy { model.createOutputBuffers("decode").also { buffers.addAll(it) } }

        suspend fun decode(features: FloatArray, vocab: Array<String>, cancelled: () -> Boolean): String {
            audio.single().writeFloat(features)
            model.run(audio, encoded, "encode")
            inputs[0].writeFloat(encoded.single().readFloat())
            val ids = IntArray(CONTEXT) { EOT }
            ids[0] = 50258
            ids[2] = 50359
            ids[3] = 50363
            inputs[2].writeFloat(causalMask)
            val logits = data.asFloatBuffer()
            val generated = IntArray(CONTEXT)
            var generatedCount = 0
            var step = 0
            while (step < CONTEXT - 1 && !cancelled()) {
                currentCoroutineContext().ensureActive()
                inputs[1].writeInt(ids)
                model.run(inputs, output, "decode")
                data.clear()
                output.single().read(data)
                val base = step * VOCAB
                if (step == 0) {
                    ids[1] = (50259..50357).maxBy { logits[base + it] }
                    step = 3
                    continue
                }
                var next = EOT
                for (id in 0 until EOT) if (logits[base + id] > logits[base + next]) next = id
                if (next == EOT) break
                ids[++step] = next
                generated[generatedCount++] = next
                if (hasRepetitionLoop(generated, generatedCount)) {
                    // 静音或噪声下贪心解码陷入循环时截断尾段重复
                    generatedCount = trimTrailingLoop(generated, generatedCount)
                    break
                }
            }
            val text = ByteArrayOutputStream()
            for (i in 0 until generatedCount) {
                for (ch in vocab[generated[i]]) text.write(byteValues[ch.code])
            }
            return text.toString("UTF-8").trim()
        }

        private fun hasRepetitionLoop(tokens: IntArray, count: Int): Boolean {
            if (count >= 4 &&
                tokens[count - 1] == tokens[count - 2] &&
                tokens[count - 2] == tokens[count - 3] &&
                tokens[count - 3] == tokens[count - 4]
            ) return true
            for (period in 2..6) {
                if (count < period * 3) continue
                var repeated = true
                for (offset in 0 until period * 2) {
                    if (tokens[count - 1 - offset] != tokens[count - 1 - offset - period]) {
                        repeated = false
                        break
                    }
                }
                if (repeated) return true
            }
            return false
        }

        private fun trimTrailingLoop(tokens: IntArray, count: Int): Int {
            for (period in 1..6) {
                if (count < period * 3) continue
                var repeated = true
                for (offset in 0 until period * 2) {
                    if (tokens[count - 1 - offset] != tokens[count - 1 - offset - period]) {
                        repeated = false
                        break
                    }
                }
                if (repeated) return (count - period * 2).coerceAtLeast(0)
            }
            return count
        }

        override fun close() {
            buffers.forEach { it.close() }
        }
    }

    private companion object {
        const val CONTEXT = 128
        const val VOCAB = 51865
        const val EOT = 50257
        // GPT-2 byte-level BPE 将不可打印字节依次映射到 U+0100 之后。
        val byteValues = IntArray(512).also { map ->
            var extra = 256
            for (byte in 0..255) {
                val code = if (byte in 33..126 || byte in 161..172 || byte in 174..255) byte else extra++
                map[code] = byte
            }
        }
    }
}
