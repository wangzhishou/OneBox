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

package com.wanbaohe.app.review

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.shifenmiao.core.constants.UrlConstants
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.wanbaohe.app.update.openExternalUrl
import com.wanbaohe.base.ui.ConfirmDialog
import com.wanbaohe.core.ui.review.ReviewPromptUiHost

/**
 * 好评引导弹层,foss(F-Droid)渠道实际会用到。
 *
 * 为什么存在:google 渠道的评分层由 Play 托管(半屏、不离开 App),foss 包不带 GMS
 * 也没有 Play,只能在 App 内自己弹一层引导用户去 GitHub 点星。文案 rate_app /
 * rate_app_sub / rate 是 core:resources 里现成的(37 个语言全覆盖),与上游
 * ImageToolbox 的同类弹层一致。
 *
 * 是否显示完全由 [ReviewPromptUiHost] 决定(触发时机与 5 次/3 次/30 天门控在
 * InAppReviewPromptCore 里)。挂在 AppContent 的全局弹窗区,与更新弹窗同一层。
 *
 * 其他渠道:google 渠道永远不会把 visible 置 true;国内 6 渠道的 maybePrompt 是空实现。
 * 这里不加渠道判断——状态不置位,这个 Composable 就什么都不渲染。
 */
@Composable
fun GithubReviewDialogHost() {
    if (!ReviewPromptUiHost.visible) return

    val context = LocalContext.current
    // ConfirmDialog 只在首次组合时读取 showDialog,靠"条件渲染 + 固定 true"配对:
    // visible 为 false 时整个组合被移除,下次显示自然重新初始化
    val showDialog = remember { mutableStateOf(true) }

    ConfirmDialog(
        title = stringResource(R.string.rate_app),
        message = stringResource(R.string.rate_app_sub),
        // 确认按钮用 "GitHub" 而不是 rate_app 那组的 "评分":这里点下去是打开仓库,
        // 按钮写"评分"会让用户以为要打分。github 键 44 个语言全覆盖,零新增翻译成本
        confirmButtonText = stringResource(R.string.github),
        dismissButtonText = stringResource(R.string.close),
        onConfirm = {
            ReviewPromptUiHost.dismiss()
            openExternalUrl(context, UrlConstants.GITHUB_REPO)
        },
        onDismiss = ReviewPromptUiHost::dismiss,
        showDialog = showDialog,
        icon = {
            Icon(
                imageVector = Icons.Outlined.LineStar,
                contentDescription = null
            )
        }
    )
}
