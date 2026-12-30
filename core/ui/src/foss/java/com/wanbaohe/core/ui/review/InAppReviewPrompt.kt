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
import com.t8rin.imagetoolbox.core.di.entryPoint
import com.t8rin.imagetoolbox.core.settings.di.SettingsStateEntryPoint
import com.t8rin.imagetoolbox.core.settings.domain.SettingsManager
import com.t8rin.imagetoolbox.core.utils.makeLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 好评引导,foss(F-Droid)渠道专用实现。
 *
 * foss 包不带 GMS、也不上 Play,评分层无从谈起;这里弹的是 App 自己的 GitHub 点星引导
 * (标题/正文/按钮文案在 core:r 中按渠道分套维护,全量多语言覆盖)。
 *
 * 与 google 渠道共用 [InAppReviewPromptCore] 的门控和同一份计数:
 * - 5 次成功时刻才考虑,每安装最多 3 次,两次间隔 7 天;
 * - 用户一旦点击主按钮前往点星,即标记永久不再弹出;未点满 3 次后也会自然收敛。
 *
 * 弹层本身由 feature:app 的 GithubReviewDialogHost 渲染,这里只把"该弹了"发出去。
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
                    showPrompt = {
                        ReviewPromptUiHost.show(
                            onConfirm = {
                                CoroutineScope(Dispatchers.IO).launch {
                                    runCatching { settings.markInAppReviewCompleted() }
                                }
                            }
                        )
                        true
                    },
                )
            }.onFailure {
                if (it is CancellationException) throw it
                it.makeLog("InAppReviewPrompt")
            }
        }
    }
}
