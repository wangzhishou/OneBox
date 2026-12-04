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

package com.wanbaohe.bookkeeping.screen

import com.wanbaohe.core.ui.widget.glass.GlassIconButton

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shifenmiao.common.ui.BaseScreen
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.bookkeeping.R
import com.wanbaohe.bookkeeping.component.BookkeepingComponent
import com.wanbaohe.bookkeeping.model.BookkeepingTab
import com.wanbaohe.bookkeeping.screen.tab.DetailTab
import com.wanbaohe.bookkeeping.screen.tab.SettingsTab
import com.wanbaohe.bookkeeping.screen.tab.StatsTab
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePieChart
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewList

// ─────────────────────────────────────────────────────────────────────────────
// 记账本屏幕入口
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun BookkeepingScreen(
    component: BookkeepingComponent,
    onGoBack: () -> Unit,
) {
    val uiState by component.uiState.collectAsState()

    BaseScreen(
        title = {
            Text(
                text = when (uiState.currentTab) {
                    BookkeepingTab.DETAIL -> stringResource(R.string.bookkeeping_title)
                    BookkeepingTab.STATS -> stringResource(R.string.bookkeeping_tab_stats)
                    BookkeepingTab.SETTINGS -> stringResource(R.string.bookkeeping_tab_settings)
                }
            )
        },
        onGoBack = onGoBack,
        actions = {
            GlassIconButton(onClick = component::navigateToAddRecord) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.bookkeeping_add_record),
                )
            }
        },
        supportGlassEffect = true,
        content = {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    when (uiState.currentTab) {
                        BookkeepingTab.DETAIL -> DetailTab(
                            component = component,
                            modifier = Modifier.fillMaxSize()
                        )

                        BookkeepingTab.STATS -> StatsTab(
                            component = component,
                            modifier = Modifier.fillMaxSize()
                        )

                        BookkeepingTab.SETTINGS -> SettingsTab(
                            component = component,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                BottomTabs(current = uiState.currentTab, onSelect = component::switchTab)
            }
        },
        showNavigationBarsPadding = false,
    )
}


// ─────────────────────────────────────────────────────────────────────────────
// 底部导航栏
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun BottomTabs(
    current: BookkeepingTab,
    onSelect: (BookkeepingTab) -> Unit,
) {
    val tabs = listOf(
        BookkeepingTab.DETAIL to BottomNavItem(
            id = BookkeepingTab.DETAIL.name,
            label = stringResource(R.string.bookkeeping_tab_detail),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineViewList,
            contentDescription = stringResource(R.string.bookkeeping_tab_detail),
        ),
        BookkeepingTab.STATS to BottomNavItem(
            id = BookkeepingTab.STATS.name,
            label = stringResource(R.string.bookkeeping_tab_stats),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePieChart,
            contentDescription = stringResource(R.string.bookkeeping_tab_stats),
        ),
        BookkeepingTab.SETTINGS to BottomNavItem(
            id = BookkeepingTab.SETTINGS.name,
            label = stringResource(R.string.bookkeeping_tab_settings),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettings,
            contentDescription = stringResource(R.string.bookkeeping_tab_settings),
        ),
    )

    BottomNavigationBar(
        items = tabs.map { it.second },
        selectedItemId = current.name,
        onItemClick = { item ->
            tabs.firstOrNull { it.second.id == item.id }?.first?.let(onSelect)
        },
        modifier = Modifier.fillMaxWidth(),
        showBar = true,
    )
}
