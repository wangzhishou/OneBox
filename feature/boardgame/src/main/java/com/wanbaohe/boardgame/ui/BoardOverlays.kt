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

package com.wanbaohe.boardgame.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAnalytics
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlag
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxLeadingIconBadge
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton

/** 棋盘与遮罩共用精致圆角。 */
val BoardShape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)

/**
 * 透明拦截层（仅用于暂停或 AI 先手拦截），不铺灰框，保持棋盘边缘通透贴边质感。
 */
@Composable
fun BoxScope.BoardCover(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .matchParentSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * 悬浮在棋盘底部的轻量开局胶囊（不铺白雾遮挡盘面），适合 AI 先手或暂停恢复。
 */
@Composable
fun BoxScope.BoardStartOverlay(
    startLabel: String,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoardCover(modifier) {
        OnePrimaryButton(
            text = startLabel,
            leadingIcon = Icons.Outlined.LinePlay,
            onClick = onStart,
        )
    }
}

/**
 * 终局结算卡片：彻底移除原始 Emoji 与裸 M3 按钮，
 * 使用线性矢量徽章 + Dense 玻璃卡片 + OnePrimaryButton / OneSecondaryButton。
 */
@Composable
fun BoxScope.BoardGameOverOverlay(
    resultTitle: String,
    restartLabel: String,
    reviewLabel: String,
    onRestart: () -> Unit,
    onReview: () -> Unit,
    modifier: Modifier = Modifier,
    resultSubtitle: String = "",
    emphasizeResult: Boolean = true,
    resultColor: Color = Color.Unspecified,
    headerEmoji: String = "",
    backLabel: String = "",
    onBack: (() -> Unit)? = null,
    dismissLabel: String = "",
    onDismiss: (() -> Unit)? = null,
) {
    val badgeIcon: ImageVector = when {
        headerEmoji.contains("🏁") -> Icons.Outlined.LineFlag
        else -> Icons.Outlined.LineMedal
    }
    val titleColor = when {
        resultColor != Color.Unspecified -> resultColor
        emphasizeResult -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .matchParentSize()
            .clip(BoardShape)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onDismiss?.invoke() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 310.dp),
            shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
            style = GlassStyle.Dense,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OneBoxLeadingIconBadge(
                    icon = badgeIcon,
                    containerColor = if (emphasizeResult) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    iconTint = if (emphasizeResult) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = resultTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = titleColor,
                        textAlign = TextAlign.Center,
                    )
                    if (resultSubtitle.isNotBlank()) {
                        Text(
                            text = resultSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                FlexBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    if (onDismiss != null && dismissLabel.isNotBlank()) {
                        OneSecondaryButton(
                            text = dismissLabel,
                            leadingIcon = Icons.Outlined.LineClose,
                            onClick = onDismiss,
                        )
                    }
                    if (onBack != null && backLabel.isNotBlank()) {
                        OneSecondaryButton(
                            text = backLabel,
                            onClick = onBack,
                        )
                    }
                    OneSecondaryButton(
                        text = reviewLabel,
                        leadingIcon = Icons.Outlined.LineAnalytics,
                        onClick = onReview,
                    )
                    OnePrimaryButton(
                        text = restartLabel,
                        leadingIcon = Icons.Outlined.LineRestartAlt,
                        onClick = onRestart,
                    )
                }
            }
        }
    }
}

/**
 * 终局浮层收起后浮在棋盘顶部的紧凑结果胶囊：点按重新展开结算卡。
 */
@Composable
fun BoxScope.BoardResultBadge(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.Unspecified,
) {
    val contentColor = if (accentColor != Color.Unspecified) accentColor else MaterialTheme.colorScheme.onPrimaryContainer
    GlassSurface(
        onClick = onClick,
        modifier = modifier
            .align(Alignment.TopCenter)
            .padding(top = 10.dp),
        shape = ThemeCorners(999.dp),
        style = GlassStyle.Dense,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.LineMedal,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
            )
        }
    }
}
