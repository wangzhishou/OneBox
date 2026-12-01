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

package com.shifenmiao.lifetime.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.components.sectionGradient
import com.shifenmiao.common.components.sectionIconColor
import com.shifenmiao.common.components.sectionIconContainerColor
import com.shifenmiao.common.components.sectionThemeForIndex
import com.shifenmiao.lifetime.R
import com.shifenmiao.theme.AppFontMode
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.base.ui.icon.IconAvatar
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.tintedGlassContentColor
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

/**
 * 频率事件卡片（点击翻转显示「已完成 / 待完成」，长按进入编辑）。
 *
 * 布局约束：
 * - 不再使用 `fillMaxSize()` + `Arrangement.SpaceBetween`（在 FlexBox + 大字体无界高度下会导致尾行卡片被拉爆）
 * - 去掉每张卡底部重复无差异的「已过人生 XX%」进度条，改为底部一行对比信息（如「待完成 · 6.1万 顿」），
 *   同时兼顾情感冲击力与翻转可发现性。
 */
@Composable
fun FrequencyEventCard(
    iconKey: String,
    eventName: String,
    completedCount: String,
    remainingCount: String,
    unit: String,
    frequencyLabel: String,
    modifier: Modifier = Modifier,
    themeIndex: Int = 0,
    onLongClick: () -> Unit = {},
) {
    var isFlipped by remember { mutableStateOf(false) }

    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "card_flip"
    )

    val theme = sectionThemeForIndex(themeIndex)
    val containerColor = sectionGradient(theme)
    val onContainerColor = tintedGlassContentColor(containerColor)
    val iconTint = sectionIconColor(theme)
    val iconContainer = sectionIconContainerColor(theme)

    val completedLabel = stringResource(R.string.lifetime_completed_label)
    val remainingLabel = stringResource(R.string.lifetime_remaining_label)

    Box(
        modifier = modifier
            .clip(OneBoxDesignSystem.sectionCardShape)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
            .combinedClickable(
                onClick = { isFlipped = !isFlipped },
                onLongClick = onLongClick,
            )
    ) {
        if (rotation <= 90f) {
            FrequencyCardFace(
                iconKey = iconKey,
                eventName = eventName,
                count = completedCount,
                unit = unit,
                frequencyLabel = frequencyLabel,
                containerColor = containerColor,
                onContainerColor = onContainerColor,
                iconTint = iconTint,
                iconContainer = iconContainer,
                labelText = completedLabel,
                contrastText = "$remainingLabel · $remainingCount $unit",
            )
        } else {
            FrequencyCardFace(
                iconKey = iconKey,
                eventName = eventName,
                count = remainingCount,
                unit = unit,
                frequencyLabel = frequencyLabel,
                containerColor = containerColor,
                onContainerColor = onContainerColor,
                iconTint = iconTint,
                iconContainer = iconContainer,
                labelText = remainingLabel,
                contrastText = "$completedLabel · $completedCount $unit",
                modifier = Modifier.graphicsLayer { rotationY = 180f }
            )
        }
    }
}

@Composable
private fun FrequencyCardFace(
    iconKey: String,
    eventName: String,
    count: String,
    unit: String,
    frequencyLabel: String,
    containerColor: Color,
    onContainerColor: Color,
    iconTint: Color,
    iconContainer: Color,
    labelText: String,
    contrastText: String,
    modifier: Modifier = Modifier
) {
    val isLargeFont = AppTheme.uiProfile.fontMode != AppFontMode.Regular

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (isLargeFont) 172.dp else 154.dp),
        shape = OneBoxDesignSystem.sectionCardShape,
        style = GlassStyle.Regular,
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(OneBoxDesignSystem.cardPadding),
        ) {
            // 顶行：图标 + 频率标签
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconAvatar(
                    iconName = iconKey,
                    fallbackName = eventName,
                    size = 36.dp,
                    containerColor = iconContainer,
                    tint = iconTint,
                    shape = ThemeCorners(OneBoxDesignSystem.smallRadius),
                    iconSizeRatio = 0.58f,
                )

                Text(
                    text = frequencyLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp
                    ),
                    color = onContainerColor.copy(alpha = 0.68f),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End,
                    maxLines = if (isLargeFont) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 中段：事件名 + 核心数字 + 当前态标签
            Text(
                text = eventName,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = onContainerColor,
                maxLines = if (isLargeFont) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "$count $unit",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp
                ),
                autoSize = if (isLargeFont) null else TextAutoSize.StepBased(
                    minFontSize = 16.sp,
                    maxFontSize = 24.sp,
                    stepSize = 1.sp,
                ),
                color = iconTint,
                maxLines = if (isLargeFont) Int.MAX_VALUE else 1,
                overflow = if (isLargeFont) TextOverflow.Clip else TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = labelText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = onContainerColor.copy(alpha = 0.62f),
                maxLines = 1,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 底部：另一面对比数值（替代每张卡都一样的 31% 进度条，同时提示可翻转）
            Text(
                text = contrastText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = onContainerColor.copy(alpha = 0.58f),
                maxLines = if (isLargeFont) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
