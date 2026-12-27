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

package com.shifenmiao.app

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.graphics.drawable.Icon
import android.util.Rational
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.app.ActivityCompat
import com.arkivanov.decompose.retainedComponent
import com.shifenmiao.base.auth.AuthorizationCodeStateHolder
import com.shifenmiao.base.pip.VideoPipSpec
import com.shifenmiao.base.pip.VideoPipState
import com.wanbaohe.media.R as MediaR
import com.wanbaohe.media.domain.MediaPlaybackController
import com.wanbaohe.media.playback.MediaPlaybackService
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.common.backup.AutoBackupRunner
import com.shifenmiao.model.event.PermissionRequest
import com.wanbaohe.app.AppContent
import com.wanbaohe.core.ui.review.InAppReviewPrompt
import com.wanbaohe.core.ui.review.ReviewPromptHost
import com.wanbaohe.core.ui.review.ReviewPromptTrigger
import com.wanbaohe.visual.automation.service.CurrentActivityProvider
import dagger.hilt.android.AndroidEntryPoint
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.domain.performance.StartupTrace
import com.wanbaohe.core.ui.utils.ComposeActivity
import com.wanbaohe.core.ui.utils.helper.ContextUtils
import com.wanbaohe.core.ui.utils.permission.PermissionUtils.hasPermissionAllowed
import com.t8rin.imagetoolbox.feature.root.presentation.screenLogic.RootComponent
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch


@AndroidEntryPoint
class AppActivity : ComposeActivity() {

    @Inject
    lateinit var rootComponentFactory: RootComponent.Factory

    @Inject
    lateinit var currentActivityProvider: CurrentActivityProvider

    // 视频播放页登记的画中画规格：API 26-30 没有 setAutoEnterEnabled，只能在这里手动进
    @Inject
    lateinit var videoPipState: VideoPipState

    // 关掉画中画小窗时要把从视频页留下的后台播放一起收掉
    @Inject
    lateinit var mediaPlayback: MediaPlaybackController

    @Inject
    lateinit var autoBackupRunner: AutoBackupRunner

    @Inject
    lateinit var authorizationCodeStateHolder: AuthorizationCodeStateHolder

    /** 当前这轮画中画是不是视频页拉起的（AI 聊天小窗关闭时不能误停音乐）。 */
    private var videoPipActive = false

    private val component: RootComponent by lazy {
        retainedComponent(factory = rootComponentFactory::invoke)
    }


    private lateinit var activityResultLauncher: ActivityResultLauncher<Intent>


    private val supportsPip: Boolean by lazy {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    /** 画中画参数的唯一写入方：视频规格或 AI 聊天状态变化时重算一次。 */
    private val pipScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun handleIntent(intent: Intent) = component.handleDeeplinks(intent, this)

    @Composable
    override fun Content() {
        val appComponent = component.appComponent

        DisposableEffect(appComponent) {
            StartupTrace.markOnce("app_activity_content_attached", "AppActivity.Content.attached")
            lifecycle.addObserver(appComponent)
            appComponent.setActivityResultLauncher(activityResultLauncher)
            appComponent.registerShakeListener()

            onDispose {
                appComponent.unregisterShakeListener()
                lifecycle.removeObserver(appComponent)
            }
        }

        AppContent(
            rootComponent = component,
            appComponent = appComponent,
            startupPhaseController = startupPhaseController,
        )
    }

    // google 渠道:文件保存成功 / AI 回答成功 / 小游戏通关等成功时刻上报后,
    // 按累计次数+冷却节奏弹好评引导（google 走 Play 托管评分层，foss 走 GitHub 点星，国内 6 渠道走应用商店评分）。
    // 持有 lambda 引用是为了 onDestroy 注销时做身份校验:极端时序下(新实例 onCreate 早于
    // 旧实例 onDestroy)无条件置空会误清新实例刚注册的 handler
    private val reviewPromptHandler: (ReviewPromptTrigger) -> Unit = { trigger ->
        InAppReviewPrompt.maybePrompt(this, trigger)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        StartupTrace.mark("AppActivity.onCreate.enter")
        super.onCreate(savedInstanceState)
        ContextUtils.registerCurrentActivity(this)
        currentActivityProvider.onActivityCreated(this)

        // 预热 RootComponent：在 SplashScreen 覆盖期间完成所有重量级初始化
        //（AppComponent、childStack、默认 Screen 的 NavigationChild 等），
        // 避免首帧渲染时才触发构造，阻塞 Compose 的关键路径。
        val prewarmedComponent = component

        ReviewPromptHost.bind(reviewPromptHandler)

        initActivityResultLauncher()
        observePictureInPicture()
        // 自动备份的到期检查和打包都在后台执行
        autoBackupRunner.onAppOpened()
        StartupTrace.mark("AppActivity.onCreate.ready")
    }

    /** 当前设备与渠道是否支持用跨 App 悬浮窗气泡承接 AI 后台进度（优先于画中画） */
    private fun canUseOverlayForAiProgress(): Boolean =
        com.wanbaohe.app.service.FloatingRobotService.canShowAiProgressOverlay(this)

    /**
     * 观察"该不该允许自动进画中画"。
     *
     * - 视频播放始终走画中画；
     * - AI 聊天退后台时：若已授予跨 App 悬浮窗权限且渠道支持，优先由悬浮窗气泡展示进度并禁用 AI 画中画
     *   （彻底消除原先悬浮窗与画中画并存导致的空白小窗 Bug）；无悬浮窗权限时再降级走画中画兜底。
     */
    private fun observePictureInPicture() {
        if (!supportsPip) return
        pipScope.launch {
            combine(
                videoPipState.spec,
                component.globalChatActive,
                com.wanbaohe.app.service.FloatingRobotService.isRunning,
            ) { spec, chatActive, _ ->
                spec to chatActive
            }
                .distinctUntilChanged()
                .collect { (spec, chatActive) ->
                    applyPipParams(spec, chatActive)
                }
        }
    }

    private fun applyPipParams(videoSpec: VideoPipSpec?, chatActive: Boolean) {
        val shouldPipForChat = chatActive && !canUseOverlayForAiProgress()
        val builder = PictureInPictureParams.Builder()
        when {
            videoSpec != null -> {
                val (width, height) = videoSpec.aspectRatio()
                builder.setAspectRatio(Rational(width, height))
            }

            shouldPipForChat -> builder.setAspectRatio(Rational(9, 16))
        }
        if (videoSpec != null) {
            // 小窗里也能直接暂停/继续，不用先点开 App
            builder.setActions(listOf(pipToggleAction(isPlaying = videoSpec.isPlaying)))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // 暂停时保留动作但不自动进小窗；AI 聊天在已有悬浮窗权限时不进画中画
            builder.setAutoEnterEnabled(videoSpec?.isPlaying == true || shouldPipForChat)
        }
        runCatching { setPictureInPictureParams(builder.build()) }
    }

    /** 画中画窗口里的播放/暂停按钮：直接投给后台播放服务。 */
    private fun pipToggleAction(isPlaying: Boolean): RemoteAction {
        val toggleIntent = Intent(this, MediaPlaybackService::class.java)
            .setAction(MediaPlaybackService.ACTION_TOGGLE)
        val pendingIntent = PendingIntent.getService(
            this,
            PIP_TOGGLE_REQUEST_CODE,
            toggleIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val label = getString(
            if (isPlaying) MediaR.string.media_pause else MediaR.string.media_play
        )
        val icon = if (isPlaying) {
            MediaR.drawable.ic_media_notification_pause
        } else {
            MediaR.drawable.ic_media_notification_play
        }
        return RemoteAction(
            Icon.createWithResource(this, icon),
            label,
            label,
            pendingIntent,
        )
    }

    private fun initActivityResultLauncher() {
        activityResultLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { _ ->
            if (component.appComponent.getRequestPermissionCode() == PermissionRequest.APK_INSTALL.code) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    if (packageManager.canRequestPackageInstalls()) {
                        component.appComponent.requestPermissionSuccess()
                    } else {
                        component.appComponent.requestPermissionFail()
                        ActionUtils.showToast(
                            this.getString(R.string.grant_permission_manual)
                        )
                    }
                }
            }
        }
    }

    /**
     * 用户主动按 Home / 最近任务退后台时的协调策略：
     * 1. 视频正在播放：优先进入视频画中画（API 26-30 手动触发，API 31+ 由 setAutoEnterEnabled 接管）；
     * 2. AI 聊天进行中且已授予悬浮窗权限：优先拉起全局悬浮窗以气泡展示实时进度，不再进入画中画；
     * 3. AI 聊天进行中但无悬浮窗权限：API 26-30 手动进画中画兜底（API 31+ 已由 setAutoEnterEnabled 兜底）。
     */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val videoSpec = videoPipState.spec.value?.takeIf { it.isPlaying }
        if (videoSpec != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
                supportsPip
            ) {
                val (width, height) = videoSpec.aspectRatio()
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(width, height))
                    .build()
                enterPictureInPictureMode(params)
            }
            return
        }

        val isAiChatActive = component.isGlobalAIChatComponentInitialized &&
            component.globalAIChatComponent.chatUIState.value.chatActive
        if (!isAiChatActive) return

        if (canUseOverlayForAiProgress()) {
            // 有悬浮窗权限时优先用悬浮窗气泡承接后台 AI 进度；若拉起失败则继续向下显式降级进 PiP
            if (com.wanbaohe.app.service.FloatingRobotService.ensureRunningForAiProgress(this)) {
                return
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && supportsPip) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(9, 16))
                .build()
            runCatching { enterPictureInPictureMode(params) }
        }
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        if (isInPictureInPictureMode) {
            videoPipActive = videoPipState.spec.value != null
        }
        // AI 聊天的小窗只展示机器人；视频小窗则由播放页自己只渲染画面，
        // 不能套用 App 级 PiP 模式（那会把整个页面换成机器人）。
        videoPipState.setInPip(isInPictureInPictureMode)
        val isVideoPip = videoPipState.spec.value != null
        if (isInPictureInPictureMode && !isVideoPip) {
            component.appComponent.enterPipMode()
        } else {
            component.appComponent.exitPipMode()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isInPictureInPictureMode) {
            // 从小窗展开回来（或正常回到前台）：用户仍看着画面，播放不该被打断
            videoPipActive = false
        }
        ContextUtils.registerCurrentActivity(this)
        currentActivityProvider.onActivityResumed(this)
        component.appComponent.registerShakeListener()
    }

    override fun onPause() {
        super.onPause()
        component.appComponent.unregisterShakeListener()
        currentActivityProvider.onActivityPaused(this)
        // PiP 进入逻辑已迁移至 onUserLeaveHint (API 26-30) 和 setAutoEnterEnabled (API 31+)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        currentActivityProvider.onWindowFocusChanged(this, hasFocus)
    }

    override fun onStop() {
        super.onStop()
        currentActivityProvider.onActivityStopped(this)
        if (!isChangingConfigurations) {
            authorizationCodeStateHolder.onAppBackgrounded()
        }
        // 在视频画中画里被 stop 且没有先 resume，说明用户把小窗关掉了。
        // 视频页已经不可见，播放内核和前台服务都要收掉，否则后台只剩声音。
        if (videoPipActive && !isChangingConfigurations) {
            videoPipActive = false
            videoPipState.clear()
            mediaPlayback.stop()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        pipScope.cancel()
        ContextUtils.clearCurrentActivity(this)
        currentActivityProvider.onActivityDestroyed(this)
        ReviewPromptHost.unbind(reviewPromptHandler)
    }

    public override fun onStart() {
        super.onStart()
        authorizationCodeStateHolder.onAppForegrounded()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == component.appComponent.getRequestPermissionCode()) {
            // Android 14+ 部分相册授权：仅当本次请求显式包含 READ_MEDIA_VISUAL_USER_SELECTED
            // 且该权限已授予时，才允许同批的 READ_MEDIA_IMAGES / READ_MEDIA_VIDEO 视为满足；
            // 同批其他权限（如 READ_MEDIA_AUDIO、POST_NOTIFICATIONS、ACCESS_MEDIA_LOCATION 等）
            // 仍必须逐一为 GRANTED，避免吞掉其他权限的拒绝结果。
            val partialVisualMediaGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                permissions.contains(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) &&
                hasPermissionAllowed(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            val allSatisfied = permissions.isNotEmpty() &&
                permissions.size == grantResults.size &&
                permissions.indices.all { index ->
                    grantResults[index] == PackageManager.PERMISSION_GRANTED ||
                        (partialVisualMediaGranted && isCoveredByPartialVisualMedia(permissions[index]))
                }
            if (allSatisfied) {
                component.appComponent.requestPermissionSuccess()
            } else if (grantResults.any { it == PackageManager.PERMISSION_DENIED }) {
                // 系统还愿意再弹框时引导"去设置手动授权"是误导, 那是永久拒绝(勾了不再询问)才该说的话
                val permanentlyDenied = permissions.isNotEmpty() && permissions.none { permission ->
                    ActivityCompat.shouldShowRequestPermissionRationale(this, permission)
                }
                component.appComponent.requestPermissionFail()
                if (permanentlyDenied) {
                    ActionUtils.showToast(
                        this.getString(R.string.grant_permission_manual)
                    )
                }
            } else {
                component.appComponent.requestPermissionFail()
            }
        }
    }

    private fun isCoveredByPartialVisualMedia(permission: String): Boolean =
        permission == Manifest.permission.READ_MEDIA_IMAGES ||
            permission == Manifest.permission.READ_MEDIA_VIDEO

    private companion object {
        const val PIP_TOGGLE_REQUEST_CODE = 0x50495041
    }
}
