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

package com.shifenmiao.common.di

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.shifenmiao.common.ai.report.AiContentReportRepository
import com.shifenmiao.common.ai.report.AiContentReportRepositoryImpl
import com.shifenmiao.common.blog.BlogRepository
import com.shifenmiao.common.blog.BlogRepositoryImpl
import com.shifenmiao.common.recent.RecentAccessRepository
import com.shifenmiao.common.sync.ItemSyncManager
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.model.datasource.DataItemRemoteDataSource
import com.t8rin.imagetoolbox.core.domain.content.ContentTypeResolver
import com.t8rin.imagetoolbox.core.domain.content.DefaultContentTypeResolver
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.content.ContentRouter
import com.wanbaohe.core.ui.utils.content.DefaultContentRouter
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object CommonModule {

    @Provides
    @Singleton
    fun provideContentTypeResolver(): ContentTypeResolver = DefaultContentTypeResolver()

    @Provides
    @Singleton
    fun provideContentRouter(
        contentTypeResolver: ContentTypeResolver,
        recentAccessRepository: RecentAccessRepository,
        dispatchersHolder: DispatchersHolder,
    ): ContentRouter {
        val recordScope = CoroutineScope(SupervisorJob() + dispatchersHolder.ioDispatcher)
        return DefaultContentRouter(
            contentTypeResolver = contentTypeResolver,
            onFileOpened = { uri, context ->
                val appContext = context.applicationContext
                recordScope.launch {
                    runCatching {
                        val displayName = resolveDisplayName(uri, appContext)
                        val pathHint = resolvePathHint(uri)
                        recentAccessRepository.recordAccess(
                            uri = uri.toString(),
                            displayName = displayName,
                            accessType = RecentAccessRepository.TYPE_FILE,
                            pathHint = pathHint,
                        )
                    }
                }
            },
        )
    }

    private fun resolveDisplayName(uri: Uri, context: Context): String {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            uri.path?.let { File(it).name }?.takeIf { it.isNotBlank() }?.let { return it }
        }
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        val decoded = Uri.decode(uri.lastPathSegment.orEmpty())
        return decoded
            .substringAfterLast('/')
            .substringAfterLast(':')
            .ifBlank { uri.toString() }
    }

    private fun resolvePathHint(uri: Uri): String? {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            return uri.path?.let { File(it).parent }?.takeIf { it.isNotBlank() }
        }
        val decoded = Uri.decode(uri.lastPathSegment.orEmpty())
        val afterColon = if (':' in decoded) decoded.substringAfter(':') else decoded
        val parent = afterColon.substringBeforeLast('/', "")
        return parent.takeIf { it.isNotBlank() }
    }

    @Provides
    @Singleton
    fun provideItemSyncManager(
        appDatabase: AppDatabase,
        remoteDataSource: DataItemRemoteDataSource,
        dispatchersHolder: DispatchersHolder,
    ): ItemSyncManager {
        return ItemSyncManager(
            appDatabase = appDatabase,
            remoteDataSource = remoteDataSource,
            dispatchersHolder = dispatchersHolder,
        )
    }

    @Provides
    @Singleton
    fun provideBlogRepository(
        impl: BlogRepositoryImpl
    ): BlogRepository = impl

    @Provides
    @Singleton
    fun provideAiContentReportRepository(
        impl: AiContentReportRepositoryImpl
    ): AiContentReportRepository = impl
}
