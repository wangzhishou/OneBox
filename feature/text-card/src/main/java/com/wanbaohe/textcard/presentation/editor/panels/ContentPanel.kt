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

package com.wanbaohe.textcard.presentation.editor.panels

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.textcard.R
import com.wanbaohe.textcard.domain.model.TextCardContentMode
import com.wanbaohe.textcard.domain.model.TextCardRole
import com.wanbaohe.textcard.domain.model.manualPageBreaks

@Composable
fun ContentPanel(
    states: Map<TextCardRole, TextFieldState>,
    selectedRole: TextCardRole,
    onSelectRole: (TextCardRole) -> Unit,
    contentMode: TextCardContentMode,
    onContentModeChange: (TextCardContentMode) -> Unit,
    onOpenMarkdownEditor: () -> Unit,
    onFocusRole: (TextCardRole) -> Unit,
    onPaste: (TextCardRole) -> Unit,
    onImport: () -> Unit,
) {
    val role = selectedRole
    val state = states.getValue(role)
    val roles = remember {
        listOf(TextCardRole.Body, TextCardRole.Title, TextCardRole.Author, TextCardRole.Source)
    }
    var lastSelection by remember(state) { mutableStateOf(state.selection) }
    LaunchedEffect(state) {
        snapshotFlow { state.selection }.collect { lastSelection = it }
    }
    val contentModes = remember {
        listOf(TextCardContentMode.PlainText, TextCardContentMode.Markdown)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            GlassSegmentedButtonRow(
                options = contentModes,
                selectedOption = contentMode,
                onOptionSelected = onContentModeChange,
                hugContent = true,
                buttonHeight = 32.dp,
                label = { mode ->
                    Text(
                        text = stringResource(
                            if (mode == TextCardContentMode.Markdown) {
                                R.string.textcard_mode_markdown
                            } else {
                                R.string.textcard_mode_plain_text
                            }
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                },
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.textcard_character_count, state.text.length),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        GlassSegmentedButtonRow(
            options = roles,
            selectedOption = role,
            onOptionSelected = onSelectRole,
            buttonHeight = 32.dp,
            label = { item ->
                Text(
                    text = stringResource(item.labelRes()),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )

        if (role == TextCardRole.Body && contentMode == TextCardContentMode.Markdown) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .glassBackground(
                        style = GlassStyle.Thin,
                        shape = ShapeDefaults.default,
                    )
                    .clickable(onClick = onOpenMarkdownEditor)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                val preview = state.text.toString().trim()
                Text(
                    text = preview.ifEmpty {
                        stringResource(R.string.textcard_markdown_input_hint)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (preview.isEmpty()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PrimaryButton(
                    text = stringResource(R.string.textcard_open_markdown_editor),
                    onClick = onOpenMarkdownEditor,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onPaste(role) }) {
                    Text(stringResource(R.string.textcard_paste_clipboard))
                }
                TextButton(onClick = onImport) {
                    Text(stringResource(R.string.textcard_import_text))
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (role == TextCardRole.Body) 84.dp else 52.dp, max = 148.dp)
                    .glassBackground(
                        style = GlassStyle.Thin,
                        shape = ShapeDefaults.default
                    )
            ) {
                if (state.text.isEmpty()) {
                    Text(
                        text = stringResource(
                            if (role == TextCardRole.Body) {
                                R.string.textcard_home_input_hint
                            } else {
                                role.labelRes()
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
                BasicTextField(
                    state = state,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focus ->
                            if (focus.hasFocus) onFocusRole(role)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(onClick = { onPaste(role) }) {
                    Text(stringResource(R.string.textcard_paste_clipboard))
                }
                if (role == TextCardRole.Body) {
                    TextButton(onClick = onImport) {
                        Text(stringResource(R.string.textcard_import_text))
                    }
                    TextButton(
                        onClick = {
                            val start = lastSelection.min.coerceIn(0, state.text.length)
                            val end = lastSelection.max.coerceIn(0, state.text.length)
                            state.edit { replace(start, end, "\u000C") }
                        }
                    ) {
                        Text(stringResource(R.string.textcard_insert_page_break))
                    }
                }
            }
            if (role == TextCardRole.Body) state.text.toString().manualPageBreaks().forEachIndexed { index, pageBreak ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.textcard_manual_page_break, index + 1),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${pageBreak.before}  ·  ${pageBreak.after}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = {
                            state.edit { replace(pageBreak.offset, pageBreak.offset + 1, "") }
                        }
                    ) {
                        Text(stringResource(R.string.textcard_delete_page_break))
                    }
                }
            }
        }
    }
}
