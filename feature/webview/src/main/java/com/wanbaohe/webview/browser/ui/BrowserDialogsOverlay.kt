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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.webview.R
import com.shifenmiao.webview.browser.BrowserPageError
import com.shifenmiao.webview.browser.ClearDataOptions
import com.shifenmiao.webview.browser.HttpAuthPrompt
import com.shifenmiao.webview.browser.JsDialogPrompt
import com.shifenmiao.webview.browser.JsDialogType
import com.shifenmiao.webview.browser.SitePermissionKind
import com.shifenmiao.webview.browser.SitePermissionPrompt
import com.shifenmiao.webview.browser.SslErrorPrompt
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCameraAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckBoxBlank
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocationOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWarning
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners

/**
 * 统一玻璃风格网页错误页（替换 Chromium 原生英文灰屏）。
 */
@Composable
fun BrowserErrorOverlay(
    error: BrowserPageError,
    canGoBack: Boolean,
    onReload: () -> Unit,
    onGoBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = ThemeCorners(24.dp),
            style = GlassStyle.None,
            color = scheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassSurface(
                    modifier = Modifier.size(56.dp),
                    shape = ThemeCorners(18.dp),
                    style = GlassStyle.Thin,
                    color = scheme.errorContainer,
                    borderWidth = 0.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.LineError,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = scheme.onErrorContainer,
                        )
                    }
                }
                Text(
                    text = error.message,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = error.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                if (error.details.isNotBlank()) {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ThemeCorners(12.dp),
                        style = GlassStyle.Thin,
                        color = scheme.surfaceContainerHigh,
                        borderWidth = 0.dp,
                    ) {
                        Text(
                            text = error.details,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.browser_check_network_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                        columnGap(10.dp)
                        rowGap(8.dp)
                    },
                ) {
                    if (canGoBack) {
                        GlassTonalButton(onClick = onGoBack) {
                            Icon(Icons.Outlined.LineChevronLeft, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.browser_back))
                        }
                    }
                    GlassButton(onClick = onReload) {
                        Icon(Icons.Outlined.LineRestartAlt, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.browser_reload))
                    }
                }
            }
        }
    }
}

@Composable
fun BrowserSslErrorDialog(
    prompt: SslErrorPrompt,
    onResolve: (proceed: Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = { onResolve(false) },
        icon = {
            Icon(
                imageVector = Icons.Outlined.LineWarning,
                contentDescription = null,
                tint = scheme.error,
            )
        },
        title = { Text(stringResource(R.string.browser_ssl_warning_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.browser_ssl_warning_body, prompt.host, prompt.reason),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            GlassButton(onClick = { onResolve(false) }) {
                Text(stringResource(R.string.browser_ssl_back_safe))
            }
        },
        dismissButton = {
            GlassTonalButton(onClick = { onResolve(true) }) {
                Text(stringResource(R.string.browser_ssl_proceed_anyway))
            }
        },
    )
}

@Composable
fun BrowserHttpAuthDialog(
    prompt: HttpAuthPrompt,
    onResolve: (username: String?, password: String?) -> Unit,
) {
    val userState = rememberTextFieldState()
    val passState = rememberTextFieldState()
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = { onResolve(null, null) },
        title = { Text(stringResource(R.string.browser_http_auth_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = listOf(prompt.host, prompt.realm).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GlassOutlinedTextField(
                    state = userState,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.browser_http_auth_user)) },
                )
                GlassOutlinedTextField(
                    state = passState,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.browser_http_auth_password)) },
                )
            }
        },
        confirmButton = {
            GlassButton(
                onClick = { onResolve(userState.text.toString(), passState.text.toString()) },
            ) {
                Text(stringResource(R.string.browser_confirm))
            }
        },
        dismissButton = {
            GlassTonalButton(onClick = { onResolve(null, null) }) {
                Text(stringResource(R.string.browser_cancel))
            }
        },
    )
}

@Composable
fun BrowserJsDialog(
    prompt: JsDialogPrompt,
    onResolve: (confirm: Boolean, input: String, suppressMore: Boolean) -> Unit,
) {
    val inputState = rememberTextFieldState(initialText = prompt.defaultValue)
    var suppressMore by remember(prompt.id) { mutableStateOf(false) }

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = { onResolve(false, "", suppressMore) },
        title = {
            Text(
                text = prompt.host.ifBlank { stringResource(R.string.browser_js_dialog_title) },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (prompt.message.isNotBlank()) {
                    Text(
                        text = prompt.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (prompt.type == JsDialogType.PROMPT) {
                    GlassOutlinedTextField(
                        state = inputState,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (prompt.showSuppressOption) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ThemeCorners(12.dp))
                            .clickable { suppressMore = !suppressMore }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.browser_js_suppress_more),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        GlassSwitch(checked = suppressMore, onCheckedChange = { suppressMore = it })
                    }
                }
            }
        },
        confirmButton = {
            GlassButton(
                onClick = { onResolve(true, inputState.text.toString(), suppressMore) },
            ) {
                Text(stringResource(R.string.browser_confirm))
            }
        },
        dismissButton = if (prompt.type != JsDialogType.ALERT) {
            {
                GlassTonalButton(onClick = { onResolve(false, "", suppressMore) }) {
                    Text(stringResource(R.string.browser_cancel))
                }
            }
        } else null,
    )
}

@Composable
fun BrowserSitePermissionDialog(
    prompt: SitePermissionPrompt,
    onResolve: (allow: Boolean, rememberForSite: Boolean) -> Unit,
) {
    var rememberChoice by remember(prompt.id) { mutableStateOf(true) }
    val (icon, labelRes) = when (prompt.kind) {
        SitePermissionKind.GEOLOCATION -> Icons.Outlined.LineLocationOn to R.string.browser_perm_location
        SitePermissionKind.CAMERA -> Icons.Outlined.LineCameraAlt to R.string.browser_perm_camera
        SitePermissionKind.MICROPHONE -> Icons.Outlined.LineMic to R.string.browser_perm_microphone
        SitePermissionKind.CAMERA_AND_MIC -> Icons.Outlined.LineCameraAlt to R.string.browser_perm_camera_mic
        SitePermissionKind.PROTECTED_MEDIA -> Icons.Outlined.LineShield to R.string.browser_perm_drm
    }

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = { onResolve(false, false) },
        icon = { Icon(icon, contentDescription = null) },
        title = { Text(stringResource(R.string.browser_perm_request_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(
                        R.string.browser_perm_request_body,
                        prompt.host,
                        stringResource(labelRes),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (prompt.kind != SitePermissionKind.PROTECTED_MEDIA) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ThemeCorners(12.dp))
                            .clickable { rememberChoice = !rememberChoice }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.browser_perm_remember),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        GlassSwitch(checked = rememberChoice, onCheckedChange = { rememberChoice = it })
                    }
                }
            }
        },
        confirmButton = {
            GlassButton(onClick = { onResolve(true, rememberChoice) }) {
                Text(stringResource(R.string.browser_perm_allow))
            }
        },
        dismissButton = {
            GlassTonalButton(onClick = { onResolve(false, rememberChoice) }) {
                Text(stringResource(R.string.browser_perm_deny))
            }
        },
    )
}

@Composable
fun BrowserClearDataDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (ClearDataOptions) -> Unit,
) {
    if (!visible) return
    var options by remember { mutableStateOf(ClearDataOptions()) }
    val anySelected = options.history || options.cache || options.cookiesAndSiteData || options.sitePermissions

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.browser_clear_browsing_data)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ClearDataCheckRow(
                    title = stringResource(R.string.browser_clear_opt_history),
                    checked = options.history,
                    onToggle = { options = options.copy(history = !options.history) },
                )
                ClearDataCheckRow(
                    title = stringResource(R.string.browser_clear_opt_cache),
                    checked = options.cache,
                    onToggle = { options = options.copy(cache = !options.cache) },
                )
                ClearDataCheckRow(
                    title = stringResource(R.string.browser_clear_opt_cookies),
                    checked = options.cookiesAndSiteData,
                    onToggle = { options = options.copy(cookiesAndSiteData = !options.cookiesAndSiteData) },
                )
                ClearDataCheckRow(
                    title = stringResource(R.string.browser_clear_opt_permissions),
                    checked = options.sitePermissions,
                    onToggle = { options = options.copy(sitePermissions = !options.sitePermissions) },
                )
            }
        },
        confirmButton = {
            GlassButton(
                enabled = anySelected,
                onClick = {
                    onDismiss()
                    onConfirm(options)
                },
            ) {
                Text(stringResource(R.string.browser_clear))
            }
        },
        dismissButton = {
            GlassTonalButton(onClick = onDismiss) {
                Text(stringResource(R.string.browser_cancel))
            }
        },
    )
}

@Composable
private fun ClearDataCheckRow(
    title: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThemeCorners(12.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (checked) Icons.Outlined.LineCheckCircleOutline else Icons.Outlined.LineCheckBoxBlank,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (checked) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface,
        )
    }
}
