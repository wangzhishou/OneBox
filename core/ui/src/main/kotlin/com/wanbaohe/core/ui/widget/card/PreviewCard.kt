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

package com.wanbaohe.core.ui.widget.card

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults

/**
 * Shared card shape for project galleries: preview on top, title and meta below.
 *
 * 卡片自身不写死高度,由内容撑开:调用方只给宽度即可,避免大字体的设备上
 * 第二行 meta 被固定高度裁掉。[dense] 把第二行收小一号,给横向卡片腾出空间。
 *
 * [titleLines] 固定标题行数(同时设 minLines/maxLines),多行标题在横排卡片里
 * 也保持逐项等高:短标题留白,长标题折行显示完整,不落省略号。
 * [meta] 为 null 时不占行(尺寸这类附属信息建议改成预览图上的标签),
 * 非空时按卡片宽度自动缩字号,不因系统字号放大而截断。
 */
@Composable
fun PreviewCard(
    title: String,
    meta: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dense: Boolean = false,
    titleLines: Int = 1,
    preview: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    Column(
        modifier = modifier
            .clip(ShapeDefaults.default)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.35f)
                .clip(ShapeDefaults.small)
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            preview()
            overlay()
        }
        Spacer(Modifier.height(if (dense) 6.dp else 8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            minLines = titleLines,
            maxLines = titleLines,
            overflow = TextOverflow.Ellipsis
        )
        if (!meta.isNullOrBlank()) {
            val metaStyle = if (dense) {
                MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp)
            } else {
                MaterialTheme.typography.labelSmall
            }
            Text(
                text = meta,
                style = metaStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = if (dense) {
                    TextAutoSize.StepBased(
                        minFontSize = 8.sp,
                        maxFontSize = metaStyle.fontSize,
                        stepSize = 0.25.sp
                    )
                } else {
                    null
                }
            )
        }
    }
}

/** Compact label placed on top of a card preview. */
@Composable
fun PreviewCardTag(
    text: String,
    modifier: Modifier = Modifier,
    dense: Boolean = false,
) {
    val style = if (dense) {
        MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp)
    } else {
        MaterialTheme.typography.labelSmall
    }
    Text(
        text = text,
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        autoSize = if (dense) {
            // 尺寸这种数字型标签横向很吃宽度:按可用宽度缩字号,别让它掉成省略号
            TextAutoSize.StepBased(
                minFontSize = 8.sp,
                maxFontSize = style.fontSize,
                stepSize = 0.25.sp
            )
        } else {
            null
        },
        modifier = modifier
            .clip(ShapeDefaults.extraSmall)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(
                horizontal = if (dense) 5.dp else 6.dp,
                vertical = if (dense) 1.dp else 2.dp
            )
    )
}

/** Small action button for card overlays; keeps the card grid uncluttered. */
@Composable
fun PreviewCardActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(ShapeDefaults.circle)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
    ) {
        icon()
    }
}
