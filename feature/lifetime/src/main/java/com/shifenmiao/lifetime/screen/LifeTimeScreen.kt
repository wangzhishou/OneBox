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

package com.shifenmiao.lifetime.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignContent
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.lifetime.R
import com.shifenmiao.lifetime.component.LifeTimeClockState
import com.shifenmiao.lifetime.component.LifeTimeComponent
import com.shifenmiao.lifetime.domain.model.CountdownStatus
import com.shifenmiao.lifetime.domain.model.FrequencyEvent
import com.shifenmiao.lifetime.domain.model.FrequencyEventStats
import com.shifenmiao.lifetime.domain.model.FrequencyType
import com.shifenmiao.lifetime.domain.model.MilestoneStatus
import com.shifenmiao.lifetime.ui.CountdownEventCard
import com.shifenmiao.lifetime.ui.EventPickerSheet
import com.shifenmiao.lifetime.ui.FrequencyEventCard
import com.shifenmiao.lifetime.ui.HourglassHeroCard
import com.shifenmiao.lifetime.ui.LifeProgressCard
import com.shifenmiao.lifetime.ui.PersonalMilestoneCard
import com.shifenmiao.lifetime.ui.TimeDisplayMode
import com.shifenmiao.lifetime.util.localizedEventUnit
import com.shifenmiao.lifetime.util.localizedPresetEventName
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.NoteAdd
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEventAvailable
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEventRepeat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionCard
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import com.shifenmiao.core.R as CoreR

@Composable
fun LifeTimeScreen(
    component: LifeTimeComponent
) {
    val uiState by component.uiState.collectAsState()
    var showEventPicker by rememberSaveable { mutableStateOf(false) }

    if (showEventPicker) {
        EventPickerSheet(
            visible = true,
            allEvents = uiState.allEvents,
            onDismiss = { showEventPicker = false },
            onToggleEvent = { component.toggleEventEnabled(it) },
            onDeleteEvent = { component.deleteFrequencyEvent(it) },
            onEditEvent = {
                showEventPicker = false
                component.navigateToEditEvent(it.id)
            },
            onAddNewEvent = {
                showEventPicker = false
                component.navigateToAddEvent()
            }
        )
    }

    BaseScreen(
        title = stringResource(R.string.lifetime_title),
        onGoBack = { component.onGoBack() },
        actions = {
            IconButton(
                onClick = { component.navigateToSettings() },
                colors = AppTheme.colors.iconButtonColors()
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettings,
                    contentDescription = stringResource(R.string.lifetime_settings)
                )
            }
        },
        foreground = {
            LifetimeFabMenu(
                onAddMilestone = component::navigateToAddMilestone,
                onAddEvent = component::navigateToAddEvent,
                onAddCountdown = component::navigateToAddCountdown,
            )
        }
    ) {
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.lifetime_loading),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val listState = rememberLazyListState()
            val isHeroVisible by remember {
                derivedStateOf {
                    listState.layoutInfo.visibleItemsInfo.any { it.key == KEY_HERO }
                }
            }

            // 平板/折叠屏限宽 680dp 居中，手机自然撑满，所有分区共享同一套响应式栅格口径
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize()
                ) {
                    val horizontalPadding = OneBoxDesignSystem.screenPadding
                    val contentWidth = (maxWidth - horizontalPadding * 2).coerceAtLeast(1.dp)
                    val gap = OneBoxDesignSystem.itemSpacing
                    // 统一响应式列数：极窄外屏 1 列、手机 2 列、平板/折叠展开 3 列；
                    // 扣 1dp 规避 Float 舍入误差导致 FlexBox 误判放不下而折行
                    val columns = when {
                        contentWidth >= 520.dp -> 3
                        contentWidth >= 260.dp -> 2
                        else -> 1
                    }
                    val gridCardWidth = ((contentWidth - gap * (columns - 1) - 1.dp) / columns)
                        .coerceAtLeast(116.dp)

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = horizontalPadding,
                            vertical = OneBoxDesignSystem.compactSpacing
                        ),
                        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.sectionSpacing)
                    ) {
                        if (uiState.isDemoMode) {
                            item(key = KEY_DEMO_BANNER, contentType = "banner") {
                                DemoBanner(
                                    onClick = { component.navigateToSettings() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        item(key = KEY_HERO, contentType = "hero") {
                            HeroClockItem(
                                clockStateFlow = component.clockState,
                                displayMode = uiState.timeDisplayMode,
                                onToggleMode = { component.toggleTimeDisplayMode() },
                                isVisible = isHeroVisible,
                            )
                        }

                        item(key = KEY_PROGRESS, contentType = "progress") {
                            ProgressClockItem(
                                clockStateFlow = component.clockState,
                                targetAge = uiState.targetAge,
                                isExpanded = uiState.isLifeProgressExpanded,
                                onToggleExpand = { component.toggleLifeProgressExpanded() },
                            )
                        }

                        item(key = KEY_MILESTONES, contentType = "entry_row") {
                            MilestonesSection(
                                milestones = uiState.personalMilestones,
                                cardWidth = gridCardWidth,
                                onAddMilestone = { component.navigateToAddMilestone() },
                                onMilestoneClick = { component.navigateToMilestoneDetail(it.milestone.id) },
                            )
                        }

                        item(key = KEY_COUNTDOWNS, contentType = "entry_row") {
                            CountdownSection(
                                countdowns = uiState.countdowns,
                                cardWidth = gridCardWidth,
                                onAddCountdown = { component.navigateToAddCountdown() },
                                onCountdownClick = { component.navigateToCountdownDetail(it.event.id) },
                            )
                        }

                        item(key = KEY_FREQUENCY, contentType = "frequency_grid") {
                            FrequencyEventsSection(
                                eventStats = uiState.frequencyEventStats,
                                onAddEvent = { component.navigateToAddEvent() },
                                onManage = { showEventPicker = true },
                                onEditEvent = { component.navigateToEditEvent(it.id) },
                                cardWidth = gridCardWidth
                            )
                        }

                        item(key = KEY_BOTTOM_SPACER, contentType = "spacer") {
                            Spacer(modifier = Modifier.height(76.dp))
                        }
                    }
                }
            }
        }
    }
}

/** 仅由本组件订阅秒级时钟流，避免每秒重组外层 LazyColumn 及下方所有卡片。 */
@Composable
private fun HeroClockItem(
    clockStateFlow: StateFlow<LifeTimeClockState>,
    displayMode: TimeDisplayMode,
    onToggleMode: () -> Unit,
    isVisible: Boolean,
) {
    val clockState by clockStateFlow.collectAsState()
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        HourglassHeroCard(
            pastTimeData = clockState.pastTimeData,
            remainingLifeData = clockState.remainingLifeData,
            displayMode = displayMode,
            onToggleMode = onToggleMode,
            isVisible = isVisible,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        )
    }
}

@Composable
private fun ProgressClockItem(
    clockStateFlow: StateFlow<LifeTimeClockState>,
    targetAge: Int,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
) {
    val clockState by clockStateFlow.collectAsState()
    LifeProgressCard(
        remainingLifeData = clockState.remainingLifeData,
        targetAge = targetAge,
        isExpanded = isExpanded,
        onToggleExpand = onToggleExpand,
        modifier = Modifier.fillMaxWidth()
    )
}

private const val KEY_DEMO_BANNER = "demo_banner"
private const val KEY_HERO = "hero_hourglass"
private const val KEY_PROGRESS = "life_progress"
private const val KEY_MILESTONES = "milestones"
private const val KEY_COUNTDOWNS = "countdowns"
private const val KEY_FREQUENCY = "frequency_events"
private const val KEY_BOTTOM_SPACER = "bottom_spacer"

@Composable
private fun DemoBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        onClick = onClick,
        modifier = modifier,
        shape = OneBoxDesignSystem.sectionCardShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        style = GlassStyle.Regular
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = OneBoxDesignSystem.blockSpacing,
                    vertical = OneBoxDesignSystem.compactSpacing
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing)
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineInfo,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.lifetime_demo_hint),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.lifetime_demo_action),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

private data class FabMenuAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
private fun BoxScope.LifetimeFabMenu(
    onAddMilestone: () -> Unit,
    onAddEvent: () -> Unit,
    onAddCountdown: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val scrimAlpha by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "lifetime_fab_scrim"
    )
    val fabRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "lifetime_fab_rotation"
    )
    val fabScale by animateFloatAsState(
        targetValue = if (expanded) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "lifetime_fab_scale"
    )
    val fabContainerColor by animateColorAsState(
        targetValue = if (expanded) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = tween(durationMillis = 200),
        label = "lifetime_fab_container"
    )
    val fabContentColor by animateColorAsState(
        targetValue = if (expanded) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = tween(durationMillis = 200),
        label = "lifetime_fab_content"
    )

    BackHandler(enabled = expanded) {
        expanded = false
    }

    if (expanded || scrimAlpha > 0.01f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.36f * scrimAlpha))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = { expanded = false }
                )
        )
    }

    val actions = listOf(
        FabMenuAction(
            label = stringResource(R.string.lifetime_action_countdown),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEventAvailable,
            onClick = {
                expanded = false
                onAddCountdown()
            },
        ),
        FabMenuAction(
            label = stringResource(R.string.lifetime_action_milestones),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite,
            onClick = {
                expanded = false
                onAddMilestone()
            },
        ),
        FabMenuAction(
            label = stringResource(R.string.lifetime_action_frequency_events),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEventRepeat,
            onClick = {
                expanded = false
                onAddEvent()
            },
        ),
    )

    Column(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(end = 20.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (expanded || scrimAlpha > 0.01f) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End
            ) {
                actions.forEachIndexed { index, action ->
                    // 展开时从下往上逐个弹出（离 FAB 最近的先出），收起时同步快速收回
                    val staggerIndex = actions.lastIndex - index
                    StaggeredPillAction(
                        expanded = expanded,
                        staggerDelayMs = staggerIndex * 45L,
                        label = action.label,
                        icon = action.icon,
                        onClick = action.onClick,
                    )
                }
            }
        }

        FloatingActionButton(
            modifier = Modifier
                .size(58.dp)
                .graphicsLayer {
                    scaleX = fabScale
                    scaleY = fabScale
                },
            onClick = { expanded = !expanded },
            shape = CircleShape,
            containerColor = fabContainerColor,
            contentColor = fabContentColor,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                contentDescription = stringResource(if (expanded) R.string.lifetime_cancel else R.string.lifetime_add),
                tint = fabContentColor,
                modifier = Modifier.graphicsLayer { rotationZ = fabRotation },
            )
        }
    }
}

@Composable
private fun StaggeredPillAction(
    expanded: Boolean,
    staggerDelayMs: Long,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(expanded) {
        if (expanded) {
            delay(staggerDelayMs)
            visible = true
        } else {
            visible = false
        }
    }

    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (visible) {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        } else {
            tween(durationMillis = 150, easing = FastOutSlowInEasing)
        },
        label = "fab_pill_progress"
    )
    val offsetY by animateDpAsState(
        targetValue = if (visible) 0.dp else 20.dp,
        animationSpec = if (visible) {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        } else {
            tween(durationMillis = 150, easing = FastOutSlowInEasing)
        },
        label = "fab_pill_offset"
    )

    if (progress > 0.01f) {
        val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        val iconBadgeBg = MaterialTheme.colorScheme.surfaceContainerHigh
        val iconTint = MaterialTheme.colorScheme.onSurface
        GlassSurface(
            onClick = onClick,
            enabled = visible,
            modifier = Modifier.graphicsLayer {
                alpha = progress.coerceIn(0f, 1f)
                val s = 0.82f + 0.18f * progress
                scaleX = s
                scaleY = s
                translationY = offsetY.toPx()
            },
            shape = OneBoxDesignSystem.pillShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = contentColor,
            style = GlassStyle.Dense,
        ) {
            Row(
                modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(iconBadgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = contentColor,
                )
            }
        }
    }
}

@Composable
private fun MilestonesSection(
    milestones: List<MilestoneStatus>,
    cardWidth: Dp,
    onAddMilestone: () -> Unit,
    onMilestoneClick: (MilestoneStatus) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)) {
        OneBoxSectionHeader(
            title = stringResource(R.string.lifetime_milestone_section),
            modifier = Modifier.fillMaxWidth()
        )

        if (milestones.isEmpty()) {
            EmptyMilestoneCard(onAddMilestone)
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
                contentPadding = PaddingValues(0.dp)
            ) {
                itemsIndexed(milestones, key = { _, it -> it.milestone.id }) { index, status ->
                    PersonalMilestoneCard(
                        status = status,
                        onClick = { onMilestoneClick(status) },
                        themeIndex = index,
                        modifier = Modifier.width(cardWidth)
                    )
                }
            }
        }
    }
}

@Composable
private fun CountdownSection(
    countdowns: List<CountdownStatus>,
    cardWidth: Dp,
    onAddCountdown: () -> Unit,
    onCountdownClick: (CountdownStatus) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)) {
        OneBoxSectionHeader(
            title = stringResource(R.string.lifetime_countdown_section),
            modifier = Modifier.fillMaxWidth()
        )

        if (countdowns.isEmpty()) {
            EmptyCountdownCard(onAddCountdown)
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
                contentPadding = PaddingValues(0.dp)
            ) {
                itemsIndexed(countdowns, key = { _, it -> it.event.id }) { index, status ->
                    CountdownEventCard(
                        status = status,
                        onClick = { onCountdownClick(status) },
                        themeIndex = index,
                        modifier = Modifier.width(cardWidth)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyMilestoneCard(onClick: () -> Unit) {
    OneBoxSectionCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = OneBoxDesignSystem.compactSpacing),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.NoteAdd,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.lifetime_empty_milestones_title),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.lifetime_empty_milestones_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyCountdownCard(onClick: () -> Unit) {
    OneBoxSectionCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = OneBoxDesignSystem.compactSpacing)
        ) {
            Text(
                text = stringResource(R.string.lifetime_empty_countdown_title),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(OneBoxDesignSystem.microSpacing))
            Text(
                text = stringResource(R.string.lifetime_empty_countdown_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FrequencyEventsSection(
    eventStats: List<FrequencyEventStats>,
    onAddEvent: () -> Unit,
    onManage: () -> Unit,
    onEditEvent: (FrequencyEvent) -> Unit,
    cardWidth: Dp,
) {
    Column(verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                OneBoxSectionHeader(
                    title = stringResource(R.string.lifetime_frequency_section),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            TextButton(onClick = onManage) {
                Text(
                    text = stringResource(CoreR.string.manage),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        if (eventStats.isEmpty()) {
            EmptyEventsCard(onAddEvent)
        } else {
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(OneBoxDesignSystem.itemSpacing)
                    rowGap(OneBoxDesignSystem.itemSpacing)
                    justifyContent(FlexJustifyContent.Start)
                    alignContent(FlexAlignContent.Start)
                },
            ) {
                eventStats.forEachIndexed { themeIndex, stats ->
                    FrequencyEventCard(
                        iconKey = stats.event.iconKey,
                        eventName = localizedPresetEventName(stats.event.name, stats.event.isPreset),
                        completedCount = formatCount(stats.completedCount),
                        remainingCount = formatCount(stats.remainingCount),
                        unit = localizedEventUnit(stats.event.unit),
                        frequencyLabel = buildFrequencyLabel(stats.event),
                        themeIndex = themeIndex,
                        modifier = Modifier.width(cardWidth),
                        onLongClick = { onEditEvent(stats.event) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyEventsCard(onClick: () -> Unit) {
    OneBoxSectionCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = OneBoxDesignSystem.compactSpacing)
        ) {
            Text(
                text = stringResource(R.string.lifetime_empty_events_title),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(OneBoxDesignSystem.microSpacing))
            Text(
                text = stringResource(R.string.lifetime_empty_events_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun formatCount(count: Long): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val isChinese = locale.language == Locale.CHINESE.language
    return when {
        isChinese && count >= 100000000 -> "${String.format(locale, "%.1f", count / 100000000.0)}亿"
        isChinese && count >= 10000 -> "${String.format(locale, "%.1f", count / 10000.0)}万"
        count >= 1000 -> String.format(locale, "%,d", count)
        else -> count.toString()
    }
}

@Composable
private fun buildFrequencyLabel(event: FrequencyEvent): String {
    val period = when (event.frequencyType) {
        FrequencyType.ONE_TIME -> stringResource(R.string.lifetime_frequency_one_time)
        FrequencyType.DAILY -> stringResource(R.string.lifetime_frequency_daily)
        FrequencyType.WEEKLY -> stringResource(R.string.lifetime_frequency_weekly)
        FrequencyType.MONTHLY -> stringResource(R.string.lifetime_frequency_monthly)
        FrequencyType.YEARLY -> stringResource(R.string.lifetime_frequency_yearly)
    }
    return stringResource(
        R.string.lifetime_frequency_value_label,
        period,
        event.timesPerPeriod,
        localizedEventUnit(event.unit)
    )
}
