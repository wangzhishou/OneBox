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

package com.wanbaohe.gomoku.screen

import com.wanbaohe.boardgame.R as BoardGameR
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMemory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMusicNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.wanbaohe.boardgame.model.BoardGameKind
import com.wanbaohe.boardgame.ui.BoardAppearanceSection
import com.wanbaohe.boardgame.ui.OfflineEngineManageCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.gomoku.R
import com.wanbaohe.gomoku.application.dto.GameAiPlayerConfig
import com.wanbaohe.gomoku.application.port.outbound.EngineSlot
import com.wanbaohe.gomoku.application.port.outbound.GomokuAiSource
import com.wanbaohe.gomoku.router.screenLogic.GomokuRouterComponent
import com.wanbaohe.gomoku.ui.GomokuOpponentPicker

private enum class AiSlot { FAST, DUEL_A, DUEL_B }

/**
 * 五子棋设置页：棋盘器物与视角、离线引擎管理、本地程序化音效开关与试听、走棋 AI 槽位来源。
 */
@Composable
fun GomokuSettingsScreen(
    component: GomokuRouterComponent,
    modifier: Modifier = Modifier,
) {
    val settings by component.gomokuSettings.collectAsState()
    val fastEngine by component.currentAIEngine.collectAsState()
    val duelA by component.duelEngineA.collectAsState()
    val duelB by component.duelEngineB.collectAsState()
    val aiConfig by component.gomokuAiConfig.collectAsState()
    var pickingSlot by remember { mutableStateOf<AiSlot?>(null) }

    val pickingSlotValue = pickingSlot
    if (pickingSlotValue != null) {
        val slot = when (pickingSlotValue) {
            AiSlot.FAST -> EngineSlot.FAST
            AiSlot.DUEL_A -> EngineSlot.DUEL_A
            AiSlot.DUEL_B -> EngineSlot.DUEL_B
        }
        val engine = when (slot) {
            EngineSlot.FAST -> fastEngine
            EngineSlot.DUEL_A -> duelA
            EngineSlot.DUEL_B -> duelB
        }
        val engines by component.allAiEngines.collectAsState()
        val models by component.modelsByProvider.collectAsState()
        GomokuOpponentPicker(
            component.localEngine,
            config = GameAiPlayerConfig.capture(aiConfig.sourceFor(slot), engine),
            workingEngine = engine,
            allEngines = engines,
            modelsByProvider = models,
            onSourceSelected = { component.switchAiSource(slot, it) },
            onModelSelected = { selected, model ->
                when (slot) {
                    EngineSlot.FAST -> component.switchAiModel(selected, model)
                    EngineSlot.DUEL_A -> component.switchDuelEngineA(selected, model)
                    EngineSlot.DUEL_B -> component.switchDuelEngineB(selected, model)
                }
                component.switchAiSource(slot, GomokuAiSource.WorkingModel)
            },
            onDismiss = { pickingSlot = null },
        )
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BoardAppearanceSection(kind = BoardGameKind.GOMOKU)
        OfflineEngineManageCard(
            engineName = component.localEngine.title,
            packaged = component.isLocalEnginePackaged,
            weights = component.localEngine.weights,
        )
        SettingsSection(
            title = stringResource(BoardGameR.string.boardgame_settings_sound_title),
            subtitle = stringResource(R.string.gomoku_settings_sound_subtitle),
            icon = { Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMusicNote, contentDescription = null) },
        ) {
            SettingSwitchRow(
                label = stringResource(R.string.gomoku_settings_sound_enabled),
                checked = settings.soundEnabled,
                onCheckedChange = component::updateSoundEnabled,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PreviewButton(
                    label = stringResource(R.string.gomoku_settings_preview_move),
                    onClick = component::previewMoveSound,
                    modifier = Modifier.weight(1f),
                )
                PreviewButton(
                    label = stringResource(R.string.gomoku_settings_preview_win),
                    onClick = component::previewWinSound,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        SettingsSection(
            title = stringResource(R.string.gomoku_settings_ai_title),
            subtitle = stringResource(R.string.gomoku_settings_ai_subtitle),
            icon = { Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMemory, contentDescription = null) },
        ) {
            AiSourceRow(
                label = stringResource(R.string.gomoku_settings_ai_fast),
                value = aiConfig.fastSource.displayName(fastEngine.model.title.ifBlank { fastEngine.model.name }),
                onClick = { pickingSlot = AiSlot.FAST },
            )
            AiSourceRow(
                label = stringResource(R.string.gomoku_settings_ai_duel_a),
                value = aiConfig.duelASource.displayName(duelA.model.title.ifBlank { duelA.model.name }),
                onClick = { pickingSlot = AiSlot.DUEL_A },
            )
            AiSourceRow(
                label = stringResource(R.string.gomoku_settings_ai_duel_b),
                value = aiConfig.duelBSource.displayName(duelB.model.title.ifBlank { duelB.model.name }),
                onClick = { pickingSlot = AiSlot.DUEL_B },
            )
        }
    }
}

@Composable
private fun GomokuAiSource.displayName(workingModelTitle: String): String = when (this) {
    GomokuAiSource.WorkingModel -> stringResource(R.string.gomoku_ai_source_working_model) + " · " + workingModelTitle
    is GomokuAiSource.RemoteEngine -> stringResource(R.string.gomoku_ai_source_engine_name)
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        GlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun PreviewButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePlay,
) {
    GlassTonalButton(
        onClick = onClick,
        modifier = modifier,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Text(label, modifier = Modifier.padding(start = 6.dp).weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AiSourceRow(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            modifier = Modifier.weight(1f),
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Medium,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                icon()
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}
