package com.shifenmiao.ai.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import com.shifenmiao.ai.a2ui.rememberA2uiMarkdownPlugin
import com.shifenmiao.common.components.text.TextSelectionMenuItem
import com.shifenmiao.common.markdown.oneBoxMarkdownComponents
import com.shifenmiao.common.markdown.rememberInAppLinkHandler
import com.wanbaohe.markdown.OneBoxMarkdown
import com.wanbaohe.markdown.OneBoxMarkdownCodeActions

val LocalAiMarkdownSelectionItems = compositionLocalOf<List<TextSelectionMenuItem>> { emptyList() }

@Composable
fun ModernMarkdownMessage(
    source: String,
    isStreaming: Boolean,
    codeActions: OneBoxMarkdownCodeActions,
    modifier: Modifier = Modifier,
    textStyle: TextStyle? = null,
    contentColor: Color? = null,
    blockSpacing: Dp? = null,
    onLinkClick: ((String) -> Unit)? = null,
) {
    val selectionItems = LocalAiMarkdownSelectionItems.current
    // 助手消息里的网址统一在内置浏览器里打开，和其它页面共用同一个 URL 路由。
    val defaultLinkClick = rememberInAppLinkHandler()
    val linkClick = onLinkClick ?: defaultLinkClick
    val a2uiPlugin = rememberA2uiMarkdownPlugin(isStreaming, codeActions)
    val components = remember(selectionItems, codeActions) {
        oneBoxMarkdownComponents(
            selectionItems = selectionItems,
            codeActions = codeActions,
        )
    }
    val plugins = remember(a2uiPlugin) { listOf(a2uiPlugin) }
    OneBoxMarkdown(
        markdown = source,
        modifier = modifier,
        isStreaming = isStreaming,
        enableScroll = false,
        onLinkClick = linkClick,
        textStyle = textStyle,
        contentColor = contentColor,
        blockSpacing = blockSpacing,
        components = components,
        plugins = plugins,
    )
}
