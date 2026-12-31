/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.shifenmiao.marquee.screen.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.model.marquee.MarqueePresentationMode
import com.shifenmiao.model.marquee.MarqueeSettings
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassSwitch

@Composable
internal fun MarqueeFormSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Medium,
        modifier = modifier.padding(top = 4.dp),
    )
}

@Composable
internal fun MarqueeFormSliderItem(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Medium,
            )
        }
        GlassCustomSlider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            modifier = Modifier.fillMaxWidth(),
            trackHeight = 28.dp,
        )
    }
}

@Composable
internal fun MarqueeFormSwitchItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.padding(horizontal = 6.dp))
        GlassSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun ModeSettingsPanel(
    marqueeSettings: MarqueeSettings,
    onTextSpacingChange: (Float) -> Unit,
    onTextVelocityChange: (Float) -> Unit,
    onTypewriterCharsPerSecondChange: (Float) -> Unit,
    onOneCharHoldMillisChange: (Int) -> Unit,
    onPagedAutoAdvanceEnabledChange: (Boolean) -> Unit,
    onPagedIntervalMillisChange: (Int) -> Unit,
    onClockShowSecondsChange: (Boolean) -> Unit,
    onClockShowDateChange: (Boolean) -> Unit,
    onClockUse24HourChange: (Boolean) -> Unit,
    onCountdownSecondsChange: (Int) -> Unit,
    onCountdownShowMillisChange: (Boolean) -> Unit,
    onBouncingSpeedChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
    saveState: () -> Unit = {},
) {
    AnimatedContent(
        targetState = marqueeSettings.presentationMode,
        modifier = modifier,
        transitionSpec = {
            (fadeIn() + slideInVertically { it / 4 }) togetherWith
                (fadeOut() + slideOutVertically { -it / 4 })
        },
        label = "modeSettings",
    ) { mode ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (mode) {
                MarqueePresentationMode.ClassicMarquee -> {
                    ClassicMarqueeSettings(
                        spacing = marqueeSettings.marqueeTextSpacing,
                        velocity = marqueeSettings.marqueeTextVelocity,
                        onSpacingChange = onTextSpacingChange,
                        onVelocityChange = onTextVelocityChange,
                        saveState = saveState,
                    )
                }

                MarqueePresentationMode.Typewriter -> {
                    TypewriterSettings(
                        charsPerSecond = marqueeSettings.typewriterCharsPerSecond,
                        onCharsPerSecondChange = onTypewriterCharsPerSecondChange,
                    )
                }

                MarqueePresentationMode.OneCharPerScreen -> {
                    OneCharPerScreenSettings(
                        holdMillis = marqueeSettings.oneCharHoldMillis,
                        onHoldMillisChange = onOneCharHoldMillisChange,
                    )
                }

                MarqueePresentationMode.Paged -> {
                    PagedSettings(
                        autoAdvance = marqueeSettings.pagedAutoAdvanceEnabled,
                        intervalMillis = marqueeSettings.pagedIntervalMillis,
                        onAutoAdvanceChange = onPagedAutoAdvanceEnabledChange,
                        onIntervalChange = onPagedIntervalMillisChange,
                    )
                }

                MarqueePresentationMode.Clock -> {
                    ClockSettings(
                        showSeconds = marqueeSettings.clockShowSeconds,
                        showDate = marqueeSettings.clockShowDate,
                        use24Hour = marqueeSettings.clockUse24Hour,
                        onShowSecondsChange = onClockShowSecondsChange,
                        onShowDateChange = onClockShowDateChange,
                        onUse24HourChange = onClockUse24HourChange,
                    )
                }

                MarqueePresentationMode.Countdown -> {
                    CountdownSettings(
                        seconds = marqueeSettings.countdownSeconds,
                        showMillis = marqueeSettings.countdownShowMillis,
                        onSecondsChange = onCountdownSecondsChange,
                        onShowMillisChange = onCountdownShowMillisChange,
                    )
                }

                MarqueePresentationMode.Bouncing -> {
                    BouncingSettings(
                        speed = marqueeSettings.bouncingSpeed,
                        onSpeedChange = onBouncingSpeedChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassicMarqueeSettings(
    spacing: Float,
    velocity: Float,
    onSpacingChange: (Float) -> Unit,
    onVelocityChange: (Float) -> Unit,
    saveState: () -> Unit,
) {
    var velocityValue by remember(velocity) { mutableFloatStateOf(velocity) }
    MarqueeFormSliderItem(
        label = stringResource(id = R.string.marquee_velocity),
        valueText = "${(velocityValue / 100f).toInt()}",
        value = velocityValue,
        valueRange = 500f..2000f,
        steps = 10,
        onValueChange = { velocityValue = (it * 10).toInt() / 10f },
        onValueChangeFinished = {
            onVelocityChange(velocityValue)
            saveState()
        },
    )

    var spacingValue by remember(spacing) { mutableFloatStateOf(spacing) }
    MarqueeFormSliderItem(
        label = stringResource(id = R.string.marquee_text_spacing),
        valueText = "${(spacingValue * 10).toInt() / 10f}",
        value = spacingValue,
        valueRange = 0f..80f,
        steps = 15,
        onValueChange = { spacingValue = (it * 10).toInt() / 10f },
        onValueChangeFinished = {
            onSpacingChange(spacingValue)
            saveState()
        },
    )
}

@Composable
private fun TypewriterSettings(
    charsPerSecond: Float,
    onCharsPerSecondChange: (Float) -> Unit,
) {
    var cps by remember(charsPerSecond) { mutableFloatStateOf(charsPerSecond) }
    MarqueeFormSliderItem(
        label = stringResource(id = R.string.marquee_typewriter_speed),
        valueText = String.format(
            java.util.Locale.getDefault(),
            stringResource(id = R.string.marquee_typewriter_speed_format),
            cps,
        ),
        value = cps,
        valueRange = 4f..60f,
        steps = 13,
        onValueChange = { cps = it },
        onValueChangeFinished = { onCharsPerSecondChange(cps) },
    )
}

@Composable
private fun OneCharPerScreenSettings(
    holdMillis: Int,
    onHoldMillisChange: (Int) -> Unit,
) {
    var hold by remember(holdMillis) { mutableFloatStateOf(holdMillis.toFloat()) }
    MarqueeFormSliderItem(
        label = stringResource(id = R.string.marquee_hold_duration),
        valueText = "${hold.toInt()} ms",
        value = hold,
        valueRange = 150f..1500f,
        steps = 9,
        onValueChange = { hold = it },
        onValueChangeFinished = { onHoldMillisChange(hold.toInt()) },
    )
}

@Composable
private fun PagedSettings(
    autoAdvance: Boolean,
    intervalMillis: Int,
    onAutoAdvanceChange: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit,
) {
    MarqueeFormSwitchItem(
        title = stringResource(id = R.string.marquee_auto_page),
        subtitle = stringResource(id = R.string.marquee_auto_page_hint),
        checked = autoAdvance,
        onCheckedChange = onAutoAdvanceChange,
    )

    if (autoAdvance) {
        var interval by remember(intervalMillis) { mutableFloatStateOf(intervalMillis.toFloat()) }
        MarqueeFormSliderItem(
            label = stringResource(id = R.string.marquee_page_interval),
            valueText = "${interval.toInt()} ms",
            value = interval,
            valueRange = 600f..10_000f,
            steps = 9,
            onValueChange = { interval = it },
            onValueChangeFinished = { onIntervalChange(interval.toInt()) },
        )
    }
}

@Composable
private fun ClockSettings(
    showSeconds: Boolean,
    showDate: Boolean,
    use24Hour: Boolean,
    onShowSecondsChange: (Boolean) -> Unit,
    onShowDateChange: (Boolean) -> Unit,
    onUse24HourChange: (Boolean) -> Unit,
) {
    MarqueeFormSwitchItem(
        title = stringResource(id = R.string.marquee_show_seconds),
        checked = showSeconds,
        onCheckedChange = onShowSecondsChange,
    )
    MarqueeFormSwitchItem(
        title = stringResource(id = R.string.marquee_show_date),
        subtitle = stringResource(id = R.string.marquee_show_date_hint),
        checked = showDate,
        onCheckedChange = onShowDateChange,
    )
    MarqueeFormSwitchItem(
        title = stringResource(id = R.string.marquee_24_hour),
        checked = use24Hour,
        onCheckedChange = onUse24HourChange,
    )
}

@Composable
private fun CountdownSettings(
    seconds: Int,
    showMillis: Boolean,
    onSecondsChange: (Int) -> Unit,
    onShowMillisChange: (Boolean) -> Unit,
) {
    val countdownFormatMinSec = stringResource(id = R.string.marquee_countdown_format_min_sec)
    val countdownFormatSec = stringResource(id = R.string.marquee_countdown_format_sec)

    var secondsValue by remember(seconds) { mutableIntStateOf(seconds) }
    MarqueeFormSliderItem(
        label = stringResource(id = R.string.marquee_countdown_duration),
        valueText = formatCountdownTime(secondsValue, countdownFormatMinSec, countdownFormatSec),
        value = secondsValue.toFloat(),
        valueRange = 10f..600f,
        steps = 58,
        onValueChange = { secondsValue = it.toInt() },
        onValueChangeFinished = { onSecondsChange(secondsValue) },
    )

    MarqueeFormSwitchItem(
        title = stringResource(id = R.string.marquee_show_millis),
        subtitle = stringResource(id = R.string.marquee_show_millis_hint),
        checked = showMillis,
        onCheckedChange = onShowMillisChange,
    )
}

private fun formatCountdownTime(
    totalSeconds: Int,
    formatMinSec: String,
    formatSec: String,
): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0) {
        String.format(java.util.Locale.getDefault(), formatMinSec, minutes, seconds)
    } else {
        String.format(java.util.Locale.getDefault(), formatSec, seconds)
    }
}

@Composable
private fun BouncingSettings(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
) {
    var speedValue by remember(speed) { mutableFloatStateOf(speed) }
    MarqueeFormSliderItem(
        label = stringResource(id = R.string.marquee_bouncing_speed),
        valueText = String.format(java.util.Locale.getDefault(), "%.0f", speedValue),
        value = speedValue,
        valueRange = 2f..20f,
        steps = 8,
        onValueChange = { speedValue = it },
        onValueChangeFinished = { onSpeedChange(speedValue) },
    )
}
