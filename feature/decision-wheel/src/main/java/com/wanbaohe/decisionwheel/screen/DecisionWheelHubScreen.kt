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

package com.wanbaohe.decisionwheel.screen

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.database.decision_wheel.entity.WheelHistoryEntity
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.decisionwheel.R
import com.wanbaohe.decisionwheel.component.DecisionWheel
import com.wanbaohe.decisionwheel.component.DecisionWheelRouterComponent
import com.wanbaohe.decisionwheel.data.DecisionWheelPresetsProvider

@Immutable
private data class HubCardEntry(
    val key: String,
    val title: String,
    val optionNames: List<String>,
    val colors: List<Color>,
    val isRecent: Boolean,
    val wheelId: String? = null,
    val template: DecisionWheelPresetsProvider.PresetDefinitionLocalized? = null
)

@Composable
fun DecisionWheelHubScreen(
    router: DecisionWheelRouterComponent
) {
    val wheels by router.wheels.collectAsState()
    val history by router.history.collectAsState()
    val lastWheel by router.lastWheel.collectAsState()
    val templates = remember(router) { router.templates }

    val latestHistoryForLast = remember(history, lastWheel) {
        val targetId = lastWheel?.id ?: return@remember null
        history.firstOrNull { it.wheelId == targetId }
    }

    // 单一去重列表：先放用户已有转盘，再补齐未入库的新预置模板，避免同名重复展示
    val entries = remember(wheels, templates, lastWheel?.id) {
        val existingTitles = wheels.mapTo(HashSet()) { it.title }
        val savedEntries = wheels.map { wheel ->
            HubCardEntry(
                key = "wheel_${wheel.id}",
                title = wheel.title,
                optionNames = wheel.options.map { it.name },
                colors = wheel.options.map { it.color },
                isRecent = wheel.id == lastWheel?.id,
                wheelId = wheel.id
            )
        }
        val templateEntries = templates
            .filterNot { it.title in existingTitles }
            .map { template ->
                val palette = DecisionWheelRouterComponent.TEMPLATE_BASE_COLORS
                val baseColor = palette[kotlin.math.abs(template.id.hashCode()) % palette.size]
                val colors = ColorGenerator.generateSegmentBackgrounds(
                    baseColor = baseColor,
                    count = template.options.size.coerceAtLeast(2)
                )
                HubCardEntry(
                    key = "tpl_${template.id}",
                    title = template.title,
                    optionNames = template.options,
                    colors = colors,
                    isRecent = false,
                    template = template
                )
            }
        savedEntries + templateEntries
    }

    val aiPromptTemplate = stringResource(R.string.hub_ai_prompt)

    BaseScreen(
        title = stringResource(R.string.decision_wheel_title),
        onGoBack = router::onTabBack,
        showNavigationBarsPadding = false,
        actions = {
            GlassIconButton(onClick = { router.openAiAssistant(aiPromptTemplate) }) {
                Icon(
                    imageVector = Icons.Outlined.LineAutoFix,
                    contentDescription = stringResource(R.string.ai_create_options)
                )
            }
            GlassIconButton(onClick = router::createWheel) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.create_wheel)
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = OneBoxDesignSystem.screenPadding,
                    end = OneBoxDesignSystem.screenPadding,
                    top = 12.dp,
                    bottom = 12.dp
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 顶部 Hero：继续上次 / AI 引导
            val recent = lastWheel
            if (recent != null) {
                ContinueLastCard(
                    wheel = recent,
                    lastHistory = latestHistoryForLast,
                    onClick = { router.openWheel(recent.id) }
                )
            } else {
                AiStartHeroCard(
                    onClick = { router.openAiAssistant(aiPromptTemplate) }
                )
            }

            // 单一决策项目标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.my_wheels),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (wheels.isNotEmpty()) {
                    GlassTextButton(
                        onClick = router::openWheelList,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.hub_manage_wheels),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // FlexBox 自适应多列卡片网格（手机 2 列 / 平板 3 列）
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val gap = 12.dp
                val columns = if (maxWidth >= 600.dp) 3 else 2
                val cardWidth = (maxWidth - gap * (columns - 1)) / columns

                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        columnGap(gap)
                        rowGap(gap)
                    }
                ) {
                    entries.forEach { entry ->
                        HubWheelGridCard(
                            entry = entry,
                            modifier = Modifier.width(cardWidth),
                            onClick = {
                                when {
                                    entry.wheelId != null -> router.openWheel(entry.wheelId)
                                    entry.template != null -> router.openTemplate(entry.template)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueLastCard(
    wheel: DecisionWheel,
    lastHistory: WheelHistoryEntity?,
    onClick: () -> Unit
) {
    val relativeTime = remember(lastHistory?.timestamp) {
        lastHistory?.timestamp?.let {
            DateUtils.getRelativeTimeSpanString(
                it,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS
            ).toString()
        }
    }
    val wheelColors = remember(wheel.options) { wheel.options.map { it.color } }

    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = OneBoxDesignSystem.sectionCardShape,
        style = OneBoxDesignSystem.sectionGlassStyle,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                MiniWheelPreview(
                    colors = wheelColors,
                    size = 56.dp,
                    centerDotColor = MaterialTheme.colorScheme.primaryContainer
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LinePlay,
                        contentDescription = stringResource(R.string.start),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.hub_continue_last),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = wheel.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (lastHistory != null && relativeTime != null) {
                    Text(
                        text = stringResource(
                            R.string.hub_last_result,
                            lastHistory.selectedOptionName,
                            relativeTime
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = stringResource(R.string.options_count, wheel.options.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Icon(
                imageVector = Icons.Outlined.LineChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AiStartHeroCard(
    onClick: () -> Unit
) {
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = OneBoxDesignSystem.sectionCardShape,
        style = OneBoxDesignSystem.sectionGlassStyle,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineAutoFix,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.hub_ai_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = stringResource(R.string.hub_ai_card_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Outlined.LineChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HubWheelGridCard(
    entry: HubCardEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (entry.isRecent) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val titleColor = if (entry.isRecent) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subtitleColor = if (entry.isRecent) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    GlassCard(
        onClick = onClick,
        modifier = modifier,
        shape = OneBoxDesignSystem.sectionCardShape,
        style = OneBoxDesignSystem.sectionGlassStyle,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                MiniWheelPreview(
                    colors = entry.colors,
                    size = 46.dp,
                    centerDotColor = containerColor
                )

                if (entry.isRecent) {
                    Text(
                        text = stringResource(R.string.hub_recent_badge),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .clip(ThemeCorners(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.options_count, entry.optionNames.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = subtitleColor
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.optionNames.take(4).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 卡片上的迷你真实转盘预览：直接按选项色绘制扇区，纯 Canvas 无额外对象分配。
 */
@Composable
private fun MiniWheelPreview(
    colors: List<Color>,
    size: Dp,
    centerDotColor: Color,
    modifier: Modifier = Modifier
) {
    val fallback = MaterialTheme.colorScheme.primaryContainer
    val safeColors = remember(colors, fallback) {
        if (colors.isEmpty()) listOf(fallback)
        else colors.map { if (it == Color.Unspecified) fallback else it }
    }

    Canvas(modifier = modifier.size(size)) {
        val sweep = 360f / safeColors.size
        val diameter = this.size.minDimension
        val topLeft = Offset(
            (this.size.width - diameter) / 2f,
            (this.size.height - diameter) / 2f
        )
        val arcSize = Size(diameter, diameter)

        safeColors.forEachIndexed { index, color ->
            drawArc(
                color = color,
                startAngle = index * sweep - 90f,
                sweepAngle = sweep,
                useCenter = true,
                topLeft = topLeft,
                size = arcSize
            )
        }

        drawCircle(
            color = centerDotColor,
            radius = diameter * 0.16f,
            center = Offset(this.size.width / 2f, this.size.height / 2f)
        )
    }
}
