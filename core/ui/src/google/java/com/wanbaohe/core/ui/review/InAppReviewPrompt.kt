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

import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.play.core.review.ReviewManagerFactory
import com.t8rin.imagetoolbox.core.di.entryPoint
import com.t8rin.imagetoolbox.core.settings.di.SettingsStateEntryPoint
import com.t8rin.imagetoolbox.core.settings.domain.SettingsManager
import com.t8rin.imagetoolbox.core.utils.makeLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Google Play 应用内评分(In-App Review),google 渠道专用实现。
 *
 * 弹出的是 Play 托管的半屏评分层,不离开 App。注意:
 * Play 对该弹层有频率配额(约每月一次),配额耗尽时 launchReviewFlow 静默不弹、
 * API 不回调结果,所以这里记的是"发起过尝试",不代表用户真的看到了弹层;
 * 冷却时间因此与 Play 配额量级对齐,偶尔烧掉的尝试不算浪费。
 *
 * 触发时机:各类"成功时刻"经 [ReviewPromptHost.notifySuccess] 汇总到这里,由
 * AppActivity 绑定 Activity 后调用。门控(达标次数、每安装上限、冷却期)统一在
 * [InAppReviewPromptCore] 里,这里只负责"向 Play 发起"这一个动作。
 * 国内 6 渠道见 src/nogms 的应用商店评分引导,foss 渠道见 src/foss 的 GitHub 点星引导。
 */
object InAppReviewPrompt {

    fun maybePrompt(activity: ComponentActivity, trigger: ReviewPromptTrigger) {
        activity.lifecycleScope.launch {
            runCatching {
                var settingsManager: SettingsManager? = null
                activity.entryPoint<SettingsStateEntryPoint> {
                    settingsManager = this.settingsManager
                }
                val settings = settingsManager ?: return@runCatching

                InAppReviewPromptCore.run(
                    settings = settings,
                    lifecycle = activity.lifecycle,
                    trigger = trigger,
                    showPrompt = { launchPlayReviewFlow(activity, trigger) },
                )
            }.onFailure {
                if (it is CancellationException) throw it
                it.makeLog("InAppReviewPrompt")
            }
        }
    }

    /**
     * 向 Play 发起评分层。
     *
     * @return true 表示 request 成功、已交给 Play 去弹;false 表示没有 Play 商店/服务异常,
     *   调用方按失败处理(进入 2 天短退避且不清零成功计数,避免每次成功时刻都重试一次注定失败的 Play IPC)。
     */
    private suspend fun launchPlayReviewFlow(
        activity: ComponentActivity,
        trigger: ReviewPromptTrigger,
    ): Boolean {
        val manager = ReviewManagerFactory.create(activity)
        val task = suspendCancellableCoroutine { continuation ->
            manager.requestReviewFlow().addOnCompleteListener {
                continuation.resume(it)
            }
        }
        if (!task.isSuccessful) {
            "request failed(trigger=$trigger): ${task.exception?.message}"
                .makeLog("InAppReviewPrompt")
            return false
        }
        manager.launchReviewFlow(activity, task.result)
        return true
    }
}
