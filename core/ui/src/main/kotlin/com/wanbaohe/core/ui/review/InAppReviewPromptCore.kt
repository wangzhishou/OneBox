/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.ui.review

import androidx.lifecycle.Lifecycle
import com.t8rin.imagetoolbox.core.settings.domain.SettingsManager
import com.t8rin.imagetoolbox.core.utils.makeLog
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 好评引导的统一门控,与渠道无关。
 *
 * google 渠道弹 Play 托管的评分层,foss 渠道弹 GitHub 点星引导,国内 6 渠道弹应用商店评分引导,三者的"何时弹、弹几次、
 * 多久之内不再弹"完全一致,差异只在 [run] 的 `showPrompt` 参数里——所以这里只放门控,
 * 不放任何渠道 SDK。
 *
 * 门控规则(与 google 渠道原实现一一对应,改动需同步两处文档):
 * - 用户已点击主按钮成功前往评分/点星(IN_APP_REVIEW_COMPLETED)后永久不再弹;
 * - 累计成功时刻达到 [PROMPT_AFTER_MOMENTS] 次才考虑弹;
 * - 每个安装最多发起 [MAX_PROMPTS] 次;
 * - 两次之间至少隔 [PROMPT_COOLDOWN_MS];
 * - 放行后先等 [PROMPT_DELAY_MS] 再弹,并等自定义 Toast 消失,避免压住「打开」按钮或
 *   奖励提示;Activity 不在 RESUMED 就放弃本次。
 *
 * 计数与冷却状态统一维护在全局设置 DataStore(见 SettingsManager 的
 * registerSuccessfulMoment / getInAppReviewPromptCount 等),两个渠道共用同一份,
 * 不会因为渠道判断不同而各记一套。
 */
internal object InAppReviewPromptCore {

    /**
     * 累计成功时刻(保存/压缩解压/测速/转盘/AI 回答/小游戏通关)达到该次数后才考虑弹。
     *
     * 5 次:3 次的门槛对轻度用户太早——刚用两下就催评价,像在收过路费。
     * 注意这个常量所有渠道共用,Play 评分层的门槛一并变成 5。
     */
    private const val PROMPT_AFTER_MOMENTS = 5

    /** 每个安装最多发起弹出的次数 */
    private const val MAX_PROMPTS = 3

    /** 两次弹出的最短间隔(7 天) */
    private val PROMPT_COOLDOWN_MS = TimeUnit.DAYS.toMillis(7)

    /** 发起失败(如弱网/Play 服务异常)后的短退避间隔,不清零成功计数 */
    private val FAILED_COOLDOWN_MS = TimeUnit.DAYS.toMillis(2)

    /** 成功提示/结算动画之后稍作停顿,避免评分层紧跟其后出现显得突兀 */
    private const val PROMPT_DELAY_MS = 1200L

    /** 等自定义 Toast 消失的最长时间:超时就不再等,免得用户已经切到别的页面 */
    private const val MAX_TOAST_WAIT_MS = 5_000L

    /** Toast 等待的轮询间隔 */
    private const val TOAST_POLL_MS = 200L

    /** 防止短时间内的多个成功时刻并发触发重复弹层 */
    private val promptInFlight = AtomicBoolean(false)

    /**
     * 走一次完整门控。
     *
     * @param showPrompt 渠道各自的弹层动作:返回 true 表示已发起(记一次成功并进入冷却),
     *   返回 false 表示渠道侧不可用(无 Play 商店、无浏览器等),按失败处理——进入 2 天短退避
     *   且不清零成功时刻计数,避免每次成功时刻都重试一次注定失败的调用。
     */
    suspend fun run(
        settings: SettingsManager,
        lifecycle: Lifecycle,
        trigger: ReviewPromptTrigger,
        showPrompt: suspend () -> Boolean,
    ) {
        settings.registerSuccessfulMoment()

        if (!promptInFlight.compareAndSet(false, true)) return
        try {
            // 门控判断全部落一行日志:Play 侧弹不弹永远无回调,能观测的只有"我们为什么没发起"
            // 和"发起时 API 是成功还是失败"这两件事(logcat tag: InAppReviewPrompt)
            val completed = settings.isInAppReviewCompleted()
            val moments = settings.getSuccessfulMomentCount()
            val launchedCount = settings.getInAppReviewPromptCount()
            val now = System.currentTimeMillis()
            val lastPromptAt = settings.getInAppReviewLastPromptAt()
            val lastFailedAt = settings.getInAppReviewLastFailedAt()
            val cooldownLeftMs = (lastPromptAt + PROMPT_COOLDOWN_MS - now).coerceAtLeast(0L)
            val failBackoffLeftMs = (lastFailedAt + FAILED_COOLDOWN_MS - now).coerceAtLeast(0L)
            val blockedReason = when {
                completed -> "already_completed"
                moments < PROMPT_AFTER_MOMENTS -> "moments=$moments<${PROMPT_AFTER_MOMENTS}"
                launchedCount >= MAX_PROMPTS -> "launched=$launchedCount>=${MAX_PROMPTS}"
                cooldownLeftMs > 0L -> "cooldown=${cooldownLeftMs / 3_600_000L}h"
                failBackoffLeftMs > 0L -> "fail_backoff=${failBackoffLeftMs / 3_600_000L}h"
                else -> null
            }
            if (blockedReason != null) {
                "skip(trigger=$trigger): $blockedReason".makeLog("InAppReviewPrompt")
                return
            }

            delay(PROMPT_DELAY_MS)
            awaitToastsGone()
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                "skip(trigger=$trigger): activity not resumed".makeLog("InAppReviewPrompt")
                return
            }

            if (showPrompt()) {
                settings.registerInAppReviewPrompted()
                "launch review prompt, trigger=$trigger".makeLog("InAppReviewPrompt")
            } else {
                "prompt unavailable(trigger=$trigger)".makeLog("InAppReviewPrompt")
                settings.registerInAppReviewFailedAttempt()
            }
        } finally {
            promptInFlight.set(false)
        }
    }

    /**
     * 等当前的自定义 Toast 消失再弹:Toast 上可能挂着「打开」按钮或奖励提示
     * (如小游戏通关的积分奖励),和评分层叠在一起会互相遮挡。
     * 有上限地轮询,不做无限等待;保存成功路径本来就在 Toast 消失后才上报,这里通常直接返回。
     */
    private suspend fun awaitToastsGone() {
        val deadline = System.currentTimeMillis() + MAX_TOAST_WAIT_MS
        while (AppToastHost.state.currentToastData != null &&
            System.currentTimeMillis() < deadline
        ) {
            delay(TOAST_POLL_MS)
        }
    }
}
