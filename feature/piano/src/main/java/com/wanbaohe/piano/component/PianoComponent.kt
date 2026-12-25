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

package com.wanbaohe.piano.component

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.piano.audio.PianoAudioEngine
import com.wanbaohe.piano.audio.PianoHaptics
import com.wanbaohe.piano.model.DemoSong
import com.wanbaohe.piano.model.KeyLabelMode
import com.wanbaohe.piano.model.PianoLayoutMode
import com.wanbaohe.piano.model.PianoTheory
import com.wanbaohe.piano.model.PianoTimbre
import com.wanbaohe.piano.model.RecordedNoteEvent
import com.wanbaohe.piano.ui.PianoStageProtocol
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class PianoUiState(
    val timbre: PianoTimbre = PianoTimbre.GRAND,
    val layoutMode: PianoLayoutMode = PianoLayoutMode.SINGLE,
    val labelMode: KeyLabelMode = KeyLabelMode.NOTE,
    val baseOctave: Int = 4, // primary manual start octave (C4)
    val sustainEnabled: Boolean = false,
    val reverbAmount: Float = 0.28f,
    val hapticsEnabled: Boolean = true,
    val velocitySensitive: Boolean = true,
    val stage3DEnabled: Boolean = true,
    val isMetronomeOn: Boolean = false,
    val metronomeBpm: Int = 92,
    val metronomeBeat: Int = 0, // 0..3
    val isRecording: Boolean = false,
    val isPlayingRecording: Boolean = false,
    val activeDemoId: String? = null,
    val recordedEventCount: Int = 0,
    val activeMidis: Set<Int> = emptySet(),
    val guidedMidis: Set<Int> = emptySet(),
    val chordReadout: String? = null,
    val lastFrequencyHz: Double? = null,
    val showSettingsSheet: Boolean = false,
    val canUndoClear: Boolean = false,
)

class PianoComponent @AssistedInject constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @ApplicationContext private val context: Context,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    val audioEngine = PianoAudioEngine()
    val stageController: EngineController? = runCatching {
        EngineController(PianoStageProtocol.SCENE_ID)
    }.getOrNull()

    private val haptics = PianoHaptics(context)
    private val prefs by lazy { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    private val _uiState = MutableStateFlow(PianoUiState())
    val uiState = _uiState.asStateFlow()

    private val userActiveMidis = LinkedHashSet<Int>()
    private val playbackActiveMidis = LinkedHashSet<Int>()

    private var recordStartMs = 0L
    private val recordedEvents = ArrayList<RecordedNoteEvent>()
    private var clearedBackup: List<RecordedNoteEvent> = emptyList()

    private var metronomeJob: Job? = null
    private var playbackJob: Job? = null
    private var demoJob: Job? = null

    @Volatile
    private var stageStartMidi: Int = 60

    @Volatile
    private var stageVisibleSemitones: Int = 13

    init {
        restorePreferences()
        componentContext.lifecycle.doOnDestroy { destroy() }
    }

    private fun restorePreferences() = componentScope.launch {
        val loaded = withContext(Dispatchers.IO) {
            LoadedPrefs(
                timbre = PianoTimbre.fromKey(prefs.getString(KEY_TIMBRE, null)),
                layoutMode = PianoLayoutMode.fromKey(prefs.getString(KEY_LAYOUT, null)),
                labelMode = KeyLabelMode.fromKey(prefs.getString(KEY_LABELS, null)),
                baseOctave = prefs.getInt(KEY_BASE_OCTAVE, 4).coerceIn(2, 5),
                reverbAmount = prefs.getFloat(KEY_REVERB, 0.28f).coerceIn(0f, 0.75f),
                bpm = prefs.getInt(KEY_BPM, 92).coerceIn(40, 200),
                hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
                velocitySensitive = prefs.getBoolean(KEY_VELOCITY, true),
                stage3DEnabled = prefs.getBoolean(KEY_STAGE_3D, true),
            )
        }
        audioEngine.timbre = loaded.timbre
        audioEngine.reverbAmount = loaded.reverbAmount
        val effectiveStage3D = loaded.stage3DEnabled && stageController != null
        stageController?.setPaused(!effectiveStage3D)
        _uiState.update {
            it.copy(
                timbre = loaded.timbre,
                layoutMode = loaded.layoutMode,
                labelMode = loaded.labelMode,
                baseOctave = loaded.baseOctave,
                reverbAmount = loaded.reverbAmount,
                metronomeBpm = loaded.bpm,
                hapticsEnabled = loaded.hapticsEnabled,
                velocitySensitive = loaded.velocitySensitive,
                stage3DEnabled = effectiveStage3D,
            )
        }
    }

    private fun persistPreferences() {
        val s = _uiState.value
        componentScope.launch(Dispatchers.IO) {
            prefs.edit()
                .putString(KEY_TIMBRE, s.timbre.key)
                .putString(KEY_LAYOUT, s.layoutMode.key)
                .putString(KEY_LABELS, s.labelMode.key)
                .putInt(KEY_BASE_OCTAVE, s.baseOctave)
                .putFloat(KEY_REVERB, s.reverbAmount)
                .putInt(KEY_BPM, s.metronomeBpm)
                .putBoolean(KEY_HAPTICS, s.hapticsEnabled)
                .putBoolean(KEY_VELOCITY, s.velocitySensitive)
                .putBoolean(KEY_STAGE_3D, s.stage3DEnabled)
                .apply()
        }
    }

    fun updateStageMapping(startMidi: Int, visibleSemitones: Int) {
        stageStartMidi = startMidi
        stageVisibleSemitones = visibleSemitones.coerceIn(12, PianoStageProtocol.VISIBLE_SLOTS)
    }

    fun resume() {
        audioEngine.start()
        stageController?.setPaused(!_uiState.value.stage3DEnabled)
    }

    fun pause() {
        stopMetronome()
        stopPlaybackAndDemo()
        userActiveMidis.clear()
        playbackActiveMidis.clear()
        syncActiveState()
        audioEngine.allNotesOff()
        audioEngine.stop()
        haptics.cancel()
        stageController?.setPaused(true)
        persistPreferences()
    }

    private fun destroy() {
        stopMetronome()
        stopPlaybackAndDemo()
        audioEngine.stop()
        haptics.cancel()
        stageController?.close()
    }

    fun noteOn(
        midi: Int,
        velocity: Float = 0.78f,
        fromPlayback: Boolean = false,
        isSlide: Boolean = false,
    ) {
        if (midi !in PianoTheory.MIN_MIDI..PianoTheory.MAX_MIDI) return
        val s = _uiState.value
        val effectiveVelocity = if (!fromPlayback && !s.velocitySensitive) 0.78f else velocity
        audioEngine.noteOn(midi, effectiveVelocity)
        if (!fromPlayback && s.hapticsEnabled) {
            haptics.onKeyStrike(effectiveVelocity, isSlide = isSlide)
        }
        if (s.stage3DEnabled && stageController != null) {
            val slot = mapMidiToStageSlot(midi)
            stageController.dispatchPayload(
                PianoStageProtocol.CMD_TRIGGER_STRIKE,
                PianoStageProtocol.encodeStrike(slot, effectiveVelocity),
            )
        }
        if (fromPlayback) {
            playbackActiveMidis.add(midi)
        } else {
            userActiveMidis.add(midi)
            if (s.isRecording) {
                val t = (SystemClock.elapsedRealtime() - recordStartMs).coerceAtLeast(0L)
                recordedEvents.add(RecordedNoteEvent(t, midi, true, effectiveVelocity))
                _uiState.update { it.copy(recordedEventCount = recordedEvents.size) }
            }
        }
        syncActiveState(lastMidi = midi)
    }

    fun noteOff(midi: Int, fromPlayback: Boolean = false) {
        if (midi !in PianoTheory.MIN_MIDI..PianoTheory.MAX_MIDI) return
        audioEngine.noteOff(midi)
        if (fromPlayback) {
            playbackActiveMidis.remove(midi)
        } else {
            userActiveMidis.remove(midi)
            if (_uiState.value.isRecording) {
                val t = (SystemClock.elapsedRealtime() - recordStartMs).coerceAtLeast(0L)
                recordedEvents.add(RecordedNoteEvent(t, midi, false, 0f))
            }
        }
        syncActiveState(lastMidi = null)
    }

    private fun mapMidiToStageSlot(midi: Int): Int {
        val span = stageVisibleSemitones.coerceIn(12, PianoStageProtocol.VISIBLE_SLOTS)
        val delta = midi - stageStartMidi
        return if (delta in 0 until span) {
            delta
        } else {
            // Fold lower-manual or out-of-range notes into corresponding pitch class slot
            ((delta % 12) + 12) % 12
        }
    }

    private fun syncActiveState(lastMidi: Int? = null) {
        val combined = LinkedHashSet<Int>(userActiveMidis.size + playbackActiveMidis.size)
        combined.addAll(userActiveMidis)
        combined.addAll(playbackActiveMidis)
        val chord = PianoTheory.detectChord(combined)
        val freq = lastMidi?.let { PianoTheory.frequencyHz(it) }
            ?: combined.lastOrNull()?.let { PianoTheory.frequencyHz(it) }
        _uiState.update {
            it.copy(
                activeMidis = combined,
                chordReadout = chord,
                lastFrequencyHz = freq,
            )
        }
    }

    fun setTimbre(timbre: PianoTimbre) {
        if (_uiState.value.timbre == timbre) return
        audioEngine.timbre = timbre
        _uiState.update { it.copy(timbre = timbre) }
        persistPreferences()
    }

    fun setLayoutMode(mode: PianoLayoutMode) {
        if (_uiState.value.layoutMode == mode) return
        userActiveMidis.clear()
        audioEngine.allNotesOff()
        _uiState.update { it.copy(layoutMode = mode, activeMidis = playbackActiveMidis.toSet()) }
        persistPreferences()
    }

    fun toggleLayoutMode() {
        setLayoutMode(_uiState.value.layoutMode.toggle())
    }

    fun setLabelMode(mode: KeyLabelMode) {
        if (_uiState.value.labelMode == mode) return
        _uiState.update { it.copy(labelMode = mode) }
        persistPreferences()
    }

    fun cycleLabelMode() {
        setLabelMode(_uiState.value.labelMode.next())
    }

    fun shiftOctave(delta: Int) {
        setBaseOctave(_uiState.value.baseOctave + delta)
    }

    fun setBaseOctave(octave: Int) {
        val next = octave.coerceIn(2, 5)
        if (next == _uiState.value.baseOctave) return
        userActiveMidis.clear()
        audioEngine.allNotesOff()
        _uiState.update { it.copy(baseOctave = next, activeMidis = playbackActiveMidis.toSet()) }
        persistPreferences()
    }

    fun toggleSustain() {
        val next = !_uiState.value.sustainEnabled
        audioEngine.sustainEnabled = next
        _uiState.update { it.copy(sustainEnabled = next) }
    }

    fun setReverb(amount: Float) {
        val clamped = amount.coerceIn(0f, 0.75f)
        audioEngine.reverbAmount = clamped
        _uiState.update { it.copy(reverbAmount = clamped) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(hapticsEnabled = enabled) }
        persistPreferences()
    }

    fun setVelocitySensitive(enabled: Boolean) {
        _uiState.update { it.copy(velocitySensitive = enabled) }
        persistPreferences()
    }

    fun setStage3DEnabled(enabled: Boolean) {
        val effective = enabled && stageController != null
        _uiState.update { it.copy(stage3DEnabled = effective) }
        stageController?.setPaused(!effective)
        persistPreferences()
    }

    fun setShowSettingsSheet(visible: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = visible) }
        if (!visible) persistPreferences()
    }

    fun toggleMetronome() {
        if (_uiState.value.isMetronomeOn) stopMetronome() else startMetronome()
    }

    fun setMetronomeBpm(bpm: Int) {
        val clamped = bpm.coerceIn(40, 200)
        _uiState.update { it.copy(metronomeBpm = clamped) }
        persistPreferences()
    }

    private fun startMetronome() {
        metronomeJob?.cancel()
        _uiState.update { it.copy(isMetronomeOn = true, metronomeBeat = 0) }
        metronomeJob = componentScope.launch {
            var beat = 0
            while (true) {
                audioEngine.triggerMetronome(accent = beat == 0)
                _uiState.update { it.copy(metronomeBeat = beat) }
                beat = (beat + 1) % 4
                val intervalMs = (60_000L / _uiState.value.metronomeBpm.coerceIn(40, 200))
                delay(intervalMs)
            }
        }
    }

    private fun stopMetronome() {
        metronomeJob?.cancel()
        metronomeJob = null
        _uiState.update { it.copy(isMetronomeOn = false, metronomeBeat = 0) }
    }

    fun toggleRecording() {
        if (_uiState.value.isRecording) {
            _uiState.update {
                it.copy(
                    isRecording = false,
                    recordedEventCount = recordedEvents.size,
                )
            }
        } else {
            stopPlaybackAndDemo()
            recordedEvents.clear()
            recordStartMs = SystemClock.elapsedRealtime()
            _uiState.update {
                it.copy(
                    isRecording = true,
                    recordedEventCount = 0,
                    canUndoClear = false,
                )
            }
        }
    }

    fun togglePlaybackRecording() {
        if (_uiState.value.isPlayingRecording) {
            stopPlaybackAndDemo()
            return
        }
        if (recordedEvents.isEmpty()) return
        stopPlaybackAndDemo()
        val snapshot = recordedEvents.toList()
        _uiState.update { it.copy(isRecording = false, isPlayingRecording = true) }
        playbackJob = componentScope.launch {
            val start = SystemClock.elapsedRealtime()
            try {
                for (event in snapshot) {
                    val waitMs = event.timeMs - (SystemClock.elapsedRealtime() - start)
                    if (waitMs > 0L) delay(waitMs)
                    if (event.isNoteOn) {
                        noteOn(event.midi, event.velocity, fromPlayback = true)
                    } else {
                        noteOff(event.midi, fromPlayback = true)
                    }
                }
                delay(420L)
            } finally {
                playbackActiveMidis.forEach { audioEngine.noteOff(it) }
                playbackActiveMidis.clear()
                syncActiveState()
                _uiState.update { it.copy(isPlayingRecording = false) }
            }
        }
    }

    fun clearRecording() {
        if (recordedEvents.isEmpty()) return
        stopPlaybackAndDemo()
        clearedBackup = recordedEvents.toList()
        recordedEvents.clear()
        _uiState.update {
            it.copy(
                isRecording = false,
                recordedEventCount = 0,
                canUndoClear = true,
            )
        }
    }

    fun undoClearRecording() {
        if (clearedBackup.isEmpty()) return
        recordedEvents.clear()
        recordedEvents.addAll(clearedBackup)
        clearedBackup = emptyList()
        _uiState.update {
            it.copy(
                recordedEventCount = recordedEvents.size,
                canUndoClear = false,
            )
        }
    }

    fun toggleDemoSong(song: DemoSong) {
        if (_uiState.value.activeDemoId == song.id) {
            stopPlaybackAndDemo()
            return
        }
        stopPlaybackAndDemo()
        _uiState.update {
            it.copy(
                activeDemoId = song.id,
                baseOctave = song.baseOctave.coerceIn(2, 5),
                showSettingsSheet = false,
                guidedMidis = emptySet(),
            )
        }
        demoJob = componentScope.launch {
            try {
                val scheduled = ArrayList<Triple<Long, Boolean, Pair<Int, Float>>>(song.notes.size * 2)
                song.notes.forEach { n ->
                    scheduled.add(Triple(n.startMs, true, n.midi to n.velocity))
                    scheduled.add(Triple(n.startMs + n.durationMs, false, n.midi to 0f))
                }
                scheduled.sortWith(compareBy<Triple<Long, Boolean, Pair<Int, Float>>> { it.first }.thenBy { it.second })

                val start = SystemClock.elapsedRealtime()
                val guided = LinkedHashSet<Int>()
                for ((timeMs, isOn, payload) in scheduled) {
                    val waitMs = timeMs - (SystemClock.elapsedRealtime() - start)
                    if (waitMs > 0L) delay(waitMs)
                    val (midi, vel) = payload
                    if (isOn) {
                        guided.add(midi)
                        _uiState.update { it.copy(guidedMidis = guided.toSet()) }
                        noteOn(midi, vel, fromPlayback = true)
                    } else {
                        guided.remove(midi)
                        _uiState.update { it.copy(guidedMidis = guided.toSet()) }
                        noteOff(midi, fromPlayback = true)
                    }
                }
                delay(550L)
            } finally {
                playbackActiveMidis.forEach { audioEngine.noteOff(it) }
                playbackActiveMidis.clear()
                syncActiveState()
                _uiState.update { it.copy(activeDemoId = null, guidedMidis = emptySet()) }
            }
        }
    }

    fun stopPlaybackAndDemo() {
        playbackJob?.cancel()
        playbackJob = null
        demoJob?.cancel()
        demoJob = null
        if (playbackActiveMidis.isNotEmpty()) {
            playbackActiveMidis.forEach { audioEngine.noteOff(it) }
            playbackActiveMidis.clear()
            syncActiveState()
        }
        _uiState.update {
            it.copy(
                isPlayingRecording = false,
                activeDemoId = null,
                guidedMidis = emptySet(),
            )
        }
    }

    private data class LoadedPrefs(
        val timbre: PianoTimbre,
        val layoutMode: PianoLayoutMode,
        val labelMode: KeyLabelMode,
        val baseOctave: Int,
        val reverbAmount: Float,
        val bpm: Int,
        val hapticsEnabled: Boolean,
        val velocitySensitive: Boolean,
        val stage3DEnabled: Boolean,
    )

    companion object {
        private const val PREFS_NAME = "onebox_piano"
        private const val KEY_TIMBRE = "timbre"
        private const val KEY_LAYOUT = "layout"
        private const val KEY_LABELS = "labels"
        private const val KEY_BASE_OCTAVE = "base_octave"
        private const val KEY_REVERB = "reverb"
        private const val KEY_BPM = "bpm"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_VELOCITY = "velocity"
        private const val KEY_STAGE_3D = "stage_3d"
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
        ): PianoComponent
    }
}
