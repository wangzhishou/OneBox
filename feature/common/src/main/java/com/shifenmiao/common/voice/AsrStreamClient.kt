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

package com.shifenmiao.common.voice

const val VOICE_PROVIDER_IFLYTEK = "iflytek"

/**
 * 流式语音识别客户端契约。
 *
 * 实现:
 * - [IFlytekAsrClient]: App 持网关签名 URL 直连讯飞, 音频 base64 塞 JSON 帧;
 * - [BaiduAsrClient]: App 持网关签发的短期 API Key 直连百度, 音频走二进制帧;
 * - [FunAsrClient]: 连自家网关反代的 FunASR 2pass 服务, 音频走二进制帧。
 * 对上层([VoiceRecognizer] / UI)语义一致: 连接就绪后回调 onReady、上行 PCM、可取消。
 */
interface AsrStreamClient {
    /** 上行一块 16k 单声道 PCM */
    fun sendPcm(chunk: ByteArray)

    /** 说完: 停止上行并请求最终结果 */
    fun stop()

    /** 放弃: 立即断开 */
    fun cancel()
}

/** 一轮云端识别所需的连接参数, 引擎由 [VoiceRecognizer] 在 prepare 阶段固定。 */
data class VoiceAsrAuth(
    val url: String,
    val appId: String = "",
    val apiKey: String = "",
    val engine: VoiceInputEngine = VoiceInputEngine.IFLYTEK,
)

/** 拼接已定稿与新增片段: 汉字之间直接相连, 英文/数字词之间补空格, 避免吞词或粘连。 */
fun appendAsrText(base: String, addition: String): String {
    if (base.isBlank()) return addition
    if (addition.isBlank()) return base
    val a = base.last()
    val b = addition.first()
    val needSpace = when {
        a.isWhitespace() || b.isWhitespace() -> false
        isHanChar(b) && !a.isLetterOrDigit() -> false
        isHanChar(a) && isHanChar(b) -> false
        else -> true
    }
    return if (needSpace) "$base $addition" else base + addition
}

private fun isHanChar(c: Char): Boolean =
    c.code in 0x4E00..0x9FFF || c.code in 0x3400..0x4DBF
