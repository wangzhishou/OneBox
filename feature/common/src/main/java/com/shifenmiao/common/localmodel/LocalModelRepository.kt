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

package com.shifenmiao.common.localmodel

import android.net.Uri
import com.wanbaohe.core.storage.StorageDirectory
import kotlinx.coroutines.flow.Flow

data class LocalModelFileInfo(
    val fileName: String,
    val sizeBytes: Long,
    val path: String,
)

sealed interface LocalModelDownloadState {
    data class Running(val progress: Float?) : LocalModelDownloadState
    data object Success : LocalModelDownloadState
    data object Failed : LocalModelDownloadState
}

sealed interface LocalModelImportResult {
    data class Success(val fileInfo: LocalModelFileInfo) : LocalModelImportResult
    data class AlreadyExists(val fileName: String) : LocalModelImportResult
    data class InvalidFormat(val fileName: String) : LocalModelImportResult
    data object InsufficientSpace : LocalModelImportResult
    data object Failed : LocalModelImportResult
}

interface LocalModelRepository {
    val downloads: Flow<Map<String, LocalModelDownloadState>>

    /** 删除模型文件成功后发出被删除的 modelName（去扩展名），供运行时即时释放内存权重。 */
    val deletedModelEvents: Flow<String>

    /** 已安装模型列表发生变化（下载完成、导入或删除）时发出信号，供所有页面实例同步刷新。 */
    val installedModelsChanged: Flow<Unit>

    suspend fun listInstalledModels(): List<LocalModelFileInfo>

    fun findInstalledModel(modelName: String): LocalModelFileInfo?

    fun startDownload(fileName: String, defaultUrl: String, title: String)

    fun cancelDownload(fileName: String)

    suspend fun importModel(uri: Uri, overwrite: Boolean): LocalModelImportResult

    suspend fun deleteModel(fileName: String): Boolean

    /**
     * 取消并等待 [directory] 下所有进行中的模型下载退出，再批量删除该目录下的模型文件与推理缓存，
     * 返回被删除的模型文件名列表，并仅合并发出一次 [installedModelsChanged]。
     */
    suspend fun deleteModelsInDirectory(directory: StorageDirectory): List<String>
}
