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

package com.shifenmiao.tts.cache

import com.shifenmiao.tts.service.TTSCacheManager
import com.wanbaohe.core.storage.AppStorageRegistry
import com.wanbaohe.core.storage.StorageDirectory
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TTSCacheManagerImpl @Inject constructor(
    private val storageRegistry: AppStorageRegistry,
) : TTSCacheManager {

    private val cacheDir: File
        get() = storageRegistry.dir(StorageDirectory.TTS_CACHE)

    override fun getCacheFile(hash: String, extension: String): File? {
        val ext = normalizeExtension(extension)
        val candidate = storageRegistry.resolveExistingFile(StorageDirectory.TTS_CACHE, "$hash.$ext")
            ?: if (ext != "mp3") {
                storageRegistry.resolveExistingFile(StorageDirectory.TTS_CACHE, "$hash.mp3")
            } else {
                null
            }
            ?: return null
        return if (candidate.exists() && candidate.length() > 0) candidate else null
    }

    override fun resolveCacheFile(hash: String, extension: String): File {
        val ext = normalizeExtension(extension)
        return File(cacheDir, "$hash.$ext")
    }

    override fun saveToCache(hash: String, bytes: ByteArray, extension: String): File {
        val file = resolveCacheFile(hash, extension)
        file.writeBytes(bytes)
        return file
    }

    override fun deleteCache(hash: String, extension: String): Boolean {
        val ext = normalizeExtension(extension)
        var deleted = File(cacheDir, "$hash.$ext").delete()
        storageRegistry.resolveExistingFile(StorageDirectory.TTS_CACHE, "$hash.$ext")?.let {
            if (it.delete()) deleted = true
        }
        // 清理历史默认 mp3 扩展名缓存
        if (ext != "mp3") {
            if (File(cacheDir, "$hash.mp3").delete()) deleted = true
            storageRegistry.resolveExistingFile(StorageDirectory.TTS_CACHE, "$hash.mp3")?.let {
                if (it.delete()) deleted = true
            }
        }
        return deleted
    }

    private fun normalizeExtension(extension: String): String =
        extension.trim().lowercase().removePrefix(".").ifBlank { "mp3" }

    override fun clearAllCache() {
        cacheDir.listFiles()?.forEach { it.delete() }
    }

    override fun getCacheSize(): Long {
        return cacheDir.listFiles()?.sumOf { it.length() } ?: 0L
    }
}
