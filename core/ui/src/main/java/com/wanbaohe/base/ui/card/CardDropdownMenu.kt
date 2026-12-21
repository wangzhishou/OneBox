package com.wanbaohe.base.ui.card

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu

/** 只在打开时测量卡片，向可用空间更大的一侧展开，短窗口内允许菜单滚动。 */
@Composable
fun BoxScope.CardDropdownMenu(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }
    Box(Modifier.matchParentSize().onGloballyPositioned { bounds = it.boundsInWindow() }) {
        val anchor = bounds ?: return@Box
        val density = LocalDensity.current
        val safe = WindowInsets.safeDrawing
        val above = anchor.top - safe.getTop(density)
        val below = LocalWindowInfo.current.containerSize.height - safe.getBottom(density) - anchor.bottom
        val available = with(density) { maxOf(above, below).toDp() }
        EnhancedDropdownMenu(
            expanded = true,
            onDismissRequest = onDismiss,
            modifier = Modifier.matchParentSize(),
            expandUp = above > below,
            maxHeight = (available - 16.dp).coerceAtLeast(72.dp),
        ) {
            content(onDismiss)
        }
    }
}
