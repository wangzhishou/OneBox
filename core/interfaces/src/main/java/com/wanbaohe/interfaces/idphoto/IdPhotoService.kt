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

package com.wanbaohe.interfaces.idphoto

import kotlinx.coroutines.flow.Flow

/**
 * 证件照尺寸规格数据传输对象（无 UI 依赖，供 UI 层与 AI Agent 共享）。
 */
data class IdPhotoSizeSpec(
    val id: Long = 0L,
    val name: String,
    val widthMm: Float,
    val heightMm: Float,
    val widthPx: Int,
    val heightPx: Int,
    val description: String = "",
    val isPreset: Boolean = false,
)

/**
 * 证件照核心业务服务接口（无 UI 依赖，供 UI 层与 AI Agent 复用）。
 */
interface IdPhotoService {

    /** 确保当前语言预置尺寸已初始化。 */
    suspend fun ensurePresetsInitialized()

    /** 观察全部可用证件照尺寸（按最近使用倒序，不截断）。 */
    fun observeAllSizes(): Flow<List<IdPhotoSizeSpec>>

    /** 获取当前语言默认尺寸。 */
    fun defaultSize(): IdPhotoSizeSpec

    /** 按 preset key、id 或名称查找匹配尺寸。 */
    suspend fun findSize(presetIdOrName: String): IdPhotoSizeSpec?

    /** 保存或更新尺寸，返回记录 ID。 */
    suspend fun saveOrUpdateSize(spec: IdPhotoSizeSpec): Long

    /** 删除单个尺寸。 */
    suspend fun deleteSize(id: Long)

    /** 批量删除尺寸。 */
    suspend fun batchDeleteSizes(ids: List<Long>)

    /** 恢复当前语言默认预置尺寸（保留用户自建尺寸）。 */
    suspend fun resetPresetsToDefaults()

    /** 异步记录尺寸使用时间（安全隔离于页面生命周期）。 */
    fun recordSizeUsageAsync(id: Long)

    /** 记录证件照导出成功活动日志。 */
    suspend fun recordExportLog(
        fileName: String,
        fileUri: String,
        savePath: String,
        count: Int = 1,
        sizeName: String = "",
        actorType: String = "USER",
    )
}
