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

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

/**
 * Pure Kotlin batch rename rule engine with dry-run preview,
 * case-insensitive conflict detection, and safe regex/wildcard replacement.
 */
object BatchRenameEngine {

    private const val MAX_PATTERN_LENGTH = 256
    private const val MAX_FILENAME_LENGTH = 255
    private val INVALID_FILENAME_CHARS = charArrayOf('/', '\\', '\u0000')
    private val INDEX_FORMAT_REGEX = Regex("\\{index(?::0?(\\d+)d)?\\}")
    private val DATE_FORMAT_REGEX = Regex("\\{date(?::([^}]+))?\\}")

    fun plan(
        sources: List<BatchRenameSource>,
        rule: BatchRenameRule,
        existingDirectoryNames: Set<String> = emptySet(),
        excludedIds: Set<String> = emptySet(),
    ): BatchRenamePlan {
        if (sources.isEmpty()) {
            return BatchRenamePlan(
                items = emptyList(),
                changedCount = 0,
                unchangedCount = 0,
                conflictCount = 0,
                invalidCount = 0,
                skippedCount = 0,
            )
        }

        val compiledPatternResult = compilePattern(rule)
        if (compiledPatternResult.error != null) {
            return errorPlan(sources, excludedIds, compiledPatternResult.error)
        }

        val participatingIds = sources.filter { it.id !in excludedIds }.mapTo(mutableSetOf()) { it.id }
        val participatingOldNamesLower = sources
            .filter { it.id in participatingIds }
            .mapTo(mutableSetOf()) { it.name.lowercase(Locale.ROOT) }

        val fixedExistingLower = existingDirectoryNames
            .mapTo(mutableSetOf()) { it.lowercase(Locale.ROOT) }
            .apply { removeAll(participatingOldNamesLower) }

        // First pass: generate raw target names (fail fast if regex replacement syntax is invalid)
        val rawTargets = mutableListOf<RawProposal>()
        var sequenceCounter = rule.sequenceStart
        val safeStep = rule.sequenceStep.takeIf { it != 0 } ?: 1
        val safePadding = rule.sequencePadding.coerceIn(1, 8)

        for (source in sources) {
            val included = source.id in participatingIds
            if (!included) {
                rawTargets += RawProposal(source, source.name, included = false)
                continue
            }

            val proposedResult = computeProposedName(
                source = source,
                rule = rule,
                compiledRegex = compiledPatternResult.pattern,
                sequenceNumber = sequenceCounter,
                sequencePadding = safePadding,
            )
            if (proposedResult.error != null) {
                return errorPlan(sources, excludedIds, proposedResult.error)
            }
            sequenceCounter += safeStep
            rawTargets += RawProposal(source, proposedResult.name, included = true)
        }

        // Second pass: validate names and detect/resolve conflicts (case-insensitive for Android FUSE/exFAT)
        val occupiedLower = HashSet<String>(fixedExistingLower)
        val previewItems = mutableListOf<BatchRenamePreviewItem>()

        val proposedLowerCounts = HashMap<String, Int>()
        for (proposal in rawTargets) {
            if (!proposal.included) {
                occupiedLower += proposal.source.name.lowercase(Locale.ROOT)
                continue
            }
            if (isValidFileName(proposal.proposedName)) {
                val key = proposal.proposedName.lowercase(Locale.ROOT)
                proposedLowerCounts[key] = (proposedLowerCounts[key] ?: 0) + 1
            }
        }

        var changedCount = 0
        var unchangedCount = 0
        var conflictCount = 0
        var invalidCount = 0
        var skippedCount = 0

        for (proposal in rawTargets) {
            val src = proposal.source
            if (!proposal.included) {
                skippedCount++
                previewItems += BatchRenamePreviewItem(
                    id = src.id,
                    oldName = src.name,
                    newName = src.name,
                    isDirectory = src.isDirectory,
                    status = RenameItemStatus.SKIPPED,
                    included = false,
                )
                continue
            }

            val targetName = proposal.proposedName
            if (!isValidFileName(targetName)) {
                invalidCount++
                occupiedLower += src.name.lowercase(Locale.ROOT)
                previewItems += BatchRenamePreviewItem(
                    id = src.id,
                    oldName = src.name,
                    newName = targetName,
                    isDirectory = src.isDirectory,
                    status = RenameItemStatus.INVALID_NAME,
                    conflictReasonType = ConflictReason.INVALID_NAME,
                    conflictReason = "Invalid file name",
                    included = true,
                )
                continue
            }

            if (targetName == src.name) {
                unchangedCount++
                occupiedLower += src.name.lowercase(Locale.ROOT)
                previewItems += BatchRenamePreviewItem(
                    id = src.id,
                    oldName = src.name,
                    newName = targetName,
                    isDirectory = src.isDirectory,
                    status = RenameItemStatus.UNCHANGED,
                    included = true,
                )
                continue
            }

            val targetKey = targetName.lowercase(Locale.ROOT)
            val collidesWithExisting = targetKey in fixedExistingLower
            val collidesInBatch = (proposedLowerCounts[targetKey] ?: 0) > 1
            val collidesWithOccupied = targetKey in occupiedLower

            if (!collidesWithExisting && !collidesInBatch && !collidesWithOccupied) {
                occupiedLower += targetKey
                changedCount++
                previewItems += BatchRenamePreviewItem(
                    id = src.id,
                    oldName = src.name,
                    newName = targetName,
                    isDirectory = src.isDirectory,
                    status = RenameItemStatus.READY,
                    included = true,
                )
            } else {
                when (rule.conflictPolicy) {
                    ConflictPolicy.BLOCK -> {
                        conflictCount++
                        val reasonType = if (collidesWithExisting) {
                            ConflictReason.TARGET_EXISTS_IN_FOLDER
                        } else {
                            ConflictReason.DUPLICATE_IN_BATCH
                        }
                        val reason = if (collidesWithExisting) {
                            "Target already exists in folder"
                        } else {
                            "Duplicate target name in batch"
                        }
                        previewItems += BatchRenamePreviewItem(
                            id = src.id,
                            oldName = src.name,
                            newName = targetName,
                            isDirectory = src.isDirectory,
                            status = RenameItemStatus.CONFLICT,
                            conflictReasonType = reasonType,
                            conflictReason = reason,
                            included = true,
                        )
                    }

                    ConflictPolicy.SKIP -> {
                        skippedCount++
                        occupiedLower += src.name.lowercase(Locale.ROOT)
                        previewItems += BatchRenamePreviewItem(
                            id = src.id,
                            oldName = src.name,
                            newName = src.name,
                            isDirectory = src.isDirectory,
                            status = RenameItemStatus.SKIPPED,
                            conflictReasonType = ConflictReason.SKIPPED_CONFLICT,
                            conflictReason = "Skipped due to name conflict",
                            included = true,
                        )
                    }

                    ConflictPolicy.AUTO_NUMBER -> {
                        val resolved = resolveAutoNumber(targetName, src.isDirectory, occupiedLower)
                        occupiedLower += resolved.lowercase(Locale.ROOT)
                        if (resolved == src.name) {
                            unchangedCount++
                            previewItems += BatchRenamePreviewItem(
                                id = src.id,
                                oldName = src.name,
                                newName = resolved,
                                isDirectory = src.isDirectory,
                                status = RenameItemStatus.UNCHANGED,
                                included = true,
                            )
                        } else {
                            changedCount++
                            previewItems += BatchRenamePreviewItem(
                                id = src.id,
                                oldName = src.name,
                                newName = resolved,
                                isDirectory = src.isDirectory,
                                status = RenameItemStatus.READY,
                                included = true,
                            )
                        }
                    }
                }
            }
        }

        return BatchRenamePlan(
            items = previewItems,
            changedCount = changedCount,
            unchangedCount = unchangedCount,
            conflictCount = conflictCount,
            invalidCount = invalidCount,
            skippedCount = skippedCount,
        )
    }

    private fun errorPlan(
        sources: List<BatchRenameSource>,
        excludedIds: Set<String>,
        error: String,
    ): BatchRenamePlan {
        return BatchRenamePlan(
            items = sources.map { src ->
                BatchRenamePreviewItem(
                    id = src.id,
                    oldName = src.name,
                    newName = src.name,
                    isDirectory = src.isDirectory,
                    status = RenameItemStatus.UNCHANGED,
                    included = src.id !in excludedIds,
                )
            },
            changedCount = 0,
            unchangedCount = sources.size,
            conflictCount = 0,
            invalidCount = 0,
            skippedCount = 0,
            patternError = error,
        )
    }

    fun globToRegex(glob: String): String {
        val sb = StringBuilder()
        for (ch in glob) {
            when (ch) {
                '*' -> sb.append(".*")
                '?' -> sb.append(".")
                '.', '(', ')', '+', '|', '^', '$', '@', '%', '{', '}', '[', ']', '\\' -> {
                    sb.append('\\').append(ch)
                }
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun compilePattern(rule: BatchRenameRule): CompiledPatternResult {
        if (rule.findPattern.isEmpty()) return CompiledPatternResult(null, null)
        if (rule.findPattern.length > MAX_PATTERN_LENGTH) {
            return CompiledPatternResult(null, "Pattern too long (max $MAX_PATTERN_LENGTH chars)")
        }
        val flags = if (rule.caseSensitive) 0 else Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE
        return when (rule.matchMode) {
            MatchMode.LITERAL -> CompiledPatternResult(
                pattern = Pattern.compile(Pattern.quote(rule.findPattern), flags),
                error = null,
            )

            MatchMode.WILDCARD -> runCatching {
                CompiledPatternResult(
                    pattern = Pattern.compile(globToRegex(rule.findPattern), flags),
                    error = null,
                )
            }.getOrElse { CompiledPatternResult(null, it.message ?: "Invalid wildcard pattern") }

            MatchMode.REGEX -> runCatching {
                CompiledPatternResult(
                    pattern = Pattern.compile(rule.findPattern, flags),
                    error = null,
                )
            }.getOrElse { CompiledPatternResult(null, it.message ?: "Invalid regex pattern") }
        }
    }

    private fun computeProposedName(
        source: BatchRenameSource,
        rule: BatchRenameRule,
        compiledRegex: Pattern?,
        sequenceNumber: Int,
        sequencePadding: Int,
    ): ProposedNameResult {
        val (origStem, origExt) = splitStemAndExtension(source.name, source.isDirectory)

        var stem = if (rule.template.isNotBlank()) {
            applyTemplate(
                template = rule.template,
                origStem = origStem,
                origExt = origExt,
                sequenceNumber = sequenceNumber,
                sequencePadding = sequencePadding,
                lastModifiedMillis = source.lastModifiedMillis,
            )
        } else {
            var working = origStem

            // 1. Find & replace (literal / wildcard / regex)
            if (compiledRegex != null) {
                val matcher = compiledRegex.matcher(working)
                working = try {
                    if (rule.matchMode == MatchMode.REGEX) {
                        matcher.replaceAll(rule.replaceWith)
                    } else {
                        matcher.replaceAll(java.util.regex.Matcher.quoteReplacement(rule.replaceWith))
                    }
                } catch (e: RuntimeException) {
                    return ProposedNameResult(
                        name = source.name,
                        error = e.message ?: "Invalid regex replacement syntax",
                    )
                }
            }

            // 2. Prefix & suffix
            if (rule.prefix.isNotEmpty() || rule.suffix.isNotEmpty()) {
                working = "${rule.prefix}$working${rule.suffix}"
            }

            // 3. Sequence numbering
            if (rule.useSequence) {
                val formattedIndex = sequenceNumber.toString().padStart(sequencePadding, '0')
                working = when (rule.sequencePosition) {
                    SequencePosition.PREFIX -> "$formattedIndex${rule.sequenceSeparator}$working"
                    SequencePosition.SUFFIX -> "$working${rule.sequenceSeparator}$formattedIndex"
                    SequencePosition.REPLACE_NAME -> {
                        val base = rule.prefix.ifEmpty { "" }
                        if (base.isNotEmpty()) {
                            "$base${rule.sequenceSeparator}$formattedIndex${rule.suffix}"
                        } else {
                            formattedIndex
                        }
                    }
                }
            }
            working
        }

        // 4. Case transform on stem
        stem = when (rule.caseTransform) {
            CaseTransform.NONE -> stem
            CaseTransform.LOWERCASE -> stem.lowercase(Locale.getDefault())
            CaseTransform.UPPERCASE -> stem.uppercase(Locale.getDefault())
            CaseTransform.TITLE_CASE -> toTitleCase(stem)
        }

        // 5. Extension handling (files only)
        val ext = if (source.isDirectory) {
            ""
        } else {
            when (rule.extensionMode) {
                ExtensionMode.KEEP -> origExt
                ExtensionMode.LOWERCASE -> origExt.lowercase(Locale.ROOT)
                ExtensionMode.UPPERCASE -> origExt.uppercase(Locale.ROOT)
                ExtensionMode.REPLACE -> rule.newExtension.trim().trimStart('.')
            }
        }

        return ProposedNameResult(if (ext.isEmpty()) stem else "$stem.$ext", error = null)
    }

    private fun applyTemplate(
        template: String,
        origStem: String,
        origExt: String,
        sequenceNumber: Int,
        sequencePadding: Int,
        lastModifiedMillis: Long,
    ): String {
        var result = template
            .replace("{name}", origStem)
            .replace("{ext}", origExt)

        result = INDEX_FORMAT_REGEX.replace(result) { match ->
            val pad = match.groupValues[1].toIntOrNull()?.coerceIn(1, 8) ?: sequencePadding
            sequenceNumber.toString().padStart(pad, '0')
        }

        result = DATE_FORMAT_REGEX.replace(result) { match ->
            val pattern = match.groupValues[1].ifBlank { "yyyyMMdd" }
            val date = Date(if (lastModifiedMillis > 0L) lastModifiedMillis else System.currentTimeMillis())
            runCatching { SimpleDateFormat(pattern, Locale.US).format(date) }.getOrDefault("")
        }

        return result
    }

    private fun splitStemAndExtension(name: String, isDirectory: Boolean): Pair<String, String> {
        if (isDirectory) return name to ""
        val dotIndex = name.lastIndexOf('.')
        if (dotIndex <= 0 || dotIndex == name.lastIndex) return name to ""
        return name.substring(0, dotIndex) to name.substring(dotIndex + 1)
    }

    private fun isValidFileName(name: String): Boolean {
        if (name.isBlank() || name == "." || name == "..") return false
        if (name.length > MAX_FILENAME_LENGTH) return false
        return name.none { it in INVALID_FILENAME_CHARS }
    }

    private fun resolveAutoNumber(
        targetName: String,
        isDirectory: Boolean,
        occupiedLower: Set<String>,
    ): String {
        if (targetName.lowercase(Locale.ROOT) !in occupiedLower) return targetName
        val (stem, ext) = splitStemAndExtension(targetName, isDirectory)
        var counter = 1
        while (true) {
            val candidate = if (ext.isEmpty()) "$stem ($counter)" else "$stem ($counter).$ext"
            if (candidate.lowercase(Locale.ROOT) !in occupiedLower) return candidate
            counter++
        }
    }

    private fun toTitleCase(input: String): String {
        val sb = StringBuilder(input.length)
        var capitalizeNext = true
        for (ch in input) {
            if (ch.isWhitespace() || ch == '_' || ch == '-') {
                sb.append(ch)
                capitalizeNext = true
            } else if (capitalizeNext) {
                sb.append(ch.titlecaseChar())
                capitalizeNext = false
            } else {
                sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }

    private data class CompiledPatternResult(
        val pattern: Pattern?,
        val error: String?,
    )

    private data class ProposedNameResult(
        val name: String,
        val error: String?,
    )

    private data class RawProposal(
        val source: BatchRenameSource,
        val proposedName: String,
        val included: Boolean,
    )
}
