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

package com.wanbaohe.visual.automation.service

import android.graphics.Rect
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.CopyOnWriteArraySet
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 当前宿主壳层环境快照：描述助手浮层状态、多形态分栏（横屏/平板）与当前业务页面。
 */
@Immutable
data class UiAutomationHostSnapshot(
    val currentScreenName: String = "",
    val isFullScreenAiChatTab: Boolean = false,
    val isAiChatOverlayVisible: Boolean = false,
    val isLandscapeSplitPane: Boolean = false,
    /** 横屏/平板分栏模式下左侧业务区在窗口中的像素矩形；竖屏全屏为 null。 */
    val targetContentBoundsInWindow: Rect? = null,
)

/**
 * 自动化观战态顶部 HUD 状态（展示进度并提供随时急停入口）。
 */
@Immutable
data class UiAutomationHudState(
    val active: Boolean = false,
    val stepIndex: Int = 0,
    val maxSteps: Int = 0,
    val statusText: String = "",
    val taskLabel: String = "",
)

/**
 * 连接 `feature:app` 壳层（AppContent / AdaptiveNavigationLayout）与 `feature:visual-automation`
 * 的单向协调器，实现以下能力：
 * 1. 感知当前是「竖屏浮层」「横屏分栏」还是「全屏助手 Tab」；
 * 2. 操作前收起 AI 聊天浮层进入「观战模式」，结束后按需恢复；
 * 3. 截图/点击瞬间临时隐藏应用内悬浮机器人与自动化 HUD，防止遮挡与吞点击；
 * 4. 承接用户在 HUD 上触发的一键急停回调。
 */
@Singleton
class UiAutomationHostCoordinator @Inject constructor() {

    private val _hostSnapshot = MutableStateFlow(UiAutomationHostSnapshot())
    val hostSnapshot: StateFlow<UiAutomationHostSnapshot> = _hostSnapshot.asStateFlow()

    private val _hudState = MutableStateFlow(UiAutomationHudState())
    val hudState: StateFlow<UiAutomationHudState> = _hudState.asStateFlow()

    /**
     * true 表示正在执行截屏或注入触摸瞬间：壳层需临时隐藏应用内小机器人与 HUD，
     * 确保既不出现在截图里，也不拦截自动触摸事件。
     */
    private val _suppressShellOverlays = MutableStateFlow(false)
    val suppressShellOverlays: StateFlow<Boolean> = _suppressShellOverlays.asStateFlow()

    @Volatile
    private var showAiChatHandler: (() -> Unit)? = null

    @Volatile
    private var hideAiChatHandler: (() -> Unit)? = null

    private val stopListeners = CopyOnWriteArraySet<() -> Unit>()

    fun bindChatOverlayHandlers(
        showAiChat: () -> Unit,
        hideAiChat: () -> Unit,
    ) {
        showAiChatHandler = showAiChat
        hideAiChatHandler = hideAiChat
    }

    fun unbindChatOverlayHandlers(
        showAiChat: () -> Unit,
        hideAiChat: () -> Unit,
    ) {
        if (showAiChatHandler === showAiChat) showAiChatHandler = null
        if (hideAiChatHandler === hideAiChat) hideAiChatHandler = null
    }

    fun updateShellState(
        currentScreenName: String,
        isFullScreenAiChatTab: Boolean,
        isAiChatOverlayVisible: Boolean,
        isLandscapeSplitPane: Boolean,
    ) {
        _hostSnapshot.update { prev ->
            prev.copy(
                currentScreenName = currentScreenName,
                isFullScreenAiChatTab = isFullScreenAiChatTab,
                isAiChatOverlayVisible = isAiChatOverlayVisible,
                isLandscapeSplitPane = isLandscapeSplitPane,
                targetContentBoundsInWindow = if (isLandscapeSplitPane) {
                    prev.targetContentBoundsInWindow
                } else {
                    null
                },
            )
        }
    }

    fun updateLandscapeContentBounds(bounds: Rect?) {
        _hostSnapshot.update { prev ->
            if (prev.targetContentBoundsInWindow == bounds) prev
            else prev.copy(targetContentBoundsInWindow = bounds?.let(::Rect))
        }
    }

    fun requestHideAiChatOverlay(): Boolean {
        val wasVisible = _hostSnapshot.value.isAiChatOverlayVisible
        if (wasVisible) {
            hideAiChatHandler?.invoke()
        }
        return wasVisible
    }

    fun requestShowAiChatOverlay() {
        showAiChatHandler?.invoke()
    }

    fun setSuppressShellOverlays(suppress: Boolean) {
        _suppressShellOverlays.value = suppress
    }

    fun updateHudState(state: UiAutomationHudState) {
        _hudState.value = state
    }

    fun clearHudState() {
        _hudState.value = UiAutomationHudState()
    }

    fun registerStopListener(listener: () -> Unit): () -> Unit {
        stopListeners.add(listener)
        return { stopListeners.remove(listener) }
    }

    fun requestStopAutomation() {
        stopListeners.forEach { listener -> runCatching { listener() } }
    }
}
