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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shifenmiao.ai.component.AIDuelChatComponent
import com.shifenmiao.ai.model.AIDuelConfig
import com.shifenmiao.ai.model.DuelSpeaker
import com.shifenmiao.ai.ui.AIDuelPersonaHistoryPickerBottomSheet
import com.shifenmiao.ai.ui.AIPromptsPickerBottomSheet
import com.shifenmiao.common.ui.ai.AIModelsPickerBottomSheet
import com.shifenmiao.core.R
import com.shifenmiao.database.chat_prompt.entity.PromptEntity
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce

internal enum class DuelPicker { Model, Prompt, NameHistory, PersonaHistory }

internal class RoleFields(val name: TextFieldState, val persona: TextFieldState)

@Composable
private fun rememberRoleFields(name: String, persona: String): RoleFields {
    val nameState = rememberTextFieldState(name)
    val personaState = rememberTextFieldState(persona)
    return remember { RoleFields(nameState, personaState) }
}

// Only fields with an active selection/IME composition need a local buffer.
private class DuelDraft(
    val scene: TextFieldState,
    val a: RoleFields,
    val b: RoleFields,
    initial: AIDuelConfig,
    private val component: AIDuelChatComponent,
) {
    var base by mutableStateOf(initial)
        private set

    fun current() = base.copy(
        scene = scene.text.toString(),
        roleNameA = a.name.text.toString(), roleNameB = b.name.text.toString(),
        personaA = a.persona.text.toString(), personaB = b.persona.text.toString(),
    )

    // An asynchronous engine update must not replace a partially typed name or scene.
    fun sync(next: AIDuelConfig, force: Boolean = false) {
        fun TextFieldState.merge(old: String, new: String) {
            if ((force || text.contentEquals(old)) && !text.contentEquals(new)) {
                setTextAndPlaceCursorAtEnd(new)
            }
        }
        scene.merge(base.scene, next.scene)
        a.name.merge(base.roleNameA, next.roleNameA)
        b.name.merge(base.roleNameB, next.roleNameB)
        a.persona.merge(base.personaA, next.personaA)
        b.persona.merge(base.personaB, next.personaB)
        base = next
    }

    fun commit(next: AIDuelConfig = current()) {
        if (next != base) component.updateDraftConfig(next)
        sync(next, force = true)
    }

    fun swap() {
        val c = current()
        commit(c.copy(
            roleNameA = c.roleNameB, roleNameB = c.roleNameA,
            personaA = c.personaB, personaB = c.personaA,
            avatarA = c.avatarB, avatarB = c.avatarA,
            engineA = c.engineB, engineB = c.engineA,
            promptIdA = c.promptIdB, promptIdB = c.promptIdA,
            promptNameA = c.promptNameB, promptNameB = c.promptNameA,
        ))
    }

    fun reset(role: DuelSpeaker) {
        val c = current()
        fun keepCustom(name: String, title: String) =
            if (title.isNotBlank() && name.trim() == title.trim()) "" else name
        commit(if (role == DuelSpeaker.A) c.copy(
            personaA = "", promptIdA = 0, promptNameA = "",
            roleNameA = keepCustom(c.roleNameA, c.promptNameA),
        ) else c.copy(
            personaB = "", promptIdB = 0, promptNameB = "",
            roleNameB = keepCustom(c.roleNameB, c.promptNameB),
        ))
    }
}

@OptIn(FlowPreview::class)
@Composable
internal fun DuelSetup(
    component: AIDuelChatComponent,
    config: AIDuelConfig,
    retry: Boolean,
    error: @Composable () -> Unit,
) {
    val scene = rememberTextFieldState(config.scene)
    val a = rememberRoleFields(config.roleNameA, config.personaA)
    val b = rememberRoleFields(config.roleNameB, config.personaB)
    val draft = remember(component) { DuelDraft(scene, a, b, config, component) }
    LaunchedEffect(config) { draft.sync(config) }
    LaunchedEffect(draft) {
        snapshotFlow { draft.current() }.debounce(300L).collect {
            if (it != draft.base && it == draft.current()) draft.commit(it)
        }
    }

    var role by rememberSaveable { mutableStateOf(DuelSpeaker.A) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var rounds by rememberSaveable { mutableStateOf(false) }
    var picker by rememberSaveable { mutableStateOf<DuelPicker?>(null) }
    val current = draft.base
    Column(Modifier.fillMaxSize()) {
        DuelSetupContent(
            modifier = Modifier.weight(1f),
            config = current,
            scene = scene,
            onEdit = { role = it; editing = true },
            onModel = { role = it; picker = DuelPicker.Model },
            onSwap = draft::swap,
        )
        error()
        DuelStartBar(
            rounds = current.maxRounds,
            retry = retry,
            onRounds = { rounds = true },
            onStart = {
                if (retry) {
                    draft.commit()
                    component.retryDuel()
                } else {
                    component.startDuel(draft.current())
                }
            },
        )
    }
    DuelRoundsSheet(
        visible = rounds,
        rounds = current.maxRounds,
        onChange = { draft.commit(draft.current().copy(maxRounds = it)) },
        onDismiss = { rounds = false },
    )
    DuelRoleEditor(
        visible = editing,
        role = role,
        fields = if (role == DuelSpeaker.A) a else b,
        config = current,
        onDismiss = { draft.commit(); editing = false },
        onReset = { draft.reset(role) },
        onPicker = { draft.commit(); picker = it },
        onAvatar = { preset ->
            val c = draft.current()
            draft.commit(if (role == DuelSpeaker.A) c.copy(avatarA = preset.id) else c.copy(avatarB = preset.id))
        },
    )
    DuelPickers(component, draft, role, picker, onDismiss = { picker = null })
}

@Composable
private fun DuelPickers(
    component: AIDuelChatComponent,
    draft: DuelDraft,
    role: DuelSpeaker,
    picker: DuelPicker?,
    onDismiss: () -> Unit,
) {
    val first = role == DuelSpeaker.A
    val navigate = LocalOnNavigate.current
    var group by rememberSaveable { mutableIntStateOf(0) }
    when (picker) {
        null -> Unit
        DuelPicker.Model -> {
            val engines by component.allEngines.collectAsState()
            val models by component.modelsByProvider.collectAsState()
            val engine = if (first) draft.base.engineA else draft.base.engineB
            AIModelsPickerBottomSheet(
                visible = true,
                allEngines = engines,
                modelsByProvider = models,
                selectedEngineName = engine?.identityKey().orEmpty(),
                selectedModelName = engine?.model?.name.orEmpty(),
                onSelected = { selected, _ ->
                    val c = draft.current()
                    draft.commit(if (first) c.copy(engineA = selected) else c.copy(engineB = selected))
                    onDismiss()
                },
                onDismiss = { onDismiss() },
            )
        }
        DuelPicker.Prompt -> {
            val categories by component.promptCategories.collectAsState()
            val prompts by remember(component, group) { component.promptListFlow(group) }
                .collectAsState(initial = emptyList())
            AIPromptsPickerBottomSheet(
                visible = true,
                categories = categories,
                selectedCategoryId = group,
                prompts = prompts,
                onCategorySelected = { group = it },
                onPromptSelected = {
                    component.applyPromptToRole(role, it)
                    onDismiss()
                },
                onCreatePrompt = {
                    onDismiss()
                    navigate(Screen.EditPromptItem(onResult = { result ->
                        val prompt = result.extra?.get("promptEntity") as? PromptEntity
                        if (prompt != null) component.applyPromptToRole(role, prompt)
                    }))
                },
                onDismiss = { onDismiss() },
            )
        }
        DuelPicker.NameHistory, DuelPicker.PersonaHistory -> {
            val names = picker == DuelPicker.NameHistory
            val items by produceState(emptyList<String>(), role, names) {
                value = if (names) component.loadRoleNameHistory(role) else component.loadPersonaHistory(role)
            }
            AIDuelPersonaHistoryPickerBottomSheet(
                visible = true,
                title = stringResource(
                    if (names) R.string.ai_duel_choose_history_role_name_title_format
                    else R.string.ai_duel_choose_history_prompt_title_format,
                    stringResource(if (first) R.string.ai_duel_role_a else R.string.ai_duel_role_b),
                ),
                items = items,
                onSelected = {
                    val c = draft.current()
                    draft.commit(when {
                        names && first -> c.copy(roleNameA = it.trim())
                        names -> c.copy(roleNameB = it.trim())
                        first -> c.copy(personaA = it, promptIdA = 0, promptNameA = "")
                        else -> c.copy(personaB = it, promptIdB = 0, promptNameB = "")
                    })
                },
                onDismiss = { onDismiss() },
            )
        }
    }
}
