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

package com.wanbaohe.iching.data

import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.iching.domain.HexagramGenerator
import com.wanbaohe.iching.model.DivinationResult
import com.wanbaohe.iching.model.HexagramLine
import com.wanbaohe.iching.model.InterpretationStyle
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class IChingHistoryRecord(
    val id: String = UUID.randomUUID().toString(),
    val question: String,
    /** Six line values in bottom-to-top order. */
    val lineValues: List<Int>,
    val primaryNumber: Int,
    val changedNumber: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val aiContent: String = "",
    /** Optional per-line three-coin outcomes (`true` = face, `false` = back) for authentic replay. */
    val coinFaces: List<List<Boolean>>? = null,
    /** AI interpretation style key used when generating [aiContent]. */
    val interpretationStyle: String = InterpretationStyle.CLASSICAL.key,
) {
    val isValid: Boolean
        get() = id.isNotBlank() && lineValues.size == 6 && lineValues.all { it in 6..9 }

    fun toResult(generator: HexagramGenerator): DivinationResult {
        val lines = lineValues.mapIndexed { index, value ->
            val faces = coinFaces?.getOrNull(index)
                ?.takeIf { it.size == 3 && it.sumOf { face -> if (face) 3 else 2 } == value }
            if (faces != null) HexagramLine(value = value, coins = faces) else HexagramLine(value)
        }
        return generator.create(question, lines)
    }

    companion object {
        /** 卦名不落库,展示时由 IChingTextLibrary 按 number 按当前 locale 解析 */
        fun from(result: DivinationResult): IChingHistoryRecord = IChingHistoryRecord(
            question = result.question,
            lineValues = result.lines.map(HexagramLine::value),
            primaryNumber = result.primary.number,
            changedNumber = result.changed?.number,
            coinFaces = result.lines.map(HexagramLine::coins),
        )
    }
}

internal object IChingHistoryCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(records: List<IChingHistoryRecord>): String = json.encodeToString(records)

    fun decode(raw: String): List<IChingHistoryRecord> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<IChingHistoryRecord>>(raw)
                .filter(IChingHistoryRecord::isValid)
        }.getOrDefault(emptyList())
    }
}

internal object IChingHistoryOperations {
    fun append(
        current: List<IChingHistoryRecord>,
        record: IChingHistoryRecord,
        maxSize: Int,
    ): List<IChingHistoryRecord> = buildList {
        add(record)
        addAll(current.filterNot { it.id == record.id })
    }.take(maxSize.coerceAtLeast(0))

    /** 按创建时间倒序恢复被撤销删除的记录，避免旧记录顶回列表首位 */
    fun restore(
        current: List<IChingHistoryRecord>,
        record: IChingHistoryRecord,
        maxSize: Int,
    ): List<IChingHistoryRecord> = buildList {
        addAll(current.filterNot { it.id == record.id })
        add(record)
    }.sortedByDescending(IChingHistoryRecord::createdAt)
        .take(maxSize.coerceAtLeast(0))

    fun updateAIContent(
        current: List<IChingHistoryRecord>,
        id: String,
        content: String,
        styleKey: String? = null,
    ): List<IChingHistoryRecord> = current.map { record ->
        if (record.id == id) {
            record.copy(
                aiContent = content,
                interpretationStyle = styleKey ?: record.interpretationStyle,
            )
        } else record
    }

    fun remove(current: List<IChingHistoryRecord>, id: String): List<IChingHistoryRecord> =
        current.filterNot { it.id == id }
}

/**
 * 易经起卦历史持久化存储：落盘至 [StorageDirectory.ICHING_HISTORY]（自动纳入用户备份），
 * 首次读取若尚无文件则尝试一次性从历史 MMKV 平滑迁移。所有磁盘操作应由调用方在 IO 调度器执行。
 */
@Singleton
class IChingHistoryStorage @Inject constructor(
    private val storageRegistry: AppStorageRegistry,
) {
    private val lock = Any()

    @Volatile
    private var legacyMigrated = false

    fun loadHistory(): List<IChingHistoryRecord> = synchronized(lock) {
        loadInternal()
    }

    fun append(record: IChingHistoryRecord): List<IChingHistoryRecord> = synchronized(lock) {
        val updated = IChingHistoryOperations.append(loadInternal(), record, MAX_HISTORY)
        saveInternal(updated)
        updated
    }

    fun restore(record: IChingHistoryRecord): List<IChingHistoryRecord> = synchronized(lock) {
        val updated = IChingHistoryOperations.restore(loadInternal(), record, MAX_HISTORY)
        saveInternal(updated)
        updated
    }

    fun updateAIContent(
        id: String,
        content: String,
        styleKey: String? = null,
    ): List<IChingHistoryRecord> = synchronized(lock) {
        val current = loadInternal()
        val updated = IChingHistoryOperations.updateAIContent(current, id, content, styleKey)
        if (updated != current) saveInternal(updated)
        updated
    }

    fun remove(id: String): List<IChingHistoryRecord> = synchronized(lock) {
        val updated = IChingHistoryOperations.remove(loadInternal(), id)
        saveInternal(updated)
        updated
    }

    fun clear() = synchronized(lock) {
        val file = historyFile()
        if (file.exists()) file.delete()
    }

    private fun historyFile(): File {
        val dir = storageRegistry.dir(StorageDirectory.ICHING_HISTORY)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, FILE_NAME)
    }

    private fun loadInternal(): List<IChingHistoryRecord> {
        val file = historyFile()
        if (!file.exists() && !legacyMigrated) {
            legacyMigrated = true
            val legacyRaw = readLegacyMmkvHistory()
            if (!legacyRaw.isNullOrBlank()) {
                val migrated = IChingHistoryCodec.decode(legacyRaw)
                if (migrated.isNotEmpty()) {
                    saveInternal(migrated)
                    return migrated
                }
            }
        }
        if (!file.exists()) return emptyList()
        return runCatching { IChingHistoryCodec.decode(file.readText(Charsets.UTF_8)) }
            .getOrDefault(emptyList())
    }

    private fun saveInternal(records: List<IChingHistoryRecord>) {
        val file = historyFile()
        if (records.isEmpty()) {
            if (file.exists()) file.delete()
            return
        }
        val tmp = File(file.parentFile, "$FILE_NAME.tmp")
        tmp.writeText(IChingHistoryCodec.encode(records), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(IChingHistoryCodec.encode(records), Charsets.UTF_8)
            tmp.delete()
        }
    }

    /** 通过反射尝试读取历史 MMKV 数据，避免模块强绑 arm64 专属原生库依赖。 */
    private fun readLegacyMmkvHistory(): String? = runCatching {
        val mmkvClass = Class.forName("com.tencent.mmkv.MMKV")
        val mmkvWithId = mmkvClass.getMethod("mmkvWithID", String::class.java)
        val instance = mmkvWithId.invoke(null, LEGACY_MMKV_ID) ?: return@runCatching null
        val decodeString = mmkvClass.getMethod("decodeString", String::class.java)
        decodeString.invoke(instance, LEGACY_KEY_HISTORY) as? String
    }.getOrNull()

    companion object {
        private const val FILE_NAME = "history_v1.json"
        private const val LEGACY_MMKV_ID = "iching_divination"
        private const val LEGACY_KEY_HISTORY = "history_v1"
        const val MAX_HISTORY = 100
    }
}
