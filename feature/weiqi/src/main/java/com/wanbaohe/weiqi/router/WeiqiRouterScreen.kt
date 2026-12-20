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

package com.wanbaohe.weiqi.router

import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.*
import com.wanbaohe.boardgame.R as B
import com.wanbaohe.boardgame.model.BoardGameTab
import com.wanbaohe.boardgame.ui.BoardGameTabScaffold
import com.wanbaohe.boardgame.ui.OfflineEngineHeaderButton
import com.wanbaohe.boardgame.ui.OfflineEngineSheet
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.weiqi.screen.*

@Composable
fun WeiqiRouterScreen(component: WeiqiRouterComponent) {
    var panel by remember { mutableStateOf<Panel?>(null) }
    var showOfflineEngineSheet by remember { mutableStateOf(false) }
    val localEngineState by component.engineState.collectAsState()
    DisposableEffect(panel != null) {
        component.setPanelOpen(panel != null)
        onDispose { component.setPanelOpen(false) }
    }
    val tabs = listOf(
        BoardGameTab(Tab.PLAY.name, stringResource(B.string.boardgame_tab_play), Icons.Outlined.LineSportsEsports),
        BoardGameTab(Tab.ANALYSIS.name, stringResource(B.string.boardgame_tab_analyze), Icons.Outlined.LineAnalytics),
        BoardGameTab(Tab.HISTORY.name, stringResource(B.string.boardgame_tab_library), Icons.Outlined.LineFolder),
        BoardGameTab(Tab.SETTINGS.name, stringResource(B.string.boardgame_tab_settings), Icons.Outlined.LineSettings),
    )
    BoardGameTabScaffold(
        title = stringResource(if (component.setup == null) R.string.weiqi_title else B.string.boardgame_setup_title),
        tabs = tabs,
        selectedTabId = component.tab.name,
        onTabSelected = { component.select(Tab.valueOf(it.id)) },
        onGoBack = component::back,
        onBack = component::back,
        showTabs = component.setup == null,
        headerActions = {
            if (component.setup == null && component.ready) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OfflineEngineHeaderButton(
                        packaged = component.isLocalEnginePackaged,
                        state = localEngineState,
                        onClick = { showOfflineEngineSheet = true },
                    )
                    GlassIconButton(onClick = { panel = Panel.NEW }, enabled = !component.busy) {
                        Icon(Icons.Outlined.Add, stringResource(R.string.weiqi_new_game))
                    }
                }
            }
        },
    ) {
        when {
            !component.ready -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            component.setup != null -> SetupScreen(component, requireNotNull(component.setup))
            component.tab == Tab.PLAY -> PlayScreen(component) { panel = it }
            component.tab == Tab.ANALYSIS -> AnalysisScreen(component) { panel = it }
            component.tab == Tab.HISTORY -> HistoryScreen(component) { panel = it }
            else -> SettingsScreen(component)
        }
    }
    WeiqiDialogs(component, panel) { panel = it }
    OfflineEngineSheet(
        visible = showOfflineEngineSheet,
        engineName = component.localEngine.title,
        packaged = component.isLocalEnginePackaged,
        weights = component.localEngine.weights,
        onDismiss = { showOfflineEngineSheet = false },
    )
    StoneSound(component.soundEvent)
}
