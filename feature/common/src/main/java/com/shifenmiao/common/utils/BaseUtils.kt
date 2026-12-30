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

package com.shifenmiao.common.utils

import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.core.R
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.ai.Conversation
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.points.ConsumePoints
import com.shifenmiao.model.points.ConsumePointsEvent
import com.shifenmiao.model.points.RewardPoints
import com.shifenmiao.model.points.RewardPointsEvent
import com.shifenmiao.model.user.Login
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.storage.TokenStorage
import com.wanbaohe.core.model.user.RefreshUserEvent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.t8rin.imagetoolbox.core.utils.getString
import kotlin.math.roundToInt

object BaseUtils {

    fun getNameByType(type: Int): String {
        return when (type) {
            ListItemType.PROMPT.id -> ListItemType.PROMPT.title
            ListItemType.HTML.id -> ListItemType.HTML.title
            ListItemType.WECHAT.id -> ListItemType.WECHAT.title
            ListItemType.VIDEO.id -> ListItemType.VIDEO.title
            ListItemType.AGENT.id -> ListItemType.AGENT.title
            ListItemType.BLOG.id -> ListItemType.BLOG.title
            ListItemType.NOTE.id -> ListItemType.NOTE.title
            else -> ListItemType.NORMAL.title
        }
    }


    fun getDisplayName(nickname: String, username: String): String {
        return nickname.ifEmpty {
            username
        }
    }

    fun canConsumePoints(inputText: String = ""): Boolean {
        TokenStorage.getLoginInfo()?.let { login ->
            StringUtils.calculateTokens(inputText).let { tokens ->
                return (login.user.points ?: 0) >= tokenToPoints(tokens) * 3
            }
        }
        return false
    }

    /**
     * 1000个tokens 价值0.2元钱，0.5元钱500个积分，大概1个tokens多少积分？
     * 1个token大概值0.2个积分。
     */
    fun tokenToPoints(token: Int): Int {
        return (token * AppSharedStorage.loadBasePoints()).roundToInt()
    }

    fun tokenToPoints(token: Int, degree: Float): Int {
        return (token * AppSharedStorage.loadBasePoints() * degree).roundToInt()
    }

    private fun showPointsToast(consumePoints: ConsumePoints) {
        if (!AppSharedStorage.loadIsShowPointsTips()) {
            return
        }
        AppToastHost.showToast(
            getString(R.string.consume_points, consumePoints.points)
        )
    }

    fun showRewardPointsToast(points: Int) {
        if (points <= 0) return
        AppToastHost.showToast(
            AppContext.getContext().getString(R.string.reward_points, points)
        )
    }

    private fun showRewardToast(rewardPoints: RewardPoints) {
        showRewardPointsToast(rewardPoints.points)
    }

    fun consumePoints(
        degree: Int,
        desc: String = "",
        source: String = "",
        showToast: Boolean = false
    ) {
        // 0 分不发请求:服务端对 points 有 required 校验,发过去只会收获 400 日志噪音
        if (degree <= 0) return
        val consumePoints = ConsumePoints().apply {
            this.points = degree
            this.desc = desc
            this.source = source
        }
        AppEventBus.emit(
            ConsumePointsEvent(consumePoints = consumePoints, onSuccess = {
                if (showToast) {
                    showPointsToast(consumePoints)
                }
            })
        )
    }

    fun consumePointsByToken(
        token: Int,
        conversation: Conversation,
        desc: String = "",
    ) {
        val points = tokenToPoints(token, conversation.engine.model.basePoints)
        // 短回复按倍率四舍五入后为 0 分(如 15 tokens × 0.1 × 0.2 = 0.3),
        // 本就不该扣,直接跳过,避免无效的 consume-points 400
        if (points <= 0) return
        val consumePoints = ConsumePoints().apply {
            this.points = points
            this.desc = desc
            this.source = conversation.engine.model.name
        }
        AppEventBus.emit(ConsumePointsEvent(consumePoints = consumePoints, onSuccess = {
            showPointsToast(consumePoints)
        }))
    }

    fun rewardPoints(
        points: Int,
        desc: String = "",
        source: String = "",
        bizId: String = "",
        proofHash: String = "",
        integrityToken: String = "",
        showToast: Boolean = true,
        onSuccess: () -> Unit = {},
        onFailure: (String) -> Unit = {},
        onFailureWithCode: ((httpCode: Int?, errorCode: String, message: String) -> Unit)? = null,
    ) {
        val rewardPoints = RewardPoints().apply {
            this.points = points
            this.desc = desc
            this.source = source
            this.bizId = bizId
            this.proofHash = proofHash
            this.integrityToken = integrityToken
        }
        AppEventBus.emit(
            RewardPointsEvent(
                rewardPoints = rewardPoints,
                onSuccess = {
                    if (showToast) {
                        showRewardToast(rewardPoints)
                    }
                    onSuccess()
                },
                onFailure = {
                    AppToastHost.showFailureToast(it)
                    onFailure(it)
                },
                onFailureWithCode = { code, errorCode, msg ->
                    if (code == 429 && FlavorType.fromName() == FlavorType.FOSS) {
                        AppToastHost.showToast(R.string.foss_daily_reward_cap_toast)
                    } else {
                        AppToastHost.showFailureToast(msg)
                    }
                    onFailureWithCode?.invoke(code, errorCode, msg) ?: onFailure(msg)
                },
            )
        )
    }

    fun refreshUserProfile(
        onSuccess: (Login) -> Unit = {},
        onFailure: (String) -> Unit = {},
    ) {
        if (!TokenStorage.isLogin()) return
        AppEventBus.emit(
            RefreshUserEvent(
                onSuccess = onSuccess,
                onFailure = onFailure,
            )
        )
    }

    fun isShowById(miniProgramId: Int): Boolean = true

    fun isHiddenId(id: Int): Boolean = false

    fun isShowByIdString(miniProgramId: String?): Boolean = true

}
