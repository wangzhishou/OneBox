/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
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

package com.shifenmiao.webview.browser

import com.tencent.mmkv.MMKV
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MmkvBrowserRepository @Inject constructor() : BrowserRepository {

    private val mmkv: MMKV = MMKV.mmkvWithID(MMKV_ID)
    private val json = Json { ignoreUnknownKeys = true }

    private val lock = Any()
    private val writeExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "MmkvBrowserRepo-Flush").apply { isDaemon = true }
    }

    // 热数据内存快照：不可变 List/对象整体替换，读 O(1)，写只换快照并标记 dirty，后台合并编码落盘
    private var cachedTabs: List<BrowserTab>? = null
    private var cachedHistory: List<HistoryItem>? = null
    private var cachedSettings: BrowserSettings? = null

    private var tabsDirty = false
    private var historyDirty = false
    private var settingsDirty = false
    private var tabsVersion = 0L
    private var historyVersion = 0L
    private var settingsVersion = 0L
    private var flushScheduled = false

    override fun loadTabs(): List<BrowserTab> = synchronized(lock) {
        cachedTabs ?: decodeListLocked<BrowserTab>(KEY_TABS).also { cachedTabs = it }
    }

    override fun saveTabs(tabs: List<BrowserTab>) {
        synchronized(lock) {
            cachedTabs = tabs
            tabsDirty = true
            tabsVersion++
        }
        scheduleFlush()
    }

    override fun loadBookmarks(): List<BookmarkItem> {
        val data = mmkv.decodeString(KEY_BOOKMARKS) ?: return emptyList()
        return runCatching { json.decodeFromString<List<BookmarkItem>>(data) }.getOrNull() ?: emptyList()
    }

    override fun saveBookmarks(bookmarks: List<BookmarkItem>) {
        mmkv.encode(KEY_BOOKMARKS, json.encodeToString(bookmarks))
    }

    override fun loadBookmarkFolders(): List<BookmarkFolder> {
        val data = mmkv.decodeString(KEY_BOOKMARK_FOLDERS) ?: return emptyList()
        return runCatching { json.decodeFromString<List<BookmarkFolder>>(data) }.getOrNull() ?: emptyList()
    }

    override fun saveBookmarkFolders(folders: List<BookmarkFolder>) {
        mmkv.encode(KEY_BOOKMARK_FOLDERS, json.encodeToString(folders))
    }

    override fun loadHistory(): List<HistoryItem> = synchronized(lock) {
        cachedHistory ?: deduplicateHistory(decodeListLocked<HistoryItem>(KEY_HISTORY)).also {
            cachedHistory = it
        }
    }

    override fun addHistory(item: HistoryItem, maxSize: Int) {
        synchronized(lock) {
            val current = cachedHistory ?: decodeListLocked<HistoryItem>(KEY_HISTORY)
            val targetKey = item.url.canonicalHistoryKey()
            val next = ArrayList<HistoryItem>(current.size + 1).apply {
                add(item)
                val seen = HashSet<String>(current.size + 1).apply { add(targetKey) }
                current.forEach { existing ->
                    val key = existing.url.canonicalHistoryKey()
                    if (seen.add(key)) add(existing)
                }
                if (size > maxSize) subList(maxSize, size).clear()
            }
            cachedHistory = next
            historyDirty = true
            historyVersion++
        }
        scheduleFlush()
    }

    private fun deduplicateHistory(items: List<HistoryItem>): List<HistoryItem> {
        if (items.size <= 1) return items
        val seen = HashSet<String>(items.size)
        return items.filter { seen.add(it.url.canonicalHistoryKey()) }
    }

    override fun saveHistory(history: List<HistoryItem>) {
        synchronized(lock) {
            cachedHistory = history
            historyDirty = true
            historyVersion++
        }
        scheduleFlush()
    }

    override fun clearHistory() {
        synchronized(lock) {
            cachedHistory = emptyList()
            historyDirty = false
            historyVersion++
            mmkv.removeValueForKey(KEY_HISTORY)
        }
    }

    override fun loadSettings(): BrowserSettings = synchronized(lock) {
        cachedSettings ?: run {
            val decoded = mmkv.decodeString(KEY_SETTINGS)
                ?.let { raw -> runCatching { json.decodeFromString(BrowserSettings.serializer(), raw) }.getOrNull() }
                ?: BrowserSettings()
            cachedSettings = decoded
            decoded
        }
    }

    override fun saveSettings(settings: BrowserSettings) {
        synchronized(lock) {
            cachedSettings = settings
            settingsDirty = true
            settingsVersion++
        }
        scheduleFlush()
    }

    override fun isBookmarkMigrationDone(): Boolean =
        mmkv.decodeBool(KEY_BOOKMARKS_MIGRATED, false)

    override fun markBookmarkMigrationDone() {
        mmkv.encode(KEY_BOOKMARKS_MIGRATED, true)
    }

    override fun clearAll() {
        synchronized(lock) {
            cachedTabs = emptyList()
            cachedHistory = emptyList()
            cachedSettings = BrowserSettings()
            tabsDirty = false
            historyDirty = false
            settingsDirty = false
            tabsVersion++
            historyVersion++
            settingsVersion++
            mmkv.removeValuesForKeys(
                arrayOf(KEY_TABS, KEY_BOOKMARKS, KEY_BOOKMARK_FOLDERS, KEY_HISTORY, KEY_SETTINGS)
            )
        }
    }

    private inline fun <reified T> decodeListLocked(key: String): List<T> {
        val raw = mmkv.decodeString(key) ?: return emptyList()
        return runCatching { json.decodeFromString<List<T>>(raw) }.getOrNull() ?: emptyList()
    }

    private fun scheduleFlush() {
        val shouldPost = synchronized(lock) {
            if (flushScheduled) false else {
                flushScheduled = true
                true
            }
        }
        if (shouldPost) writeExecutor.execute(::flushDirty)
    }

    private fun flushDirty() {
        var tabsToEncode: List<BrowserTab>? = null
        var historyToEncode: List<HistoryItem>? = null
        var settingsToEncode: BrowserSettings? = null
        var capturedTabsVersion = 0L
        var capturedHistoryVersion = 0L
        var capturedSettingsVersion = 0L
        synchronized(lock) {
            flushScheduled = false
            tabsToEncode = if (tabsDirty) cachedTabs else null
            historyToEncode = if (historyDirty) cachedHistory else null
            settingsToEncode = if (settingsDirty) cachedSettings else null
            capturedTabsVersion = tabsVersion
            capturedHistoryVersion = historyVersion
            capturedSettingsVersion = settingsVersion
            tabsDirty = false
            historyDirty = false
            settingsDirty = false
        }

        // JSON 编码放锁外后台执行，写 MMKV 前按 key 复核版本号防止回写旧数据
        val tabsJson = tabsToEncode?.let { runCatching { json.encodeToString(it) }.getOrNull() }
        val historyJson = historyToEncode?.let { runCatching { json.encodeToString(it) }.getOrNull() }
        val settingsJson = settingsToEncode?.let { runCatching { json.encodeToString(it) }.getOrNull() }

        synchronized(lock) {
            if (tabsJson != null && capturedTabsVersion == tabsVersion) mmkv.encode(KEY_TABS, tabsJson)
            if (historyJson != null && capturedHistoryVersion == historyVersion) mmkv.encode(KEY_HISTORY, historyJson)
            if (settingsJson != null && capturedSettingsVersion == settingsVersion) mmkv.encode(KEY_SETTINGS, settingsJson)
        }
    }

    companion object {
        private const val MMKV_ID = "web_browser"
        private const val KEY_TABS = "browser_tabs"
        private const val KEY_BOOKMARKS = "browser_bookmarks"
        private const val KEY_BOOKMARK_FOLDERS = "browser_bookmark_folders"
        private const val KEY_HISTORY = "browser_history"
        private const val KEY_SETTINGS = "browser_settings"
        private const val KEY_BOOKMARKS_MIGRATED = "bookmarks_migrated_to_room"
    }
}
