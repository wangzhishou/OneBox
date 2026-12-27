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

package com.wanbaohe.webview.browser.engine

import com.shifenmiao.webview.browser.BookmarkFolder
import com.shifenmiao.webview.browser.BookmarkItem

/**
 * 标准 Netscape Bookmark HTML 格式导入/导出编解码器（兼容 Chrome / Safari / Firefox / Edge）。
 * 零外部 HTML 解析库依赖，保持极低包体积。
 */
object BookmarkHtmlCodec {

    data class ImportedBookmark(
        val title: String,
        val url: String,
        val folderName: String = "",
    )

    fun exportToHtml(
        bookmarks: List<BookmarkItem>,
        folders: List<BookmarkFolder>,
        uncategorizedLabel: String,
    ): String {
        val folderNameById = folders.associate { it.id to it.name }
        val grouped = bookmarks.groupBy { item ->
            folderNameById[item.folderId]?.takeIf { it.isNotBlank() } ?: uncategorizedLabel
        }
        return buildString {
            appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
            appendLine("<!-- Exported by OneBox Browser -->")
            appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
            appendLine("<TITLE>Bookmarks</TITLE>")
            appendLine("<H1>Bookmarks</H1>")
            appendLine("<DL><p>")
            grouped.forEach { (folder, items) ->
                appendLine("    <DT><H3>${escapeHtml(folder)}</H3>")
                appendLine("    <DL><p>")
                items.forEach { item ->
                    val addDate = (item.timestamp / 1000L).coerceAtLeast(0L)
                    val title = escapeHtml(item.title.ifBlank { item.url })
                    val href = escapeHtml(item.url)
                    appendLine("        <DT><A HREF=\"$href\" ADD_DATE=\"$addDate\">$title</A>")
                }
                appendLine("    </DL><p>")
            }
            appendLine("</DL><p>")
        }
    }

    private val folderRegex = Regex("""<H3[^>]*>(.*?)</H3>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val linkRegex = Regex("""<A\s+[^>]*HREF\s*=\s*["']([^"']+)["'][^>]*>(.*?)</A>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val closeDlRegex = Regex("""</DL>""", RegexOption.IGNORE_CASE)

    fun importFromHtml(html: String): List<ImportedBookmark> {
        if (html.isBlank()) return emptyList()
        val result = mutableListOf<ImportedBookmark>()
        val seenUrls = HashSet<String>()
        var currentFolder = ""

        html.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach

            val folderMatch = folderRegex.find(line)
            if (folderMatch != null) {
                currentFolder = unescapeHtml(folderMatch.groupValues[1].trim())
                return@forEach
            }
            if (closeDlRegex.containsMatchIn(line)) {
                currentFolder = ""
            }
            linkRegex.findAll(line).forEach { match ->
                val url = unescapeHtml(match.groupValues[1].trim())
                val title = unescapeHtml(match.groupValues[2].trim())
                val lower = url.lowercase()
                if ((lower.startsWith("http://") || lower.startsWith("https://")) && seenUrls.add(url)) {
                    result.add(
                        ImportedBookmark(
                            title = title.ifBlank { url },
                            url = url,
                            folderName = currentFolder,
                        )
                    )
                }
            }
        }
        return result
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun unescapeHtml(text: String): String = text
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
}
