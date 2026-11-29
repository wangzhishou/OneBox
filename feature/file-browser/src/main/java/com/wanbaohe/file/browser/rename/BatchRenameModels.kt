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

enum class MatchMode {
    LITERAL,
    WILDCARD,
    REGEX,
}

enum class SequencePosition {
    SUFFIX,
    PREFIX,
    REPLACE_NAME,
}

enum class ExtensionMode {
    KEEP,
    REPLACE,
    LOWERCASE,
    UPPERCASE,
}

enum class CaseTransform {
    NONE,
    LOWERCASE,
    UPPERCASE,
    TITLE_CASE,
}

enum class ConflictPolicy {
    BLOCK,
    AUTO_NUMBER,
    SKIP,
}

enum class RenameItemStatus {
    READY,
    UNCHANGED,
    CONFLICT,
    INVALID_NAME,
    SKIPPED,
}

enum class ConflictReason {
    NONE,
    TARGET_EXISTS_IN_FOLDER,
    DUPLICATE_IN_BATCH,
    INVALID_NAME,
    SKIPPED_CONFLICT,
}

data class BatchRenameRule(
    val findPattern: String = "",
    val replaceWith: String = "",
    val matchMode: MatchMode = MatchMode.LITERAL,
    val caseSensitive: Boolean = false,
    val prefix: String = "",
    val suffix: String = "",
    val useSequence: Boolean = false,
    val sequenceStart: Int = 1,
    val sequenceStep: Int = 1,
    val sequencePadding: Int = 3,
    val sequencePosition: SequencePosition = SequencePosition.SUFFIX,
    val sequenceSeparator: String = "_",
    val template: String = "",
    val extensionMode: ExtensionMode = ExtensionMode.KEEP,
    val newExtension: String = "",
    val caseTransform: CaseTransform = CaseTransform.NONE,
    val conflictPolicy: ConflictPolicy = ConflictPolicy.BLOCK,
)

data class BatchRenameSource(
    val id: String,
    val name: String,
    val isDirectory: Boolean = false,
    val lastModifiedMillis: Long = 0L,
)

data class BatchRenamePreviewItem(
    val id: String,
    val oldName: String,
    val newName: String,
    val isDirectory: Boolean,
    val status: RenameItemStatus,
    val conflictReasonType: ConflictReason = ConflictReason.NONE,
    val conflictReason: String? = null,
    val included: Boolean = true,
)

data class BatchRenamePlan(
    val items: List<BatchRenamePreviewItem>,
    val changedCount: Int,
    val unchangedCount: Int,
    val conflictCount: Int,
    val invalidCount: Int,
    val skippedCount: Int,
    val patternError: String? = null,
) {
    val canExecute: Boolean
        get() = patternError == null && conflictCount == 0 && invalidCount == 0 && changedCount > 0
}

data class BatchRenameAppliedEntry(
    val oldUri: String,
    val newUri: String,
    val oldName: String,
    val newName: String,
)

data class BatchRenameTransaction(
    val batchId: String,
    val timestampMillis: Long,
    val entries: List<BatchRenameAppliedEntry>,
)

data class BatchRenameExecutionResult(
    val batchId: String?,
    val renamedCount: Int,
    val skippedCount: Int,
    val failedCount: Int,
    val entries: List<BatchRenameAppliedEntry>,
    val errors: List<String>,
)
