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
 *     http://www.apache.org/licenses/LICENSE-2.0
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

package com.wanbaohe.passwordvault.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.widget.buttons.TaskCheckbox
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.passwordvault.R
import com.wanbaohe.passwordvault.otp.OtpImportCandidate

/**
 * Google Authenticator 迁移二维码（`otpauth-migration://`）批量导入确认面板。
 */
@Composable
fun OtpMigrationImportSheet(
    candidates: List<OtpImportCandidate>,
    onToggle: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val visible = candidates.isNotEmpty()
    // 隐藏退场动画期间保留最后一份非空候选列表，退场完成后及时清空以防 Base32 密钥滞留内存
    var displayCandidates by remember { mutableStateOf(candidates) }
    if (candidates.isNotEmpty()) {
        displayCandidates = candidates
    }
    LaunchedEffect(visible) {
        if (!visible && displayCandidates.isNotEmpty()) {
            delay(350L)
            displayCandidates = emptyList()
        }
    }
    val selectedCount = displayCandidates.count { it.selected }

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.password_vault_2fa_migration_title),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OneBoxDesignSystem.screenPadding)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(
                    R.string.password_vault_2fa_migration_summary,
                    displayCandidates.size,
                    selectedCount,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(
                    items = displayCandidates,
                    key = { index, item -> "${index}_${item.config.normalizedSecret}" },
                ) { index, candidate ->
                    val title = candidate.config.issuer.ifBlank {
                        candidate.config.label.ifBlank { "2FA" }
                    }
                    val subtitle = candidate.config.label.takeIf { it.isNotBlank() && it != title }

                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onToggle(index) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TaskCheckbox(
                                checked = candidate.selected,
                                onCheckedChange = { onToggle(index) },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (candidate.isDuplicate) {
                                GlassSurface(
                                    style = GlassStyle.Thin,
                                    shape = OneBoxDesignSystem.pillShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    borderWidth = 0.dp,
                                ) {
                                    Text(
                                        text = stringResource(R.string.password_vault_2fa_migration_duplicate),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ConfirmButton(
                text = stringResource(R.string.password_vault_2fa_migration_import_n, selectedCount),
                enabled = selectedCount > 0,
                modifier = Modifier.fillMaxWidth(),
                onClick = onConfirm,
            )
        }
    }
}
