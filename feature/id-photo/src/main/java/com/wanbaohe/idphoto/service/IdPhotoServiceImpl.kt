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

package com.wanbaohe.idphoto.service

import android.content.Context
import com.shifenmiao.interfaces.logging.ImageSaveLogger
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.idphoto.R
import com.wanbaohe.idphoto.data.IdPhotoSizeRepository
import com.wanbaohe.idphoto.domain.IdPhotoSize
import com.wanbaohe.interfaces.idphoto.IdPhotoService
import com.wanbaohe.interfaces.idphoto.IdPhotoSizeSpec
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 证件照核心业务服务实现（无 UI 依赖，供 UI 层与 AI Agent 共享）。
 */
@Singleton
class IdPhotoServiceImpl @Inject constructor(
    private val sizeRepository: IdPhotoSizeRepository,
    private val imageSaveLogger: ImageSaveLogger,
    private val dispatchersHolder: DispatchersHolder,
    @ApplicationContext private val context: Context,
) : IdPhotoService {

    /** 服务级异步作用域，替代反模式 GlobalScope，用于页面销毁后的非阻塞使用记录。 */
    private val serviceScope = CoroutineScope(SupervisorJob() + dispatchersHolder.ioDispatcher)

    override suspend fun ensurePresetsInitialized() {
        sizeRepository.initPresetsIfNeeded()
    }

    override fun observeAllSizes(): Flow<List<IdPhotoSizeSpec>> {
        return sizeRepository.getAllSizes().map { list ->
            list.map { it.toSpec() }
        }
    }

    override fun defaultSize(): IdPhotoSizeSpec = sizeRepository.defaultSize().toSpec()

    override suspend fun findSize(presetIdOrName: String): IdPhotoSizeSpec? {
        return sizeRepository.findByPresetIdOrName(presetIdOrName)?.toSpec()
    }

    override suspend fun saveOrUpdateSize(spec: IdPhotoSizeSpec): Long {
        return sizeRepository.saveOrUpdate(spec.toDomain())
    }

    override suspend fun deleteSize(id: Long) {
        sizeRepository.deleteSize(id)
    }

    override suspend fun batchDeleteSizes(ids: List<Long>) {
        sizeRepository.deleteSizes(ids)
    }

    override suspend fun resetPresetsToDefaults() {
        sizeRepository.resetPresetsOnly()
    }

    override fun recordSizeUsageAsync(id: Long) {
        if (id <= 0L) return
        serviceScope.launch {
            runCatching { sizeRepository.recordSizeUsage(id) }
        }
    }

    override suspend fun recordExportLog(
        fileName: String,
        fileUri: String,
        savePath: String,
        count: Int,
        sizeName: String,
        actorType: String,
    ) {
        runCatching {
            val screenName = context.getString(R.string.id_photo_title)
            val description = buildString {
                if (sizeName.isNotBlank()) {
                    append(sizeName)
                    append(" · ")
                }
                if (count > 1) {
                    append("$count ")
                }
                append(fileName.ifBlank { screenName })
            }
            imageSaveLogger.recordImageSave(
                screenId = Screen.IdPhoto().id.toString(),
                screenName = screenName,
                description = description,
                fileUri = fileUri,
                fileName = fileName,
                savePath = savePath,
            )
        }
    }
}

internal fun IdPhotoSize.toSpec(): IdPhotoSizeSpec = IdPhotoSizeSpec(
    id = id,
    name = name,
    widthMm = widthMm,
    heightMm = heightMm,
    widthPx = widthPx,
    heightPx = heightPx,
    description = description,
    isPreset = isPreset,
)

internal fun IdPhotoSizeSpec.toDomain(): IdPhotoSize = IdPhotoSize(
    id = id,
    name = name,
    widthMm = widthMm,
    heightMm = heightMm,
    widthPx = widthPx,
    heightPx = heightPx,
    description = description,
    isPreset = isPreset,
)
