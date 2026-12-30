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

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.model.channel.FlavorType
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.wanbaohe.app.update.openExternalUrl
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.review.AppStoreReviewLauncher
import com.wanbaohe.core.ui.review.ReviewPromptUiHost
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.other.ToastDuration
import kotlinx.coroutines.launch

/**
 * 好评引导弹层,foss(F-Droid)与国内 6 渠道实际会用到。
 *
 * 为什么存在:google 渠道的评分层由 Play 托管(半屏、不离开 App);foss 包不带 GMS
 * 也没有 Play,引导去 GitHub 点星;国内 6 渠道无 GMS,引导跳对应应用商店详情页评分。
 * 文案按渠道拆分为 review_prompt_foss_*（foss）与 review_prompt_store_*（国内）,
 * 统一维护在 core:r 的 20 语言资源中。
 *
 * 是否显示完全由 [ReviewPromptUiHost] 决定(触发时机与 5 次/3 次/7 天门控在
 * InAppReviewPromptCore 里)。挂在 AppContent 的全局弹窗区,与更新弹窗同一层。
 * 弹出一发起即计入次数与 7 天冷却,因此禁用点空白关闭避免误触烧掉额度;
 * 只保留右上角 X、底部「下次再说」与系统返回键三个明确关闭入口;
 * 点击主按钮且成功拉起外部评分/仓库页后,通过 [ReviewPromptUiHost.confirm] 标记永久不再弹出。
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

    val titleRes = if (isFoss) {
        CoreR.string.review_prompt_foss_title
    } else {
        CoreR.string.review_prompt_store_title
    }
    val messageRes = if (isFoss) {
        CoreR.string.review_prompt_foss_message
    } else {
        CoreR.string.review_prompt_store_message
    }
    val confirmRes = if (isFoss) {
        CoreR.string.review_prompt_foss_confirm
    } else {
        CoreR.string.review_prompt_store_confirm
    }

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = ReviewPromptUiHost::dismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(titleRes),
                    modifier = Modifier.weight(1f)
                )
                GlassIconButton(
                    onClick = ReviewPromptUiHost::dismiss,
                    showBackground = false,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = stringResource(R.string.close),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        text = {
            Text(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(messageRes),
                textAlign = TextAlign.Start
            )
        },
        dismissButton = {
            CancelButton(
                text = stringResource(CoreR.string.review_prompt_later),
                onClick = ReviewPromptUiHost::dismiss
            )
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(confirmRes),
                onClick = {
                    val opened = if (isFoss) {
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
                            false
                        } else {
                            true
                        }
                    }
                    if (opened) ReviewPromptUiHost.confirm() else ReviewPromptUiHost.dismiss()
                }
            )
        },
        icon = {
            Icon(
                imageVector = Icons.Outlined.LineStar,
                contentDescription = null
            )
        }
    )
}
