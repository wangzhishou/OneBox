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

package com.wanbaohe.aiassistant.data

import com.tencent.mmkv.MMKV
import com.wanbaohe.aiassistant.model.DailyWhisper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI 每日物语本地历史仓库（MMKV + Kotlinx Serialization）。
 * 沿用原有 MMKV ID 保证历史数据平滑无损迁移；序列化与持久化统一在 IO 线程异步执行，避免阻塞主线程。
 */
@Singleton
class DailyWhisperRepository @Inject constructor() {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val persistDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val ioScope = CoroutineScope(SupervisorJob() + persistDispatcher)

    private val mmkv: MMKV by lazy {
        MMKV.mmkvWithID(MMKV_ID)
    }

    private val _history = MutableStateFlow(loadAllInternal())
    val history: StateFlow<List<DailyWhisper>> = _history.asStateFlow()

    /** 避免高频创建 SimpleDateFormat，直接用 Calendar 格式化 yyyy-MM-dd */
    fun todayDateKey(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun hasShownTipToday(): Boolean {
        val today = todayDateKey()
        return runCatching { mmkv.decodeString(KEY_LAST_TIP_DATE) }.getOrNull() == today
    }

    fun markTipShownToday() {
        val today = todayDateKey()
        ioScope.launch {
            runCatching { mmkv.encode(KEY_LAST_TIP_DATE, today) }
        }
    }

    fun latestToday(): DailyWhisper? {
        val today = todayDateKey()
        return _history.value.firstOrNull { it.dateKey == today }
    }

    fun recentContents(limit: Int = 8): List<String> {
        return _history.value.take(limit).map { it.content }
    }

    fun save(whisper: DailyWhisper) {
        val updated = buildList {
            add(whisper)
            addAll(_history.value.filterNot { it.id == whisper.id })
        }.take(MAX_HISTORY_COUNT)
        persist(updated)
    }

    fun toggleFavorite(id: String) {
        val updated = _history.value.map { item ->
            if (item.id == id) item.copy(isFavorite = !item.isFavorite) else item
        }
        persist(updated)
    }

    fun delete(id: String) {
        val updated = _history.value.filterNot { it.id == id }
        persist(updated)
    }

    fun clearHistory(keepFavorites: Boolean = true) {
        val updated = if (keepFavorites) {
            _history.value.filter { it.isFavorite }
        } else {
            emptyList()
        }
        persist(updated)
    }

    private fun persist(list: List<DailyWhisper>) {
        _history.value = list
        ioScope.launch {
            runCatching {
                mmkv.encode(KEY_HISTORY_LIST, json.encodeToString(list))
            }
        }
    }

    private fun loadAllInternal(): List<DailyWhisper> {
        return runCatching {
            val raw = mmkv.decodeString(KEY_HISTORY_LIST).orEmpty()
            if (raw.isBlank()) {
                emptyList()
            } else {
                json.decodeFromString<List<DailyWhisper>>(raw)
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val MMKV_ID = "onebox_daily_whisper"
        private const val KEY_HISTORY_LIST = "whisper_history_v1"
        private const val KEY_LAST_TIP_DATE = "last_tip_shown_date_v1"
        private const val MAX_HISTORY_COUNT = 300
    }
}
