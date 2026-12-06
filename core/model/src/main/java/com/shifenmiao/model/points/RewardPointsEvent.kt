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

package com.shifenmiao.model.points

import com.shifenmiao.model.user.Login
import retrofit2.Response

class RewardPointsEvent(
    var onSuccess: (str: Response<Login>) -> Unit = { _ -> },
    var onFailure: (str: String) -> Unit = { _ -> },
    /**
     * 带 HTTP 状态码与服务端稳定业务错误码 (`error.code`, 如 `INVALID_GAME_SESSION`) 的失败回调。
     * 网络异常/超时时 `httpCode` 为 null、`errorCode` 为空串。
     */
    var onFailureWithCode: ((httpCode: Int?, errorCode: String, message: String) -> Unit)? = null,
    var rewardPoints: RewardPoints = RewardPoints()
) {
    fun notifyFailure(httpCode: Int?, errorCode: String, message: String) {
        onFailureWithCode?.invoke(httpCode, errorCode, message) ?: onFailure(message)
    }
}

