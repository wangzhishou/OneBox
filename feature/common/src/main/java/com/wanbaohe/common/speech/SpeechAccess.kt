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

package com.wanbaohe.common.speech

import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.core.R
import com.shifenmiao.model.ai.event.MainClickEvent
import com.shifenmiao.model.ai.event.MainClickEventFrom
import com.shifenmiao.model.ai.event.MainShowType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.tts.TTSConfig
import com.shifenmiao.model.user.event.VerifyContactEvent
import com.shifenmiao.tts.service.TTSService
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.network.GatewayHttpException
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** 显式语音操作共用的准入与计费。缓存和直连不进入 beforeProxyRequest。 */
object SpeechAccess {
    const val SOURCE_VOICE_ASR = "voice-asr"
    private const val SOURCE = "voice-studio"

    fun cost(text: String) = BaseUtils.tokenToPoints(StringUtils.calculateTokens(text))

    private fun insufficient() {
        AppToastHost.showToast(R.string.no_points)
        AppEventBus.emit(MainClickEvent(from = MainClickEventFrom.VOICE_STUDIO, type = MainShowType.BUY_COFFEE))
    }

    suspend fun authorize(points: Int, source: String = SOURCE): Boolean = withContext(Dispatchers.Main.immediate) {
        suspendCancellableCoroutine { continuation ->
            fun finish(granted: Boolean) {
                if (continuation.isActive) continuation.resume(granted)
            }
            ActionUtils.ensureLoginAndCheckPoints(
                source = source,
                point = points,
                requireVerified = true,
                onLoginFailure = { finish(false) },
                onVerifyDismiss = { finish(false) },
                onPointsFailure = {
                    if (continuation.isActive) insufficient()
                    finish(false)
                },
                onSuccess = { finish(true) },
            )
        }
    }

    fun charge(points: Int, source: String = SOURCE) {
        if (points > 0) BaseUtils.consumePoints(degree = points, source = source, desc = source)
    }

    suspend fun synthesize(service: TTSService, config: TTSConfig, text: String, tag: String): File? {
        var bill: Int? = null
        var denied = false
        val result = service.synthesizeWithConfig(config, text, tag = tag) {
            val points = cost(text)
            denied = !authorize(points)
            check(!denied)
            bill = points
        }
        if (denied) return null
        if (bill != null) {
            val error = (result.exceptionOrNull() as? GatewayHttpException)?.error
            when {
                error?.isContactVerificationRequired == true -> {
                    AppEventBus.emit(VerifyContactEvent(source = SOURCE))
                    return null
                }
                error?.isPointsInsufficient == true -> {
                    insufficient()
                    return null
                }
                result.isSuccess -> charge(requireNotNull(bill))
            }
        }
        return result.getOrThrow()
    }
}
