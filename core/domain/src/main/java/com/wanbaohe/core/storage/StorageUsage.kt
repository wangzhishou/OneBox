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

/** 单个已注册目录的空间占用统计。 */
data class StorageDirectoryUsage(
    val directory: StorageDirectory,
    val bytes: Long,
    val fileCount: Int,
)

/** 全 App 按分区聚合的空间占用快照，可直接供空间管理与清理页展示。 */
data class StorageUsageBreakdown(
    val byTier: Map<StorageTier, Long>,
    val details: List<StorageDirectoryUsage>,
    val totalBytes: Long,
)
