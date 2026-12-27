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

package com.wanbaohe.visual.automation.capturer

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import com.shifenmiao.model.automation.ScreenSize
import com.t8rin.logger.makeLog
import com.t8rin.modalsheet.PopupOverlayRoles
import com.wanbaohe.core.ui.widget.enhanced.AutomationBackdropBlurControl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

/**
 * 截图采集模式记录，便于日志排查与工具结果回传。
 */
enum class CaptureStrategy {
    PIXEL_COPY,
    LAYERED_SOFTWARE,
    STEALTH_PIXEL_COPY,
}

data class CapturedFrame(
    val bitmap: Bitmap,
    val windowSize: ScreenSize,
    val cropRectInWindow: Rect,
    val strategy: CaptureStrategy,
)

/**
 * App 内分层截图工具。
 *
 * 核心能力：
 * 1. **穿透 AI 浮层**：识别并跳过挂在 `decorView` 上标记为 [PopupOverlayRoles.AI_SHELL_ROLES]
 *    的助手聊天浮层、确认弹窗与自动化 HUD，保留底层业务页面与业务弹窗；
 * 2. **硬件优先 + 零闪烁双轨**：
 *    - 当无 AI 壳层覆盖（如自动收起后的观战态、横屏分栏态）时，直接走 `PixelCopy`（API 26+），
 *      完整捕获 WebView、SurfaceView/3D 舞台、视频、Liquid Glass 与 Coil 硬件位图；
 *    - 当 AI 聊天浮层保持打开（`screenshot_ui` 纯读屏穿透）时，先尝试零闪烁的 Z 序分层绘制，
 *      若命中硬件位图异常 / 空白帧 / SurfaceView，则自动无缝降级为 1 帧隐身 `PixelCopy`
 *      （瞬时关闭 `DialogBackdropHost` 模糊并隐藏 AI 浮层，截完在 `finally` 恢复）；
 * 3. **等待退场防竞态**：提供 [awaitAiOverlaysSettled]，确保确认框淡出动画彻底结束后再注入触摸或截屏。
 */
object ScreenshotCapturer {

    private const val PIXEL_COPY_TIMEOUT_MS = 1500L
    private const val OVERLAY_SETTLE_POLL_MS = 24L

    /**
     * 智能截取底层业务画面（推荐主入口）。
     *
     * @param activity 宿主 Activity
     * @param cropRectInWindow 可选裁剪区域（如平板分栏模式仅截左侧业务区）；null 表示整窗
     * @param excludeAiOverlays true 时跳过 AI 聊天浮层 / 确认框 / HUD
     * @param preferPixelCopy 强制优先走 `PixelCopy`（即使存在 AI 浮层也走单帧隐身 `PixelCopy`）
     */
    suspend fun captureUnderlying(
        activity: Activity,
        cropRectInWindow: Rect? = null,
        excludeAiOverlays: Boolean = true,
        preferPixelCopy: Boolean = false,
    ): CapturedFrame = withContext(Dispatchers.Main.immediate) {
        val decorView = activity.window.decorView as ViewGroup
        val winW = decorView.width
        val winH = decorView.height
        require(winW > 0 && winH > 0) { "DecorView is not laid out yet (${winW}x${winH})" }

        val fullRect = Rect(0, 0, winW, winH)
        val effectiveCrop = cropRectInWindow?.let { req ->
            Rect(req).also { r ->
                if (!r.intersect(fullRect) || r.width() <= 0 || r.height() <= 0) {
                    r.set(fullRect)
                }
            }
        } ?: fullRect

        val aiOverlays = if (excludeAiOverlays) findVisibleAiShellOverlays(decorView) else emptyList()

        // 路径 1：没有 AI 壳层遮挡 -> 直接走 PixelCopy（零闪烁 + 完整硬件渲染）
        if (aiOverlays.isEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val hardware = requestWindowPixelCopy(activity, effectiveCrop)
                if (hardware != null) {
                    return@withContext CapturedFrame(
                        bitmap = hardware,
                        windowSize = ScreenSize(winW, winH),
                        cropRectInWindow = effectiveCrop,
                        strategy = CaptureStrategy.PIXEL_COPY,
                    )
                }
            }
            val software = drawFilteredDecorChildren(decorView, effectiveCrop, excludeAiOverlays)
            return@withContext CapturedFrame(
                bitmap = software,
                windowSize = ScreenSize(winW, winH),
                cropRectInWindow = effectiveCrop,
                strategy = CaptureStrategy.LAYERED_SOFTWARE,
            )
        }

        // 路径 2：AI 浮层打开中（纯读屏穿透）
        // 若未强制 PixelCopy 且底层不含 SurfaceView，先尝试零闪烁分层软件绘制
        val hasSurfaceView = hasVisibleSurfaceViewOutsideAiOverlays(decorView)
        if (!preferPixelCopy && !hasSurfaceView) {
            val softwareAttempt = runCatching {
                drawFilteredDecorChildren(decorView, effectiveCrop, excludeAiOverlays = true)
            }.onFailure { e ->
                // 常见场景：底层 Compose Picture 含 Bitmap.Config.HARDWARE，回落隐身 PixelCopy
                makeLog { "ScreenshotCapturer: layered software draw fell back to stealth PixelCopy: ${e.message}" }
            }.getOrNull()

            if (softwareAttempt != null) {
                val fp = ScreenDiffDetector.computeFingerprint(softwareAttempt)
                if (!ScreenDiffDetector.isUniformFrame(fp)) {
                    return@withContext CapturedFrame(
                        bitmap = softwareAttempt,
                        windowSize = ScreenSize(winW, winH),
                        cropRectInWindow = effectiveCrop,
                        strategy = CaptureStrategy.LAYERED_SOFTWARE,
                    )
                } else {
                    softwareAttempt.recycle()
                }
            }
        }

        // 路径 3：单帧隐身 PixelCopy（瞬时隐藏 AI 壳层 + 关闭 BackdropBlur → VSync → PixelCopy → 恢复）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val stealth = captureWithStealthPixelCopy(activity, aiOverlays, effectiveCrop)
            if (stealth != null) {
                return@withContext CapturedFrame(
                    bitmap = stealth,
                    windowSize = ScreenSize(winW, winH),
                    cropRectInWindow = effectiveCrop,
                    strategy = CaptureStrategy.STEALTH_PIXEL_COPY,
                )
            }
        }

        // 最终兜底（API < 26 或极端失败场景）
        val fallback = drawFilteredDecorChildren(decorView, effectiveCrop, excludeAiOverlays)
        CapturedFrame(
            bitmap = fallback,
            windowSize = ScreenSize(winW, winH),
            cropRectInWindow = effectiveCrop,
            strategy = CaptureStrategy.LAYERED_SOFTWARE,
        )
    }

    /**
     * 等待 `decorView` 上所有 AI 聊天浮层与工具确认框退场完毕（防止淡出动画中的遮罩吞掉触摸事件）。
     *
     * @param rolesToWait 需要等待消失的角色集合，默认等待 AI 聊天层与确认弹窗层
     * @param timeoutMs 最大等待时间，超时后安全返回而不死等
     */
    suspend fun awaitAiOverlaysSettled(
        activity: Activity,
        rolesToWait: Set<String> = setOf(
            PopupOverlayRoles.AI_CHAT,
            PopupOverlayRoles.AI_CONFIRMATION,
        ),
        timeoutMs: Long = 700L,
    ) = withContext(Dispatchers.Main.immediate) {
        val decorView = activity.window.decorView as? ViewGroup ?: return@withContext
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val stillMounted = decorView.children.any { child ->
                PopupOverlayRoles.getRole(child) in rolesToWait
            }
            if (!stillMounted) break
            delay(OVERLAY_SETTLE_POLL_MS)
        }
        // 至少再等一帧 VSync，保证 RenderThread 提交无遮罩的新帧且焦点/点击分发树已更新
        awaitNextFrame()
    }

    /**
     * 挂起等待下一帧 Choreographer VSync 回调。
     */
    suspend fun awaitNextFrame() = withContext(Dispatchers.Main.immediate) {
        withTimeoutOrNull(100L) {
            suspendCancellableCoroutine<Unit> { cont ->
                val callback = Choreographer.FrameCallback {
                    if (cont.isActive) cont.resume(Unit)
                }
                Choreographer.getInstance().postFrameCallback(callback)
                cont.invokeOnCancellation {
                    Choreographer.getInstance().removeFrameCallback(callback)
                }
            }
        }
        Unit
    }

    /**
     * 兼容旧同步 API：截取底层（跳过 AI 壳层）。
     */
    fun capture(activity: Activity): Bitmap {
        val decorView = activity.window.decorView as ViewGroup
        val fullRect = Rect(0, 0, decorView.width, decorView.height)
        return runCatching {
            drawFilteredDecorChildren(decorView, fullRect, excludeAiOverlays = true)
        }.getOrElse {
            val bitmap = Bitmap.createBitmap(
                decorView.width.coerceAtLeast(1),
                decorView.height.coerceAtLeast(1),
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(bitmap)
            decorView.draw(canvas)
            bitmap
        }
    }

    fun captureToBase64(activity: Activity, quality: Int = 85): String {
        val bitmap = capture(activity)
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
        val bytes = output.toByteArray()
        bitmap.recycle()
        return android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    }

    fun captureToDataUri(activity: Activity, quality: Int = 85): String {
        val base64 = captureToBase64(activity, quality)
        return "data:image/jpeg;base64,$base64"
    }

    fun getScreenSize(activity: Activity): ScreenSize {
        val decorView = activity.window.decorView
        return ScreenSize(decorView.width, decorView.height)
    }

    // ── 内部实现 ────────────────────────────────────────────────────────────

    private fun findVisibleAiShellOverlays(decorView: ViewGroup): List<View> =
        decorView.children.filter { child ->
            child.visibility == View.VISIBLE && PopupOverlayRoles.isAiShellOverlay(child)
        }.toList()

    private suspend fun captureWithStealthPixelCopy(
        activity: Activity,
        aiOverlays: List<View>,
        cropRect: Rect,
    ): Bitmap? {
        val savedVisibilities = aiOverlays.map { it to it.visibility }
        val prevSuppressBlur = AutomationBackdropBlurControl.suppressBlur
        return try {
            AutomationBackdropBlurControl.suppressBlur = true
            aiOverlays.forEach { it.visibility = View.INVISIBLE }
            // 等 2 帧 VSync，确保 Compose 重组关闭 blur + RenderThread 完成提交
            awaitNextFrame()
            awaitNextFrame()
            requestWindowPixelCopy(activity, cropRect)
        } finally {
            savedVisibilities.forEach { (view, vis) ->
                runCatching { view.visibility = vis }
            }
            AutomationBackdropBlurControl.suppressBlur = prevSuppressBlur
        }
    }

    private suspend fun requestWindowPixelCopy(
        activity: Activity,
        cropRect: Rect,
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val w = cropRect.width()
        val h = cropRect.height()
        if (w <= 0 || h <= 0) return null

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val resultCode = withTimeoutOrNull(PIXEL_COPY_TIMEOUT_MS) {
            suspendCancellableCoroutine<Int> { cont ->
                runCatching {
                    PixelCopy.request(
                        activity.window,
                        cropRect,
                        bitmap,
                        { copyResult ->
                            if (cont.isActive) cont.resume(copyResult)
                        },
                        Handler(Looper.getMainLooper()),
                    )
                }.onFailure { e ->
                    makeLog { "ScreenshotCapturer: PixelCopy.request threw: ${e.message}" }
                    if (cont.isActive) cont.resume(PixelCopy.ERROR_UNKNOWN)
                }
            }
        }
        return if (resultCode == PixelCopy.SUCCESS) {
            bitmap
        } else {
            makeLog { "ScreenshotCapturer: PixelCopy failed code=$resultCode" }
            bitmap.recycle()
            null
        }
    }

    /**
     * 按 Z 顺序逐个绘制 `decorView` 下的非 AI 壳层子 View，并补绘 `TextureView` 内容。
     */
    private fun drawFilteredDecorChildren(
        decorView: ViewGroup,
        cropRect: Rect,
        excludeAiOverlays: Boolean,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(cropRect.width(), cropRect.height(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val rootSave = canvas.save()
        canvas.translate(-cropRect.left.toFloat(), -cropRect.top.toFloat())
        decorView.background?.let { bg ->
            bg.setBounds(0, 0, decorView.width, decorView.height)
            bg.draw(canvas)
        }

        val sortedChildren = decorView.children
            .filter { child ->
                child.visibility == View.VISIBLE &&
                    child.alpha > 0.01f &&
                    (!excludeAiOverlays || !PopupOverlayRoles.isAiShellOverlay(child))
            }
            .sortedBy { it.z }
            .toList()

        for (child in sortedChildren) {
            val childSave = canvas.save()
            canvas.translate(child.x, child.y)
            child.draw(canvas)
            canvas.restoreToCount(childSave)
        }

        // TextureView 在软件 Canvas 中默认透明，补绘其离屏纹理位图
        for (child in sortedChildren) {
            compositeTextureViews(child, canvas)
        }

        canvas.restoreToCount(rootSave)
        return bitmap
    }

    private fun compositeTextureViews(view: View, canvas: Canvas) {
        if (view.visibility != View.VISIBLE || view.alpha <= 0.01f) return
        if (view is TextureView && view.isAvailable) {
            val texBmp = runCatching { view.bitmap }.getOrNull()
            if (texBmp != null) {
                val loc = IntArray(2)
                view.getLocationInWindow(loc)
                canvas.drawBitmap(texBmp, loc[0].toFloat(), loc[1].toFloat(), null)
                texBmp.recycle()
            }
            return
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                compositeTextureViews(view.getChildAt(i), canvas)
            }
        }
    }

    private fun hasVisibleSurfaceViewOutsideAiOverlays(decorView: ViewGroup): Boolean {
        fun scan(view: View): Boolean {
            if (view.visibility != View.VISIBLE || view.alpha <= 0.01f) return false
            if (PopupOverlayRoles.isAiShellOverlay(view)) return false
            if (view is SurfaceView) return true
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    if (scan(view.getChildAt(i))) return true
                }
            }
            return false
        }
        return decorView.children.any { scan(it) }
    }
}
