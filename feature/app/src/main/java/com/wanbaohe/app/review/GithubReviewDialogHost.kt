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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.model.channel.FlavorType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.wanbaohe.app.update.openExternalUrl
import com.wanbaohe.base.ui.ConfirmDialog
import com.wanbaohe.core.ui.review.AppStoreReviewLauncher
import com.wanbaohe.core.ui.review.ReviewPromptUiHost
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.other.ToastDuration
import kotlinx.coroutines.launch

/**
 * 好评引导弹层,foss(F-Droid)与国内 6 渠道实际会用到。
 *
 * 为什么存在:google 渠道的评分层由 Play 托管(半屏、不离开 App);foss 包不带 GMS
 * 也没有 Play,引导去 GitHub 点星;国内 6 渠道无 GMS,引导跳对应应用商店详情页评分。
 * 文案 rate_app / rate_app_sub（foss）/ rate_app_store_sub（国内）/ rate 维护在 core:resources 中。
 *
 * 是否显示完全由 [ReviewPromptUiHost] 决定(触发时机与 5 次/3 次/7 天门控在
 * InAppReviewPromptCore 里)。挂在 AppContent 的全局弹窗区,与更新弹窗同一层。
 *
 * google 渠道永远不会把 visible 置 true,所以这里无需排除 google。
 */
@Composable
fun GithubReviewDialogHost() {
    val scope = rememberCoroutineScope()
    if (!ReviewPromptUiHost.visible) return

    val context = LocalContext.current
    val flavor = FlavorType.fromName()
    val isFoss = flavor == FlavorType.FOSS
    // ConfirmDialog 只在首次组合时读取 showDialog,靠"条件渲染 + 固定 true"配对:
    // visible 为 false 时整个组合被移除,下次显示自然重新初始化
    val showDialog = remember { mutableStateOf(true) }

    ConfirmDialog(
        title = stringResource(R.string.rate_app),
        message = stringResource(if (isFoss) R.string.rate_app_sub else R.string.rate_app_store_sub),
        // foss 打开仓库用 "GitHub",国内渠道跳应用商店评分用 "评分"
        confirmButtonText = stringResource(if (isFoss) R.string.github else R.string.rate),
        dismissButtonText = stringResource(R.string.close),
        onConfirm = {
            ReviewPromptUiHost.dismiss()
            if (isFoss) {
                openExternalUrl(context, UrlConstants.GITHUB_REPO)
            } else {
                val failedUri = AppStoreReviewLauncher.openStore(
                    context = context,
                    flavor = flavor.flavorName,
                )
                if (failedUri != null) {
                    scope.launch {
                        AppToastHost.showToast(
                            message = context.getString(R.string.cannot_open_uri, failedUri),
                            duration = ToastDuration.Short
                        )
                    }
                }
            }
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
