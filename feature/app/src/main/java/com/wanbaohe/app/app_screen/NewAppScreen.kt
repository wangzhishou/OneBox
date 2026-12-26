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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.robot.RobotController
import com.shifenmiao.model.HomeTabKey
import com.shifenmiao.online.component.ItemListComponent
import com.shifenmiao.online.component.PlaygroundComponent
import com.shifenmiao.online.screen.HomeContent
import com.t8rin.imagetoolbox.core.domain.performance.StartupTrace
import com.wanbaohe.app.atelier.AtelierHeroHeader
import com.wanbaohe.app.atelier.HorizontalAtelierHeader
import com.wanbaohe.app.atelier.LocalTodayWhisperLine
import com.wanbaohe.app.atelier.UnifiedCommandBar
import com.wanbaohe.app.daily.component.DailyHubComponent
import com.wanbaohe.app.daily.ui.DailyTabScreen
import com.wanbaohe.app.hub.HubHostMode
import com.wanbaohe.app.hub.favorites.FavoritesHubComponent
import com.wanbaohe.app.hub.favorites.FavoritesHubContent
import com.wanbaohe.app.hub.recent.RecentHubComponent
import com.wanbaohe.app.hub.recent.RecentHubContent
import com.wanbaohe.core.ui.utils.helper.isShellPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NewAppScreen(
    appComponent: AppComponent,
    itemListComponent: ItemListComponent,
    playgroundComponent: PlaygroundComponent,
    dailyHubComponentProvider: () -> DailyHubComponent,
    favoritesHubComponentProvider: () -> FavoritesHubComponent,
    recentHubComponentProvider: () -> RecentHubComponent,
    initialTab: HomeTabKey? = null,
) {
    val isPortrait by isShellPortraitOrientationAsState()
    val uiState by appComponent.uiState.collectAsState()
    val robotState by appComponent.robotState.collectAsState()
    val homeHeaderRevealToken by appComponent.homeHeaderRevealToken.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val onNavigate = LocalOnNavigate.current
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // 每次回到前台刷新时钟/日期刻度，避免跨午夜或跨昼夜时段仍停留旧日期/旧问候
    var clockRefreshTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                clockRefreshTick += 1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val todayWhisperLine = LocalTodayWhisperLine.current

    // 竖屏门厅折叠比例（0f = 开放展开态，1f = 极简吸顶态）：
    // 日常冷启动默认收起（1f），保证首屏直达最高工具密度；仅首次引导完成（homeHeaderRevealToken）或用户下拉/点标题展开。
    val collapsePxLimit = with(density) { 88.dp.toPx().coerceAtLeast(1f) }
    var collapseProgress by rememberSaveable { mutableFloatStateOf(1f) }
    var collapseAnimateJob by remember { mutableStateOf<Job?>(null) }

    fun animateCollapseTo(target: Float) {
        collapseAnimateJob?.cancel()
        collapseAnimateJob = coroutineScope.launch {
            animate(
                initialValue = collapseProgress,
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { value, _ ->
                collapseProgress = value
            }
        }
    }

    var activeTabSupportsDensity by rememberSaveable { mutableStateOf(true) }
    var selectTabRequest by remember { mutableStateOf<Pair<Int, HomeTabKey>?>(null) }
    var selectTabToken by remember { mutableIntStateOf(0) }

    // 记录最新停靠槽位坐标；离开首页时释放引用并清理搜索锚点
    var lastDockCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            lastDockCoords = null
            RobotController.clearSearchAnchor()
        }
    }

    val onDockSlotPositioned: (LayoutCoordinates) -> Unit = remember(density, appComponent) {
        { coords ->
            lastDockCoords = coords
            RobotController.updateRobotDockSlot(
                slotCoordinates = coords,
                localDensity = density,
                appComponent = appComponent,
            )
        }
    }

    LaunchedEffect(isPortrait, robotState.disabled, robotState.hasBeenDragged) {
        val coords = lastDockCoords
        if (coords != null && coords.isAttached) {
            RobotController.updateRobotDockSlot(
                slotCoordinates = coords,
                localDensity = density,
                appComponent = appComponent,
            )
        }
    }

    LaunchedEffect(Unit) {
        StartupTrace.markOnce("new_app_screen_composed", "NewAppScreen.composed")
    }

    // 新手外观引导完成后自动展开门厅，露出停靠机器人并触发一次性打招呼气泡
    LaunchedEffect(homeHeaderRevealToken) {
        if (homeHeaderRevealToken > 0) {
            delay(200L)
            animateCollapseTo(0f)
        }
    }

    fun jumpToDailyTab() {
        selectTabToken += 1
        selectTabRequest = selectTabToken to HomeTabKey.TEXT
    }

    val nestedScrollConnection = remember(collapsePxLimit, isPortrait) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!isPortrait) return Offset.Zero
                val dy = available.y
                if (dy < 0f && collapseProgress < 1f) {
                    collapseAnimateJob?.cancel()
                    val current = collapseProgress
                    val next = (current - dy / collapsePxLimit).coerceIn(0f, 1f)
                    val consumed = (current - next) * collapsePxLimit
                    collapseProgress = next
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!isPortrait) return Offset.Zero
                val dy = available.y
                if (dy > 0f && collapseProgress > 0f) {
                    collapseAnimateJob?.cancel()
                    val current = collapseProgress
                    val next = (current - dy / collapsePxLimit).coerceIn(0f, 1f)
                    val consumedY = (current - next) * collapsePxLimit
                    collapseProgress = next
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
    ) {
        if (isPortrait) {
            AtelierHeroHeader(
                collapsedFraction = collapseProgress,
                whisperLine = todayWhisperLine,
                clockRefreshTick = clockRefreshTick,
                onDockSlotPositioned = onDockSlotPositioned,
                onEyebrowClick = ::jumpToDailyTab,
                onTitleClick = {
                    animateCollapseTo(if (collapseProgress > 0.5f) 0f else 1f)
                },
                onWhisperClick = { onNavigate(Screen.DailyWhisper) },
            )

            UnifiedCommandBar(
                appComponent = appComponent,
                drawerOpen = uiState.showDrawer,
                showDensityToggle = activeTabSupportsDensity,
            )
        } else {
            HorizontalAtelierHeader(
                appComponent = appComponent,
                clockRefreshTick = clockRefreshTick,
                showDensityToggle = activeTabSupportsDensity,
                onDockSlotPositioned = onDockSlotPositioned,
                onEyebrowClick = ::jumpToDailyTab,
            )
        }

        HomeContent(
            itemListComponent = itemListComponent,
            playgroundComponent = playgroundComponent,
            onAiCreate = appComponent::showAIChat,
            initialTab = initialTab,
            selectTabRequest = selectTabRequest,
            onActiveTabSupportsDensityChange = { activeTabSupportsDensity = it },
            dailyTabContent = {
                val dailyComponent = remember(dailyHubComponentProvider) {
                    dailyHubComponentProvider()
                }
                DailyTabScreen(component = dailyComponent)
            },
            favoritesTabContent = { isActive, onExploreTools ->
                val favoritesComponent = remember(favoritesHubComponentProvider) {
                    favoritesHubComponentProvider()
                }
                FavoritesHubContent(
                    component = favoritesComponent,
                    hostMode = HubHostMode.HOME_TAB,
                    isActive = isActive,
                    onExploreTools = onExploreTools,
                )
            },
            recentTabContent = { isActive ->
                val recentComponent = remember(recentHubComponentProvider) {
                    recentHubComponentProvider()
                }
                RecentHubContent(
                    component = recentComponent,
                    hostMode = HubHostMode.HOME_TAB,
                    isActive = isActive,
                )
            },
        )
    }
}
