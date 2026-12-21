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

package com.wanbaohe.database.voicestudio

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * 声音工坊双模历史记录表（同时承接 STT 语音转文字与 TTS 文字转语音正式作品）。
 *
 * 与 `tts_audio_entries` 缓存表解耦：TTS 正式作品落盘至 `StorageDirectory.VOICE_STUDIO_AUDIO`
 * （USER_DATA，不受系统缓存回收影响并自动纳入备份）。
 */
@Entity(
    tableName = "voice_studio_record",
    indices = [
        Index(value = ["kind", "created_at"]),
        Index(value = ["created_at"]),
    ],
)
data class VoiceStudioRecordEntity(
    @PrimaryKey val id: String,
    /** "STT" 或 "TTS" */
    val kind: String,
    /** 转写文本或合成原文 */
    val text: String,
    /** 引擎名称：STT(SYSTEM/CLOUD/LOCAL_MODEL) 或 TTS(SYSTEM/MIMO/OPENAI_COMPATIBLE) */
    val provider: String,
    /** STT 来源("MIC"/"FILE") 或 TTS 音色 ID */
    @ColumnInfo(name = "voice_or_source", defaultValue = "''") val voiceOrSource: String = "",
    /** STT 语种标签（空串表示自动） */
    @ColumnInfo(name = "language_tag", defaultValue = "''") val languageTag: String = "",
    /** TTS 语速（STT 恒为 1.0） */
    @ColumnInfo(defaultValue = "1.0") val speed: Double = 1.0,
    /** TTS 正式音频文件路径（USER_DATA），STT 为空 */
    @ColumnInfo(name = "audio_path", defaultValue = "''") val audioPath: String = "",
    /** TTS 音频字节大小 */
    @ColumnInfo(name = "audio_size", defaultValue = "0") val audioSize: Long = 0L,
    @ColumnInfo(name = "created_at") val createdAt: Long,
) {
    companion object {
        const val KIND_STT = "STT"
        const val KIND_TTS = "TTS"
        const val SOURCE_MIC = "MIC"
        const val SOURCE_FILE = "FILE"
    }
}

@Dao
interface VoiceStudioRecordDao {
    @Query("SELECT * FROM voice_studio_record ORDER BY created_at DESC LIMIT 200")
    fun observeAll(): Flow<List<VoiceStudioRecordEntity>>

    @Query("SELECT * FROM voice_studio_record WHERE kind = :kind ORDER BY created_at DESC LIMIT 200")
    fun observeByKind(kind: String): Flow<List<VoiceStudioRecordEntity>>

    @Query("SELECT * FROM voice_studio_record WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): VoiceStudioRecordEntity?

    @Upsert
    suspend fun upsert(record: VoiceStudioRecordEntity)

    @Query("DELETE FROM voice_studio_record WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM voice_studio_record WHERE kind = :kind")
    suspend fun deleteByKind(kind: String)

    @Query("DELETE FROM voice_studio_record")
    suspend fun deleteAll()
}
