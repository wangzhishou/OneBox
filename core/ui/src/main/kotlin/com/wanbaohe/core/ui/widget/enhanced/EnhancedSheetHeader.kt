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

package com.wanbaohe.core.ui.widget.enhanced

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import kotlin.math.max

/**
 * 底部弹层统一头部(样式基准:图文创建「编辑文字」面板):
 * 顶部居中紧凑拖动条 → 居中标题 → 两侧插槽与右上角关闭。
 * 关闭按钮对「拖动条 + 标题」整个头部区域垂直居中。
 *
 * 标题按两侧插槽中较宽的一侧对称留白,长标题省略,不会再被右上角文案盖住。
 * [titleTrailing] 跟在标题文字后面,和标题一起居中,不占右侧关闭按钮的位置。
 * 作为 sheetContent 第一个子项使用时保持固定不随内容滚动;此时宿主 Sheet 应传
 * `dragHandle = {}` 抑制默认拖动条([showDragHandle]=true 已内嵌紧凑条)。
 */
@Composable
fun EnhancedSheetHeader(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    closeEnabled: Boolean = true,
    showDragHandle: Boolean = true,
    showCloseButton: Boolean = true,
    titleStyle: TextStyle = MaterialTheme.typography.titleMediumEmphasized,
    titleTrailing: @Composable (() -> Unit)? = null,
    startContent: @Composable RowScope.() -> Unit = {},
    endContent: @Composable RowScope.() -> Unit = {},
) {
    val edge = 8.dp
    val titleGap = 8.dp
    SubcomposeLayout(modifier = modifier.fillMaxWidth()) { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val edgePx = edge.roundToPx()
        val gapPx = titleGap.roundToPx()

        val handlePlaceables = if (showDragHandle) {
            subcompose(SheetHeaderSlot.Handle) { SheetDragHandle() }
                .map { it.measure(loose) }
        } else {
            emptyList()
        }
        val startPlaceables = subcompose(SheetHeaderSlot.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) { startContent() }
        }.map { it.measure(loose) }
        val endPlaceables = subcompose(SheetHeaderSlot.End) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                endContent()
                if (showCloseButton) {
                    SheetCloseButton(onClose = onClose, enabled = closeEnabled)
                }
            }
        }.map { it.measure(loose) }

        val startWidth = startPlaceables.maxOfOrNull { it.width } ?: 0
        val endWidth = endPlaceables.maxOfOrNull { it.width } ?: 0
        val titleInset = (max(startWidth, endWidth) + gapPx + edgePx).toDp()

        val titlePlaceables = subcompose(SheetHeaderSlot.Title) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = titleInset),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = title,
                        style = titleStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    titleTrailing?.invoke()
                }
            }
        }.map { it.measure(constraints.copy(minHeight = 0)) }

        val handleHeight = handlePlaceables.maxOfOrNull { it.height } ?: 0
        val titleHeight = titlePlaceables.maxOfOrNull { it.height } ?: 0
        val sideHeight = max(
            startPlaceables.maxOfOrNull { it.height } ?: 0,
            endPlaceables.maxOfOrNull { it.height } ?: 0,
        )
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
        val height = max(handleHeight + titleHeight, sideHeight)

        layout(width, height) {
            handlePlaceables.forEach { it.place(0, 0) }
            titlePlaceables.forEach { it.place(0, handleHeight) }
            startPlaceables.forEach {
                it.place(edgePx, (height - it.height) / 2)
            }
            endPlaceables.forEach {
                it.place(width - edgePx - it.width, (height - it.height) / 2)
            }
        }
    }
}

private enum class SheetHeaderSlot { Handle, Start, End, Title }

@Composable
private fun SheetDragHandle() {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 8.dp, bottom = 2.dp)
                .size(width = 32.dp, height = 4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
        )
    }
}

@Composable
private fun SheetCloseButton(
    onClose: () -> Unit,
    enabled: Boolean,
) {
    EnhancedIconButton(
        onClick = onClose,
        enabled = enabled,
    ) {
        Icon(
            imageVector = Icons.Outlined.LineClose,
            contentDescription = stringResource(CoreR.string.close),
            modifier = Modifier.size(22.dp),
        )
    }
}
