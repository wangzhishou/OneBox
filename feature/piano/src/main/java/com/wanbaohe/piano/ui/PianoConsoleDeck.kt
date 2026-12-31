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
 */

package com.wanbaohe.piano.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineElectricPiano
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGrandPiano
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMetronome
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicBox
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSustainPedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSynthWave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewCompact
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewList
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWaves
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.fadingEdges
import com.wanbaohe.piano.component.PianoComponent
import com.wanbaohe.piano.component.PianoUiState
import com.wanbaohe.piano.model.PianoLayoutMode
import com.wanbaohe.piano.model.PianoTheory
import com.wanbaohe.piano.model.PianoTimbre
import kotlin.math.roundToInt

private enum class InlineDrawer {
    NONE,
    REVERB,
    BPM,
}

internal fun PianoTimbre.icon(): ImageVector = when (this) {
    PianoTimbre.GRAND -> Icons.Outlined.LineGrandPiano
    PianoTimbre.ELECTRIC -> Icons.Outlined.LineElectricPiano
    PianoTimbre.MUSIC_BOX -> Icons.Outlined.LineMusicBox
    PianoTimbre.PAD -> Icons.Outlined.LineSynthWave
}

/**
 * Hardware-inspired single-surface Liquid Glass Console Deck.
 *
 * Surfaces every performance-critical control one tap above the keybed with zero modal
 * interruption: timbre morphing, interactive 5-octave mini-rail, inline reverb/BPM scrub,
 * sustain, layout/label toggles, upward-expanding demo menu, and transport cluster.
 */
@Composable
fun PianoConsoleDeck(
    state: PianoUiState,
    component: PianoComponent,
    compact: Boolean,
    showLayoutToggle: Boolean,
    octaveWindowCount: Int,
    modifier: Modifier = Modifier,
) {
    var expandedDrawer by remember { mutableStateOf(InlineDrawer.NONE) }
    var demosExpanded by remember { mutableStateOf(false) }

    val innerPadV = if (compact) 8.dp else 10.dp
    val rowGap = if (compact) 6.dp else 8.dp

    GlassSurface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        style = GlassStyle.Regular,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = innerPadV),
            verticalArrangement = Arrangement.spacedBy(rowGap),
        ) {
            // Track 1: One-tap Timbre Rail (live auditioning + 3D acoustic chamber morph)
            TimbreRail(
                selected = state.timbre,
                onSelect = component::setTimbre,
                modifier = Modifier.fillMaxWidth(),
            )

            // Track 2: Interactive 5-octave Mini Rail + Sustain + Inline Reverb
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniOctaveRail(
                    baseOctave = state.baseOctave,
                    windowOctaves = octaveWindowCount,
                    onSelectOctave = component::setBaseOctave,
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp),
                )

                // Sustain pedal toggle
                DeckTogglePill(
                    selected = state.sustainEnabled,
                    activeColor = MaterialTheme.colorScheme.tertiaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    icon = Icons.Outlined.LineSustainPedal,
                    label = stringResource(R.string.piano_sustain_short),
                    onClick = component::toggleSustain,
                )

                // Inline Reverb warmth trigger
                val reverbPct = (state.reverbAmount / 0.75f * 100f).roundToInt()
                DeckTogglePill(
                    selected = expandedDrawer == InlineDrawer.REVERB,
                    activeColor = MaterialTheme.colorScheme.secondaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    icon = Icons.Outlined.LineWaves,
                    label = "$reverbPct%",
                    onClick = {
                        expandedDrawer = if (expandedDrawer == InlineDrawer.REVERB) {
                            InlineDrawer.NONE
                        } else {
                            InlineDrawer.REVERB
                        }
                    },
                )
            }

            // Expandable inline Reverb or BPM micro-drawer (zero modal blocking)
            AnimatedVisibility(
                visible = expandedDrawer != InlineDrawer.NONE,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                when (expandedDrawer) {
                    InlineDrawer.REVERB -> InlineReverbDrawer(
                        reverbAmount = state.reverbAmount,
                        onReverbChange = component::setReverb,
                    )
                    InlineDrawer.BPM -> InlineBpmDrawer(
                        bpm = state.metronomeBpm,
                        onBpmChange = component::setMetronomeBpm,
                    )
                    InlineDrawer.NONE -> Unit
                }
            }

            // Track 3: Mode Switches (Layout / Labels / Demos) + Transport (Metronome / Record / Play)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left utility cluster (scrollable gracefully on narrow/XL-font devices)
                val leftScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fadingEdges(leftScroll)
                        .horizontalScroll(leftScroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showLayoutToggle) {
                        DeckTogglePill(
                            selected = state.layoutMode == PianoLayoutMode.DUAL,
                            activeColor = MaterialTheme.colorScheme.secondaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            icon = if (state.layoutMode == PianoLayoutMode.DUAL) {
                                Icons.Outlined.LineViewList
                            } else {
                                Icons.Outlined.LineViewCompact
                            },
                            label = stringResource(state.layoutMode.labelRes),
                            onClick = component::toggleLayoutMode,
                        )
                    }

                    // Key label quick cycle (C4 -> Do -> 1-7 -> Clean)
                    DeckTextPill(
                        selected = state.labelMode.key != "off",
                        text = state.labelMode.shortTag(),
                        onClick = component::cycleLabelMode,
                    )

                    // Demos quick picker (expands upward so it never obscures the keybed)
                    Box {
                        val isDemoActive = state.activeDemoId != null
                        DeckTogglePill(
                            selected = isDemoActive,
                            activeColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            icon = if (isDemoActive) Icons.Outlined.LineStop else Icons.Outlined.LineMusicNote,
                            label = stringResource(R.string.piano_demos_short),
                            onClick = {
                                if (isDemoActive) {
                                    component.stopPlaybackAndDemo()
                                } else {
                                    demosExpanded = true
                                }
                            },
                        )
                        EnhancedDropdownMenu(
                            expanded = demosExpanded,
                            onDismissRequest = { demosExpanded = false },
                            expandUp = true,
                        ) {
                            PianoTheory.DEMO_SONGS.forEach { song ->
                                val active = state.activeDemoId == song.id
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(song.titleRes),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (active) Icons.Outlined.LineStop else Icons.Outlined.LinePlay,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        demosExpanded = false
                                        component.toggleDemoSong(song)
                                    },
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Right transport cluster: Metronome + BPM + Record + Play/Clear
                TransportCluster(
                    state = state,
                    bpmOpen = expandedDrawer == InlineDrawer.BPM,
                    onToggleMetronome = component::toggleMetronome,
                    onToggleBpmDrawer = {
                        expandedDrawer = if (expandedDrawer == InlineDrawer.BPM) {
                            InlineDrawer.NONE
                        } else {
                            InlineDrawer.BPM
                        }
                    },
                    onToggleRecord = component::toggleRecording,
                    onTogglePlayOrStop = {
                        if (state.activeDemoId != null) {
                            component.stopPlaybackAndDemo()
                        } else {
                            component.togglePlaybackRecording()
                        }
                    },
                    onClearOrUndo = {
                        if (state.canUndoClear) {
                            component.undoClearRecording()
                        } else {
                            component.clearRecording()
                        }
                    },
                )
            }
        }
    }
}

/**
 * Single-row 48dp compact performance bar for landscape phones (`h < 500dp`),
 * preserving maximum vertical real estate for the 2-octave keybed + 3D stage.
 */
@Composable
fun LandscapePerformanceBar(
    state: PianoUiState,
    component: PianoComponent,
    onGoBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var demosExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(onClick = onGoBack) {
            Icon(
                imageVector = Icons.Outlined.LineChevronLeft,
                contentDescription = stringResource(R.string.back_button),
            )
        }

        // Scrollable compact timbre chips
        val timbreScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .weight(1.1f)
                .fadingEdges(timbreScroll)
                .horizontalScroll(timbreScroll),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PianoTimbre.entries.forEach { timbre ->
                DeckTogglePill(
                    selected = state.timbre == timbre,
                    activeColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    icon = timbre.icon(),
                    label = stringResource(timbre.labelRes),
                    onClick = { component.setTimbre(timbre) },
                )
            }
        }

        // Compact octave rail
        MiniOctaveRail(
            baseOctave = state.baseOctave,
            windowOctaves = 2,
            onSelectOctave = component::setBaseOctave,
            modifier = Modifier
                .width(120.dp)
                .height(34.dp),
        )

        // Sustain + Labels + Demos + Metronome + Record + Settings
        DeckTogglePill(
            selected = state.sustainEnabled,
            activeColor = MaterialTheme.colorScheme.tertiaryContainer,
            activeContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            icon = Icons.Outlined.LineSustainPedal,
            label = stringResource(R.string.piano_sustain_short),
            onClick = component::toggleSustain,
        )

        DeckTextPill(
            selected = state.labelMode.key != "off",
            text = state.labelMode.shortTag(),
            onClick = component::cycleLabelMode,
        )

        Box {
            val isDemoActive = state.activeDemoId != null
            GlassIconButton(
                onClick = {
                    if (isDemoActive) component.stopPlaybackAndDemo() else demosExpanded = true
                },
            ) {
                Icon(
                    imageVector = if (isDemoActive) Icons.Outlined.LineStop else Icons.Outlined.LineMusicNote,
                    contentDescription = stringResource(R.string.piano_demos_short),
                    tint = if (isDemoActive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
            EnhancedDropdownMenu(
                expanded = demosExpanded,
                onDismissRequest = { demosExpanded = false },
            ) {
                PianoTheory.DEMO_SONGS.forEach { song ->
                    DropdownMenuItem(
                        text = { Text(stringResource(song.titleRes)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.LinePlay,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            demosExpanded = false
                            component.toggleDemoSong(song)
                        },
                    )
                }
            }
        }

        GlassIconButton(onClick = component::toggleMetronome) {
            Icon(
                imageVector = Icons.Outlined.LineMetronome,
                contentDescription = stringResource(R.string.piano_metronome),
                tint = if (state.isMetronomeOn) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp),
            )
        }

        GlassIconButton(onClick = component::toggleRecording) {
            Icon(
                imageVector = if (state.isRecording) Icons.Outlined.LineStop else Icons.Outlined.LineCircle,
                contentDescription = stringResource(R.string.piano_record),
                tint = if (state.isRecording) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp),
            )
        }

        GlassIconButton(onClick = { component.setShowSettingsSheet(true) }) {
            Icon(
                imageVector = Icons.Outlined.LineTune,
                contentDescription = stringResource(R.string.piano_controls_title),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun TimbreRail(
    selected: PianoTimbre,
    onSelect: (PianoTimbre) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = modifier
            .fadingEdges(scrollState)
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PianoTimbre.entries.forEach { timbre ->
            DeckTogglePill(
                selected = timbre == selected,
                activeColor = MaterialTheme.colorScheme.primaryContainer,
                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                icon = timbre.icon(),
                label = stringResource(timbre.labelRes),
                onClick = { onSelect(timbre) },
            )
        }
    }
}

/**
 * Interactive 5-octave precision overview rail (C2..B6; selectable baseOctave C2..C5).
 *
 * Displays a miniature piano silhouette with a highlighted sliding viewport window;
 * tap or drag horizontally to roam across octaves without lifting focus from the keybed.
 */
@Composable
private fun MiniOctaveRail(
    baseOctave: Int,
    windowOctaves: Int,
    onSelectOctave: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isLight = scheme.surface.luminance() > 0.5f
    val totalOctaves = 5 // C2, C3, C4, C5, C6
    val clampedWindow = windowOctaves.coerceIn(1, 2)
    val maxStartIdx = (totalOctaves - clampedWindow).coerceAtLeast(1)

    fun octaveFromFraction(frac: Float): Int {
        val raw = (frac * totalOctaves - clampedWindow * 0.5f).roundToInt()
        val idx = raw.coerceIn(0, maxStartIdx)
        return (2 + idx).coerceIn(2, 5)
    }

    GlassSurface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        style = GlassStyle.Thin,
        color = scheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .pointerInput(clampedWindow) {
                        detectTapGestures { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            onSelectOctave(octaveFromFraction(offset.x / w))
                        }
                    }
                    .pointerInput(clampedWindow) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            onSelectOctave(octaveFromFraction((change.position.x / w).coerceIn(0f, 1f)))
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val padX = 4.dp.toPx()
                    val padY = 4.dp.toPx()
                    val innerW = (w - padX * 2f).coerceAtLeast(1f)
                    val innerH = (h - padY * 2f).coerceAtLeast(1f)
                    val octW = innerW / totalOctaves

                    val keyInk = scheme.onSurfaceVariant.copy(alpha = if (isLight) 0.24f else 0.30f)
                    val octDiv = scheme.outlineVariant.copy(alpha = 0.35f)
                    val blackOffsets = floatArrayOf(0.14f, 0.29f, 0.57f, 0.71f, 0.86f)
                    for (oct in 0 until totalOctaves) {
                        val ox = padX + oct * octW
                        if (oct > 0) {
                            drawLine(
                                color = octDiv,
                                start = Offset(ox, padY),
                                end = Offset(ox, padY + innerH),
                                strokeWidth = 1f,
                            )
                        }
                        val tickW = (octW * 0.085f).coerceAtLeast(1.5f)
                        val tickH = innerH * 0.54f
                        for (bf in blackOffsets) {
                            drawRoundRect(
                                color = keyInk,
                                topLeft = Offset(ox + octW * bf - tickW * 0.5f, padY),
                                size = Size(tickW, tickH),
                                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                            )
                        }
                    }

                    val startIdx = (baseOctave - 2).coerceIn(0, maxStartIdx)
                    val winLeft = padX + startIdx * octW
                    val winW = octW * clampedWindow
                    val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    drawRoundRect(
                        color = scheme.primaryContainer.copy(alpha = if (isLight) 0.72f else 0.65f),
                        topLeft = Offset(winLeft, padY - 1.dp.toPx()),
                        size = Size(winW, innerH + 2.dp.toPx()),
                        cornerRadius = corner,
                    )
                    drawRoundRect(
                        color = scheme.onPrimaryContainer.copy(alpha = 0.78f),
                        topLeft = Offset(winLeft, padY - 1.dp.toPx()),
                        size = Size(winW, innerH + 2.dp.toPx()),
                        cornerRadius = corner,
                        style = Stroke(width = 1.4.dp.toPx()),
                    )
                }
            }

            Text(
                text = "C$baseOctave",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = scheme.onSurface,
            )
        }
    }
}

@Composable
private fun InlineReverbDrawer(
    reverbAmount: Float,
    onReverbChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.piano_reverb_short),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GlassCustomSlider(
            value = reverbAmount,
            onValueChange = onReverbChange,
            valueRange = 0f..0.75f,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${(reverbAmount / 0.75f * 100f).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.widthIn(min = 34.dp),
        )
    }
}

@Composable
private fun InlineBpmDrawer(
    bpm: Int,
    onBpmChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(
            onClick = { onBpmChange(bpm - 4) },
            enabled = bpm > 40,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineChevronLeft,
                contentDescription = stringResource(R.string.stepper_decrease),
                modifier = Modifier.size(18.dp),
            )
        }
        GlassCustomSlider(
            value = bpm.toFloat(),
            onValueChange = { onBpmChange(it.roundToInt()) },
            valueRange = 40f..200f,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "$bpm",
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.widthIn(min = 30.dp),
        )
        GlassIconButton(
            onClick = { onBpmChange(bpm + 4) },
            enabled = bpm < 200,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineChevronRight,
                contentDescription = stringResource(R.string.stepper_increase),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun TransportCluster(
    state: PianoUiState,
    bpmOpen: Boolean,
    onToggleMetronome: () -> Unit,
    onToggleBpmDrawer: () -> Unit,
    onToggleRecord: () -> Unit,
    onTogglePlayOrStop: () -> Unit,
    onClearOrUndo: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Metronome icon + interactive BPM tag
        val metroBg by animateColorAsState(
            targetValue = if (state.isMetronomeOn || bpmOpen) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "metroBg",
        )
        val metroFg = if (state.isMetronomeOn || bpmOpen) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        GlassSurface(
            shape = CircleShape,
            style = if (state.isMetronomeOn || bpmOpen) GlassStyle.Medium else GlassStyle.Thin,
            color = metroBg,
            onClick = onToggleMetronome,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineMetronome,
                    contentDescription = stringResource(R.string.piano_metronome),
                    tint = metroFg,
                    modifier = Modifier.size(15.dp),
                )
                if (state.isMetronomeOn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
                        for (b in 0..3) {
                            val activeBeat = b == state.metronomeBeat
                            Box(
                                modifier = Modifier
                                    .size(if (activeBeat) 5.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (activeBeat) {
                                            if (b == 0) MaterialTheme.colorScheme.onPrimaryContainer else metroFg
                                        } else {
                                            metroFg.copy(alpha = 0.28f)
                                        },
                                    ),
                            )
                        }
                    }
                }
            }
        }

        // BPM quick tap pill
        DeckTextPill(
            selected = bpmOpen,
            text = "${state.metronomeBpm}",
            onClick = onToggleBpmDrawer,
        )

        // Record toggle
        val recBg by animateColorAsState(
            targetValue = if (state.isRecording) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "recBg",
        )
        GlassSurface(
            shape = CircleShape,
            style = if (state.isRecording) GlassStyle.Medium else GlassStyle.Thin,
            color = recBg,
            onClick = onToggleRecord,
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isRecording) Icons.Outlined.LineStop else Icons.Outlined.LineCircle,
                    contentDescription = stringResource(R.string.piano_record),
                    tint = if (state.isRecording) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        // Playback / Stop button when recording or demo exists
        if (state.recordedEventCount > 0 || state.isPlayingRecording || state.activeDemoId != null) {
            val playing = state.isPlayingRecording || state.activeDemoId != null
            GlassSurface(
                shape = CircleShape,
                style = if (playing) GlassStyle.Medium else GlassStyle.Thin,
                color = if (playing) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                onClick = onTogglePlayOrStop,
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (playing) Icons.Outlined.LineStop else Icons.Outlined.LinePlay,
                        contentDescription = stringResource(R.string.piano_play),
                        tint = if (playing) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        // Quick clear / undo pill when recorded notes exist or can undo
        if (!state.isRecording && (state.recordedEventCount > 0 || state.canUndoClear)) {
            GlassSurface(
                shape = CircleShape,
                style = GlassStyle.Thin,
                color = MaterialTheme.colorScheme.surfaceContainer,
                onClick = onClearOrUndo,
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.canUndoClear) Icons.Outlined.LineUndo else Icons.Outlined.LineDeleteOutline,
                        contentDescription = stringResource(
                            if (state.canUndoClear) R.string.piano_undo_clear else R.string.piano_clear_recording
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DeckTogglePill(
    selected: Boolean,
    activeColor: Color,
    activeContentColor: Color,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) activeColor else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "pillBg",
    )
    val fg = if (selected) activeContentColor else MaterialTheme.colorScheme.onSurfaceVariant
    GlassSurface(
        shape = CircleShape,
        style = if (selected) GlassStyle.Medium else GlassStyle.Thin,
        color = bg,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DeckTextPill(
    selected: Boolean,
    text: String,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "textPillBg",
    )
    val fg = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    GlassSurface(
        shape = CircleShape,
        style = if (selected) GlassStyle.Medium else GlassStyle.Thin,
        color = bg,
        onClick = onClick,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        )
    }
}
