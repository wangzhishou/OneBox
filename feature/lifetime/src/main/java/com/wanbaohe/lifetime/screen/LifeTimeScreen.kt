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

package com.wanbaohe.lifetime.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.lifetime.R
import com.shifenmiao.lifetime.component.LifeTimeComponent
import com.shifenmiao.lifetime.component.LifeTimeUiState
import com.shifenmiao.lifetime.domain.model.FrequencyEvent
import com.shifenmiao.lifetime.domain.model.FrequencyType
import com.shifenmiao.lifetime.ui.EventPickerSheet
import com.shifenmiao.lifetime.util.localizedEventUnit
import com.shifenmiao.lifetime.util.localizedPresetEventName
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEventAvailable
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEventRepeat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.lifetime.audio.SandSound
import com.wanbaohe.lifetime.ui.CountdownEventCard
import com.wanbaohe.lifetime.ui.FrequencyEventCard
import com.wanbaohe.lifetime.ui.LifetimeHero
import com.wanbaohe.lifetime.ui.PersonalMilestoneCard
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun LifeTimeScreen(component: LifeTimeComponent) {
    val state by component.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    var playback by remember { mutableStateOf<Job?>(null) }
    var picker by rememberSaveable { mutableStateOf(false) }
    if (picker) {
        EventPickerSheet(
            visible = true, allEvents = state.allEvents,
            onDismiss = { picker = false },
            onToggleEvent = component::toggleEventEnabled,
            onDeleteEvent = component::deleteFrequencyEvent,
            onEditEvent = {
                picker = false
                component.navigateToEditEvent(it.id)
            },
            onAddNewEvent = {
                picker = false
                component.navigateToAddEvent()
            }
        )
    }
    BaseScreen(
        title = stringResource(R.string.lifetime_title),
        onGoBack = component.onGoBack,
        actions = {
            AddMenu(component)
            GlassIconButton(onClick = component::navigateToSettings) {
                Icon(Icons.Outlined.LineSettings, stringResource(R.string.lifetime_settings))
            }
        }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (state.isLoading) {
                Text(stringResource(R.string.lifetime_loading), Modifier.align(Alignment.Center))
                return@BoxWithConstraints
            }
            val split = maxWidth >= 840.dp && maxHeight >= 480.dp
            val landscape = !split && maxWidth >= 540.dp
            val vessel = when {
                landscape -> 204.dp
                split -> 260.dp
                maxHeight < 640.dp -> 180.dp
                else -> 228.dp
            }
            val hero = @Composable {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (state.isDemoMode) DemoDate(component::navigateToSettings)
                    SoundEffectOnInteraction(enabled = !state.soundEnabled) {
                        LifetimeHero(
                            clock = component.clockState, mode = state.timeDisplayMode,
                            targetAge = state.targetAge, expanded = state.isLifeProgressExpanded,
                            motionEnabled = state.motionEnabled,
                            sideBySide = landscape, vesselHeight = vessel,
                            onSwitch = {
                                component.toggleTimeDisplayMode()
                                if (state.soundEnabled) {
                                    playback?.cancel()
                                    playback = scope.launch { SandSound.play() }
                                }
                            },
                            onExpand = component::toggleLifeProgressExpanded,
                        )
                    }
                }
            }
            Row(
                Modifier.widthIn(max = if (split) 1180.dp else 740.dp).fillMaxSize()
                    .padding(horizontal = OneBoxDesignSystem.screenPadding),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                if (split) {
                    Column(
                        Modifier.weight(.43f).fillMaxHeight().verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.Center
                    ) { hero() }
                }
                Entries(state, component, if (split) null else hero, { picker = true }, Modifier.weight(.57f))
            }
        }
    }
}

@Composable
private fun DemoDate(onClick: () -> Unit) {
    Row(
        Modifier.clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(stringResource(CoreR.string.lifetime_demo_date), Modifier.weight(1f, false),
            color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center)
        Icon(Icons.Outlined.LineKeyboardArrowRight, null, Modifier.size(OneBoxDesignSystem.chevronSize),
            tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun AddMenu(component: LifeTimeComponent) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        GlassIconButton(onClick = { expanded = true }) {
            Icon(Icons.Outlined.Add, stringResource(R.string.lifetime_add))
        }
        EnhancedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            @Composable
            fun Action(label: Int, icon: ImageVector, action: () -> Unit) {
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    leadingIcon = { Icon(icon, null) },
                    onClick = {
                        expanded = false
                        action()
                    }
                )
            }
            Action(R.string.lifetime_action_countdown, Icons.Outlined.LineEventAvailable, component::navigateToAddCountdown)
            Action(R.string.lifetime_action_milestones, Icons.Outlined.LineFavorite, component::navigateToAddMilestone)
            Action(R.string.lifetime_action_frequency_events, Icons.Outlined.LineEventRepeat, component::navigateToAddEvent)
        }
    }
}

@Composable
private fun Entries(
    state: LifeTimeUiState,
    component: LifeTimeComponent,
    hero: (@Composable () -> Unit)?,
    onManage: () -> Unit,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier.fillMaxHeight()) {
        val minimum = (144 * LocalDensity.current.fontScale.coerceAtLeast(1f)).dp
        val gap = OneBoxDesignSystem.itemSpacing
        val columns = ((maxWidth + gap) / (minimum + gap)).toInt().coerceIn(1, 3)
        val width = (maxWidth - gap * (columns - 1)) / columns
        val milestones = state.personalMilestones
        val countdowns = state.countdowns
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns), modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
            cacheWindow = LazyLayoutCacheWindow(ahead = 100.dp, behind = 60.dp)
        ) {
            if (hero != null) {
                item(key = "hero", span = { GridItemSpan(maxLineSpan) }, contentType = "hero") { hero() }
            }
            if (milestones.isNotEmpty()) {
                item(key = "milestones", span = { GridItemSpan(maxLineSpan) }, contentType = "events") {
                    EventStrip(R.string.lifetime_milestone_section, milestones, { it.milestone.id }, width) {
                        PersonalMilestoneCard(it, { component.navigateToMilestoneDetail(it.milestone.id) })
                    }
                }
            }
            item(key = "countdowns", span = { GridItemSpan(maxLineSpan) }, contentType = "events") {
                if (countdowns.isEmpty()) {
                    AddEntry(R.string.lifetime_add_countdown, component::navigateToAddCountdown)
                } else {
                    EventStrip(R.string.lifetime_countdown_section, countdowns, { it.event.id }, width) {
                        CountdownEventCard(it, { component.navigateToCountdownDetail(it.event.id) })
                    }
                }
            }
            if (milestones.isEmpty()) {
                item(key = "add_milestone", span = { GridItemSpan(maxLineSpan) }, contentType = "add") {
                    AddEntry(R.string.lifetime_add_milestone, component::navigateToAddMilestone)
                }
            }
            item(key = "frequency", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                OneBoxSectionHeader(stringResource(R.string.lifetime_frequency_section),
                    modifier = Modifier.fillMaxWidth(), trailing = {
                        GlassTextButton(onClick = onManage) { Text(stringResource(CoreR.string.manage)) }
                    })
            }
            if (state.frequencyEventStats.isEmpty()) {
                item(key = "add_event", span = { GridItemSpan(maxLineSpan) }, contentType = "add") {
                    AddEntry(R.string.lifetime_add_event, component::navigateToAddEvent)
                }
            }
            items(state.frequencyEventStats, key = { it.event.id }, contentType = { "frequency" }) { stats ->
                FrequencyEventCard(
                    iconKey = stats.event.iconKey,
                    eventName = localizedPresetEventName(stats.event.name, stats.event.isPreset),
                    completedCount = formatCount(stats.completedCount),
                    remainingCount = formatCount(stats.remainingCount),
                    unit = localizedEventUnit(stats.event.unit),
                    frequencyLabel = buildFrequencyLabel(stats.event),
                    onLongClick = { component.navigateToEditEvent(stats.event.id) }
                )
            }
        }
    }
}

@Composable
private fun <T> EventStrip(
    title: Int, entries: List<T>, id: (T) -> Long, width: Dp, card: @Composable (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OneBoxSectionHeader(stringResource(title), Modifier.padding(top = 8.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
            cacheWindow = LazyLayoutCacheWindow(ahead = 120.dp, behind = 60.dp)
        ) {
            items(entries, key = id, contentType = { title }) { entry ->
                Box(Modifier.width(width)) { card(entry) }
            }
        }
    }
}

@Composable
private fun AddEntry(label: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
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
