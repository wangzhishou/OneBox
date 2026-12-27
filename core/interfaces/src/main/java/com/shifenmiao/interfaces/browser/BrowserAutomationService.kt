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

package com.shifenmiao.interfaces.browser

import kotlinx.coroutines.flow.StateFlow

/**
 * AI Agent 操控内置浏览器的桥接接口。
 *
 * 设计原则：
 * - AI 工具层只依赖此接口，不直接依赖 BrowserComponent 或 WebView
 * - BrowserComponent 在生命周期内主动注册到此 Service，Service 转发操作指令
 * - 如果浏览器未激活，工具返回明确错误信息
 */
interface BrowserAutomationService {

    /** 浏览器是否当前可用（已 attach WebView） */
    val isAvailable: StateFlow<Boolean>

    /** 注册浏览器组件（由 BrowserComponent 在 attachWebView 时调用） */
    fun attach(controller: BrowserController)

    /** 注销浏览器组件（由 BrowserComponent 在 onDestroy 时调用） */
    fun detach()

    // ===== 导航操作 =====

    suspend fun navigateToUrl(url: String): BrowserActionResult
    suspend fun goBack(): BrowserActionResult
    suspend fun goForward(): BrowserActionResult
    suspend fun reload(): BrowserActionResult

    // ===== 读取页面内容 =====

    suspend fun getPageInfo(): BrowserPageInfo?
    suspend fun extractPageText(maxLength: Int = 8192): String?
    suspend fun extractDom(selector: String = "body"): String?

    // ===== JavaScript 执行 =====

    suspend fun executeJavaScript(script: String): String?

    // ===== 标签页管理 =====

    suspend fun getTabsInfo(): List<BrowserTabInfo>
    suspend fun switchTab(tabId: String): BrowserActionResult
    suspend fun createTab(url: String = ""): BrowserActionResult
    suspend fun closeTab(tabId: String): BrowserActionResult

    // ===== 截图与导出 =====

    /** 截取当前页面并返回 Base64 PNG 字符串 */
    suspend fun captureScreenshot(): String?

    /** 将当前打开的网页无头导出为本地 PNG 长图或矢量 PDF 文件。 */
    suspend fun exportCurrentPage(
        format: BrowserExportFormat,
        fullPage: Boolean = true,
        fileName: String? = null,
    ): BrowserExportResult

    // ===== 快照 =====

    /** 获取当前页面状态快照（信息 + 标签页 + 文本预览） */
    suspend fun getSnapshot(): BrowserSnapshot?
}

/**
 * 浏览器控制器，由 BrowserComponent 实现并注册到 Service。
 * 封装所有实际 WebView 操作，Service 只做转发。
 */
interface BrowserController {
    fun loadUrl(url: String)
    fun goBack()
    fun goForward()
    fun reload()
    fun stopLoading()
    fun addTab(url: String = "", title: String = ""): String
    fun closeTab(tabId: String)
    fun switchTab(tabId: String)

    fun getCurrentUrl(): String
    fun getCurrentTitle(): String
    fun canGoBack(): Boolean
    fun canGoForward(): Boolean
    fun isLoading(): Boolean
    fun getTabs(): List<BrowserTabInfo>

    /** 在 WebView 上执行 JS 并通过 callback 返回结果（必须在主线程调用） */
    fun evaluateJavascript(script: String, callback: (String?) -> Unit)

    /** 截取 WebView 位图并返回 Base64 PNG（可能在后台线程） */
    suspend fun captureScreenshotBase64(): String?

    /** 将当前网页导出为本地 PNG 或 PDF 文件（无头落盘，不弹系统打印对话框）。 */
    suspend fun exportCurrentPage(
        format: BrowserExportFormat,
        fullPage: Boolean = true,
        fileName: String? = null,
    ): BrowserExportResult
}

// ===== 数据类 =====

data class BrowserActionResult(
    val success: Boolean,
    val message: String = "",
    val data: Map<String, Any?> = emptyMap()
) {
    companion object {
        fun success(message: String = "", data: Map<String, Any?> = emptyMap()) =
            BrowserActionResult(true, message, data)

        fun failure(message: String) =
            BrowserActionResult(false, message)
    }
}

data class BrowserPageInfo(
    val url: String,
    val title: String,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val isLoading: Boolean
)

data class BrowserTabInfo(
    val id: String,
    val url: String,
    val title: String,
    val isActive: Boolean
)

data class BrowserSnapshot(
    val pageInfo: BrowserPageInfo,
    val tabs: List<BrowserTabInfo>,
    val textPreview: String
)

enum class BrowserExportFormat(val extension: String, val mimeType: String) {
    PNG("png", "image/png"),
    PDF("pdf", "application/pdf"),
}

data class BrowserExportResult(
    val success: Boolean,
    val format: BrowserExportFormat,
    val filePath: String = "",
    val fileUri: String = "",
    val fileName: String = "",
    val sizeBytes: Long = 0L,
    val url: String = "",
    val title: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val errorMessage: String? = null,
) {
    companion object {
        fun failure(format: BrowserExportFormat, message: String) = BrowserExportResult(
            success = false,
            format = format,
            errorMessage = message,
        )
    }
}
