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
 */

package com.wanbaohe.textstudio.component

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.core.R
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.text.codec.ClipboardSniffer
import com.wanbaohe.core.text.codec.SniffedTextKind
import com.wanbaohe.core.text.diff.TextDiffResult
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.navigation.Screen
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 一次性剪贴板注入事件，被目标 Tab 消费后立即清空，避免切 Tab 重放覆盖用户输入。 */
data class ClipboardInjectEvent(
    val version: Int,
    val targetTab: TextStudioTab,
    val targetParseMode: ParseToolMode? = null,
    val text: String,
)

data class TextStudioUiState(
    val activeTab: TextStudioTab = TextStudioTab.FORMAT,
    val initialText: String = "",
    val initialParseMode: ParseToolMode = ParseToolMode.JWT,
    val sniffedKind: SniffedTextKind = SniffedTextKind.NONE,
    val sniffedText: String = "",
    val pendingClipboardInject: ClipboardInjectEvent? = null,
    val diffResult: TextDiffResult? = null,
    val diffFingerprint: Int? = null,
)

class TextStudioComponent @AssistedInject constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted("tab") initialTab: String?,
    @Assisted("text") initialText: String,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigate: (Screen) -> Unit,
    @ApplicationContext private val context: Context,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val initialTabResolved = TextStudioTab.fromKey(initialTab)
    private val initialParseResolved = when (initialTab?.trim()?.lowercase()) {
        "timestamp" -> ParseToolMode.TIMESTAMP
        "url" -> ParseToolMode.URL
        else -> ParseToolMode.JWT
    }

    private var nextInjectVersion = 0

    private val _uiState = MutableStateFlow(
        TextStudioUiState(
            activeTab = initialTabResolved,
            initialText = initialText,
            initialParseMode = initialParseResolved,
        )
    )
    val uiState = _uiState.asStateFlow()

    fun selectTab(tab: TextStudioTab) {
        if (_uiState.value.activeTab == tab) return
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun inspectClipboard() {
        val raw = readClipboardText().orEmpty()
        val kind = ClipboardSniffer.detect(raw)
        _uiState.update {
            if (kind == SniffedTextKind.NONE) {
                it.copy(sniffedKind = SniffedTextKind.NONE, sniffedText = "")
            } else {
                it.copy(sniffedKind = kind, sniffedText = raw)
            }
        }
    }

    fun dismissSniffBanner() {
        _uiState.update { it.copy(sniffedKind = SniffedTextKind.NONE, sniffedText = "") }
    }

    fun applySniffedClipboard() {
        val current = _uiState.value
        val text = current.sniffedText
        if (text.isBlank()) return
        val (targetTab, targetParseMode) = when (current.sniffedKind) {
            SniffedTextKind.JSON -> TextStudioTab.FORMAT to null
            SniffedTextKind.JWT -> TextStudioTab.PARSE to ParseToolMode.JWT
            SniffedTextKind.TIMESTAMP -> TextStudioTab.PARSE to ParseToolMode.TIMESTAMP
            SniffedTextKind.URL -> TextStudioTab.PARSE to ParseToolMode.URL
            SniffedTextKind.NONE -> return
        }
        val version = ++nextInjectVersion
        _uiState.update {
            it.copy(
                activeTab = targetTab,
                sniffedKind = SniffedTextKind.NONE,
                sniffedText = "",
                pendingClipboardInject = ClipboardInjectEvent(
                    version = version,
                    targetTab = targetTab,
                    targetParseMode = targetParseMode,
                    text = text,
                ),
            )
        }
    }

    fun consumeClipboardInject(version: Int) {
        _uiState.update { state ->
            if (state.pendingClipboardInject?.version == version) {
                state.copy(pendingClipboardInject = null)
            } else {
                state
            }
        }
    }

    fun updateDiffResult(result: TextDiffResult, fingerprint: Int) {
        _uiState.update { it.copy(diffResult = result, diffFingerprint = fingerprint) }
    }

    fun clearDiffResult() {
        if (_uiState.value.diffResult == null) return
        _uiState.update { it.copy(diffResult = null, diffFingerprint = null) }
    }

    fun copyText(text: String) {
        if (text.isEmpty()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("OneBox TextStudio", text))
        AppToastHost.showToast(R.string.text_studio_copied)
    }

    fun readClipboardText(): String? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val item = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return null
        return item.coerceToText(context)?.toString()
    }

    fun shareText(text: String, subject: String = "OneBox") {
        if (text.isBlank()) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun readTextFromUri(uri: Uri, onLoaded: (String) -> Unit) {
        componentScope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        readUtf8Bounded(stream, MAX_IMPORT_BYTES)
                    }
                }.getOrNull()
            }
            if (content != null) {
                onLoaded(content)
            } else {
                AppToastHost.showToast(R.string.attachment_read_failed)
            }
        }
    }

    fun exportTextToUri(uri: Uri, text: String) {
        componentScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(text.toByteArray(StandardCharsets.UTF_8))
                    }
                }.isSuccess
            }
            AppToastHost.showToast(if (ok) R.string.save_success else R.string.attachment_process_failed)
        }
    }

    /** 将文本写入缓存临时文件并交给代码编辑器打开，同时清理旧临时文件避免缓存膨胀。 */
    fun openInCodeEditor(text: String, extension: String = "json") {
        if (text.isBlank()) return
        componentScope.launch {
            val uri = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.cacheDir, "text_studio").apply { mkdirs() }
                    cleanupOldTempFiles(dir, maxKeep = MAX_TEMP_FILES - 1)
                    val file = File(dir, "studio_${System.currentTimeMillis()}.$extension")
                    file.writeText(text, StandardCharsets.UTF_8)
                    Uri.fromFile(file)
                }.getOrNull()
            }
            if (uri != null) {
                onNavigate(Screen.CodeEditor(initialUri = uri))
            }
        }
    }

    /** 流式限长读取 UTF-8 文本，避免超大文件 OOM 并在截断时回退到完整 UTF-8 字符边界。 */
    private fun readUtf8Bounded(stream: java.io.InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        var truncated = false
        while (total < maxBytes) {
            val toRead = minOf(buffer.size, maxBytes - total)
            val n = stream.read(buffer, 0, toRead)
            if (n <= 0) break
            out.write(buffer, 0, n)
            total += n
        }
        if (total == maxBytes && stream.read() != -1) {
            truncated = true
        }
        val bytes = out.toByteArray()
        val safeLen = if (truncated) trimIncompleteUtf8Tail(bytes) else bytes.size
        return String(bytes, 0, safeLen, StandardCharsets.UTF_8)
    }

    /** 截断字节数组末尾可能被切断的多字节 UTF-8 序列。 */
    private fun trimIncompleteUtf8Tail(bytes: ByteArray): Int {
        if (bytes.isEmpty()) return 0
        var i = bytes.lastIndex
        var continuationCount = 0
        while (i >= 0 && continuationCount < 3 && (bytes[i].toInt() and 0xC0) == 0x80) {
            continuationCount++
            i--
        }
        if (i < 0) return 0
        val lead = bytes[i].toInt() and 0xFF
        val expectedLen = when {
            lead < 0x80 -> 1
            (lead and 0xE0) == 0xC0 -> 2
            (lead and 0xF0) == 0xE0 -> 3
            (lead and 0xF8) == 0xF0 -> 4
            else -> 1
        }
        val actualLen = bytes.size - i
        return if (actualLen < expectedLen) i else bytes.size
    }

    private fun cleanupOldTempFiles(dir: File, maxKeep: Int) {
        val files = dir.listFiles()?.filter { it.isFile && it.name.startsWith("studio_") } ?: return
        if (files.size <= maxKeep) return
        files.sortedByDescending { it.lastModified() }
            .drop(maxKeep.coerceAtLeast(0))
            .forEach { runCatching { it.delete() } }
    }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            @Assisted("tab") initialTab: String?,
            @Assisted("text") initialText: String,
            onGoBack: () -> Unit,
            onNavigate: (Screen) -> Unit,
        ): TextStudioComponent
    }

    private companion object {
        const val MAX_IMPORT_BYTES = 2 * 1024 * 1024
        const val MAX_TEMP_FILES = 5
    }
}
