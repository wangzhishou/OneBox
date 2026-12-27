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

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.shifenmiao.webview.R
import com.shifenmiao.webview.browser.BackForwardEntry
import com.shifenmiao.webview.browser.BrowserDownloadItem
import com.shifenmiao.webview.browser.ConsoleLogEntry
import com.shifenmiao.webview.browser.CustomSpeedDialItem
import com.shifenmiao.webview.browser.extractDisplayHost
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import java.io.File
import java.util.UUID

/**
 * 下载记录与离线归档（MHTML）面板。
 */
@Composable
fun BrowserDownloadsSheet(
    visible: Boolean,
    downloads: List<BrowserDownloadItem>,
    onDismiss: () -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.browser_downloads),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                )
                if (downloads.isNotEmpty()) {
                    GlassTonalButton(onClick = onClearAll) {
                        Icon(Icons.Outlined.LineDeleteOutline, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.browser_clear))
                    }
                }
            }

            if (downloads.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.LineDownload,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.browser_no_downloads),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(items = downloads, key = { it.id }, contentType = { "dl_row" }) { item ->
                        GlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ThemeCorners(16.dp))
                                .clickable { openDownloadedFile(context, item) },
                            shape = ThemeCorners(16.dp),
                            style = GlassStyle.Regular,
                            color = scheme.surfaceContainer,
                            borderWidth = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = scheme.primary,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.fileName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sizeLabel = if (item.sizeBytes > 0L) formatFileSize(item.sizeBytes) else item.url.extractDisplayHost()
                                    Text(
                                        text = listOf(item.mimeType, sizeLabel).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                GlassIconButton(
                                    onClick = { openDownloadedFile(context, item) },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(Icons.Outlined.LineOpenInBrowser, null, Modifier.size(17.dp))
                                }
                                GlassIconButton(
                                    onClick = { onRemove(item.id) },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(Icons.Outlined.LineClose, null, Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openDownloadedFile(context: Context, item: BrowserDownloadItem) {
    val file = File(item.filePath)
    if (!file.exists()) {
        AppToastHost.showToast(context.getString(R.string.browser_file_not_found))
        return
    }
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, item.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        AppToastHost.showToast(context.getString(R.string.browser_external_app_not_installed))
    }
}

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024 -> String.format("%.1f KB", bytes / 1024f)
    else -> "$bytes B"
}

/**
 * 轻量开发者微工具面板（Console 日志 / 页面源码 / Cookie & UA，零外部依赖）。
 */
@Composable
fun BrowserDevToolsSheet(
    visible: Boolean,
    consoleLogs: List<ConsoleLogEntry>,
    cookies: String,
    activeUserAgent: String,
    onRequestSource: ((String) -> Unit) -> Unit,
    onClearLogs: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var selectedTab by remember { mutableIntStateOf(0) }
    var pageSource by remember(visible) { mutableStateOf("") }

    LaunchedEffect(visible, selectedTab) {
        if (visible && selectedTab == 1 && pageSource.isEmpty()) {
            onRequestSource { src -> pageSource = src }
        }
    }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.browser_devtools),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )

            GlassSegmentedButtonRow(
                options = listOf(0, 1, 2),
                selectedOption = selectedTab,
                onOptionSelected = { selectedTab = it },
                modifier = Modifier.fillMaxWidth(),
                label = { idx ->
                    Text(
                        text = when (idx) {
                            0 -> stringResource(R.string.browser_devtools_console)
                            1 -> stringResource(R.string.browser_devtools_source)
                            else -> stringResource(R.string.browser_devtools_info)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )

            when (selectedTab) {
                0 -> {
                    if (consoleLogs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.browser_devtools_no_logs),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(items = consoleLogs.reversed(), key = { it.id }, contentType = { "console_row" }) { log ->
                                GlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = ThemeCorners(12.dp),
                                    style = GlassStyle.Thin,
                                    color = if (log.level == "ERROR") scheme.errorContainer else scheme.surfaceContainer,
                                    borderWidth = 0.dp,
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "[${log.level}] ${log.source}:${log.lineNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (log.level == "ERROR") scheme.onErrorContainer else scheme.primary,
                                        )
                                        Text(
                                            text = log.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = if (log.level == "ERROR") scheme.onErrorContainer else scheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    FlexBox(
                        modifier = Modifier.fillMaxWidth(),
                        config = {
                            wrap(FlexWrap.Wrap)
                            justifyContent(FlexJustifyContent.End)
                            columnGap(8.dp)
                        },
                    ) {
                        if (consoleLogs.isNotEmpty()) {
                            GlassTonalButton(
                                onClick = {
                                    val text = consoleLogs.joinToString("\n") { "[${it.level}] ${it.message}" }
                                    Clipboard.copy(text)
                                },
                            ) {
                                Icon(Icons.Outlined.LineCopy, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.browser_ctx_copy_text))
                            }
                            GlassTonalButton(onClick = onClearLogs) {
                                Icon(Icons.Outlined.LineDeleteOutline, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.browser_clear))
                            }
                        }
                    }
                }
                1 -> {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 340.dp),
                        shape = ThemeCorners(14.dp),
                        style = GlassStyle.Thin,
                        color = scheme.surfaceContainer,
                        borderWidth = 0.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                        ) {
                            Text(
                                text = pageSource.ifBlank { stringResource(R.string.browser_devtools_no_logs) },
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = scheme.onSurface,
                            )
                        }
                    }
                    FlexBox(
                        modifier = Modifier.fillMaxWidth(),
                        config = {
                            wrap(FlexWrap.Wrap)
                            justifyContent(FlexJustifyContent.End)
                        },
                    ) {
                        if (pageSource.isNotBlank()) {
                            GlassTonalButton(onClick = { Clipboard.copy(pageSource) }) {
                                Icon(Icons.Outlined.LineCopy, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.browser_ctx_copy_text))
                            }
                        }
                    }
                }
                else -> {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ThemeCorners(14.dp),
                        style = GlassStyle.Regular,
                        color = scheme.surfaceContainer,
                        borderWidth = 0.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "User-Agent",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                            )
                            Text(
                                text = activeUserAgent.ifBlank { "-" },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = "Cookies",
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                            )
                            Text(
                                text = cookies.ifBlank { "(empty)" },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = scheme.onSurfaceVariant,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    FlexBox(
                        modifier = Modifier.fillMaxWidth(),
                        config = {
                            wrap(FlexWrap.Wrap)
                            justifyContent(FlexJustifyContent.End)
                            columnGap(8.dp)
                        },
                    ) {
                        if (cookies.isNotBlank()) {
                            GlassTonalButton(onClick = { Clipboard.copy(cookies) }) {
                                Icon(Icons.Outlined.LineCopy, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Cookie")
                            }
                        }
                        if (activeUserAgent.isNotBlank()) {
                            GlassTonalButton(onClick = { Clipboard.copy(activeUserAgent) }) {
                                Icon(Icons.Outlined.LineCopy, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("UA")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 长按后退/前进按钮弹出的当前标签步进历史面板（一步跳过多次重定向）。
 */
@Composable
fun BrowserBackForwardSheet(
    entries: List<BackForwardEntry>,
    visible: Boolean,
    isBackward: Boolean,
    onSelect: (steps: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    EnhancedModalBottomSheet(
        visible = visible && entries.isNotEmpty(),
        onDismiss = { if (!it) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(
                    if (isBackward) R.string.browser_tab_history_back else R.string.browser_tab_history_forward
                ),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 10.dp),
            ) {
                items(items = entries, key = { "${it.index}_${it.steps}" }, contentType = { "bf_row" }) { entry ->
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ThemeCorners(14.dp))
                            .clickable {
                                onDismiss()
                                onSelect(entry.steps)
                            },
                        shape = ThemeCorners(14.dp),
                        style = GlassStyle.Regular,
                        color = scheme.surfaceContainer,
                        borderWidth = 0.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = entry.url.extractDisplayHost().ifBlank { entry.url },
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 起始页常用网站（Speed Dial）编辑/添加弹窗。
 */
@Composable
fun BrowserSpeedDialEditDialog(
    initialItem: CustomSpeedDialItem?,
    onSave: (CustomSpeedDialItem) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val titleState = rememberTextFieldState(initialText = initialItem?.title.orEmpty())
    val urlState = rememberTextFieldState(initialText = initialItem?.url.orEmpty())

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initialItem == null) R.string.browser_speed_dial_add else R.string.browser_speed_dial_edit
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassOutlinedTextField(
                    state = titleState,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.browser_speed_dial_title_hint)) },
                )
                GlassOutlinedTextField(
                    state = urlState,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.browser_speed_dial_url_hint)) },
                )
            }
        },
        confirmButton = {
            GlassButton(
                onClick = {
                    val rawUrl = urlState.text.toString().trim()
                    if (rawUrl.isNotBlank()) {
                        val normalized = if (rawUrl.contains("://")) rawUrl else "https://$rawUrl"
                        val title = titleState.text.toString().trim().ifBlank { normalized.extractDisplayHost() }
                        onSave(
                            CustomSpeedDialItem(
                                id = initialItem?.id ?: UUID.randomUUID().toString(),
                                title = title,
                                url = normalized,
                            )
                        )
                        onDismiss()
                    }
                },
            ) {
                Text(stringResource(R.string.browser_confirm))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onDelete != null) {
                    GlassTonalButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                    ) {
                        Text(stringResource(R.string.browser_delete))
                    }
                }
                GlassTonalButton(onClick = onDismiss) {
                    Text(stringResource(R.string.browser_cancel))
                }
            }
        },
    )
}

/**
 * 添加自定义搜索引擎弹窗（支持 `%s` 占位符或前缀 URL）。
 */
@Composable
fun BrowserCustomSearchEngineDialog(
    visible: Boolean,
    onAdd: (name: String, templateUrl: String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val nameState = rememberTextFieldState()
    val urlState = rememberTextFieldState()

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.browser_add_search_engine)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassOutlinedTextField(
                    state = nameState,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.browser_search_engine_name_hint)) },
                )
                GlassOutlinedTextField(
                    state = urlState,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.browser_search_engine_url_hint)) },
                )
            }
        },
        confirmButton = {
            GlassButton(
                onClick = {
                    val name = nameState.text.toString().trim()
                    val url = urlState.text.toString().trim()
                    if (name.isNotBlank() && url.isNotBlank()) {
                        onAdd(name, url)
                        onDismiss()
                    }
                },
            ) {
                Text(stringResource(R.string.browser_confirm))
            }
        },
        dismissButton = {
            GlassTonalButton(onClick = onDismiss) {
                Text(stringResource(R.string.browser_cancel))
            }
        },
    )
}
