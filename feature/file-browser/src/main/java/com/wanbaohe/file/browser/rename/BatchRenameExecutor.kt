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

package com.wanbaohe.file.browser.rename

import android.net.Uri
import androidx.core.net.toUri
import com.wanbaohe.file.browser.utils.FileHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Executes batch rename plans with Mutex serialization, two-phase staging
 * (original -> temporary -> target), fail-closed non-overwriting target checks,
 * accurate rollback error reporting with recovery transactions, MediaStore scanning,
 * and bounded undo history.
 */
@Singleton
class BatchRenameExecutor @Inject constructor(
    private val fileHelper: FileHelper,
) {
    private val executionMutex = Mutex()
    private val historyLock = Any()
    private val transactions = ArrayDeque<BatchRenameTransaction>(MAX_HISTORY)

    fun getLastTransaction(): BatchRenameTransaction? = synchronized(historyLock) {
        transactions.lastOrNull()
    }

    fun getTransaction(batchId: String): BatchRenameTransaction? = synchronized(historyLock) {
        transactions.lastOrNull { it.batchId == batchId }
    }

    /**
     * Executes all READY items in [plan] using serialized two-phase non-overwriting staging.
     */
    suspend fun execute(
        plan: BatchRenamePlan,
        uriById: Map<String, Uri>,
    ): BatchRenameExecutionResult = withContext(Dispatchers.IO) {
        executionMutex.withLock {
            if (plan.patternError != null) {
                return@withLock BatchRenameExecutionResult(
                    batchId = null,
                    renamedCount = 0,
                    skippedCount = plan.skippedCount,
                    failedCount = plan.items.size.coerceAtLeast(1),
                    entries = emptyList(),
                    errors = listOf(plan.patternError),
                )
            }
            if (plan.conflictCount > 0 || plan.invalidCount > 0) {
                return@withLock BatchRenameExecutionResult(
                    batchId = null,
                    renamedCount = 0,
                    skippedCount = plan.skippedCount,
                    failedCount = plan.conflictCount + plan.invalidCount,
                    entries = emptyList(),
                    errors = listOf("Resolve ${plan.conflictCount} conflict(s) and ${plan.invalidCount} invalid name(s) first"),
                )
            }

            val readyItems = plan.items.filter { it.status == RenameItemStatus.READY && it.included }
            val skippedCount = plan.skippedCount
            if (readyItems.isEmpty()) {
                return@withLock BatchRenameExecutionResult(
                    batchId = null,
                    renamedCount = 0,
                    skippedCount = skippedCount,
                    failedCount = 0,
                    entries = emptyList(),
                    errors = emptyList(),
                )
            }

            val pairs = readyItems.mapNotNull { item ->
                val uri = uriById[item.id] ?: return@mapNotNull null
                RenameStep(
                    originalUri = uri,
                    oldName = item.oldName,
                    newName = item.newName,
                )
            }

            val result = executeTwoPhase(pairs, skippedCount)
            if (result.entries.isNotEmpty() && result.batchId != null) {
                recordTransaction(result.batchId, result.entries)
            }
            result
        }
    }

    /**
     * Undoes a previously committed batch rename transaction (latest if [batchId] is null).
     * Serialized via [executionMutex] and replaces the original transaction with any recovery
     * transaction if rollback partially fails so retries never replay already-restored entries.
     */
    suspend fun undo(batchId: String? = null): BatchRenameExecutionResult = withContext(Dispatchers.IO) {
        executionMutex.withLock {
            val tx = synchronized(historyLock) {
                if (batchId.isNullOrBlank()) {
                    transactions.lastOrNull()
                } else {
                    transactions.lastOrNull { it.batchId == batchId }
                }
            } ?: return@withLock BatchRenameExecutionResult(
                batchId = null,
                renamedCount = 0,
                skippedCount = 0,
                failedCount = 1,
                entries = emptyList(),
                errors = listOf("No rename transaction available to undo"),
            )

            val reverseSteps = tx.entries.asReversed().map { entry ->
                RenameStep(
                    originalUri = entry.newUri.toUri(),
                    oldName = entry.newName,
                    newName = entry.oldName,
                )
            }

            val result = executeTwoPhase(reverseSteps, skippedCount = 0)
            synchronized(historyLock) {
                if (result.failedCount == 0) {
                    transactions.removeAll { it.batchId == tx.batchId }
                } else if (result.entries.isNotEmpty() && result.batchId != null) {
                    // Replace the original transaction with the recovery transaction containing
                    // only items still left in a non-original state
                    transactions.removeAll { it.batchId == tx.batchId }
                    if (transactions.size >= MAX_HISTORY) transactions.removeFirst()
                    transactions.addLast(
                        BatchRenameTransaction(
                            batchId = result.batchId,
                            timestampMillis = System.currentTimeMillis(),
                            entries = result.entries,
                        )
                    )
                }
            }
            result
        }
    }

    private fun recordTransaction(batchId: String, entries: List<BatchRenameAppliedEntry>) {
        synchronized(historyLock) {
            if (transactions.size >= MAX_HISTORY) {
                transactions.removeFirst()
            }
            transactions.addLast(
                BatchRenameTransaction(
                    batchId = batchId,
                    timestampMillis = System.currentTimeMillis(),
                    entries = entries,
                )
            )
        }
    }

    private suspend fun executeTwoPhase(
        steps: List<RenameStep>,
        skippedCount: Int,
    ): BatchRenameExecutionResult {
        val token = UUID.randomUUID().toString().take(8)
        val staged = mutableListOf<StagedStep>()
        val errors = mutableListOf<String>()

        // Phase 1: move all participating files to collision-free temporary names (never overwrite)
        for ((index, step) in steps.withIndex()) {
            val tempName = ".onebox_rn_${token}_$index"
            val stageResult = fileHelper.rename(
                uri = step.originalUri,
                newName = tempName,
                scanMedia = false,
                allowOverwrite = false,
            )
            if (stageResult.isSuccess) {
                staged += StagedStep(step = step, tempUri = stageResult.getOrThrow(), tempName = tempName)
            } else {
                errors += "${step.oldName}: ${stageResult.exceptionOrNull()?.message ?: "staging failed"}"
                val unrecovered = rollbackStaged(staged, errors)
                return buildFailureResult(
                    skippedCount = skippedCount,
                    totalSteps = steps.size,
                    unrecoveredEntries = unrecovered,
                    errors = errors,
                )
            }
        }

        // Pre-Phase 2 fail-closed non-overwrite verification: all participating names have moved
        // to temp names, so any existing sibling matching a target name is an external file.
        for (item in staged) {
            val check = runCatching { fileHelper.assertNoSiblingConflict(item.tempUri, item.step.newName) }
            if (check.isFailure) {
                errors += check.exceptionOrNull()?.message ?: "Target already exists: ${item.step.newName}"
                val unrecovered = rollbackStaged(staged, errors)
                return buildFailureResult(
                    skippedCount = skippedCount,
                    totalSteps = steps.size,
                    unrecoveredEntries = unrecovered,
                    errors = errors,
                )
            }
        }

        // Phase 2: move all temporary names to final target names (strictly non-overwriting)
        val completed = mutableListOf<CompletedStep>()
        val remaining = staged.toMutableList()
        for (item in staged) {
            val finalResult = fileHelper.rename(
                uri = item.tempUri,
                newName = item.step.newName,
                scanMedia = false,
                allowOverwrite = false,
            )
            if (finalResult.isSuccess) {
                remaining.remove(item)
                completed += CompletedStep(
                    step = item.step,
                    finalUri = finalResult.getOrThrow(),
                )
            } else {
                errors += "${item.step.oldName} -> ${item.step.newName}: ${finalResult.exceptionOrNull()?.message ?: "rename failed"}"
                val unrecovered = mutableListOf<BatchRenameAppliedEntry>()
                unrecovered += rollbackCompleted(completed, token, errors)
                unrecovered += rollbackStaged(remaining, errors)
                return buildFailureResult(
                    skippedCount = skippedCount,
                    totalSteps = steps.size,
                    unrecoveredEntries = unrecovered,
                    errors = errors,
                )
            }
        }

        // Batch notify MediaStore for all local file:// paths (old and new)
        val mediaPaths = buildList {
            for (c in completed) {
                if (c.step.originalUri.scheme == "file") {
                    c.step.originalUri.path?.let(::add)
                }
                if (c.finalUri.scheme == "file") {
                    c.finalUri.path?.let(::add)
                }
            }
        }
        fileHelper.scanMediaPaths(mediaPaths)

        val entries = completed.map {
            BatchRenameAppliedEntry(
                oldUri = it.step.originalUri.toString(),
                newUri = it.finalUri.toString(),
                oldName = it.step.oldName,
                newName = it.step.newName,
            )
        }

        return BatchRenameExecutionResult(
            batchId = UUID.randomUUID().toString(),
            renamedCount = entries.size,
            skippedCount = skippedCount,
            failedCount = 0,
            entries = entries,
            errors = emptyList(),
        )
    }

    private fun buildFailureResult(
        skippedCount: Int,
        totalSteps: Int,
        unrecoveredEntries: List<BatchRenameAppliedEntry>,
        errors: List<String>,
    ): BatchRenameExecutionResult {
        if (unrecoveredEntries.isNotEmpty()) {
            val mediaPaths = unrecoveredEntries.flatMap { entry ->
                listOfNotNull(
                    entry.oldUri.toUri().takeIf { it.scheme == "file" }?.path,
                    entry.newUri.toUri().takeIf { it.scheme == "file" }?.path,
                )
            }
            fileHelper.scanMediaPaths(mediaPaths)
        }
        return BatchRenameExecutionResult(
            batchId = if (unrecoveredEntries.isNotEmpty()) UUID.randomUUID().toString() else null,
            renamedCount = unrecoveredEntries.size,
            skippedCount = skippedCount,
            failedCount = totalSteps,
            entries = unrecoveredEntries,
            errors = errors,
        )
    }

    /**
     * Rolls back staged items back to their original names.
     * Returns any items that failed to roll back so callers never silently lose track of temp files.
     */
    private suspend fun rollbackStaged(
        staged: List<StagedStep>,
        errors: MutableList<String>,
    ): List<BatchRenameAppliedEntry> {
        val unrecovered = mutableListOf<BatchRenameAppliedEntry>()
        for (item in staged.asReversed()) {
            val rb = fileHelper.rename(
                uri = item.tempUri,
                newName = item.step.oldName,
                scanMedia = false,
                allowOverwrite = false,
            )
            if (rb.isFailure) {
                errors += "Rollback failed for ${item.tempName} -> ${item.step.oldName}: ${rb.exceptionOrNull()?.message ?: "unknown error"}"
                unrecovered += BatchRenameAppliedEntry(
                    oldUri = item.step.originalUri.toString(),
                    newUri = item.tempUri.toString(),
                    oldName = item.step.oldName,
                    newName = item.tempName,
                )
            }
        }
        return unrecovered
    }

    /**
     * Rolls back already-completed Phase 2 items via two-phase reverse staging.
     * Returns any items that could not be restored to their original name.
     */
    private suspend fun rollbackCompleted(
        completed: List<CompletedStep>,
        token: String,
        errors: MutableList<String>,
    ): List<BatchRenameAppliedEntry> {
        val unrecovered = mutableListOf<BatchRenameAppliedEntry>()
        val reStaged = mutableListOf<Triple<CompletedStep, Uri, String>>()

        for ((index, item) in completed.withIndex()) {
            val rbTempName = ".onebox_rb_${token}_$index"
            val tempRes = fileHelper.rename(
                uri = item.finalUri,
                newName = rbTempName,
                scanMedia = false,
                allowOverwrite = false,
            )
            if (tempRes.isSuccess) {
                reStaged += Triple(item, tempRes.getOrThrow(), rbTempName)
            } else {
                errors += "Rollback staging failed for ${item.step.newName}: ${tempRes.exceptionOrNull()?.message ?: "unknown error"}"
                unrecovered += BatchRenameAppliedEntry(
                    oldUri = item.step.originalUri.toString(),
                    newUri = item.finalUri.toString(),
                    oldName = item.step.oldName,
                    newName = item.step.newName,
                )
            }
        }

        for ((item, tempUri, rbTempName) in reStaged.asReversed()) {
            val restoreRes = fileHelper.rename(
                uri = tempUri,
                newName = item.step.oldName,
                scanMedia = false,
                allowOverwrite = false,
            )
            if (restoreRes.isFailure) {
                errors += "Rollback restore failed for $rbTempName -> ${item.step.oldName}: ${restoreRes.exceptionOrNull()?.message ?: "unknown error"}"
                unrecovered += BatchRenameAppliedEntry(
                    oldUri = item.step.originalUri.toString(),
                    newUri = tempUri.toString(),
                    oldName = item.step.oldName,
                    newName = rbTempName,
                )
            }
        }
        return unrecovered
    }

    private data class RenameStep(
        val originalUri: Uri,
        val oldName: String,
        val newName: String,
    )

    private data class StagedStep(
        val step: RenameStep,
        val tempUri: Uri,
        val tempName: String,
    )

    private data class CompletedStep(
        val step: RenameStep,
        val finalUri: Uri,
    )

    private companion object {
        private const val MAX_HISTORY = 20
    }
}
