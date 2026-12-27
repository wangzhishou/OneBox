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
    private var cachedSiteOverrides: Map<String, SiteOverride>? = null
    private var cachedSpeedDialsLoaded = false
    private var cachedSpeedDials: List<CustomSpeedDialItem>? = null
    private var cachedDownloads: List<BrowserDownloadItem>? = null

    private var tabsDirty = false
    private var historyDirty = false
    private var settingsDirty = false
    private var overridesDirty = false
    private var speedDialsDirty = false
    private var downloadsDirty = false
    private var tabsVersion = 0L
    private var historyVersion = 0L
    private var settingsVersion = 0L
    private var overridesVersion = 0L
    private var speedDialsVersion = 0L
    private var downloadsVersion = 0L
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

    override fun loadSiteOverrides(): Map<String, SiteOverride> = synchronized(lock) {
        cachedSiteOverrides ?: run {
            val list = decodeListLocked<SiteOverride>(KEY_SITE_OVERRIDES)
            list.associateBy { it.host.lowercase() }.also { cachedSiteOverrides = it }
        }
    }

    override fun saveSiteOverrides(overrides: Map<String, SiteOverride>) {
        synchronized(lock) {
            cachedSiteOverrides = overrides
            overridesDirty = true
            overridesVersion++
        }
        scheduleFlush()
    }

    override fun clearSiteOverrides() {
        synchronized(lock) {
            cachedSiteOverrides = emptyMap()
            overridesDirty = false
            overridesVersion++
            mmkv.removeValueForKey(KEY_SITE_OVERRIDES)
        }
    }

    override fun loadCustomSpeedDials(): List<CustomSpeedDialItem>? = synchronized(lock) {
        if (!cachedSpeedDialsLoaded) {
            cachedSpeedDialsLoaded = true
            val raw = mmkv.decodeString(KEY_SPEED_DIALS)
            cachedSpeedDials = raw?.let {
                runCatching { json.decodeFromString<List<CustomSpeedDialItem>>(it) }.getOrNull()
            }
        }
        cachedSpeedDials
    }

    override fun saveCustomSpeedDials(items: List<CustomSpeedDialItem>?) {
        synchronized(lock) {
            cachedSpeedDialsLoaded = true
            cachedSpeedDials = items
            speedDialsDirty = true
            speedDialsVersion++
        }
        scheduleFlush()
    }

    override fun loadDownloads(): List<BrowserDownloadItem> = synchronized(lock) {
        cachedDownloads ?: decodeListLocked<BrowserDownloadItem>(KEY_DOWNLOADS).also {
            cachedDownloads = it
        }
    }

    override fun saveDownloads(items: List<BrowserDownloadItem>) {
        synchronized(lock) {
            cachedDownloads = items.take(BrowserRepository.DEFAULT_MAX_DOWNLOADS)
            downloadsDirty = true
            downloadsVersion++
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
            cachedSiteOverrides = emptyMap()
            tabsDirty = false
            historyDirty = false
            settingsDirty = false
            overridesDirty = false
            tabsVersion++
            historyVersion++
            settingsVersion++
            overridesVersion++
            mmkv.removeValuesForKeys(
                arrayOf(KEY_TABS, KEY_BOOKMARKS, KEY_BOOKMARK_FOLDERS, KEY_HISTORY, KEY_SETTINGS, KEY_SITE_OVERRIDES)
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
        var overridesToEncode: List<SiteOverride>? = null
        var hasSpeedDialChange = false
        var speedDialsToEncode: List<CustomSpeedDialItem>? = null
        var downloadsToEncode: List<BrowserDownloadItem>? = null

        var capturedTabsVersion = 0L
        var capturedHistoryVersion = 0L
        var capturedSettingsVersion = 0L
        var capturedOverridesVersion = 0L
        var capturedSpeedDialsVersion = 0L
        var capturedDownloadsVersion = 0L

        synchronized(lock) {
            flushScheduled = false
            tabsToEncode = if (tabsDirty) cachedTabs else null
            historyToEncode = if (historyDirty) cachedHistory else null
            settingsToEncode = if (settingsDirty) cachedSettings else null
            overridesToEncode = if (overridesDirty) cachedSiteOverrides?.values?.toList() else null
            hasSpeedDialChange = speedDialsDirty
            speedDialsToEncode = if (speedDialsDirty) cachedSpeedDials else null
            downloadsToEncode = if (downloadsDirty) cachedDownloads else null

            capturedTabsVersion = tabsVersion
            capturedHistoryVersion = historyVersion
            capturedSettingsVersion = settingsVersion
            capturedOverridesVersion = overridesVersion
            capturedSpeedDialsVersion = speedDialsVersion
            capturedDownloadsVersion = downloadsVersion

            tabsDirty = false
            historyDirty = false
            settingsDirty = false
            overridesDirty = false
            speedDialsDirty = false
            downloadsDirty = false
        }

        // JSON 编码放锁外后台执行，写 MMKV 前按 key 复核版本号防止回写旧数据
        val tabsJson = tabsToEncode?.let { runCatching { json.encodeToString(it) }.getOrNull() }
        val historyJson = historyToEncode?.let { runCatching { json.encodeToString(it) }.getOrNull() }
        val settingsJson = settingsToEncode?.let { runCatching { json.encodeToString(it) }.getOrNull() }
        val overridesJson = overridesToEncode?.let { runCatching { json.encodeToString(it) }.getOrNull() }
        val speedDialsJson = if (hasSpeedDialChange) {
            speedDialsToEncode?.let { runCatching { json.encodeToString(it) }.getOrNull() }
        } else null
        val downloadsJson = downloadsToEncode?.let { runCatching { json.encodeToString(it) }.getOrNull() }

        synchronized(lock) {
            if (tabsJson != null && capturedTabsVersion == tabsVersion) mmkv.encode(KEY_TABS, tabsJson)
            if (historyJson != null && capturedHistoryVersion == historyVersion) mmkv.encode(KEY_HISTORY, historyJson)
            if (settingsJson != null && capturedSettingsVersion == settingsVersion) mmkv.encode(KEY_SETTINGS, settingsJson)
            if (overridesJson != null && capturedOverridesVersion == overridesVersion) mmkv.encode(KEY_SITE_OVERRIDES, overridesJson)
            if (hasSpeedDialChange && capturedSpeedDialsVersion == speedDialsVersion) {
                if (speedDialsJson == null) mmkv.removeValueForKey(KEY_SPEED_DIALS)
                else mmkv.encode(KEY_SPEED_DIALS, speedDialsJson)
            }
            if (downloadsJson != null && capturedDownloadsVersion == downloadsVersion) mmkv.encode(KEY_DOWNLOADS, downloadsJson)
        }
    }

    companion object {
        private const val MMKV_ID = "web_browser"
        private const val KEY_TABS = "browser_tabs"
        private const val KEY_BOOKMARKS = "browser_bookmarks"
        private const val KEY_BOOKMARK_FOLDERS = "browser_bookmark_folders"
        private const val KEY_HISTORY = "browser_history"
        private const val KEY_SETTINGS = "browser_settings"
        private const val KEY_SITE_OVERRIDES = "browser_site_overrides"
        private const val KEY_SPEED_DIALS = "browser_speed_dials"
        private const val KEY_DOWNLOADS = "browser_downloads"
        private const val KEY_BOOKMARKS_MIGRATED = "bookmarks_migrated_to_room"
    }
}
