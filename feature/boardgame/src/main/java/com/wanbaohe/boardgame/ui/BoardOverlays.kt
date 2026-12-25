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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAnalytics
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFlag
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.wanbaohe.boardgame.R
import com.wanbaohe.core.ui.widget.enhanced.BasicEnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.floatingPanelTint
import com.wanbaohe.core.ui.widget.enhanced.isOverlayGlassAvailable
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.LocalPillButtonGlassStyle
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
 * 终局结算弹窗：复用 [BasicEnhancedAlertDialog] 触发全局背景虚化，卡片采用高清晰度磨砂/实底容器色，
 * 右上角提供独立关闭图标按钮，底部操作区采用居中对称等宽排布且所有按钮前置线性图标。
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
        emphasizeResult -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val cardShape = ThemeCorners(OneBoxDesignSystem.largeRadius)
    val cardColor = MaterialTheme.colorScheme.surfaceContainerLow
    val useGlass = isOverlayGlassAvailable()
    val closeContentDescription = dismissLabel.ifBlank { stringResource(R.string.boardgame_close) }

    BasicEnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        modifier = modifier,
        properties = DialogProperties(
            dismissOnBackPress = onDismiss != null,
            dismissOnClickOutside = onDismiss != null,
        ),
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 296.dp, max = 360.dp)
                .fillMaxWidth()
                .clip(cardShape)
                .then(
                    if (useGlass) {
                        Modifier.floatingPanelTint(cardShape, cardColor)
                    } else {
                        Modifier.background(cardColor, cardShape)
                    }
                ),
        ) {
            if (onDismiss != null) {
                GlassIconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 8.dp),
                    style = GlassStyle.Regular,
                    glassBorderWidth = 0.dp,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClose,
                        contentDescription = closeContentDescription,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OneBoxLeadingIconBadge(
                    icon = badgeIcon,
                    modifier = Modifier.size(48.dp),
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = resultTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = titleColor,
                        textAlign = TextAlign.Center,
                    )
                    if (resultSubtitle.isNotBlank()) {
                        Text(
                            text = resultSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                val labelStyle = MaterialTheme.typography.labelLarge
                val buttonAutoSize = remember(labelStyle.fontSize) {
                    val maxSize = labelStyle.fontSize.takeIf { it.isSpecified } ?: 14.sp
                    val minSize = 11.sp
                    TextAutoSize.StepBased(
                        minFontSize = if (maxSize > minSize) minSize else maxSize,
                        maxFontSize = maxSize,
                        stepSize = 0.5.sp,
                    )
                }
                val hasBack = onBack != null && backLabel.isNotBlank()
                CompositionLocalProvider(LocalPillButtonGlassStyle provides GlassStyle.Dense) {
                    if (hasBack) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OnePrimaryButton(
                                text = restartLabel,
                                leadingIcon = Icons.Outlined.LineRestartAlt,
                                onClick = onRestart,
                                modifier = Modifier.fillMaxWidth(),
                                textAutoSize = buttonAutoSize,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OneSecondaryButton(
                                    text = backLabel,
                                    leadingIcon = Icons.Outlined.LineChevronLeft,
                                    onClick = onBack!!,
                                    modifier = Modifier.weight(1f),
                                    textAutoSize = buttonAutoSize,
                                )
                                OneSecondaryButton(
                                    text = reviewLabel,
                                    leadingIcon = Icons.Outlined.LineAnalytics,
                                    onClick = onReview,
                                    modifier = Modifier.weight(1f),
                                    textAutoSize = buttonAutoSize,
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OneSecondaryButton(
                                text = reviewLabel,
                                leadingIcon = Icons.Outlined.LineAnalytics,
                                onClick = onReview,
                                modifier = Modifier.weight(1f),
                                textAutoSize = buttonAutoSize,
                            )
                            OnePrimaryButton(
                                text = restartLabel,
                                leadingIcon = Icons.Outlined.LineRestartAlt,
                                onClick = onRestart,
                                modifier = Modifier.weight(1f),
                                textAutoSize = buttonAutoSize,
                            )
                        }
                    }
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
    val pillShape = ThemeCorners(999.dp)
    val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val useGlass = isOverlayGlassAvailable()
    Surface(
        onClick = onClick,
        modifier = modifier
            .align(Alignment.TopCenter)
            .padding(top = 10.dp)
            .then(
                if (useGlass) {
                    Modifier.floatingPanelTint(pillShape, containerColor)
                } else {
                    Modifier
                }
            ),
        shape = pillShape,
        color = if (useGlass) Color.Transparent else containerColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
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
