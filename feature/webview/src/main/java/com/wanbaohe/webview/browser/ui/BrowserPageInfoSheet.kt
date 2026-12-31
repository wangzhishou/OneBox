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

package com.wanbaohe.webview.browser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.webview.R
import com.shifenmiao.webview.browser.BrowserState
import com.shifenmiao.webview.browser.SiteOverride
import com.shifenmiao.webview.browser.isSecureHttps
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDarkMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDevices
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnlock
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

/**
 * 点击地址栏安全锁/盾牌图标弹出的「页面信息 & 单站设置」面板：
 * - 连接安全摘要（HTTPS / 明文 HTTP / 离线快照）与本页广告拦截计数；
 * - 单站级独立开关（桌面版 / 暂停本站广告拦截 / JavaScript / 暂停强制暗黑）；
 * - 一键复制链接与「仅清除本站 Cookie 与存储」。
 */
@Composable
fun BrowserPageInfoSheet(
    visible: Boolean,
    state: BrowserState,
    onDismiss: () -> Unit,
    onUpdateOverride: (host: String, (SiteOverride) -> SiteOverride) -> Unit,
    onClearSiteData: () -> Unit,
    onReload: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val host = state.currentHost
    val override = state.currentSiteOverride ?: SiteOverride(host = host)
    val isHttps = state.currentUrl.isSecureHttps()

    EnhancedModalBottomSheet(
        visible = visible && host.isNotBlank(),
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.browser_page_info),
        showCloseButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 连接状态抬头
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = ThemeCorners(18.dp),
                style = GlassStyle.Medium,
                color = if (isHttps) scheme.primaryContainer else scheme.errorContainer,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = if (isHttps) Icons.Outlined.LineLock else Icons.Outlined.LineUnlock,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = if (isHttps) scheme.onPrimaryContainer else scheme.onErrorContainer,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = host,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isHttps) scheme.onPrimaryContainer else scheme.onErrorContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                if (isHttps) R.string.browser_conn_secure else R.string.browser_conn_insecure
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isHttps) scheme.onPrimaryContainer else scheme.onErrorContainer,
                        )
                    }
                    if (state.settings.blockAds) {
                        GlassSurface(
                            shape = ThemeCorners(50),
                            style = GlassStyle.Thin,
                            color = scheme.surfaceContainer,
                            borderWidth = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineShield,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = scheme.onPrimaryContainer,
                                )
                                Text(
                                    text = stringResource(R.string.browser_ads_blocked_badge, state.blockedAdsCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // 单站独立设置开关组
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = ThemeCorners(18.dp),
                style = GlassStyle.Regular,
                color = scheme.surfaceContainer,
                borderWidth = 0.dp,
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SiteOverrideToggleRow(
                        icon = Icons.Outlined.LineShield,
                        title = stringResource(R.string.browser_site_adblock_enabled),
                        checked = state.settings.blockAds && !override.disableAdBlock,
                        onCheckedChange = { enabled ->
                            onUpdateOverride(host) { it.copy(disableAdBlock = !enabled) }
                            onReload()
                        },
                    )
                    SiteOverrideToggleRow(
                        icon = Icons.Outlined.LineDevices,
                        title = stringResource(R.string.browser_site_desktop_mode),
                        checked = override.desktopSite ?: state.isDesktopSiteOverride,
                        onCheckedChange = { enabled ->
                            onUpdateOverride(host) { it.copy(desktopSite = enabled) }
                            onReload()
                        },
                    )
                    SiteOverrideToggleRow(
                        icon = Icons.Outlined.LineCode,
                        title = stringResource(R.string.browser_enable_js),
                        checked = override.javaScriptEnabled ?: state.settings.enableJavaScript,
                        onCheckedChange = { enabled ->
                            onUpdateOverride(host) { it.copy(javaScriptEnabled = enabled) }
                            onReload()
                        },
                    )
                    SiteOverrideToggleRow(
                        icon = Icons.Outlined.LineDarkMode,
                        title = stringResource(R.string.browser_site_allow_dark),
                        checked = !override.disableForceDark,
                        onCheckedChange = { allow ->
                            onUpdateOverride(host) { it.copy(disableForceDark = !allow) }
                        },
                    )
                }
            }

            // 底部右对齐动作按钮组
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    justifyContent(FlexJustifyContent.End)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                GlassTonalButton(
                    onClick = {
                        Clipboard.copy(state.currentUrl)
                        onDismiss()
                    },
                ) {
                    Icon(Icons.Outlined.LineCopy, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.browser_copy_link))
                }
                GlassTonalButton(
                    onClick = {
                        onClearSiteData()
                        onDismiss()
                    },
                ) {
                    Icon(Icons.Outlined.LineDeleteOutline, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.browser_clear_site_data))
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SiteOverrideToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = scheme.onPrimaryContainer,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        GlassSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
