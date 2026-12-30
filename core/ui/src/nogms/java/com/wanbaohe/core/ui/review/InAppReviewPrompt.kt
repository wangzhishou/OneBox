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
 * 国内 6 渠道(onebox/xiaomi/yyb/oppo/vivo/huawei)好评引导实现。
 *
 * 三套实现按源集隔离(见 core/ui/build.gradle.kts):
 * - src/google:  走 Play In-App Review;
 * - src/foss:    弹 App 自己的 GitHub 点星引导(F-Droid 分发,无 GMS);
 * - src/nogms:   国内 6 渠道,弹 App 自己的好评引导,点击确认后跳对应应用商店详情页。
 *
 * 与 google / foss 共用 [InAppReviewPromptCore] 的门控和同一份计数:
 * - 5 次成功时刻才考虑,每安装最多 3 次,两次间隔 7 天,失败退避 2 天;
 * - 弹层本身由 feature:app 的 GithubReviewDialogHost 渲染,这里只把"该弹了"发出去。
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
