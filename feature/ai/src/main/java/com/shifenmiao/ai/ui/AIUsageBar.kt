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

package com.shifenmiao.ai.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.ActionButton
import com.wanbaohe.base.ui.DeleteConfirmDialog
import com.shifenmiao.core.R
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.NoteAdd
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlag
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare

private val CompactActionTouchSize = 36.dp

@Composable
fun AIUsageBar(
    modifier: Modifier = Modifier,
    message: MessageEntity,
    isShowReGenerate: Boolean = false,
    showTokens: Boolean = true,
    // 图标/计数的前景色由容器色系决定：中性卡片传 onSurfaceVariant，
    // 彩色卡片（AI 互聊里 primaryContainer 那一侧）传 onPrimaryContainer，否则图标会糊在底上
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onDelete: ((String) -> Unit)? = {},
    reGenerate: () -> Unit = {},
    onShare: ((String) -> Unit)? = {},
    onNoteAdd: () -> Unit = {},
    onCreateCard: () -> Unit = {},
    onReport: (() -> Unit)? = null,
) {
    val showDeleteDialog = remember { mutableStateOf(false) }

    // 外层铺满整行保证底部圆角卡片段与上方消息等宽；内层用 widthIn(min = maxWidth) + SpaceBetween
    // 左侧放消息自身操作，右侧放 Token 计数 + 外部跳转操作（分享/笔记/图文卡片），窄屏仍可平滑横向滚动
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .widthIn(min = maxWidth)
                .padding(
                    // 36dp 热区内 24dp 圆形自带 6dp 留白，左右各 6dp 恰好与上方正文 12dp 对齐
                    start = 6.dp,
                    end = 6.dp,
                    top = AppTheme.dimens.paddingExtraSmall,
                    bottom = AppTheme.dimens.paddingSmall,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isShowReGenerate) {
                    ActionButton(
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.ai_stream_answer_regenerate),
                        contentColor = contentColor,
                        touchSize = CompactActionTouchSize,
                        onClick = {
                            reGenerate.invoke()
                        }
                    )
                }
                ActionButton(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(R.string.copy),
                    contentColor = contentColor,
                    touchSize = CompactActionTouchSize,
                    onClick = {
                        Clipboard.copy(message.answer)
                    }
                )
                if (onDelete != null) {
                    ActionButton(
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.delete),
                        contentColor = contentColor,
                        touchSize = CompactActionTouchSize,
                        onClick = { showDeleteDialog.value = true },
                    )
                }
                onReport?.let { report ->
                    ActionButton(
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFlag,
                        contentDescription = stringResource(R.string.ai_content_report_action),
                        contentColor = contentColor,
                        touchSize = CompactActionTouchSize,
                        onClick = report
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showTokens) {
                    Text(
                        modifier = Modifier.padding(start = 8.dp, end = 2.dp),
                        text = pluralStringResource(
                            R.plurals.ai_chat_token_count,
                            message.totalTokens.coerceAtLeast(0),
                            message.totalTokens.coerceAtLeast(0),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor,
                        maxLines = 1,
                    )
                }
                if (onShare != null) {
                    ActionButton(
                        icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShare,
                        contentDescription = stringResource(R.string.share_url),
                        contentColor = contentColor,
                        touchSize = CompactActionTouchSize,
                        onClick = {
                            onShare("")
                        }
                    )
                }
                ActionButton(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.NoteAdd,
                    contentDescription = stringResource(R.string.new_note),
                    contentColor = contentColor,
                    touchSize = CompactActionTouchSize,
                    onClick = {
                        onNoteAdd()
                    }
                )
                ActionButton(
                    // 原 LineTextCard 是「卡片+横线+小图」的自绘方块，表意含混；
                    // 功能是生成图片卡片，换成一眼可辨的 Outline 图片图标
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImage,
                    contentDescription = stringResource(R.string.text_card),
                    contentColor = contentColor,
                    touchSize = CompactActionTouchSize,
                    onClick = onCreateCard
                )
            }
        }
    }
    if (showDeleteDialog.value && onDelete != null) {
        DeleteConfirmDialog(
            showDeleteDialogState = showDeleteDialog,
            onDelete = {
                onDelete.invoke(message.completionId)
            }
        )
    }
}
