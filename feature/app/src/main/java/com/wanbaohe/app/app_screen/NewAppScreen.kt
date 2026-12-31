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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.robot.RobotController
import com.shifenmiao.model.HomeTabKey
import com.shifenmiao.online.component.ItemListComponent
import com.shifenmiao.online.component.PlaygroundComponent
import com.shifenmiao.online.screen.HomeContent
import com.t8rin.imagetoolbox.core.domain.performance.StartupTrace
import com.wanbaohe.app.atelier.AtelierHeroHeader
import com.wanbaohe.app.atelier.HorizontalAtelierHeader
import com.wanbaohe.app.atelier.UnifiedCommandBar
import com.wanbaohe.app.daily.component.DailyHubComponent
import com.wanbaohe.app.daily.ui.DailyTabScreen
import com.wanbaohe.app.navigation.LocalNavigationContentHostMetrics
import com.wanbaohe.core.ui.utils.helper.isShellPortraitOrientationAsState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** 非快照坐标缓存，避免 `onGloballyPositioned` 写回时触发 `NewAppScreen` 额外重组。 */
private class DockCoordsHolder {
    var screenRoot: LayoutCoordinates? = null
    var dockSlot: LayoutCoordinates? = null
}

private data class RobotDockSyncFlags(
    val disabled: Boolean,
    val hasBeenDragged: Boolean,
    val visible: Boolean,
)

@Composable
fun NewAppScreen(
    appComponent: AppComponent,
    itemListComponent: ItemListComponent,
    playgroundComponent: PlaygroundComponent,
    dailyHubComponentProvider: () -> DailyHubComponent,
    initialTab: HomeTabKey? = null,
) {
    val isPortrait by isShellPortraitOrientationAsState()
    val uiState by appComponent.uiState.collectAsState()
    // 仅订阅影响停靠同步的 3 个布尔位，避免滚屏折叠标题栏或拖拽更新坐标时引发首页整页二次重组
    val robotDockSyncFlags = remember(appComponent) {
        appComponent.robotState
            .map { RobotDockSyncFlags(it.disabled, it.hasBeenDragged, it.visible) }
            .distinctUntilChanged()
    }.collectAsState(
        initial = appComponent.robotState.value.let {
            RobotDockSyncFlags(it.disabled, it.hasBeenDragged, it.visible)
        },
    ).value
    val homeHeaderRevealToken by appComponent.homeHeaderRevealToken.collectAsState()
    val externalHomeTabRequest by appComponent.homeTabRequest.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    // 竖屏标题折叠比例（0f = 大标题，1f = 紧凑吸顶标题）：
    // 上滑即平滑收敛为紧凑顶栏，点击品牌名或下拉可重新展开。
    val collapsePxLimit = with(density) { 64.dp.toPx().coerceAtLeast(1f) }
    var collapseProgress by rememberSaveable { mutableFloatStateOf(0f) }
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

    // 记录首页根节点与停靠槽位坐标；通过静态宿主原点 + 页内局部偏移剥离返回转场 slide/scale 变形
    val hostMetrics = LocalNavigationContentHostMetrics.current
    val coordsHolder = remember { DockCoordsHolder() }
    DisposableEffect(Unit) {
        onDispose {
            coordsHolder.screenRoot = null
            coordsHolder.dockSlot = null
            RobotController.clearSearchAnchor()
        }
    }

    val syncDockSlot: (LayoutCoordinates) -> Unit = remember(density, appComponent, hostMetrics, coordsHolder) {
        { coords ->
            if (coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
                val rootCoords = coordsHolder.screenRoot
                val hostRootSize = hostMetrics.rootSize
                val localOffset = if (rootCoords != null && rootCoords.isAttached &&
                    hostRootSize.width > 0 && hostRootSize.height > 0
                ) {
                    runCatching { rootCoords.localPositionOf(coords, Offset.Zero) }.getOrNull()
                } else {
                    null
                }
                if (localOffset != null) {
                    RobotController.updateRobotDockSlot(
                        slotTopLeftInRoot = hostMetrics.originInRoot + localOffset,
                        slotSize = coords.size,
                        screenSize = hostRootSize,
                        localDensity = density,
                        appComponent = appComponent,
                    )
                } else {
                    RobotController.updateRobotDockSlot(
                        slotCoordinates = coords,
                        localDensity = density,
                        appComponent = appComponent,
                    )
                }
            }
        }
    }

    val onDockSlotPositioned: (LayoutCoordinates) -> Unit = remember(syncDockSlot, coordsHolder) {
        { coords ->
            coordsHolder.dockSlot = coords
            syncDockSlot(coords)
        }
    }

    LaunchedEffect(
        hostMetrics.originInRoot,
        hostMetrics.rootSize,
        isPortrait,
        robotDockSyncFlags,
    ) {
        val coords = coordsHolder.dockSlot
        if (coords != null && coords.isAttached) {
            syncDockSlot(coords)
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

    // 响应跨页面跳转至指定首页子 Tab（如浏览器「网址导航 → 全部」直达首页「网址」Tab）
    LaunchedEffect(externalHomeTabRequest) {
        val req = externalHomeTabRequest ?: return@LaunchedEffect
        selectTabToken += 1
        selectTabRequest = selectTabToken to req.second
        appComponent.consumeHomeTabRequest(req.first)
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
            .onGloballyPositioned { coords ->
                val wasUnset = coordsHolder.screenRoot == null
                coordsHolder.screenRoot = coords
                if (wasUnset) {
                    coordsHolder.dockSlot?.let { syncDockSlot(it) }
                }
            }
            .nestedScroll(nestedScrollConnection),
    ) {
        if (isPortrait) {
            AtelierHeroHeader(
                collapsedFraction = collapseProgress,
                onDockSlotPositioned = onDockSlotPositioned,
                onTitleClick = {
                    animateCollapseTo(if (collapseProgress > 0.5f) 0f else 1f)
                },
            )

            UnifiedCommandBar(
                appComponent = appComponent,
                drawerOpen = uiState.showDrawer,
                showDensityToggle = activeTabSupportsDensity,
                collapsedFraction = collapseProgress,
            )
        } else {
            HorizontalAtelierHeader(
                appComponent = appComponent,
                showDensityToggle = activeTabSupportsDensity,
                onDockSlotPositioned = onDockSlotPositioned,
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
        )
    }
}
