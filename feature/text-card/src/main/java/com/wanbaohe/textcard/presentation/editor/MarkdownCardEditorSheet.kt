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

import com.wanbaohe.core.ui.widget.glass.GlassIconButton

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.shifenmiao.common.editor.NativeEditorExtraAction
import com.shifenmiao.common.editor.NativeMarkdownEditor
import com.shifenmiao.common.editor.NativeMarkdownEditorMode
import com.shifenmiao.common.editor.rememberNativeMarkdownEditorState
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTextCard
import com.wanbaohe.icons.LineEditorIcons
import com.wanbaohe.richtext.editor.markdown.MarkdownRawBlockKind
import com.wanbaohe.textcard.R
import kotlinx.coroutines.launch

/**
 * 图文卡片内置的全屏 Markdown 编辑器覆盖层：
 * 直接挂载在当前页面根 Box 上（避免独立 DialogWindow 丢失毛玻璃 Backdrop 与 IME 联动导致白屏/卡住），
 * 复用项目原生 [NativeMarkdownEditor]，支持所见即所得、源码模式、LaTeX 公式、
 * Mermaid/PlantUML 流程图、代码块、表格与手动分页标记插入。
 */
@Composable
internal fun MarkdownCardEditorSheet(
    visible: Boolean,
    initialMarkdown: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        val editorState = rememberNativeMarkdownEditorState(initialMarkdown)
        var isCommitting by remember { mutableStateOf(false) }
        LaunchedEffect(visible, initialMarkdown) {
            if (visible) {
                isCommitting = false
                editorState.load(initialMarkdown)
            }
        }

        val pageBreakLabel = stringResource(R.string.textcard_insert_page_break)
        val scope = rememberCoroutineScope()
        fun commitAndDismiss() {
            if (isCommitting) return
            isCommitting = true
            scope.launch {
                try {
                    onSave(editorState.exportMarkdown())
                    onDismiss()
                } catch (t: Throwable) {
                    isCommitting = false
                    throw t
                }
            }
        }

        BackHandler(enabled = true) {
            commitAndDismiss()
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            color = MaterialTheme.colorScheme.background,
        ) {
            BaseScreen(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                title = stringResource(R.string.textcard_markdown_editor_title),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                onGoBack = { commitAndDismiss() },
                supportGlassEffect = true,
                isBackHandler = false,
                showNavigationBarsPadding = false,
                actions = {
                    GlassIconButton(
                        onClick = { commitAndDismiss() },
                    ) {
                        Icon(
                            imageVector = LineEditorIcons.Check,
                            contentDescription = stringResource(R.string.textcard_draw_done),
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
