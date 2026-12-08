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

package com.wanbaohe.noisemeter.data

import android.graphics.Bitmap
import android.net.Uri
import com.shifenmiao.database.activity.ActivityLogRecorder
import com.shifenmiao.database.noisemeter.dao.NoiseMeterRecordDao
import com.shifenmiao.database.noisemeter.entity.NoiseMeterRecordEntity
import com.shifenmiao.interfaces.singleton.AppContext
import com.t8rin.imagetoolbox.core.domain.image.ImageShareProvider
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.domain.image.model.ImageInfo
import com.wanbaohe.noisemeter.domain.NoiseMeterRecord
import com.wanbaohe.noisemeter.domain.NoiseMeterService
import com.wanbaohe.noisemeter.domain.NoiseMeterSettings
import com.wanbaohe.noisemeter.domain.NoiseReportSaveOutcome
import com.wanbaohe.noisemeter.domain.NoiseSample
import com.wanbaohe.noisemeter.domain.NoiseWeightingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import com.shifenmiao.core.R as CoreR

@Singleton
class DefaultNoiseMeterService @Inject constructor(
    private val audioDataSource: AudioRecordNoiseDataSource,
    private val preferences: NoiseMeterPreferences,
    private val recordDao: NoiseMeterRecordDao,
    private val imageSaver: NoiseMeterImageSaver,
    private val shareProvider: ImageShareProvider<Bitmap>,
    private val activityLogRecorder: ActivityLogRecorder,
) : NoiseMeterService {

    override val settingsFlow: StateFlow<NoiseMeterSettings>
        get() = preferences.settingsFlow

    override fun observeHistory(): Flow<List<NoiseMeterRecord>> =
        recordDao.getAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeRealtimeSamples(): Flow<NoiseSample> =
        audioDataSource.sampleFlow(preferences.settingsFlow)

    override fun updateSettings(transform: (NoiseMeterSettings) -> NoiseMeterSettings) {
        preferences.update(transform)
    }

    override suspend fun saveRecord(record: NoiseMeterRecord): Long {
        return recordDao.insert(record.toEntity())
    }

    override suspend fun deleteRecord(id: Long) {
        recordDao.deleteById(id)
    }

    override suspend fun clearHistory() {
        recordDao.clearAll()
    }

    override suspend fun saveReportImage(
        bitmap: Bitmap,
        summaryTitle: String,
    ): NoiseReportSaveOutcome {
        val outcome = imageSaver.save(bitmap)
        when (outcome) {
            is NoiseReportSaveOutcome.Gallery -> {
                try {
                    activityLogRecorder.recordImageSave(
                        screenId = SCREEN_ID,
                        screenName = AppContext.getString(CoreR.string.noise_meter),
                        description = summaryTitle,
                        fileUri = outcome.uri.toString(),
                        fileName = outcome.fileName,
                        savePath = outcome.relativePath,
                    )
                } catch (_: Throwable) {
                }
            }
            is NoiseReportSaveOutcome.AppStorage -> {
                try {
                    activityLogRecorder.recordImageSave(
                        screenId = SCREEN_ID,
                        screenName = AppContext.getString(CoreR.string.noise_meter),
                        description = summaryTitle,
                        fileUri = Uri.fromFile(outcome.file).toString(),
                        fileName = outcome.fileName,
                        savePath = outcome.relativePath,
                    )
                } catch (_: Throwable) {
                }
            }
            is NoiseReportSaveOutcome.Failed -> Unit
        }
        return outcome
    }

    override suspend fun shareReportImage(
        bitmap: Bitmap,
        onComplete: () -> Unit,
    ) {
        shareProvider.shareImage(
            imageInfo = ImageInfo(
                width = bitmap.width,
                height = bitmap.height,
                imageFormat = ImageFormat.Png.Lossless,
            ),
            image = bitmap,
            onComplete = onComplete,
        )
    }

    private companion object {
        const val SCREEN_ID = "1129"
    }
}

private fun NoiseMeterRecordEntity.toDomain(): NoiseMeterRecord {
    val parsedSamples = if (samplesCsv.isBlank()) {
        emptyList()
    } else {
        samplesCsv.split(',').mapNotNull { token ->
            token.toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(0f, 120f)
        }
    }
    return NoiseMeterRecord(
        id = id,
        recordedAt = recordedAt,
        durationSeconds = durationSeconds.coerceAtLeast(0),
        avgDb = avgDb.takeIf { it.isFinite() }?.coerceIn(0f, 120f) ?: 0f,
        minDb = minDb.takeIf { it.isFinite() }?.coerceIn(0f, 120f) ?: 0f,
        maxDb = maxDb.takeIf { it.isFinite() }?.coerceIn(0f, 120f) ?: 0f,
        exceedSeconds = exceedSeconds.coerceAtLeast(0),
        thresholdDb = thresholdDb.takeIf { it.isFinite() } ?: NoiseMeterSettings.DEFAULT_ALERT_THRESHOLD_DB,
        weightingMode = NoiseWeightingMode.fromStored(weightingMode),
        sceneTag = sceneTag,
        note = note,
        samples = parsedSamples,
    )
}

private fun NoiseMeterRecord.toEntity(): NoiseMeterRecordEntity {
    val downsampled = downsampleSamples(samples, maxPoints = 60)
    val csv = downsampled.joinToString(",") { value ->
        String.format(Locale.US, "%.1f", value.coerceIn(0f, 120f))
    }
    return NoiseMeterRecordEntity(
        id = id,
        recordedAt = recordedAt,
        durationSeconds = durationSeconds.coerceAtLeast(0),
        avgDb = avgDb.coerceIn(0f, 120f),
        minDb = minDb.coerceIn(0f, 120f),
        maxDb = maxDb.coerceIn(0f, 120f),
        exceedSeconds = exceedSeconds.coerceAtLeast(0),
        thresholdDb = thresholdDb,
        weightingMode = weightingMode.name,
        sceneTag = sceneTag,
        note = note,
        samplesCsv = csv,
    )
}

internal fun downsampleSamples(samples: List<Float>, maxPoints: Int): List<Float> {
    if (samples.size <= maxPoints) return samples
    val result = ArrayList<Float>(maxPoints)
    val bucketSize = samples.size.toFloat() / maxPoints.toFloat()
    for (i in 0 until maxPoints) {
        val start = (i * bucketSize).toInt().coerceIn(0, samples.lastIndex)
        val end = ((i + 1) * bucketSize).toInt().coerceIn(start + 1, samples.size)
        var peak = 0f
        for (j in start until end) {
            if (samples[j] > peak) peak = samples[j]
        }
        result.add(peak)
    }
    return result
}
