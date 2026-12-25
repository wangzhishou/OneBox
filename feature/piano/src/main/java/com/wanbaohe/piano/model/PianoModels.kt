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

package com.wanbaohe.piano.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.shifenmiao.core.R
import kotlin.math.pow

enum class PianoTimbre(
    val key: String,
    @StringRes val labelRes: Int,
) {
    GRAND("grand", R.string.piano_timbre_grand),
    ELECTRIC("electric", R.string.piano_timbre_electric),
    MUSIC_BOX("music_box", R.string.piano_timbre_music_box),
    PAD("pad", R.string.piano_timbre_pad);

    companion object {
        fun fromKey(key: String?): PianoTimbre =
            entries.firstOrNull { it.key == key } ?: GRAND
    }
}

enum class KeyLabelMode(
    val key: String,
    @StringRes val labelRes: Int,
) {
    NOTE("note", R.string.piano_label_note),
    SOLFEGE("solfege", R.string.piano_label_solfege),
    NUMBER("number", R.string.piano_label_number),
    OFF("off", R.string.piano_label_off);

    fun next(): KeyLabelMode = entries[(ordinal + 1) % entries.size]

    fun shortTag(): String = when (this) {
        NOTE -> "C4"
        SOLFEGE -> "Do"
        NUMBER -> "1-7"
        OFF -> "—"
    }

    companion object {
        fun fromKey(key: String?): KeyLabelMode =
            entries.firstOrNull { it.key == key } ?: NOTE
    }
}

enum class PianoLayoutMode(
    val key: String,
    @StringRes val labelRes: Int,
) {
    SINGLE("single", R.string.piano_layout_single),
    DUAL("dual", R.string.piano_layout_dual);

    fun toggle(): PianoLayoutMode = if (this == SINGLE) DUAL else SINGLE

    companion object {
        fun fromKey(key: String?): PianoLayoutMode =
            entries.firstOrNull { it.key == key } ?: SINGLE
    }
}

@Immutable
data class RecordedNoteEvent(
    val timeMs: Long,
    val midi: Int,
    val isNoteOn: Boolean,
    val velocity: Float = 0.8f,
)

@Immutable
data class DemoSongNote(
    val startMs: Long,
    val durationMs: Long,
    val midi: Int,
    val velocity: Float = 0.78f,
)

@Immutable
data class DemoSong(
    val id: String,
    @StringRes val titleRes: Int,
    val baseOctave: Int,
    val notes: List<DemoSongNote>,
)

object PianoTheory {
    const val MIN_MIDI = 36 // C2
    const val MAX_MIDI = 96 // C7

    private val NOTE_NAMES = arrayOf(
        "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    )
    private val SOLFEGE_NAMES = arrayOf(
        "Do", "Do#", "Re", "Re#", "Mi", "Fa", "Fa#", "Sol", "Sol#", "La", "La#", "Si"
    )
    private val NUMBER_NAMES = arrayOf(
        "1", "#1", "2", "#2", "3", "4", "#4", "5", "#5", "6", "#6", "7"
    )
    private val BLACK_KEY_OFFSETS = booleanArrayOf(
        false, true, false, true, false, false, true, false, true, false, true, false
    )

    fun isBlackKey(midi: Int): Boolean {
        val pc = ((midi % 12) + 12) % 12
        return BLACK_KEY_OFFSETS[pc]
    }

    fun frequencyHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    fun noteName(midi: Int): String {
        val pc = ((midi % 12) + 12) % 12
        val octave = (midi / 12) - 1
        return "${NOTE_NAMES[pc]}$octave"
    }

    fun keyLabel(midi: Int, mode: KeyLabelMode): String {
        if (mode == KeyLabelMode.OFF) return ""
        val pc = ((midi % 12) + 12) % 12
        val octave = (midi / 12) - 1
        return when (mode) {
            KeyLabelMode.NOTE -> if (pc == 0) "C$octave" else NOTE_NAMES[pc]
            KeyLabelMode.SOLFEGE -> SOLFEGE_NAMES[pc]
            KeyLabelMode.NUMBER -> NUMBER_NAMES[pc]
            KeyLabelMode.OFF -> ""
        }
    }

    fun isWhiteKey(midi: Int): Boolean = !isBlackKey(midi)

    fun whiteKeysInRange(startMidi: Int, endMidiInclusive: Int): List<Int> {
        val list = ArrayList<Int>(endMidiInclusive - startMidi + 1)
        for (m in startMidi..endMidiInclusive) {
            if (!isBlackKey(m)) list.add(m)
        }
        return list
    }

    private val CHORD_PATTERNS: List<Pair<Set<Int>, String>> = listOf(
        setOf(0, 4, 7, 11) to "maj7",
        setOf(0, 3, 7, 10) to "m7",
        setOf(0, 4, 7, 10) to "7",
        setOf(0, 2, 4, 7) to "add9",
        setOf(0, 3, 6, 10) to "m7b5",
        setOf(0, 4, 7) to "",
        setOf(0, 3, 7) to "m",
        setOf(0, 3, 6) to "dim",
        setOf(0, 4, 8) to "aug",
        setOf(0, 2, 7) to "sus2",
        setOf(0, 5, 7) to "sus4",
        setOf(0, 7) to "5",
    )

    fun detectChord(activeMidis: Collection<Int>): String? {
        if (activeMidis.isEmpty()) return null
        val sorted = activeMidis.distinct().sorted()
        if (sorted.size == 1) return noteName(sorted.first())
        val pitchClasses = sorted.map { ((it % 12) + 12) % 12 }.toSet()
        if (pitchClasses.size == 1) return "${NOTE_NAMES[pitchClasses.first()]}8"
        val bassPc = ((sorted.first() % 12) + 12) % 12

        // Prefer root == bass note first, then try other pitch classes as root
        val orderedRoots = listOf(bassPc) + pitchClasses.filter { it != bassPc }.sorted()
        for (root in orderedRoots) {
            val intervals = pitchClasses.map { (it - root + 12) % 12 }.toSet()
            for ((pattern, suffix) in CHORD_PATTERNS) {
                if (intervals == pattern) {
                    val slash = if (root != bassPc && pitchClasses.size >= 3) "/${NOTE_NAMES[bassPc]}" else ""
                    return "${NOTE_NAMES[root]}$suffix$slash"
                }
            }
        }
        return sorted.take(3).joinToString(" · ") { noteName(it) }
    }

    val DEMO_SONGS: List<DemoSong> = listOf(
        DemoSong(
            id = "twinkle",
            titleRes = R.string.piano_demo_twinkle,
            baseOctave = 4,
            notes = buildSequence(
                stepMs = 460L,
                // C4 C4 G4 G4 A4 A4 G4- | F4 F4 E4 E4 D4 D4 C4-
                60, 60, 67, 67, 69, 69, 67, -1,
                65, 65, 64, 64, 62, 62, 60, -1,
                67, 67, 65, 65, 64, 64, 62, -1,
                67, 67, 65, 65, 64, 64, 62, -1,
                60, 60, 67, 67, 69, 69, 67, -1,
                65, 65, 64, 64, 62, 62, 60, -1,
            ),
        ),
        DemoSong(
            id = "ode_to_joy",
            titleRes = R.string.piano_demo_ode,
            baseOctave = 4,
            notes = buildSequence(
                stepMs = 410L,
                64, 64, 65, 67, 67, 65, 64, 62,
                60, 60, 62, 64, 64, 62, 62, -1,
                64, 64, 65, 67, 67, 65, 64, 62,
                60, 60, 62, 64, 62, 60, 60, -1,
            ),
        ),
        DemoSong(
            id = "canon_phrase",
            titleRes = R.string.piano_demo_canon,
            baseOctave = 3,
            notes = buildList {
                // Lush arpeggiated Canon progression in C: C - G - Am - Em - F - C - F - G
                val chords = listOf(
                    intArrayOf(48, 55, 60, 64), // C
                    intArrayOf(43, 50, 55, 59), // G
                    intArrayOf(45, 52, 57, 60), // Am
                    intArrayOf(40, 47, 52, 55), // Em
                    intArrayOf(41, 48, 53, 57), // F
                    intArrayOf(48, 55, 60, 64), // C
                    intArrayOf(41, 48, 53, 57), // F
                    intArrayOf(43, 50, 55, 59), // G
                )
                var t = 0L
                val arpStep = 260L
                chords.forEach { chord ->
                    chord.forEachIndexed { idx, midi ->
                        add(
                            DemoSongNote(
                                startMs = t + idx * arpStep,
                                durationMs = 1150L - idx * 140L,
                                midi = midi,
                                velocity = if (idx == 0) 0.72f else 0.62f + idx * 0.05f,
                            )
                        )
                    }
                    t += arpStep * 4
                }
            },
        ),
    )

    private fun buildSequence(stepMs: Long, vararg midis: Int): List<DemoSongNote> {
        val result = ArrayList<DemoSongNote>(midis.size)
        var t = 0L
        midis.forEach { midi ->
            if (midi > 0) {
                result.add(
                    DemoSongNote(
                        startMs = t,
                        durationMs = (stepMs * 0.86f).toLong(),
                        midi = midi,
                        velocity = 0.78f,
                    )
                )
            }
            t += stepMs
        }
        return result
    }
}
