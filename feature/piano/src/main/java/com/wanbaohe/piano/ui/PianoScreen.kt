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

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTimer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.piano.component.PianoComponent
import com.wanbaohe.piano.component.PianoUiState
import com.wanbaohe.piano.model.PianoLayoutMode
import java.util.Locale

@Composable
fun PianoScreen(component: PianoComponent) {
    val state by component.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(component) {
        component.resume()
        onPauseOrDispose { component.pause() }
    }

    PianoControlsSheet(
        visible = state.showSettingsSheet,
        state = state,
        component = component,
        onDismiss = { component.setShowSettingsSheet(false) },
    )

    BaseScreen(
        title = stringResource(R.string.piano_title),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        actions = {
            GlassIconButton(
                onClick = { component.setShowSettingsSheet(true) },
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineTune,
                    contentDescription = stringResource(R.string.piano_controls_title),
                )
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            // Subtle, breathing harmonic resonance backdrop reacting to active notes & theme colors
            PianoAtmosphereCanvas(
                audioEngine = component.audioEngine,
                modifier = Modifier.fillMaxSize(),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 1. Minimal Instrument Console: Chord/Frequency Readout + Live PCM Waveform
                PianoReadoutStage(
                    state = state,
                    component = component,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 2. Slender Control Strip (no bulky nested cards)
                PianoQuickStrip(
                    state = state,
                    component = component,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 3. Generous Sculpted Multi-Touch Keybed
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val isWide = maxWidth >= 600.dp
                    val singleOctaves = if (isWide) 2 else 1

                    if (state.layoutMode == PianoLayoutMode.DUAL && !isWide) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // Upper manual: melody octave
                            ManualFrame(
                                label = "C${state.baseOctave}",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                PianoKeybed(
                                    startOctave = state.baseOctave,
                                    octaveCount = 1,
                                    labelMode = state.labelMode,
                                    activeMidis = state.activeMidis,
                                    guidedMidis = state.guidedMidis,
                                    onNoteOn = component::noteOn,
                                    onNoteOff = component::noteOff,
                                )
                            }
                            // Lower manual: bass/chord octave
                            val lowerOctave = (state.baseOctave - 1).coerceAtLeast(2)
                            ManualFrame(
                                label = "C$lowerOctave",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                PianoKeybed(
                                    startOctave = lowerOctave,
                                    octaveCount = 1,
                                    labelMode = state.labelMode,
                                    activeMidis = state.activeMidis,
                                    guidedMidis = state.guidedMidis,
                                    onNoteOn = component::noteOn,
                                    onNoteOff = component::noteOff,
                                )
                            }
                        }
                    } else {
                        ManualFrame(
                            label = "C${state.baseOctave}",
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            PianoKeybed(
                                startOctave = state.baseOctave,
                                octaveCount = if (state.layoutMode == PianoLayoutMode.DUAL) 2 else singleOctaves,
                                labelMode = state.labelMode,
                                activeMidis = state.activeMidis,
                                guidedMidis = state.guidedMidis,
                                onNoteOn = component::noteOn,
                                onNoteOff = component::noteOff,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PianoReadoutStage(
    state: PianoUiState,
    component: PianoComponent,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        style = GlassStyle.Thin,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1.05f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = state.chordReadout ?: stringResource(state.timbre.labelRes),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.5).sp,
                    ),
                    color = if (state.chordReadout != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
                val freqText = state.lastFrequencyHz?.let {
                    String.format(Locale.ROOT, "%.1f Hz", it)
                } ?: stringResource(R.string.piano_idle_subtitle)
                Text(
                    text = freqText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                )
            }

            // Live oscilloscope synced with real PCM synthesizer output
            PianoWaveformScope(
                audioEngine = component.audioEngine,
                modifier = Modifier
                    .weight(1.1f)
                    .height(44.dp),
            )
        }
    }
}

@Composable
private fun PianoQuickStrip(
    state: PianoUiState,
    component: PianoComponent,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Octave stepper pill
        GlassSurface(
            shape = CircleShape,
            style = GlassStyle.Regular,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                GlassIconButton(
                    onClick = { component.shiftOctave(-1) },
                    enabled = state.baseOctave > 2,
                    showBackground = false,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineChevronLeft,
                        contentDescription = stringResource(R.string.piano_octave_down),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = "C${state.baseOctave}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                GlassIconButton(
                    onClick = { component.shiftOctave(1) },
                    enabled = state.baseOctave < 5,
                    showBackground = false,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineChevronRight,
                        contentDescription = stringResource(R.string.piano_octave_up),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Right cluster: Sustain, Metronome, Record, Play
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val sustainBg by animateColorAsState(
                targetValue = if (state.sustainEnabled) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "sustainBg",
            )
            GlassSurface(
                shape = CircleShape,
                style = if (state.sustainEnabled) GlassStyle.Medium else GlassStyle.Regular,
                color = sustainBg,
                onClick = component::toggleSustain,
            ) {
                Text(
                    text = stringResource(R.string.piano_sustain_short),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (state.sustainEnabled) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }

            // Metronome pulse toggle
            val metroBg by animateColorAsState(
                targetValue = if (state.isMetronomeOn) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                label = "metroBg",
            )
            GlassSurface(
                shape = CircleShape,
                style = if (state.isMetronomeOn) GlassStyle.Medium else GlassStyle.Regular,
                color = metroBg,
                onClick = component::toggleMetronome,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineTimer,
                        contentDescription = stringResource(R.string.piano_metronome),
                        tint = if (state.isMetronomeOn) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp),
                    )
                    if (state.isMetronomeOn) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.metronomeBeat == 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f)
                                    }
                                ),
                        )
                    }
                }
            }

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
            GlassIconButton(
                onClick = component::toggleRecording,
                colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
                    containerColor = recBg,
                    contentColor = if (state.isRecording) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ),
            ) {
                Icon(
                    imageVector = if (state.isRecording) Icons.Outlined.LineStop else Icons.Outlined.LineCircle,
                    contentDescription = stringResource(R.string.piano_record),
                    modifier = Modifier.size(16.dp),
                )
            }

            // Play recorded / stop demo
            if (state.recordedEventCount > 0 || state.isPlayingRecording || state.activeDemoId != null) {
                val isPlayingAny = state.isPlayingRecording || state.activeDemoId != null
                GlassIconButton(
                    onClick = {
                        if (state.activeDemoId != null) {
                            component.stopPlaybackAndDemo()
                        } else {
                            component.togglePlaybackRecording()
                        }
                    },
                    colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
                        containerColor = if (isPlayingAny) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = if (isPlayingAny) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ),
                ) {
                    Icon(
                        imageVector = if (isPlayingAny) Icons.Outlined.LineStop else Icons.Outlined.LinePlay,
                        contentDescription = stringResource(R.string.piano_play),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualFrame(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    GlassSurface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        style = GlassStyle.Thin,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
            // Whisper-quiet engraved octave badge in top-left corner of keybed
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}
