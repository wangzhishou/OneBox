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

package com.wanbaohe.adwatch.component

import android.app.Activity
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnStart
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.storage.RemoteConfigStorage
import com.shifenmiao.storage.TokenStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.tencent.mmkv.MMKV
import com.wanbaohe.adwatch.R
import com.wanbaohe.adwatch.ads.AdWatchAds
import com.wanbaohe.adwatch.ads.RewardedAdController
import com.wanbaohe.adwatch.ads.RewardedAdStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * 广告看看看主组件: 播放激励广告, 看完发系统积分。
 *
 * 发积分走现成通道 [BaseUtils.rewardPoints](服务端按 bizId 幂等),
 * 每日上限计数存 MMKV 按日期重置。未登录也能看; 激励到账后先记一笔待领取,
 * 广告关掉再弹出登录(页内可去注册), 登录或注册成功后把待领取积分发出去。
 */
class AdWatchComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val rewardedAdController: RewardedAdController,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val mmkv by lazy { MMKV.mmkvWithID("ad_watch") }

    val adStatus: StateFlow<RewardedAdStatus> = rewardedAdController.status

    /** 本条广告是否已经记过奖励, 防止 SDK 重复回调 */
    private val rewardRecorded = AtomicBoolean(false)

    /** 激励已经入账, 等广告关掉再发积分或弹登录, 避免被全屏广告盖住 */
    private var settleAfterClose = false

    private var settleJob: Job? = null

    /**
     * 最近一次从服务端 /user/me 同步到的实时积分基准及单调请求序号:
     * 仅接受来自服务端的新鲜响应并按序号防乱序回写, 绝不回退到本地缓存做“余额增长=本次到账”判断。
     */
    private val syncSeq = AtomicLong(0L)
    @Volatile
    private var lastAppliedSyncSeq = 0L
    @Volatile
    private var syncedServerPoints: Int? = null
    @Volatile
    private var syncedUserId: String? = null

    private val _uiState = MutableStateFlow(
        AdWatchUiState(
            rewardPoints = rewardPoints,
            watchedToday = watchedToday(),
            remainingToday = remainingToday(),
            unclaimedPoints = pendingPoints(),
        )
    )
    val uiState = _uiState.asStateFlow()

    /** 单次奖励积分: 远程配置 adWatchRewardPoints, 未下发默认 15 (与服务端一致) */
    private val rewardPoints: Int
        get() = RemoteConfigStorage.getRemoteConfig().adWatchRewardPoints
            ?: AdWatchAds.DEFAULT_REWARD_POINTS

    /** 是否已切换至第三方平台 SSV 服务端回调入账模式 */
    private val isSsvEnabled: Boolean
        get() = RemoteConfigStorage.getRemoteConfig().adWatchSsvEnabled == true

    private fun currentUserId(): String? {
        if (!TokenStorage.isLogin()) return null
        return TokenStorage.getLoginInfo()?.user?.id?.takeIf { it > 0 }?.toString()
    }

    init {
        if (remainingToday() > 0) {
            rewardedAdController.preload(currentUserId())
        }
        if (TokenStorage.isLogin()) {
            flushPending()
            syncCurrentPointsFromServer()
        }
        lifecycle.doOnStart {
            if (isSsvEnabled && TokenStorage.isLogin()) {
                syncCurrentPointsFromServer()
            }
        }
    }

    private fun syncCurrentPointsFromServer() {
        componentScope.launch {
            fetchFreshServerPoints()
        }
    }

    /** 顺序等待单次 /user/me 响应, 并用单调序号防止并发请求乱序回写 syncedServerPoints */
    private suspend fun fetchFreshServerPoints(): Int? {
        val uid = currentUserId() ?: return null
        val reqSeq = syncSeq.incrementAndGet()
        val login = withTimeoutOrNull(SERVER_SYNC_TIMEOUT_MS) {
            suspendCancellableCoroutine<com.shifenmiao.model.user.Login?> { cont ->
                val finished = AtomicBoolean(false)
                BaseUtils.refreshUserProfile(
                    onSuccess = { resp ->
                        if (finished.compareAndSet(false, true) && cont.isActive) {
                            cont.resume(resp)
                        }
                    },
                    onFailure = {
                        if (finished.compareAndSet(false, true) && cont.isActive) {
                            cont.resume(null)
                        }
                    },
                )
            }
        } ?: return null
        if (currentUserId() != uid) return null
        val latest = login.user.points ?: return null
        synchronized(syncSeq) {
            if (reqSeq >= lastAppliedSyncSeq) {
                lastAppliedSyncSeq = reqSeq
                syncedUserId = uid
                syncedServerPoints = latest
            }
        }
        return latest
    }

    private fun todayKey(): String = "count_${LocalDate.now()}"

    private fun watchedToday(): Int = mmkv.decodeInt(todayKey(), 0)

    private fun remainingToday(): Int =
        (AdWatchAds.DAILY_LIMIT - watchedToday()).coerceAtLeast(0)

    private fun pendingPoints(): Int = mmkv.decodeInt(KEY_PENDING, 0)

    private fun publishCounts() {
        _uiState.update {
            it.copy(
                rewardPoints = rewardPoints,
                watchedToday = watchedToday(),
                remainingToday = remainingToday(),
                unclaimedPoints = pendingPoints(),
            )
        }
    }

    /** 点击「观看」: SSV 模式下先引导登录确保 userId 透传准确, 再校验当日次数并播放激励广告。 */
    fun onWatchClick(activity: Activity) {
        if (isSsvEnabled && !TokenStorage.isLogin()) {
            ActionUtils.showToast(R.string.ad_watch_login_to_claim)
            ActionUtils.showLogin(source = SOURCE) {
                rewardedAdController.preload(currentUserId())
                publishCounts()
            }
            return
        }
        if (TokenStorage.isLogin()) {
            flushPending()
        }
        if (remainingToday() <= 0) {
            if (!TokenStorage.isLogin() && pendingPoints() > 0) {
                settleJob?.cancel()
                promptLoginToClaim()
            } else {
                ActionUtils.showToast(R.string.ad_watch_daily_limit_reached)
            }
            return
        }
        if (_uiState.value.isShowing) return
        settleJob?.cancel()
        rewardRecorded.set(false)
        settleAfterClose = false
        // 仅使用同一账号本次会话已从服务端拉取的新鲜基准; 未拿到或切号则保持 null, 不回退过期本地缓存
        val uid = currentUserId()
        val pointsBaseline: Int? = if (uid != null && uid == syncedUserId) syncedServerPoints else null
        _uiState.update { it.copy(isShowing = true) }
        rewardedAdController.show(
            activity = activity,
            userId = currentUserId(),
            onEarned = {
                if (!rewardRecorded.compareAndSet(false, true)) return@show
                componentScope.launch { onRewardEarned(pointsBaseline) }
            },
            onClosed = {
                componentScope.launch { finishShowing(pointsBaseline) }
            },
            onError = {
                componentScope.launch {
                    val shouldSettle = settleAfterClose
                    settleAfterClose = false
                    _uiState.update { it.copy(isShowing = false) }
                    if (shouldSettle) {
                        scheduleSettle(pointsBaseline)
                    } else if (!rewardRecorded.get()) {
                        ActionUtils.showToast(R.string.ad_watch_ad_not_ready)
                    }
                }
            },
        )
    }

    /** 激励到账: 计入今日次数; SSV 模式由服务端异步入账, 旧模式保留挂起补发。 */
    private fun onRewardEarned(pointsBaseline: Int?) {
        mmkv.encode(todayKey(), watchedToday() + 1)
        if (!isSsvEnabled) {
            mmkv.encode(KEY_PENDING, pendingPoints() + rewardPoints)
        }
        publishCounts()
        if (_uiState.value.isShowing) {
            settleAfterClose = true
        } else {
            scheduleSettle(pointsBaseline)
        }
    }

    private fun finishShowing(pointsBaseline: Int?) {
        val shouldSettle = settleAfterClose
        settleAfterClose = false
        _uiState.update { it.copy(isShowing = false) }
        if (remainingToday() > 0) {
            rewardedAdController.preload(currentUserId())
        }
        if (shouldSettle) {
            scheduleSettle(pointsBaseline)
        }
    }

    /** 等广告页退场后再同步余额(SSV)或发积分/弹登录 */
    private fun scheduleSettle(pointsBaseline: Int?) {
        settleJob?.cancel()
        settleJob = componentScope.launch {
            delay(300.milliseconds)
            if (isSsvEnabled) {
                refreshPointsAfterSsv(pointsBaseline)
            } else if (TokenStorage.isLogin()) {
                flushPending()
            } else if (pendingPoints() > 0) {
                promptLoginToClaim()
            }
        }
    }

    /**
     * SSV 服务端入账后逐个等待响应的退避轮询刷新 /user/me:
     * - 每次必须等上一次请求完成/超时后再进入下一轮退避, 避免并发乱序;
     * - 仅当播放前已取得新鲜服务端基准 [pointsBaseline] 且最新余额高于基准时, 才提示本次到账 [rewardPoints];
     * - 若播放前未取得服务端基准 ([pointsBaseline] == null), 仅静默同步最新余额, 不做“余额增长=本次到账”的误判。
     */
    private suspend fun refreshPointsAfterSsv(pointsBaseline: Int?) {
        if (!TokenStorage.isLogin()) return
        val expectedPoints = rewardPoints
        for (waitMs in SSV_POLL_BACKOFF_MS) {
            if (!TokenStorage.isLogin()) return
            if (waitMs > 0L) {
                delay(waitMs.milliseconds)
            }
            val latest = fetchFreshServerPoints() ?: continue
            if (pointsBaseline != null && latest > pointsBaseline) {
                BaseUtils.showRewardPointsToast(expectedPoints)
                return
            }
            // 无新鲜基准时至少同步到最新服务端余额即可, 避免误报到账提示
            if (pointsBaseline == null && waitMs >= SSV_POLL_BACKOFF_MS[1]) {
                return
            }
        }
    }

    /** 登录页自带注册入口, 成功回调里把挂起的积分发出去 */
    private fun promptLoginToClaim() {
        ActionUtils.showToast(R.string.ad_watch_login_to_claim)
        ActionUtils.showLogin(source = SOURCE) { flushPending() }
    }

    /**
     * 服务端按 ad_watch 单次固定分值发奖, 因此 N 条待领积分必须拆成 N 次独立请求(各带独立幂等 bizId),
     * 避免合并成一笔只发一次分值, 或因 req.Points 超过 max_per_request 被拒后丢失本地挂起记录。
     */
    private fun flushPending() {
        if (!TokenStorage.isLogin()) return
        val points = pendingPoints()
        if (points <= 0) return
        mmkv.encode(KEY_PENDING, 0)
        publishCounts()

        val unitPoints = rewardPoints
        val count = ((points + unitPoints - 1) / unitPoints).coerceAtLeast(1)
        val finished = AtomicInteger(0)
        val succeeded = AtomicInteger(0)
        repeat(count) {
            BaseUtils.rewardPoints(
                points = unitPoints,
                desc = REWARD_DESC,
                source = SOURCE,
                bizId = UUID.randomUUID().toString(),
                showToast = false,
                onSuccess = {
                    succeeded.incrementAndGet()
                    notifyBatchDoneIfNeeded(finished, succeeded, count, unitPoints)
                },
                onFailure = {
                    notifyBatchDoneIfNeeded(finished, succeeded, count, unitPoints)
                },
            )
        }
    }

    private fun notifyBatchDoneIfNeeded(
        finished: AtomicInteger,
        succeeded: AtomicInteger,
        count: Int,
        unitPoints: Int,
    ) {
        if (finished.incrementAndGet() == count) {
            val earned = succeeded.get() * unitPoints
            if (earned > 0) BaseUtils.showRewardPointsToast(earned)
        }
    }

    /** 加载失败后重试 */
    fun retryLoad() {
        rewardedAdController.preload(currentUserId())
    }

    private companion object {
        const val SOURCE = "ad_watch"
        const val REWARD_DESC = "Rewarded ad completion reward"
        const val KEY_PENDING = "pending_points"
        const val SERVER_SYNC_TIMEOUT_MS = 8_000L
        val SSV_POLL_BACKOFF_MS = longArrayOf(0L, 1500L, 3000L, 5000L)
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
        ): AdWatchComponent
    }
}
