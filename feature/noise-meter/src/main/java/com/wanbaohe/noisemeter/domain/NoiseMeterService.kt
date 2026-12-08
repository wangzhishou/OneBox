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

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * 噪音检测核心业务服务接口（Service 化 + 依赖倒置，无 UI 依赖）。
 */
interface NoiseMeterService {

    /** 实时持久化的设置流 */
    val settingsFlow: StateFlow<NoiseMeterSettings>

    /** 按时间倒序的历史记录流 */
    fun observeHistory(): Flow<List<NoiseMeterRecord>>

    /**
     * 开启麦克风实时声压采样流（仅在内存中计算，绝不落盘录音）。
     * 取消协程即刻停止并释放 AudioRecord 硬件资源。
     */
    fun observeRealtimeSamples(): Flow<NoiseSample>

    /** 更新检测配置 */
    fun updateSettings(transform: (NoiseMeterSettings) -> NoiseMeterSettings)

    /** 保存一次测量会话记录 */
    suspend fun saveRecord(record: NoiseMeterRecord): Long

    /** 删除单条历史记录 */
    suspend fun deleteRecord(id: Long)

    /** 清空全部历史记录 */
    suspend fun clearHistory()

    /** 保存检测报告图到相册并记录活动日志 */
    suspend fun saveReportImage(
        bitmap: Bitmap,
        summaryTitle: String,
    ): NoiseReportSaveOutcome

    /** 通过系统分享发送报告图 */
    suspend fun shareReportImage(
        bitmap: Bitmap,
        onComplete: () -> Unit = {},
    )
}
