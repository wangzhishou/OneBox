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

import com.shifenmiao.core.R
import com.shifenmiao.model.remote.VoiceInputConfig
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.user.event.VerifyContactEvent
import com.shifenmiao.network.NetworkBuilder
import com.shifenmiao.network.api.ApiService
import com.shifenmiao.storage.RemoteConfigStorage
import com.shifenmiao.storage.TokenStorage
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.network.HttpErrorBodyParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 语音输入识别器(讯飞 / 百度 / 自建 FunASR,按 RemoteConfig.voiceInput.engine 分流)。
 *
 * 自建链路直接连自家网关反代端点; 讯飞由 App 或网关生成签名 URL;
 * 百度由网关签发短期 API Key, App 直连百度。三条链路密钥都不硬编码进安装包。
 * [start] 建 WebSocket 客户端 + PCM 录音器开始流式识别 →
 * [finish] 用户主动说完(发结束帧,等最终结果)或 [cancel] 放弃。
 * 识别状态经 [state] 输出,录音音量经 [rms] 输出供 UI 脉冲动画。
 */
@Singleton
class VoiceRecognizer @Inject constructor(
    private val apiService: ApiService
) {

    private val _state = MutableStateFlow<AsrState>(AsrState.Idle)

    /** 识别状态:Idle / Listening(本段中间结果) / SegmentFinal(本段定稿) / Finished / Error */
    val state: StateFlow<AsrState> = _state.asStateFlow()

    /**
     * 会话序号: [start] 递增, [cancel] 也递增(作废当前会话)。
     * 客户端只能通过 [publish] 写状态, 上一轮被取消后迟到的回调会被丢弃 ——
     * 否则"面板已划走、最终结果才到"的残留状态会在下次打开面板时把旧文本又回填一遍。
     */
    private val sessionSeq = java.util.concurrent.atomic.AtomicInteger(0)

    private val _rms = MutableStateFlow(0f)

    /** 当前录音音量 0..1 */
    val rms: StateFlow<Float> = _rms.asStateFlow()

    private var client: AsrStreamClient? = null
    private var recorder: PcmAudioRecorder? = null
    private var timeoutJob: Job? = null
    private var scope: CoroutineScope? = null

    @Volatile
    private var finishing = false

    /** 当前会话的状态写入口(见 [sessionPublisher]), 结束超时兜底复用以拿到同一份已定稿累计 */
    private var sessionPublish: (AsrState) -> Unit = {}

    private data class PrepareOutcome(
        val auth: VoiceAsrAuth?,
        val allowFallback: Boolean = false,
    )

    /**
     * 获取本轮连接参数, 引擎在 prepare 阶段固定, 避免远程配置热切换导致客户端与地址不匹配。
     * 百度短期凭证获取失败(网络/5xx/未配置)时自动回退讯飞; 402/403 门控拦截不回退, 避免绕过核验与积分。
     */
    suspend fun prepare(): VoiceAsrAuth? {
        val local = RemoteConfigStorage.getRemoteConfig().voiceInput
        val engine = resolveVoiceInputEngine(local)
        if (engine == VoiceInputEngine.SELF) {
            android.util.Log.i(TAG, "语音输入引擎: self(自建 FunASR, 网关反代) engine=" + local?.engine)
            return VoiceAsrAuth(url = buildSelfAsrUrl(), engine = engine)
        }
        if (engine == VoiceInputEngine.BAIDU) {
            android.util.Log.i(TAG, "语音输入引擎: baidu(短期 API Key 直连) engine=" + local?.engine)
            val outcome = prepareBaiduAuth()
            if (outcome.auth != null) return outcome.auth
            if (!outcome.allowFallback) return null
            android.util.Log.i(TAG, "baidu auth prepare failed, fallback to iflytek")
        }
        return prepareIflytekAuth(local)
    }

    private suspend fun prepareBaiduAuth(): PrepareOutcome {
        return try {
            val response = apiService.getBaiduAsrWsAuth()
            if (!response.isSuccessful) {
                val gateBlocked = handleAuthError(response) == AuthFailureKind.GATE_BLOCKED
                return PrepareOutcome(auth = null, allowFallback = !gateBlocked)
            }
            val auth = response.body()
                ?.takeIf { it.url.isNotBlank() && it.apiKey.isNotBlank() }
                ?.let { VoiceAsrAuth(url = it.url, apiKey = it.apiKey, engine = VoiceInputEngine.BAIDU) }
            PrepareOutcome(auth = auth, allowFallback = auth == null)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            PrepareOutcome(auth = null, allowFallback = true)
        }
    }

    private suspend fun prepareIflytekAuth(local: VoiceInputConfig?): VoiceAsrAuth? {
        android.util.Log.i(TAG, "语音输入引擎: iflytek engine=" + local?.engine)
        val appId = local?.appId
        val apiKey = local?.apiKey
        val apiSecret = local?.apiSecret
        if (!appId.isNullOrBlank() && !apiKey.isNullOrBlank() && !apiSecret.isNullOrBlank()) {
            return VoiceAsrAuth(
                url = IFlytekAuth.buildWsUrl(apiKey, apiSecret),
                appId = appId,
                engine = VoiceInputEngine.IFLYTEK,
            )
        }
        return try {
            val response = apiService.getVoiceAsrWsAuth()
            if (handleAuthError(response) != AuthFailureKind.NONE) return null
            response.body()
                ?.takeIf { it.url.isNotBlank() }
                ?.let { VoiceAsrAuth(url = it.url, appId = it.appId, engine = VoiceInputEngine.IFLYTEK) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** 开始识别: 先建 WebSocket, 收到服务端连接就绪回调后再开麦克风, 60s 上限从开录时算起。 */
    fun start(auth: VoiceAsrAuth, scope: CoroutineScope) {
        cancel()
        this.scope = scope
        val session = sessionSeq.incrementAndGet()
        val publish = sessionPublisher(session)
        sessionPublish = publish
        _state.value = AsrState.Connecting
        val recorderStarted = java.util.concurrent.atomic.AtomicBoolean(false)

        val newClient: AsrStreamClient = when (auth.engine) {
            VoiceInputEngine.SELF -> FunAsrClient(publish = publish)
            VoiceInputEngine.BAIDU -> BaiduAsrClient(publish = publish)
            else -> IFlytekAsrClient(appId = auth.appId, publish = publish)
        }
        client = newClient

        val onReady: () -> Unit = {
            scope.launch {
                if (!recorderStarted.compareAndSet(false, true)) return@launch
                if (sessionSeq.get() != session || finishing) return@launch
                val newRecorder = PcmAudioRecorder()
                recorder = newRecorder
                try {
                    newRecorder.start(
                        onChunk = { chunk ->
                            if (sessionSeq.get() == session) newClient.sendPcm(chunk)
                        },
                        onRms = { rms ->
                            if (sessionSeq.get() == session) _rms.value = rms.toFloat()
                        }
                    )
                } catch (e: Exception) {
                    recorder = null
                    newClient.cancel()
                    publish(AsrState.Error(e.message ?: "recorder start failed"))
                    return@launch
                }
                publish(AsrState.Listening(""))
                timeoutJob?.cancel()
                timeoutJob = scope.launch {
                    delay(MAX_DURATION_MS)
                    finish()
                }
            }
        }

        when (newClient) {
            is FunAsrClient -> newClient.connect(
                wsUrl = auth.url,
                token = resolveAuthToken(),
                onReady = onReady,
            )

            is BaiduAsrClient -> newClient.connect(
                wsUrl = auth.url,
                apiKey = auth.apiKey,
                onReady = onReady,
            )

            is IFlytekAsrClient -> newClient.connect(auth.url, onReady = onReady)
            else -> Unit
        }
    }

    /**
     * 用户主动说完:停录音、发结束帧,最终结果仍经 [state] 回调。
     * 服务端未确认时仅保留草稿，超时与正常终帧共用同一个会话终态判定。
     */
    fun finish() {
        val active = client ?: return
        if (finishing) return
        finishing = true
        timeoutJob?.cancel()
        timeoutJob = null
        recorder?.stop()
        recorder = null
        active.stop()
        val publish = sessionPublish
        timeoutJob = scope?.launch {
            delay(FINISH_TIMEOUT_MS)
            publish(AsrState.TimedOut())
        }
    }

    /** 放弃:立即断开并复位状态(同时作废当前会话, 丢弃迟到的回调) */
    fun cancel() {
        sessionSeq.incrementAndGet()
        finishing = false
        timeoutJob?.cancel()
        timeoutJob = null
        recorder?.stop()
        recorder = null
        client?.cancel()
        client = null
        _rms.value = 0f
        _state.value = AsrState.Idle
    }

    /**
     * 绑定会话的状态写入口: 迟到回调被丢弃; 在生产侧同步累计已定稿分段,
     * 给 Listening/SegmentFinal 带上 committed、给 Finished 带上 fullText(避免 StateFlow 合并丢段)。
     * 讯飞不发 SegmentFinal, committed 恒空, fullText 即其全文。
     */
    private fun sessionPublisher(session: Int): (AsrState) -> Unit {
        val buffer = StringBuilder()
        return publish@{ next ->
            var cancelTimeout = false
            synchronized(buffer) {
                if (sessionSeq.get() != session) return@publish
                val current = _state.value
                if (current.isTerminal) return@publish
                val mapped = when (next) {
                    is AsrState.Listening -> next.copy(committed = buffer.toString())
                    is AsrState.SegmentFinal -> {
                        val merged = appendAsrText(buffer.toString(), next.text)
                        buffer.setLength(0)
                        buffer.append(merged)
                        next.copy(committed = merged)
                    }

                    is AsrState.Finished -> next.copy(fullText = appendAsrText(buffer.toString(), next.text))
                    is AsrState.TimedOut -> {
                        val tail = (current as? AsrState.Listening)?.partialText.orEmpty()
                        AsrState.TimedOut(text = tail, fullText = appendAsrText(buffer.toString(), tail))
                    }
                    else -> next
                }
                _state.value = mapped
                cancelTimeout = mapped.isTerminal
            }
            if (cancelTimeout) {
                timeoutJob?.cancel()
                timeoutJob = null
            }
        }
    }

    private val AsrState.isTerminal: Boolean
        get() = this is AsrState.Finished || this is AsrState.TimedOut || this is AsrState.Error

    private enum class AuthFailureKind { NONE, GATE_BLOCKED, RETRYABLE }

    /** 云端鉴权失败的统一处理; 402/403 标记为 GATE_BLOCKED, 调用方不应回退绕过门控。 */
    private fun handleAuthError(response: Response<*>): AuthFailureKind {
        if (response.isSuccessful) return AuthFailureKind.NONE
        val parsed = HttpErrorBodyParser.parse(response)
        return when {
            parsed.isContactVerificationRequired -> {
                AppEventBus.emit(VerifyContactEvent(source = "voice-asr"))
                AuthFailureKind.GATE_BLOCKED
            }

            parsed.isPointsInsufficient -> {
                AppToastHost.showToast(R.string.no_points)
                AppEventBus.emit(
                    MainClickEvent(
                        from = MainClickEventFrom.VOICE_STUDIO,
                        type = MainShowType.BUY_COFFEE,
                    )
                )
                AuthFailureKind.GATE_BLOCKED
            }

            else -> AuthFailureKind.RETRYABLE
        }
    }

    /** 自建识别地址: 由业务 baseUrl 推导 wss, 走网关反代(识别端口与内网都不出网关) */
    private fun buildSelfAsrUrl(): String = NetworkBuilder.getBaseUrl()
        .replace("https://", "wss://")
        .replace("http://", "ws://")
        .removeSuffix("/") + SELF_ASR_PATH

    /** 与 AuthInterceptor 同源: 登录 JWT 优先, 未登录回退远程配置里的游客 token */
    private fun resolveAuthToken(): String? =
        TokenStorage.getTokenFromLocalStorage()?.takeIf { it.isNotBlank() }
            ?: RemoteConfigStorage.getRemoteConfig().accessToken?.takeIf { it.isNotBlank() }

    companion object {
        /** 联调/线上排查: logcat 过滤 VoiceAsr 可看到本轮用的识别引擎 */
        private const val TAG = "VoiceAsr"

        /** 单次识别上限 60s */
        private const val MAX_DURATION_MS = 60_000L

        /** 结束帧发出后等待终态的上限(自建引擎自身 4s 兜底优先) */
        private const val FINISH_TIMEOUT_MS = 8_000L

        /** 自建语音识别反代端点(Go 网关) */
        private const val SELF_ASR_PATH = "/api/voice/asr/ws"
    }
}
