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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignContent
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.lifetime.R
import com.shifenmiao.lifetime.component.LifeTimeClockState
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.lifetime.rendering.LifetimeHourglass
import kotlinx.coroutines.flow.StateFlow

enum class TimeDisplayMode { PAST, REMAINING }

@Composable
internal fun LifetimeHero(
    clock: StateFlow<LifeTimeClockState>,
    mode: TimeDisplayMode,
    targetAge: Int,
    expanded: Boolean,
    motionEnabled: Boolean,
    sideBySide: Boolean,
    vesselHeight: Dp,
    onSwitch: () -> Unit,
    onExpand: () -> Unit,
) {
    val time = clock.collectAsState()
    // Only the readout sees second ticks. Quantize the silhouette to subpixel changes.
    val progress by remember(time) {
        derivedStateOf { (time.value.remainingLifeData.progress * 10000).toInt() / 10000f }
    }
    val yearsLeft by remember(time) { derivedStateOf { time.value.remainingLifeData.years } }
    val remaining = mode == TimeDisplayMode.REMAINING
    val switchLabel = stringResource(if (remaining) CoreR.string.lifetime_elapsed else CoreR.string.lifetime_to_goal)
    val vessel = @Composable { modifier: Modifier ->
        LifetimeHourglass(
            progress, modifier.height(vesselHeight).clickable(
                role = Role.Button, onClickLabel = switchLabel, onClick = onSwitch
            ), remaining, motionEnabled
        )
    }
    val readout = @Composable { modifier: Modifier ->
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            GlassSegmentedButtonRow(
                options = TimeDisplayMode.entries,
                selectedOption = mode,
                onOptionSelected = { if (it != mode) onSwitch() },
                label = {
                    Text(
                        stringResource(if (it == TimeDisplayMode.PAST) CoreR.string.lifetime_elapsed else CoreR.string.lifetime_to_goal),
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge
                    )
                },
                modifier = Modifier.widthIn(max = (220 * LocalDensity.current.fontScale).dp).fillMaxWidth(),
                rowStyle = GlassStyle.Thin,
                selectedStyle = GlassStyle.Medium,
                rowShape = OneBoxDesignSystem.pillShape,
                buttonShape = OneBoxDesignSystem.pillShape,
                rowBorderWidth = 0.dp,
                buttonBorderWidth = 0.dp,
            )
            AnimatedContent(
                targetState = mode,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                label = "time_mode"
            ) { view -> TimeReadout(time.value, view == TimeDisplayMode.REMAINING) }
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        if (sideBySide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                vessel(Modifier.weight(.38f))
                readout(Modifier.weight(.62f))
            }
        } else {
            vessel(Modifier.widthIn(max = 240.dp).fillMaxWidth())
            readout(Modifier.fillMaxWidth().padding(top = 8.dp))
        }
        JourneyScale(progress, targetAge, yearsLeft, expanded, onExpand)
    }
}

@Composable
private fun TimeReadout(time: LifeTimeClockState, remaining: Boolean) {
    val past = time.pastTimeData
    val left = time.remainingLifeData
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        val compact = maxWidth < 330.dp || LocalDensity.current.fontScale > 1.25f
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Measures(16.dp) {
                Measure(if (remaining) left.years else past.years, R.string.lifetime_unit_years, if (compact) 46.sp else 58.sp)
                Measure(if (remaining) left.days else past.days, R.string.lifetime_unit_days, if (compact) 36.sp else 44.sp)
            }
            Measures(12.dp) {
                Measure(if (remaining) left.hours else past.hours, R.string.lifetime_unit_hours, 22.sp, true)
                Measure(if (remaining) left.minutes else past.minutes, R.string.lifetime_unit_minutes, 22.sp, true)
                Measure(if (remaining) left.seconds else past.seconds, R.string.lifetime_unit_seconds, 22.sp, true)
            }
        }
    }
}

@Composable
private fun Measures(gap: Dp, content: @Composable () -> Unit) {
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            alignItems(FlexAlignItems.Baseline)
            columnGap(gap)
            justifyContent(FlexJustifyContent.Center)
        }
    ) { content() }
}

@Composable
private fun Measure(value: Long, unit: Int, size: TextUnit, clock: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (clock) value.toString().padStart(2, '0') else value.toString(),
            modifier = Modifier.alignByBaseline(),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = size, lineHeight = size * 1.2f, fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum", letterSpacing = if (clock) 0.sp else (-1).sp,
            ),
            color = if (clock) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
        )
        Text(
            stringResource(unit),
            modifier = Modifier.alignByBaseline(),
            style = if (clock) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun JourneyScale(progress: Float, targetAge: Int, left: Long, expanded: Boolean, onExpand: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).animateContentSize()) {
        FlexBox(
            modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onExpand).heightIn(min = 48.dp),
            config = {
                wrap(FlexWrap.Wrap)
                alignContent(FlexAlignContent.Center)
                alignItems(FlexAlignItems.Center)
                justifyContent(FlexJustifyContent.SpaceBetween)
                columnGap(8.dp)
                rowGap(4.dp)
            }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.lifetime_life_journey), Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.titleSmall, color = scheme.onPrimaryContainer)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(CoreR.string.lifetime_goal_age, targetAge), Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                Icon(if (expanded) Icons.Outlined.LineExpandLess else Icons.Outlined.LineExpandMore,
                    null, Modifier.size(OneBoxDesignSystem.chevronSize), tint = scheme.onSurfaceVariant)
            }
        }
        if (expanded) {
            Canvas(Modifier.fillMaxWidth().height(22.dp).progressSemantics(progress)) {
                val count = if (size.width > 360.dp.toPx()) 60 else 40
                fun x(f: Float) = 2.dp.toPx() + (size.width - 4.dp.toPx()) *
                    (if (layoutDirection == LayoutDirection.Rtl) 1 - f else f)
                for (i in 0..count) {
                    val step = i.toFloat() / count
                    val pos = x(step)
                    val h = if (i % 5 == 0) 6.dp.toPx() else 3.dp.toPx()
                    drawLine(if (step <= progress) scheme.primary else scheme.outlineVariant,
                        Offset(pos, center.y - h), Offset(pos, center.y + h), 1.6.dp.toPx(), StrokeCap.Round)
                }
                drawLine(scheme.primary, Offset(x(progress), 2.dp.toPx()), Offset(x(progress), size.height - 2.dp.toPx()),
                    3.dp.toPx(), StrokeCap.Round)
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.lifetime_birth_date), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Text(
                    when {
                        progress >= 1f -> stringResource(R.string.agent_tool_lifetime_reached)
                        left == 0L -> stringResource(CoreR.string.lifetime_to_goal) + " < 1 " + stringResource(R.string.lifetime_unit_years)
                        else -> stringResource(CoreR.string.lifetime_goal_remaining, left)
                    },
                    Modifier.weight(2f), textAlign = TextAlign.End,
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant
                )
            }
        }
    }
}
