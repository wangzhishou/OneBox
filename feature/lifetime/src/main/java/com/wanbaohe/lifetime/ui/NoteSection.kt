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

package com.wanbaohe.lifetime.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.lifetime.R
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.NoteAdd
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader

/**
 * 备注区域：默认展示备注文本，提供「编辑 / 删除」按钮；空态显示「添加备注」。
 *
 * - 展示态：备注文本（如有）+ 右上角 Edit / Delete 按钮
 * - 空态：「+ 添加备注」按钮
 * - 编辑态：OneBoxOutlinedTextField + 保存 / 取消
 *
 * 通过 [onSave] / [onDelete] 回调上抛，调用方决定持久化策略。
 */
@Composable
fun NoteSection(
    note: String?,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    sectionTitle: String = stringResource(R.string.lifetime_milestone_note),
    placeholder: String = stringResource(R.string.lifetime_milestone_note_placeholder),
) {
    var isEditing by rememberSaveable { mutableStateOf(false) }
    val draft = rememberTextFieldState()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                OneBoxSectionHeader(title = sectionTitle)
            }
            if (isEditing) {
                GlassTextButton(onClick = { isEditing = false }) {
                    Text(
                        text = stringResource(R.string.lifetime_cancel),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                GlassTextButton(onClick = {
                    onSave(draft.text.toString().trim())
                    isEditing = false
                }) {
                    Text(
                        text = stringResource(R.string.lifetime_note_save),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                    )
                }
            } else {
                if (note.isNullOrBlank()) {
                    GlassTextButton(onClick = {
                        draft.setTextAndPlaceCursorAtEnd("")
                        isEditing = true
                    }) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.NoteAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.lifetime_note_add),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                } else {
                    GlassIconButton(onClick = {
                        draft.setTextAndPlaceCursorAtEnd(note)
                        isEditing = true
                    }) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.lifetime_note_edit),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    GlassIconButton(onClick = onDelete) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.lifetime_note_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (isEditing) {
            OneBoxOutlinedTextField(
                state = draft,
                placeholder = { Text(placeholder) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else if (!note.isNullOrBlank()) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
