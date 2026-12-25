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

package com.wanbaohe.game2048.component

import kotlin.random.Random

object GameEngine {

    private class LineTile(
        val row: Int,
        val col: Int,
        val value: Int,
        val id: Long,
    )

    class TrackedMoveResult(
        val grid: List<List<Int>>,
        val idGrid: List<List<Long>>,
        val tiles: List<TileAnimItem>,
        val addedScore: Int,
        val highestMergedValue: Int,
        val mergedCoords: List<Pair<Int, Int>>,
        val moved: Boolean,
    )

    fun newBoard(size: Int = Game2048UiState.GRID_SIZE): List<List<Int>> {
        val safeSize = size.coerceAtLeast(2)
        val grid = MutableList(safeSize) { MutableList(safeSize) { 0 } }
        addRandomTile(grid)
        addRandomTile(grid)
        return grid.map { it.toList() }
    }

    fun initialTiles(
        grid: List<List<Int>>,
        idGrid: List<List<Long>>,
        spawned: Boolean = true,
    ): List<TileAnimItem> {
        val items = mutableListOf<TileAnimItem>()
        for (r in grid.indices) {
            for (c in grid[r].indices) {
                val v = grid[r][c]
                if (v != 0) {
                    items.add(
                        TileAnimItem(
                            id = idGrid[r][c],
                            value = v,
                            fromRow = r,
                            fromCol = c,
                            toRow = r,
                            toCol = c,
                            isMerged = false,
                            isSpawned = spawned,
                        )
                    )
                }
            }
        }
        return items
    }

    fun moveTracked(
        grid: List<List<Int>>,
        idGrid: List<List<Long>>,
        direction: Direction,
        nextId: () -> Long,
    ): TrackedMoveResult {
        val n = grid.size
        val newGrid = MutableList(n) { MutableList(n) { 0 } }
        val newIdGrid = MutableList(n) { MutableList(n) { 0L } }
        val animTiles = mutableListOf<TileAnimItem>()
        val mergedCoords = mutableListOf<Pair<Int, Int>>()
        var score = 0
        var highestMerged = 0
        var anyMerged = false

        for (line in 0 until n) {
            val positions: List<Pair<Int, Int>> = when (direction) {
                Direction.Left -> (0 until n).map { col -> line to col }
                Direction.Right -> (n - 1 downTo 0).map { col -> line to col }
                Direction.Up -> (0 until n).map { row -> row to line }
                Direction.Down -> (n - 1 downTo 0).map { row -> row to line }
            }

            val lineTiles = positions.mapNotNull { (r, c) ->
                val v = grid[r][c]
                if (v != 0) LineTile(r, c, v, idGrid[r][c]) else null
            }

            var destSlot = 0
            var i = 0
            while (i < lineTiles.size) {
                val current = lineTiles[i]
                val (destR, destC) = positions[destSlot]
                destSlot++

                val partner = if (i + 1 < lineTiles.size) lineTiles[i + 1] else null
                if (partner != null && partner.value == current.value) {
                    val mergedValue = current.value * 2
                    anyMerged = true
                    score += mergedValue
                    highestMerged = maxOf(highestMerged, mergedValue)
                    mergedCoords.add(destR to destC)
                    newGrid[destR][destC] = mergedValue
                    newIdGrid[destR][destC] = current.id

                    animTiles.add(
                        TileAnimItem(
                            id = current.id,
                            value = mergedValue,
                            fromRow = current.row,
                            fromCol = current.col,
                            toRow = destR,
                            toCol = destC,
                            isMerged = true,
                            isSpawned = false,
                        )
                    )
                    animTiles.add(
                        TileAnimItem(
                            id = partner.id,
                            value = mergedValue,
                            fromRow = partner.row,
                            fromCol = partner.col,
                            toRow = destR,
                            toCol = destC,
                            isMerged = false,
                            isSpawned = false,
                        )
                    )
                    i += 2
                } else {
                    newGrid[destR][destC] = current.value
                    newIdGrid[destR][destC] = current.id
                    animTiles.add(
                        TileAnimItem(
                            id = current.id,
                            value = current.value,
                            fromRow = current.row,
                            fromCol = current.col,
                            toRow = destR,
                            toCol = destC,
                            isMerged = false,
                            isSpawned = false,
                        )
                    )
                    i++
                }
            }
        }

        val moved = anyMerged || (0 until n).any { r ->
            (0 until n).any { c -> newGrid[r][c] != grid[r][c] }
        }

        if (!moved) {
            return TrackedMoveResult(
                grid = grid.map { it.toList() },
                idGrid = idGrid.map { it.toList() },
                tiles = emptyList(),
                addedScore = 0,
                highestMergedValue = 0,
                mergedCoords = emptyList(),
                moved = false,
            )
        }

        addRandomTile(newGrid, nextId) { spawnedValue, r, c, id ->
            animTiles.add(
                TileAnimItem(
                    id = id,
                    value = spawnedValue,
                    fromRow = r,
                    fromCol = c,
                    toRow = r,
                    toCol = c,
                    isMerged = false,
                    isSpawned = true,
                )
            )
        }

        return TrackedMoveResult(
            grid = newGrid.map { it.toList() },
            idGrid = newIdGrid.map { it.toList() },
            tiles = animTiles.sortedWith(compareBy({ it.toRow }, { it.toCol }, { !it.isMerged })),
            addedScore = score,
            highestMergedValue = highestMerged,
            mergedCoords = mergedCoords,
            moved = true,
        )
    }

    fun move(
        grid: List<List<Int>>,
        direction: Direction,
    ): Triple<List<List<Int>>, Int, Boolean> {
        var localId = 1L
        val ids = grid.map { row -> row.map { if (it != 0) localId++ else 0L } }
        val result = moveTracked(grid, ids, direction) { localId++ }
        return Triple(result.grid, result.addedScore, result.moved)
    }

    fun isGameOver(grid: List<List<Int>>): Boolean {
        val size = grid.size
        if (size == 0) return false
        for (r in 0 until size) {
            if (grid[r].size < size) return false
            for (c in 0 until size) {
                if (grid[r][c] == 0) return false
            }
        }
        for (r in 0 until size) {
            for (c in 0 until size) {
                val v = grid[r][c]
                if (r + 1 < size && grid[r + 1][c] == v) return false
                if (c + 1 < size && grid[r][c + 1] == v) return false
            }
        }
        return true
    }

    fun hasWon(grid: List<List<Int>>): Boolean {
        return grid.any { row -> row.any { it >= 2048 } }
    }

    private fun addRandomTile(
        grid: MutableList<MutableList<Int>>,
        nextId: () -> Long = { 0L },
        onPlaced: (value: Int, row: Int, col: Int, id: Long) -> Unit = { _, _, _, _ -> },
    ) {
        val empty = mutableListOf<Pair<Int, Int>>()
        for (r in grid.indices) {
            for (c in grid[r].indices) {
                if (grid[r][c] == 0) empty.add(r to c)
            }
        }
        if (empty.isEmpty()) return
        val (r, c) = empty[Random.Default.nextInt(empty.size)]
        val value = if (Random.Default.nextFloat() < 0.9f) 2 else 4
        grid[r][c] = value
        onPlaced(value, r, c, nextId())
    }
}
