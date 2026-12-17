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

package com.wanbaohe.decisionwheel.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.arkivanov.decompose.extensions.compose.stack.Children
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCasino
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.decisionwheel.R
import com.wanbaohe.decisionwheel.component.DecisionWheelRouterComponent
import com.wanbaohe.decisionwheel.component.WheelTab

@Composable
fun DecisionWheelRouterScreen(
    router: DecisionWheelRouterComponent
) {
    val stack by router.childStack.subscribeAsState()
    val tab by router.currentTab.collectAsState()

    // 栈顶是 Hub（未压栈进入转盘/编辑/列表页）时显示底部 tab 栏
    val showTabs = stack.active.configuration is DecisionWheelRouterComponent.Route.Hub

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (tab == WheelTab.HUB || !showTabs) {
                Children(
                    stack = router.childStack,
                    modifier = Modifier.fillMaxSize()
                ) { child ->
                    when (val instance = child.instance) {
                        DecisionWheelRouterComponent.Child.Hub ->
                            DecisionWheelHubScreen(router = router)

                        is DecisionWheelRouterComponent.Child.Spin ->
                            DecisionWheelSpinScreen(component = instance.component)

                        is DecisionWheelRouterComponent.Child.Editor ->
                            DecisionWheelEditorScreen(component = instance.component)

                        DecisionWheelRouterComponent.Child.WheelList ->
                            DecisionWheelListScreen(router = router)
                    }
                }
            } else {
                when (tab) {
                    WheelTab.HISTORY -> DecisionWheelHistoryScreen(router = router)
                    WheelTab.SETTINGS -> DecisionWheelSettingsScreen(router = router)
                    WheelTab.HUB -> Unit
                }
            }
        }

        if (showTabs) {
            DecisionWheelBottomBar(
                current = tab,
                onSelect = router::switchTab
            )
        }
    }
}

@Composable
private fun DecisionWheelBottomBar(
    current: WheelTab,
    onSelect: (WheelTab) -> Unit
) {
    val tabs = listOf(
        WheelTab.HUB to BottomNavItem(
            id = WheelTab.HUB.ordinal.toString(),
            label = stringResource(R.string.wheel_tab),
            icon = Icons.Outlined.LineCasino
        ),
        WheelTab.HISTORY to BottomNavItem(
            id = WheelTab.HISTORY.ordinal.toString(),
            label = stringResource(R.string.history),
            icon = Icons.Outlined.LineHistory
        ),
        WheelTab.SETTINGS to BottomNavItem(
            id = WheelTab.SETTINGS.ordinal.toString(),
            label = stringResource(R.string.wheel_settings),
            icon = Icons.Outlined.LineSettings
        )
    )

    BottomNavigationBar(
        items = tabs.map { it.second },
        selectedItemId = current.ordinal.toString(),
        onItemClick = { item ->
            val index = item.id.toIntOrNull() ?: return@BottomNavigationBar
            onSelect(tabs.getOrNull(index)?.first ?: return@BottomNavigationBar)
        },
        modifier = Modifier.fillMaxWidth()
    )
}
