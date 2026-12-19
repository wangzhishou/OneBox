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

    fun segments(path: String, request: LocalAsrRequest, cancelled: () -> Boolean): Flow<String> = flow {
        lock.withLock {
            val dir = storage.prepare(StorageDirectory.LLM_INFERENCE_CACHE)
            val graph = File.createTempFile("whisper-", ".tflite", dir)
            try {
                val vocabulary = unpack(File(path), graph)
                val env = environment.getEnvironment()
                CompiledModel.create(graph.path, CompiledModel.Options(Accelerator.CPU), env).use { model ->
                    Decoder(model).use { decoder ->
                        readWindows(request, cancelled) { pcm ->
                            val text = decoder.decode(WhisperFeatures.extract(pcm), vocabulary, cancelled)
                            if (text.isNotBlank()) emit(text)
                        }
                    }
                }
            } finally {
                graph.delete()
            }
        }
    }.flowOn(Dispatchers.Default)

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

    // 此版本容器的 FlatBuffer 区间表。仅接受已知布局，读取大小设上限。
    private fun unpack(source: File, target: File): Array<String> {
        val compressed = RandomAccessFile(source, "r").use { input ->
            val header = ByteArray(280)
            input.readFully(header)
            val fields = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            require(String(header, 0, 8) == "LITERTLM" && fields.getLong(88) == input.length())
            val start = fields.getLong(96)
            val tokens = fields.getLong(216)
            val end = fields.getLong(208)
            require(start == 688128L && tokens == 32768L && end in (tokens + 8)..start && input.length() == 41804416L)
            input.seek(start + 4)
            require(input.readInt() == 0x54464c33)
            input.seek(start)
            target.outputStream().use { out ->
                val buffer = ByteArray(65536)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    out.write(buffer, 0, count)
                }
            }
            input.seek(tokens + 8)
            ByteArray((end - tokens - 8).toInt()).also(input::readFully)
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
        for (key in vocab.keys()) tokens[vocab.getInt(key)] = key
        return tokens
    }

    /** 同一文件复用输入输出张量和约 25 MiB 的解码缓冲。 */
    private class Decoder(private val model: CompiledModel) : AutoCloseable {
        private val buffers = mutableListOf<TensorBuffer>()
        private val data = ByteBuffer.allocateDirect(CONTEXT * VOCAB * 4).order(ByteOrder.nativeOrder())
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
            inputs[2].writeFloat(FloatArray(CONTEXT * CONTEXT) {
                if (it % CONTEXT > it / CONTEXT) -10000f else 0f
            })
            val logits = data.asFloatBuffer()
            val text = ByteArrayOutputStream()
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
                for (ch in vocab[next]) text.write(byteValues[ch.code])
            }
            return text.toString("UTF-8").trim()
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
