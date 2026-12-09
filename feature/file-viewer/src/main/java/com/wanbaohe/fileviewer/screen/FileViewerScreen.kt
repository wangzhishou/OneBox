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

package com.wanbaohe.fileviewer.screen

import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFileOpen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePdf
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.content.FileAccessGuidance
import com.wanbaohe.core.ui.utils.content.rememberFileAccessController
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.web.PersistentWebView
import com.wanbaohe.fileviewer.component.FileViewerComponent
import com.wanbaohe.fileviewer.component.FileViewerError
import com.wanbaohe.fileviewer.component.FileViewerEvent
import com.wanbaohe.fileviewer.component.FileViewerUiState
import com.wanbaohe.fileviewer.component.SearchUiState
import com.wanbaohe.interfaces.document.DocToPdfResult

/**
 * 文件预览页。
 *
 * 顶栏沿用 App 的 [BaseScreen]（返回 + 文件名跑马灯），右侧按页面能力出现
 * 查找/夜间；正文是一整块 WebView，文档页自己负责滚动与缩放。
 * 页码做成底部小药丸，点击弹跳页框——只在页面真的回报页数后才出现。
 */
@Composable
fun FileViewerScreen(component: FileViewerComponent) {
    val state by component.uiState.collectAsState()
    val context = LocalContext.current
    var goToPageDialogVisible by remember { mutableStateOf(false) }
    var exportedPdfResult by remember { mutableStateOf<DocToPdfResult?>(null) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { pickedUri ->
        pickedUri?.let(component::onFilePicked)
    }

    LaunchedEffect(component) {
        component.events.collect { event ->
            when (event) {
                is FileViewerEvent.PdfExported -> exportedPdfResult = event.result
                is FileViewerEvent.PdfExportFailed -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    /*
     * 夜间 = 全局日夜模式的生效值；顶栏由 BaseScreen 跟着主题走，这里不另画一套颜色。
     *
     * 现算而不是读 state.isNight：组件在配置变化时是 retained 的，里面那份 isNight
     * 只在设置流发新值时重算，系统深浅色在文档打开期间切换（黄昏、控制中心）它不知道。
     * UiSettingsState.isNightMode 是 toUiState 里算好的，那里读了 isSystemInDarkTheme，
     * 配置一变整条就重组，所以这里拿到的是此刻的值。
     */
    val isNight = LocalSettingsState.current.isNightMode
    LaunchedEffect(isNight) { component.applyNightMode(isNight) }

    /*
     * file:// 直开无权限时走统一授权引导：只挂 SAF 文件夹授权这条路（文档不是
     * 媒体文件，没有运行时媒体权限）；已持久化的授权会静默恢复成文档 Uri，
     * recoveredUriString 一非空就自动重试。
     */
    val accessController = rememberFileAccessController(
        uriString = component.uriString.orEmpty(),
        isLoadFailed = !state.isLandingMode && state.error == FileViewerError.CannotOpen,
        mediaReadPermission = null,
    )
    LaunchedEffect(accessController.recoveredUriString) {
        accessController.recoveredUriString?.let(component::retry)
    }

    BaseScreen(
        title = if (state.isLandingMode) {
            stringResource(R.string.file_viewer_title)
        } else {
            state.displayName.ifBlank { stringResource(R.string.file_viewer_title) }
        },
        onGoBack = component.onGoBack,
        // 文档页不需要 BaseScreen 默认的 emoji 入口
        isShowDefaultActions = false,
        actions = {
            if (state.isLandingMode) {
                GlassIconButton(
                    onClick = { openDocumentLauncher.launch(arrayOf("*/*")) },
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFileOpen,
                        contentDescription = stringResource(R.string.open_file),
                    )
                }
            }
            if (state.canExportPdf) {
                GlassIconButton(
                    onClick = component::exportToPdf,
                    enabled = !state.isExportingPdf,
                ) {
                    if (state.isExportingPdf) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePdf,
                            contentDescription = stringResource(R.string.file_viewer_export_pdf),
                        )
                    }
                }
            }
            if (state.canSearch) {
                GlassIconButton(
                    onClick = {
                        if (state.search.isOpen) component.closeSearch() else component.openSearch()
                    }
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearch,
                        contentDescription = stringResource(R.string.search),
                    )
                }
            }
        },
        content = {
            if (state.isLandingMode) {
                FileViewerLandingContent(
                    state = state,
                    onPickFile = { openDocumentLauncher.launch(arrayOf("*/*")) },
                    onOpenFileBrowser = component::openFileBrowser,
                    onOpenRecentFile = component::openRecentFile,
                    onRemoveRecentFile = component::removeRecentFile,
                    onClearRecentFiles = component::clearRecentFiles,
                    onDismissUnreadableDialog = component::dismissUnreadableRecentDialog,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        when {
                            // 静默恢复检查期间也停在 loading：错误卡片闪一下再消失更像卡死
                            state.isLoading || accessController.isCheckingPersistedGrants ->
                                CircularProgressIndicator(
                                    modifier = Modifier.align(Alignment.Center),
                                )

                            accessController.isGuidanceVisible ->
                                // 引导面板是深色设计，本页底色可能很浅，垫一层深色容器
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    color = GuidanceBackground,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        FileAccessGuidance(accessController)
                                    }
                                }

                            state.error != null -> ViewerErrorContent(
                                state = state,
                                onOpenWithOtherApp = component::openWithOtherApp,
                            )

                            state.canRender -> key(state.displayName, state.sizeBytes) {
                                DocumentWebView(component = component, nightMode = isNight)
                            }
                        }

                        // 查找条浮在文档上方，不改变 WebView 的高度，
                        // 否则键盘一弹页面重排，阅读位置会跳
                        if (state.search.isOpen) {
                            SearchBar(
                                state = state.search,
                                onQueryChange = component::updateSearchQuery,
                                onPrevious = component::findPrevious,
                                onNext = component::findNext,
                                onClose = component::closeSearch,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth(),
                            )
                        }

                        if (state.canShowPages) {
                            PagePill(
                                page = state.page,
                                pageCount = state.pageCount,
                                onClick = { goToPageDialogVisible = true },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 20.dp),
                            )
                        }
                    }
                }
            }
        },
    )

    if (goToPageDialogVisible) {
        GoToPageDialog(
            currentPage = state.page,
            pageCount = state.pageCount,
            onDismiss = { goToPageDialogVisible = false },
            onConfirm = { page ->
                component.goToPage(page)
                goToPageDialogVisible = false
            },
        )
    }

    exportedPdfResult?.let { result ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { exportedPdfResult = null },
            title = { Text(text = stringResource(R.string.file_viewer_export_pdf_success)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.file_viewer_export_pdf_saved_to,
                        result.fileName,
                        result.outputFilePath,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val path = result.outputFilePath
                        exportedPdfResult = null
                        component.shareExportedPdf(path)
                    },
                ) {
                    Text(text = stringResource(R.string.share_title))
                }
            },
            dismissButton = {
                TextButton(onClick = { exportedPdfResult = null }) {
                    Text(text = stringResource(R.string.close))
                }
            },
        )
    }
}

@Composable
private fun DocumentWebView(component: FileViewerComponent, nightMode: Boolean) {
    PersistentWebView(
        session = component.webContentSession,
        modifier = Modifier.fillMaxSize(),
        configure = { webView -> component.bindWebView(webView, nightMode) },
        onViewReleased = { component.release() },
    )
}

@Composable
private fun SearchBar(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val textFieldState = rememberTextFieldState(initialText = state.query)
    val latestQuery by rememberUpdatedState(state.query)
    val latestOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { query ->
            if (query != latestQuery) latestOnQueryChange(query)
        }
    }
    LaunchedEffect(state.query) {
        if (state.query != textFieldState.text.toString()) {
            textFieldState.setTextAndPlaceCursorAtEnd(state.query)
        }
    }

    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextField(
                state = textFieldState,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                placeholder = { Text(text = stringResource(R.string.file_viewer_search_hint)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = MaterialTheme.typography.bodyMedium,
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Search,
                    keyboardType = KeyboardType.Text,
                ),
                onKeyboardAction = { onNext() },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedIndicatorColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )

            Text(
                modifier = Modifier.padding(horizontal = 8.dp),
                text = state.countLabel(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            IconButton(onClick = onPrevious) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowUp,
                    contentDescription = stringResource(R.string.file_viewer_search_previous),
                )
            }
            IconButton(onClick = onNext) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowDown,
                    contentDescription = stringResource(R.string.file_viewer_search_next),
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose,
                    contentDescription = stringResource(R.string.close),
                )
            }
        }
    }
}

@Composable
private fun PagePill(
    page: Int,
    pageCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        shadowElevation = 2.dp,
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            text = "$page / $pageCount",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GoToPageDialog(
    currentPage: Int,
    pageCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val inputState = rememberTextFieldState(initialText = currentPage.toString())
    val parsedPage = inputState.text.toString().toIntOrNull()
    val digitsOnlyMaxFive = remember {
        InputTransformation {
            val raw = asCharSequence().toString()
            val filtered = raw.filter(Char::isDigit).take(5)
            if (filtered != raw) {
                replace(0, length, filtered)
            }
        }
    }

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.file_viewer_go_to_page)) },
        text = {
            OutlinedTextField(
                state = inputState,
                inputTransformation = digitsOnlyMaxFive,
                label = { Text(text = stringResource(R.string.file_viewer_page_number)) },
                supportingText = { Text(text = "$currentPage / $pageCount") },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                onKeyboardAction = { parsedPage?.let(onConfirm) },
            )
        },
        confirmButton = {
            TextButton(
                onClick = { parsedPage?.let(onConfirm) },
                enabled = parsedPage != null,
            ) {
                Text(text = stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        },
    )
}

private fun SearchUiState.countLabel(): String = when {
    query.isBlank() -> ""
    !done -> "…"
    else -> "$at/$total"
}

/** 授权引导面板的衬底色：面板文案固定白色，跟主题无关，给一个恒深色底 */
private val GuidanceBackground = Color(0xFF16181C)

@Composable
private fun ViewerErrorContent(
    state: FileViewerUiState,
    onOpenWithOtherApp: () -> Unit,
) {
    val error = state.error ?: return
    val message = when (error) {
        FileViewerError.CannotOpen -> stringResource(R.string.file_viewer_error_cannot_open)
        is FileViewerError.TooLarge -> stringResource(
            R.string.file_viewer_error_too_large,
            Formatter.formatShortFileSize(LocalContext.current, error.sizeBytes),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = state.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    modifier = Modifier.padding(top = 12.dp, bottom = 20.dp),
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                GlassButton(onClick = onOpenWithOtherApp) {
                    Text(text = stringResource(R.string.file_viewer_open_with_other))
                }
            }
        }
    }
}
