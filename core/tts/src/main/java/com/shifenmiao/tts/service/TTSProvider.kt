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

package com.shifenmiao.tts.service

import com.shifenmiao.model.tts.TTSConfig
import com.shifenmiao.model.tts.TTSProviderDescriptor
import com.shifenmiao.model.tts.TTSSpeechRequest
import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SpeechVoiceOption
import java.io.File
import kotlinx.coroutines.CancellationException

/**
 * 新增引擎只需实现本接口并通过 Hilt @IntoSet 注册，无需修改中央调度逻辑。
 */
interface TTSProvider {
    val descriptor: TTSProviderDescriptor

    suspend fun synthesize(
        config: TTSConfig,
        request: TTSSpeechRequest,
    ): Result<ByteArray>

    /**
     * 直接合成并写入目标文件；默认回退到 [synthesize]，文件型引擎（如系统 TTS）可覆写以零拷贝落盘。
     */
    suspend fun synthesizeToFile(
        config: TTSConfig,
        request: TTSSpeechRequest,
        outputFile: File,
    ): Result<Unit> = try {
        val bytes = synthesize(config, request).getOrThrow()
        require(bytes.isNotEmpty()) { "TTS provider returned empty audio" }
        outputFile.parentFile?.mkdirs()
        outputFile.writeBytes(bytes)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    /** 必须与 synthesize 的实际路由选择保持一致。 */
    fun isProxyRoute(config: TTSConfig): Boolean

    /** 检查当前引擎及配置是否立即可用（缺 Key、缺离线模型、渠道不支持等）。 */
    suspend fun checkStatus(config: TTSConfig): SpeechEngineStatus = SpeechEngineStatus.Ready

    /** 动态获取可选音色（系统 TTS 读本机语音包、端侧模型读配置、云端返回预置列表）。 */
    suspend fun listVoices(config: TTSConfig): List<SpeechVoiceOption> =
        descriptor.supportedVoices.map { voiceId ->
            SpeechVoiceOption(
                id = voiceId,
                displayName = voiceId,
                isLocal = descriptor.supportsOffline,
            )
        }
}
