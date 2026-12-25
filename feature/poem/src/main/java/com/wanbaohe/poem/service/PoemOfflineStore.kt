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

package com.wanbaohe.poem.service

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.os.StatFs
import com.shifenmiao.network.downloader.BackgroundDownloadRequest
import com.shifenmiao.network.downloader.BackgroundDownloadService
import com.shifenmiao.network.downloader.BackgroundDownloadState
import com.shifenmiao.network.downloader.DOWNLOAD_METADATA_SUFFIX
import com.shifenmiao.storage.RemoteConfigStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.logger.makeLog
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.poem.R
import com.wanbaohe.poem.model.Poem
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.GZIPInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** 古诗词离线语料库状态，供诗词页入口图标与管理弹层展示。 */
sealed interface PoemOfflineState {
    data object NotDownloaded : PoemOfflineState

    data class Downloading(
        val progress: Float?,
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : PoemOfflineState

    data object Extracting : PoemOfflineState

    data class Ready(val sizeBytes: Long) : PoemOfflineState

    data class Failed(val message: String) : PoemOfflineState
}

/**
 * 古诗词本地离线语料库（诗泉简体专用 SQLite）的下载安装、生命周期与只读查询服务。
 *
 * - 文件统一落 [StorageDirectory.POETRY_DATA]（`noBackupFilesDir`），不进云备份，可独立删除。
 * - 下载复用 [BackgroundDownloadService]（断点续传 + 前台保活通知），SHA-256 校验通过后流式解压，
 *   校验 `meta` 版本后原子替换正式库文件；完成后删除压缩包释放空间。
 * - 数据库 `journal_mode=DELETE`，始终以 `OPEN_READONLY` 打开；查询全部在 IO 线程执行。
 * - 全文检索：分词 ≥3 字符走 FTS5 `trigram`；1–2 字或系统不支持 `trigram` 时自动走 `LIKE`。
 */
@Singleton
class PoemOfflineStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageRegistry: AppStorageRegistry,
    private val backgroundDownloadService: BackgroundDownloadService,
    dispatchersHolder: DispatchersHolder,
) {
    private val ioDispatcher = dispatchersHolder.ioDispatcher
    private val ioScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val installMutex = Mutex()
    private val operationSeq = AtomicLong(0L)

    @Volatile
    private var installJob: Job? = null

    private val dbLock = Any()
    private var cachedDb: SQLiteDatabase? = null
    private var metaLoaded: Boolean = false
    private var minId: Long = 1L
    private var maxId: Long = 1L
    private var poemCount: Long = 0L

    @Volatile
    private var ftsUsable: Boolean = true

    @Volatile
    private var cachedDynasties: List<String>? = null

    @Volatile
    private var cachedTypes: List<String>? = null

    private val _state = MutableStateFlow<PoemOfflineState>(PoemOfflineState.NotDownloaded)
    val state: StateFlow<PoemOfflineState> = _state.asStateFlow()

    private val dbFile: File
        get() = storageRegistry.file(StorageDirectory.POETRY_DATA, DB_FILE_NAME, createParent = false)

    private val archiveFile: File
        get() = storageRegistry.file(StorageDirectory.POETRY_DATA, ARCHIVE_FILE_NAME, createParent = false)

    private val tmpDbFile: File
        get() = storageRegistry.file(StorageDirectory.POETRY_DATA, "$DB_FILE_NAME.tmp", createParent = false)

    init {
        ioScope.launch { refreshState() }
        ioScope.launch {
            backgroundDownloadService.downloads.collect { states ->
                val running = states[DOWNLOAD_ID] as? BackgroundDownloadState.Running ?: return@collect
                if (_state.value !is PoemOfflineState.Extracting) {
                    _state.value = PoemOfflineState.Downloading(
                        progress = running.progress,
                        downloadedBytes = running.downloadedBytes,
                        totalBytes = running.totalBytes,
                    )
                }
            }
        }
    }

    /** 刷新本地安装状态（例如从清理空间页外部删除文件后回到诗词页时调用）。 */
    fun refreshState() {
        if (installJob?.isActive == true) return
        ioScope.launch {
            val installed = withContext(ioDispatcher) { isDatabaseUsable() }
            val current = _state.value
            if (current is PoemOfflineState.Downloading || current is PoemOfflineState.Extracting) return@launch
            _state.value = if (installed) {
                PoemOfflineState.Ready(dbFile.length())
            } else {
                PoemOfflineState.NotDownloaded
            }
        }
    }

    /** 本地离线库是否已安装可用（在 IO 线程调用）。 */
    suspend fun isReady(): Boolean = withContext(ioDispatcher) { isDatabaseUsable() }

    fun startDownload() {
        val currentJob = installJob
        if (currentJob?.isActive == true) return
        _state.value = PoemOfflineState.Downloading(progress = null, downloadedBytes = 0L, totalBytes = null)
        val seq = operationSeq.incrementAndGet()
        installJob = ioScope.launch {
            installMutex.withLock {
                runDownloadAndInstall(seq)
            }
        }
    }

    fun cancelDownload() {
        operationSeq.incrementAndGet()
        backgroundDownloadService.cancel(DOWNLOAD_ID)
        installJob?.cancel(CancellationException("Cancelled by user"))
        tmpDbFile.delete()
        _state.value = installedStateOrNotDownloaded()
    }

    suspend fun deleteOfflineLibrary() {
        operationSeq.incrementAndGet()
        backgroundDownloadService.cancelAndJoin(DOWNLOAD_ID)
        installJob?.cancelAndJoin()
        installMutex.withLock {
            withContext(ioDispatcher) {
                val dir = storageRegistry.dir(StorageDirectory.POETRY_DATA, createIfMissing = false)
                backgroundDownloadService.withDirectoryDownloadsPaused(dir) {
                    synchronized(dbLock) {
                        closeDbLocked()
                        listOf(dbFile, archiveFile, tmpDbFile).forEach { it.delete() }
                        deleteArchiveSidecars()
                        File(dbFile.absolutePath + "-wal").delete()
                        File(dbFile.absolutePath + "-shm").delete()
                    }
                }
                _state.value = PoemOfflineState.NotDownloaded
            }
        }
    }

    private suspend fun runDownloadAndInstall(seq: Long) {
        var installedSuccessfully = false
        try {
            val dir = storageRegistry.prepare(StorageDirectory.POETRY_DATA)
            tmpDbFile.delete()
            val request = BackgroundDownloadRequest(
                id = DOWNLOAD_ID,
                url = resolveDownloadUrl(),
                destination = archiveFile,
                title = context.getString(R.string.poem_offline_title),
                overwrite = false,
            )
            val downloadedArchive = backgroundDownloadService.await(request).getOrThrow()

            if (seq != operationSeq.get()) throw CancellationException("Superseded by newer action")
            _state.value = PoemOfflineState.Extracting
            currentCoroutineContext().ensureActive()

            val expectedSha = resolveExpectedSha256()
            if (expectedSha.isNotBlank()) {
                val actualSha = sha256File(downloadedArchive)
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    deleteArchiveAndSidecars()
                    throw OfflineInstallException(R.string.poem_offline_checksum_failed)
                }
            }

            val availableBytes = runCatching { StatFs(dir.absolutePath).availableBytes }.getOrNull()
            val requiredBytes = estimateUncompressedBytes(downloadedArchive) + SPACE_SAFETY_MARGIN_BYTES
            if (availableBytes != null && availableBytes < requiredBytes) {
                throw OfflineInstallException(R.string.poem_offline_space_failed)
            }

            extractGzip(downloadedArchive, tmpDbFile)
            if (!validateDatabaseFile(tmpDbFile)) {
                tmpDbFile.delete()
                deleteArchiveAndSidecars()
                throw OfflineInstallException(R.string.poem_offline_corrupt_failed)
            }

            synchronized(dbLock) {
                closeDbLocked()
                moveReplacing(tmpDbFile, dbFile)
                File(dbFile.absolutePath + "-wal").delete()
                File(dbFile.absolutePath + "-shm").delete()
            }
            if (!isDatabaseUsable()) {
                dbFile.delete()
                throw OfflineInstallException(R.string.poem_offline_corrupt_failed)
            }

            installedSuccessfully = true
            deleteArchiveAndSidecars()
            backgroundDownloadService.clear(DOWNLOAD_ID)
            _state.value = PoemOfflineState.Ready(dbFile.length())
        } catch (cancelled: CancellationException) {
            backgroundDownloadService.cancel(DOWNLOAD_ID)
            if (_state.value !is PoemOfflineState.Ready || !installedSuccessfully) {
                _state.value = installedStateOrNotDownloaded()
            }
            throw cancelled
        } catch (e: OfflineInstallException) {
            e.makeLog(TAG)
            backgroundDownloadService.clear(DOWNLOAD_ID)
            _state.value = PoemOfflineState.Failed(context.getString(e.messageResId))
        } catch (e: Throwable) {
            e.makeLog(TAG)
            backgroundDownloadService.clear(DOWNLOAD_ID)
            _state.value = PoemOfflineState.Failed(
                context.getString(R.string.poem_offline_download_failed)
            )
        } finally {
            if (!installedSuccessfully) {
                tmpDbFile.delete()
            }
        }
    }

    private suspend fun extractGzip(archive: File, targetTmp: File) {
        targetTmp.delete()
        withContext(ioDispatcher) {
            GZIPInputStream(BufferedInputStream(FileInputStream(archive), IO_BUFFER_SIZE), IO_BUFFER_SIZE).use { input ->
                BufferedOutputStream(FileOutputStream(targetTmp), IO_BUFFER_SIZE).use { output ->
                    val buffer = ByteArray(IO_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        total += read
                        if (total > MAX_UNCOMPRESSED_BYTES) {
                            throw IOException("Uncompressed database exceeds size limit")
                        }
                    }
                    output.flush()
                }
            }
        }
    }

    private fun estimateUncompressedBytes(archive: File): Long {
        return runCatching {
            RandomAccessFile(archive, "r").use { raf ->
                if (raf.length() < 4) return@use MIN_EXPECTED_UNCOMPRESSED_BYTES
                raf.seek(raf.length() - 4)
                val b0 = raf.readUnsignedByte().toLong()
                val b1 = raf.readUnsignedByte().toLong()
                val b2 = raf.readUnsignedByte().toLong()
                val b3 = raf.readUnsignedByte().toLong()
                val size = b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
                if (size >= MIN_EXPECTED_UNCOMPRESSED_BYTES) size else MIN_EXPECTED_UNCOMPRESSED_BYTES
            }
        }.getOrDefault(MIN_EXPECTED_UNCOMPRESSED_BYTES)
    }

    private fun validateDatabaseFile(file: File): Boolean {
        if (!file.isFile || file.length() < MIN_EXPECTED_UNCOMPRESSED_BYTES / 2) return false
        return runCatching {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { opened ->
                readSchemaMeta(opened)?.get("schema_version") == SCHEMA_VERSION.toString()
            }
        }.onFailure { it.makeLog(TAG) }.getOrDefault(false)
    }

    private fun isDatabaseUsable(): Boolean {
        val file = dbFile
        if (!file.isFile) {
            synchronized(dbLock) { closeDbLocked() }
            return false
        }
        return withDb { _ -> true } == true
    }

    private fun openDbLocked(): SQLiteDatabase? {
        cachedDb?.takeIf { it.isOpen }?.let { return it }
        val file = dbFile
        if (!file.isFile) return null
        return runCatching {
            val opened = SQLiteDatabase.openDatabase(
                file.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
            )
            opened.execSQL("PRAGMA query_only = ON")
            cachedDb = opened
            metaLoaded = false
            opened
        }.onFailure { it.makeLog(TAG) }.getOrNull()
    }

    private fun closeDbLocked() {
        cachedDb?.let { runCatching { it.close() }.getOrDefault(false) }
        Unit
        cachedDb = null
        metaLoaded = false
        cachedDynasties = null
        cachedTypes = null
    }

    private inline fun <T> withDb(crossinline block: (SQLiteDatabase) -> T): T? {
        synchronized(dbLock) {
            val database = openDbLocked() ?: return null
            if (!metaLoaded) {
                val meta = readSchemaMeta(database)
                if (meta?.get("schema_version") != SCHEMA_VERSION.toString()) {
                    closeDbLocked()
                    return null
                }
                minId = meta["min_id"]?.toLongOrNull() ?: 1L
                maxId = meta["max_id"]?.toLongOrNull() ?: 1L
                poemCount = meta["poem_count"]?.toLongOrNull() ?: 0L
                metaLoaded = true
            }
            return runCatching { block(database) }
                .onFailure { it.makeLog(TAG) }
                .getOrNull()
        }
    }

    private fun readSchemaMeta(database: SQLiteDatabase): Map<String, String>? {
        return runCatching {
            database.rawQuery("SELECT key, value FROM meta", null).use { cursor ->
                val map = HashMap<String, String>(8)
                while (cursor.moveToNext()) {
                    map[cursor.getString(0)] = cursor.getString(1)
                }
                map
            }
        }.getOrNull()
    }

    private fun installedStateOrNotDownloaded(): PoemOfflineState {
        return if (dbFile.isFile && withDb { _ -> true } == true) {
            PoemOfflineState.Ready(dbFile.length())
        } else {
            PoemOfflineState.NotDownloaded
        }
    }

    /** 离线语料库内诗词总数（O(1) 读 meta），未安装返回 0。 */
    suspend fun localPoemCount(): Long = withContext(ioDispatcher) {
        withDb { _ -> poemCount } ?: 0L
    }

    suspend fun dynasties(): List<String>? = withContext(ioDispatcher) {
        cachedDynasties?.let { return@withContext it }
        withDb { database ->
            database.rawQuery("SELECT name FROM dynasties ORDER BY sort_order", null).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }
        }?.also { cachedDynasties = it }
    }

    suspend fun types(): List<String>? = withContext(ioDispatcher) {
        cachedTypes?.let { return@withContext it }
        withDb { database ->
            database.rawQuery("SELECT name FROM poetry_types ORDER BY sort_order", null).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(cursor.getString(0))
                }
            }
        }?.also { cachedTypes = it }
    }

    suspend fun poemById(id: Long): Poem? = withContext(ioDispatcher) {
        withDb { database ->
            database.rawQuery(
                "SELECT $POEM_COLUMNS FROM poems WHERE id = ? LIMIT 1",
                arrayOf(id.toString()),
            ).use { cursor -> cursor.useFirstOrNull { it.toPoem() } }
        }
    }

    /**
     * 本地随机取诗：按 `[min_id, max_id]` 随机锚点沿主键向后取第一条命中（避免 `ORDER BY RANDOM()` 全表扫），
     * 无后续命中时回绕取第一条。体裁参数同时匹配体裁名与体裁分类（如「唐诗」涵盖五绝/七律等）。
     */
    suspend fun randomPoem(
        author: String? = null,
        dynasty: String? = null,
        type: String? = null,
        char: String? = null,
    ): Poem? = withContext(ioDispatcher) {
        withDb { database ->
            val where = mutableListOf<String>()
            val args = mutableListOf<String>()
            appendCommonFilters(where, args, author = author, dynasty = dynasty, type = type, authorExact = true)
            char?.takeIf { it.isNotBlank() }?.let { token ->
                where += "content_text LIKE ? ESCAPE '\\'"
                args += "%${escapeLike(token)}%"
            }
            val (lo, hi) = idRange()
            val anchor = if (hi > lo) Random.nextLong(lo, hi + 1) else lo

            val forwardSql = buildString {
                append("SELECT $POEM_COLUMNS FROM poems")
                if (where.isNotEmpty()) {
                    append(" WHERE ")
                    append(where.joinToString(" AND "))
                    append(" AND id >= ?")
                } else {
                    append(" WHERE id >= ?")
                }
                append(" ORDER BY id LIMIT 1")
            }
            val forwardArgs = (args + anchor.toString()).toTypedArray()
            val found = database.rawQuery(forwardSql, forwardArgs).use { cursor ->
                cursor.useFirstOrNull { it.toPoem() }
            }
            if (found != null) {
                found
            } else {
                val wrapSql = buildString {
                    append("SELECT $POEM_COLUMNS FROM poems")
                    if (where.isNotEmpty()) {
                        append(" WHERE ")
                        append(where.joinToString(" AND "))
                    }
                    append(" ORDER BY id LIMIT 1")
                }
                database.rawQuery(wrapSql, args.toTypedArray()).use { cursor ->
                    cursor.useFirstOrNull { it.toPoem() }
                }
            }
        }
    }

    /**
     * 本地搜索诗词：分词全部 ≥3 字时优先走 FTS5 `trigram`（含标题/正文/作者），否则走 `LIKE`。
     * 返回 `null` 表示本地库不可用或查询异常（调用方应回退在线 API）；空列表表示正常查完但无匹配。
     */
    suspend fun searchPoems(
        query: String,
        dynasty: String? = null,
        type: String? = null,
        author: String? = null,
        limit: Int = DEFAULT_SEARCH_LIMIT,
    ): List<Poem>? = withContext(ioDispatcher) {
        val keyword = query.trim()
        val hasFilter = listOf(dynasty, type, author).any { !it.isNullOrBlank() }
        if (keyword.isEmpty() && !hasFilter) return@withContext emptyList()
        val safeLimit = limit.coerceIn(1, MAX_SEARCH_LIMIT)

        withDb { database ->
            val ftsQuery = if (keyword.isEmpty()) null else buildFtsQuery(keyword)
            if (ftsQuery != null && ftsUsable) {
                val ftsResult = runCatching {
                    runSearchQuery(database, keyword, ftsQuery, dynasty, type, author, safeLimit, useFts = true)
                }.getOrElse {
                    ftsUsable = false
                    it.makeLog(TAG)
                    null
                }
                if (ftsResult != null) return@withDb ftsResult
            }
            runCatching {
                runSearchQuery(database, keyword, null, dynasty, type, author, safeLimit, useFts = false)
            }.getOrNull()
        }
    }

    private fun runSearchQuery(
        database: SQLiteDatabase,
        keyword: String,
        ftsQuery: String?,
        dynasty: String?,
        type: String?,
        author: String?,
        limit: Int,
        useFts: Boolean,
    ): List<Poem> {
        val prefix = if (useFts) "p." else ""
        val where = mutableListOf<String>()
        val args = mutableListOf<String>()
        if (useFts && ftsQuery != null) {
            where += "poems_fts MATCH ?"
            args += ftsQuery
        } else if (keyword.isNotEmpty()) {
            val like = "%${escapeLike(keyword)}%"
            where += "(${prefix}title LIKE ? ESCAPE '\\' OR ${prefix}author LIKE ? ESCAPE '\\' OR ${prefix}content_text LIKE ? ESCAPE '\\')"
            args += like
            args += like
            args += like
        }
        appendCommonFilters(
            where,
            args,
            author = author,
            dynasty = dynasty,
            type = type,
            matchTypeCategory = false,
            columnPrefix = prefix,
        )
        args += limit.toString()

        val sql: String
        if (useFts) {
            sql = "SELECT $POEM_COLUMNS_PREFIXED FROM poems_fts " +
                "JOIN poems p ON p.id = poems_fts.rowid " +
                "WHERE ${where.joinToString(" AND ")} LIMIT ?"
        } else if (keyword.isEmpty()) {
            val extra = where.joinToString(" AND ")
            sql = "SELECT $POEM_COLUMNS FROM poems WHERE id >= ?" +
                (if (extra.isNotEmpty()) " AND $extra" else "") +
                " LIMIT ?"
            val (lo, hi) = idRange()
            val anchor = if (hi > lo) Random.nextLong(lo, hi + 1) else lo
            args.add(0, anchor.toString())
        } else {
            sql = "SELECT $POEM_COLUMNS FROM poems WHERE ${where.joinToString(" AND ")} LIMIT ?"
        }
        return database.rawQuery(sql, args.toTypedArray()).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.toPoem())
            }
        }
    }

    private fun appendCommonFilters(
        where: MutableList<String>,
        args: MutableList<String>,
        author: String?,
        dynasty: String?,
        type: String?,
        authorExact: Boolean = true,
        matchTypeCategory: Boolean = true,
        columnPrefix: String = "",
    ) {
        author?.takeIf { it.isNotBlank() }?.let {
            where += if (authorExact) "${columnPrefix}author = ?" else "${columnPrefix}author LIKE ? ESCAPE '\\'"
            args += if (authorExact) it else "%${escapeLike(it)}%"
        }
        dynasty?.takeIf { it.isNotBlank() }?.let {
            where += "${columnPrefix}dynasty = ?"
            args += it
        }
        type?.takeIf { it.isNotBlank() }?.let {
            if (matchTypeCategory) {
                where += "(${columnPrefix}type = ? OR ${columnPrefix}category = ?)"
                args += it
                args += it
            } else {
                where += "${columnPrefix}type = ?"
                args += it
            }
        }
    }

    private fun buildFtsQuery(keyword: String): String? {
        val tokens = keyword.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty() || tokens.any { it.length < MIN_FTS_TERM_LENGTH }) return null
        return tokens.joinToString(" ") { token -> "\"${token.replace("\"", "\"\"")}\"" }
    }

    private fun escapeLike(value: String): String = value
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")

    private fun idRange(): Pair<Long, Long> = minId to maxId

    private fun Cursor.useFirstOrNull(block: (Cursor) -> Poem): Poem? =
        if (moveToFirst()) block(this) else null

    private fun Cursor.toPoem(): Poem {
        val idIndex = getColumnIndexOrThrow("id")
        val titleIndex = getColumnIndexOrThrow("title")
        val contentIndex = getColumnIndexOrThrow("content_text")
        val authorIndex = getColumnIndexOrThrow("author")
        val dynastyIndex = getColumnIndexOrThrow("dynasty")
        val typeIndex = getColumnIndexOrThrow("type")
        val contentText = getString(contentIndex).orEmpty()
        return Poem(
            id = getLong(idIndex),
            title = getString(titleIndex).orEmpty(),
            content = if (contentText.isEmpty()) emptyList() else contentText.split('\n'),
            author = getString(authorIndex).orEmpty(),
            dynasty = getString(dynastyIndex).orEmpty(),
            type = getString(typeIndex).orEmpty(),
        )
    }

    private fun moveReplacing(source: File, target: File) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: UnsupportedOperationException) {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun sha256File(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        BufferedInputStream(FileInputStream(file), IO_BUFFER_SIZE).use { input ->
            val buffer = ByteArray(IO_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun deleteArchiveAndSidecars() {
        archiveFile.delete()
        deleteArchiveSidecars()
    }

    private fun deleteArchiveSidecars() {
        File(archiveFile.absolutePath + DOWNLOAD_METADATA_SUFFIX).delete()
        File(archiveFile.absolutePath + PART_SUFFIX).delete()
    }

    private class OfflineInstallException(val messageResId: Int) : Exception()

    companion object {
        private const val TAG = "PoemOfflineStore"
        const val DB_FILE_NAME = "poetry-zh-hans-v2-20261225.db"
        private const val ARCHIVE_FILE_NAME = "$DB_FILE_NAME.gz"
        private const val DOWNLOAD_ID = "poem-offline-db"
        private const val SCHEMA_VERSION = 1
        private const val MIN_FTS_TERM_LENGTH = 3
        private const val DEFAULT_SEARCH_LIMIT = 100
        private const val MAX_SEARCH_LIMIT = 500
        private const val POEM_COLUMNS = "id, title, content_text, author, dynasty, type"
        private const val POEM_COLUMNS_PREFIXED = "p.id, p.title, p.content_text, p.author, p.dynasty, p.type"
        private const val IO_BUFFER_SIZE = 128 * 1024
        private const val MIN_EXPECTED_UNCOMPRESSED_BYTES = 100L * 1024 * 1024
        private const val SPACE_SAFETY_MARGIN_BYTES = 64L * 1024 * 1024
        private const val MAX_UNCOMPRESSED_BYTES = 1024L * 1024 * 1024
        private const val PART_SUFFIX = ".part"

        const val DEFAULT_DB_URL =
            "https://images.oneboxable.com/models/poetry-zh-hans-v2-20261225.db.gz"
        const val DEFAULT_DB_SHA256 =
            "3979d5b252db0c637e8b51c3a929f7121c4ad04b34db79a32a9c90f7bc1adcd7"

        /** 用于 UI 展示压缩包下载大小（约 191 MiB）。 */
        const val APPROX_ARCHIVE_BYTES = 200_340_949L

        private fun resolveDownloadUrl(): String {
            val configured = RemoteConfigStorage.getRemoteConfig().poemDbUrl
            return configured?.takeIf { it.isNotBlank() } ?: DEFAULT_DB_URL
        }

        private fun resolveExpectedSha256(): String {
            val config = RemoteConfigStorage.getRemoteConfig()
            val customUrl = config.poemDbUrl?.takeIf { it.isNotBlank() && it != DEFAULT_DB_URL }
            return if (customUrl != null) {
                config.poemDbSha256.orEmpty()
            } else {
                config.poemDbSha256?.takeIf { it.isNotBlank() } ?: DEFAULT_DB_SHA256
            }
        }
    }
}
