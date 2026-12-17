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

package com.wanbaohe.core.ui.widget.controls.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.settings.domain.model.FontType
import com.t8rin.logger.makeLog
import com.wanbaohe.core.settings.di.FontCatalogEntryPoint
import com.wanbaohe.core.settings.domain.FontCatalog
import com.wanbaohe.core.settings.domain.model.DownloadableFont
import com.wanbaohe.core.settings.domain.model.FontCatalogSnapshot
import com.wanbaohe.core.settings.domain.model.displayName
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal sealed interface FontDownloadUiState {
    data object NotDownloaded : FontDownloadUiState
    data class Downloading(val progress: Float) : FontDownloadUiState
    data class Downloaded(val file: FontType.File) : FontDownloadUiState
}

internal class FontDownloadController(
    val states: Map<String, FontDownloadUiState>,
    val startDownload: (DownloadableFont) -> Unit,
)

@Composable
internal fun rememberFontCatalog(): FontCatalog? {
    val context = LocalContext.current
    return remember {
        runCatching {
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                FontCatalogEntryPoint::class.java
            ).fontCatalog
        }.onFailure { it.makeLog("FontCatalogEntryPoint") }.getOrNull()
    }
}

@Composable
internal fun rememberFontCatalogSnapshot(fontCatalog: FontCatalog?): FontCatalogSnapshot {
    val snapshots = remember(fontCatalog) {
        fontCatalog?.snapshots ?: MutableStateFlow(FontCatalogSnapshot(emptyList(), emptyList()))
    }
    val snapshot by snapshots.collectAsStateWithLifecycle()
    LaunchedEffect(fontCatalog) {
        fontCatalog?.refreshSnapshot()
    }
    return snapshot
}

@Composable
internal fun rememberFontDownloadController(
    fontCatalog: FontCatalog?,
    snapshot: FontCatalogSnapshot,
    onFontDownloaded: (DownloadableFont, FontType.File) -> Unit,
): FontDownloadController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnFontDownloaded by rememberUpdatedState(onFontDownloaded)
    var downloadStates by remember { mutableStateOf<Map<String, FontDownloadUiState>>(emptyMap()) }

    LaunchedEffect(fontCatalog, snapshot.fonts) {
        val catalog = fontCatalog ?: return@LaunchedEffect
        val refreshedStates = withContext(Dispatchers.IO) {
            snapshot.fonts.associate { font ->
                font.id to (
                    fontCatalog.downloadedFont(font)?.let(FontDownloadUiState::Downloaded)
                        ?: FontDownloadUiState.NotDownloaded
                    )
            }
        }
        downloadStates = refreshedStates.mapValues { (id, state) ->
            downloadStates[id] as? FontDownloadUiState.Downloading ?: state
        }
    }

    val startDownload: (DownloadableFont) -> Unit = { font ->
        val catalog = fontCatalog
        if (catalog != null && downloadStates[font.id] !is FontDownloadUiState.Downloading) {
            scope.launch {
                downloadStates = downloadStates + (font.id to FontDownloadUiState.Downloading(0f))
                catalog.download(font) { progress ->
                    downloadStates = downloadStates + (font.id to FontDownloadUiState.Downloading(progress))
                }.onSuccess { file ->
                    downloadStates = downloadStates + (font.id to FontDownloadUiState.Downloaded(file))
                    currentOnFontDownloaded(font, file)
                    AppToastHost.showToast(R.string.font_downloaded)
                }.onFailure { failure ->
                    failure.makeLog("FontDownload")
                    downloadStates = downloadStates + (font.id to FontDownloadUiState.NotDownloaded)
                    AppToastHost.showFailureToast(R.string.font_download_failed)
                }
            }
        }
    }

    return FontDownloadController(downloadStates, startDownload)
}
