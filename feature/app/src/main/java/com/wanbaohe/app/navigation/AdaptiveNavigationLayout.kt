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

package com.wanbaohe.app.navigation

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import com.wanbaohe.core.ui.widget.enhanced.OverlayScrimAlpha
import com.wanbaohe.core.ui.widget.enhanced.behindCreatePanel
import com.wanbaohe.core.ui.widget.enhanced.isOverlayGlassAvailable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.arkivanov.decompose.extensions.compose.stack.Children
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import com.arkivanov.decompose.router.stack.ChildStack
import com.shifenmiao.ai.component.AIChatComponent
import com.shifenmiao.ai.screen.AIChatBody
import com.shifenmiao.base.utils.Navigation
import com.shifenmiao.common.components.ImportProgressDialog
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.domain.performance.StartupTrace
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawer
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.tencent.mmkv.MMKV
import com.wanbaohe.core.ui.atelier.LocalLandscapeAssistantExpanded
import com.wanbaohe.core.ui.atelier.LocalLandscapeAssistantSend
import com.wanbaohe.core.ui.atelier.LocalLandscapeAssistantToggle
import com.wanbaohe.core.ui.utils.animation.toolboxPredictiveBackAnimation
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.utils.helper.isShellPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.navigation.LandscapeShellMode
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.navigation.landscapeShellMode
import com.wanbaohe.core.ui.utils.navigation.locksLandscapeOnCompact
import com.wanbaohe.core.ui.utils.navigation.locksPortraitOnCompact
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassLoadingIndicator
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.other.LockScreenOrientation
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.t8rin.imagetoolbox.feature.root.presentation.components.navigation.NavigationChild
import com.t8rin.imagetoolbox.feature.root.presentation.screenLogic.RootComponent
import com.wanbaohe.app.components.AddMenuFloatingPanel
import com.wanbaohe.app.components.AppBottomNavigationBar
import com.wanbaohe.app.components.NavigationRailBar
import com.wanbaohe.app.components.RailNavigationItem
import com.wanbaohe.app.ui.MainBackHandler
import com.shifenmiao.core.constants.Constants.DRAWER_WIDTH
import kotlinx.coroutines.launch
import java.util.Date
import kotlin.math.abs
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft

// 横屏助手栏宽度: 收敛至 30%（280..380dp），中宽屏给主内容区留出完整双列宽度
private const val AssistantPaneWidthRatio = 0.30f
private val AssistantPaneMinWidth = 280.dp
private val AssistantPaneMaxWidth = 380.dp
private val WidePadDefaultExpandThreshold = 1000.dp

private const val PAD_PANE_MMKV_ID = "onebox_home_atelier_prefs"
private const val KEY_PAD_ASSISTANT_EXPANDED = "pad_assistant_pane_expanded"
private const val KEY_PAD_ASSISTANT_USER_SET = "pad_assistant_pane_user_set"

// 仅手机/compact 设备锁定竖屏；Pad/大屏保留横屏弹性工作台
private const val CompactDeviceMaxSmallestWidthDp = 600

// 导航状态数据类
@Immutable
private data class NavigationState(
    val currentScreen: Screen?,
    val isShowBottomBar: Boolean,
    val currentTabIndex: Int,
    val bottomBarHeight: androidx.compose.ui.unit.Dp
)

@Composable
fun AdaptiveNavigationLayout(
    rootComponent: RootComponent,
    appComponent: AppComponent,
) {
    val childStack by rootComponent.childStack.subscribeAsState()
    val navigationState = rememberNavigationState(childStack)
    val isPortrait by isShellPortraitOrientationAsState()
    val tabEntries = Navigation.rememberTabEntries()
    val currentScreen = childStack.active.configuration
    var addMenuExpanded by rememberSaveable { mutableStateOf(false) }

    val isCompactDevice = LocalConfiguration.current.smallestScreenWidthDp < CompactDeviceMaxSmallestWidthDp
    if (isCompactDevice) {
        when {
            currentScreen.locksPortraitOnCompact ->
                LockScreenOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
            currentScreen.locksLandscapeOnCompact ->
                LockScreenOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
            else -> Unit
        }
    }

    DrawerNavigationContainer(
        appComponent = appComponent,
        rootComponent = rootComponent,
        currentScreen = currentScreen,
    ) {
        if (isPortrait) {
            NavigationBottomLayout(
                childStack = childStack,
                rootComponent = rootComponent,
                appComponent = appComponent,
                navigationState = navigationState,
                tabEntries = tabEntries,
                addMenuExpanded = addMenuExpanded,
                onAddMenuExpandedChange = { addMenuExpanded = it },
            )
        } else {
            NavigationRailLayout(
                appComponent = appComponent,
                childStack = childStack,
                rootComponent = rootComponent,
                currentScreen = currentScreen,
                navigationState = navigationState,
                tabEntries = tabEntries,
                addMenuExpanded = addMenuExpanded,
                onAddMenuExpandedChange = { addMenuExpanded = it },
            )
        }
    }

    // 在主导航返回处理之后注册，优先关闭新建浮层。
    BackHandler(enabled = addMenuExpanded) { addMenuExpanded = false }
    ImportProgressDialog(appComponent)
}

@Composable
private fun rememberNavigationState(
    childStack: ChildStack<Screen, NavigationChild>
): NavigationState {
    val currentScreen = remember(childStack) { childStack.items.lastOrNull()?.configuration }
    val tabEntries = Navigation.rememberTabEntries()
    val isShowBottomBar by remember(tabEntries, currentScreen) {
        derivedStateOf { Navigation.isShowBottomBar(currentScreen, tabEntries) }
    }
    val currentTabIndex by remember(tabEntries, currentScreen) {
        derivedStateOf { Navigation.getTopLevelDestinationIndex(currentScreen, tabEntries) }
    }

    // 将 @Composable 调用移到 remember 外部
    val navigationHeight = AppTheme.dimens.navigationHeight
    return remember(currentScreen, isShowBottomBar, currentTabIndex, navigationHeight) {
        NavigationState(currentScreen, isShowBottomBar, currentTabIndex, navigationHeight)
    }
}


@Composable
private fun DrawerNavigationContainer(
    appComponent: AppComponent,
    rootComponent: RootComponent,
    currentScreen: Screen,
    content: @Composable () -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val uiState by appComponent.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    // 抽屉固定从右侧滑出(外层强制 Rtl),但页面内容要跟随语言:阿语 RTL、其余 LTR。
    val contentLayoutDirection = LocalLayoutDirection.current

    val onCloseDrawer = remember(scope, appComponent, drawerState) {
        {
            scope.launch {
                appComponent.hideDrawer()
                drawerState.close()
            }
        }
    }

    val density = LocalDensity.current
    val closedAnchorOffset = remember(density) { -with(density) { DRAWER_WIDTH.toPx() } }
    // settledValue 在抽屉未停稳打开就被划回时不会变化，必须结合实际位移判断抽屉真正关到位
    val isDrawerClosedAtAnchor by remember(drawerState, closedAnchorOffset) {
        derivedStateOf {
            val offset = drawerState.currentOffset
            drawerState.targetValue == DrawerValue.Closed &&
                !offset.isNaN() &&
                abs(offset - closedAnchorOffset) <= 0.5f
        }
    }

    DrawerStateEffects(
        drawerState = drawerState,
        appComponent = appComponent,
        showDrawer = uiState.showDrawer,
        isDrawerClosedAtAnchor = isDrawerClosedAtAnchor,
        allowRobot = currentScreen is Screen.NewApp,
    )

    LocalLayoutDirection.ProvidesValue(LayoutDirection.Rtl) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                DrawerContentWrapper(
                    appComponent = appComponent,
                    onCloseDrawer = onCloseDrawer,
                    contentLayoutDirection = contentLayoutDirection,
                )
            },
            gesturesEnabled = uiState.showDrawer || !isDrawerClosedAtAnchor,
            scrimColor = if (isOverlayGlassAvailable()) {
                MaterialTheme.colorScheme.scrim.copy(alpha = OverlayScrimAlpha)
            } else {
                DrawerDefaults.scrimColor
            }
        ) {
            Box(Modifier.fillMaxSize().behindCreatePanel(uiState.showDrawer)) {
                LocalLayoutDirection.ProvidesValue(contentLayoutDirection) {
                    content()
                    MainBackHandler(
                        drawerState = drawerState,
                        rootComponent = rootComponent,
                        currentScreen = currentScreen
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerStateEffects(
    drawerState: DrawerState,
    appComponent: AppComponent,
    showDrawer: Boolean,
    isDrawerClosedAtAnchor: Boolean,
    allowRobot: Boolean,
) {
    LaunchedEffect(showDrawer, allowRobot) {
        if (showDrawer) {
            appComponent.toggleRobotVisibility(false)
            if (drawerState.targetValue != DrawerValue.Open) drawerState.open()
        } else {
            if (drawerState.targetValue != DrawerValue.Closed) drawerState.close()
            if (allowRobot) appComponent.restoreRobotVisibility()
        }
    }

    LaunchedEffect(isDrawerClosedAtAnchor) {
        if (isDrawerClosedAtAnchor && appComponent.uiState.value.showDrawer) {
            appComponent.hideDrawer()
        }
    }
}

@Composable
private fun NavigationBottomLayout(
    childStack: ChildStack<Screen, NavigationChild>,
    rootComponent: RootComponent,
    appComponent: AppComponent,
    navigationState: NavigationState,
    tabEntries: List<Screen>,
    addMenuExpanded: Boolean,
    onAddMenuExpandedChange: (Boolean) -> Unit,
) {
    val isKeyboardOpen = rememberIsKeyboardOpen()
    BottomNavigationLayout(
        childStack = childStack,
        rootComponent = rootComponent,
        navigationState = navigationState,
        tabEntries = tabEntries,
        isKeyboardOpen = isKeyboardOpen,
        appComponent = appComponent,
        addMenuExpanded = addMenuExpanded,
        onAddMenuExpandedChange = onAddMenuExpandedChange,
    )
}

@Composable
private fun rememberIsKeyboardOpen(): Boolean {
    val density = LocalDensity.current
    val windowIme = WindowInsets.ime

    return remember {
        derivedStateOf { windowIme.getBottom(density) > 0 }
    }.value
}

@Composable
private fun NavigationRailLayout(
    childStack: ChildStack<Screen, NavigationChild>,
    rootComponent: RootComponent,
    currentScreen: Screen,
    navigationState: NavigationState,
    tabEntries: List<Screen>,
    appComponent: AppComponent,
    addMenuExpanded: Boolean,
    onAddMenuExpandedChange: (Boolean) -> Unit,
) {
    val isContentOnly = currentScreen.landscapeShellMode == LandscapeShellMode.ContentOnly
    val canHostAssistantPane = !isContentOnly &&
        currentScreen !is Screen.AITabChatScreen &&
        currentScreen !is Screen.AiChatScreen
    val overlayBottomPadding =
        WindowInsets.systemBars.asPaddingValues().calculateBottomPadding() + 24.dp
    val windowWidth = LocalWindowInfo.current.containerDpSize.width
    val assistantPaneWidth = (windowWidth * AssistantPaneWidthRatio)
        .coerceIn(AssistantPaneMinWidth, AssistantPaneMaxWidth)

    // Pad 磁吸分栏策略：>=1000dp 大平板默认展开、600–999dp 中等横屏默认收拢释放 3–4 列网格；
    // 用户主动展开/折叠后记忆偏好。
    var assistantPaneExpanded by rememberSaveable {
        val kv = runCatching { MMKV.mmkvWithID(PAD_PANE_MMKV_ID) }.getOrNull()
        val initial = if (kv?.decodeBool(KEY_PAD_ASSISTANT_USER_SET, false) == true) {
            kv.decodeBool(KEY_PAD_ASSISTANT_EXPANDED, windowWidth >= WidePadDefaultExpandThreshold)
        } else {
            windowWidth >= WidePadDefaultExpandThreshold
        }
        mutableStateOf(initial)
    }

    fun setAssistantPaneExpanded(expanded: Boolean) {
        assistantPaneExpanded = expanded
        runCatching {
            MMKV.mmkvWithID(PAD_PANE_MMKV_ID).apply {
                encode(KEY_PAD_ASSISTANT_USER_SET, true)
                encode(KEY_PAD_ASSISTANT_EXPANDED, expanded)
            }
        }
    }

    val showAssistantPane = canHostAssistantPane && assistantPaneExpanded

    val sendToAssistant: ((String) -> Unit)? = remember(canHostAssistantPane, rootComponent) {
        if (!canHostAssistantPane) {
            null
        } else {
            { prompt ->
                setAssistantPaneExpanded(true)
                rootComponent.globalAIChatComponent.chatInputComponent.onInputTextChange(prompt)
            }
        }
    }
    val toggleAssistant: (() -> Unit)? = remember(canHostAssistantPane) {
        if (!canHostAssistantPane) null else { { setAssistantPaneExpanded(!assistantPaneExpanded) } }
    }

    LaunchedEffect(isContentOnly) {
        if (isContentOnly) onAddMenuExpandedChange(false)
    }

    androidx.compose.runtime.DisposableEffect(rootComponent, showAssistantPane) {
        if (!showAssistantPane) {
            rootComponent.uiAutomationHostCoordinator.updateLandscapeContentBounds(null)
        }
        onDispose {
            rootComponent.uiAutomationHostCoordinator.updateLandscapeContentBounds(null)
        }
    }

    CompositionLocalProvider(
        LocalLandscapeAssistantExpanded provides showAssistantPane,
        LocalLandscapeAssistantToggle provides toggleAssistant,
        LocalLandscapeAssistantSend provides sendToAssistant,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().behindCreatePanel(addMenuExpanded)
        ) {
            if (!isContentOnly) {
                NavigationRailBar(
                    rootComponent = rootComponent,
                    screenList = tabEntries,
                    currentTabPageIndex = navigationState.currentTabIndex,
                    modifier = Modifier,
                    footer = {
                        LandscapeRailUtilityActions(
                            showAssistantToggle = canHostAssistantPane,
                            assistantExpanded = showAssistantPane,
                            onToggleAssistant = {
                                setAssistantPaneExpanded(!assistantPaneExpanded)
                            },
                            onOpenCreateMenu = {
                                onAddMenuExpandedChange(!addMenuExpanded)
                            },
                            onOpenDrawer = {
                                appComponent.showDrawer()
                            }
                        )
                    }
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (showAssistantPane) {
                            Modifier.onGloballyPositioned { coords ->
                                val r = coords.boundsInWindow()
                                rootComponent.uiAutomationHostCoordinator.updateLandscapeContentBounds(
                                    android.graphics.Rect(
                                        r.left.toInt(),
                                        r.top.toInt(),
                                        r.right.toInt(),
                                        r.bottom.toInt(),
                                    )
                                )
                            }
                        } else {
                            Modifier
                        }
                    )
            ) {
                NavigationContent(
                    childStack = childStack,
                    currentScreen = currentScreen,
                    rootComponent = rootComponent,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            bottom = if (currentScreen is Screen.NewApp) {
                                WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
                            } else {
                                0.dp
                            }
                        ),
                    appComponent = appComponent,
                )
            }
            AnimatedVisibility(
                visible = showAssistantPane,
                enter = expandHorizontally(
                    expandFrom = Alignment.End,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                ) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                exit = shrinkHorizontally(
                    shrinkTowards = Alignment.End,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                ) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                WideScreenAssistantPane(
                    rootComponent = rootComponent,
                    appComponent = appComponent,
                    onCollapse = { setAssistantPaneExpanded(false) },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .statusBarsPadding()
                        .fillMaxHeight()
                        .width(assistantPaneWidth)
                        .padding(
                            top = 8.dp,
                            bottom = 8.dp,
                            end = 12.dp,
                        )
                )
            }
        }
    }

    QuickCreateFloatingPanel(
        expanded = addMenuExpanded,
        onDismiss = { onAddMenuExpandedChange(false) },
        bottomBarHeight = overlayBottomPadding,
        rootComponent = rootComponent,
        onNavigateToAiApp = {
            if (canHostAssistantPane) {
                setAssistantPaneExpanded(true)
            }
            rootComponent.globalAIChatComponent.changeConversationId(Date().time.toString())
        },
    )
}

@Composable
private fun BottomNavigationLayout(
    childStack: ChildStack<Screen, NavigationChild>,
    rootComponent: RootComponent,
    appComponent: AppComponent,
    navigationState: NavigationState,
    tabEntries: List<Screen>,
    isKeyboardOpen: Boolean,
    addMenuExpanded: Boolean,
    onAddMenuExpandedChange: (Boolean) -> Unit,
) {
    val showBottomBar = navigationState.isShowBottomBar && !isKeyboardOpen
    val systemBarsBottom = if (showBottomBar) {
        WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()
    } else {
        0.dp
    }
    val contentBottomPadding =
        if (showBottomBar) navigationState.bottomBarHeight + systemBarsBottom else 0.dp

    NavigationContent(
        appComponent = appComponent,
        childStack = childStack,
        currentScreen = childStack.active.configuration,
        rootComponent = rootComponent,
        modifier = Modifier
            .fillMaxSize()
            .behindCreatePanel(addMenuExpanded)
            .padding(bottom = contentBottomPadding)
    )
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier.fillMaxSize()
    ) {
        QuickCreateFloatingPanel(
            expanded = addMenuExpanded,
            onDismiss = { onAddMenuExpandedChange(false) },
            bottomBarHeight = contentBottomPadding,
            rootComponent = rootComponent,
            onNavigateToAiApp = appComponent::showAIChat,
        )

        AppBottomNavigationBar(
            height = navigationState.bottomBarHeight,
            screenList = tabEntries,
            showBottomBar = showBottomBar,
            currentTabPageIndex = navigationState.currentTabIndex,
            addMenuExpanded = addMenuExpanded,
            onToggleAddMenu = { onAddMenuExpandedChange(!addMenuExpanded) },
            onTabClick = rootComponent::navigateTo
        )
    }
}

/**
 * 静态导航内容宿主（位于 Decompose `Children` 动画层外侧）在窗口根节点下的原点与屏幕尺寸。
 * 供首页停靠槽位将局部坐标直接映射到静止后的根坐标，免疫页面返回时的 `slide + scale` 转场变形。
 */
internal class NavigationContentHostMetrics {
    var originInRoot by mutableStateOf(Offset.Zero)
    var rootSize by mutableStateOf(IntSize.Zero)
}

internal val LocalNavigationContentHostMetrics = compositionLocalOf { NavigationContentHostMetrics() }

@Composable
private fun NavigationContent(
    childStack: ChildStack<Screen, NavigationChild>,
    currentScreen: Screen,
    rootComponent: RootComponent,
    appComponent: AppComponent,
    modifier: Modifier = Modifier
) {

    // Hide robot when navigating away from NewApp screen.
    // Must be in LaunchedEffect — side effects are forbidden during Composition.

    val focusManager = LocalFocusManager.current
    LaunchedEffect(currentScreen.simpleName) {
        focusManager.clearFocus()
        appComponent.setRobotRouteVisible(currentScreen.simpleName == Screen.NewApp().simpleName)
    }

    val hostMetrics = remember { NavigationContentHostMetrics() }
    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                val origin = coords.positionInRoot()
                val rootSize = coords.findRootCoordinates().size
                if (hostMetrics.originInRoot != origin) {
                    hostMetrics.originInRoot = origin
                }
                if (hostMetrics.rootSize != rootSize) {
                    hostMetrics.rootSize = rootSize
                }
            }
        }
    ) {
        CompositionLocalProvider(LocalNavigationContentHostMetrics provides hostMetrics) {
            Children(
                stack = childStack,
                modifier = Modifier.fillMaxSize(),
                animation = toolboxPredictiveBackAnimation(
                    backHandler = rootComponent.backHandler,
                    onBack = rootComponent::navigateBack
                ),
                content = { child ->
                    child.instance.Content()
                }
            )
        }
    }
}

@Composable
private fun QuickCreateFloatingPanel(
    expanded: Boolean,
    onDismiss: () -> Unit,
    bottomBarHeight: androidx.compose.ui.unit.Dp,
    rootComponent: RootComponent,
    onNavigateToAiApp: () -> Unit,
) {
    AddMenuFloatingPanel(
        expanded = expanded,
        onDismiss = onDismiss,
        bottomBarHeight = bottomBarHeight,
        onSelectAction = { action ->
            onDismiss()
            action.execute(
                onOpenAiChat = onNavigateToAiApp,
                onNavigate = rootComponent::navigateToNew,
            )
        },
    )
}

@Composable
private fun LandscapeRailUtilityActions(
    showAssistantToggle: Boolean,
    assistantExpanded: Boolean,
    onToggleAssistant: () -> Unit,
    onOpenCreateMenu: () -> Unit,
    onOpenDrawer: () -> Unit,
) {
    val assistantItem: @Composable () -> Unit = {
        RailNavigationItem(
            selected = assistantExpanded,
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAiChat,
            label = stringResource(id = com.shifenmiao.core.R.string.ai_tab_chat_title),
            contentDescription = stringResource(id = com.shifenmiao.core.R.string.home_pad_toggle_assistant),
            compact = true,
            onClick = onToggleAssistant,
        )
    }
    val addItem: @Composable () -> Unit = {
        RailNavigationItem(
            selected = false,
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
            label = stringResource(id = com.shifenmiao.core.R.string.nav_add),
            contentDescription = stringResource(id = com.shifenmiao.core.R.string.nav_add),
            compact = true,
            onClick = onOpenCreateMenu,
        )
    }
    val drawerItem: @Composable () -> Unit = {
        RailNavigationItem(
            selected = false,
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDrawer,
            label = stringResource(id = com.shifenmiao.core.R.string.settings),
            contentDescription = stringResource(id = com.shifenmiao.core.R.string.settings),
            compact = true,
            onClick = onOpenDrawer,
        )
    }

    // 两行网格排布，把底部工具区高度压到约 104dp，compact 横屏也能完整放下 4 个一级入口
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (showAssistantToggle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { assistantItem() }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { addItem() }
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { drawerItem() }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { addItem() }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) { drawerItem() }
            }
        }
    }
}

@Composable
private fun WideScreenAssistantPane(
    rootComponent: RootComponent,
    appComponent: AppComponent,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var aiChatComponent by remember { mutableStateOf<AIChatComponent?>(null) }
    LaunchedEffect(Unit) {
        StartupTrace.mark("WideScreenAssistantPane.ai_lazy.start")
        aiChatComponent = rootComponent.globalAIChatComponent
        StartupTrace.mark("WideScreenAssistantPane.ai_lazy.end")
    }
    val loaded = aiChatComponent

    GlassSurface(
        modifier = modifier,
        style = OneBoxDesignSystem.drawerGlassStyle,
        shape = ThemeCorners(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        if (loaded == null) {
            AIAssistantPanePlaceholder(modifier = Modifier.fillMaxSize())
        } else {
            AIAssistantPaneContent(
                appComponent = appComponent,
                aiChatComponent = loaded,
                onCollapse = onCollapse,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun AIAssistantPanePlaceholder(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassLoadingIndicator()
        Text(
            text = stringResource(id = com.shifenmiao.core.R.string.ai_tab_chat_title),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AIAssistantPaneContent(
    appComponent: AppComponent,
    aiChatComponent: AIChatComponent,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chatUIState by aiChatComponent.chatUIState.collectAsState()

    Column(
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(
                onClick = {
                    if (chatUIState.showHistory) {
                        aiChatComponent.hideHistory()
                    } else {
                        aiChatComponent.showHistory()
                    }
                }
            ) {
                Icon(
                    imageVector = if (chatUIState.showHistory) {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronLeft
                    } else {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory
                    },
                    contentDescription = stringResource(
                        id = if (chatUIState.showHistory) {
                            com.shifenmiao.core.R.string.back_button
                        } else {
                            com.shifenmiao.core.R.string.history
                        }
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = stringResource(id = com.shifenmiao.core.R.string.ai_tab_chat_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLargeEmphasized,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 14.sp,
                    maxFontSize = MaterialTheme.typography.titleLargeEmphasized.fontSize.value.coerceAtLeast(14f).sp,
                    stepSize = 1.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )

            GlassIconButton(
                onClick = {
                    aiChatComponent.changeConversationId(Date().time.toString())
                }
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAddAiChat,
                    contentDescription = stringResource(id = com.shifenmiao.core.R.string.nav_add),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            GlassIconButton(onClick = onCollapse) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronRight,
                    contentDescription = stringResource(id = com.shifenmiao.core.R.string.home_pad_collapse_assistant),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AIChatBody(
            appComponent = appComponent,
            aiChatComponent = aiChatComponent,
            onNavigate = { screen -> appComponent.onNavigate(screen) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = 4.dp),
        )
    }
}
