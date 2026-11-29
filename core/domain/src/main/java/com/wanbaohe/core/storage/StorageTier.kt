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

package com.wanbaohe.core.storage

/**
 * OneBox 内部与工作区存储的四层物理分区。
 *
 * 按「是否用户不可再生资产、是否进备份、能否被系统/清理器回收、是否用户可见」四个维度划分：
 * - [USER_DATA]: `filesDir/` — 用户创作与个人数据，严禁被清理工具自动删除。
 * - [MODELS]: `noBackupFilesDir/models/` — 端侧模型权重与编译期推理缓存；不进云备份、不被 `installd` 当缓存误杀，可在空间管理中按项卸载。
 * - [RESOURCES]: `noBackupFilesDir/resources/` — 可重新下载的字体、信纸、远端素材与本地状态；不进云备份，可一键清理。
 * - [CACHE]: `cacheDir/` — 可随时重建的临时缓存、TTS 音频缓存、日志与分享暂存；系统低空间可自动回收。
 * - [WORKSPACE]: `getExternalFilesDir(null)/workspace/` — 零权限可读写的 App 私有外部工作区（与 SAF/MediaStore 公共导出配合）。
 */
enum class StorageTier(
    val isClearableByCleaner: Boolean,
) {
    USER_DATA(isClearableByCleaner = false),
    MODELS(isClearableByCleaner = true),
    RESOURCES(isClearableByCleaner = true),
    CACHE(isClearableByCleaner = true),
    WORKSPACE(isClearableByCleaner = false),
}
