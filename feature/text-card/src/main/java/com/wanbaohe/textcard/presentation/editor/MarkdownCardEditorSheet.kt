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
 */

package com.wanbaohe.textcard.presentation.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shifenmiao.common.editor.NativeEditorExtraAction
import com.shifenmiao.common.editor.NativeMarkdownEditor
import com.shifenmiao.common.editor.NativeMarkdownEditorMode
import com.shifenmiao.common.editor.rememberNativeMarkdownEditorState
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextCard
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.icons.LineEditorIcons
import com.wanbaohe.richtext.editor.markdown.MarkdownRawBlockKind
import com.wanbaohe.textcard.R
import kotlinx.coroutines.launch

/**
 * 图文卡片内置的全屏 Markdown 编辑器弹窗：
 * 直接复用项目原生 [NativeMarkdownEditor]，支持所见即所得、源码模式、LaTeX 公式、
 * Mermaid/PlantUML 流程图、代码块、表格与手动分页标记插入。
 */
@Composable
internal fun MarkdownCardEditorSheet(
    visible: Boolean,
    initialMarkdown: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    if (!visible) return
    val editorState = rememberNativeMarkdownEditorState(initialMarkdown)
    LaunchedEffect(visible, initialMarkdown) {
        if (visible) editorState.load(initialMarkdown)
    }

    val pageBreakLabel = stringResource(R.string.textcard_insert_page_break)
    val scope = rememberCoroutineScope()
    fun commitAndDismiss() {
        scope.launch {
            onSave(editorState.exportMarkdown())
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = { commitAndDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            BaseScreen(
                title = stringResource(R.string.textcard_markdown_editor_title),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                onGoBack = { commitAndDismiss() },
                supportGlassEffect = true,
                isBackHandler = false,
                showNavigationBarsPadding = false,
                actions = {
                    EnhancedIconButton(
                        onClick = { commitAndDismiss() },
                    ) {
                        Icon(
                            imageVector = LineEditorIcons.Check,
                            contentDescription = stringResource(R.string.textcard_draw_done),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                },
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    NativeMarkdownEditor(
                        state = editorState,
                        modifier = Modifier.fillMaxSize(),
                        useVectorDockIcons = true,
                        extraActions = listOf(
                            NativeEditorExtraAction(
                                label = pageBreakLabel,
                                icon = Icons.Outlined.LineTextCard,
                                onClick = {
                                    if (editorState.mode == NativeMarkdownEditorMode.Source) {
                                        editorState.insertSourceText("\n<!-- pagebreak -->\n")
                                    } else {
                                        editorState.insertRawBlock(
                                            kind = MarkdownRawBlockKind.Html,
                                            markdown = "<!-- pagebreak -->",
                                        )
                                    }
                                },
                            ),
                        ),
                    )
                }
            }
        }
    }
}
