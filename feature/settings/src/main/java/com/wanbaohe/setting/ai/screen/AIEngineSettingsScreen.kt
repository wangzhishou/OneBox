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

import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.icon.IconRegistry
import com.shifenmiao.base.utils.LoginUtils
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.ai.providerBrandIcon
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.model.remote.AiEngineConfig
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxLeadingIconBadge
import com.wanbaohe.core.ui.widget.system.OneBoxSectionCard
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.t8rin.imagetoolbox.core.utils.getString
import com.wanbaohe.setting.ai.component.AIEngineSettingsComponent
import com.wanbaohe.settings.R
import kotlinx.coroutines.launch
import com.shifenmiao.core.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettingsSuggest
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu

@Composable
fun AIEngineSettingsScreen(
    component: AIEngineSettingsComponent,
) {
    val isRefreshing by component.isRefreshing.collectAsState()
    val lastRefreshError by component.lastRefreshError.collectAsState()
    BaseScreen(
        title = {
            AIServiceHubTitle(
                isRefreshing = isRefreshing,
                refreshError = lastRefreshError,
            )
        },
        onGoBack = component.onGoBack,
        supportGlassEffect = true,
        actions = {
            AIEngineAddEngineAction(onNavigate = component.onNavigate)
        }
    ) {
        AIEngineSettingsContent(
            component = component,
            modifier = Modifier.weight(1f),
            engineFilter = { !it.requestProtocol.isNonChat },
        )
    }
}

/** 「服务与模型」两行顶栏标题: 主标题 + 淡色小字状态行(刷新中 / 失败提示 / 当前 Tab 默认免费提示) */
@Composable
internal fun AIServiceHubTitle(
    isRefreshing: Boolean,
    refreshError: String?,
    @StringRes defaultHintRes: Int = R.string.ai_service_hub_byok_free_hint,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(CoreR.string.profile_item_ai_service_and_models),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        when {
            isRefreshing -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassCircularProgressIndicator(
                        modifier = Modifier.size(10.dp),
                        strokeWidth = 1.5.dp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.ai_engine_auto_refreshing),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            !refreshError.isNullOrBlank() -> {
                Text(
                    text = stringResource(R.string.ai_engine_refresh_failed, refreshError),
                    modifier = Modifier.basicMarquee(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
            else -> {
                // 「自带 API Key 免费用」是海外 BYOK 引导，国内渠道不展示
                val showDefaultHint = FlavorType.fromName().isOverseas ||
                    defaultHintRes != R.string.ai_service_hub_byok_free_hint
                if (showDefaultHint) {
                    Text(
                        text = stringResource(defaultHintRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

// 「新增引擎」入口按钮: 渠道能力(如 Google 全量放开)或国内管理员可见;
// 独立页面放在顶栏 actions, 聚合页放在 TabRow 尾部
@Composable
fun AIEngineAddEngineAction(
    onNavigate: (Screen) -> Unit,
    initialProtocol: String = "",
) {
    val capabilities = AiEngineConfig.getCapabilities()
    if (capabilities.canAddEngine || LoginUtils.isAdmin()) {
        GlassIconButton(onClick = {
            onNavigate(
                Screen.AISettings(Screen.AISettings.Type.AddEngine(initialProtocol = initialProtocol))
            )
        }) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                contentDescription = stringResource(
                    if (initialProtocol == AiRequestProtocol.JEV.name) {
                        R.string.ai_engine_add_jev_engine
                    } else {
                        R.string.ai_engine_add_engine
                    }
                ),
            )
        }
    }
}

@Composable
fun AIEngineSettingsContent(
    component: AIEngineSettingsComponent,
    modifier: Modifier = Modifier,
    engineFilter: (AiEngine) -> Boolean = { true },
    emptyMessageRes: Int = R.string.ai_engine_list_empty,
    onManageLocalModels: (() -> Unit)? = null,
) {
    val allEngines by component.allEngines.collectAsState()
    val currentAIEngine by component.currentAIEngine.collectAsState()
    val fastAIEngine by component.fastAIEngine.collectAsState()
    val localOwnedEngineKeys by component.localOwnedEngineKeys.collectAsState()

    val coroutineScope = rememberCoroutineScope()

    var pendingDeleteEngine by remember { mutableStateOf<AiEngine?>(null) }

    LaunchedEffect(Unit) {
        component.ensureCatalogRefreshed()
    }

    val visibleEngines = allEngines.filter(engineFilter)
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppTheme.dimens.pageHorizontal),
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        ) {
            if (visibleEngines.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettingsSuggest,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(emptyMessageRes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                visibleEngines.forEach { engine ->
                    val isLocalOnDevice = engine.requestProtocol == AiRequestProtocol.LOCAL_ON_DEVICE
                    EngineListCard(
                        engine = engine,
                        isDefault = currentAIEngine.identityKey() == engine.identityKey(),
                        isFast = fastAIEngine.identityKey() == engine.identityKey(),
                        // 端侧本地模型统一在「本地」页管理文件与生命周期，避免误删 DB 行而残留磁盘权重
                        isLocalOwned = !isLocalOnDevice && localOwnedEngineKeys.contains(engine.identityKey()),
                        onClick = {
                            if (isLocalOnDevice) {
                                onManageLocalModels?.invoke()
                                    ?: component.onNavigate(Screen.LocalModelManagement)
                            } else {
                                component.onNavigate(
                                    Screen.AISettings(
                                        Screen.AISettings.Type.EngineDetail(
                                            engineName = engine.name,
                                            requestProtocol = engine.requestProtocol.name,
                                        )
                                    )
                                )
                            }
                        },
                        onDelete = { pendingDeleteEngine = engine },
                    )
                }
            }
        }
    }

    pendingDeleteEngine?.let { engine ->
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { pendingDeleteEngine = null },
            title = { Text(stringResource(R.string.ai_engine_delete_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.ai_engine_delete_confirm_message,
                        engine.title.ifBlank { engine.name })
                )
            },
            confirmButton = {
                OneBoxDangerButton(
                    text = stringResource(R.string.ai_engine_delete_action),
                    onClick = {
                        component.deleteLocalEngine(engine) { success ->
                            coroutineScope.launch {
                                if (success) {
                                    AppToastHost.showToast(
                                        getString(
                                            R.string.ai_engine_delete_success,
                                            engine.title.ifBlank { engine.name },
                                        )
                                    )
                                    pendingDeleteEngine = null
                                } else {
                                    AppToastHost.showFailureToast(
                                        getString(R.string.ai_engine_delete_failed)
                                    )
                                }
                            }
                        }
                    },
                )
            },
            dismissButton = {
                OneSecondaryButton(
                    text = stringResource(CoreR.string.button_cancel),
                    onClick = { pendingDeleteEngine = null },
                )
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EngineListCard(
    engine: AiEngine,
    isDefault: Boolean,
    isFast: Boolean,
    isLocalOwned: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    var showContextMenu by remember { mutableStateOf(false) }

    Box {
        OneBoxSectionCard(
            modifier = Modifier.clip(OneBoxDesignSystem.sectionCardShape)
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = if (isLocalOwned) {
                        { showContextMenu = true }
                    } else null,
                ),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    val brandIcon = providerBrandIcon(engine.name)
                    if (brandIcon != null) {
                        OneBoxLeadingIconBadge(
                            icon = brandIcon,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        )
                    } else {
                        val engineIcon = remember(engine.iconName) {
                            IconRegistry.resolve(engine.iconName) ?: com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettingsSuggest
                        }
                        OneBoxLeadingIconBadge(
                            icon = engineIcon,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        )
                    }
                    Spacer(modifier = Modifier.size(OneBoxDesignSystem.itemSpacing))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = engine.title,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        // 副标题展示当前选中模型名(品牌名 + 模型名, 不再展示引擎简介)
                        Text(
                            text = engine.model.title.ifBlank { engine.model.name },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        // Jev 引擎附加直连服务器地址摘要(去协议头), 便于区分多套官网配置;
                        // 未配置(走内置兜底链路)时不显示地址
                        if (engine.requestProtocol == AiRequestProtocol.JEV &&
                            engine.requestUrl.isNotBlank()
                        ) {
                            Text(
                                text = engine.requestUrl
                                    .removePrefix("https://")
                                    .removePrefix("http://")
                                    .trimEnd('/'),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (isDefault) {
                        EngineBadge(text = stringResource(R.string.ai_engine_role_default))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FlexBox(
                        modifier = Modifier.weight(1f),
                        config = {
                            wrap(FlexWrap.Wrap)
                            columnGap(8.dp)
                            rowGap(8.dp)
                        },
                    ) {
                    // 协议徽章:同名不同协议的引擎一眼能分开
                    EngineBadge(text = protocolBadgeLabel(engine.requestProtocol))
                    // 链路状态:可用 / 不可用(不可用红色警示);
                    // isUrlError(保存后静默连通性复查失败的标记)同样判为不可用
                    val routeAvailable = engine.hasAvailableChatRoute() && !engine.isUrlError
                    EngineBadge(
                        text = stringResource(
                            if (routeAvailable) R.string.ai_engine_status_available
                            else R.string.ai_engine_status_unavailable
                        ),
                        isError = !routeAvailable,
                    )
                    if (isFast) {
                        EngineBadge(text = stringResource(R.string.ai_engine_role_fast))
                    }
                    if (engine.hasDirectConnectionReady()) {
                        EngineBadge(text = stringResource(R.string.ai_engine_role_verified))
                    }
                    // 代理中转链路按模型倍率扣积分,展示当前选中模型的倍率;
                    // Jev 不暴露中转链路概念, 隐藏倍率与代理 badge, 仅保留直连标记
                    if (!engine.requestProtocol.isNonChat) {
                        if (engine.usesProxyRoute()) {
                            EngineBadge(text = engine.model.pointsMultiplierText())
                        }
                        // 链路标签按真实路由显示: 走 App 中转=代理(主色), 可直连官方=直连; 与"不可用"天然互斥
                        when {
                            engine.usesProxyRoute() -> EngineBadge(
                                text = stringResource(R.string.ai_engine_remote_badge),
                                isPrimary = true,
                            )
                            engine.canChatDirectly() -> EngineBadge(
                                text = stringResource(R.string.ai_engine_local_badge),
                            )
                        }
                    } else if (engine.canChatDirectly()) {
                        EngineBadge(text = stringResource(R.string.ai_engine_local_badge))
                    }
                    }
                    val isLocalOnDevice = engine.requestProtocol == AiRequestProtocol.LOCAL_ON_DEVICE
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(
                            if (isLocalOnDevice) R.string.ai_engine_manage_action
                            else R.string.ai_engine_edit_action
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        EnhancedDropdownMenu(
            alignToAnchor = true,
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false }
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.ai_engine_delete_action),
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    showContextMenu = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun protocolBadgeLabel(protocol: AiRequestProtocol): String {
    // 列表徽章用短名，完整名在详情页协议选择器里。
    // 兼容协议不能标成 OpenAI，否则其它厂商看起来像接错了服务。
    val res = when (protocol) {
        AiRequestProtocol.OPENAI_COMPATIBLE -> R.string.ai_engine_protocol_badge_openai
        AiRequestProtocol.RESPONSES_COMPATIBLE -> R.string.ai_engine_protocol_badge_responses
        AiRequestProtocol.ANTHROPIC_COMPATIBLE -> R.string.ai_engine_protocol_badge_anthropic
        AiRequestProtocol.OWN_PROXY -> R.string.ai_engine_protocol_badge_proxy
        AiRequestProtocol.LOCAL_ON_DEVICE -> R.string.ai_engine_protocol_badge_local
        AiRequestProtocol.JEV -> R.string.ai_engine_protocol_badge_jev
        AiRequestProtocol.PIKAFISH -> R.string.ai_engine_protocol_badge_pikafish
    }
    return stringResource(res)
}

@Composable
private fun EngineBadge(
    text: String,
    selected: Boolean = true,
    isError: Boolean = false,
    isPrimary: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val contentColor = when {
        isError -> MaterialTheme.colorScheme.onErrorContainer
        isPrimary -> MaterialTheme.colorScheme.onPrimaryContainer
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .clip(ThemeCorners(50))
            .then(if (onClick != null) Modifier.combinedClickable(onClick = onClick) else Modifier)
            .glassBackground(
                style = if (selected || isError) GlassStyle.Thin else GlassStyle.Regular,
                color = when {
                    isError -> MaterialTheme.colorScheme.errorContainer
                    isPrimary -> MaterialTheme.colorScheme.primaryContainer
                    selected -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainer
                },
                shape = ThemeCorners(50),
                borderWidth = 0.dp,
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
        )
    }
}

