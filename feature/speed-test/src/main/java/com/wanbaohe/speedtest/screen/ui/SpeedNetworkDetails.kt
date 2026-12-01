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

package com.wanbaohe.speedtest.screen.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocationOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNetworkCell
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePublic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTimer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUpload
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.speedtest.R
import com.wanbaohe.speedtest.data.SpeedTestConfig
import com.wanbaohe.speedtest.domain.SpeedTestRecord
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem


/** 一行网络信息；只保留真正有值的条目，空闲态不再渲染一整屏 "--"。 */
private data class NetworkInfoItem(
    val icon: ImageVector,
    val label: String,
    val value: String
)

/**
 * 网络与节点详情。
 *
 * 只有拿到测速结果且至少一个字段有值时才出现：进场用淡入 + 纵向展开，
 * 各行按 40ms 间隔轻微上浮淡入；切换历史记录时按时间戳重新播一次。
 */
@Composable
internal fun SpeedNetworkDetails(
    record: SpeedTestRecord?,
    config: SpeedTestConfig?,
    modifier: Modifier = Modifier
) {
    val host = record?.serverHost?.takeIf { it.isNotBlank() }
        ?: config?.serverHost.orEmpty()
    val clientItems = listOf(
        NetworkInfoItem(
            Icons.Outlined.LinePublic,
            stringResource(R.string.speed_test_client_ip),
            record?.clientIp.orEmpty()
        ),
        NetworkInfoItem(
            Icons.Outlined.LineLocationOn,
            stringResource(R.string.speed_test_client_location),
            record?.clientLocation.orEmpty()
        ),
        NetworkInfoItem(
            Icons.Outlined.LineNetworkCell,
            stringResource(R.string.speed_test_client_carrier),
            record?.carrier.orEmpty()
        )
    ).filter { it.value.isNotBlank() }
    val nodeItems = listOf(
        NetworkInfoItem(
            Icons.Outlined.LineTimer,
            stringResource(R.string.speed_test_latency_node),
            record?.latencyNode.orEmpty()
        ),
        NetworkInfoItem(
            Icons.Outlined.LineDownload,
            stringResource(R.string.speed_test_download_node),
            record?.downloadNode.orEmpty()
        ),
        NetworkInfoItem(
            Icons.Outlined.LineUpload,
            stringResource(R.string.speed_test_upload_node),
            record?.uploadNode.orEmpty()
        )
    ).filter { it.value.isNotBlank() }

    val hasData = record != null && (clientItems.isNotEmpty() || nodeItems.isNotEmpty())
    val revealKey = record?.recordedAt ?: 0L
    // 标签列宽度按「当前语言里最长的那一条」实测得出，而不是写死 68dp。
    // 系统字体放大（小米平板 font_scale=1.4）后 12sp 的中文四字标签约 67dp，
    // 写死宽度会把「本机归属」「延迟节点」压成「本机…」「延迟…」；实测宽度同时也保证
    // 各行标签统一列宽、右侧数值起点对齐。
    val labelWidth = rememberNetworkInfoLabelWidth(clientItems, nodeItems)

    AnimatedVisibility(
        visible = hasData,
        modifier = Modifier.fillMaxWidth(),
        enter = fadeIn(tween(260, delayMillis = 60)) + expandVertically(
            animationSpec = tween(300, easing = FastOutSlowInEasing),
            expandFrom = Alignment.Top
        ),
        exit = fadeOut(tween(160)) + shrinkVertically(
            animationSpec = tween(220, easing = FastOutSlowInEasing),
            shrinkTowards = Alignment.Top
        )
    ) {
        GlassCard(
            modifier = modifier.fillMaxWidth(),
            shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            style = GlassStyle.Thin,
            borderWidth = 0.dp
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.speed_test_node_details_title),
                        modifier = Modifier.weight(1f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppTheme.colors.getPrimaryTextColor()
                    )
                    Text(
                        text = host.ifEmpty { "--" },
                        modifier = Modifier.widthIn(max = 156.dp),
                        fontSize = 11.sp,
                        color = AppTheme.colors.getOnInactiveContainerColor(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.size(10.dp))
                clientItems.forEachIndexed { index, item ->
                    NetworkInfoRow(
                        icon = item.icon,
                        label = item.label,
                        value = item.value,
                        revealKey = revealKey,
                        order = index,
                        labelWidth = labelWidth
                    )
                }
                if (clientItems.isNotEmpty() && nodeItems.isNotEmpty()) {
                    NetworkInfoDivider(revealKey, clientItems.size)
                }
                nodeItems.forEachIndexed { index, item ->
                    NetworkInfoRow(
                        icon = item.icon,
                        label = item.label,
                        value = item.value,
                        revealKey = revealKey,
                        order = clientItems.size + index,
                        labelWidth = labelWidth
                    )
                }
            }
        }
    }
}

/**
 * 标签列统一宽度 = 当前语言里最长标签的实测宽度。
 *
 * 下限 68dp 保持与旧版一致，上限 180dp 兜住德语/俄语这类长标签，
 * 避免标签列吃光整行宽度把右侧数值挤没。
 */
@Composable
private fun rememberNetworkInfoLabelWidth(
    clientItems: List<NetworkInfoItem>,
    nodeItems: List<NetworkInfoItem>
): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labels = remember(clientItems, nodeItems) {
        (clientItems + nodeItems).map { it.label }
    }
    return remember(labels, measurer, density) {
        val maxPx = labels.maxOfOrNull { label ->
            measurer.measure(text = label, style = labelTextStyle, maxLines = 1).size.width
        } ?: 0
        with(density) { maxPx.toDp() }.coerceIn(68.dp, 180.dp)
    }
}

/** 与 [NetworkInfoRow] 中标签 Text 保持一致；宽度测量必须用同一字号。 */
private val labelTextStyle = TextStyle(fontSize = 12.sp)

@Composable
private fun NetworkInfoDivider(revealKey: Long, order: Int) {
    val reveal = remember(revealKey, order) { Animatable(0f) }
    LaunchedEffect(revealKey, order) {
        reveal.animateTo(1f, tween(220, delayMillis = 80 + order * 40))
    }
    HorizontalDivider(
        modifier = Modifier
            .padding(vertical = 6.dp)
            .graphicsLayer { alpha = reveal.value },
        color = AppTheme.colors.getInactiveContainerColor()
    )
}

@Composable
private fun NetworkInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    revealKey: Long,
    order: Int,
    labelWidth: Dp,
    modifier: Modifier = Modifier
) {
    val reveal = remember(revealKey, order) { Animatable(0f) }
    LaunchedEffect(revealKey, order) {
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 240,
                delayMillis = 80 + order * 40,
                easing = FastOutSlowInEasing
            )
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .padding(vertical = 4.dp)
            .graphicsLayer {
                alpha = reveal.value
                translationY = (1f - reveal.value) * 8.dp.toPx()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, ThemeCorners(OneBoxDesignSystem.mediumRadius)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            modifier = Modifier.width(labelWidth),
            fontSize = 12.sp,
            color = AppTheme.colors.getOnInactiveContainerColor(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = AppTheme.colors.getPrimaryTextColor(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
