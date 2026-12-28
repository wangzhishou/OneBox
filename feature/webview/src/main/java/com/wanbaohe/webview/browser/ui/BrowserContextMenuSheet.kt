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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.webview.R
import com.shifenmiao.webview.browser.WebHitTestKind
import com.shifenmiao.webview.browser.WebHitTestTarget
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmarkBorder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDocumentScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSingleEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

/**
 * 网页长按上下文菜单（基于 `WebView.HitTestResult`）：
 * - 链接：新标签打开 / 后台打开 / 复制链接 / 收藏链接 / 分享链接；
 * - 图片：保存图片 / 复制图片地址 / 直通 OneBox 图片编辑 / OCR 识字；
 * - 电话/邮箱：复制 / 调用系统应用打开。
 */
@Composable
fun BrowserContextMenuSheet(
    target: WebHitTestTarget?,
    onDismiss: () -> Unit,
    onOpenInNewTab: (String) -> Unit,
    onOpenInBackgroundTab: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onBookmarkUrl: (String) -> Unit,
    onDownloadImage: (String) -> Unit,
    onEditImageInOneBox: (String) -> Unit,
    onOcrImageInOneBox: (String) -> Unit,
    onOpenExternalUri: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    EnhancedModalBottomSheet(
        visible = target != null,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.browser_context_menu),
        showCloseButton = true,
    ) {
        val current = target ?: return@EnhancedModalBottomSheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = current.extra,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = ThemeCorners(18.dp),
                style = GlassStyle.Regular,
                color = scheme.surfaceContainer,
                borderWidth = 0.dp,
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    when (current.kind) {
                        WebHitTestKind.LINK, WebHitTestKind.IMAGE_LINK -> {
                            val link = current.linkUrl.ifBlank { current.extra }
                            ContextActionRow(
                                icon = Icons.Outlined.LineAddCircleOutline,
                                label = stringResource(R.string.browser_ctx_open_new_tab),
                                onClick = {
                                    onDismiss()
                                    onOpenInNewTab(link)
                                },
                            )
                            ContextActionRow(
                                icon = Icons.Outlined.LineTab,
                                label = stringResource(R.string.browser_ctx_open_bg_tab),
                                onClick = {
                                    onDismiss()
                                    onOpenInBackgroundTab(link)
                                },
                            )
                            ContextActionRow(
                                icon = Icons.Outlined.LineCopy,
                                label = stringResource(R.string.browser_copy_link),
                                onClick = {
                                    onDismiss()
                                    onCopyText(link)
                                },
                            )
                            ContextActionRow(
                                icon = Icons.Outlined.LineBookmarkBorder,
                                label = stringResource(R.string.browser_add_bookmark),
                                onClick = {
                                    onDismiss()
                                    onBookmarkUrl(link)
                                },
                            )
                            ContextActionRow(
                                icon = Icons.Outlined.LineShare,
                                label = stringResource(R.string.browser_ctx_share_link),
                                onClick = {
                                    onDismiss()
                                    onShareText(link)
                                },
                            )
                        }
                        WebHitTestKind.PHONE -> {
                            ContextActionRow(
                                icon = Icons.Outlined.LineOpenInBrowser,
                                label = stringResource(R.string.browser_ctx_call_phone),
                                onClick = {
                                    onDismiss()
                                    onOpenExternalUri("tel:${current.extra}")
                                },
                            )
                            ContextActionRow(
                                icon = Icons.Outlined.LineCopy,
                                label = stringResource(R.string.browser_ctx_copy_text),
                                onClick = {
                                    onDismiss()
                                    onCopyText(current.extra)
                                },
                            )
                        }
                        WebHitTestKind.EMAIL -> {
                            ContextActionRow(
                                icon = Icons.Outlined.LineOpenInBrowser,
                                label = stringResource(R.string.browser_ctx_send_email),
                                onClick = {
                                    onDismiss()
                                    onOpenExternalUri("mailto:${current.extra}")
                                },
                            )
                            ContextActionRow(
                                icon = Icons.Outlined.LineCopy,
                                label = stringResource(R.string.browser_ctx_copy_text),
                                onClick = {
                                    onDismiss()
                                    onCopyText(current.extra)
                                },
                            )
                        }
                        WebHitTestKind.IMAGE -> Unit
                    }

                    if (current.kind == WebHitTestKind.IMAGE || current.kind == WebHitTestKind.IMAGE_LINK) {
                        val img = current.imageUrl.ifBlank { current.extra }
                        ContextActionRow(
                            icon = Icons.Outlined.LineDownload,
                            label = stringResource(R.string.browser_ctx_save_image),
                            onClick = {
                                onDismiss()
                                onDownloadImage(img)
                            },
                        )
                        ContextActionRow(
                            icon = Icons.Outlined.LineSingleEdit,
                            label = stringResource(R.string.browser_ctx_edit_image),
                            onClick = {
                                onDismiss()
                                onEditImageInOneBox(img)
                            },
                        )
                        ContextActionRow(
                            icon = Icons.Outlined.LineDocumentScanner,
                            label = stringResource(R.string.browser_ctx_ocr_image),
                            onClick = {
                                onDismiss()
                                onOcrImageInOneBox(img)
                            },
                        )
                        ContextActionRow(
                            icon = Icons.Outlined.LineCopy,
                            label = stringResource(R.string.browser_ctx_copy_image_url),
                            onClick = {
                                onDismiss()
                                onCopyText(img)
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun ContextActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = scheme.onPrimaryContainer,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
        )
    }
}
