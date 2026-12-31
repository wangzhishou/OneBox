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

package com.wanbaohe.app.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.shifenmiao.common.handle.LocalUrlNavigator
import com.shifenmiao.storage.AppSharedStorage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSync
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.shifenmiao.core.R as CoreR

/**
 * 启动弹窗式更新提醒。
 *
 * 是否弹完全由远程配置决定（见 [shouldShowUpdateDialog]）：
 * - 未下发 / 普通模式 dialogEnabled != true：不弹，只保留角标与设置页副标题；
 * - dialogForVersionBelow / minSupportedVersionCode：把弹窗收窄到指定版本段的老装机；
 * - forceUpdate = true：强制升级模式，无「稍后」按钮、返回键与点外部不可关闭，
 *   仅保留「退出应用」出口；点「立即更新」打开外部链接后弹窗仍保留（强制模式只走外部链接，
 *   不做站内深链跳转），打开失败时在弹窗内展示错误提示供用户重试。
 *
 * 挂在 AppContent 的全局弹窗区（与隐私弹窗同一层），
 * 远程配置要在用户同意隐私后才会拉取，所以不会盖住首次启动的合规弹窗。
 */
@Composable
fun AppUpdateDialogHost() {
    val context = LocalContext.current
    val urlNavigator = LocalUrlNavigator.current
    val checker = remember(context) { openSourceReleaseChecker(context) }
    val release by checker.latestRelease.collectAsState()
    val appUpdateConfig = rememberAppUpdateConfig()
    val isForce = appUpdateConfig?.forceUpdate == true

    // 普通模式本次启动回答过就不再弹；强制模式不受 answeredThisSession 限制，配置切为强制可立即弹出
    var answeredThisSession by rememberSaveable { mutableStateOf(false) }
    var openFailed by remember { mutableStateOf(false) }
    val showDialog = remember { mutableStateOf(false) }

    LaunchedEffect(release, appUpdateConfig, answeredThisSession) {
        val next = (isForce || !answeredThisSession) && shouldShowUpdateDialog(
            isNewer = release?.isNewer == true,
            tag = release?.tag.orEmpty(),
            localVersionCode = currentVersionCode(context),
            config = appUpdateConfig,
            dismissedTag = AppSharedStorage.loadUpdatePromptDismissedTag(),
            dismissedAtMs = AppSharedStorage.loadUpdatePromptDismissedAt(),
            nowMs = System.currentTimeMillis(),
        )
        if (next && !showDialog.value) openFailed = false
        showDialog.value = next
    }

    if (showDialog.value) {
        val targetTag = release?.tag?.takeIf { it.isNotBlank() }
        val dismissLater = {
            answeredThisSession = true
            showDialog.value = false
            openFailed = false
            // 记 tag + 时间：冷却期内不再弹同一个版本，出了更新的 tag 立刻重新弹
            AppSharedStorage.saveUpdatePromptDismissed(
                targetTag.orEmpty(),
                System.currentTimeMillis(),
            )
        }

        EnhancedAlertDialog(
            visible = showDialog.value,
            onDismissRequest = {
                if (!isForce) dismissLater()
            },
            properties = DialogProperties(
                dismissOnBackPress = !isForce,
                dismissOnClickOutside = !isForce,
            ),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = {
                Text(
                    text = if (isForce) {
                        stringResource(CoreR.string.app_update_force_dialog_title)
                    } else {
                        stringResource(CoreR.string.app_update_dialog_title, targetTag.orEmpty())
                    }
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = when {
                            isForce && targetTag != null -> stringResource(
                                CoreR.string.app_update_force_dialog_message,
                                currentVersionName(context),
                                targetTag,
                            )

                            isForce -> stringResource(
                                CoreR.string.app_update_force_dialog_message_no_tag,
                                currentVersionName(context),
                            )

                            else -> stringResource(
                                CoreR.string.app_update_dialog_message,
                                currentVersionName(context),
                                targetTag.orEmpty(),
                            )
                        },
                        textAlign = TextAlign.Start,
                    )
                    if (openFailed) {
                        Text(
                            text = stringResource(CoreR.string.app_update_open_failed),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                ConfirmButton(
                    text = stringResource(CoreR.string.app_update_dialog_confirm),
                    onClick = {
                        val url = resolveUpdateUrl(context, release, appUpdateConfig)
                        val opened = openUpdateLink(context, url, urlNavigator)
                        openFailed = !opened
                        if (!isForce && opened) dismissLater()
                    },
                )
            },
            dismissButton = if (isForce) {
                {
                    CancelButton(
                        text = stringResource(CoreR.string.app_update_exit_app),
                        onClick = { exitApp(context) },
                    )
                }
            } else {
                {
                    CancelButton(
                        text = stringResource(CoreR.string.app_update_dialog_later),
                        onClick = dismissLater,
                    )
                }
            },
            icon = {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSync,
                    contentDescription = null,
                )
            },
        )
    }
}
