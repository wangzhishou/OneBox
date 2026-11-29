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

package com.wanbaohe.ai.agent.tool.builtin

import com.shifenmiao.ai.R
import com.shifenmiao.ai.agent.tool.AgentTool
import com.shifenmiao.ai.agent.tool.AgentToolResult
import com.shifenmiao.ai.agent.tool.AgentToolTextProvider
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.ai.ToolParameterProperty
import com.shifenmiao.model.ai.ToolParameters
import com.shifenmiao.model.ai.tool.ToolCategory
import com.shifenmiao.model.ai.tool.ToolRiskLevel
import com.shifenmiao.model.file.AgentBatchRenameData
import com.shifenmiao.model.file.AgentBatchRenameParams
import com.shifenmiao.model.file.AgentFileOperationResult
import com.shifenmiao.model.file.AgentFileService
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import javax.inject.Inject

/**
 * AI Agent tool for rule-based batch file renaming with preview, conflict detection, and undo.
 */
class BatchRenameFilesTool @Inject constructor(
    private val agentFileService: AgentFileService,
    private val textProvider: AgentToolTextProvider,
) : AgentTool {

    override val name: String = "batch_rename_files"

    override val description: String = textProvider.raw(R.raw.agent_tool_description_batch_rename_files)

    override val title: String = textProvider.string(R.string.agent_tool_batch_rename_title)

    override val summary: String = textProvider.string(R.string.agent_tool_batch_rename_summary)

    override val category: ToolCategory = ToolCategory.FILE

    override val keywords: List<String> = textProvider.array(R.array.agent_tool_batch_rename_keywords)

    override val examples: List<String> = textProvider.array(R.array.agent_tool_batch_rename_examples)

    override val riskLevel: ToolRiskLevel = ToolRiskLevel.DANGEROUS

    override val requiresConfirmation: Boolean = true

    override val parametersSchema: ToolParameters = ToolParameters(
        type = "object",
        properties = mapOf(
            "action" to ToolParameterProperty(
                type = "string",
                description = "Operation mode: preview (dry-run list & conflict check), execute (apply rename), or undo (revert a batch).",
                enum = listOf("preview", "execute", "undo")
            ),
            "directory_uri" to ToolParameterProperty(
                type = "string",
                description = "Target folder path or URI to batch rename files in."
            ),
            "file_uris" to ToolParameterProperty(
                type = "array",
                description = "Optional explicit list of file paths/URIs to rename instead of the whole directory.",
                items = ToolParameterProperty(type = "string")
            ),
            "glob_pattern" to ToolParameterProperty(
                type = "string",
                description = "Optional wildcard filter when scanning directory_uri, e.g. '*.jpg' or 'IMG_*'."
            ),
            "include_directories" to ToolParameterProperty(
                type = "boolean",
                description = "Whether to include subdirectories when scanning directory_uri (default false)."
            ),
            "sort_by" to ToolParameterProperty(
                type = "string",
                description = "Order of files for sequence numbering: name (default), date, or size.",
                enum = listOf("name", "date", "size")
            ),
            "find_pattern" to ToolParameterProperty(
                type = "string",
                description = "Text, wildcard, or regex pattern to match inside the file stem."
            ),
            "replace_with" to ToolParameterProperty(
                type = "string",
                description = "Replacement string (supports $1/$2 capture groups in regex mode)."
            ),
            "match_mode" to ToolParameterProperty(
                type = "string",
                description = "Pattern matching mode: literal (default), wildcard, or regex.",
                enum = listOf("literal", "wildcard", "regex")
            ),
            "case_sensitive" to ToolParameterProperty(
                type = "boolean",
                description = "Whether find_pattern matching is case-sensitive (default false)."
            ),
            "prefix" to ToolParameterProperty(
                type = "string",
                description = "Prefix to prepend to each file stem."
            ),
            "suffix" to ToolParameterProperty(
                type = "string",
                description = "Suffix to append to each file stem (before extension)."
            ),
            "use_sequence" to ToolParameterProperty(
                type = "boolean",
                description = "Enable sequential numbering (e.g. IMG_001, IMG_002)."
            ),
            "sequence_start" to ToolParameterProperty(
                type = "integer",
                description = "Starting number for sequence (default 1)."
            ),
            "sequence_step" to ToolParameterProperty(
                type = "integer",
                description = "Step increment for sequence (default 1)."
            ),
            "sequence_padding" to ToolParameterProperty(
                type = "integer",
                description = "Zero-padding width for sequence numbers (default 3 -> 001)."
            ),
            "sequence_position" to ToolParameterProperty(
                type = "string",
                description = "Where to place sequence number: suffix (default), prefix, or replace_name.",
                enum = listOf("suffix", "prefix", "replace_name")
            ),
            "sequence_separator" to ToolParameterProperty(
                type = "string",
                description = "Separator between name and sequence number (default '_')."
            ),
            "template" to ToolParameterProperty(
                type = "string",
                description = "Optional naming template supporting {name}, {ext}, {index}, {index:03d}, {date:yyyyMMdd}."
            ),
            "extension_mode" to ToolParameterProperty(
                type = "string",
                description = "Extension rule: keep (default), replace, lowercase, or uppercase.",
                enum = listOf("keep", "replace", "lowercase", "uppercase")
            ),
            "new_extension" to ToolParameterProperty(
                type = "string",
                description = "New extension when extension_mode is replace (e.g. 'jpg')."
            ),
            "case_transform" to ToolParameterProperty(
                type = "string",
                description = "Case transformation on file stem: none (default), lowercase, uppercase, or title_case.",
                enum = listOf("none", "lowercase", "uppercase", "title_case")
            ),
            "conflict_policy" to ToolParameterProperty(
                type = "string",
                description = "How to handle name collisions: block (default), auto_number, or skip.",
                enum = listOf("block", "auto_number", "skip")
            ),
            "batch_id" to ToolParameterProperty(
                type = "string",
                description = "Optional transaction batch_id for action='undo' (defaults to latest batch)."
            )
        ),
        required = listOf("action")
    )

    override suspend fun execute(arguments: String): AgentToolResult {
        return try {
            val params = if (arguments.isBlank()) BatchRenameToolParams() else {
                AppJson.decodeFromString<BatchRenameToolParams>(arguments)
            }
            val action = params.action?.trim()?.lowercase().orEmpty()
            if (action !in setOf("preview", "execute", "undo")) {
                return AgentToolResult(
                    content = textProvider.string(R.string.agent_tool_manage_files_invalid_action, action),
                    isError = true,
                )
            }

            val result = agentFileService.batchRenameFiles(
                AgentBatchRenameParams(
                    action = action,
                    directoryUri = params.directory_uri,
                    fileUris = params.file_uris,
                    globPattern = params.glob_pattern,
                    includeDirectories = params.include_directories ?: false,
                    sortBy = params.sort_by ?: "name",
                    findPattern = params.find_pattern.orEmpty(),
                    replaceWith = params.replace_with.orEmpty(),
                    matchMode = params.match_mode ?: "literal",
                    caseSensitive = params.case_sensitive ?: false,
                    prefix = params.prefix.orEmpty(),
                    suffix = params.suffix.orEmpty(),
                    useSequence = params.use_sequence ?: false,
                    sequenceStart = params.sequence_start ?: 1,
                    sequenceStep = params.sequence_step ?: 1,
                    sequencePadding = params.sequence_padding ?: 3,
                    sequencePosition = params.sequence_position ?: "suffix",
                    sequenceSeparator = params.sequence_separator ?: "_",
                    template = params.template.orEmpty(),
                    extensionMode = params.extension_mode ?: "keep",
                    newExtension = params.new_extension.orEmpty(),
                    caseTransform = params.case_transform ?: "none",
                    conflictPolicy = params.conflict_policy ?: "block",
                    batchId = params.batch_id,
                )
            )

            when (result) {
                is AgentFileOperationResult.Success -> {
                    val data = result.data
                    AgentToolResult(
                        content = AppJson.encodeToString(
                            BatchRenameToolResponse(
                                data = data,
                                deeplink = data.directoryUri?.let { "dir://$it" },
                            )
                        ),
                        isError = !data.success,
                    )
                }

                is AgentFileOperationResult.Error -> {
                    AgentToolResult(
                        content = textProvider.string(R.string.agent_tool_manage_files_failed, result.message),
                        isError = true,
                    )
                }
            }
        } catch (e: Exception) {
            AgentToolResult(
                content = textProvider.string(
                    R.string.agent_tool_manage_files_failed,
                    e.message ?: textProvider.string(R.string.agent_tool_unknown_error)
                ),
                isError = true,
            )
        }
    }
}

@Serializable
private data class BatchRenameToolParams(
    val action: String? = null,
    val directory_uri: String? = null,
    val file_uris: List<String>? = null,
    val glob_pattern: String? = null,
    val include_directories: Boolean? = null,
    val sort_by: String? = null,
    val find_pattern: String? = null,
    val replace_with: String? = null,
    val match_mode: String? = null,
    val case_sensitive: Boolean? = null,
    val prefix: String? = null,
    val suffix: String? = null,
    val use_sequence: Boolean? = null,
    val sequence_start: Int? = null,
    val sequence_step: Int? = null,
    val sequence_padding: Int? = null,
    val sequence_position: String? = null,
    val sequence_separator: String? = null,
    val template: String? = null,
    val extension_mode: String? = null,
    val new_extension: String? = null,
    val case_transform: String? = null,
    val conflict_policy: String? = null,
    val batch_id: String? = null,
)

@Serializable
private data class BatchRenameToolResponse(
    val data: AgentBatchRenameData,
    val deeplink: String?,
)
