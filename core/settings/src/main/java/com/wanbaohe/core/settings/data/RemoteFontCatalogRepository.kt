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

import android.os.SystemClock
import android.util.Log
import com.t8rin.imagetoolbox.core.settings.domain.model.FontType
import com.wanbaohe.core.settings.domain.FontCatalog
import com.wanbaohe.core.settings.domain.FontCatalogRemoteDataSource
import com.wanbaohe.core.settings.domain.FontCatalogRequest
import com.wanbaohe.core.settings.domain.model.DownloadableFont
import com.wanbaohe.core.settings.domain.model.FontCatalogSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class RemoteFontCatalogRepository @Inject constructor(
    private val remoteDataSource: FontCatalogRemoteDataSource,
    private val cache: FontCatalogCache,
    private val downloader: FontFileDownloader,
) : FontCatalog {

    private val refreshMutex = Mutex()
    private val mutableSnapshots = MutableStateFlow(FontCatalogMapper.builtIn())
    override val snapshots: StateFlow<FontCatalogSnapshot> = mutableSnapshots.asStateFlow()

    private var activeRequest: FontCatalogRequest? = null
    private var lastSuccessfulRequest: FontCatalogRequest? = null
    private var lastSuccessfulAt = 0L

    override suspend fun refreshSnapshot() = refreshMutex.withLock {
        val request = remoteDataSource.currentRequest()
        if (isFresh(request)) return@withLock
        if (activeRequest != request) {
            mutableSnapshots.value = FontCatalogMapper.builtIn()
            activeRequest = request
        }
        cache.read(request)?.let { catalog ->
            mutableSnapshots.value = FontCatalogMapper.remote(catalog)
        }
        runCatching { remoteDataSource.fetch(request) }
            .onSuccess { catalog ->
                cache.write(request, catalog)
                mutableSnapshots.value = FontCatalogMapper.remote(catalog)
                lastSuccessfulRequest = request
                lastSuccessfulAt = SystemClock.elapsedRealtime()
            }
            .onFailure { Log.w("FontCatalog", "refresh failed", it) }
    }

    override fun downloadedFont(font: DownloadableFont): FontType.File? =
        downloader.downloadedFont(font)

    override suspend fun download(
        font: DownloadableFont,
        onProgress: (Float) -> Unit,
    ): Result<FontType.File> = downloader.download(font, onProgress)

    private fun isFresh(request: FontCatalogRequest): Boolean =
        request == lastSuccessfulRequest &&
            SystemClock.elapsedRealtime() - lastSuccessfulAt < REFRESH_INTERVAL_MS

    private companion object {
        const val REFRESH_INTERVAL_MS = 60_000L
    }
}
