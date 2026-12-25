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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.engine.android.surface.GameSurface
import com.wanbaohe.piano.component.PianoComponent
import com.wanbaohe.piano.component.PianoUiState
import com.wanbaohe.piano.model.PianoLayoutMode
import java.util.Locale

@Composable
fun PianoScreen(component: PianoComponent) {
    val state by component.uiState.collectAsStateWithLifecycle()
    val colorScheme = MaterialTheme.colorScheme
    val dimens = AppTheme.dimens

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

    // Sync theme palette to 3D stage whenever dynamic theme / light-dark mode changes
    val controller = component.stageController
    val use3DStage = state.stage3DEnabled && controller != null
    LaunchedEffect(controller, use3DStage, colorScheme) {
        if (use3DStage) {
            controller.dispatchPayload(
                PianoStageProtocol.CMD_SET_THEME,
                PianoStageProtocol.encodeTheme(colorScheme),
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val isCompactLandscape = isWide && maxHeight < 500.dp
        val isTablet = isWide && !isCompactLandscape

        val primaryOctaveCount = if (isWide) 2 else 1
        val visibleSemitones = if (isWide) 25 else 13
        val primaryStartMidi = (state.baseOctave + 1) * 12

        // Compute normalized Y from bottom where the upper 3D acoustic stage meets the console deck
        val stageBottomFraction = when {
            isCompactLandscape -> 0.62f
            isTablet -> if (state.layoutMode == PianoLayoutMode.DUAL) 0.62f else 0.54f
            state.layoutMode == PianoLayoutMode.DUAL -> 0.66f
            else -> 0.56f
        }

        LaunchedEffect(
            controller,
            use3DStage,
            state.timbre,
            state.sustainEnabled,
            state.reverbAmount,
            stageBottomFraction,
            visibleSemitones,
            primaryStartMidi,
        ) {
            component.updateStageMapping(primaryStartMidi, visibleSemitones)
            if (use3DStage) {
                controller.dispatchPayload(
                    PianoStageProtocol.CMD_SET_CONFIG,
                    PianoStageProtocol.encodeConfig(
                        timbre = state.timbre,
                        sustainEnabled = state.sustainEnabled,
                        reverbAmount = state.reverbAmount,
                        stageBottom = stageBottomFraction,
                        visibleSemitones = visibleSemitones,
                    ),
                )
            }
        }

        // On-demand audio telemetry feed to 3D stage (sleeps completely when sound settles)
        val currentActive by rememberUpdatedState(state.activeMidis)
        val scratchFrame = remember { ByteArray(PianoStageProtocol.AUDIO_FRAME_BYTES) }
        LaunchedEffect(controller, use3DStage, state.activeMidis, primaryStartMidi, visibleSemitones) {
            if (!use3DStage) return@LaunchedEffect
            var quietFrames = 0
            while (true) {
                withFrameNanos { }
                controller.dispatchPayload(
                    PianoStageProtocol.CMD_SET_AUDIO_FRAME,
                    PianoStageProtocol.encodeAudioFrame(
                        audioEngine = component.audioEngine,
                        startMidi = primaryStartMidi,
                        visibleSemitones = visibleSemitones,
                        scratch = scratchFrame,
                    ),
                )
                val active = currentActive.isNotEmpty() || component.audioEngine.waveformPeak > 0.004f
                if (active) {
                    quietFrames = 0
                } else {
                    quietFrames++
                    if (quietFrames > 75) break
                }
            }
        }

        val stageBackdrop: @Composable () -> Unit = {
            if (use3DStage) {
                GameSurface(
                    controller = controller,
                    modifier = Modifier.fillMaxSize(),
                    onSnapshot = {},
                    translucent = true,
                    hapticsStrength = 0,
                    handleTouchInView = false,
                )
            } else {
                PianoAtmosphereCanvas(
                    audioEngine = component.audioEngine,
                    activeMidis = state.activeMidis,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (isCompactLandscape) {
            // Compact landscape phone: full-bleed 3D stage + single 48dp performance rail + generous 2-octave keybed
            Box(modifier = Modifier.fillMaxSize()) {
                stageBackdrop()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LandscapePerformanceBar(
                        state = state,
                        component = component,
                        onGoBack = component.onGoBack,
                    )

                    // Slim floating readout over the wide 3D harp chamber
                    Box(
                        modifier = Modifier
                            .weight(0.32f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        PianoStageReadout(
                            state = state,
                            component = component,
                            octaveCount = 2,
                            compact = true,
                        )
                    }

                    // Generous 2-octave continuous keybed anchored to bottom
                    PianoKeybedShell(
                        modifier = Modifier
                            .weight(0.68f)
                            .fillMaxWidth(),
                    ) {
                        PianoKeybed(
                            startOctave = state.baseOctave,
                            octaveCount = 2,
                            labelMode = state.labelMode,
                            activeMidis = state.activeMidis,
                            guidedMidis = state.guidedMidis,
                            sustainEnabled = state.sustainEnabled,
                            onNoteOn = { midi, vel, slide ->
                                component.noteOn(midi, vel, fromPlayback = false, isSlide = slide)
                            },
                            onNoteOff = component::noteOff,
                        )
                    }
                }
            }
        } else {
            // Portrait phone & Tablet: full-bleed transparent BaseScreen + 3-tier ergonomic instrument architecture
            BaseScreen(
                title = stringResource(R.string.piano_title),
                onGoBack = component.onGoBack,
                showNavigationBarsPadding = false,
                isShowDefaultActions = false,
                colors = topAppBarColors().copy(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    titleContentColor = colorScheme.onSurface,
                    navigationIconContentColor = colorScheme.onSurface,
                    actionIconContentColor = colorScheme.onSurface,
                ),
                actions = {
                    GlassIconButton(onClick = { component.setShowSettingsSheet(true) }) {
                        Icon(
                            imageVector = Icons.Outlined.LineTune,
                            contentDescription = stringResource(R.string.piano_controls_title),
                            tint = colorScheme.onSurface,
                        )
                    }
                },
                background = stageBackdrop,
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(horizontal = dimens.pageHorizontal, vertical = 8.dp),
                ) {
                    val availH = maxHeight
                    val isDual = state.layoutMode == PianoLayoutMode.DUAL

                    // Scientifically bounded ergonomic keybed heights (never stretched into tall noodles)
                    val keybedHeight: Dp = when {
                        isTablet && isDual -> (availH * 0.46f).coerceIn(300.dp, 420.dp)
                        isTablet -> (availH * 0.40f).coerceIn(240.dp, 320.dp)
                        isDual -> (availH * 0.47f).coerceIn(310.dp, 388.dp)
                        else -> (availH * 0.34f).coerceIn(216.dp, 268.dp)
                    }

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(if (isDual && !isTablet) 8.dp else 12.dp),
                    ) {
                        // Tier 1: Breathing 3D Acoustic Stage + frameless editorial chord typography
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            PianoStageReadout(
                                state = state,
                                component = component,
                                octaveCount = primaryOctaveCount,
                                compact = isDual && !isTablet,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = if (isDual && !isTablet) 4.dp else 10.dp),
                            )
                        }

                        // Tier 2: One-tap Liquid Glass Console Deck (centered on tablets)
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            PianoConsoleDeck(
                                state = state,
                                component = component,
                                compact = isDual && !isTablet,
                                showLayoutToggle = true,
                                octaveWindowCount = if (isWide) 2 else if (isDual) 2 else 1,
                                modifier = Modifier
                                    .widthIn(max = dimens.contentMaxWidth)
                                    .fillMaxWidth(),
                            )
                        }

                        // Tier 3: Ergonomic Sculpted Keybed anchored cleanly at the bottom
                        if (isDual) {
                            val lowerOctave = (state.baseOctave - 1).coerceAtLeast(2)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(keybedHeight),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PianoKeybedShell(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                ) {
                                    PianoKeybed(
                                        startOctave = state.baseOctave,
                                        octaveCount = primaryOctaveCount,
                                        labelMode = state.labelMode,
                                        activeMidis = state.activeMidis,
                                        guidedMidis = state.guidedMidis,
                                        sustainEnabled = state.sustainEnabled,
                                        onNoteOn = { midi, vel, slide ->
                                            component.noteOn(midi, vel, fromPlayback = false, isSlide = slide)
                                        },
                                        onNoteOff = component::noteOff,
                                    )
                                }
                                PianoKeybedShell(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                ) {
                                    PianoKeybed(
                                        startOctave = lowerOctave,
                                        octaveCount = primaryOctaveCount,
                                        labelMode = state.labelMode,
                                        activeMidis = state.activeMidis,
                                        guidedMidis = state.guidedMidis,
                                        sustainEnabled = state.sustainEnabled,
                                        onNoteOn = { midi, vel, slide ->
                                            component.noteOn(midi, vel, fromPlayback = false, isSlide = slide)
                                        },
                                        onNoteOff = component::noteOff,
                                    )
                                }
                            }
                        } else {
                            PianoKeybedShell(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(keybedHeight),
                            ) {
                                PianoKeybed(
                                    startOctave = state.baseOctave,
                                    octaveCount = primaryOctaveCount,
                                    labelMode = state.labelMode,
                                    activeMidis = state.activeMidis,
                                    guidedMidis = state.guidedMidis,
                                    sustainEnabled = state.sustainEnabled,
                                    onNoteOn = { midi, vel, slide ->
                                        component.noteOn(midi, vel, fromPlayback = false, isSlide = slide)
                                    },
                                    onNoteOff = component::noteOff,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Frameless editorial chord & frequency readout floating organically over the 3D stage.
 * No heavy outer card border — relies on crisp typographic hierarchy and micro oscilloscope line.
 */
@Composable
private fun PianoStageReadout(
    state: PianoUiState,
    component: PianoComponent,
    octaveCount: Int,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val headlineText = state.chordReadout ?: stringResource(state.timbre.labelRes)
    val isPlayingNote = state.chordReadout != null

    Row(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AnimatedContent(
                targetState = headlineText,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "chordReadout",
            ) { text ->
                Text(
                    text = text,
                    style = (if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall)
                        .copy(
                            fontWeight = FontWeight.ExtraLight,
                            letterSpacing = (-0.8).sp,
                            fontFeatureSettings = "tnum",
                        ),
                    color = if (isPlayingNote) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.76f),
                    maxLines = 1,
                )
            }

            val rangeEnd = (state.baseOctave + octaveCount).coerceAtMost(7)
            val metaText = state.lastFrequencyHz?.let { hz ->
                String.format(Locale.ROOT, "%.1f Hz · C%d–C%d", hz, state.baseOctave, rangeEnd)
            } ?: "C${state.baseOctave}–C$rangeEnd"

            Text(
                text = metaText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    letterSpacing = 0.4.sp,
                ),
                color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                maxLines = 1,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Whisper-thin live oscilloscope synced to PCM audio output (0fps when idle)
        PianoWaveformScope(
            audioEngine = component.audioEngine,
            activeMidis = state.activeMidis,
            modifier = Modifier
                .width(if (compact) 112.dp else 138.dp)
                .height(if (compact) 30.dp else 38.dp),
        )
    }
}

/**
 * Clean clipped keybed frame — avoids redundant nested glass backdrops over the opaque key canvas.
 */
@Composable
private fun PianoKeybedShell(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.clip(MaterialTheme.shapes.large),
    ) {
        content()
    }
}
