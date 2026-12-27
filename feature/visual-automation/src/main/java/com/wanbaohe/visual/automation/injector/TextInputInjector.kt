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

package com.wanbaohe.visual.automation.injector

import android.app.Activity
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.WebView
import android.widget.EditText
import androidx.core.view.children
import com.t8rin.logger.makeLog
import com.t8rin.modalsheet.PopupOverlayRoles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class TextInputResult(
    val success: Boolean,
    val detail: String,
)

/**
 * App 内部多引擎文字输入注入器。
 *
 * 完整支持三类输入宿主（均无需无障碍权限）：
 * 1. **Jetpack Compose `TextField` / `BasicTextField` / `TextFieldState`**：
 *    通过当前焦点 `AndroidComposeView.onCreateInputConnection(EditorInfo)` 获取活跃输入会话并执行
 *    `commitText`（天然支持中文、Unicode 与表情）及 `performEditorAction` / `KEYCODE_ENTER` 提交；
 * 2. **内置浏览器 `WebView`**：
 *    优先向 `document.activeElement` 通过原生属性 setter 写入并派发 `input`/`change` 事件
 *    （兼容 React/Vue/SPA 输入框），必要时回退 `InputConnection`；
 * 3. **传统 Android `EditText`**：直接操作文本与光标。
 */
object TextInputInjector {

    private const val WEB_INPUT_TIMEOUT_MS = 1200L

    /**
     * 在可选目标坐标点击聚焦后输入文字。
     *
     * @param x 可选输入框窗口 X 坐标；为 null 时直接向当前已聚焦输入框输入
     * @param y 可选输入框窗口 Y 坐标
     * @param text 要输入的文本
     * @param clearFirst 是否先清空原有内容
     * @param submit 输入完成后是否触发提交（搜索/回车）
     * @param showIndicator 点击聚焦时是否显示视觉指示圈
     */
    suspend fun inputText(
        activity: Activity,
        x: Float? = null,
        y: Float? = null,
        text: String,
        clearFirst: Boolean = false,
        submit: Boolean = false,
        simulateTyping: Boolean = false,
        typingDelayMs: Long = 40L,
        showIndicator: Boolean = false,
    ): TextInputResult = withContext(Dispatchers.Main.immediate) {
        if (x != null && y != null) {
            TouchInjector.performClick(activity, x, y, showIndicator = showIndicator)
            delay(220L)
        }

        val focused = resolveFocusedTargetView(activity, x, y)
            ?: return@withContext TextInputResult(
                success = false,
                detail = "No focused editable view found. Provide x/y or elementId for the input field, or click it first.",
            )

        // 1. 传统 EditText
        if (focused is EditText) {
            inputTextDirectly(
                editText = focused,
                text = text,
                clearFirst = clearFirst,
                submit = submit,
                simulateTyping = simulateTyping,
                typingDelayMs = typingDelayMs,
            )
            return@withContext TextInputResult(
                success = true,
                detail = "Typed into EditText (${text.length} chars)",
            )
        }

        // 2. WebView（内置浏览器 / 内嵌网页）
        if (focused is WebView) {
            val jsOk = inputIntoWebView(focused, text, clearFirst, submit)
            if (jsOk) {
                return@withContext TextInputResult(
                    success = true,
                    detail = "Typed into WebView active element (${text.length} chars)",
                )
            }
        }

        // 3. Jetpack Compose TextField / BasicTextField / TextFieldState 及任意支持 InputConnection 的 View
        val icResult = inputViaInputConnection(
            view = focused,
            text = text,
            clearFirst = clearFirst,
            submit = submit,
            simulateTyping = simulateTyping,
            typingDelayMs = typingDelayMs,
        )
        if (icResult.success) {
            return@withContext icResult
        }

        // 4. 若命中坐标下有 WebView 但焦点停留在外层容器，再尝试直接向该 WebView 注入
        if (x != null && y != null) {
            val hitView = TouchInjector.findViewAt(activity, x, y)
            if (hitView is WebView && hitView !== focused) {
                if (inputIntoWebView(hitView, text, clearFirst, submit)) {
                    return@withContext TextInputResult(
                        success = true,
                        detail = "Typed into hit WebView (${text.length} chars)",
                    )
                }
            }
        }

        icResult
    }

    /**
     * 直接向已知 `EditText` 输入文字（兼容旧 API）。
     */
    suspend fun inputTextDirectly(
        editText: EditText,
        text: String,
        clearFirst: Boolean = true,
        submit: Boolean = false,
        simulateTyping: Boolean = false,
        typingDelayMs: Long = 40L,
    ) = withContext(Dispatchers.Main.immediate) {
        editText.requestFocus()
        if (clearFirst) {
            editText.setText("")
        }
        if (simulateTyping) {
            text.forEach { ch ->
                editText.append(ch.toString())
                delay(typingDelayMs)
            }
        } else if (clearFirst) {
            editText.setText(text)
            editText.setSelection(text.length)
        } else {
            val selEnd = editText.selectionEnd.coerceIn(0, editText.text?.length ?: 0)
            editText.text?.insert(selEnd, text)
            editText.setSelection((selEnd + text.length).coerceAtMost(editText.text?.length ?: 0))
        }
        if (submit) {
            val imeAction = editText.imeOptions and EditorInfo.IME_MASK_ACTION
            if (imeAction != EditorInfo.IME_ACTION_NONE && imeAction != EditorInfo.IME_ACTION_UNSPECIFIED) {
                editText.onEditorAction(imeAction)
            } else {
                dispatchEnterKey(editText)
            }
        }
    }

    // ── 内部实现 ────────────────────────────────────────────────────────────

    private fun resolveFocusedTargetView(activity: Activity, x: Float?, y: Float?): View? {
        val current = activity.currentFocus
        if (current != null && !isInsideAiShellOverlay(current)) {
            return current
        }

        val decorView = activity.window.decorView as? ViewGroup ?: return null
        val nonAiRoots = decorView.children
            .filter { it.visibility == View.VISIBLE && !PopupOverlayRoles.isAiShellOverlay(it) }
            .sortedByDescending { it.z }

        for (root in nonAiRoots) {
            val focusedChild = root.findFocus()
            if (focusedChild != null) return focusedChild
        }

        if (x != null && y != null) {
            return TouchInjector.findViewAt(activity, x, y)
        }
        return nonAiRoots.firstOrNull()
    }

    private fun isInsideAiShellOverlay(view: View): Boolean {
        var cur: View? = view
        while (cur != null) {
            if (PopupOverlayRoles.isAiShellOverlay(cur)) return true
            cur = cur.parent as? View
        }
        return false
    }

    private suspend fun inputViaInputConnection(
        view: View,
        text: String,
        clearFirst: Boolean,
        submit: Boolean,
        simulateTyping: Boolean,
        typingDelayMs: Long,
    ): TextInputResult {
        val editorInfo = EditorInfo()
        val ic = runCatching { view.onCreateInputConnection(editorInfo) }
            .onFailure { e -> makeLog { "TextInputInjector: onCreateInputConnection failed: ${e.message}" } }
            .getOrNull()
            ?: return TextInputResult(
                success = false,
                detail = "Focused view (${view.javaClass.simpleName}) has no active InputConnection. " +
                    "Tap the target text field first or pass its x/y/elementId.",
            )

        return try {
            ic.beginBatchEdit()
            if (clearFirst) {
                val selectedAll = ic.performContextMenuAction(android.R.id.selectAll)
                if (selectedAll) {
                    ic.commitText("", 1)
                } else {
                    ic.deleteSurroundingText(10_000, 10_000)
                }
            }
            if (simulateTyping) {
                ic.endBatchEdit()
                text.forEach { ch ->
                    ic.commitText(ch.toString(), 1)
                    delay(typingDelayMs)
                }
            } else {
                ic.commitText(text, 1)
                ic.endBatchEdit()
            }

            if (submit) {
                delay(60L)
                val imeAction = editorInfo.imeOptions and EditorInfo.IME_MASK_ACTION
                val handled = if (
                    imeAction == EditorInfo.IME_ACTION_SEARCH ||
                    imeAction == EditorInfo.IME_ACTION_DONE ||
                    imeAction == EditorInfo.IME_ACTION_GO ||
                    imeAction == EditorInfo.IME_ACTION_SEND ||
                    imeAction == EditorInfo.IME_ACTION_NEXT
                ) {
                    ic.performEditorAction(imeAction)
                } else {
                    false
                }
                if (!handled) {
                    val now = SystemClock.uptimeMillis()
                    ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 0))
                    ic.sendKeyEvent(KeyEvent(now, now + 20, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0))
                }
            }
            TextInputResult(
                success = true,
                detail = "Committed text via InputConnection on ${view.javaClass.simpleName} (${text.length} chars)",
            )
        } catch (e: Exception) {
            makeLog { "TextInputInjector: InputConnection commit failed: ${e.message}" }
            TextInputResult(false, "InputConnection failed: ${e.message}")
        }
    }

    private suspend fun inputIntoWebView(
        webView: WebView,
        text: String,
        clearFirst: Boolean,
        submit: Boolean,
    ): Boolean {
        val escaped = text
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
        val js = """
            (function() {
                try {
                    var el = document.activeElement;
                    if (!el || el === document.body || el === document.documentElement) {
                        el = document.querySelector('input:focus, textarea:focus, [contenteditable="true"]:focus');
                    }
                    if (!el) return 'NO_FOCUS';
                    var tag = (el.tagName || '').toLowerCase();
                    var val = '$escaped';
                    if (tag === 'input' || tag === 'textarea') {
                        var nextVal = ${if (clearFirst) "val" else "(el.value || '') + val"};
                        var proto = tag === 'textarea' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
                        var setter = Object.getOwnPropertyDescriptor(proto, 'value') && Object.getOwnPropertyDescriptor(proto, 'value').set;
                        if (setter) { setter.call(el, nextVal); } else { el.value = nextVal; }
                        el.dispatchEvent(new Event('input', { bubbles: true }));
                        el.dispatchEvent(new Event('change', { bubbles: true }));
                    } else if (el.isContentEditable) {
                        if ($clearFirst) { el.innerText = val; } else { el.innerText = (el.innerText || '') + val; }
                        el.dispatchEvent(new Event('input', { bubbles: true }));
                    } else {
                        return 'NOT_EDITABLE';
                    }
                    if ($submit) {
                        el.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
                        el.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
                        if (el.form) {
                            if (typeof el.form.requestSubmit === 'function') el.form.requestSubmit();
                            else el.form.submit();
                        }
                    }
                    return 'OK';
                } catch (e) {
                    return 'ERR:' + e.message;
                }
            })();
        """.trimIndent()

        val result = withTimeoutOrNull(WEB_INPUT_TIMEOUT_MS) {
            suspendCancellableCoroutine<String?> { cont ->
                runCatching {
                    webView.evaluateJavascript(js) { value ->
                        if (cont.isActive) cont.resume(value)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        return result?.contains("OK") == true
    }

    private fun dispatchEnterKey(view: View) {
        val now = SystemClock.uptimeMillis()
        view.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 0))
        view.dispatchKeyEvent(KeyEvent(now, now + 20, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0))
    }
}
