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

import android.util.Log
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.jsonStringOf
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString.Companion.toByteString

/**
 * 百度实时语音识别大模型客户端。
 *
 * Go 网关只负责签发短期 API Key, App 直连百度并上传 16k 单声道 PCM 二进制帧。
 * `MID_TEXT` 作为当前句中间结果, `FIN_TEXT` 作为单句定稿, 发送 `FINISH` 后等服务端回完最终结果并主动关连接。
 * 实时采集本身已按物理时间节奏到达, OkHttp `send` 非阻塞入队即可: 不开额外发送线程、不做人为 sleep, 消除发送漂移。
 */
class BaiduAsrClient(
    private val publish: (AsrState) -> Unit,
) : AsrStreamClient {

    private val sendLock = Any()
    private var webSocket: WebSocket? = null

    private val sn = UUID.randomUUID().toString()
    private var segmentSeq = 0
    private var partialText = ""

    @Volatile
    private var opened = false

    @Volatile
    private var endRequested = false

    @Volatile
    private var cancelled = false

    @Volatile
    private var finished = false

    fun connect(wsUrl: String, apiKey: String, onReady: () -> Unit = {}) {
        val separator = if (wsUrl.contains('?')) "&" else "?"
        val url = wsUrl + separator + "sn=" + sn
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .build()
        webSocket = sharedHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                var shouldRecord = false
                var failedToStart = false
                synchronized(sendLock) {
                    if (cancelled) {
                        webSocket.close(1000, "cancel")
                        return
                    }
                    if (!webSocket.send(buildStartFrame())) {
                        failedToStart = true
                    } else {
                        opened = true
                        if (endRequested) {
                            webSocket.send(END_FRAME)
                        } else {
                            shouldRecord = true
                        }
                    }
                }
                if (failedToStart) {
                    publishError("asr start frame failed")
                } else if (shouldRecord) {
                    Log.i(TAG, "baidu ws ready sn=$sn")
                    onReady()
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (cancelled || finished) return
                Log.i(TAG, "baidu ws closed code=$code reason=$reason endRequested=$endRequested sn=$sn")
                if (endRequested) {
                    finish()
                } else {
                    publishError("WebSocket closed ($code)")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "baidu ws failure endRequested=$endRequested sn=$sn httpCode=${response?.code}", t)
                if (cancelled) return
                // 已主动发 FINISH 后连接异常断开, 用当前中间结果收尾保留尾句, 不报错吞字
                if (endRequested) {
                    finish()
                } else {
                    publishError(t.message ?: "WebSocket failure")
                }
            }
        })
    }

    /** 实时 PCM 由录音线程直接按序交给 OkHttp; 与 stop() 共用锁保证音频帧严格先于 FINISH。 */
    override fun sendPcm(chunk: ByteArray) {
        var overflow = false
        synchronized(sendLock) {
            if (cancelled || finished || endRequested || !opened) return
            val ws = webSocket ?: return
            overflow = !ws.send(chunk.toByteString())
        }
        if (overflow) {
            Log.e(TAG, "baidu uplink send buffer full sn=$sn")
            publishError("asr uplink send buffer full")
        }
    }

    override fun stop() {
        synchronized(sendLock) {
            if (cancelled || finished || endRequested) return
            endRequested = true
            if (opened) webSocket?.send(END_FRAME)
        }
    }

    override fun cancel() {
        val ws: WebSocket?
        synchronized(sendLock) {
            if (cancelled) return
            cancelled = true
            ws = webSocket
            webSocket = null
        }
        runCatching {
            if (opened && !finished) ws?.send(CANCEL_FRAME)
            if (ws != null && !ws.close(1000, "cancel")) ws.cancel()
        }
    }

    private fun buildStartFrame(): String = jsonStringOf(
        mapOf(
            "type" to "START",
            "data" to mapOf(
                "model" to "qianfan-asr-v1",
                "format" to "pcm",
                "sample" to PcmAudioRecorder.SAMPLE_RATE,
            )
        )
    )

    private fun handleMessage(text: String) {
        if (cancelled || finished) return
        try {
            val root = AppJson.parseToJsonElement(text) as? JsonObject ?: return
            fun str(key: String): String? = (root[key] as? JsonPrimitive)?.contentOrNull
            val errorCode = (root["err_no"] as? JsonPrimitive)?.intOrNull
                ?: str("err_no")?.toIntOrNull()
                ?: 0
            val logId = str("log_id").orEmpty()
            if (errorCode != 0) {
                val errMsg = str("err_msg").orEmpty()
                when {
                    errorCode == CANCEL_ACK_CODE -> Unit
                    errorCode in NON_FATAL_SENTENCE_CODES -> {
                        // 官方协议: 单句报错不影响后续句子, 丢弃该句草稿继续收音
                        Log.w(TAG, "baidu sentence error code=$errorCode msg=$errMsg logId=$logId sn=$sn")
                        partialText = ""
                        publish(AsrState.Listening(""))
                    }

                    else -> {
                        Log.e(TAG, "baidu fatal error code=$errorCode msg=$errMsg logId=$logId sn=$sn")
                        publishError("$errorCode: $errMsg")
                    }
                }
                return
            }

            val recognized = str("result").orEmpty()
            when (str("type")) {
                "MID_TEXT" -> {
                    partialText = recognized
                    publish(AsrState.Listening(recognized))
                }

                "FIN_TEXT" -> {
                    partialText = ""
                    if (recognized.isNotBlank()) {
                        publish(AsrState.SegmentFinal(recognized, ++segmentSeq))
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "baidu parse frame failed sn=$sn", e)
        }
    }

    private fun publishError(message: String) {
        synchronized(sendLock) {
            if (cancelled || finished) return
            finished = true
        }
        publish(AsrState.Error(message))
        runCatching { webSocket?.close(1000, "asr error") }
    }

    private fun finish() {
        val tail: String
        synchronized(sendLock) {
            if (finished) return
            finished = true
            tail = partialText
            partialText = ""
        }
        publish(AsrState.Finished(tail))
    }

    private companion object {
        const val TAG = "BaiduAsr"
        const val CANCEL_ACK_CODE = -3014

        /** 官方错误码表: 单句报错不影响后续识别, 不能关闭整轮连接 */
        val NON_FATAL_SENTENCE_CODES = setOf(-3005, -3003, -3013)

        const val END_FRAME = "{\"type\":\"FINISH\"}"
        const val CANCEL_FRAME = "{\"type\":\"CANCEL\"}"

        /** 进程内共享连接池与调度线程, 多轮录音复用 TLS/连接资源 */
        val sharedHttpClient = OkHttpClient.Builder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }
}
