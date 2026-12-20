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

package com.wanbaohe.gomoku.router

import com.wanbaohe.boardgame.R as BoardGameR
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import com.arkivanov.decompose.extensions.compose.stack.Children
import com.wanbaohe.boardgame.engine.EngineWeights
import com.wanbaohe.boardgame.model.BoardGameTab
import com.wanbaohe.boardgame.ui.BoardGameTabScaffold
import com.wanbaohe.boardgame.ui.OfflineEngineHeaderButton
import com.wanbaohe.boardgame.ui.OfflineEngineSheet
import com.wanbaohe.gomoku.R
import com.wanbaohe.gomoku.di.GomokuOnlineEntryPoint
import com.wanbaohe.gomoku.router.screenLogic.GomokuRouterComponent
import com.wanbaohe.gomoku.screen.GomokuAnalysisScreen
import com.wanbaohe.gomoku.screen.GomokuEmptyQuickPanel
import com.wanbaohe.gomoku.screen.GomokuGameScreen
import com.wanbaohe.gomoku.screen.GomokuLibraryScreen
import com.wanbaohe.gomoku.screen.GomokuSettingsScreen
import com.wanbaohe.gomoku.screen.GomokuPlayHomeScreen
import com.wanbaohe.gomoku.screen.NewGameDropMenu
import com.wanbaohe.gomoku.screen.OnlineMatchScreen
import dagger.hilt.android.EntryPointAccessors
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAnalytics
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSportsEsports

@Composable
fun GomokuRouterScreen(component: GomokuRouterComponent) {
    val childStack by component.childStack.subscribeAsState()
    val activeRoute = childStack.active.configuration
    val activeChild = childStack.active.instance
    val activeTab = component.tabOf(activeRoute)
    val localEngineState by component.engineState.collectAsState()
    var showOfflineEngineSheet by remember { mutableStateOf(false) }
    // Rapfi 权重仅 56 KB，首次进入五子棋时静默后台下载，下完自动切本地离线引擎
    LaunchedEffect(Unit) {
        if (component.isLocalEnginePackaged && localEngineState is EngineWeights.InstallState.NotInstalled) {
            component.localEngine.weights.startDownload()
        }
    }
    val cancelSetup: (() -> Unit)? = when (activeChild) {
        GomokuRouterComponent.Child.PlayHome ->
            if (component.preparationSetupDraft != null) component::cancelPreparationSetup else null
        is GomokuRouterComponent.Child.Game ->
            if (activeChild.component.setupDraft != null) activeChild.component::cancelSetup else null
        else -> null
    }
    val tabs = listOf(
        BoardGameTab(
            id = GomokuRouterComponent.Tab.Play.name,
            label = stringResource(BoardGameR.string.boardgame_tab_play),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSportsEsports,
        ),
        BoardGameTab(
            id = GomokuRouterComponent.Tab.Analyze.name,
            label = stringResource(BoardGameR.string.boardgame_tab_analyze),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAnalytics,
        ),
        BoardGameTab(
            id = GomokuRouterComponent.Tab.Library.name,
            label = stringResource(BoardGameR.string.boardgame_tab_library),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolder,
        ),
        BoardGameTab(
            id = GomokuRouterComponent.Tab.Settings.name,
            label = stringResource(BoardGameR.string.boardgame_tab_settings),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettings,
        ),
    )

    BoardGameTabScaffold(
        title = stringResource(R.string.gomoku_library_title),
        tabs = tabs,
        selectedTabId = activeTab.name,
        onTabSelected = { tab ->
            GomokuRouterComponent.Tab.entries
                .firstOrNull { it.name == tab.id }
                ?.let(component::selectTab)
        },
        onGoBack = {
            when {
                cancelSetup != null -> cancelSetup()
                component.canPop() -> component.navigateBack()
                else -> component.exitModule()
            }
        },
        onBack = {
            if (cancelSetup != null) cancelSetup() else component.navigateBack()
        },
        headerActions = if (activeTab != GomokuRouterComponent.Tab.Settings) {
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OfflineEngineHeaderButton(
                        packaged = component.isLocalEnginePackaged,
                        state = localEngineState,
                        onClick = { showOfflineEngineSheet = true },
                    )
                    NewGameDropMenu(component = component.libraryComponent)
                }
            }
        } else {
            null
        },
        showTabs = cancelSetup == null,
    ) {
        Children(
            stack = childStack,
            modifier = Modifier.fillMaxSize(),
        ) { child ->
            val contentModifier = Modifier.fillMaxSize()
            when (val instance = child.instance) {
                GomokuRouterComponent.Child.PlayHome -> GomokuPlayHomeScreen(component, contentModifier)

                GomokuRouterComponent.Child.AnalysisHome -> GomokuEmptyQuickPanel(
                    component = component.libraryComponent,
                    headline = stringResource(BoardGameR.string.boardgame_empty_analyze_title),
                    subline = stringResource(R.string.gomoku_empty_analyze_message),
                    modifier = contentModifier,
                )

                is GomokuRouterComponent.Child.Library -> GomokuLibraryScreen(
                    component = instance.component,
                    modifier = contentModifier,
                    showChrome = false,
                )

                is GomokuRouterComponent.Child.Game -> key(instance.component) {
                    GomokuGameScreen(
                        component = instance.component,
                        modifier = contentModifier,
                        showChrome = false,
                    )
                }

                is GomokuRouterComponent.Child.Analysis -> key(instance.component) {
                    GomokuAnalysisScreen(
                        component = instance.component,
                        modifier = contentModifier,
                        showChrome = false,
                    )
                }

                GomokuRouterComponent.Child.Settings -> GomokuSettingsScreen(
                    component = component,
                    modifier = contentModifier,
                )
            }
        }
    }

    val pendingJoinRoomId = component.pendingJoinRoomId
    if (pendingJoinRoomId.isNotBlank()) {
        val context = LocalContext.current
        val entryPoint = remember {
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                GomokuOnlineEntryPoint::class.java,
            )
        }
        val onlinePlay = remember { entryPoint.gomokuOnlinePlayUseCase() }

        OnlineMatchScreen(
            onlinePlay = onlinePlay,
            onDismiss = component::clearPendingJoinRoom,
            onMatchReady = { roomId, mySide, opponentName, opponentAvatarUrl, initialFen ->
                component.clearPendingJoinRoom()
                component.libraryComponent.createOnlineGame(roomId, mySide, opponentName, opponentAvatarUrl, initialFen)
            },
            initialRoomId = pendingJoinRoomId,
        )
    }
    OfflineEngineSheet(
        visible = showOfflineEngineSheet,
        engineName = component.localEngine.title,
        packaged = component.isLocalEnginePackaged,
        weights = component.localEngine.weights,
        onDismiss = { showOfflineEngineSheet = false },
    )
}
