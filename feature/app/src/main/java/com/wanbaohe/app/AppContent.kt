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

package com.wanbaohe.app

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import com.shifenmiao.ai.component.AIChatComponent
import com.shifenmiao.ai.component.AgentToolCallUIState
import com.wanbaohe.base.ui.ConfirmDialog
import com.shifenmiao.base.utils.CoreUtils
import com.shifenmiao.common.components.FloatingRobotDragController
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.PrivacyPolicyDialog
import com.shifenmiao.common.ui.ai.AIModelsPickerBottomSheet
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.DialogBackdropHost
import com.wanbaohe.core.ui.widget.enhanced.behindCreatePanel
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.t8rin.imagetoolbox.core.utils.getString
import kotlinx.coroutines.launch
import com.shifenmiao.core.R
import com.wanbaohe.app.R as AppR
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.login.BindPhoneSheet
import com.shifenmiao.login.ModalBottomSheetLogin
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.event.PermissionRationale
import com.shifenmiao.model.login.LoginChannelConfig
import com.shifenmiao.model.login.LoginState
import com.shifenmiao.model.state.UIState
import com.shifenmiao.model.user.event.VerifyContactEvent
import com.shifenmiao.model.webview.WebViewParams
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.settings.domain.toSimpleSettingsInteractor
import com.t8rin.imagetoolbox.core.domain.model.ExtraDataType
import com.t8rin.imagetoolbox.core.domain.performance.StartupTrace
import com.t8rin.imagetoolbox.core.domain.startup.StartupPhase
import com.t8rin.imagetoolbox.core.domain.startup.StartupPhaseController
import com.wanbaohe.core.ui.utils.helper.ContextUtils.findActivity
import com.wanbaohe.core.ui.utils.helper.isShellPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.navigation.LandscapeShellMode
import com.wanbaohe.core.ui.utils.navigation.landscapeShellMode
import com.t8rin.imagetoolbox.feature.root.presentation.components.BlogModalBottomSheet
import com.t8rin.imagetoolbox.feature.root.presentation.components.utils.uiSettingsState
import com.t8rin.imagetoolbox.feature.root.presentation.screenLogic.RootComponent
import com.wanbaohe.app.provider.ImageToolboxCompositionLocals
import com.wanbaohe.app.provider.LoginStateCompositionLocals
import com.wanbaohe.app.screen.ScreenSelector
import com.wanbaohe.app.ui.GlobalAIHost
import com.wanbaohe.app.ui.StartupTraceOverlay
import com.wanbaohe.app.ui.GlobalToolInteractionHost
import com.wanbaohe.app.ui.VerifyContactSheet
import com.wanbaohe.app.ui.WebViewModalBottomSheet
import com.wanbaohe.app.onboarding.AppearanceOnboardingDialog
import com.wanbaohe.app.review.GithubReviewDialogHost
import com.wanbaohe.app.update.AppUpdateDialogHost
import com.wanbaohe.app.update.currentVersionName
import com.wanbaohe.app.update.openSourceReleaseChecker
import com.wanbaohe.profile.screen.BuyCoffeeDialogModalSheet
import com.wanbaohe.visual.automation.ui.UiAutomationStatusHud
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun AppContent(
    rootComponent: RootComponent,
    appComponent: AppComponent,
    startupPhaseController: StartupPhaseController,
) = DialogBackdropHost {
    AppContentImpl(rootComponent, appComponent, startupPhaseController)
}

@Composable
private fun AppContentImpl(
    rootComponent: RootComponent,
    appComponent: AppComponent,
    startupPhaseController: StartupPhaseController,
) {
    ImageToolboxCompositionLocals(
        settingsState = rootComponent.uiSettingsState(),
        component = rootComponent,
        simpleSettingsInteractor = rootComponent.settingsManager.toSimpleSettingsInteractor()
    ) {
        val context = LocalContext.current
        val isPortrait by isShellPortraitOrientationAsState()
        val showAIChatOverlay = appComponent.collectUiStateField(initial = false) { it.initAIChatAndShow }
        val isInPipMode = appComponent.collectUiStateField(initial = false) { it.isInPipMode }
        val childStack by rootComponent.childStack.subscribeAsState()
        val hasPersistentAIPane = !isPortrait &&
            childStack.active.configuration.landscapeShellMode != LandscapeShellMode.ContentOnly

        // 启动阶段状态机：由 StartupPhaseController 统一调度。
        // 各阶段定义见 StartupPhase 文档。
        val startupPhase by startupPhaseController.phase.collectAsState()

        LaunchedEffect(appComponent) {
            StartupTrace.markOnce("app_content_attached", "AppContent.attached")
            appComponent.startPostStartupInitIfNeeded()
            StartupTrace.markOnce("app_content_first_frame", "AppContent.first_frame")

            // 首帧 composition 完成后推进到 CONTENT_HYDRATED，触发真实业务内容填充
            startupPhaseController.advanceTo(StartupPhase.CONTENT_HYDRATED)

            context.findActivity()?.reportFullyDrawn()
            StartupTrace.markOnce("report_fully_drawn", "Activity.reportFullyDrawn")

            // Overlay 在内容填充后挂载
            startupPhaseController.advanceTo(StartupPhase.OVERLAY_MOUNTED)
        }

        val isAITabChatScreen =
            childStack.active.configuration is com.wanbaohe.core.ui.utils.navigation.Screen.AITabChatScreen
        val currentScreenName = childStack.active.configuration.simpleName
        val automationHostCoordinator = rootComponent.uiAutomationHostCoordinator

        DisposableEffect(automationHostCoordinator, appComponent) {
            val showChat: () -> Unit = { appComponent.showAIChat() }
            val hideChat: () -> Unit = { appComponent.hideAIChat() }
            automationHostCoordinator.bindChatOverlayHandlers(
                showAiChat = showChat,
                hideAiChat = hideChat,
            )
            onDispose {
                automationHostCoordinator.unbindChatOverlayHandlers(
                    showAiChat = showChat,
                    hideAiChat = hideChat,
                )
            }
        }

        LaunchedEffect(currentScreenName, isAITabChatScreen, showAIChatOverlay, hasPersistentAIPane) {
            automationHostCoordinator.updateShellState(
                currentScreenName = currentScreenName,
                isFullScreenAiChatTab = isAITabChatScreen,
                isAiChatOverlayVisible = isPortrait && showAIChatOverlay,
                isLandscapeSplitPane = hasPersistentAIPane,
            )
        }

        // 全局 AI 宿主保持懒挂载：
        // - AI 浮层首次打开时初始化
        // - 进入 AITabChatScreen 时初始化
        // 一旦初始化，后续关闭浮层也继续保活，保证流式输出和工具等待状态能在后台延续。
        val shouldAttachGlobalAIHost = rememberShouldAttachGlobalAIHost(
            showAIChatOverlay = showAIChatOverlay,
            isAITabChatScreen = isAITabChatScreen,
            hasPersistentAIPane = hasPersistentAIPane,
        )

        // 工具交互宿主比聊天宿主更轻，但当前工具确认/表单请求仍主要由全局 AI 链路触发，
        // 因此先沿用同一套首次激活条件；后续若接入后台 Agent/非聊天入口，
        // 可以把这里扩展成独立的触发条件而不影响聊天宿主。
        val shouldAttachGlobalToolInteractionHost = rememberShouldAttachGlobalToolInteractionHost(
            showAIChatOverlay = showAIChatOverlay,
            isAITabChatScreen = isAITabChatScreen,
            hasPersistentAIPane = hasPersistentAIPane,
        )

        // 机器人悬浮层需要感知流式输出，但仍然保持懒获取：
        // 只有全局 AI 宿主已被启用后，才真正持有全局 AIChatComponent。
        val aiChatComponent: AIChatComponent? = if (shouldAttachGlobalAIHost) {
            rootComponent.globalAIChatComponent
        } else null

        // 仅订阅机器人禁用开关，避免滚屏折叠标题栏或拖拽更新坐标时触发 AppContent/AppShellContent 整树重组
        val isRobotDisabled = remember(appComponent) {
            appComponent.robotState.map { it.disabled }.distinctUntilChanged()
        }.collectAsState(initial = appComponent.robotState.value.disabled).value

        AppShellContent(
            rootComponent = rootComponent,
            appComponent = appComponent,
            isPortrait = isPortrait,
            isInPipMode = isInPipMode,
            showAIChatOverlay = showAIChatOverlay,
            isAITabChatScreen = isAITabChatScreen,
            shouldAttachGlobalAIHost = shouldAttachGlobalAIHost,
            shouldAttachGlobalToolInteractionHost = shouldAttachGlobalToolInteractionHost,
            aiChatComponent = aiChatComponent,
            isRobotDisabled = isRobotDisabled,
        )

        if (startupPhase.isAtLeast(StartupPhase.OVERLAY_MOUNTED)) {
            AppOverlayHost(
                rootComponent = rootComponent,
                appComponent = appComponent,
                isHomeActive = childStack.active.configuration is com.wanbaohe.core.ui.utils.navigation.Screen.NewApp,
            )
        }
    }
}

@Composable
private fun AppShellContent(
    rootComponent: RootComponent,
    appComponent: AppComponent,
    isPortrait: Boolean,
    isInPipMode: Boolean,
    showAIChatOverlay: Boolean,
    isAITabChatScreen: Boolean,
    shouldAttachGlobalAIHost: Boolean,
    shouldAttachGlobalToolInteractionHost: Boolean,
    aiChatComponent: AIChatComponent?,
    isRobotDisabled: Boolean,
) {
    val isSystemFloatingRobotRunning by com.wanbaohe.app.service.FloatingRobotService.isRunning.collectAsState()
    val currentColorScheme = androidx.compose.material3.MaterialTheme.colorScheme
    val currentSettingsState = com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var isAppForeground by remember(lifecycleOwner) {
        mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        )
    }

    // 监听 Activity 实际前后台状态：从聊天页按 Home 退后台时立即将 isViewingAIChat 置为 false，
    // 保证跨 App 悬浮窗能实时承接流式进度与完成提示。
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START,
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> isAppForeground = true
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> isAppForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 将当前 App 主题配色与设置状态同步给跨 App 悬浮窗，确保 Glass 菜单与气泡安全渲染且视觉一致
    LaunchedEffect(currentColorScheme) {
        com.wanbaohe.common.robot.AssistantLiveStatusBus.updateColorScheme(currentColorScheme)
    }
    LaunchedEffect(currentSettingsState) {
        com.wanbaohe.common.robot.AssistantLiveStatusBus.updateSettingsState(currentSettingsState)
    }

    // 无论是否从首页启动，都在 App 挂载后注册「AI 每日物语」气泡插件
    val dailyWhisperService = rootComponent.dailyWhisperService
    DisposableEffect(dailyWhisperService, rootComponent) {
        val unregister = dailyWhisperService.registerRobotTipPlugin {
            rootComponent.navigateTo(com.wanbaohe.core.ui.utils.navigation.Screen.DailyWhisper)
        }
        onDispose(unregister)
    }

    // 无条件同步 AI 流式与 Agent 工具状态到全局总线，确保跨 App 悬浮窗也能实时展示气泡进度
    SyncAssistantLiveStatus(
        aiChatComponent = aiChatComponent,
        isViewingAIChat = isAppForeground && !isInPipMode && (showAIChatOverlay || isAITabChatScreen),
    )

    // ── PiP 模式（仅在无悬浮窗权限时作为兜底）：只显示机器人，跳过所有导航 UI ──
    if (isInPipMode) {
        val pipRobotState = remember(isRobotDisabled) {
            appComponent.robotState.value.copy(
                disabled = isRobotDisabled,
                visible = true,
                isInitialized = true,
                hasComputedInitialPosition = true,
                hasBeenDragged = false,
                offsetXPercent = 0.5f,
                offsetYPercent = 0.65f,
                scale = 1.0f,
                isDragging = false
            )
        }
        StreamingRobotController(
            appComponent = appComponent,
            robotStateOverride = pipRobotState,
            isViewingAIChat = false
        )
        return
    }

    var isRobotQuickMenuOpen by remember { mutableStateOf(false) }
    val isInAppRobotActive = !isRobotDisabled && !isSystemFloatingRobotRunning
    val suppressOverlaysForAutomation by rootComponent.uiAutomationHostCoordinator.suppressShellOverlays.collectAsState()

    LaunchedEffect(isInAppRobotActive) {
        if (!isInAppRobotActive) {
            isRobotQuickMenuOpen = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 只模糊导航业务视图；全局 AI / 工具交互宿主(payload 面板、流式输出、确认对话框)必须保持清晰，
        // 否则长按快捷菜单展开时这些浮层会和底层页面一起被糊掉。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .behindCreatePanel(isRobotQuickMenuOpen && isInAppRobotActive)
        ) {
            AppNavigationHost(
                rootComponent = rootComponent,
                appComponent = appComponent,
            )
        }

        if (shouldAttachGlobalAIHost) {
            GlobalAIHost(rootComponent, appComponent, showAIChatOverlay, isPortrait)
        }

        if (shouldAttachGlobalToolInteractionHost) {
            GlobalToolInteractionHost(
                rootComponent = rootComponent,
                appComponent = appComponent
            )
        }

        // 唯一的机器人实例：只有 enabled 且跨 App 悬浮窗未运行时才入组合树（两者互斥，避免双机器人重叠）；
        // UI 自动化截屏/注入触摸瞬间临时隐身，防止遮挡画面或吞掉点击。
        if (isInAppRobotActive && !suppressOverlaysForAutomation) {
            StreamingRobotController(
                appComponent = appComponent,
                isViewingAIChat = showAIChatOverlay || isAITabChatScreen,
                onQuickMenuOpenChange = { isRobotQuickMenuOpen = it },
            )
        }

        UiAutomationStatusHud(
            coordinator = rootComponent.uiAutomationHostCoordinator,
            onOpenChat = { appComponent.showAIChat() },
        )

        StartupTraceOverlay()
    }
}

@Composable
private fun AppNavigationHost(
    rootComponent: RootComponent,
    appComponent: AppComponent,
) {
    val loginState by rootComponent.loginStateHolder.loginState.collectAsState()

    LoginStateCompositionLocals(loginState = loginState) {
        ScreenSelector(
            rootComponent = rootComponent,
            appComponent = appComponent,
        )
    }
}

@Composable
private fun AppOverlayHost(
    rootComponent: RootComponent,
    appComponent: AppComponent,
    isHomeActive: Boolean,
) {
    val loginState by rootComponent.loginStateHolder.loginState.collectAsState()
    val showAIModelsModalSheet = appComponent.collectUiStateField(initial = false) { it.showAIModelsModalSheet }
    val showBuyCoffeeDialog = appComponent.collectUiStateField(initial = false) { it.showBuyCoffeeDialog }
    val blogId = appComponent.collectUiStateField(initial = 0) { it.blogId }
    val showPermissionDialog = appComponent.collectUiStateField(initial = false) { it.showPermissionDialog }
    val openWebView = appComponent.collectUiStateField(initial = null) { it.openWebView }
    val showLogin = rootComponent.loginStateHolder.collectLoginStateField(initial = false) { it.showLogin }
    val showBind = rootComponent.loginStateHolder.collectLoginStateField(initial = false) { it.showBind }
    val authCodeState by rootComponent.authorizationCodeStateHolder.state.collectAsState()

    if (showAIModelsModalSheet) {
        GlobalAIModelsModalSheet(appComponent = appComponent)
    }

    if (showBuyCoffeeDialog) {
        val uiState by appComponent.uiState.collectAsState()
        LoginStateCompositionLocals(loginState = loginState) {
            BuyCoffeeDialogModalSheet(
                uiState = uiState,
                appComponent = appComponent,
                loginComponent = rootComponent.loginComponent,
                payComponent = rootComponent.payComponent
            )
        }
    }

    if (showLogin) {
        LoginStateCompositionLocals(loginState = loginState) {
            ModalBottomSheetLogin(
                rootComponent.loginComponent,
                onNavigateToAddEngine = {
                    rootComponent.loginComponent.hideLoginModal()
                    appComponent.onNavigate(
                        com.wanbaohe.core.ui.utils.navigation.Screen.AISettings()
                    )
                }
            )
        }
    }

    if (showBind) {
        LoginStateCompositionLocals(loginState = loginState) {
            BindPhoneSheet(
                rootComponent.loginComponent,
                appComponent
            )
        }
    }

    // AI 功能联系方式验证引导: 由 AppEventBus.verifyContactEvents 触发
    var verifyContactEvent by remember { mutableStateOf<VerifyContactEvent?>(null) }
    LaunchedEffect(Unit) {
        AppEventBus.verifyContactEvents.collect { verifyContactEvent = it }
    }
    verifyContactEvent?.let { event ->
        LoginStateCompositionLocals(loginState = loginState) {
            VerifyContactSheet(
                loginComponent = rootComponent.loginComponent,
                onVerified = {
                    event.onSuccess()
                    verifyContactEvent = null
                },
                onDismiss = {
                    event.onDismiss()
                    verifyContactEvent = null
                },
                onSwitchToBindPhone = {
                    verifyContactEvent = null
                },
            )
        }
    }

    if (authCodeState.showAuthCode) {
        com.wanbaohe.core.ui.widget.enhanced.AuthorizationCodeScreen(
            mode = authCodeState.mode,
            setupStep = authCodeState.setupStep,
            onSubmit = rootComponent.authorizationCodeStateHolder::submit,
            onCancel = rootComponent.authorizationCodeStateHolder::cancel,
            error = authCodeState.error,
        )
    }

    if (blogId > 0) {
        BlogModalBottomSheet(
            appComponent = appComponent,
            rootComponent = rootComponent,
            blogId = blogId
        )
    }

    LaunchedEffect(loginState) {
        // 海外渠道不提供绑定手机功能, 不受远端 forceBindPhone 影响
        if (LoginChannelConfig.getConfigByFlavor().bindPhoneSupported &&
            RemoteConfigStorage.getRemoteConfig().forceBindPhone == true
        ) {
            if (loginState.isLogin && loginState.phone.trim().isEmpty()) {
                rootComponent.loginComponent.showBindPhone()
            }
        }
    }

    if (showPermissionDialog) {
        val showPermissionDialogState = remember { mutableStateOf(true) }
        val dialogContext = LocalContext.current
        appComponent.requestPermissionEvent?.let { requestPermissionEvent ->
            // 用界面 Context 解析文案, 才会跟随 App 内切换的语言
            ConfirmDialog(
                showDialog = showPermissionDialogState,
                title = PermissionRationale.title(
                    dialogContext,
                    requestPermissionEvent.permissionRequest,
                    requestPermissionEvent.permissions
                ),
                message = PermissionRationale.description(
                    dialogContext,
                    requestPermissionEvent.permissionRequest,
                    requestPermissionEvent.permissions
                ),
                confirmButtonText = stringResource(id = R.string.button_request_permission),
                dismissButtonText = stringResource(id = R.string.button_cancel),
                onConfirm = {
                    requestPermissionEvent.onRequest()
                },
                onDismiss = {
                    // 取消也把事件清掉, 否则下次申请会复用到上一次的回调
                    appComponent.requestPermissionFail()
                },
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false
                )
            )
        }
    }

    val showPrivacyPolicyDialog = remember { mutableStateOf(CoreUtils.isShowPrivacyPolicyDialog()) }

    // 开源仓库新版本检查：同意隐私政策之后才联网（与远程配置同一条合规红线）。
    // 放在这里而不是启动处，一是首启不联网，二是同意后角标能立刻出现在"我的"tab 上，
    // 不必等用户进设置页滚到"开源项目"那一行才触发检查。非首启时 state 一开始就是 false，
    // composition 阶段就会查一次（切换 tab 不会重复查，检查器内部有 6 小时缓存）。
    val updateCheckContext = LocalContext.current
    LaunchedEffect(showPrivacyPolicyDialog.value) {
        if (showPrivacyPolicyDialog.value) return@LaunchedEffect
        runCatching {
            openSourceReleaseChecker(updateCheckContext)
                .checkLatest(currentVersionName(updateCheckContext))
        }
    }

        PrivacyPolicyDialog(
            showPrivacyPolicyDialog,
            onConfirm = {
                appComponent.agreeFirstLaunch()
            },
            onUrlClick = { url ->
                appComponent.showWebView(
                    webViewParams = WebViewParams(
                        url = url,
                        title = AppContext.getString(R.string.privacy_title),
                        enableShare = false
                    )
                )
            }
        )

    openWebView?.let { webViewParams ->
        val webViewComponent = remember(webViewParams) {
            rootComponent.childProvider.homeFactories.webViewComponentFactory(
                componentContext = rootComponent.componentContext,
                webViewParams = webViewParams,
                onGoBack = {
                    appComponent.hideWebView()
                }
            )
        }
        WebViewModalBottomSheet(
            appComponent = appComponent,
            webViewComponent = webViewComponent,
        )
    }

    // 首次外观定制引导：挂在 OVERLAY_MOUNTED 之后、避让隐私弹窗与 DeepLink 非首页启动；
    // 老用户升级已静默标记完成，此处不入组合树，零启动开销。
    var attachAppearanceOnboarding by rememberSaveable {
        mutableStateOf(AppSharedStorage.shouldShowAppearanceOnboarding())
    }
    var appearanceOnboardingDismissed by rememberSaveable { mutableStateOf(false) }
    val showAppearanceOnboarding = attachAppearanceOnboarding &&
        !appearanceOnboardingDismissed &&
        !showPrivacyPolicyDialog.value &&
        isHomeActive

    if (attachAppearanceOnboarding) {
        AppearanceOnboardingDialog(
            visible = showAppearanceOnboarding,
            appComponent = appComponent,
            onDismissed = { appearanceOnboardingDismissed = true },
            onExitAnimationFinished = {
                if (appearanceOnboardingDismissed) {
                    attachAppearanceOnboarding = false
                }
            },
        )
    }

    // 新版本弹窗提醒：仅在远程配置 appUpdate.dialogEnabled = true 时出现，且不与首次外观引导叠加
    if (!showAppearanceOnboarding) {
        AppUpdateDialogHost()
    }

    // foss（GitHub 点星）与国内 6 渠道（应用商店评分）的好评引导弹层（google 走 Play 托管评分层）
    GithubReviewDialogHost()

    // 外部/内部通过系统分享传入的多图或无法直接预览的文件：按需挂载工具选择面板。
    // 首次展示后保持挂载（visible=false 时 EnhancedModalBottomSheet 内部短路，开销可忽略），
    // 并通过 SideEffect 缓存最近一次 uris，避免关闭动画与跳转前延迟协程被提前取消，也不在组合期写状态。
    val incomingUris = rootComponent.uris
    val incomingExtraDataType = rootComponent.extraDataType
    var hasEverShownShareSheet by remember { mutableStateOf(false) }
    var lastShareUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var lastShareExtraDataType by remember { mutableStateOf<ExtraDataType?>(null) }

    if (!incomingUris.isNullOrEmpty()) {
        SideEffect {
            hasEverShownShareSheet = true
            lastShareUris = incomingUris
            lastShareExtraDataType = incomingExtraDataType
        }
    }

    val displayShareUris = incomingUris?.takeIf { it.isNotEmpty() } ?: lastShareUris
    val displayShareExtraDataType =
        if (!incomingUris.isNullOrEmpty()) incomingExtraDataType else lastShareExtraDataType

    if (hasEverShownShareSheet || !incomingUris.isNullOrEmpty()) {
        ProcessImagesPreferenceSheet(
            uris = displayShareUris,
            extraDataType = displayShareExtraDataType,
            visible = !incomingUris.isNullOrEmpty(),
            onDismiss = rootComponent::hideSelectDialog,
            onNavigate = rootComponent::navigateTo,
        )
    }

}


@Composable
private fun rememberShouldAttachGlobalAIHost(
    showAIChatOverlay: Boolean,
    isAITabChatScreen: Boolean,
    hasPersistentAIPane: Boolean,
): Boolean {
    var hasGlobalAIHostBeenInitialized by rememberSaveable { mutableStateOf(false) }

    if (!hasGlobalAIHostBeenInitialized && (showAIChatOverlay || isAITabChatScreen || hasPersistentAIPane)) {
        hasGlobalAIHostBeenInitialized = true
    }

    return hasGlobalAIHostBeenInitialized
}

@Composable
private fun rememberShouldAttachGlobalToolInteractionHost(
    showAIChatOverlay: Boolean,
    isAITabChatScreen: Boolean,
    hasPersistentAIPane: Boolean,
): Boolean {
    var hasGlobalToolInteractionHostBeenInitialized by rememberSaveable { mutableStateOf(false) }

    if (!hasGlobalToolInteractionHostBeenInitialized && (showAIChatOverlay || isAITabChatScreen || hasPersistentAIPane)) {
        hasGlobalToolInteractionHostBeenInitialized = true
    }

    return hasGlobalToolInteractionHostBeenInitialized
}

/**
 * 机器人悬浮层的状态收集点。
 *
 * 只有机器人实际入组合树且 [aiChatComponent] 已初始化时才订阅 [AIChatComponent] 的流式状态，
 * 避免 [AppContent] 在 AIChatComponent 尚未创建时浪费订阅开销。
 *
 * @param isViewingAIChat 用户当前是否正在查看聊天界面（overlay 展开或 AITabChatScreen 全屏）。
 *   为 true 时不把机器人叠加在聊天 UI 之上，也不触发强制可见逻辑。
 */
@Composable
private fun SyncAssistantLiveStatus(
    aiChatComponent: AIChatComponent?,
    isViewingAIChat: Boolean,
) {
    if (aiChatComponent == null) {
        LaunchedEffect(isViewingAIChat) {
            com.wanbaohe.common.robot.AssistantLiveStatusBus.updateChatStatus(
                isChatActive = false,
                isViewingChat = isViewingAIChat,
                streamingMessage = null,
            )
        }
        return
    }

    val chatUIState by aiChatComponent.chatUIState.collectAsState()
    val streamingText by aiChatComponent.streamingAnswerText.collectAsState()
    val agentToolCallStatus by aiChatComponent.agentToolCallStatus.collectAsState()

    val isChatActiveOutsideView = chatUIState.chatActive && !isViewingAIChat
    val agentStatusHint: String? = if (isChatActiveOutsideView && streamingText.isEmpty()) {
        when (val s = agentToolCallStatus) {
            is AgentToolCallUIState.WaitingUserInput ->
                if (s.requestType == "CONFIRMATION") {
                    stringResource(R.string.robot_hint_waiting_confirmation)
                } else {
                    stringResource(R.string.robot_hint_waiting_input)
                }

            is AgentToolCallUIState.Planning -> stringResource(R.string.robot_hint_planning)
            is AgentToolCallUIState.Executing -> {
                val toolName = s.currentToolName
                if (toolName != null) {
                    stringResource(AppR.string.robot_hint_executing_tool, toolName)
                } else {
                    stringResource(R.string.robot_hint_executing)
                }
            }

            is AgentToolCallUIState.WaitingLLM -> stringResource(R.string.robot_hint_waiting_llm)
            is AgentToolCallUIState.MaxIterationsReached ->
                stringResource(R.string.robot_hint_max_iterations)

            is AgentToolCallUIState.Idle -> null
        }
    } else null

    val streamingMessage = if (isChatActiveOutsideView) {
        streamingText.ifEmpty { agentStatusHint }
    } else null

    LaunchedEffect(chatUIState.chatActive, isViewingAIChat, streamingMessage) {
        com.wanbaohe.common.robot.AssistantLiveStatusBus.updateChatStatus(
            isChatActive = chatUIState.chatActive,
            isViewingChat = isViewingAIChat,
            streamingMessage = streamingMessage,
        )
    }
}

@Composable
private fun StreamingRobotController(
    appComponent: AppComponent,
    isViewingAIChat: Boolean,
    robotStateOverride: com.shifenmiao.model.state.RobotState? = null,
    onQuickMenuOpenChange: (Boolean) -> Unit = {},
) {
    val robotState = robotStateOverride ?: appComponent.robotState.collectAsState().value
    val liveStatus by com.wanbaohe.common.robot.AssistantLiveStatusBus.status.collectAsState()
    val isChatActiveOutsideView = liveStatus.isChatActive && !isViewingAIChat

    // 当 AI 流式输出进行中且用户已退出聊天界面时，强制让机器人可见。
    LaunchedEffect(isChatActiveOutsideView) {
        if (isChatActiveOutsideView && !robotState.disabled) {
            appComponent.forceShowRobotForStreaming()
        }
    }

    FloatingRobotDragController(
        appComponent = appComponent,
        robotState = robotState,
        isOutsideChatView = !isViewingAIChat,
        streamingMessage = if (isChatActiveOutsideView) liveStatus.streamingMessage else null,
        onQuickMenuOpenChange = onQuickMenuOpenChange,
    )
}

@Composable
private inline fun <T> AppComponent.collectUiStateField(
    initial: T,
    crossinline selector: (UIState) -> T,
): T {
    val flow = remember(this) {
        uiState.map(selector).distinctUntilChanged()
    }

    return flow.collectAsState(initial = initial).value
}

@Composable
private fun GlobalAIModelsModalSheet(
    appComponent: AppComponent,
) {
    val allEngines by appComponent.aiEngineCatalogManager.observeAvailableEngines()
        .collectAsState(initial = emptyList())
    val currentAIEngine by appComponent.aiEngineManager.currentAIEngine.collectAsState()
    val currentAIModel by appComponent.aiEngineManager.currentAIModel.collectAsState()
    val modelsByProvider by appComponent.aiEngineCatalogManager.observeModelsByProvider()
        .collectAsState(initial = emptyMap())

    val isRefreshing = remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    AIModelsPickerBottomSheet(
        visible = true,
        allEngines = allEngines,
        modelsByProvider = modelsByProvider,
        selectedEngineName = currentAIEngine.identityKey(),
        selectedModelName = currentAIModel.name,
        title = stringResource(id = R.string.ai_bottom_sheet_title),
        showRefresh = true,
        isRefreshing = isRefreshing.value,
        onRefresh = {
            if (!isRefreshing.value) {
                isRefreshing.value = true
                appComponent.aiEngineSyncManager.refreshEnginesFromRemote(
                    forceUpdate = true,
                    onSuccess = {
                        isRefreshing.value = false
                        coroutineScope.launch {
                            AppToastHost.showToast(
                                getString(R.string.ai_refresh_success)
                            )
                        }
                    },
                    onFailure = {
                        isRefreshing.value = false
                        coroutineScope.launch {
                            AppToastHost.showFailureToast(
                                getString(R.string.ai_refresh_failed)
                            )
                        }
                    }
                )
            }
        },
        showSettings = RemoteConfigStorage.getRemoteConfig().aiCanSetting == true,
        onSettings = { appComponent.showAIChatSettings() },
        onSelected = { engine, model ->
            appComponent.aiEngineManager.switchModel(engine, model)
            appComponent.hideAIModelsModalSheet()
        },
        onDismiss = { appComponent.hideAIModelsModalSheet() },
    )
}

@Composable
private inline fun <T> com.shifenmiao.login.state.LoginStateHolder.collectLoginStateField(
    initial: T,
    crossinline selector: (LoginState) -> T,
): T {
    val flow = remember(this) {
        loginState.map(selector).distinctUntilChanged()
    }

    return flow.collectAsState(initial = initial).value
}
