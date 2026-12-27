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

package com.wanbaohe.profile.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.channel.ChannelConfig
import com.shifenmiao.base.entrypoint.ChannelConfigEntryPoint
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.WeChatConfirmDialog
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.Strings
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.model.webview.WebViewParams
import com.shifenmiao.model.wechat.Wechat
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.profile.ui.AboutGlassCard
import com.wanbaohe.profile.ui.AboutGlassListItem
import com.wanbaohe.profile.ui.AboutSectionTitle
import dagger.hilt.android.EntryPointAccessors
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.OpenInNew

@Composable
fun ContactUsScreen(
    appComponent: AppComponent,
    onGoBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val channelConfig: ChannelConfig = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ChannelConfigEntryPoint::class.java
        ).getChannelConfig()
    }
    val enableWechat = channelConfig.enableWechat

    val showWechatTipsDialog = remember { mutableStateOf(false) }
    if (enableWechat) {
        WeChatConfirmDialog(showWechatTipsDialog)
    }

    val showWechatAccountTipsDialog = remember { mutableStateOf(false) }
    if (enableWechat) {
        WeChatConfirmDialog(
            showDialogState = showWechatAccountTipsDialog,
            copValue = Strings.WECHAT_ACCOUNT,
            message = stringResource(R.string.my_wechat_account_tips),
        )
    }

    val onNavigate = LocalOnNavigate.current
    BaseScreen(
        title = stringResource(id = R.string.contact_us),
        onGoBack = onGoBack,
        supportGlassEffect = true,
    ) {
        LazyColumn(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                horizontal = AppTheme.dimens.pageHorizontal,
                vertical = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "support_header", contentType = "header") {
                AboutSectionTitle(
                    text = stringResource(R.string.profile_group_support),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp),
                )
            }
            item(key = "support_card", contentType = "card") {
                AboutGlassCard {
                    AboutGlassListItem(
                        headlineText = stringResource(R.string.profile_item_official_website),
                        trailingText = UrlConstants.OFFICIAL_WEBSITE,
                        trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.OpenInNew,
                        onClick = {
                            onNavigate(
                                Screen.WebView(
                                    WebViewParams(
                                        title = AppContext.getString(R.string.profile_item_official_website),
                                        url = UrlConstants.OFFICIAL_WEBSITE,
                                    ),
                                ),
                            )
                        },
                    )
                    if (enableWechat) {
                        AboutGlassListItem(
                            headlineText = stringResource(R.string.profile_item_wechat),
                            trailingText = Strings.WECHAT_ACCOUNT,
                            trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ContentCopy,
                            onClick = {
                                showWechatTipsDialog.value = true
                            },
                        )
                            AboutGlassListItem(
                            headlineText = stringResource(R.string.my_wechat),
                            trailingText = Strings.WECHAT_ACCOUNT_ID,
                            trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ContentCopy,
                            onClick = {
                                showWechatAccountTipsDialog.value = true
                            },
                        )
                        }
                    if (enableWechat) {
                        AboutGlassListItem(
                            headlineText = stringResource(R.string.qq_group),
                            trailingText = Strings.QQ_GROUP_NUMBER,
                            trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                            onClick = {
                                Clipboard.copy(Strings.QQ_GROUP_NUMBER)
                                com.shifenmiao.base.utils.ActionUtils.joinQQGroup(
                                    context,
                                    "1JOfn5KCue56UhXT1fRe6NgCLJB5sHFO",
                                )
                            },
                        )
                        }
                    AboutGlassListItem(
                        headlineText = stringResource(R.string.email),
                        trailingText = UrlConstants.EMAIL,
                        trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ContentCopy,
                        onClick = {
                            Clipboard.copy(UrlConstants.EMAIL)
                        },
                    )
                }
            }

            if (enableWechat) {
                item(key = "wechat_service", contentType = "card") {
                    AboutGlassCard {
                        AboutGlassListItem(
                            headlineText = stringResource(R.string.profile_item_wechat_service),
                            trailingText = "",
                            trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                            onClick = {
                                Wechat.launchCustomerService()
                            },
                        )
                    }
                }
            }

            item(key = "copyright", contentType = "footer") {
                Text(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth(),
                    text = stringResource(R.string.app_copyright),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}