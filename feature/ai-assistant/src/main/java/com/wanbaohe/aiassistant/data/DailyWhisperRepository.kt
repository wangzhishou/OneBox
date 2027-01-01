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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI 每日物语本地历史仓库（MMKV + Kotlinx Serialization）。
 * 沿用原有 MMKV ID 保证历史数据平滑无损迁移；初始化、读取与持久化统一在单线程 IO 调度器上串行执行，
 * 既避免阻塞主线程启动，又避免未加载完就读写导致空列表覆盖历史或重复生成。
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

    private val initialLoadDone = CompletableDeferred<Unit>()
    private val _history = MutableStateFlow<List<DailyWhisper>>(emptyList())
    val history: StateFlow<List<DailyWhisper>> = _history.asStateFlow()

    init {
        ioScope.launch {
            try {
                _history.value = loadAllInternal()
            } finally {
                initialLoadDone.complete(Unit)
            }
        }
    }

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

    /**
     * 原子检查并标记“今天已展示过悬浮气泡提示”：
     * 仅在当天首次调用时返回 true 并写入当天日期，避免检查与写入分离导致的并发重复弹出。
     */
    suspend fun tryMarkTipShownToday(): Boolean = withContext(persistDispatcher) {
        val today = todayDateKey()
        val last = runCatching { mmkv.decodeString(KEY_LAST_TIP_DATE) }.getOrNull()
        if (last == today) {
            false
        } else {
            runCatching { mmkv.encode(KEY_LAST_TIP_DATE, today) }
            true
        }
    }

    suspend fun latestToday(calendarKey: String): DailyWhisper? = withContext(persistDispatcher) {
        initialLoadDone.await()
        val today = todayDateKey()
        _history.value.firstOrNull { it.dateKey == today && it.calendarKey == calendarKey }
    }

    suspend fun recentContents(calendarKey: String, limit: Int = 8): List<String> = withContext(persistDispatcher) {
        initialLoadDone.await()
        _history.value.filter { it.calendarKey == calendarKey }.take(limit).map { it.content }
    }

    fun save(whisper: DailyWhisper) {
        mutateHistory { current ->
            buildList {
                add(whisper)
                addAll(current.filterNot { it.id == whisper.id })
            }.take(MAX_HISTORY_COUNT)
        }
    }

    fun toggleFavorite(id: String) {
        mutateHistory { current ->
            current.map { item ->
                if (item.id == id) item.copy(isFavorite = !item.isFavorite) else item
            }
        }
    }

    fun delete(id: String) {
        mutateHistory { current ->
            current.filterNot { it.id == id }
        }
    }

    fun clearHistory(keepFavorites: Boolean = true) {
        mutateHistory { current ->
            if (keepFavorites) {
                current.filter { it.isFavorite }
            } else {
                emptyList()
            }
        }
    }

    private fun mutateHistory(transform: (List<DailyWhisper>) -> List<DailyWhisper>) {
        ioScope.launch {
            initialLoadDone.await()
            val updated = transform(_history.value)
            _history.value = updated
            runCatching {
                mmkv.encode(KEY_HISTORY_LIST, json.encodeToString(updated))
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
