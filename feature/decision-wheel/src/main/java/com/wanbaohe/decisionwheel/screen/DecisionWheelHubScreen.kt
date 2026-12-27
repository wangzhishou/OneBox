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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.database.decision_wheel.entity.WheelHistoryEntity
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountWallet
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoFix
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBugReport
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCasino
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCelebration
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCoffee
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDecisionWheel
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocHome
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocalDrink
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestaurant
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShoppingCart
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.decisionwheel.R
import com.wanbaohe.decisionwheel.component.DecisionWheel
import com.wanbaohe.decisionwheel.component.DecisionWheelRouterComponent
import com.wanbaohe.decisionwheel.data.DecisionWheelPresetsProvider
import com.wanbaohe.decisionwheel.data.WheelPresetCategory
import kotlin.math.cos
import kotlin.math.sin

@Immutable
private data class HubCardEntry(
    val key: String,
    val title: String,
    val optionNames: List<String>,
    val colors: List<Color>,
    val icon: ImageVector,
    val category: WheelPresetCategory?,
    val isRecent: Boolean,
    val wheelId: String? = null,
    val template: DecisionWheelPresetsProvider.PresetDefinitionLocalized? = null
)

internal fun wheelPresetIconFor(templateId: String?): ImageVector = when (templateId) {
    "food" -> Icons.Outlined.LineRestaurant
    "drink" -> Icons.Outlined.LineLocalDrink
    "buy_or_not" -> Icons.Outlined.LineShoppingCart
    "drink_penalty" -> Icons.Outlined.LineCelebration
    "truth_dare" -> Icons.Outlined.LineCasino
    "who_pays" -> Icons.Outlined.LineAccountWallet
    "blame" -> Icons.Outlined.LineBugReport
    "after_work" -> Icons.Outlined.LineCoffee
    "date_night" -> Icons.Outlined.LineFavorite
    "chores" -> Icons.Outlined.LineLocHome
    else -> Icons.Outlined.LineDecisionWheel
}

@Composable
fun DecisionWheelHubScreen(
    router: DecisionWheelRouterComponent
) {
    val wheels by router.wheels.collectAsState()
    val history by router.history.collectAsState()
    val lastWheel by router.lastWheel.collectAsState()
    val templates = remember(router) { router.templates }
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f

    var selectedCategory by remember { mutableStateOf<WheelPresetCategory?>(null) }

    val templateByTitle = remember(templates) { templates.associateBy { it.title } }
    val latestHistoryForLast = remember(history, lastWheel) {
        val targetId = lastWheel?.id ?: return@remember null
        history.firstOrNull { it.wheelId == targetId }
    }

    // 去重列表：若顶部 Hero 已展示「继续上次」，在「全部」视图下方网格不再重复展示同一转盘
    val entries = remember(wheels, templates, lastWheel?.id, selectedCategory, isDark) {
        val existingTitles = wheels.mapTo(HashSet()) { it.title }
        val heroWheelId = if (selectedCategory == null) lastWheel?.id else null

        val savedEntries = wheels
            .filterNot { it.id == heroWheelId }
            .map { wheel ->
                val matchedTemplate = templateByTitle[wheel.title]
                HubCardEntry(
                    key = "wheel_${wheel.id}",
                    title = wheel.title,
                    optionNames = wheel.options.map { it.name },
                    colors = wheel.options.map { ColorGenerator.harmonizeSectorForTheme(it.color, isDark) },
                    icon = wheelPresetIconFor(matchedTemplate?.id),
                    category = matchedTemplate?.category,
                    isRecent = wheel.id == lastWheel?.id,
                    wheelId = wheel.id
                )
            }
            .filter { selectedCategory == null || it.category == selectedCategory }

        val templateEntries = templates
            .filterNot { it.title in existingTitles }
            .filter { selectedCategory == null || it.category == selectedCategory }
            .map { template ->
                val colors = ColorGenerator.generateHarmoniousWheelColors(
                    baseColor = template.seedColor,
                    count = template.options.size.coerceAtLeast(2),
                    isDark = isDark
                )
                HubCardEntry(
                    key = "tpl_${template.id}",
                    title = template.title,
                    optionNames = template.options,
                    colors = colors,
                    icon = wheelPresetIconFor(template.id),
                    category = template.category,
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
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            navigationIconContentColor = colorScheme.onSurface,
            titleContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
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
                    start = AppTheme.dimens.pageHorizontal,
                    end = AppTheme.dimens.pageHorizontal,
                    top = 8.dp,
                    bottom = 16.dp
                ),
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.contentGap)
        ) {
            val recent = lastWheel
            if (recent != null) {
                ContinueLastCard(
                    wheel = recent,
                    lastHistory = latestHistoryForLast,
                    isDark = isDark,
                    onClick = { router.openWheel(recent.id) }
                )
            } else {
                AiStartHeroCard(
                    onClick = { router.openAiAssistant(aiPromptTemplate) }
                )
            }

            // 标题行 + 管理入口
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.my_wheels),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface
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

            // 场景分类轻筛选（直接复用已完备 21 语言的 preset_category_* 字符串）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassFilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = {
                        Text(
                            text = stringResource(R.string.hub_view_all),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                WheelPresetCategory.entries.forEach { category ->
                    GlassFilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                        },
                        label = {
                            Text(
                                text = stringResource(category.labelRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            // FlexBox 自适应多列网格（手机 2 列 / 平板竖屏 3 列 / Pad 横屏 4 列）
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val gap = 12.dp
                val columns = when {
                    maxWidth >= 900.dp -> 4
                    maxWidth >= 600.dp -> 3
                    else -> 2
                }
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
    isDark: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val relativeTime = remember(lastHistory?.timestamp) {
        lastHistory?.timestamp?.let {
            DateUtils.getRelativeTimeSpanString(
                it,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS
            ).toString()
        }
    }
    val wheelColors = remember(wheel.options, isDark) {
        wheel.options.map { ColorGenerator.harmonizeSectorForTheme(it.color, isDark) }
    }

    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = OneBoxDesignSystem.sectionCardShape,
        style = GlassStyle.Medium,
        borderWidth = 0.dp,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PrecisionMiniWheelPreview(
                colors = wheelColors,
                size = 64.dp,
                centerIcon = Icons.Outlined.LinePlay,
                centerBgColor = colorScheme.surfaceContainer,
                centerIconTint = colorScheme.onSurface,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.hub_continue_last),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onPrimaryContainer
                )
                Text(
                    text = wheel.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onPrimaryContainer,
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
                        color = colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = stringResource(R.string.options_count, wheel.options.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onPrimaryContainer
                    )
                }
            }

            Icon(
                imageVector = Icons.Outlined.LineKeyboardArrowRight,
                contentDescription = null,
                tint = colorScheme.onPrimaryContainer,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize)
            )
        }
    }
}

@Composable
private fun AiStartHeroCard(
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = OneBoxDesignSystem.sectionCardShape,
        style = GlassStyle.Medium,
        borderWidth = 0.dp,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.secondaryContainer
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
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineAutoFix,
                    contentDescription = null,
                    tint = colorScheme.onSurface,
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
                    color = colorScheme.onSecondaryContainer
                )
                Text(
                    text = stringResource(R.string.hub_ai_card_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSecondaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Outlined.LineKeyboardArrowRight,
                contentDescription = null,
                tint = colorScheme.onSecondaryContainer,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize)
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
    val colorScheme = MaterialTheme.colorScheme
    val containerColor = if (entry.isRecent) {
        colorScheme.secondaryContainer
    } else {
        colorScheme.surfaceContainer
    }
    val titleColor = if (entry.isRecent) {
        colorScheme.onSecondaryContainer
    } else {
        colorScheme.onSurface
    }
    val subtitleColor = if (entry.isRecent) {
        colorScheme.onSecondaryContainer
    } else {
        colorScheme.onSurfaceVariant
    }

    GlassCard(
        onClick = onClick,
        modifier = modifier,
        shape = OneBoxDesignSystem.sectionCardShape,
        style = OneBoxDesignSystem.sectionGlassStyle,
        borderWidth = 0.dp,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                PrecisionMiniWheelPreview(
                    colors = entry.colors,
                    size = 52.dp,
                    centerIcon = entry.icon,
                    centerBgColor = colorScheme.surfaceContainerHigh,
                    centerIconTint = colorScheme.onSurface,
                )

                Text(
                    text = stringResource(R.string.options_count, entry.optionNames.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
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
 * 精工双环微缩转盘预览：纯 Canvas 绘制外金属环、微销钉与 HCT 柔釉扇区，中心嵌入 24×24 线性场景微标。
 */
@Composable
internal fun PrecisionMiniWheelPreview(
    colors: List<Color>,
    size: Dp,
    centerIcon: ImageVector,
    centerBgColor: Color,
    centerIconTint: Color,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val fallback = colorScheme.primaryContainer
    val safeColors = remember(colors, fallback) {
        if (colors.isEmpty()) listOf(fallback)
        else colors.map { if (it == Color.Unspecified) fallback else it }
    }
    val rimLight = if (isDark) colorScheme.onSurface.copy(alpha = 0.28f) else colorScheme.surfaceContainerLowest
    val rimDark = if (isDark) Color.Black.copy(alpha = 0.45f) else colorScheme.onSurface.copy(alpha = 0.16f)
    val pegColor = if (isDark) colorScheme.onSurface.copy(alpha = 0.65f) else colorScheme.surfaceContainerLowest

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val d = this.size.minDimension
            val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            val dialR = d * 0.5f

            // Borderless sectors
            val sweep = 360f / safeColors.size
            val topLeft = Offset(center.x - dialR, center.y - dialR)
            val arcSize = Size(dialR * 2f, dialR * 2f)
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

            // Minimal borderless center cap
            drawCircle(
                color = centerBgColor,
                radius = d * 0.23f,
                center = center
            )
        }

        Icon(
            imageVector = centerIcon,
            contentDescription = null,
            tint = centerIconTint,
            modifier = Modifier.size(size * 0.27f)
        )
    }
}
