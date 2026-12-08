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

package com.shifenmiao.database.noisemeter.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 噪音检测历史记录实体。
 * 每次用户手动保存一次测量会话时写入，仅存声压级统计与采样缩略点，绝不保存原始录音。
 */
@Entity(tableName = "noise_meter_record")
data class NoiseMeterRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** 保存时间戳（毫秒） */
    val recordedAt: Long = System.currentTimeMillis(),

    /** 本次有效监测时长（秒） */
    val durationSeconds: Int,

    /** 平均分贝（dB） */
    val avgDb: Float,

    /** 最低分贝（dB） */
    val minDb: Float,

    /** 峰值分贝（dB） */
    val maxDb: Float,

    /** 超过预警阈值的累计时长（秒） */
    val exceedSeconds: Int = 0,

    /** 本次测量使用的预警阈值（dB） */
    val thresholdDb: Float = 85f,

    /** 频率计权模式：A_WEIGHTED / UNWEIGHTED */
    val weightingMode: String = "A_WEIGHTED",

    /** 场景标签（如卧室、办公、看房、装修） */
    val sceneTag: String = "",

    /** 用户备注 */
    val note: String = "",

    /** 最多 60 个代表采样点（逗号分隔，保留 1 位小数，用于趋势回放与报告图） */
    val samplesCsv: String = "",
)
