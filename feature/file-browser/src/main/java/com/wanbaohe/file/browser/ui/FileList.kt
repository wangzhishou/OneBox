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

package com.wanbaohe.file.browser.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wanbaohe.file.browser.model.FileBrowserViewMode
import com.wanbaohe.file.browser.model.FileItem

/**
 * List of files with lazy loading, scroll-position restoration per directory, and stable keys.
 */
@Composable
fun FileList(
    files: List<FileItem>,
    onItemClick: (FileItem) -> Unit,
    onItemLongClick: ((FileItem) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
    viewMode: FileBrowserViewMode = FileBrowserViewMode.LIST,
    directoryKey: String = "",
    initialScrollPosition: Pair<Int, Int>? = null,
    onSaveScrollPosition: ((String, Int, Int) -> Unit)? = null,
) {
    val highlightedIndex = remember(files) { files.indexOfFirst { it.isHighlighted } }

    when (viewMode) {
        FileBrowserViewMode.LIST -> {
            val listState = rememberLazyListState(
                initialFirstVisibleItemIndex = initialScrollPosition?.first ?: 0,
                initialFirstVisibleItemScrollOffset = initialScrollPosition?.second ?: 0,
            )

            DisposableEffect(directoryKey) {
                onDispose {
                    onSaveScrollPosition?.invoke(
                        directoryKey,
                        listState.firstVisibleItemIndex,
                        listState.firstVisibleItemScrollOffset
                    )
                }
            }

            LaunchedEffect(directoryKey, highlightedIndex) {
                if (highlightedIndex != -1) {
                    listState.animateScrollToItem(highlightedIndex)
                } else if (initialScrollPosition != null) {
                    listState.scrollToItem(initialScrollPosition.first, initialScrollPosition.second)
                }
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                state = listState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = files,
                    key = { it.uri.toString() },
                    contentType = { if (it.isDirectory) "file_dir" else "file_item" }
                ) { file ->
                    FileListItem(
                        item = file,
                        onClick = { onItemClick(file) },
                        onLongClick = if (onItemLongClick != null) ({ onItemLongClick(file) }) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                    )
                }
            }
        }

        FileBrowserViewMode.GRID -> {
            val gridState = rememberLazyGridState(
                initialFirstVisibleItemIndex = initialScrollPosition?.first ?: 0,
                initialFirstVisibleItemScrollOffset = initialScrollPosition?.second ?: 0,
            )

            DisposableEffect(directoryKey) {
                onDispose {
                    onSaveScrollPosition?.invoke(
                        directoryKey,
                        gridState.firstVisibleItemIndex,
                        gridState.firstVisibleItemScrollOffset
                    )
                }
            }

            LaunchedEffect(directoryKey, highlightedIndex) {
                if (highlightedIndex != -1) {
                    gridState.animateScrollToItem(highlightedIndex)
                } else if (initialScrollPosition != null) {
                    gridState.scrollToItem(initialScrollPosition.first, initialScrollPosition.second)
                }
            }

            LazyVerticalGrid(
                modifier = modifier.fillMaxSize(),
                state = gridState,
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = files,
                    key = { it.uri.toString() },
                    contentType = { if (it.isDirectory) "file_grid_dir" else "file_grid_item" }
                ) { file ->
                    FileGridItem(
                        item = file,
                        onClick = { onItemClick(file) },
                        onLongClick = if (onItemLongClick != null) ({ onItemLongClick(file) }) else null,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}
