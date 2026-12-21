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

package com.shifenmiao.tts.service

import java.io.File

/**
 * TTS 音频文件缓存管理器。
 *
 * 缓存目录统一通过 `AppStorageRegistry` 落在 `cacheDir/tts/`，
 * 可由系统低空间自动回收，并在空间管理中一键清理。
 */
interface TTSCacheManager {

    /**
     * 根据哈希获取缓存文件。
     * @return 文件存在且大小大于 0 时返回，否则 null
     */
    fun getCacheFile(hash: String, extension: String = "mp3"): File?

    /**
     * 解析指定哈希对应的缓存目标文件路径（不保证文件已存在）。
     */
    fun resolveCacheFile(hash: String, extension: String = "mp3"): File

    /**
     * 将字节数据保存到缓存。
     * @return 保存后的文件
     */
    fun saveToCache(hash: String, bytes: ByteArray, extension: String = "mp3"): File

    /**
     * 删除指定哈希对应的缓存文件。
     */
    fun deleteCache(hash: String, extension: String = "mp3"): Boolean

    /**
     * 清除所有缓存文件。
     */
    fun clearAllCache()

    /**
     * 获取缓存目录总大小（字节）。
     */
    fun getCacheSize(): Long
}
