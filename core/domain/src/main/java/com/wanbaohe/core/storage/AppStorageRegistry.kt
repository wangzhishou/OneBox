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

import java.io.File

/**
 * OneBox 全应用文件目录单一权威入口。
 *
 * 规范：
 * - 新增或改造存储路径必须先在 [StorageDirectory] 登记，再通过本接口获取 [File]。
 * - [dir] / [file] 仅做纯路径解析与按需建目录，绝不执行同步磁盘迁移，可安全在任意线程调用。
 * - 需要迁移旧目录的 IO 入口应调用挂起方法 [prepare]（在 `ioDispatcher` 上原子迁移）。
 * - 同步只读查询在迁移完成前可使用 [resolveExistingFile] 做零拷贝只读回退。
 * - [clear] / [clearTier] 内置安全护栏：拒绝清理 [StorageTier.USER_DATA] 与 [StorageTier.WORKSPACE]。
 */
interface AppStorageRegistry {

    /** 纯路径解析：获取指定逻辑目录对应的物理 [File]，不触发旧目录迁移。 */
    fun dir(directory: StorageDirectory, createIfMissing: Boolean = true): File

    /** 纯路径解析：获取指定逻辑目录下的子文件或子目录句柄，不触发旧目录迁移。 */
    fun file(directory: StorageDirectory, child: String, createParent: Boolean = true): File =
        File(dir(directory, createIfMissing = createParent), child)

    /**
     * 在 IO 线程准备指定逻辑目录：若登记了旧目录且尚未迁移完成，
     * 先执行一次性原子迁移（`renameTo` 优先，失败时经临时文件校验后转正），再返回目标目录。
     */
    suspend fun prepare(directory: StorageDirectory, createIfMissing: Boolean = true): File

    /**
     * 同步只读回退查找：优先检查新目录中的 [relativeChild]，若不存在再只读检查登记的旧目录。
     * 不做任何复制、移动或删除，供迁移尚未完成时的同步只读状态判断使用。
     */
    fun resolveExistingFile(directory: StorageDirectory, relativeChild: String): File?

    /** 返回应纳入应用内备份的用户目录相对路径（相对于 `filesDir`）。 */
    fun userBackupRelativeDirs(): List<String> = StorageDirectory.userBackupRelativeDirs()

    /** 在 IO 线程统计所有已注册目录的占用体积与文件数。 */
    suspend fun measureUsage(): StorageUsageBreakdown

    /**
     * 清空指定逻辑目录并返回释放的字节数。
     * 安全护栏：对 `isClearableByCleaner == false` 的分区直接返回 `0L`。
     */
    suspend fun clear(directory: StorageDirectory): Long

    /**
     * 清空指定分区下所有目录并返回释放的总字节数。
     * 安全护栏：仅允许清理 [StorageTier.CACHE]、[StorageTier.RESOURCES]、[StorageTier.MODELS]。
     */
    suspend fun clearTier(tier: StorageTier): Long
}
