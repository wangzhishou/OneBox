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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shifenmiao.ai.model.AIDuelConfig
import com.shifenmiao.ai.model.DuelSpeaker
import com.shifenmiao.core.R
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBorderColor
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

private const val TopicLimit = 200

@Composable
internal fun DuelSetupContent(
    modifier: Modifier,
    config: AIDuelConfig,
    scene: TextFieldState,
    onEdit: (DuelSpeaker) -> Unit,
    onModel: (DuelSpeaker) -> Unit,
    onSwap: () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 840.dp
        val compact = maxHeight < 520.dp
        val viewportHeight = maxHeight
        val artSize = when {
            maxWidth < 360.dp || compact -> 84.dp
            maxWidth >= 600.dp -> 136.dp
            maxWidth >= 400.dp -> 136.dp
            else -> 112.dp
        }
        val content = Modifier
            .widthIn(max = if (wide) AppTheme.dimens.contentMaxWidth else 560.dp)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .heightIn(min = viewportHeight)
            .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = if (compact) 12.dp else 24.dp)
        if (wide) {
            Row(content, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                DuelParticipants(Modifier.weight(1.15f), config, artSize, onEdit, onModel, onSwap)
                DuelTopic(Modifier.weight(1f), scene)
            }
        } else {
            Column(content, verticalArrangement = Arrangement.spacedBy(
                if (compact) 16.dp else 36.dp, Alignment.CenterVertically
            )) {
                DuelParticipants(Modifier.fillMaxWidth(), config, artSize, onEdit, onModel, onSwap)
                DuelTopic(Modifier.fillMaxWidth(), scene)
            }
        }
    }
}

@Composable
private fun DuelParticipants(
    modifier: Modifier,
    config: AIDuelConfig,
    size: Dp,
    onEdit: (DuelSpeaker) -> Unit,
    onModel: (DuelSpeaker) -> Unit,
    onSwap: () -> Unit,
) {
    val wallpaper = LocalSettingsState.current.customBackgroundImageUri != null
    GlassSurface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        style = if (wallpaper) GlassStyle.Thick else GlassStyle.Transparent,
        borderWidth = 0.dp,
    ) {
        Column(Modifier.padding(vertical = if (wallpaper) 12.dp else 0.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                PairRow { role ->
                    val avatar = if (role == DuelSpeaker.A) config.avatarA else config.avatarB
                    val title = stringResource(if (role == DuelSpeaker.A) R.string.ai_duel_role_a else R.string.ai_duel_role_b)
                    DuelAvatar(
                        role, avatar,
                        Modifier.size(size).clip(MaterialTheme.shapes.extraLarge)
                            .semantics { contentDescription = title }
                            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.ai_duel_edit_role)) {
                                onEdit(role)
                            },
                    )
                }
                SwapButton(onSwap)
            }
            Spacer(Modifier.height(12.dp))
            PairRow { role -> ParticipantTitle(config, role) }
            PairRow { role -> ParticipantModel(config, role, onModel) }
            if (config.personaA.isNotBlank() || config.personaB.isNotBlank()) {
                PairRow { role ->
                    val persona = if (role == DuelSpeaker.A) config.personaA else config.personaB
                    Text(
                        persona.trim(),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            PairRow { role ->
                GlassTextButton(onClick = { onEdit(role) }) {
                    if (size >= 112.dp && LocalDensity.current.fontScale < 1.3f) {
                        Icon(Icons.Outlined.LineBorderColor, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(stringResource(R.string.ai_duel_edit_role))
                }
            }
        }
    }
}

@Composable
private fun ParticipantTitle(config: AIDuelConfig, role: DuelSpeaker) {
    val first = role == DuelSpeaker.A
    val name = if (first) config.roleNameA else config.roleNameB
    val prompt = if (first) config.promptNameA else config.promptNameB
    val title = name.ifBlank { prompt }.ifBlank {
        stringResource(if (first) R.string.ai_duel_role_a else R.string.ai_duel_role_b)
    }
    FlexBox(config = {
        wrap(FlexWrap.Wrap)
        columnGap(6.dp)
        rowGap(4.dp)
        alignItems(FlexAlignItems.Center)
        justifyContent(FlexJustifyContent.Center)
    }) {
        Text(
            title, style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        if (first) {
            GlassSurface(
                style = GlassStyle.Medium, borderWidth = 0.dp,
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    stringResource(R.string.ai_duel_first_speaker_badge),
                    Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun ParticipantModel(config: AIDuelConfig, role: DuelSpeaker, onModel: (DuelSpeaker) -> Unit) {
    val engine = if (role == DuelSpeaker.A) config.engineA else config.engineB
    Row(
        Modifier.clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.ai_duel_choose_model)) {
                onModel(role)
            }
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            engine?.model?.title?.takeIf(String::isNotBlank) ?: stringResource(R.string.ai_duel_model_default),
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        Icon(Icons.Outlined.LineExpandMore, null, Modifier.size(OneBoxDesignSystem.chevronSize))
    }
}

@Composable
private fun SwapButton(onSwap: () -> Unit) {
    var reversed by remember { mutableStateOf(false) }
    val angle by animateFloatAsState(
        if (reversed) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    )
    GlassIconButton(
        onClick = {
            reversed = !reversed
            onSwap()
        },
        glassBorderWidth = 0.dp,
        style = GlassStyle.Medium,
    ) {
        Icon(
            Icons.Outlined.LineSwapHoriz,
            stringResource(R.string.ai_duel_swap_roles),
            Modifier.graphicsLayer { rotationZ = angle },
        )
    }
}

@Composable
private fun PairRow(content: @Composable (DuelSpeaker) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        for (role in DuelSpeaker.entries) {
            Box(Modifier.weight(1f).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                content(role)
            }
        }
    }
}

@Composable
private fun DuelTopic(modifier: Modifier, scene: TextFieldState) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.ai_duel_scene_label),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )
        GlassOutlinedTextField(
            state = scene,
            modifier = Modifier.fillMaxWidth(),
            inputTransformation = remember { InputTransformation.maxLengthTrim(TopicLimit) },
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 3),
            placeholder = { DuelHint(R.string.ai_duel_scene_hint) },
            contentPadding = PaddingValues(16.dp),
            glassColor = MaterialTheme.colorScheme.surfaceContainer,
        )
        val nearLimit by remember(scene) { derivedStateOf { scene.text.length >= TopicLimit - 20 } }
        if (nearLimit) {
            Text(
                stringResource(R.string.ai_duel_persona_counter, scene.text.length, TopicLimit),
                Modifier.align(Alignment.End), style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
internal fun DuelHint(resource: Int) {
    Text(stringResource(resource), color = MaterialTheme.colorScheme.onSurfaceVariant)
}
