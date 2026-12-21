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

package com.wanbaohe.app.app_screen

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.model.HomeTabKey
import com.shifenmiao.online.component.ItemListComponent
import com.shifenmiao.online.component.PlaygroundComponent
import com.shifenmiao.online.screen.HomeContent
import com.t8rin.imagetoolbox.core.domain.performance.StartupTrace
import com.wanbaohe.app.components.MainLayout
import com.wanbaohe.app.daily.component.DailyHubComponent
import com.wanbaohe.app.daily.ui.DailyTabScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NewAppScreen(
    appComponent: AppComponent,
    itemListComponent: ItemListComponent,
    playgroundComponent: PlaygroundComponent,
    dailyHubComponentProvider: () -> DailyHubComponent,
    initialTab: HomeTabKey? = null,
) {
    val topAppBarState = rememberTopAppBarState()
    var initializedCollapsed by rememberSaveable { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    var headerAnimJob by remember { mutableStateOf<Job?>(null) }
    val homeHeaderRevealToken by appComponent.homeHeaderRevealToken.collectAsState()

    fun animateHeaderTo(targetOffset: Float) {
        val limit = topAppBarState.heightOffsetLimit
        if (limit >= 0f) return
        val clampedTarget = targetOffset.coerceIn(limit, 0f)
        headerAnimJob?.cancel()
        headerAnimJob = coroutineScope.launch {
            animate(
                initialValue = topAppBarState.heightOffset,
                targetValue = clampedTarget,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { value, _ ->
                topAppBarState.heightOffset = value
            }
        }
    }

    LaunchedEffect(Unit) {
        StartupTrace.markOnce("new_app_screen_composed", "NewAppScreen.composed")
    }

    LaunchedEffect(topAppBarState.heightOffsetLimit) {
        if (!initializedCollapsed && topAppBarState.heightOffsetLimit < 0f) {
            topAppBarState.heightOffset = topAppBarState.heightOffsetLimit
            initializedCollapsed = true
        }
    }

    // 新手外观弹窗关闭后，平滑展开首页大标题露出机器人并配合一次性气泡打招呼
    LaunchedEffect(homeHeaderRevealToken) {
        if (homeHeaderRevealToken > 0) {
            delay(220L)
            animateHeaderTo(0f)
        }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topAppBarState)
    MainLayout(
        appComponent = appComponent,
        scrollBehavior = scrollBehavior,
        topAppBarState = topAppBarState,
        onTitleClick = {
            val target = if (topAppBarState.collapsedFraction > 0.5f) {
                0f
            } else {
                topAppBarState.heightOffsetLimit
            }
            animateHeaderTo(target)
        },
    ) {
        HomeContent(
            itemListComponent = itemListComponent,
            playgroundComponent = playgroundComponent,
            onAiCreate = appComponent::showAIChat,
            initialTab = initialTab,
            dailyTabContent = {
                val dailyComponent = remember(dailyHubComponentProvider) {
                    dailyHubComponentProvider()
                }
                DailyTabScreen(component = dailyComponent)
            },
        )
    }
}