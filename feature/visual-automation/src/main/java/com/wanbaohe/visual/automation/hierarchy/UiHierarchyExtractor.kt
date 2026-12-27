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

package com.wanbaohe.visual.automation.hierarchy

import android.app.Activity
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.Checkable
import android.widget.EditText
import android.widget.TextView
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.children
import com.shifenmiao.model.ModelProvider.AppJson
import com.t8rin.logger.makeLog
import com.t8rin.modalsheet.PopupOverlayRoles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 进程内免无障碍权限 UI 语义 + 浏览器 DOM 元素提取器。
 *
 * 采集策略：
 * 1. 遍历 `decorView` 下的非 AI 壳层子树（自动跳过 `AI_CHAT` / `AI_CONFIRMATION` / `AI_AUTOMATION_HUD`
 *    以及带 [PopupOverlayRoles.AUTOMATION_IGNORE_SEMANTICS_TAG] 的 Compose 子树）；
 * 2. 对 Compose 视图通过 [RootForTest.semanticsOwner] 同步读取精确的 `boundsInWindow`、文案与动作语义；
 * 3. 对传统 Android `View`（`EditText`、`Button` 等）补齐原生节点；
 * 4. 对可见 `WebView` 注入只读 JS 采集视口内可交互 DOM 节点并映射回窗口像素坐标；
 * 5. 按 IoU 去重并按阅读序（从上到下、从左到右）分配 1..N 的 Set-of-Mark 编号。
 */
object UiHierarchyExtractor {

    private const val MAX_ELEMENTS = 50
    private const val MAX_VISITED_SEMANTICS = 400
    private const val MIN_ELEMENT_SIZE_PX = 10
    private const val WEB_DOM_TIMEOUT_MS = 1200L

    private data class RawCandidate(
        val kind: UiElementKind,
        val source: UiElementSource,
        val label: String,
        val boundsInWindow: Rect,
        val isEditable: Boolean,
        val isSelected: Boolean?,
        val isEnabled: Boolean,
        val zPriority: Int,
    )

    suspend fun extractInteractiveElements(
        activity: Activity,
        cropRectInWindow: Rect,
    ): List<UiElementNode> = withContext(Dispatchers.Main.immediate) {
        val decorView = activity.window.decorView as? ViewGroup ?: return@withContext emptyList()
        val candidates = mutableListOf<RawCandidate>()
        val visibleWebViews = mutableListOf<Pair<WebView, Int>>()

        // 按 Z 顺序从底到顶遍历，顶层业务弹窗（如菜单/业务 BottomSheet）获得更高的 zPriority
        val sortedRoots = decorView.children
            .filter { child ->
                child.visibility == View.VISIBLE &&
                    child.alpha > 0.01f &&
                    !PopupOverlayRoles.isAiShellOverlay(child)
            }
            .sortedBy { it.z }
            .toList()

        sortedRoots.forEachIndexed { zOrder, rootView ->
            collectFromViewTree(
                view = rootView,
                cropRect = cropRectInWindow,
                zPriority = zOrder,
                outCandidates = candidates,
                outWebViews = visibleWebViews,
            )
        }

        // 若有顶层全屏业务弹窗盖在主树上方，仅保留该顶层弹窗及其上方的节点，避免点到被遮挡的底层元素
        val topBusinessPopupZ = sortedRoots
            .indices
            .lastOrNull { idx ->
                val v = sortedRoots[idx]
                v.id == android.R.id.content && v.width >= cropRectInWindow.width() * 0.8f && idx > 0
            }
        if (topBusinessPopupZ != null) {
            candidates.removeAll { it.zPriority < topBusinessPopupZ }
            visibleWebViews.removeAll { it.second < topBusinessPopupZ }
        }

        // 采集可见 WebView 内的可交互 DOM 节点
        for ((webView, zOrder) in visibleWebViews) {
            val domCandidates = extractWebViewElements(webView, cropRectInWindow, zOrder)
            candidates.addAll(domCandidates)
        }

        finalizeElements(candidates, cropRectInWindow)
    }

    private fun collectFromViewTree(
        view: View,
        cropRect: Rect,
        zPriority: Int,
        outCandidates: MutableList<RawCandidate>,
        outWebViews: MutableList<Pair<WebView, Int>>,
    ) {
        if (view.visibility != View.VISIBLE || view.alpha <= 0.01f) return
        if (PopupOverlayRoles.isAiShellOverlay(view)) return

        val bounds = viewBoundsInWindow(view)
        if (!Rect.intersects(bounds, cropRect)) return

        // 1. Compose 根视图：通过 RootForTest 直接读 SemanticsTree
        if (view is RootForTest) {
            runCatching {
                val rootNode = view.semanticsOwner.unmergedRootSemanticsNode
                val visited = IntArray(1)
                collectSemanticsNode(
                    node = rootNode,
                    cropRect = cropRect,
                    zPriority = zPriority,
                    visitedCounter = visited,
                    out = outCandidates,
                )
            }.onFailure { e ->
                makeLog { "UiHierarchyExtractor: compose semantics failed: ${e.message}" }
            }
        }

        // 2. WebView 记录下来稍后异步执行 JS 采集 DOM
        if (view is WebView) {
            if (bounds.width() >= 48 && bounds.height() >= 48) {
                outWebViews.add(view to zPriority)
            }
            return
        }

        // 3. 原生 Android 可交互控件（EditText / 可点击 View）
        if (view !is RootForTest && view !is ViewGroup) {
            val isEditable = view is EditText
            val isClickable = view.isClickable || view.isLongClickable
            if ((isEditable || isClickable) &&
                bounds.width() >= MIN_ELEMENT_SIZE_PX &&
                bounds.height() >= MIN_ELEMENT_SIZE_PX
            ) {
                val label = resolveNativeViewLabel(view)
                val kind = when {
                    isEditable -> UiElementKind.INPUT
                    view is Checkable -> UiElementKind.TOGGLE
                    else -> UiElementKind.BUTTON
                }
                outCandidates.add(
                    RawCandidate(
                        kind = kind,
                        source = UiElementSource.VIEW,
                        label = label,
                        boundsInWindow = bounds,
                        isEditable = isEditable,
                        isSelected = (view as? Checkable)?.isChecked ?: view.isSelected.takeIf { it },
                        isEnabled = view.isEnabled,
                        zPriority = zPriority,
                    )
                )
            }
        }

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                collectFromViewTree(
                    view = view.getChildAt(i),
                    cropRect = cropRect,
                    zPriority = zPriority,
                    outCandidates = outCandidates,
                    outWebViews = outWebViews,
                )
            }
        }
    }

    private fun collectSemanticsNode(
        node: SemanticsNode,
        cropRect: Rect,
        zPriority: Int,
        visitedCounter: IntArray,
        out: MutableList<RawCandidate>,
    ) {
        if (visitedCounter[0] >= MAX_VISITED_SEMANTICS) return
        visitedCounter[0]++

        val config = node.config
        if (config.getOrNull(SemanticsProperties.TestTag) == PopupOverlayRoles.AUTOMATION_IGNORE_SEMANTICS_TAG) {
            return
        }

        val rawBounds = node.boundsInWindow
        val rect = Rect(
            rawBounds.left.roundToInt(),
            rawBounds.top.roundToInt(),
            rawBounds.right.roundToInt(),
            rawBounds.bottom.roundToInt(),
        )

        val inCrop = rect.width() >= MIN_ELEMENT_SIZE_PX &&
            rect.height() >= MIN_ELEMENT_SIZE_PX &&
            Rect.intersects(rect, cropRect)

        val hasEditable = config.contains(SemanticsProperties.EditableText) ||
            config.contains(SemanticsActions.SetText)
        val hasClick = config.contains(SemanticsActions.OnClick)
        val role = config.getOrNull(SemanticsProperties.Role)
        val isToggle = role == Role.Switch || role == Role.Checkbox || role == Role.RadioButton ||
            config.contains(SemanticsProperties.ToggleableState)

        if (inCrop && (hasEditable || hasClick || isToggle)) {
            val isFullScreenBackdrop = rect.width() >= cropRect.width() * 0.92f &&
                rect.height() >= cropRect.height() * 0.85f
            if (!isFullScreenBackdrop) {
                val label = resolveSemanticsLabel(node)
                val kind = when {
                    hasEditable -> UiElementKind.INPUT
                    isToggle -> UiElementKind.TOGGLE
                    role == Role.Button || role == Role.Tab -> UiElementKind.BUTTON
                    else -> UiElementKind.CLICKABLE
                }
                val isEnabled = !config.contains(SemanticsProperties.Disabled)
                val isSelected = config.getOrNull(SemanticsProperties.Selected)
                if (label.isNotBlank() || hasEditable || role != null) {
                    out.add(
                        RawCandidate(
                            kind = kind,
                            source = UiElementSource.COMPOSE,
                            label = label.ifBlank { role?.toString() ?: kind.name.lowercase() },
                            boundsInWindow = rect,
                            isEditable = hasEditable,
                            isSelected = isSelected,
                            isEnabled = isEnabled,
                            zPriority = zPriority,
                        )
                    )
                }
            }
        }

        for (child in node.children) {
            collectSemanticsNode(child, cropRect, zPriority, visitedCounter, out)
        }
    }

    private fun resolveSemanticsLabel(node: SemanticsNode, depth: Int = 0): String {
        val parts = LinkedHashSet<String>()
        val cfg = node.config
        cfg.getOrNull(SemanticsProperties.ContentDescription)
            ?.filter { it.isNotBlank() }
            ?.forEach { parts.add(it.trim()) }
        cfg.getOrNull(SemanticsProperties.Text)
            ?.map { it.text.trim() }
            ?.filter { it.isNotEmpty() }
            ?.forEach { parts.add(it) }
        cfg.getOrNull(SemanticsProperties.EditableText)
            ?.text?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { parts.add(it) }

        if (parts.isEmpty() && depth < 3) {
            for (child in node.children) {
                val childLabel = resolveSemanticsLabel(child, depth + 1)
                if (childLabel.isNotBlank()) {
                    parts.add(childLabel)
                    if (parts.size >= 2) break
                }
            }
        }
        return parts.joinToString(" ").take(64)
    }

    private fun resolveNativeViewLabel(view: View): String {
        val cd = view.contentDescription?.toString()?.trim().orEmpty()
        if (cd.isNotBlank()) return cd.take(64)
        if (view is TextView) {
            val txt = view.text?.toString()?.trim().orEmpty()
            if (txt.isNotBlank()) return txt.take(64)
            val hint = view.hint?.toString()?.trim().orEmpty()
            if (hint.isNotBlank()) return hint.take(64)
        }
        return view.javaClass.simpleName
    }

    private suspend fun extractWebViewElements(
        webView: WebView,
        cropRect: Rect,
        zPriority: Int,
    ): List<RawCandidate> {
        val webBounds = viewBoundsInWindow(webView)
        if (webBounds.width() <= 0 || webBounds.height() <= 0) return emptyList()

        val rawResult = withTimeoutOrNull(WEB_DOM_TIMEOUT_MS) {
            suspendCancellableCoroutine<String?> { cont ->
                runCatching {
                    webView.evaluateJavascript(WEB_DOM_EXTRACT_JS) { value ->
                        if (cont.isActive) cont.resume(value)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } ?: return emptyList()

        val jsonText = unwrapJsJsonString(rawResult) ?: return emptyList()
        val array = runCatching {
            AppJson.parseToJsonElement(jsonText) as? JsonArray
        }.getOrNull() ?: return emptyList()

        val density = webView.resources.displayMetrics.density.coerceAtLeast(1f)
        val result = ArrayList<RawCandidate>(array.size)

        for (item in array) {
            val obj = item as? JsonObject ?: continue
            val vw = obj.float("vw")?.takeIf { it > 0f }
            val vh = obj.float("vh")?.takeIf { it > 0f }
            val scaleX = if (vw != null) webBounds.width().toFloat() / vw else density
            val scaleY = if (vh != null) webBounds.height().toFloat() / vh else density

            val left = (webBounds.left + (obj.float("l") ?: continue) * scaleX).roundToInt()
            val top = (webBounds.top + (obj.float("t") ?: continue) * scaleY).roundToInt()
            val right = (webBounds.left + (obj.float("r") ?: continue) * scaleX).roundToInt()
            val bottom = (webBounds.top + (obj.float("b") ?: continue) * scaleY).roundToInt()

            val rect = Rect(left, top, right, bottom)
            if (!rect.intersect(webBounds)) continue
            if (!Rect.intersects(rect, cropRect)) continue
            if (rect.width() < MIN_ELEMENT_SIZE_PX || rect.height() < MIN_ELEMENT_SIZE_PX) continue

            val tag = obj.str("tag").orEmpty().lowercase()
            val type = obj.str("type").orEmpty().lowercase()
            val text = obj.str("text").orEmpty().trim()
            val editable = tag == "input" && type !in NON_TEXT_INPUT_TYPES ||
                tag == "textarea" ||
                obj.str("ce") == "1"

            val kind = when {
                editable -> UiElementKind.INPUT
                tag == "a" -> UiElementKind.LINK
                type == "checkbox" || type == "radio" -> UiElementKind.TOGGLE
                tag == "button" -> UiElementKind.BUTTON
                else -> UiElementKind.CLICKABLE
            }
            result.add(
                RawCandidate(
                    kind = kind,
                    source = UiElementSource.WEB_DOM,
                    label = text.ifBlank { tag.ifBlank { "element" } }.take(64),
                    boundsInWindow = rect,
                    isEditable = editable,
                    isSelected = null,
                    isEnabled = obj.str("dis") != "1",
                    zPriority = zPriority,
                )
            )
        }
        return result
    }

    private fun finalizeElements(
        candidates: List<RawCandidate>,
        cropRect: Rect,
    ): List<UiElementNode> {
        if (candidates.isEmpty()) return emptyList()

        // 优先保留高层 zPriority 与较精准（面积较小、非容器外框）的候选，再按 IoU 去重
        val ordered = candidates.sortedWith(
            compareByDescending<RawCandidate> { it.zPriority }
                .thenByDescending { it.isEditable }
                .thenByDescending { it.label.isNotBlank() }
                .thenBy { it.boundsInWindow.width().toLong() * it.boundsInWindow.height().toLong() }
        )

        val kept = ArrayList<RawCandidate>(min(ordered.size, MAX_ELEMENTS))
        for (cand in ordered) {
            val clipped = Rect(cand.boundsInWindow)
            if (!clipped.intersect(cropRect)) continue
            if (clipped.width() < MIN_ELEMENT_SIZE_PX || clipped.height() < MIN_ELEMENT_SIZE_PX) continue

            val duplicate = kept.any { existing ->
                iou(existing.boundsInWindow, clipped) > 0.72f
            }
            if (!duplicate) {
                kept.add(cand.copy(boundsInWindow = clipped))
                if (kept.size >= MAX_ELEMENTS) break
            }
        }

        // 按阅读序（大致同行按 X，否则按 Y）编号，便于模型从上到下扫描
        val readingOrder = kept.sortedWith(
            compareBy<RawCandidate> { it.boundsInWindow.top / 24 }
                .thenBy { it.boundsInWindow.left }
        )

        return readingOrder.mapIndexed { idx, cand ->
            val rel = Rect(
                cand.boundsInWindow.left - cropRect.left,
                cand.boundsInWindow.top - cropRect.top,
                cand.boundsInWindow.right - cropRect.left,
                cand.boundsInWindow.bottom - cropRect.top,
            )
            UiElementNode(
                id = idx + 1,
                kind = cand.kind,
                source = cand.source,
                label = cand.label,
                boundsInWindow = cand.boundsInWindow,
                cropRelativeBounds = rel,
                isEditable = cand.isEditable,
                isSelected = cand.isSelected,
                isEnabled = cand.isEnabled,
            )
        }
    }

    private fun iou(a: Rect, b: Rect): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)
        if (interRight <= interLeft || interBottom <= interTop) return 0f
        val interArea = (interRight - interLeft).toFloat() * (interBottom - interTop).toFloat()
        val areaA = a.width().toFloat() * a.height().toFloat()
        val areaB = b.width().toFloat() * b.height().toFloat()
        val union = areaA + areaB - interArea
        return if (union <= 0f) 0f else interArea / union
    }

    private fun viewBoundsInWindow(view: View): Rect {
        val loc = IntArray(2)
        view.getLocationInWindow(loc)
        return Rect(loc[0], loc[1], loc[0] + view.width, loc[1] + view.height)
    }

    private fun unwrapJsJsonString(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed == "null") return null
        return runCatching {
            val elem = AppJson.parseToJsonElement(trimmed)
            when (elem) {
                is JsonPrimitive -> elem.contentOrNull
                else -> trimmed
            }
        }.getOrNull()
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.float(key: String): Float? =
        (this[key] as? JsonPrimitive)?.floatOrNull

    private val NON_TEXT_INPUT_TYPES = setOf(
        "button", "submit", "reset", "checkbox", "radio", "file", "hidden", "image", "range", "color",
    )

    private val WEB_DOM_EXTRACT_JS = """
        (function() {
            try {
                var vw = window.innerWidth || document.documentElement.clientWidth || 0;
                var vh = window.innerHeight || document.documentElement.clientHeight || 0;
                var sel = 'a[href],button,input:not([type="hidden"]),textarea,select,[role="button"],[role="link"],[role="tab"],[role="menuitem"],[role="checkbox"],[role="switch"],[contenteditable="true"],[onclick]';
                var nodes = document.querySelectorAll(sel);
                var out = [];
                for (var i = 0; i < nodes.length && out.length < 45; i++) {
                    var el = nodes[i];
                    var style = window.getComputedStyle(el);
                    if (!style || style.display === 'none' || style.visibility === 'hidden' || parseFloat(style.opacity || '1') < 0.05) continue;
                    var r = el.getBoundingClientRect();
                    if (r.width < 8 || r.height < 8) continue;
                    if (r.bottom <= 0 || r.right <= 0 || r.top >= vh || r.left >= vw) continue;
                    var txt = (el.getAttribute('aria-label') || el.getAttribute('placeholder') || el.innerText || el.value || el.getAttribute('title') || '').trim().replace(/\s+/g, ' ').slice(0, 60);
                    out.push({
                        l: Math.round(r.left),
                        t: Math.round(r.top),
                        r: Math.round(r.right),
                        b: Math.round(r.bottom),
                        tag: (el.tagName || '').toLowerCase(),
                        type: (el.getAttribute('type') || '').toLowerCase(),
                        text: txt,
                        ce: el.isContentEditable ? '1' : '0',
                        dis: el.disabled ? '1' : '0',
                        vw: vw,
                        vh: vh
                    });
                }
                return JSON.stringify(out);
            } catch (e) {
                return '[]';
            }
        })();
    """.trimIndent()
}
