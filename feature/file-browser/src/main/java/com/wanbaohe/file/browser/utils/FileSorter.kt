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

package com.wanbaohe.file.browser.utils

import com.wanbaohe.file.browser.model.FileItem
import com.wanbaohe.file.browser.model.SortConfig
import com.wanbaohe.file.browser.model.SortOrder
import com.wanbaohe.file.browser.model.SortType
import java.text.Collator
import java.util.Locale

/**
 * Utility object for sorting file lists with natural numeric ordering and locale-aware collation.
 */
object FileSorter {

    /**
     * Sorts a list of files according to the sort configuration.
     * Always keeps directories before regular files in a single sort pass.
     */
    fun sort(files: List<FileItem>, config: SortConfig): List<FileItem> {
        if (files.size <= 1) return files
        val collator = Collator.getInstance(Locale.getDefault()).apply {
            strength = Collator.PRIMARY
        }
        val itemComparator = getComparator(config, collator)
        val combined = Comparator<FileItem> { a, b ->
            if (a.isDirectory != b.isDirectory) {
                if (a.isDirectory) -1 else 1
            } else {
                itemComparator.compare(a, b)
            }
        }
        return files.sortedWith(combined)
    }

    private fun getComparator(config: SortConfig, collator: Collator): Comparator<FileItem> {
        val baseComparator: Comparator<FileItem> = when (config.type) {
            SortType.NAME -> Comparator { a, b -> compareNatural(a.name, b.name, collator) }
            SortType.DATE -> compareBy<FileItem> { it.lastModified.time }
                .thenComparator { a, b -> compareNatural(a.name, b.name, collator) }
            SortType.SIZE -> compareBy<FileItem> { it.size }
                .thenComparator { a, b -> compareNatural(a.name, b.name, collator) }
            SortType.TYPE -> compareBy<FileItem> { it.extension.lowercase(Locale.ROOT) }
                .thenComparator { a, b -> compareNatural(a.name, b.name, collator) }
        }

        return when (config.order) {
            SortOrder.ASCENDING -> baseComparator
            SortOrder.DESCENDING -> baseComparator.reversed()
        }
    }

    /**
     * Natural alphanumeric comparison: e.g., IMG_2.jpg < IMG_10.jpg,
     * with locale-aware collation for non-digit segments (including Chinese).
     */
    internal fun compareNatural(a: String, b: String, collator: Collator): Int {
        var ia = 0
        var ib = 0
        val lenA = a.length
        val lenB = b.length

        while (ia < lenA && ib < lenB) {
            val ca = a[ia]
            val cb = b[ib]
            if (ca.isDigit() && cb.isDigit()) {
                val startA = ia
                while (ia < lenA && a[ia].isDigit()) ia++
                val startB = ib
                while (ib < lenB && b[ib].isDigit()) ib++

                val numCmp = compareNumericSlices(a, startA, ia, b, startB, ib)
                if (numCmp != 0) return numCmp
            } else {
                val startA = ia
                while (ia < lenA && !a[ia].isDigit()) ia++
                val startB = ib
                while (ib < lenB && !b[ib].isDigit()) ib++

                val chunkCmp = collator.compare(a.substring(startA, ia), b.substring(startB, ib))
                if (chunkCmp != 0) return chunkCmp
            }
        }
        return (lenA - ia).compareTo(lenB - ib)
    }

    private fun compareNumericSlices(
        a: String,
        startA: Int,
        endA: Int,
        b: String,
        startB: Int,
        endB: Int,
    ): Int {
        var nzA = startA
        while (nzA < endA && a[nzA] == '0') nzA++
        var nzB = startB
        while (nzB < endB && b[nzB] == '0') nzB++

        val sigLenA = endA - nzA
        val sigLenB = endB - nzB
        if (sigLenA != sigLenB) return sigLenA.compareTo(sigLenB)

        for (i in 0 until sigLenA) {
            val diff = a[nzA + i].compareTo(b[nzB + i])
            if (diff != 0) return diff
        }
        // Tie-breaker: fewer leading zeros first (e.g. "2" before "02")
        return (endA - startA).compareTo(endB - startB)
    }
}
