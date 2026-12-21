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

package com.wanbaohe.voicestudio.component

import com.shifenmiao.model.tts.TTSProviderType
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.database.voicestudio.VoiceStudioRecordDao
import com.wanbaohe.database.voicestudio.VoiceStudioRecordEntity
import com.wanbaohe.model.speech.SttProviderType
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * 声音工坊双模历史仓库：
 * - STT 记录直接入 `voice_studio_record` 表；
 * - TTS 正式作品音频从 `TTS_CACHE` 归档至 `StorageDirectory.VOICE_STUDIO_AUDIO`（USER_DATA），
 *   与可回收缓存彻底解耦，清缓存不丢作品且自动纳入用户备份。
 */
class StudioHistoryStore @Inject constructor(
    private val dao: VoiceStudioRecordDao,
    private val storage: AppStorageRegistry,
) {
    fun observeAll(): Flow<List<VoiceStudioRecordEntity>> = dao.observeAll()

    suspend fun saveSttRecord(
        text: String,
        provider: SttProviderType,
        isFileImport: Boolean,
        languageTag: String,
    ) = withContext(Dispatchers.IO) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return@withContext
        dao.upsert(
            VoiceStudioRecordEntity(
                id = UUID.randomUUID().toString(),
                kind = VoiceStudioRecordEntity.KIND_STT,
                text = cleaned,
                provider = provider.name,
                voiceOrSource = if (isFileImport) VoiceStudioRecordEntity.SOURCE_FILE else VoiceStudioRecordEntity.SOURCE_MIC,
                languageTag = languageTag,
                speed = 1.0,
                audioPath = "",
                audioSize = 0L,
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    /**
     * 将 TTS 缓存音频归档至 USER_DATA 持久目录并写入双模历史表。
     * @return 归档后的持久音频文件（复制失败时回退原缓存文件）。
     */
    suspend fun saveTtsRecord(
        text: String,
        provider: TTSProviderType,
        voiceId: String,
        speed: Double,
        sourceFile: File,
    ): File = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val ext = sourceFile.extension.lowercase(Locale.ROOT).ifBlank { "wav" }
        val durableFile = runCatching {
            val dir = storage.prepare(StorageDirectory.VOICE_STUDIO_AUDIO)
            val target = File(dir, "tts-$id.$ext")
            sourceFile.copyTo(target, overwrite = true)
            target
        }.getOrElse { sourceFile }
        val size = durableFile.length().coerceAtLeast(0L)
        dao.upsert(
            VoiceStudioRecordEntity(
                id = id,
                kind = VoiceStudioRecordEntity.KIND_TTS,
                text = text.trim(),
                provider = provider.name,
                voiceOrSource = voiceId,
                languageTag = "",
                speed = speed,
                audioPath = durableFile.absolutePath,
                audioSize = size,
                createdAt = System.currentTimeMillis(),
            )
        )
        durableFile
    }

    suspend fun delete(record: VoiceStudioRecordEntity) = withContext(Dispatchers.IO) {
        dao.deleteById(record.id)
        if (record.audioPath.isNotBlank()) {
            val dir = storage.dir(StorageDirectory.VOICE_STUDIO_AUDIO).canonicalFile
            val target = File(record.audioPath).canonicalFile
            if (target.isFile && target.path.startsWith(dir.path + File.separator)) {
                target.delete()
            }
        }
    }
}
