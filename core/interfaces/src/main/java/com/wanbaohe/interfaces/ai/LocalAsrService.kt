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

package com.wanbaohe.interfaces.ai

import java.io.File
import kotlinx.coroutines.flow.Flow

/**
 * 端侧离线语音转录（ASR）服务抽象。
 *
 * 无 UI 依赖，供录音转写页、AI 聊天语音输入、翻译、提词器及 AgentTool 共享；
 * 海外渠道（google / foss）绑定基于 LiteRT-LM 的实现，国内 6 渠道绑定不支持降级实现。
 * 端侧离线推理豁免登录、核验与积分门控。
 */
interface LocalAsrService {

    /** 当前构建渠道是否支持端侧语音转录。 */
    fun isSupported(): Boolean

    /**
     * 目标模型是否已安装。
     * [modelName] 留空时检查当前渠道的默认活跃模型（`LocalAsrModel.activeModelName`）。
     */
    fun isModelInstalled(modelName: String = ""): Boolean

    /** 预加载指定语音模型；[modelName] 留空时使用当前渠道默认活跃模型。 */
    suspend fun prepare(modelName: String = ""): LocalAsrPrepareResult

    /**
     * 执行一次离线语音转录，流式吐出增量文本并最终发出 [LocalAsrEvent.Completed] 或 [LocalAsrEvent.Failed]。
     */
    fun transcribe(request: LocalAsrRequest): Flow<LocalAsrEvent>

    /** 取消指定 session 的转录推理。 */
    suspend fun cancel(sessionId: String)

    /** 离开语音场景后延迟释放原生模型权重。 */
    fun scheduleRelease()

    /** 立即释放原生模型权重（幂等）。 */
    suspend fun releaseAll()
}

/**
 * 单次端侧转录请求。
 *
 * [wavFile] 与 [audioBytes] 至少提供其一（优先 16kHz 单声道 16-bit PCM WAV）；
 * [modelName] 留空时使用当前渠道默认活跃模型；[prompt] 可选，用于指定转录指令或语种提示。
 */
data class LocalAsrRequest(
    val sessionId: String,
    val wavFile: File? = null,
    val audioBytes: ByteArray? = null,
    val modelName: String = "",
    val prompt: String = DEFAULT_TRANSCRIBE_PROMPT,
    val maxTokens: Int = 1024,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LocalAsrRequest) return false
        return sessionId == other.sessionId &&
            wavFile == other.wavFile &&
            audioBytes.contentEquals(other.audioBytes) &&
            modelName == other.modelName &&
            prompt == other.prompt &&
            maxTokens == other.maxTokens
    }

    override fun hashCode(): Int {
        var result = sessionId.hashCode()
        result = 31 * result + (wavFile?.hashCode() ?: 0)
        result = 31 * result + (audioBytes?.contentHashCode() ?: 0)
        result = 31 * result + modelName.hashCode()
        result = 31 * result + prompt.hashCode()
        result = 31 * result + maxTokens
        return result
    }

    companion object {
        const val DEFAULT_TRANSCRIBE_PROMPT = "Transcribe the following speech accurately."
    }
}

sealed interface LocalAsrPrepareResult {
    data class Success(val loadedModelId: String) : LocalAsrPrepareResult
    data class Failure(val error: LocalAsrError) : LocalAsrPrepareResult
}

sealed interface LocalAsrEvent {
    data class Delta(val text: String) : LocalAsrEvent
    data class Completed(val fullText: String, val finishReason: String? = null) : LocalAsrEvent
    data class Failed(val error: LocalAsrError) : LocalAsrEvent
}

sealed interface LocalAsrError {
    data object UnsupportedChannel : LocalAsrError
    data object ModelFileMissing : LocalAsrError
    data object InvalidAudioInput : LocalAsrError
    data object RuntimeLoadFailed : LocalAsrError
    data object Cancelled : LocalAsrError
    data class Unknown(val message: String) : LocalAsrError
}
