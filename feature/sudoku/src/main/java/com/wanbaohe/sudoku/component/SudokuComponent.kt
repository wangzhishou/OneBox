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
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.sudoku.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.arkivanov.essenty.lifecycle.doOnStart
import com.arkivanov.essenty.lifecycle.doOnStop
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.review.ReviewPromptHost
import com.wanbaohe.core.ui.review.ReviewPromptTrigger
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.sudoku.data.SudokuSettings
import com.wanbaohe.sudoku.data.SudokuSnapshot
import com.wanbaohe.sudoku.data.SudokuStorage
import com.wanbaohe.sudoku.data.SudokuTimerMode
import com.wanbaohe.sudoku.logic.SudokuDifficulty
import com.wanbaohe.sudoku.logic.SudokuEngine
import com.wanbaohe.sudoku.logic.SudokuRecord
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 数独模块的单 Component: tab 横切 + 对局编排 + 设置 + 战绩聚合全在这里。
 *
 * 引擎(SudokuEngine)与统计聚合(SudokuStats)是纯函数, MMKV 读写集中在
 * [SudokuStorage], 这里只做编排: 状态流、计时协程、撤销栈、反馈事件、生命周期落盘。
 * 音效与氛围 BGM 由 UI 层消费 [SudokuUiState.lastEvent] 和设置开关驱动。
 */
class SudokuComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    dispatchersHolder: DispatchersHolder
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(SudokuUiState())
    val uiState = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var wasTickingBeforeStop = false
    private var eventSeq = 0

    /** 撤销栈(内存): 记录一次操作涉及的所有格子(目标格 + 被剪枝的同宫/行/列格)旧值与旧笔记。 */
    private val undoStack = ArrayDeque<UndoMove>()

    private data class CellSnapshot(val index: Int, val value: Int, val notes: Int)
    private data class UndoMove(val focusIndex: Int, val previous: List<CellSnapshot>)

    private companion object {
        const val MAX_UNDO_DEPTH = 500
        const val NOTE_MASK_ALL = 0x1FF

        val CELL_PEERS: List<List<Int>> = List(SudokuEngine.BOARD_CELLS) { index ->
            val row = index / 9
            val col = index % 9
            (0 until SudokuEngine.BOARD_CELLS).filter { other ->
                other != index && (
                    other / 9 == row || other % 9 == col ||
                        (other / 27 == row / 3 && (other % 9) / 3 == col / 3)
                    )
            }
        }
    }

    init {
        val settings = SudokuStorage.loadSettings()
        val snapshot = SudokuStorage.loadSnapshot()
        _uiState.update {
            it.copy(
                settings = settings,
                records = SudokuStorage.loadRecords(),
                hasSavedGame = snapshot != null,
                savedFilledCount = snapshot?.let(::savedUserFilledCount) ?: 0
            )
        }

        componentContext.lifecycle.doOnStop {
            wasTickingBeforeStop = timerJob != null
            stopTimer()
            persistSnapshot()
        }
        componentContext.lifecycle.doOnStart {
            if (wasTickingBeforeStop) ensureTimer()
            wasTickingBeforeStop = false
        }
        componentContext.lifecycle.doOnDestroy {
            stopTimer()
            persistSnapshot()
        }
    }

    // ─── tab 与返回 ────────────────────────────────────────────────────────

    fun switchTab(tab: SudokuTab) {
        _uiState.update { it.copy(tab = tab) }
    }

    /** 非游戏 tab 先切回游戏 tab, 已在游戏 tab 才退出模块(对局有快照, 退出不丢)。 */
    fun onTabBack() {
        if (_uiState.value.tab != SudokuTab.GAME) switchTab(SudokuTab.GAME) else onGoBack()
    }

    // ─── 开局 / 继续 / 放弃 ────────────────────────────────────────────────

    /**
     * 开新局。若有未完成旧局(进行中或躺着快照)先记为 abandoned 战绩再开。
     * 出题在 default 线程(回溯 + 挖洞有几十到几百毫秒开销), 不卡主线程。
     */
    fun startNewGame(difficulty: SudokuDifficulty) {
        abandonUnfinishedIfAny()
        componentScope.launch {
            val (puzzle, solution) = withContext(defaultDispatcher) {
                SudokuEngine.generatePuzzle(difficulty)
            }
            undoStack.clear()
            _uiState.update {
                it.copy(
                    phase = SudokuGamePhase.PLAYING,
                    puzzle = puzzle.toList(),
                    solution = solution.toList(),
                    entries = puzzle.toList(),
                    difficulty = difficulty,
                    selectedIndex = null,
                    undoDepth = 0,
                    notes = List(SudokuEngine.BOARD_CELLS) { 0 },
                    notesMode = false,
                    lockedDigit = null,
                    lastEvent = null,
                    elapsedSeconds = 0,
                    timerRunning = it.settings.timerMode != SudokuTimerMode.MANUAL,
                    hasSavedGame = false,
                    savedFilledCount = 0,
                    completedBestSeconds = null
                )
            }
            persistSnapshot()
            ensureTimer()
        }
    }

    /** 继续上次没玩完的局(快照已在 init 校验过, 这里再兜一层)。 */
    fun continueSavedGame() {
        val snapshot = SudokuStorage.loadSnapshot()
        if (snapshot == null) {
            _uiState.update { it.copy(hasSavedGame = false, savedFilledCount = 0) }
            return
        }
        val puzzle = SudokuEngine.decodeBoard(snapshot.puzzle) ?: return
        val solution = SudokuEngine.decodeBoard(snapshot.solution) ?: return
        val entries = SudokuEngine.decodeBoard(snapshot.entries) ?: return
        undoStack.clear()
        _uiState.update {
            it.copy(
                phase = SudokuGamePhase.PLAYING,
                puzzle = puzzle.toList(),
                solution = solution.toList(),
                entries = entries.toList(),
                notes = normalizeNotes(snapshot.notes),
                notesMode = false,
                lockedDigit = null,
                lastEvent = null,
                difficulty = snapshot.difficulty,
                selectedIndex = null,
                undoDepth = 0,
                elapsedSeconds = snapshot.elapsedSeconds,
                timerRunning = it.settings.timerMode != SudokuTimerMode.MANUAL,
                completedBestSeconds = null
            )
        }
        ensureTimer()
    }

    /** 对局中点"换个难度": 记放弃战绩, 回难度选择页。 */
    fun onChangeDifficulty() {
        abandonUnfinishedIfAny()
        _uiState.update { it.copy(phase = SudokuGamePhase.HOME) }
    }

    /** 结算页"再来一局": 直接按刚完成的难度开新局。 */
    fun onPlayAgain() {
        startNewGame(_uiState.value.difficulty)
    }

    /** 设置页"难度选择"行: 有进行中的局时点击 = 切回游戏 tab 继续对局。 */
    fun openOngoingGame() {
        when {
            _uiState.value.phase == SudokuGamePhase.PLAYING -> switchTab(SudokuTab.GAME)
            SudokuStorage.loadSnapshot() != null -> {
                continueSavedGame()
                switchTab(SudokuTab.GAME)
            }
        }
    }

    /** 设置页"难度选择"行: 无对局时选定难度 = 存为默认难度并立即开新局。 */
    fun startNewGameFromSettings(difficulty: SudokuDifficulty) {
        updateDefaultDifficulty(difficulty)
        switchTab(SudokuTab.GAME)
        startNewGame(difficulty)
    }

    private fun abandonUnfinishedIfAny() {
        val state = _uiState.value
        val snapshot = SudokuStorage.loadSnapshot()
        when {
            state.phase == SudokuGamePhase.PLAYING ->
                appendRecord(state.difficulty, state.elapsedSeconds, completed = false)

            snapshot != null ->
                appendRecord(snapshot.difficulty, snapshot.elapsedSeconds, completed = false)

            else -> return
        }
        SudokuStorage.clearSnapshot()
        stopTimer()
        _uiState.update { it.copy(hasSavedGame = false, savedFilledCount = 0) }
    }

    // ─── 对局操作 ──────────────────────────────────────────────────────────

    fun onCellSelected(index: Int) {
        if (_uiState.value.phase != SudokuGamePhase.PLAYING) return
        if (index !in 0 until SudokuEngine.BOARD_CELLS) return
        _uiState.update { it.copy(selectedIndex = index) }
        val locked = _uiState.value.lockedDigit
        if (locked != null) inputAt(index, locked)
    }

    fun toggleNotesMode() {
        if (_uiState.value.phase != SudokuGamePhase.PLAYING) return
        _uiState.update { it.copy(notesMode = !it.notesMode) }
    }

    fun toggleDigitLock(digit: Int) {
        if (_uiState.value.phase != SudokuGamePhase.PLAYING || digit !in 1..9) return
        _uiState.update {
            it.copy(lockedDigit = if (it.lockedDigit == digit) null else digit)
        }
    }

    fun onDigitInput(digit: Int) {
        val state = _uiState.value
        if (state.phase != SudokuGamePhase.PLAYING || digit !in 1..9) return
        val selected = state.selectedIndex
        if (selected == null) {
            _uiState.update {
                it.copy(lockedDigit = if (it.lockedDigit == digit) null else digit)
            }
            return
        }
        inputAt(selected, digit)
    }

    fun onMoveSelection(dRow: Int, dCol: Int) {
        if (_uiState.value.phase != SudokuGamePhase.PLAYING) return
        _uiState.update { state ->
            val current = state.selectedIndex ?: (SudokuEngine.BOARD_CELLS / 2)
            val row = (current / 9 + dRow).coerceIn(0, 8)
            val col = (current % 9 + dCol).coerceIn(0, 8)
            state.copy(selectedIndex = row * 9 + col)
        }
    }

    private fun inputAt(index: Int, digit: Int) {
        val state = _uiState.value
        if (state.phase != SudokuGamePhase.PLAYING || digit !in 1..9) return
        if (index !in 0 until SudokuEngine.BOARD_CELLS) return
        if (state.puzzle.getOrNull(index) != 0) return
        if (state.entries.size != SudokuEngine.BOARD_CELLS ||
            state.solution.size != SudokuEngine.BOARD_CELLS
        ) return

        val prevNotes = normalizeNotes(state.notes)
        if (state.notesMode) {
            if (state.entries[index] != 0) return
            val bit = 1 shl (digit - 1)
            val nextNotes = prevNotes.toMutableList()
            nextNotes[index] = nextNotes[index] xor bit
            pushUndoSnapshot(snapshotFor(index, includePeers = false))
            _uiState.update {
                it.copy(
                    notes = nextNotes,
                    undoDepth = undoStack.size,
                    lastEvent = SudokuFeedbackEvent.Note(nextSeq(), index, digit)
                )
            }
            persistSnapshot()
            return
        }

        if (state.entries[index] == digit) return
        val previous = snapshotFor(index, includePeers = true)
        val newEntries = state.entries.toMutableList().apply { this[index] = digit }
        val clearMask = (1 shl (digit - 1)).inv()
        val newNotes = prevNotes.toMutableList().apply {
            this[index] = 0
            CELL_PEERS[index].forEach { peer ->
                if (newEntries[peer] == 0) this[peer] = this[peer] and clearMask
            }
        }
        pushUndoSnapshot(previous)

        if (SudokuEngine.isBoardComplete(newEntries.toIntArray(), state.solution.toIntArray())) {
            _uiState.update {
                it.copy(
                    entries = newEntries,
                    notes = newNotes,
                    selectedIndex = index,
                    undoDepth = undoStack.size
                )
            }
            completeGame(index, digit)
            return
        }

        val isError = state.settings.autoCheck && digit != state.solution[index]
        val completedUnits = if (isError) emptyList() else completedUnitsAround(newEntries, index)
        val event: SudokuFeedbackEvent = when {
            isError -> SudokuFeedbackEvent.Error(nextSeq(), index, digit)
            completedUnits.isNotEmpty() -> {
                val cells = completedUnits.flatten().distinct()
                SudokuFeedbackEvent.UnitComplete(
                    seq = nextSeq(),
                    cellIndex = unitCenterCell(cells),
                    digit = digit,
                    cells = cells,
                    level = completedUnits.size.coerceIn(1, 3)
                )
            }
            else -> SudokuFeedbackEvent.Place(nextSeq(), index, digit)
        }

        _uiState.update {
            it.copy(
                entries = newEntries,
                notes = newNotes,
                selectedIndex = index,
                undoDepth = undoStack.size,
                lastEvent = event
            )
        }
        persistSnapshot()
    }

    fun onErase() {
        val state = _uiState.value
        if (state.phase != SudokuGamePhase.PLAYING) return
        val index = state.selectedIndex ?: return
        if (state.puzzle.getOrNull(index) != 0) return
        val currentValue = state.entries.getOrNull(index) ?: return
        val prevNotes = normalizeNotes(state.notes)
        if (currentValue == 0 && prevNotes[index] == 0) return

        pushUndoSnapshot(snapshotFor(index, includePeers = false))
        val newEntries = state.entries.toMutableList().apply { this[index] = 0 }
        val newNotes = prevNotes.toMutableList().apply { this[index] = 0 }
        _uiState.update {
            it.copy(
                entries = newEntries,
                notes = newNotes,
                undoDepth = undoStack.size,
                lastEvent = SudokuFeedbackEvent.Erase(nextSeq(), index, currentValue)
            )
        }
        persistSnapshot()
    }

    /** 提示: 选中格可填填选中格, 否则随机填一个空格, 同时清理候选与冲突笔记。 */
    fun onHint() {
        val state = _uiState.value
        if (!state.settings.hintEnabled || state.phase != SudokuGamePhase.PLAYING) return
        if (state.entries.size != SudokuEngine.BOARD_CELLS ||
            state.solution.size != SudokuEngine.BOARD_CELLS ||
            state.puzzle.size != SudokuEngine.BOARD_CELLS
        ) return
        val target = SudokuEngine.findHintCell(
            puzzle = state.puzzle.toIntArray(),
            entries = state.entries.toIntArray(),
            solution = state.solution.toIntArray(),
            selectedIndex = state.selectedIndex
        )
        if (target < 0) return

        val value = state.solution[target]
        val previous = snapshotFor(target, includePeers = true)
        val newEntries = state.entries.toMutableList().apply { this[target] = value }
        val clearMask = (1 shl (value - 1)).inv()
        val newNotes = normalizeNotes(state.notes).toMutableList().apply {
            this[target] = 0
            CELL_PEERS[target].forEach { peer ->
                if (newEntries[peer] == 0) this[peer] = this[peer] and clearMask
            }
        }
        pushUndoSnapshot(previous)

        if (SudokuEngine.isBoardComplete(newEntries.toIntArray(), state.solution.toIntArray())) {
            _uiState.update {
                it.copy(
                    entries = newEntries,
                    notes = newNotes,
                    selectedIndex = target,
                    undoDepth = undoStack.size
                )
            }
            completeGame(target, value)
            return
        }

        _uiState.update {
            it.copy(
                entries = newEntries,
                notes = newNotes,
                selectedIndex = target,
                undoDepth = undoStack.size,
                lastEvent = SudokuFeedbackEvent.Hint(nextSeq(), target, value)
            )
        }
        persistSnapshot()
    }

    fun onUndo() {
        if (_uiState.value.phase != SudokuGamePhase.PLAYING) return
        val move = undoStack.removeLastOrNull() ?: return
        val newEntries = _uiState.value.entries.toMutableList()
        val newNotes = normalizeNotes(_uiState.value.notes).toMutableList()
        move.previous.forEach { snap ->
            if (snap.index in newEntries.indices) {
                newEntries[snap.index] = snap.value
                newNotes[snap.index] = snap.notes
            }
        }
        val focusValue = move.previous.firstOrNull { it.index == move.focusIndex }?.value ?: 0
        _uiState.update {
            it.copy(
                entries = newEntries,
                notes = newNotes,
                selectedIndex = move.focusIndex,
                undoDepth = undoStack.size,
                lastEvent = SudokuFeedbackEvent.Undo(nextSeq(), move.focusIndex, focusValue)
            )
        }
        persistSnapshot()
    }

    /** 重新开始: 清空用户填写与候选笔记、保留题目, 计时与撤销栈一并归零。 */
    fun onRestart() {
        val state = _uiState.value
        if (state.phase != SudokuGamePhase.PLAYING) return
        undoStack.clear()
        _uiState.update {
            it.copy(
                entries = it.puzzle,
                notes = List(SudokuEngine.BOARD_CELLS) { 0 },
                notesMode = false,
                lockedDigit = null,
                lastEvent = null,
                selectedIndex = null,
                undoDepth = 0,
                elapsedSeconds = 0,
                timerRunning = it.settings.timerMode != SudokuTimerMode.MANUAL
            )
        }
        persistSnapshot()
        ensureTimer()
    }

    // ─── 设置(即时生效并落盘) ─────────────────────────────────────────────

    fun updateDefaultDifficulty(difficulty: SudokuDifficulty) =
        saveSettings(_uiState.value.settings.copy(defaultDifficulty = difficulty))

    fun updateAutoCheck(enabled: Boolean) =
        saveSettings(_uiState.value.settings.copy(autoCheck = enabled))

    fun updateHintEnabled(enabled: Boolean) =
        saveSettings(_uiState.value.settings.copy(hintEnabled = enabled))

    fun updateTimerMode(mode: SudokuTimerMode) {
        saveSettings(_uiState.value.settings.copy(timerMode = mode))
        ensureTimer()
    }

    fun updateSoundEnabled(enabled: Boolean) =
        saveSettings(_uiState.value.settings.copy(soundEnabled = enabled))

    fun updateBgmEnabled(enabled: Boolean) =
        saveSettings(_uiState.value.settings.copy(bgmEnabled = enabled))

    fun cycleViewMode() =
        saveSettings(_uiState.value.settings.copy(viewMode = _uiState.value.settings.viewMode.next()))

    /** 手动计时模式: 点用时卡开始/暂停。 */
    fun onTimeCardClick() {
        val state = _uiState.value
        if (state.settings.timerMode != SudokuTimerMode.MANUAL) return
        if (state.phase != SudokuGamePhase.PLAYING) return
        _uiState.update { it.copy(timerRunning = !it.timerRunning) }
        ensureTimer()
    }

    // ─── 内部 ──────────────────────────────────────────────────────────────

    private fun nextSeq(): Int = ++eventSeq

    private fun normalizeNotes(notes: List<Int>): List<Int> =
        List(SudokuEngine.BOARD_CELLS) { i -> notes.getOrElse(i) { 0 } and NOTE_MASK_ALL }

    private fun snapshotFor(index: Int, includePeers: Boolean): List<CellSnapshot> {
        val state = _uiState.value
        val notes = normalizeNotes(state.notes)
        val indices = if (includePeers) {
            (listOf(index) + CELL_PEERS[index]).distinct()
        } else {
            listOf(index)
        }
        return indices.map { i -> CellSnapshot(i, state.entries[i], notes[i]) }
    }

    private fun pushUndoSnapshot(previous: List<CellSnapshot>) {
        undoStack.addLast(UndoMove(previous.first().index, previous))
        if (undoStack.size > MAX_UNDO_DEPTH) undoStack.removeFirst()
    }

    /** 找出刚放置后新满足 1..9 无重复(且自动检查开启时全对)的行/列/宫。 */
    private fun completedUnitsAround(entries: List<Int>, aroundIndex: Int): List<List<Int>> {
        val row = aroundIndex / 9
        val col = aroundIndex % 9
        val units = listOf(
            (0 until 9).map { r -> row * 9 + r },
            (0 until 9).map { c -> c * 9 + col },
            (0 until 9).map { i -> (row / 3 * 3 + i / 3) * 9 + (col / 3 * 3 + i % 3) }
        )
        return units.filter { unit ->
            var mask = 0
            var valid = true
            for (cell in unit) {
                val value = entries[cell]
                if (value !in 1..9) {
                    valid = false
                    break
                }
                mask = mask or (1 shl (value - 1))
            }
            valid && mask == NOTE_MASK_ALL &&
                (!_uiState.value.settings.autoCheck || unit.all { entries[it] == _uiState.value.solution[it] })
        }
    }

    private fun unitCenterCell(cells: List<Int>): Int {
        val avgRow = cells.map { it / 9 }.average().toInt()
        val avgCol = cells.map { it % 9 }.average().toInt()
        return avgRow * 9 + avgCol
    }

    private fun completeGame(lastCellIndex: Int, lastDigit: Int) {
        val state = _uiState.value
        stopTimer()
        appendRecord(state.difficulty, state.elapsedSeconds, completed = true)
        SudokuStorage.updateBestSeconds(state.difficulty, state.elapsedSeconds)
        SudokuStorage.clearSnapshot()
        val winEvent = SudokuFeedbackEvent.Win(nextSeq(), lastCellIndex, lastDigit)
        _uiState.update {
            it.copy(
                phase = SudokuGamePhase.COMPLETED,
                timerRunning = false,
                hasSavedGame = false,
                savedFilledCount = 0,
                completedBestSeconds = SudokuStorage.loadBestSeconds(state.difficulty),
                lastEvent = winEvent
            )
        }
        ReviewPromptHost.notifySuccess(ReviewPromptTrigger.GAME_WIN)
    }

    private fun saveSettings(settings: SudokuSettings) {
        _uiState.update { it.copy(settings = settings) }
        SudokuStorage.saveSettings(settings)
    }

    private fun appendRecord(difficulty: SudokuDifficulty, timeSec: Int, completed: Boolean) {
        val record = SudokuRecord(
            timestampMillis = System.currentTimeMillis(),
            difficulty = difficulty,
            timeSec = timeSec,
            completed = completed
        )
        SudokuStorage.appendRecord(record)
        _uiState.update { it.copy(records = it.records.plus(record).takeLast(1000)) }
    }

    /** 只在 PLAYING 且有完整盘面时落盘; 完成后快照已清, 不会再写。 */
    private fun persistSnapshot() {
        val state = _uiState.value
        if (state.phase != SudokuGamePhase.PLAYING) return
        if (state.puzzle.size != SudokuEngine.BOARD_CELLS ||
            state.solution.size != SudokuEngine.BOARD_CELLS ||
            state.entries.size != SudokuEngine.BOARD_CELLS
        ) return
        SudokuStorage.saveSnapshot(
            SudokuSnapshot(
                puzzle = SudokuEngine.encodeBoard(state.puzzle.toIntArray()),
                solution = SudokuEngine.encodeBoard(state.solution.toIntArray()),
                entries = SudokuEngine.encodeBoard(state.entries.toIntArray()),
                difficulty = state.difficulty,
                elapsedSeconds = state.elapsedSeconds,
                notes = normalizeNotes(state.notes)
            )
        )
        _uiState.update {
            it.copy(
                hasSavedGame = true,
                savedFilledCount = SudokuEngine.countUserFilled(
                    state.puzzle.toIntArray(), state.entries.toIntArray()
                )
            )
        }
    }

    private fun savedUserFilledCount(snapshot: SudokuSnapshot): Int {
        val puzzle = SudokuEngine.decodeBoard(snapshot.puzzle) ?: return 0
        val entries = SudokuEngine.decodeBoard(snapshot.entries) ?: return 0
        return SudokuEngine.countUserFilled(puzzle, entries)
    }

    /**
     * 走表条件: 对局中, 且(计时模式非手动, 或手动模式下用户已点开始)。
     * 关闭模式只是不显示用时卡, 表照走 —— 战绩里的用时仍然是真实时长。
     */
    private fun isTickingNow(state: SudokuUiState): Boolean {
        if (state.phase != SudokuGamePhase.PLAYING) return false
        return when (state.settings.timerMode) {
            SudokuTimerMode.MANUAL -> state.timerRunning
            SudokuTimerMode.OFF, SudokuTimerMode.AUTO -> true
        }
    }

    private fun ensureTimer() {
        if (isTickingNow(_uiState.value)) {
            if (timerJob == null) {
                timerJob = componentScope.launch {
                    while (true) {
                        delay(1000)
                        _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                    }
                }
            }
        } else {
            stopTimer()
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit
        ): SudokuComponent
    }
}
