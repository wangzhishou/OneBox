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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinus
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.piano.component.PianoComponent
import com.wanbaohe.piano.component.PianoUiState
import com.wanbaohe.piano.model.KeyLabelMode
import com.wanbaohe.piano.model.PianoLayoutMode
import com.wanbaohe.piano.model.PianoTheory
import com.wanbaohe.piano.model.PianoTimbre
import kotlin.math.roundToInt

@Composable
fun PianoControlsSheet(
    visible: Boolean,
    state: PianoUiState,
    component: PianoComponent,
    onDismiss: () -> Unit,
) {
    EnhancedModalBottomSheet(
        visible = visible,
        title = stringResource(R.string.piano_controls_title),
        onDismiss = { shown ->
            if (!shown) onDismiss()
        },
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // 1. Timbre selection
                SectionBlock(title = stringResource(R.string.piano_section_timbre)) {
                    GlassSegmentedButtonRow(
                        options = PianoTimbre.entries,
                        selectedOption = state.timbre,
                        onOptionSelected = component::setTimbre,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(it.labelRes), maxLines = 1) },
                    )
                }

                // 2. Layout & key labels
                SectionBlock(title = stringResource(R.string.piano_section_keyboard)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassSegmentedButtonRow(
                            options = PianoLayoutMode.entries,
                            selectedOption = state.layoutMode,
                            onOptionSelected = component::setLayoutMode,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(it.labelRes), maxLines = 1) },
                        )
                        GlassSegmentedButtonRow(
                            options = KeyLabelMode.entries,
                            selectedOption = state.labelMode,
                            onOptionSelected = component::setLabelMode,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(it.labelRes), maxLines = 1) },
                        )
                    }
                }

                // 3. Acoustics (Reverb, Sustain, Metronome)
                SectionBlock(title = stringResource(R.string.piano_section_acoustics)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // Reverb slider
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.piano_reverb),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${(state.reverbAmount / 0.75f * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            GlassCustomSlider(
                                value = state.reverbAmount,
                                onValueChange = component::setReverb,
                                valueRange = 0f..0.75f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        // Sustain toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.piano_sustain),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            GlassSwitch(
                                checked = state.sustainEnabled,
                                onCheckedChange = { component.toggleSustain() },
                            )
                        }

                        // Metronome BPM stepper
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.piano_metronome_bpm, state.metronomeBpm),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                GlassIconButton(
                                    onClick = { component.setMetronomeBpm(state.metronomeBpm - 4) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineMinus,
                                        contentDescription = stringResource(R.string.stepper_decrease),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = state.metronomeBpm.toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                )
                                GlassTonalButton(
                                    onClick = { component.setMetronomeBpm(state.metronomeBpm + 4) },
                                    style = GlassStyle.Regular,
                                ) {
                                    Text("+4")
                                }
                            }
                        }
                    }
                }

                // 4. Built-in demo melodies
                SectionBlock(title = stringResource(R.string.piano_section_demos)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PianoTheory.DEMO_SONGS.forEach { song ->
                            val isActive = state.activeDemoId == song.id
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                style = if (isActive) GlassStyle.Medium else GlassStyle.Regular,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                onClick = { component.toggleDemoSong(song) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LineMusicNote,
                                            contentDescription = null,
                                            tint = if (isActive) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = stringResource(song.titleRes),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isActive) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isActive) Icons.Outlined.LineStop else Icons.Outlined.LinePlay,
                                        contentDescription = null,
                                        tint = if (isActive) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Recording clear / undo (only when relevant)
                if (state.recordedEventCount > 0 || state.canUndoClear) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (state.canUndoClear) {
                            GlassTonalButton(
                                onClick = component::undoClearRecording,
                                style = GlassStyle.Regular,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineUndo,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.piano_undo_clear),
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        } else {
                            GlassTonalButton(
                                onClick = component::clearRecording,
                                style = GlassStyle.Regular,
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LineDeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.piano_clear_recording),
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun SectionBlock(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}
