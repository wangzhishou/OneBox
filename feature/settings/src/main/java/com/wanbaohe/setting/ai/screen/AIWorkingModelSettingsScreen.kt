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

package com.wanbaohe.setting.ai.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ai.AIModelsPickerBottomSheet
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiRequestProtocol
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSwapHoriz
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.setting.ai.component.AIWorkingModelSettingsComponent
import com.wanbaohe.settings.R
import com.shifenmiao.core.R as CoreR

@Composable
fun AIWorkingModelSettingsScreen(
    component: AIWorkingModelSettingsComponent,
) {
    val allEngines by component.allEngines.collectAsState()
    val currentAIEngine by component.currentAIEngine.collectAsState()
    val fastAIEngine by component.fastAIEngine.collectAsState()
    val duelEngineA by component.duelEngineA.collectAsState()
    val duelEngineB by component.duelEngineB.collectAsState()
    val modelsByProvider by component.modelsByProvider.collectAsState()
    var selectingSlot by remember { mutableStateOf<AIWorkingModelSettingsComponent.WorkingModelSlot?>(null) }

    val slotEngine = when (selectingSlot) {
        AIWorkingModelSettingsComponent.WorkingModelSlot.DEFAULT -> currentAIEngine
        AIWorkingModelSettingsComponent.WorkingModelSlot.FAST -> fastAIEngine
        AIWorkingModelSettingsComponent.WorkingModelSlot.DUEL_A -> duelEngineA
        AIWorkingModelSettingsComponent.WorkingModelSlot.DUEL_B -> duelEngineB
        null -> null
    }

    if (selectingSlot != null && slotEngine != null) {
        val selectedEngine = slotEngine
        val selectedSlot = selectingSlot!!
        val slotTitle = stringResource(
            when (selectedSlot) {
                AIWorkingModelSettingsComponent.WorkingModelSlot.DEFAULT -> R.string.ai_working_model_default_title
                AIWorkingModelSettingsComponent.WorkingModelSlot.FAST -> R.string.ai_working_model_fast_title
                AIWorkingModelSettingsComponent.WorkingModelSlot.DUEL_A -> R.string.ai_working_model_duel_a_title
                AIWorkingModelSettingsComponent.WorkingModelSlot.DUEL_B -> R.string.ai_working_model_duel_b_title
            }
        )
        AIModelsPickerBottomSheet(
            visible = true,
            allEngines = allEngines,
            modelsByProvider = modelsByProvider,
            selectedEngineName = selectedEngine.identityKey(),
            selectedModelName = selectedEngine.model.name,
            title = stringResource(R.string.ai_working_model_picker_title, slotTitle),
            onSelected = { engine, model ->
                component.switchModel(selectedSlot, engine, model)
                selectingSlot = null
            },
            onDismiss = { selectingSlot = null },
        )
    }

    BaseScreen(
        title = stringResource(CoreR.string.profile_item_ai_workflow_models),
        onGoBack = component.onGoBack,
        supportGlassEffect = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = OneBoxDesignSystem.screenPadding),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        ) {
            Spacer(modifier = Modifier.height(OneBoxDesignSystem.compactSpacing))

            WorkingEngineSummaryCard(
                title = stringResource(R.string.ai_working_model_default_title),
                description = stringResource(R.string.ai_working_model_default_desc),
                engine = currentAIEngine,
                onClick = { selectingSlot = AIWorkingModelSettingsComponent.WorkingModelSlot.DEFAULT }
            )

            WorkingEngineSummaryCard(
                title = stringResource(R.string.ai_working_model_fast_title),
                description = stringResource(R.string.ai_working_model_fast_desc),
                engine = fastAIEngine,
                onClick = { selectingSlot = AIWorkingModelSettingsComponent.WorkingModelSlot.FAST }
            )

            WorkingEngineSummaryCard(
                title = stringResource(R.string.ai_working_model_duel_a_title),
                description = stringResource(R.string.ai_working_model_duel_a_desc),
                engine = duelEngineA,
                onClick = { selectingSlot = AIWorkingModelSettingsComponent.WorkingModelSlot.DUEL_A }
            )

            WorkingEngineSummaryCard(
                title = stringResource(R.string.ai_working_model_duel_b_title),
                description = stringResource(R.string.ai_working_model_duel_b_desc),
                engine = duelEngineB,
                onClick = { selectingSlot = AIWorkingModelSettingsComponent.WorkingModelSlot.DUEL_B }
            )

            Spacer(modifier = Modifier.height(OneBoxDesignSystem.compactSpacing))
        }
    }
}

@Composable
private fun WorkingEngineSummaryCard(
    title: String,
    description: String,
    engine: AiEngine,
    onClick: () -> Unit,
) {
    // 中性实底卡片压在主题页面上,和参考稿一样先把面板从背景里分开
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = OneBoxDesignSystem.sectionCardShape,
        style = GlassStyle.Dense,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(OneBoxDesignSystem.cardPadding),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.blockSpacing),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.microSpacing)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 文字列让位给右侧按钮,引擎名较长时按钮不会被挤掉
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.ai_working_model_current_engine, engine.title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    // 代理中转链路按模型倍率扣积分,模型名后追加倍率; Jev 不展示倍率(不暴露中转概念)
                    val modelText = stringResource(
                        R.string.ai_working_model_current_model,
                        engine.model.title.ifBlank { engine.model.name }
                    )
                    Text(
                        text = if (!engine.requestProtocol.isNonChat && engine.usesProxyRoute()) {
                            "$modelText · ${engine.model.pointsMultiplierText()}"
                        } else modelText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val routeAvailable = engine.hasAvailableChatRoute() && !engine.isUrlError
                    val statusText = stringResource(
                        when {
                            engine.requestProtocol == AiRequestProtocol.LOCAL_ON_DEVICE ->
                                if (routeAvailable) R.string.ai_working_model_status_local
                                else R.string.ai_working_model_status_unavailable
                            engine.canChatDirectly() -> R.string.ai_working_model_status_direct
                            // Jev/Pikafish 的中转链路是内置基础设施, 不暴露"代理"概念, 仅显示可用
                            engine.requestProtocol.isNonChat &&
                                engine.hasProxyRouteConfigured() -> R.string.ai_working_model_status_available
                            engine.hasProxyRouteConfigured() -> R.string.ai_working_model_status_proxy
                            else -> R.string.ai_working_model_status_unavailable
                        }
                    )
                    val splitAt = statusText.indexOf('：').takeIf { it >= 0 }
                        ?: statusText.indexOf(':').takeIf { it >= 0 }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (splitAt != null) {
                            Text(
                                text = statusText.substring(0, splitAt + 1).trim(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        RouteStatusTag(
                            text = if (splitAt != null) {
                                statusText.substring(splitAt + 1).trim()
                            } else {
                                statusText
                            },
                            available = routeAvailable,
                        )
                    }
                }
                // 胶囊实心 primary:卡片是中性底,更换是唯一动作,颜色仍跟主题走
                Button(
                    onClick = onClick,
                    shape = OneBoxDesignSystem.pillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineSwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(OneBoxDesignSystem.microSpacing))
                    Text(
                        text = stringResource(R.string.ai_working_model_change),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 链路状态标签。填充色和文字色都取自主题成对角色，
 * 日间、夜间和任意主题种子下对比度由配色方案保证。
 */
@Composable
private fun RouteStatusTag(
    text: String,
    available: Boolean,
) {
    val containerColor = if (available) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (available) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = contentColor,
        modifier = Modifier
            .background(containerColor, OneBoxDesignSystem.pillShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

