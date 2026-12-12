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

package com.wanbaohe.common.localmodel

import com.shifenmiao.common.localmodel.LocalModelRepository
import com.shifenmiao.common.manager.AIEngineCatalogManager
import com.shifenmiao.common.manager.AIEngineManager
import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.model.ai.AiWorkingModelSlot
import com.shifenmiao.model.remote.AiEngineConfig
import com.shifenmiao.model.remote.LocalTranslationModel
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.storage.StorageDirectory
import com.wanbaohe.model.remote.LocalAsrModel
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

data class LocalModelDeletionResult(
    val deleted: Boolean,
    val revertedAnySlot: Boolean,
)

/**
 * 端侧本地模型删除业务协调器，供「本地模型管理页」和「存储空间清理页」共同调用：
 * 1. 取消并等待在途下载退出，删除磁盘模型文件、临时文件与推理缓存，并通知运行时卸载内存权重；
 * 2. 若删除的是聊天模型，同步移除 Room 中的本地模型记录，并将默认/快速/互聊 A/B 四个工作槽位回退到可用引擎；
 * 3. 若最后一个本地聊天模型已移除，清理空的 `on-device` 本地引擎。
 */
@Singleton
class LocalModelDeletionCoordinator @Inject constructor(
    private val localModelRepository: LocalModelRepository,
    private val aiEngineCatalogManager: AIEngineCatalogManager,
    private val aiEngineManager: AIEngineManager,
    private val dispatchersHolder: DispatchersHolder,
) {
    suspend fun deleteModel(fileName: String): LocalModelDeletionResult =
        withContext(dispatchersHolder.ioDispatcher) {
            if (!localModelRepository.deleteModel(fileName)) {
                return@withContext LocalModelDeletionResult(deleted = false, revertedAnySlot = false)
            }
            val reverted = reconcileChatModelDeletions(listOf(fileName))
            LocalModelDeletionResult(deleted = true, revertedAnySlot = reverted)
        }

    suspend fun deleteModelsInDirectory(directory: StorageDirectory): LocalModelDeletionResult =
        withContext(dispatchersHolder.ioDispatcher) {
            val deletedFiles = localModelRepository.deleteModelsInDirectory(directory)
            if (deletedFiles.isEmpty()) {
                return@withContext LocalModelDeletionResult(deleted = false, revertedAnySlot = false)
            }
            val reverted = reconcileChatModelDeletions(deletedFiles)
            LocalModelDeletionResult(deleted = true, revertedAnySlot = reverted)
        }

    private suspend fun reconcileChatModelDeletions(deletedFileNames: List<String>): Boolean {
        val deletedChatModels = deletedFileNames.filter(::supportsChatModel)
        if (deletedChatModels.isEmpty()) return false

        val defaultFallbackName = AiEngineConfig.getDefaultSlotConfig(AiWorkingModelSlot.DEFAULT).engineName
        val fastFallbackName = AiEngineConfig.getDefaultSlotConfig(AiWorkingModelSlot.FAST).engineName
        val defaultFallback = aiEngineCatalogManager.getEngineByName(defaultFallbackName) ?: AiEngine.defaultEngine()
        val fastFallback = aiEngineCatalogManager.getEngineByName(fastFallbackName) ?: AiEngine.fastEngine()

        var revertedAny = false
        deletedChatModels.forEach { fileName ->
            val modelName = fileName.substringBeforeLast('.')
            removeLocalModelRecord(modelName)
            if (
                aiEngineManager.onLocalModelDeleted(
                    modelName = modelName,
                    defaultFallback = defaultFallback,
                    fastFallback = fastFallback,
                )
            ) {
                revertedAny = true
            }
        }

        val remainingChatModels = localModelRepository.listInstalledModels()
            .any { supportsChatModel(it.fileName) }
        if (!remainingChatModels) {
            removeEmptyLocalEngine()
        }
        return revertedAny
    }

    private suspend fun removeLocalModelRecord(modelName: String) {
        suspendCancellableCoroutine { continuation ->
            aiEngineCatalogManager.deleteLocalModel(
                model = aiEngineCatalogManager.createLocalModelDraft(LOCAL_ENGINE_NAME).copy(
                    name = modelName,
                    title = modelName,
                ),
                engineRequestProtocol = AiRequestProtocol.LOCAL_ON_DEVICE,
                onComplete = { _, _ -> continuation.resume(Unit) },
            )
        }
    }

    private suspend fun removeEmptyLocalEngine() {
        val engine = aiEngineCatalogManager.getEngineByNameAndProtocol(
            name = LOCAL_ENGINE_NAME,
            requestProtocol = AiRequestProtocol.LOCAL_ON_DEVICE.name,
        ) ?: return
        suspendCancellableCoroutine { continuation ->
            aiEngineCatalogManager.deleteLocalEngine(engine) {
                continuation.resume(Unit)
            }
        }
    }

    companion object {
        const val LOCAL_ENGINE_NAME = "on-device"

        fun supportsChatModel(fileName: String): Boolean {
            if (!fileName.endsWith(".litertlm", ignoreCase = true)) return false
            if (
                fileName.equals(LocalTranslationModel.FILE_NAME, ignoreCase = true) ||
                fileName.equals(LocalTranslationModel.LEGACY_FILE_NAME, ignoreCase = true)
            ) {
                return false
            }
            return !LocalAsrModel.isAsrModelName(fileName.substringBeforeLast('.'))
        }
    }
}
