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

package com.wanbaohe.noisemeter.domain

import android.net.Uri
import androidx.compose.runtime.Immutable
import java.io.File

/**
 * 频率计权模式。
 * - A_WEIGHTED：IEC 61672 A 计权（dBA），衰减极低频与极高频，最贴近人耳真实听感。
 * - UNWEIGHTED：线性未计权（dBZ），适合检测低频轰鸣（空调/电机/重低音）。
 */
enum class NoiseWeightingMode(val unitLabel: String) {
    A_WEIGHTED("dBA"),
    UNWEIGHTED("dB");

    companion object {
        fun fromStored(value: String): NoiseWeightingMode =
            entries.firstOrNull { it.name == value } ?: A_WEIGHTED
    }
}

/**
 * 时间计权响应速度。
 * - FAST：125ms 响应，跟手灵敏，适合捕捉瞬时峰值。
 * - SLOW：1000ms 阻尼，读数稳重，适合评估稳态背景噪声。
 */
enum class NoiseResponseMode(val timeConstantMs: Double) {
    FAST(125.0),
    SLOW(1000.0);

    companion object {
        fun fromStored(value: String): NoiseResponseMode =
            entries.firstOrNull { it.name == value } ?: FAST
    }
}

/**
 * 声压级等级档位（用于仪表盘状态、颜色语义与分贝参考表实时联动）。
 */
enum class NoiseLevelBand(
    val minDb: Float,
    val maxDb: Float,
    val referenceDb: Int,
) {
    WHISPER(0f, 35f, 30),
    QUIET(35f, 55f, 45),
    MODERATE(55f, 70f, 60),
    NOISY(70f, 85f, 75),
    HIGH_RISK(85f, 100f, 85),
    EXTREME(100f, 120f, 100);

    companion object {
        fun fromDb(db: Float): NoiseLevelBand {
            val safe = if (db.isFinite()) db.coerceIn(0f, 120f) else 0f
            return when {
                safe < 35f -> WHISPER
                safe < 55f -> QUIET
                safe < 70f -> MODERATE
                safe < 85f -> NOISY
                safe < 100f -> HIGH_RISK
                else -> EXTREME
            }
        }
    }
}

/**
 * 预设快捷场景标签 Key（用于保存记录时快速打标对比）。
 */
enum class NoiseScenePreset(val key: String) {
    BEDROOM("bedroom"),
    OFFICE("office"),
    HOUSE_VIEWING("house_viewing"),
    RENOVATION("renovation"),
    TRAFFIC("traffic"),
    CAFE("cafe"),
}

/**
 * 噪音检测设置项（持久化在本地偏好）。
 */
@Immutable
data class NoiseMeterSettings(
    /** 麦克风校准偏移（-15.0 ~ +15.0 dB） */
    val calibrationOffsetDb: Float = 0f,
    /** 频率计权 */
    val weightingMode: NoiseWeightingMode = NoiseWeightingMode.A_WEIGHTED,
    /** 响应速度 */
    val responseMode: NoiseResponseMode = NoiseResponseMode.FAST,
    /** 超标警戒阈值（50 ~ 100 dB，默认 85 dB 为听力保护线） */
    val alertThresholdDb: Float = DEFAULT_ALERT_THRESHOLD_DB,
    /** 超标时轻微震动提醒 */
    val vibrateOnExceed: Boolean = true,
    /** 监测时保持屏幕常亮 */
    val keepScreenOn: Boolean = true,
) {
    companion object {
        const val MIN_CALIBRATION_DB = -15f
        const val MAX_CALIBRATION_DB = 15f
        const val MIN_THRESHOLD_DB = 50f
        const val MAX_THRESHOLD_DB = 100f
        const val DEFAULT_ALERT_THRESHOLD_DB = 85f
    }
}

/**
 * 实时音频引擎发射的单帧采样。
 */
data class NoiseSample(
    /** 平滑后的分贝值（0..120） */
    val db: Float,
    /** 瞬时峰值分贝（未加慢速平滑，用于实时峰值捕获） */
    val instantDb: Float,
    /** 采样时间戳（ms） */
    val timestampMs: Long,
    /** 实际选用的 AudioSource 是否为未经过系统 AGC 处理的高保真源 */
    val isUnprocessedSource: Boolean,
)

/**
 * 历史噪音监测记录领域模型。
 */
@Immutable
data class NoiseMeterRecord(
    val id: Long = 0,
    val recordedAt: Long = System.currentTimeMillis(),
    val durationSeconds: Int,
    val avgDb: Float,
    val minDb: Float,
    val maxDb: Float,
    val exceedSeconds: Int,
    val thresholdDb: Float,
    val weightingMode: NoiseWeightingMode,
    val sceneTag: String = "",
    val note: String = "",
    val samples: List<Float> = emptyList(),
) {
    val levelBand: NoiseLevelBand
        get() = NoiseLevelBand.fromDb(avgDb)
}

/**
 * 报告图保存结果。
 */
sealed interface NoiseReportSaveOutcome {
    data class Gallery(
        val uri: Uri,
        val fileName: String,
        val relativePath: String,
    ) : NoiseReportSaveOutcome

    data class AppStorage(
        val file: File,
        val fileName: String,
        val relativePath: String,
    ) : NoiseReportSaveOutcome

    data class Failed(val message: String) : NoiseReportSaveOutcome
}
