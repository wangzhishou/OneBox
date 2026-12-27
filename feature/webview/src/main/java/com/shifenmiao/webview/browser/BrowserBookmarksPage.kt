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

package com.shifenmiao.webview.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.category.CategoryManagementDialog
import com.shifenmiao.common.components.category.ManageableItem
import com.shifenmiao.interfaces.bookmark.SiteDirectoryEntry
import com.shifenmiao.model.Source
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.webview.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmarkBorder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTravelExplore
import com.wanbaohe.base.ui.ClearHistoryConfirmDialog
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.webview.browser.ui.SiteMonogramBadge
import java.util.Calendar

private data class BookmarkFolderItem(
    val folder: BookmarkFolder
) : ManageableItem {
    override val id: Int get() = folder.id.toIntOrNull() ?: folder.id.hashCode()
    override val name: String get() = folder.name
    override val order: Int get() = folder.order
    override val canEdit: Boolean? get() = folder.canEdit
    override val source: Source get() = if (folder.isLocal) Source.LOCAL else Source.REMOTE
}

@Composable
fun BrowserBookmarksPage(
    component: BrowserComponent,
    isWideLayout: Boolean = false,
    compactSidebar: Boolean = false,
    initialSegment: Int = 0,
    isTabHost: Boolean = false,
    onNavigateFinished: () -> Unit = { component.selectPage(BrowserState.BrowserPage.Home) },
    modifier: Modifier = Modifier,
) {
    val state by component.state.collectAsState()
    val scheme = MaterialTheme.colorScheme
    var selectedSegment by remember(initialSegment) { mutableIntStateOf(initialSegment.coerceIn(0, 2)) }
    var showFolderManager by remember { mutableStateOf(false) }
    val showClearHistoryDialog = remember { mutableStateOf(false) }
    val filterState = rememberTextFieldState()
    val filterQuery = filterState.text.toString().trim().lowercase()
    val pagePad = if (compactSidebar) 12.dp else AppTheme.dimens.pageHorizontal

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (!isTabHost && !isWideLayout && !compactSidebar) Modifier.navigationBarsPadding() else Modifier),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (compactSidebar) 360.dp else 760.dp)
                .fillMaxSize()
                .padding(horizontal = pagePad)
                .padding(
                    top = 12.dp,
                    bottom = if (isTabHost && !isWideLayout && !compactSidebar) {
                        24.dp
                    } else {
                        12.dp
                    },
                ),
        ) {
            if (!compactSidebar) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.browser_bookmarks_history),
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                    )
                    if (selectedSegment == 0) {
                        GlassIconButton(
                            onClick = { showFolderManager = true },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineFolder,
                                contentDescription = stringResource(R.string.browser_manage_categories),
                                modifier = Modifier.size(20.dp),
                                tint = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // 复用项目共享带弹性滑块的 GlassSegmentedButtonRow（书签 / 首页网址库 / 历史）
            val segmentOptions = listOf(0, 1, 2)
            GlassSegmentedButtonRow(
                options = segmentOptions,
                selectedOption = selectedSegment,
                onOptionSelected = { selectedSegment = it },
                modifier = Modifier.fillMaxWidth(),
                label = { idx ->
                    val labelRes = when (idx) {
                        0 -> R.string.browser_bookmarks
                        1 -> R.string.browser_sites_tab
                        else -> R.string.browser_history
                    }
                    Text(
                        text = stringResource(labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 轻量即时过滤输入胶囊（Compose 1.14 TextFieldState）
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = ThemeCorners(16.dp),
                style = GlassStyle.Regular,
                color = scheme.surfaceContainer,
                borderWidth = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineSearch,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (filterState.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.browser_filter_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            state = filterState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                            cursorBrush = SolidColor(scheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (filterState.text.isNotEmpty()) {
                        GlassIconButton(
                            onClick = { filterState.edit { replace(0, length, "") } },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineClear,
                                contentDescription = stringResource(R.string.browser_clear),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (selectedSegment) {
                0 -> BookmarksList(
                    state = state,
                    query = filterQuery,
                    onClick = { url ->
                        component.loadUrl(url)
                        onNavigateFinished()
                    },
                    onDelete = { component.removeBookmark(it) },
                )
                1 -> CatalogSitesList(
                    sites = state.catalogSites,
                    bookmarkedUrls = remember(state.bookmarks) {
                        state.bookmarks.map { it.url.canonicalHistoryKey() }.toHashSet()
                    },
                    query = filterQuery,
                    onOpenSite = { entry ->
                        component.openCatalogSite(entry)
                        onNavigateFinished()
                    },
                    onToggleBookmark = { entry ->
                        val key = entry.url.canonicalHistoryKey()
                        val existing = state.bookmarks.firstOrNull { it.url.canonicalHistoryKey() == key }
                        if (existing != null) {
                            component.removeBookmark(existing.id)
                        } else if (entry.url.isNotBlank()) {
                            component.addBookmark(entry.url, entry.title)
                        }
                    },
                )
                else -> HistoryList(
                    history = state.history,
                    query = filterQuery,
                    onClick = { url ->
                        component.loadUrl(url)
                        onNavigateFinished()
                    },
                    onDelete = { component.removeHistoryItem(it) },
                    onClearAll = { showClearHistoryDialog.value = true },
                )
            }
        }
    }

    if (showFolderManager) {
        CategoryManagementDialog(
            items = state.bookmarkFolders.map { BookmarkFolderItem(it) },
            title = stringResource(R.string.browser_manage_bookmark_folders),
            onDismiss = { showFolderManager = false },
            onAdd = { name -> component.addBookmarkFolder(name) },
            onDelete = { item -> component.deleteBookmarkFolder(item.folder.id) },
            onRename = { item, newName -> component.renameBookmarkFolder(item.folder.id, newName) },
            onReorder = { },
        )
    }

    ClearHistoryConfirmDialog(
        showDialog = showClearHistoryDialog,
        onConfirm = component::clearHistory,
    )
}

@Composable
private fun BookmarksList(
    state: BrowserState,
    query: String,
    onClick: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val uncategorizedLabel = stringResource(R.string.browser_uncategorized)
    val filtered = remember(state.bookmarks, query) {
        if (query.isBlank()) {
            state.bookmarks
        } else {
            state.bookmarks.filter {
                it.title.lowercase().contains(query) || it.url.lowercase().contains(query)
            }
        }
    }

    if (filtered.isEmpty()) {
        EmptyStateView(
            icon = Icons.Outlined.LineBookmark,
            title = stringResource(if (query.isBlank()) R.string.browser_no_bookmarks else R.string.browser_no_matches),
            subtitle = if (query.isBlank()) stringResource(R.string.browser_no_bookmarks_hint) else null,
        )
    } else {
        val grouped = remember(filtered, state.bookmarkFolders, uncategorizedLabel) {
            filtered.groupBy { item ->
                state.folderName(item.folderId).ifEmpty { uncategorizedLabel }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            grouped.forEach { (folder, items) ->
                item(key = "bm_hdr_$folder", contentType = "header") {
                    Text(
                        text = folder,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
                items(
                    items = items,
                    key = { it.id },
                    contentType = { "bookmark_row" },
                ) { bookmark ->
                    BookmarkItemRow(
                        item = bookmark,
                        onClick = { onClick(bookmark.url) },
                        onDelete = { onDelete(bookmark.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogSitesList(
    sites: List<SiteDirectoryEntry>,
    bookmarkedUrls: Set<String>,
    query: String,
    onOpenSite: (SiteDirectoryEntry) -> Unit,
    onToggleBookmark: (SiteDirectoryEntry) -> Unit,
) {
    val uncategorizedLabel = stringResource(R.string.browser_uncategorized)
    val filtered = remember(sites, query) {
        if (query.isBlank()) {
            sites
        } else {
            sites.filter { site ->
                site.title.lowercase().contains(query) ||
                    site.description.lowercase().contains(query) ||
                    site.url.lowercase().contains(query) ||
                    site.categoryName.lowercase().contains(query)
            }
        }
    }

    if (filtered.isEmpty()) {
        EmptyStateView(
            icon = Icons.Outlined.LineTravelExplore,
            title = stringResource(if (query.isBlank()) R.string.browser_no_catalog_sites else R.string.browser_no_matches),
        )
    } else {
        val grouped = remember(filtered, uncategorizedLabel) {
            filtered.groupBy { it.categoryName.ifBlank { uncategorizedLabel } }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            grouped.forEach { (category, entries) ->
                item(key = "cat_hdr_$category", contentType = "header") {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
                items(
                    items = entries,
                    key = { "site_${it.itemId}" },
                    contentType = { "catalog_site_row" },
                ) { site ->
                    val isSaved = site.url.isNotBlank() && site.url.canonicalHistoryKey() in bookmarkedUrls
                    CatalogSiteItemRow(
                        entry = site,
                        isBookmarked = isSaved,
                        onClick = { onOpenSite(site) },
                        onToggleBookmark = { onToggleBookmark(site) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogSiteItemRow(
    entry: SiteDirectoryEntry,
    isBookmarked: Boolean,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val subtitle = entry.description.ifBlank { entry.url.extractDisplayHost().ifBlank { entry.url } }
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThemeCorners(16.dp))
            .clickable(onClick = onClick),
        shape = ThemeCorners(16.dp),
        style = GlassStyle.Regular,
        color = scheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SiteMonogramBadge(
                url = entry.url,
                faviconUrl = entry.url.toFaviconUrl(),
                title = entry.title,
                iconName = entry.iconName,
                containerSize = 38.dp,
                iconSize = 18.dp,
                cornerRadius = 12.dp,
                style = GlassStyle.Thin,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (entry.url.isNotBlank()) {
                GlassIconButton(onClick = onToggleBookmark, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Outlined.LineBookmark else Icons.Outlined.LineBookmarkBorder,
                        contentDescription = stringResource(
                            if (isBookmarked) R.string.browser_remove_bookmark else R.string.browser_add_bookmark
                        ),
                        modifier = Modifier.size(18.dp),
                        tint = if (isBookmarked) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryList(
    history: List<HistoryItem>,
    query: String,
    onClick: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    val todayLabel = stringResource(R.string.browser_history_today)
    val yesterdayLabel = stringResource(R.string.browser_history_yesterday)
    val earlierLabel = stringResource(R.string.browser_history_earlier)

    val filtered = remember(history, query) {
        if (query.isBlank()) {
            history
        } else {
            history.filter {
                it.title.lowercase().contains(query) || it.url.lowercase().contains(query)
            }
        }
    }

    if (filtered.isEmpty()) {
        EmptyStateView(
            icon = Icons.Outlined.LineHistory,
            title = stringResource(if (query.isBlank()) R.string.browser_no_history else R.string.browser_no_matches),
        )
    } else {
        val grouped = remember(filtered, todayLabel, yesterdayLabel, earlierLabel) {
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val startOfToday = cal.timeInMillis
            val startOfYesterday = startOfToday - 86_400_000L

            filtered.groupBy { item ->
                when {
                    item.timestamp >= startOfToday -> todayLabel
                    item.timestamp >= startOfYesterday -> yesterdayLabel
                    else -> earlierLabel
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            grouped.forEach { (bucket, entries) ->
                item(key = "hi_hdr_$bucket", contentType = "header") {
                    Text(
                        text = bucket,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
                items(
                    items = entries,
                    key = { it.id },
                    contentType = { "history_row" },
                ) { item ->
                    HistoryItemRow(
                        item = item,
                        onClick = { onClick(item.url) },
                        onDelete = { onDelete(item.id) },
                    )
                }
            }
            item(key = "clear_history_btn", contentType = "footer") {
                Spacer(modifier = Modifier.height(8.dp))
                GlassTonalButton(
                    onClick = onClearAll,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineDeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.browser_clear_history))
                }
            }
        }
    }
}

@Composable
private fun BookmarkItemRow(
    item: BookmarkItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThemeCorners(16.dp))
            .clickable(onClick = onClick),
        shape = ThemeCorners(16.dp),
        style = GlassStyle.Regular,
        color = scheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SiteMonogramBadge(
                url = item.url,
                faviconUrl = item.favicon,
                title = item.title,
                containerSize = 38.dp,
                iconSize = 18.dp,
                cornerRadius = 12.dp,
                style = GlassStyle.Thin,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title.ifEmpty { item.url },
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.url.extractDisplayHost().ifBlank { item.url },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GlassIconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Outlined.LineDeleteOutline,
                    contentDescription = stringResource(R.string.browser_delete),
                    modifier = Modifier.size(18.dp),
                    tint = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HistoryItemRow(
    item: HistoryItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThemeCorners(16.dp))
            .clickable(onClick = onClick),
        shape = ThemeCorners(16.dp),
        style = GlassStyle.Thin,
        color = scheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SiteMonogramBadge(
                url = item.url,
                faviconUrl = item.favicon,
                title = item.title,
                containerSize = 34.dp,
                iconSize = 16.dp,
                cornerRadius = 10.dp,
                style = GlassStyle.Thin,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title.ifEmpty { item.url },
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.url.extractDisplayHost().ifBlank { item.url },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GlassIconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.Outlined.LineClose,
                    contentDescription = stringResource(R.string.browser_delete),
                    modifier = Modifier.size(18.dp),
                    tint = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyStateView(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}
