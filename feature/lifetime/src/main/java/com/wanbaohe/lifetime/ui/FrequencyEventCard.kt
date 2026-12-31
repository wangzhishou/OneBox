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

package com.wanbaohe.lifetime.ui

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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.lifetime.R
import com.shifenmiao.theme.AppFontMode
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.base.ui.icon.IconAvatar
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
fun FrequencyEventCard(
    iconKey: String,
    eventName: String,
    completedCount: String,
    remainingCount: String,
    unit: String,
    frequencyLabel: String,
    modifier: Modifier = Modifier,
    onLongClick: () -> Unit = {},
) {
    var isFlipped by rememberSaveable { mutableStateOf(false) }

    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "card_flip"
    )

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
        val back by remember { derivedStateOf { rotation > 90f } }
        FrequencyCardFace(
            iconKey = iconKey,
            eventName = eventName,
            count = if (back) remainingCount else completedCount,
            unit = unit,
            frequencyLabel = frequencyLabel,
            labelText = if (back) remainingLabel else completedLabel,
            contrastText = if (back) "$completedLabel · $completedCount $unit" else "$remainingLabel · $remainingCount $unit",
            modifier = if (back) Modifier.graphicsLayer { rotationY = 180f } else Modifier
        )
    }
}

@Composable
private fun FrequencyCardFace(
    iconKey: String,
    eventName: String,
    count: String,
    unit: String,
    frequencyLabel: String,
    labelText: String,
    contrastText: String,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isLargeFont = AppTheme.uiProfile.fontMode != AppFontMode.Regular

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (isLargeFont) 156.dp else 128.dp),
        shape = OneBoxDesignSystem.sectionCardShape,
        style = GlassStyle.Thin,
        colors = CardDefaults.cardColors(
            containerColor = scheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
                    size = 28.dp,
                    containerColor = scheme.primaryContainer,
                    tint = scheme.onPrimaryContainer,
                    shape = ThemeCorners(OneBoxDesignSystem.smallRadius),
                    iconSizeRatio = 0.58f,
                )

                Text(
                    text = frequencyLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End,
                    maxLines = if (isLargeFont) 3 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 中段：事件名 + 核心数字 + 当前态标签
            Text(
                text = eventName,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = scheme.onSurface,
                maxLines = if (isLargeFont) 3 else 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "$count $unit",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.5).sp
                ),
                autoSize = if (isLargeFont) null else TextAutoSize.StepBased(
                    minFontSize = 16.sp,
                    maxFontSize = 24.sp,
                    stepSize = 1.sp,
                ),
                color = scheme.onPrimaryContainer,
                maxLines = if (isLargeFont) Int.MAX_VALUE else 2,
                overflow = if (isLargeFont) TextOverflow.Clip else TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = labelText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 底部：另一面对比数值（替代每张卡都一样的 31% 进度条，同时提示可翻转）
            Text(
                text = contrastText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (isLargeFont) 3 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
