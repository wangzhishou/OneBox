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

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.WeChatConfirmDialog
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.Constants
import com.shifenmiao.core.constants.Strings
import com.shifenmiao.core.constants.UrlConstants
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.storage.RemoteConfigStorage
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.OpenInNew
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.profile.ui.AboutGlassCard
import com.wanbaohe.profile.ui.AboutGlassListItem
import com.wanbaohe.profile.ui.AboutSectionTitle

@Composable
fun CommunityScreen(
    appComponent: AppComponent,
    onGoBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val isOverseas = remember { FlavorType.fromName().isOverseas }

    val showWechatTipsDialog = remember { mutableStateOf(false) }
    WeChatConfirmDialog(showWechatTipsDialog)

    val remoteConfig = remember { RemoteConfigStorage.getRemoteConfig() }
    val wechatGroupQrcodeUrl = remoteConfig.wechatGroupQrcodeUrl

    val openUrl: (String) -> Unit = remember(context) {
        { url ->
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, url.toUri())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    BaseScreen(
        title = stringResource(id = R.string.community_title),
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
            if (isOverseas) {
                // 海外渠道: Discord / X / YouTube
                item(key = "overseas_header", contentType = "header") {
                    AboutSectionTitle(
                        text = stringResource(R.string.profile_group_support),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                    )
                }

                item(key = "overseas_card", contentType = "card") {
                    AboutGlassCard {
                        AboutGlassListItem(
                            headlineText = stringResource(R.string.community_discord),
                            trailingText = stringResource(R.string.community_discord_subtitle),
                            trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.OpenInNew,
                            onClick = { openUrl(UrlConstants.DISCORD_INVITE) },
                        )
                        AboutGlassListItem(
                            headlineText = stringResource(R.string.community_x),
                            trailingText = stringResource(R.string.community_x_subtitle),
                            trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.OpenInNew,
                            onClick = { openUrl(UrlConstants.X_PROFILE) },
                        )
                        AboutGlassListItem(
                            headlineText = stringResource(R.string.community_youtube),
                            trailingText = stringResource(R.string.community_youtube_subtitle),
                            trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.OpenInNew,
                            onClick = { openUrl(UrlConstants.YOUTUBE_CHANNEL) },
                        )
                    }
                }
            } else {
                // 国内渠道: QQ 群 / 微信公众号 / 微信群
                item(key = "cn_header", contentType = "header") {
                    AboutSectionTitle(
                        text = stringResource(R.string.profile_group_support),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                    )
                }

                item(key = "cn_card", contentType = "card") {
                    AboutGlassCard {
                        AboutGlassListItem(
                            headlineText = stringResource(R.string.community_qq_group),
                            trailingText = stringResource(R.string.community_qq_group_subtitle),
                            trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                            onClick = {
                                ActionUtils.joinQQGroup(context, Constants.QQ_GROUP_KEY)
                            },
                        )
                        AboutGlassListItem(
                            headlineText = stringResource(R.string.community_wechat_public),
                            trailingText = Strings.WECHAT_ACCOUNT,
                            trailingIcon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.ContentCopy,
                            onClick = {
                                showWechatTipsDialog.value = true
                            },
                        )
                    }
                }

                if (!wechatGroupQrcodeUrl.isNullOrBlank()) {
                    item(key = "wechat_group_header", contentType = "header") {
                        AboutSectionTitle(
                            text = stringResource(R.string.community_wechat_group),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp),
                        )
                    }

                    item(key = "wechat_group_card", contentType = "card") {
                        AboutGlassCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = stringResource(R.string.community_wechat_group_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp),
                                    textAlign = TextAlign.Center,
                                )

                                WeChatGroupQrcodeImage(
                                    imageUrl = wechatGroupQrcodeUrl,
                                )

                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun WeChatGroupQrcodeImage(
    imageUrl: String,
) {
    SubcomposeAsyncImage(
        model = imageUrl,
        contentDescription = stringResource(R.string.community_wechat_group),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        contentScale = ContentScale.FillWidth,
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlassCircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp,
                    )
                    Text(
                        text = stringResource(R.string.community_wechat_group_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        error = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.community_wechat_group_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        success = {
            SubcomposeAsyncImageContent()
        },
    )
}
