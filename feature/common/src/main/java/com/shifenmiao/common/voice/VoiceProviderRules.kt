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

import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.remote.VoiceInputConfig
import com.shifenmiao.storage.TokenStorage

/** 后台 `voiceInput.engine` 取值: 自建识别(经网关反代) */
const val VOICE_ENGINE_SELF = "self"

/** 后台 `voiceInput.engine` 取值: 百度实时语音识别大模型 */
const val VOICE_ENGINE_BAIDU = "baidu"

/** 本轮语音输入实际使用的引擎 */
enum class VoiceInputEngine { SELF, BAIDU, SYSTEM }

/**
 * 语音输入引擎判定(UI 与识别器共用同一入口, 避免规则散落)。
 *
 * - 海外渠道: 恒走系统语音识别(`SYSTEM`)。
 * - 国内 `engine = "self"` 且已登录: 自建 FunASR(网关 WS 只认用户 JWT); 未登录则落回百度并触发登录门控。
 * - 国内其余情况(含 `engine = "baidu"`、旧的 `"iflytek"` 或未下发): 统一走百度实时识别,
 *   所有百度入口在开始前统一走登录/核验/积分门控, 未登录弹登录, 不做静默回退。
 */
fun resolveVoiceInputEngine(voiceInput: VoiceInputConfig?): VoiceInputEngine {
    if (FlavorType.fromName().isOverseas) return VoiceInputEngine.SYSTEM
    return if (voiceInput?.engine == VOICE_ENGINE_SELF && TokenStorage.isLogin()) {
        VoiceInputEngine.SELF
    } else {
        VoiceInputEngine.BAIDU
    }
}
