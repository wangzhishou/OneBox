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

package com.wanbaohe.ai.duel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.ai.model.AIDuelConfig
import com.shifenmiao.ai.model.DuelSpeaker
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFullscreen
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.core.resources.illustration.AvatarPreset
import com.wanbaohe.core.ui.widget.avatar.PresetAvatarPicker
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.*
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

private const val PersonaLimit = 800

@Composable
internal fun DuelRoleEditor(
    visible: Boolean,
    role: DuelSpeaker,
    fields: RoleFields,
    config: AIDuelConfig,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onPicker: (DuelPicker) -> Unit,
    onAvatar: (AvatarPreset) -> Unit,
) {
    val first = role == DuelSpeaker.A
    val title = stringResource(if (first) R.string.ai_duel_role_a else R.string.ai_duel_role_b)
    val promptName = if (first) config.promptNameA else config.promptNameB
    val model = if (first) config.engineA else config.engineB
    var expanded by rememberSaveable(role) { mutableStateOf(false) }
    val scroll = key(role) { rememberScrollState() }
    val close = {
        if (expanded) expanded = false else onDismiss()
    }
    EnhancedModalBottomSheet(
        visible = visible,
        title = if (expanded) stringResource(R.string.edit_prompt) else title,
        onDismiss = { close() },
        cancelable = !expanded,
        enableBackHandler = !expanded,
        showCloseButton = false,
        endContent = {
            GlassTextButton(onClick = close, modifier = Modifier.padding(top = 12.dp)) {
                Text(stringResource(R.string.done))
            }
        },
    ) {
        if (expanded) {
            BackHandler { expanded = false }
            Column(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PersonaField(fields.persona, Modifier.fillMaxWidth().weight(1f), TextFieldLineLimits.Default)
                PersonaCounter(fields.persona)
            }
            return@EnhancedModalBottomSheet
        }
        Column(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .verticalScroll(scroll)
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PresetAvatarPicker(
                selected = duelAvatarPreset(if (first) config.avatarA else config.avatarB),
                onSelect = onAvatar,
                modifier = Modifier.fillMaxWidth(),
                style = duelAvatarStyle(role),
            )
            GlassOutlinedTextField(
                state = fields.name,
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(stringResource(if (first) R.string.ai_duel_role_name_a_label else R.string.ai_duel_role_name_b_label))
                },
                placeholder = { DuelHint(R.string.ai_duel_role_name_optional_hint) },
                lineLimits = TextFieldLineLimits.SingleLine,
                trailingIcon = {
                    GlassIconButton(onClick = { onPicker(DuelPicker.NameHistory) }, showBackground = false) {
                        Icon(Icons.Outlined.LineHistory, stringResource(R.string.ai_duel_choose_history_role_name))
                    }
                },
            )
            GlassSurface(
                onClick = { onPicker(DuelPicker.Model) },
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
                style = GlassStyle.Regular, borderWidth = 0.dp,
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.LineTune, null, Modifier.size(20.dp))
                    Text(stringResource(R.string.ai_duel_model_label), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        model?.model?.title?.takeIf(String::isNotBlank) ?: stringResource(R.string.ai_duel_model_default),
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Outlined.LineKeyboardArrowRight, null, Modifier.size(OneBoxDesignSystem.chevronSize))
                }
            }
            PersonaEditor(fields.persona, promptName, onPicker, onReset, onExpand = { expanded = true })
        }
    }
}

@Composable
private fun PersonaEditor(
    persona: TextFieldState,
    promptName: String,
    onPicker: (DuelPicker) -> Unit,
    onReset: () -> Unit,
    onExpand: () -> Unit,
) {
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            alignItems(FlexAlignItems.Center)
            justifyContent(FlexJustifyContent.SpaceBetween)
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.ai_duel_persona_label),
                Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmallEmphasized,
            )
            GlassIconButton(onClick = { onPicker(DuelPicker.PersonaHistory) }, showBackground = false) {
                Icon(Icons.Outlined.LineHistory, stringResource(R.string.ai_duel_choose_history_prompt))
            }
        }
        GlassTextButton(onClick = { onPicker(DuelPicker.Prompt) }) {
            Text(stringResource(R.string.ai_duel_choose_prompt))
            Icon(Icons.Outlined.LineKeyboardArrowRight, null, Modifier.size(OneBoxDesignSystem.chevronSize))
        }
    }
    PersonaField(persona, Modifier.fillMaxWidth(), TextFieldLineLimits.MultiLine(3, 5))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (promptName.isBlank()) stringResource(R.string.ai_duel_persona_optional_hint)
            else stringResource(R.string.ai_duel_selected_prompt, promptName),
            Modifier.weight(1f).padding(end = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        PersonaCounter(persona)
        GlassIconButton(onClick = onExpand, showBackground = false) {
            Icon(Icons.Outlined.LineFullscreen, stringResource(R.string.edit_prompt))
        }
    }
    val custom by remember(persona) { derivedStateOf { persona.text.isNotBlank() } }
    if (custom || promptName.isNotBlank()) {
        GlassTextButton(onClick = onReset) { Text(stringResource(R.string.ai_duel_reset_persona)) }
    }
}

@Composable
private fun PersonaField(state: TextFieldState, modifier: Modifier, limits: TextFieldLineLimits) {
    GlassOutlinedTextField(
        state = state, modifier = modifier, lineLimits = limits,
        inputTransformation = remember { InputTransformation.maxLengthTrim(PersonaLimit) },
        placeholder = { DuelHint(R.string.ai_duel_persona_hint) },
    )
}

@Composable
private fun PersonaCounter(state: TextFieldState) {
    Text(
        stringResource(R.string.ai_duel_persona_counter, state.text.length, PersonaLimit),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
