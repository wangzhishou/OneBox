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

import android.app.Activity
import android.graphics.Rect
import com.shifenmiao.interfaces.browser.BrowserAutomationService
import com.shifenmiao.model.automation.AIAction
import com.shifenmiao.model.automation.AutomationResult
import com.shifenmiao.model.automation.ScreenSize
import com.t8rin.logger.makeLog
import com.wanbaohe.visual.automation.VisualAutomationController
import com.wanbaohe.visual.automation.ai.VisualAIClient
import com.wanbaohe.visual.automation.capturer.CaptureStrategy
import com.wanbaohe.visual.automation.capturer.ScreenDiffDetector
import com.wanbaohe.visual.automation.capturer.ScreenshotCapturer
import com.wanbaohe.visual.automation.hierarchy.SetOfMarkAnnotator
import com.wanbaohe.visual.automation.hierarchy.UiElementNode
import com.wanbaohe.visual.automation.hierarchy.UiHierarchyExtractor
import com.wanbaohe.visual.automation.injector.TextInputInjector
import com.wanbaohe.visual.automation.injector.TouchInjector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * UI 自动化领域 Service（供 `ScreenshotUiTool` / `ActOnUiTool` / `AutomateUiTaskTool` 共享）。
 *
 * 核心能力：
 * 1. **穿透浮层 + 观战模式**：
 *    - 读屏（`captureScreenshot`）默认跳过 AI 聊天浮层 / 确认框 / 机器人与模糊遮罩，
 *      优先零闪烁分层截取，命中硬件位图或 `SurfaceView` 时自动隐身 `PixelCopy`；
 *    - 操屏（`executeAction` / `runAutomationTask`）自动收起竖屏 AI 聊天浮层、等待退场动画彻底结束，
 *      在顶部 HUD 展示实时步骤并提供一键急停；
 * 2. **视觉 + 语义树/DOM Set-of-Mark 混合定位**：
 *    - 自动采集 Compose Semantics、原生 View 与 WebView DOM 节点并绘制编号框 `[1]..[N]`；
 *    - 缓存最近一次 [CaptureContext]，支持按 `elementId` 精确点中元素中心，
 *      也支持按平板分栏 `cropRectInWindow` 精确换算窗口坐标；
 * 3. **动作后画面 Diff 校验与死循环防停滞**；
 * 4. **基于风险分级的会话授权检查**（滑动/等待免确认，普通操作任务级授权，高危词强制二次确认）。
 */
@Singleton
class VisualAutomationService @Inject constructor(
    private val visualAIClient: VisualAIClient,
    private val controller: VisualAutomationController,
    private val currentActivityProvider: CurrentActivityProvider,
    private val hostCoordinator: UiAutomationHostCoordinator,
    private val screenshotProcessor: ScreenshotImageProcessor,
    private val browserAutomationService: BrowserAutomationService,
) {

    private companion object {
        const val ACTION_SETTLE_DELAY_MS = 320L
        const val SESSION_AUTH_LEASE_MS = 120_000L
        const val STALL_WARN_THRESHOLD = 2
        const val STALL_ABORT_THRESHOLD = 4

        val HIGH_RISK_KEYWORDS = listOf(
            "支付", "付款", "购买", "下单", "转账", "提现", "充值",
            "删除", "清空", "彻底清除", "注销", "解绑", "重置", "格式化",
            "发送", "提交订单", "确认支付", "授权登录",
            "pay", "payment", "purchase", "checkout", "buy now", "transfer", "withdraw",
            "delete", "remove", "erase", "wipe", "clear all", "unsubscribe", "deactivate",
            "reset", "send message", "submit order", "confirm payment",
        )
    }

    @Volatile
    private var latestCaptureContext: CaptureContext? = null

    @Volatile
    private var sessionAuthExpiryMs: Long = 0L

    private val activeStopRequested = AtomicBoolean(false)

    /**
     * 当前任务是否处于高危动作（用于 [ActOnUiTool.shouldRequireConfirmation] 风险分级）。
     */
    fun shouldRequireConfirmation(action: AIAction): Boolean {
        return when (action) {
            is AIAction.Wait,
            is AIAction.Swipe,
            is AIAction.Done,
            is AIAction.Error -> false
            is AIAction.Click,
            is AIAction.LongPress,
            is AIAction.InputText,
            is AIAction.GoBack -> {
                if (isHighRiskAction(action)) return true
                System.currentTimeMillis() > sessionAuthExpiryMs
            }
        }
    }

    /**
     * 刷新会话级安全授权租期（用户在任务中已同意操作 UI 后调用）。
     */
    fun grantSessionAuthorization() {
        sessionAuthExpiryMs = System.currentTimeMillis() + SESSION_AUTH_LEASE_MS
    }

    /**
     * 主动撤销会话授权（停止任务或用户取消时调用）。
     */
    fun revokeSessionAuthorization() {
        sessionAuthExpiryMs = 0L
    }

    /**
     * 请求急停当前正在运行的 UI 自动化任务（供 HUD 急停按钮或外部取消链路调用）。
     */
    fun requestStopActiveAutomation() {
        activeStopRequested.set(true)
        revokeSessionAuthorization()
        hostCoordinator.requestStopAutomation()
        controller.stopTask()
    }

    /**
     * 单步截取底层业务界面 + Set-of-Mark 语义元素提取，供 [ScreenshotUiTool] 与编排循环使用。
     *
     * @param maxBase64Length 截断 base64 长度，0 表示不截断
     * @param annotateElements 是否在截图副本上叠加 `[1]..[N]` Set-of-Mark 编号框
     * @param hideChatOverlay true 时先收起竖屏 AI 聊天浮层再走硬件 `PixelCopy`；false 时穿透浮层不打断对话
     */
    suspend fun captureScreenshot(
        maxBase64Length: Int = 0,
        annotateElements: Boolean = true,
        hideChatOverlay: Boolean = false,
    ): Result<ScreenshotSnapshot> = runCatching {
        val host = hostCoordinator.hostSnapshot.value
        if (host.isFullScreenAiChatTab && !host.isLandscapeSplitPane) {
            error(
                "Currently on the full-screen Assistant tab (AITabChatScreen) with no underlying business screen. " +
                    "Call navigate_app_screen first to open the target screen, or switch to a business page and use the floating assistant."
            )
        }

        val activity = currentActivityProvider.requireActivity(allowPausedForRead = true)
        if (hideChatOverlay && host.isAiChatOverlayVisible && !host.isLandscapeSplitPane) {
            hostCoordinator.requestHideAiChatOverlay()
            ScreenshotCapturer.awaitAiOverlaysSettled(activity)
        }

        val cropRect = resolveTargetCropRect(activity, host)

        // 截图瞬间隐藏应用内悬浮机器人与自动化 HUD，确保无遮挡
        val capturedFrame = withShellOverlaysSuppressed {
            ScreenshotCapturer.captureUnderlying(
                activity = activity,
                cropRectInWindow = cropRect,
                excludeAiOverlays = true,
                preferPixelCopy = hideChatOverlay || host.isLandscapeSplitPane,
            )
        }

        val rawBitmap = capturedFrame.bitmap
        val fingerprint = ScreenDiffDetector.computeFingerprint(rawBitmap)

        val elements = runCatching {
            UiHierarchyExtractor.extractInteractiveElements(activity, capturedFrame.cropRectInWindow)
        }.getOrElse { e ->
            makeLog { "VisualAutomationService: element extraction failed: ${e.message}" }
            emptyList()
        }

        val browserInfo = runCatching {
            if (browserAutomationService.isAvailable.value) browserAutomationService.getPageInfo() else null
        }.getOrNull()

        val bitmapForEncoding = if (annotateElements && elements.isNotEmpty()) {
            val annotated = SetOfMarkAnnotator.annotate(rawBitmap, elements)
            rawBitmap.recycle()
            annotated
        } else {
            rawBitmap
        }

        val output = screenshotProcessor.process(
            bitmap = bitmapForEncoding,
            name = "screenshot_${System.currentTimeMillis()}",
        )

        val currentHost = hostCoordinator.hostSnapshot.value
        val captureCtx = CaptureContext(
            capturedAtMs = System.currentTimeMillis(),
            windowSize = capturedFrame.windowSize,
            cropRectInWindow = Rect(capturedFrame.cropRectInWindow),
            imageWidth = output.processedWidth,
            imageHeight = output.processedHeight,
            elements = elements,
            fingerprint = fingerprint,
            screenName = currentHost.currentScreenName,
            browserUrl = browserInfo?.url?.takeIf { it.isNotBlank() },
            browserTitle = browserInfo?.title?.takeIf { it.isNotBlank() },
            isLandscapeSplitPane = currentHost.isLandscapeSplitPane,
        )
        latestCaptureContext = captureCtx

        val finalBase64 = if (maxBase64Length > 0 && output.base64.length > maxBase64Length) {
            output.base64.substring(0, maxBase64Length)
        } else {
            output.base64
        }

        ScreenshotSnapshot(
            base64Webp = finalBase64,
            mimeType = output.mimeType,
            screenSize = ScreenSize(output.processedWidth, output.processedHeight),
            windowSize = capturedFrame.windowSize,
            cropRectInWindow = Rect(capturedFrame.cropRectInWindow),
            captureStrategy = capturedFrame.strategy,
            elements = elements,
            screenName = captureCtx.screenName,
            browserUrl = captureCtx.browserUrl,
            browserTitle = captureCtx.browserTitle,
            isLandscapeSplitPane = captureCtx.isLandscapeSplitPane,
            processedSize = output.processedSize,
            processedWidth = output.processedWidth,
            processedHeight = output.processedHeight,
            dataUri = if (finalBase64.length != output.base64.length) {
                "data:${output.mimeType};base64,$finalBase64"
            } else {
                output.dataUri
            },
            truncated = finalBase64.length != output.base64.length,
            cachedFilePath = output.cachedFilePath,
            thumbnailBase64 = output.thumbnailBase64,
        )
    }

    /**
     * 单步执行 UI 动作（带自动收起浮层、等待退场防吞点、指示圈反馈与动作后画面变化校验）。
     */
    suspend fun executeActionWithReport(
        action: AIAction,
        autoHideChatOverlay: Boolean = true,
        verifyScreenChange: Boolean = true,
    ): ActionExecutionReport {
        val host = hostCoordinator.hostSnapshot.value
        if (host.isFullScreenAiChatTab && !host.isLandscapeSplitPane && action !is AIAction.Wait && action !is AIAction.Done) {
            return ActionExecutionReport(
                result = AutomationResult.Failure(
                    "Currently on the full-screen Assistant tab (AITabChatScreen). " +
                        "Navigate to a business screen via navigate_app_screen before acting on UI."
                ),
            )
        }

        val activity = runCatching { currentActivityProvider.requireActivity() }.getOrElse { e ->
            return ActionExecutionReport(AutomationResult.Failure(e.message ?: "No foreground Activity"))
        }

        return runCatching {
            val isMutating = action !is AIAction.Wait && action !is AIAction.Done && action !is AIAction.Error
            if (isMutating) {
                // 确认通过后刷新会话租期，避免后续连续点击重复弹窗
                grantSessionAuthorization()

                // 竖屏下若有 AI 聊天浮层，自动收起进入观战态，让用户直观看见操作并防止 z-order 冲突
                if (autoHideChatOverlay && !host.isLandscapeSplitPane) {
                    hostCoordinator.requestHideAiChatOverlay()
                }
                // 无论浮层是否刚收起，均等待确认框与 AI 聊天浮层淡出动画彻底卸载，避免遮罩吞掉触摸
                ScreenshotCapturer.awaitAiOverlaysSettled(activity)
            }

            val beforeContext = latestCaptureContext
            val beforeFingerprint = if (verifyScreenChange && isMutating) {
                beforeContext?.fingerprint ?: captureQuietFingerprint(activity)
            } else {
                null
            }
            val beforeScreen = hostCoordinator.hostSnapshot.value.currentScreenName
            val beforeUrl = runCatching {
                if (browserAutomationService.isAvailable.value) browserAutomationService.getPageInfo()?.url else null
            }.getOrNull()

            var resolvedTargetDesc = ""
            val result: AutomationResult = when (action) {
                is AIAction.Click -> {
                    val (wx, wy, desc) = resolveWindowPoint(activity, action.x, action.y, action.elementId)
                    resolvedTargetDesc = desc
                    withShellOverlaysSuppressed {
                        TouchInjector.performClick(activity, wx, wy, showIndicator = controller.showClickIndicator)
                    }
                    AutomationResult.Success(action)
                }

                is AIAction.LongPress -> {
                    val (wx, wy, desc) = resolveWindowPoint(activity, action.x, action.y, action.elementId)
                    resolvedTargetDesc = desc
                    withShellOverlaysSuppressed {
                        TouchInjector.performLongPress(
                            activity = activity,
                            x = wx,
                            y = wy,
                            durationMs = action.durationMs.toLong(),
                            showIndicator = controller.showClickIndicator,
                        )
                    }
                    AutomationResult.Success(action)
                }

                is AIAction.Swipe -> {
                    val (fromX, fromY, _) = resolveWindowPoint(activity, action.fromX, action.fromY, null)
                    val (toX, toY, _) = resolveWindowPoint(activity, action.toX, action.toY, null)
                    resolvedTargetDesc = "(${fromX.roundToInt()},${fromY.roundToInt()})->(${toX.roundToInt()},${toY.roundToInt()})"
                    withShellOverlaysSuppressed {
                        TouchInjector.performSwipe(
                            activity = activity,
                            fromX = fromX,
                            fromY = fromY,
                            toX = toX,
                            toY = toY,
                            durationMs = action.durationMs.toLong(),
                            showIndicator = controller.showClickIndicator,
                        )
                    }
                    AutomationResult.Success(action)
                }

                is AIAction.InputText -> {
                    val actionX = action.x
                    val actionY = action.y
                    val targetPoint: Triple<Float, Float, String>? = when {
                        action.elementId != null -> resolveWindowPoint(
                            activity = activity,
                            aiX = actionX ?: 0,
                            aiY = actionY ?: 0,
                            elementId = action.elementId,
                        )
                        actionX != null && actionY != null -> resolveWindowPoint(
                            activity = activity,
                            aiX = actionX,
                            aiY = actionY,
                            elementId = null,
                        )
                        else -> null
                    }
                    resolvedTargetDesc = targetPoint?.third ?: "currentFocus"
                    val inputRes = withShellOverlaysSuppressed {
                        TextInputInjector.inputText(
                            activity = activity,
                            x = targetPoint?.first,
                            y = targetPoint?.second,
                            text = action.text,
                            clearFirst = action.clearFirst,
                            submit = action.submit,
                            showIndicator = controller.showClickIndicator,
                        )
                    }
                    if (inputRes.success) {
                        AutomationResult.Success(action)
                    } else {
                        AutomationResult.Failure(inputRes.detail)
                    }
                }

                is AIAction.GoBack -> {
                    withContext(Dispatchers.Main.immediate) {
                        (activity as? androidx.activity.ComponentActivity)
                            ?.onBackPressedDispatcher?.onBackPressed()
                            ?: @Suppress("DEPRECATION") activity.onBackPressed()
                    }
                    AutomationResult.Success(action)
                }

                is AIAction.Wait -> {
                    delay(action.durationMs.toLong().coerceIn(50L, 15_000L))
                    AutomationResult.Success(action)
                }

                is AIAction.Done -> AutomationResult.Success(action)
                is AIAction.Error -> AutomationResult.Failure(action.message)
            }

            if (result !is AutomationResult.Success || !verifyScreenChange || !isMutating) {
                return@runCatching ActionExecutionReport(
                    result = result,
                    resolvedTarget = resolvedTargetDesc,
                    screenName = hostCoordinator.hostSnapshot.value.currentScreenName,
                )
            }

            // 等待页面渲染/过渡稳定后计算轻量 Diff
            delay(ACTION_SETTLE_DELAY_MS)
            val afterScreen = hostCoordinator.hostSnapshot.value.currentScreenName
            val afterUrl = runCatching {
                if (browserAutomationService.isAvailable.value) browserAutomationService.getPageInfo()?.url else null
            }.getOrNull()
            val afterFingerprint = captureQuietFingerprint(activity)
            val diffScore = if (beforeFingerprint != null && afterFingerprint != null) {
                ScreenDiffDetector.diffScore(beforeFingerprint, afterFingerprint)
            } else {
                0f
            }
            val changed = (beforeScreen.isNotBlank() && afterScreen != beforeScreen) ||
                (beforeUrl != null && afterUrl != null && beforeUrl != afterUrl) ||
                diffScore >= ScreenDiffDetector.DEFAULT_CHANGE_THRESHOLD

            ActionExecutionReport(
                result = result,
                uiChanged = changed,
                diffScore = diffScore,
                resolvedTarget = resolvedTargetDesc,
                screenName = afterScreen,
                browserUrl = afterUrl,
            )
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            makeLog { "VisualAutomationService.executeAction failed: ${e.message}" }
            ActionExecutionReport(AutomationResult.Failure(e.message ?: "Unknown error"))
        }
    }

    /** 兼容旧单步执行签名。 */
    suspend fun executeAction(action: AIAction): AutomationResult =
        executeActionWithReport(action).result

    /**
     * 单步 AI 决策：截一张带 Set-of-Mark 的底层图，让视觉模型决定下一步动作。
     */
    suspend fun decideNextAction(
        taskDescription: String,
        history: List<String>,
    ): AIAction {
        val snapshot = captureScreenshot(
            annotateElements = true,
            hideChatOverlay = true,
        ).getOrElse { e ->
            return AIAction.Error("Screenshot failed: ${e.message}")
        }
        val elementsSummary = snapshot.elements.joinToString("\n") { it.toCompactPromptLine() }
        val pageContext = buildPageContextSummary(snapshot)
        return visualAIClient.requestAction(
            imageDataUri = snapshot.dataUri,
            taskDescription = taskDescription,
            history = history,
            elementsSummary = elementsSummary,
            pageContextSummary = pageContext,
        )
    }

    /**
     * 全自动编排：自动收起助手浮层进入观战态，在顶部 HUD 展示步骤与急停按钮，
     * 循环执行 `PixelCopy + SoM → VisualAIClient → 注入执行 + Diff 停滞检测`，结束后按需恢复聊天面板。
     */
    suspend fun runAutomationTask(
        taskDescription: String,
        maxSteps: Int = 20,
        restoreChatOnFinish: Boolean = true,
    ): AutomationTaskResult {
        val hostBefore = hostCoordinator.hostSnapshot.value
        if (hostBefore.isFullScreenAiChatTab && !hostBefore.isLandscapeSplitPane) {
            return AutomationTaskResult(
                status = AutomationTaskStatus.FAILED,
                message = "Currently on the full-screen Assistant tab (AITabChatScreen). " +
                    "Navigate to a business screen via navigate_app_screen first.",
                steps = emptyList(),
            )
        }

        val wasChatOpen = hostBefore.isAiChatOverlayVisible && !hostBefore.isLandscapeSplitPane
        val history = mutableListOf<String>()
        val stepResults = mutableListOf<StepResult>()
        var consecutiveUnchangedSteps = 0

        activeStopRequested.set(false)
        grantSessionAuthorization()
        val unregisterStop = hostCoordinator.registerStopListener {
            activeStopRequested.set(true)
        }

        if (wasChatOpen) {
            hostCoordinator.requestHideAiChatOverlay()
        }

        try {
            currentActivityProvider.getCurrentActivity()?.let { act ->
                ScreenshotCapturer.awaitAiOverlaysSettled(act)
            }

            var step = 0
            while (step < maxSteps) {
                currentCoroutineContext().ensureActive()
                if (activeStopRequested.get()) {
                    return AutomationTaskResult(
                        status = AutomationTaskStatus.STOPPED_BY_USER,
                        message = "Stopped by user",
                        steps = stepResults,
                    )
                }

                step++
                hostCoordinator.updateHudState(
                    UiAutomationHudState(
                        active = true,
                        stepIndex = step,
                        maxSteps = maxSteps,
                        statusText = "Analyzing screen...",
                        taskLabel = taskDescription.take(40),
                    )
                )

                val action = decideNextAction(taskDescription, history.toList())
                currentCoroutineContext().ensureActive()
                if (activeStopRequested.get()) {
                    return AutomationTaskResult(
                        status = AutomationTaskStatus.STOPPED_BY_USER,
                        message = "Stopped by user",
                        steps = stepResults,
                    )
                }

                stepResults.add(StepResult(step, action))

                if (action is AIAction.Error) {
                    return AutomationTaskResult(
                        status = AutomationTaskStatus.FAILED,
                        message = action.message,
                        steps = stepResults,
                    )
                }
                if (action is AIAction.Done) {
                    return AutomationTaskResult(
                        status = AutomationTaskStatus.COMPLETED,
                        message = action.message,
                        steps = stepResults,
                    )
                }

                // 自动循环中如果 AI 试图触发高危操作（如支付/删除），立刻暂停交还给用户确认
                if (isHighRiskAction(action)) {
                    val label = formatActionForHistory(action, AutomationResult.Success(action))
                    return AutomationTaskResult(
                        status = AutomationTaskStatus.FAILED,
                        message = "Paused before high-risk action ($label). Confirm with the user before executing via act_on_ui.",
                        steps = stepResults,
                    )
                }

                hostCoordinator.updateHudState(
                    UiAutomationHudState(
                        active = true,
                        stepIndex = step,
                        maxSteps = maxSteps,
                        statusText = describeActionBrief(action),
                        taskLabel = taskDescription.take(40),
                    )
                )

                val report = executeActionWithReport(
                    action = action,
                    autoHideChatOverlay = true,
                    verifyScreenChange = true,
                )

                val baseHistory = formatActionForHistory(action, report.result)
                val isMutating = action !is AIAction.Wait
                if (report.result is AutomationResult.Failure) {
                    history.add(baseHistory)
                    return AutomationTaskResult(
                        status = AutomationTaskStatus.FAILED,
                        message = report.result.message,
                        steps = stepResults,
                    )
                }

                if (isMutating) {
                    if (report.uiChanged) {
                        consecutiveUnchangedSteps = 0
                        history.add("$baseHistory (screen changed)")
                    } else {
                        consecutiveUnchangedSteps++
                        val warn = if (consecutiveUnchangedSteps >= STALL_WARN_THRESHOLD) {
                            " [WARNING: screen did NOT change for $consecutiveUnchangedSteps consecutive steps — try a different element or scroll]"
                        } else {
                            " (no visible change)"
                        }
                        history.add("$baseHistory$warn")
                        if (consecutiveUnchangedSteps >= STALL_ABORT_THRESHOLD) {
                            return AutomationTaskResult(
                                status = AutomationTaskStatus.FAILED,
                                message = "Stopped: screen did not change after $consecutiveUnchangedSteps consecutive actions.",
                                steps = stepResults,
                            )
                        }
                    }
                } else {
                    history.add(baseHistory)
                }

                val remainingDelay = (controller.stepDelayMs - ACTION_SETTLE_DELAY_MS).coerceAtLeast(150L)
                delay(remainingDelay)
            }

            return AutomationTaskResult(
                status = AutomationTaskStatus.STEP_LIMIT_REACHED,
                message = "Reached max steps ($maxSteps)",
                steps = stepResults,
            )
        } catch (ce: CancellationException) {
            if (activeStopRequested.get()) {
                return AutomationTaskResult(
                    status = AutomationTaskStatus.STOPPED_BY_USER,
                    message = "Stopped by user",
                    steps = stepResults,
                )
            }
            throw ce
        } finally {
            unregisterStop()
            hostCoordinator.clearHudState()
            hostCoordinator.setSuppressShellOverlays(false)
            if (wasChatOpen && restoreChatOnFinish) {
                hostCoordinator.requestShowAiChatOverlay()
            }
        }
    }

    // ── 坐标解析、风险判断与内部辅助 ──────────────────────────────────────────

    private fun resolveTargetCropRect(activity: Activity, host: UiAutomationHostSnapshot): Rect? {
        if (!host.isLandscapeSplitPane) return null
        val paneBounds = host.targetContentBoundsInWindow ?: return null
        if (paneBounds.width() <= 0 || paneBounds.height() <= 0) return null
        val decor = activity.window.decorView
        val full = Rect(0, 0, decor.width, decor.height)
        val clipped = Rect(paneBounds)
        return if (clipped.intersect(full) && clipped.width() > 0 && clipped.height() > 0) {
            clipped
        } else {
            null
        }
    }

    /**
     * 将 AI 返回的 `elementId` 或截图坐标 `(aiX, aiY)` 映射到宿主窗口绝对像素坐标。
     *
     * 优先级：
     * 1. 若指定了 `elementId` 且命中最近一次截图缓存的 Set-of-Mark 元素，直接取该元素精确中心点；
     * 2. 否则按最近一次截图的 `cropRectInWindow` + `imageWidth/Height` 等比映射并加回裁切偏移（支持平板分栏）。
     */
    private fun resolveWindowPoint(
        activity: Activity,
        aiX: Int,
        aiY: Int,
        elementId: Int?,
    ): Triple<Float, Float, String> {
        val ctx = latestCaptureContext
        if (elementId != null && ctx != null) {
            val matched = ctx.elements.firstOrNull { it.id == elementId }
            if (matched != null) {
                return Triple(
                    matched.windowCenterX.toFloat(),
                    matched.windowCenterY.toFloat(),
                    "#${matched.id} \"${matched.label.take(24)}\" (${matched.windowCenterX},${matched.windowCenterY})",
                )
            }
        }

        val decorView = activity.window.decorView
        val winW = decorView.width.coerceAtLeast(1)
        val winH = decorView.height.coerceAtLeast(1)

        if (ctx != null && ctx.imageWidth > 0 && ctx.imageHeight > 0) {
            val crop = ctx.cropRectInWindow
            val mappedX = crop.left + aiX * crop.width() / ctx.imageWidth.toFloat()
            val mappedY = crop.top + aiY * crop.height() / ctx.imageHeight.toFloat()
            val clampedX = mappedX.coerceIn(0f, (winW - 1).toFloat())
            val clampedY = mappedY.coerceIn(0f, (winH - 1).toFloat())
            return Triple(
                clampedX,
                clampedY,
                "(${clampedX.roundToInt()},${clampedY.roundToInt()})",
            )
        }

        val (actualX, actualY) = controller.mapCoordinates(
            aiX = aiX.toFloat(),
            aiY = aiY.toFloat(),
            screenshotWidth = winW,
            screenshotHeight = winH,
            screenWidth = winW,
            screenHeight = winH,
        )
        return Triple(actualX, actualY, "(${actualX.roundToInt()},${actualY.roundToInt()})")
    }

    private fun isHighRiskAction(action: AIAction): Boolean {
        val textsToCheck = mutableListOf<String>()
        when (action) {
            is AIAction.Click -> {
                textsToCheck.add(action.reason)
                resolveTargetElementLabel(action.x, action.y, action.elementId)?.let(textsToCheck::add)
            }
            is AIAction.LongPress -> {
                textsToCheck.add(action.reason)
                resolveTargetElementLabel(action.x, action.y, action.elementId)?.let(textsToCheck::add)
            }
            is AIAction.InputText -> {
                textsToCheck.add(action.reason)
                textsToCheck.add(action.text)
                resolveTargetElementLabel(action.x ?: -1, action.y ?: -1, action.elementId)?.let(textsToCheck::add)
            }
            is AIAction.GoBack -> textsToCheck.add(action.reason)
            else -> return false
        }
        val combined = textsToCheck.joinToString(" ").lowercase()
        return HIGH_RISK_KEYWORDS.any { keyword -> keyword in combined }
    }

    private fun resolveTargetElementLabel(aiX: Int, aiY: Int, elementId: Int?): String? {
        val ctx = latestCaptureContext ?: return null
        if (elementId != null) {
            ctx.elements.firstOrNull { it.id == elementId }?.let { return it.label }
        }
        if (aiX >= 0 && aiY >= 0) {
            return ctx.elements.firstOrNull { node ->
                node.cropRelativeBounds.contains(aiX, aiY)
            }?.label
        }
        return null
    }

    private suspend fun captureQuietFingerprint(activity: Activity): IntArray? {
        return runCatching {
            val host = hostCoordinator.hostSnapshot.value
            val crop = resolveTargetCropRect(activity, host)
            val frame = withShellOverlaysSuppressed {
                ScreenshotCapturer.captureUnderlying(
                    activity = activity,
                    cropRectInWindow = crop,
                    excludeAiOverlays = true,
                    preferPixelCopy = false,
                )
            }
            val fp = ScreenDiffDetector.computeFingerprint(frame.bitmap)
            frame.bitmap.recycle()
            fp
        }.getOrNull()
    }

    private suspend inline fun <T> withShellOverlaysSuppressed(block: () -> T): T {
        hostCoordinator.setSuppressShellOverlays(true)
        return try {
            ScreenshotCapturer.awaitNextFrame()
            block()
        } finally {
            hostCoordinator.setSuppressShellOverlays(false)
        }
    }

    private fun buildPageContextSummary(snapshot: ScreenshotSnapshot): String = buildString {
        if (snapshot.screenName.isNotBlank()) {
            appendLine("- Active screen: ${snapshot.screenName}")
        }
        if (!snapshot.browserUrl.isNullOrBlank()) {
            appendLine("- Browser URL: ${snapshot.browserUrl}")
            if (!snapshot.browserTitle.isNullOrBlank()) {
                appendLine("- Browser title: ${snapshot.browserTitle}")
            }
        }
        appendLine("- Screenshot size: ${snapshot.processedWidth}x${snapshot.processedHeight} (${snapshot.captureStrategy.name})")
        if (snapshot.isLandscapeSplitPane) {
            appendLine("- Layout: landscape split-pane (cropped to business content pane)")
        }
    }.trim()

    private fun describeActionBrief(action: AIAction): String = when (action) {
        is AIAction.Click -> action.reason.ifBlank {
            action.elementId?.let { "Tap #$it" } ?: "Tap (${action.x}, ${action.y})"
        }
        is AIAction.LongPress -> action.reason.ifBlank {
            action.elementId?.let { "Long press #$it" } ?: "Long press (${action.x}, ${action.y})"
        }
        is AIAction.Swipe -> action.reason.ifBlank { "Swipe screen" }
        is AIAction.InputText -> action.reason.ifBlank { "Type: ${action.text.take(18)}" }
        is AIAction.GoBack -> action.reason.ifBlank { "Go back" }
        is AIAction.Wait -> "Wait ${action.durationMs}ms"
        is AIAction.Done -> action.message.ifBlank { "Done" }
        is AIAction.Error -> action.message
    }

    private fun formatActionForHistory(action: AIAction, result: AutomationResult): String {
        val status = if (result is AutomationResult.Success) "ok" else "fail"
        return "$status: ${controller.formatActionForHistory(action)}"
    }
}

private data class CaptureContext(
    val capturedAtMs: Long,
    val windowSize: ScreenSize,
    val cropRectInWindow: Rect,
    val imageWidth: Int,
    val imageHeight: Int,
    val elements: List<UiElementNode>,
    val fingerprint: IntArray,
    val screenName: String,
    val browserUrl: String?,
    val browserTitle: String?,
    val isLandscapeSplitPane: Boolean,
)

/**
 * 单步截图结果（WebP 原尺寸 + 可选 Set-of-Mark 元素列表与页面上下文）。
 */
data class ScreenshotSnapshot(
    /** 纯 base64，不含 data URI 前缀 */
    val base64Webp: String,
    val mimeType: String,
    /** 本次截图对应的像素尺寸（平板分栏模式下为业务区尺寸） */
    val screenSize: ScreenSize,
    /** 宿主窗口完整像素尺寸 */
    val windowSize: ScreenSize = screenSize,
    /** 本次截图在宿主窗口中的裁切矩形 */
    val cropRectInWindow: Rect = Rect(0, 0, screenSize.width, screenSize.height),
    val captureStrategy: CaptureStrategy = CaptureStrategy.PIXEL_COPY,
    /** 提取出的可交互 Set-of-Mark 元素列表 */
    val elements: List<UiElementNode> = emptyList(),
    val screenName: String = "",
    val browserUrl: String? = null,
    val browserTitle: String? = null,
    val isLandscapeSplitPane: Boolean = false,
    /** 完整的 data URI，可直接作为多模态 message 的 image_url 字段 */
    val dataUri: String,
    /** 是否因长度限制被截断 */
    val truncated: Boolean = false,
    /** 压缩后字节数（截断前） */
    val processedSize: Long = 0L,
    /** 压缩后尺寸（截断前） */
    val processedWidth: Int = 0,
    val processedHeight: Int = 0,
    /** 持久化到 AppStorageRegistry 缓存目录的本地路径 */
    val cachedFilePath: String? = null,
    /** 200px 边长的 WebP 缩略图 data URI */
    val thumbnailBase64: String? = null,
)

/**
 * 单步动作执行报告（含动作后画面 Diff 校验与目标解析信息）。
 */
data class ActionExecutionReport(
    val result: AutomationResult,
    val uiChanged: Boolean = false,
    val diffScore: Float = 0f,
    val resolvedTarget: String = "",
    val screenName: String = "",
    val browserUrl: String? = null,
)

data class StepResult(
    val step: Int,
    val action: AIAction,
)

enum class AutomationTaskStatus { COMPLETED, FAILED, STEP_LIMIT_REACHED, STOPPED_BY_USER }

data class AutomationTaskResult(
    val status: AutomationTaskStatus,
    val message: String,
    val steps: List<StepResult>,
)
