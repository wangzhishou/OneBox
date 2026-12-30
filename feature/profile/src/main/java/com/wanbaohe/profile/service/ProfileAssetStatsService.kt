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
 */

package com.wanbaohe.profile.service

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.activity.repository.ActivityLogRepository
import com.t8rin.imagetoolbox.core.data.workspace.AppWorkspaceResolver
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * 个人中心资产统计 Service：
 * - 收口数据库读取逻辑，避免 ProfileScreen UI 层直接触碰 DAO；
 * - 收藏计数与 `FavoritesHubComponent` 共享同一可见性过滤口径（渠道白名单 + 隐藏条目过滤），
 *   确保个人中心卡片数字与进入「我的收藏」后的条目总数严格一致。
 */
@Singleton
class ProfileAssetStatsService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val workspace: Lazy<AppWorkspaceResolver>,
    private val dispatchers: DispatchersHolder,
    private val appDatabase: AppDatabase,
    private val activityLogRepository: ActivityLogRepository,
) {
    data class FolderSummary(val uri: Uri?, val count: Int?)

    /** 同一个可读目录用于计数与导航。SAF 只查询 ID，不读取子项元数据。 */
    suspend fun folderSummary(): FolderSummary = withContext(dispatchers.ioDispatcher) {
        try {
            val resolver = workspace.get()
            val folder = resolver.defaultWorkspaceInfo()
            val uri = folder.uri.toUri()
            // 只有完整访问权限下，File.list() 才能区分空目录和被系统隐藏的内容。
            val isDocument = folder.isSafTree && DocumentsContract.isDocumentUri(context, uri)
            if (!folder.isSafTree || !resolver.hasPersistedSafPermission(uri, requireWrite = false)) {
                // 授权过期时，仅系统本地目录可回落至同一路径。
                val local = uri.scheme == "file" || uri.scheme == null ||
                    (!isDocument && uri.authority == "com.android.externalstorage.documents")
                val path = folder.filePath
                if (!local || path == null) return@withContext FolderSummary(null, null)
                val directory = File(path)
                val canList = resolver.hasAllFilesAccess() || resolver.isAppOwnedPath(directory)
                val count = if (canList) directory.list()?.size else null
                return@withContext FolderSummary(Uri.fromFile(directory), count)
            }
            val id = if (isDocument) DocumentsContract.getDocumentId(uri) else DocumentsContract.getTreeDocumentId(uri)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(uri, id)
            val count = context.contentResolver.query(
                children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null,
            )?.use { it.count }
            FolderSummary(uri.takeIf { count != null }, count)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            FolderSummary(null, null)
        }
    }

    fun observeVisibleFavoritedCount(): Flow<Int> =
        appDatabase.itemEntityDao().getFavoritedItems()
            .map { items ->
                items.count { entry ->
                    BaseUtils.isShowByIdString(entry.item.miniProgramId) &&
                        !BaseUtils.isHiddenId(entry.item.id)
                }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    fun observeRecentActivityCount(): Flow<Int> =
        activityLogRepository.observeCount()
            .distinctUntilChanged()
}
