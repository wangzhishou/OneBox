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

package com.wanbaohe.file.browser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.widget.buttons.TaskCheckbox
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.file.browser.R
import com.wanbaohe.file.browser.model.FileItem
import com.wanbaohe.file.browser.rename.BatchRenamePlan
import com.wanbaohe.file.browser.rename.BatchRenamePreviewItem
import com.wanbaohe.file.browser.rename.BatchRenameRule
import com.wanbaohe.file.browser.rename.ConflictPolicy
import com.wanbaohe.file.browser.rename.ConflictReason
import com.wanbaohe.file.browser.rename.ExtensionMode
import com.wanbaohe.file.browser.rename.MatchMode
import com.wanbaohe.file.browser.rename.RenameItemStatus
import com.wanbaohe.file.browser.rename.SequencePosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class BatchRenameTab { RULES, PREVIEW }

@Composable
fun BatchRenameDialog(
    targetItems: List<FileItem>,
    buildPlan: (BatchRenameRule, Set<String>) -> BatchRenamePlan,
    onConfirm: (BatchRenamePlan) -> Unit,
    onDismiss: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(BatchRenameTab.RULES) }
    var rule by remember { mutableStateOf(BatchRenameRule()) }
    var excludedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var seqStartText by remember { mutableStateOf("1") }
    var seqStepText by remember { mutableStateOf("1") }
    var seqPadText by remember { mutableStateOf("3") }

    var plan by remember(targetItems) {
        mutableStateOf(
            BatchRenamePlan(
                items = emptyList(),
                changedCount = 0,
                unchangedCount = targetItems.size,
                conflictCount = 0,
                invalidCount = 0,
                skippedCount = 0,
            )
        )
    }
    var plannedRule by remember(targetItems) { mutableStateOf<BatchRenameRule?>(null) }
    var plannedExcluded by remember(targetItems) { mutableStateOf<Set<String>?>(null) }
    var isPlanning by remember(targetItems) { mutableStateOf(true) }

    val isPlanFresh = !isPlanning && plannedRule == rule && plannedExcluded == excludedIds

    LaunchedEffect(targetItems, rule, excludedIds) {
        isPlanning = true
        val requestedRule = rule
        val requestedExcluded = excludedIds
        delay(50)
        val computed = withContext(Dispatchers.Default) {
            buildPlan(requestedRule, requestedExcluded)
        }
        plan = computed
        plannedRule = requestedRule
        plannedExcluded = requestedExcluded
        isPlanning = false
    }

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.batch_rename_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.batch_rename_summary_short, plan.changedCount, targetItems.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassFilterChip(
                        selected = activeTab == BatchRenameTab.RULES,
                        onClick = { activeTab = BatchRenameTab.RULES },
                        label = { Text(stringResource(R.string.batch_rename_tab_rules)) },
                        style = GlassStyle.Thin,
                        glassBorderWidth = 0.dp,
                    )
                    GlassFilterChip(
                        selected = activeTab == BatchRenameTab.PREVIEW,
                        onClick = { activeTab = BatchRenameTab.PREVIEW },
                        label = {
                            Text(
                                stringResource(
                                    R.string.batch_rename_tab_preview_count,
                                    plan.changedCount
                                )
                            )
                        },
                        style = GlassStyle.Thin,
                        glassBorderWidth = 0.dp,
                    )
                }

                if (plan.patternError != null) {
                    Text(
                        text = stringResource(R.string.batch_rename_pattern_error, plan.patternError.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (plan.conflictCount > 0 || plan.invalidCount > 0) {
                    Text(
                        text = stringResource(
                            R.string.batch_rename_conflict_banner,
                            plan.conflictCount + plan.invalidCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                when (activeTab) {
                    BatchRenameTab.RULES -> {
                        BatchRenameRulesForm(
                            rule = rule,
                            onRuleChange = { rule = it },
                            seqStartText = seqStartText,
                            onSeqStartChange = { txt ->
                                seqStartText = txt
                                txt.toIntOrNull()?.let { rule = rule.copy(sequenceStart = it) }
                            },
                            seqStepText = seqStepText,
                            onSeqStepChange = { txt ->
                                seqStepText = txt
                                txt.toIntOrNull()?.takeIf { it != 0 }?.let {
                                    rule = rule.copy(sequenceStep = it)
                                }
                            },
                            seqPadText = seqPadText,
                            onSeqPadChange = { txt ->
                                seqPadText = txt
                                txt.toIntOrNull()?.let {
                                    rule = rule.copy(sequencePadding = it.coerceIn(1, 8))
                                }
                            },
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }

                    BatchRenameTab.PREVIEW -> {
                        BatchRenamePreviewList(
                            items = plan.items,
                            onToggleInclude = { id ->
                                excludedIds = if (id in excludedIds) excludedIds - id else excludedIds + id
                            },
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.batch_rename_apply, plan.changedCount),
                enabled = isPlanFresh && plan.canExecute,
                onClick = {
                    val freshNow = !isPlanning && plannedRule == rule && plannedExcluded == excludedIds
                    if (freshNow && plan.canExecute) {
                        onConfirm(plan)
                    }
                }
            )
        },
        dismissButton = {
            CancelButton(
                text = stringResource(R.string.dialog_cancel),
                onClick = onDismiss,
            )
        }
    )
}

@Composable
private fun BatchRenameRulesForm(
    rule: BatchRenameRule,
    onRuleChange: (BatchRenameRule) -> Unit,
    seqStartText: String,
    onSeqStartChange: (String) -> Unit,
    seqStepText: String,
    onSeqStepChange: (String) -> Unit,
    seqPadText: String,
    onSeqPadChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassOutlinedTextField(
                value = rule.prefix,
                onValueChange = { onRuleChange(rule.copy(prefix = it)) },
                singleLine = true,
                label = { Text(stringResource(R.string.batch_rename_prefix)) },
                modifier = Modifier.weight(1f)
            )
            GlassOutlinedTextField(
                value = rule.suffix,
                onValueChange = { onRuleChange(rule.copy(suffix = it)) },
                singleLine = true,
                label = { Text(stringResource(R.string.batch_rename_suffix)) },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MatchMode.entries.forEach { mode ->
                GlassFilterChip(
                    selected = rule.matchMode == mode,
                    onClick = { onRuleChange(rule.copy(matchMode = mode)) },
                    label = {
                        Text(
                            when (mode) {
                                MatchMode.LITERAL -> stringResource(R.string.batch_rename_mode_literal)
                                MatchMode.WILDCARD -> stringResource(R.string.batch_rename_mode_wildcard)
                                MatchMode.REGEX -> stringResource(R.string.batch_rename_mode_regex)
                            }
                        )
                    },
                    style = GlassStyle.Thin,
                    glassBorderWidth = 0.dp,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassOutlinedTextField(
                value = rule.findPattern,
                onValueChange = { onRuleChange(rule.copy(findPattern = it)) },
                singleLine = true,
                label = { Text(stringResource(R.string.batch_rename_find)) },
                modifier = Modifier.weight(1f)
            )
            GlassOutlinedTextField(
                value = rule.replaceWith,
                onValueChange = { onRuleChange(rule.copy(replaceWith = it)) },
                singleLine = true,
                label = { Text(stringResource(R.string.batch_rename_replace)) },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.batch_rename_sequence),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            GlassSwitch(
                checked = rule.useSequence,
                onCheckedChange = { onRuleChange(rule.copy(useSequence = it)) },
            )
        }

        if (rule.useSequence) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SequencePosition.entries.forEach { pos ->
                    GlassFilterChip(
                        selected = rule.sequencePosition == pos,
                        onClick = { onRuleChange(rule.copy(sequencePosition = pos)) },
                        label = {
                            Text(
                                when (pos) {
                                    SequencePosition.SUFFIX -> stringResource(R.string.batch_rename_seq_suffix)
                                    SequencePosition.PREFIX -> stringResource(R.string.batch_rename_seq_prefix)
                                    SequencePosition.REPLACE_NAME -> stringResource(R.string.batch_rename_seq_replace)
                                }
                            )
                        },
                        style = GlassStyle.Thin,
                        glassBorderWidth = 0.dp,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassOutlinedTextField(
                    value = seqStartText,
                    onValueChange = onSeqStartChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text(stringResource(R.string.batch_rename_seq_start)) },
                    modifier = Modifier.weight(1f)
                )
                GlassOutlinedTextField(
                    value = seqStepText,
                    onValueChange = onSeqStepChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text(stringResource(R.string.batch_rename_seq_step)) },
                    modifier = Modifier.weight(1f)
                )
                GlassOutlinedTextField(
                    value = seqPadText,
                    onValueChange = onSeqPadChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text(stringResource(R.string.batch_rename_seq_pad)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ExtensionMode.entries.forEach { extMode ->
                GlassFilterChip(
                    selected = rule.extensionMode == extMode,
                    onClick = { onRuleChange(rule.copy(extensionMode = extMode)) },
                    label = {
                        Text(
                            when (extMode) {
                                ExtensionMode.KEEP -> stringResource(R.string.batch_rename_ext_keep)
                                ExtensionMode.REPLACE -> stringResource(R.string.batch_rename_ext_replace)
                                ExtensionMode.LOWERCASE -> stringResource(R.string.batch_rename_ext_lower)
                                ExtensionMode.UPPERCASE -> stringResource(R.string.batch_rename_ext_upper)
                            }
                        )
                    },
                    style = GlassStyle.Thin,
                    glassBorderWidth = 0.dp,
                )
            }
        }

        if (rule.extensionMode == ExtensionMode.REPLACE) {
            GlassOutlinedTextField(
                value = rule.newExtension,
                onValueChange = { onRuleChange(rule.copy(newExtension = it)) },
                singleLine = true,
                label = { Text(stringResource(R.string.batch_rename_ext_input)) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ConflictPolicy.entries.forEach { policy ->
                GlassFilterChip(
                    selected = rule.conflictPolicy == policy,
                    onClick = { onRuleChange(rule.copy(conflictPolicy = policy)) },
                    label = {
                        Text(
                            when (policy) {
                                ConflictPolicy.BLOCK -> stringResource(R.string.batch_rename_conflict_block)
                                ConflictPolicy.AUTO_NUMBER -> stringResource(R.string.batch_rename_conflict_auto)
                                ConflictPolicy.SKIP -> stringResource(R.string.batch_rename_conflict_skip)
                            }
                        )
                    },
                    style = GlassStyle.Thin,
                    glassBorderWidth = 0.dp,
                )
            }
        }
    }
}

@Composable
private fun BatchRenamePreviewList(
    items: List<BatchRenamePreviewItem>,
    onToggleInclude: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp, max = 360.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(items = items, key = { it.id }) { item ->
            val containerColor = when (item.status) {
                RenameItemStatus.CONFLICT, RenameItemStatus.INVALID_NAME ->
                    MaterialTheme.colorScheme.errorContainer
                RenameItemStatus.READY ->
                    MaterialTheme.colorScheme.surfaceContainerLow
                RenameItemStatus.UNCHANGED, RenameItemStatus.SKIPPED ->
                    MaterialTheme.colorScheme.surfaceContainerLowest
            }
            val localizedReason = when (item.conflictReasonType) {
                ConflictReason.NONE -> null
                ConflictReason.TARGET_EXISTS_IN_FOLDER -> stringResource(R.string.batch_rename_reason_exists)
                ConflictReason.DUPLICATE_IN_BATCH -> stringResource(R.string.batch_rename_reason_duplicate)
                ConflictReason.INVALID_NAME -> stringResource(R.string.batch_rename_reason_invalid)
                ConflictReason.SKIPPED_CONFLICT -> stringResource(R.string.batch_rename_reason_skipped)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .glassRegular(ThemeCorners(OneBoxDesignSystem.mediumRadius), containerColor)
                    .clickable { onToggleInclude(item.id) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TaskCheckbox(
                    checked = item.included,
                    onCheckedChange = { onToggleInclude(item.id) }
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.oldName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "→ ${item.newName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = when (item.status) {
                            RenameItemStatus.CONFLICT, RenameItemStatus.INVALID_NAME ->
                                MaterialTheme.colorScheme.onErrorContainer
                            RenameItemStatus.READY ->
                                MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (localizedReason != null) {
                        Text(
                            text = localizedReason,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
