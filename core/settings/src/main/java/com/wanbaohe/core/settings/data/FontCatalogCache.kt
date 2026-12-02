/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.core.settings.data

import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.remote.FontCatalogDto
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.settings.domain.FontCatalogRequest
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class FontCatalogCache @Inject constructor(
    private val storageRegistry: AppStorageRegistry,
    private val dispatchersHolder: DispatchersHolder,
) {

    suspend fun read(request: FontCatalogRequest): FontCatalogDto? =
        withContext(dispatchersHolder.ioDispatcher) {
            storageRegistry.prepare(StorageDirectory.FONT_CATALOG_CACHE)
            val file = cacheFile(request)
            runCatching {
                if (file.isFile) AppJson.decodeFromString<FontCatalogDto>(file.readText()) else null
            }.getOrNull()
        }

    suspend fun write(request: FontCatalogRequest, catalog: FontCatalogDto) =
        withContext(dispatchersHolder.ioDispatcher) {
            storageRegistry.prepare(StorageDirectory.FONT_CATALOG_CACHE)
            val file = cacheFile(request)
            val temp = File(file.parentFile, "${file.name}.tmp")
            runCatching {
                temp.writeText(AppJson.encodeToString(catalog))
                if (file.exists()) file.delete()
                check(temp.renameTo(file)) { "font catalog cache rename failed" }
            }.onFailure { temp.delete() }
        }

    private fun cacheFile(request: FontCatalogRequest): File {
        val key = listOf(
            request.locale,
            request.channel,
            request.region.ifBlank { "all" },
        ).joinToString("_") { it.replace(Regex("[^A-Za-z0-9._-]"), "_") }
        return File(storageRegistry.dir(StorageDirectory.FONT_CATALOG_CACHE), "$key.json")
    }
}
