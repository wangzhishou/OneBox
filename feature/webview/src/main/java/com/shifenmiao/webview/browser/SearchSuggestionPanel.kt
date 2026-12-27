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
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.interfaces.bookmark.SiteDirectoryEntry
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.webview.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTravelExplore
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.webview.browser.ui.SiteMonogramBadge

@Composable
fun SearchSuggestionPanel(
    query: String,
    currentSearchEngine: SearchEngine,
    allSearchEngines: List<SearchEngine> = SearchEngine.all,
    history: List<HistoryItem>,
    bookmarks: List<BookmarkItem>,
    catalogSites: List<SiteDirectoryEntry> = emptyList(),
    onSearchEngineSelect: (SearchEngine) -> Unit,
    onItemClick: (String) -> Unit,
    onCatalogSiteClick: (SiteDirectoryEntry) -> Unit = { if (it.url.isNotBlank()) onItemClick(it.url) },
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val pagePad = AppTheme.dimens.pageHorizontal

    val (historyItems, bookmarkItems, catalogItems) = remember(query, history, bookmarks, catalogSites) {
        val q = query.trim().lowercase()
        val historyMatches = if (q.isBlank()) {
            history.take(8)
        } else {
            history.filter {
                it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
            }.take(8)
        }
        val bookmarkMatches = if (q.isBlank()) {
            bookmarks.take(4)
        } else {
            bookmarks.filter {
                it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
            }.take(6)
        }
        val bookmarkKeys = bookmarkMatches.map { it.url.canonicalHistoryKey() }.toHashSet()
        val catalogMatches = if (q.isBlank()) {
            catalogSites
                .filter { it.url.isBlank() || it.url.canonicalHistoryKey() !in bookmarkKeys }
                .take(4)
        } else {
            catalogSites.filter { site ->
                (site.url.isBlank() || site.url.canonicalHistoryKey() !in bookmarkKeys) &&
                    (
                        site.title.lowercase().contains(q) ||
                            site.description.lowercase().contains(q) ||
                            site.url.lowercase().contains(q) ||
                            site.categoryName.lowercase().contains(q)
                        )
            }.take(6)
        }
        Triple(historyMatches, bookmarkMatches, catalogMatches)
    }

    val trimmedQuery = query.trim()
    val looksLikeUrl = remember(trimmedQuery) {
        trimmedQuery.isNotBlank() &&
            (trimmedQuery.contains("://") || (trimmedQuery.contains(".") && !trimmedQuery.contains(" ")))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .focusProperties { canFocus = false }
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.TopCenter,
    ) {
        GlassSurface(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(horizontal = pagePad, vertical = 10.dp),
            shape = ThemeCorners(22.dp),
            style = GlassStyle.Dense,
            color = scheme.surfaceContainer,
            borderWidth = 0.dp,
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // 快捷搜索引擎切换行（直接原地切换，不必绕道设置）
                item(key = "engine_switcher", contentType = "engine_switcher") {
                    FlexBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        config = {
                            wrap(FlexWrap.Wrap)
                            rowGap(8.dp)
                            columnGap(8.dp)
                        },
                    ) {
                        allSearchEngines.forEach { engine ->
                            val selected = engine.name == currentSearchEngine.name
                            GlassFilterChip(
                                selected = selected,
                                onClick = { onSearchEngineSelect(engine) },
                                label = {
                                    Text(
                                        text = engine.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                }

                // 直接搜索 / 直达网址首条动作
                if (trimmedQuery.isNotBlank() && trimmedQuery != "about:blank") {
                    item(key = "direct_action", contentType = "direct_action") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .clip(ThemeCorners(14.dp))
                                .focusProperties { canFocus = false }
                                .clickable { onItemClick(trimmedQuery) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GlassSurface(
                                modifier = Modifier.size(36.dp),
                                shape = ThemeCorners(12.dp),
                                style = GlassStyle.Thick,
                                color = scheme.primaryContainer,
                                borderWidth = 0.dp,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (looksLikeUrl) Icons.Outlined.LineTravelExplore else Icons.Outlined.LineSearch,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = scheme.onPrimaryContainer,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = trimmedQuery,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (looksLikeUrl) {
                                        stringResource(R.string.browser_visit_url)
                                    } else {
                                        stringResource(R.string.browser_search_with_engine, currentSearchEngine.name)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onPrimaryContainer,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                if (bookmarkItems.isNotEmpty()) {
                    item(key = "section_bookmarks", contentType = "section") {
                        SectionLabel(
                            icon = Icons.Outlined.LineBookmark,
                            text = stringResource(R.string.browser_bookmarks),
                        )
                    }
                    items(
                        items = bookmarkItems,
                        key = { "bm_${it.id}" },
                        contentType = { "suggestion_row" },
                    ) { item ->
                        SuggestionItemRow(
                            url = item.url,
                            faviconUrl = item.favicon,
                            title = item.title.ifEmpty { item.url },
                            subtitle = item.url.extractDisplayHost().ifBlank { item.url },
                            fullUrl = item.url,
                            onClick = { onItemClick(item.url) },
                        )
                    }
                }

                if (catalogItems.isNotEmpty()) {
                    item(key = "section_catalog", contentType = "section") {
                        SectionLabel(
                            icon = Icons.Outlined.LineTravelExplore,
                            text = stringResource(R.string.browser_site_directory),
                        )
                    }
                    items(
                        items = catalogItems,
                        key = { "cat_${it.itemId}" },
                        contentType = { "suggestion_row" },
                    ) { site ->
                        val host = site.url.extractDisplayHost()
                        val subtitle = listOfNotNull(
                            site.categoryName.takeIf { it.isNotBlank() },
                            site.description.takeIf { it.isNotBlank() } ?: host.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        SuggestionItemRow(
                            url = site.url,
                            faviconUrl = site.url.toFaviconUrl(),
                            iconName = site.iconName,
                            title = site.title.ifEmpty { site.url },
                            subtitle = subtitle.ifBlank { site.url },
                            fullUrl = site.url,
                            onClick = { onCatalogSiteClick(site) },
                        )
                    }
                }

                if (historyItems.isNotEmpty()) {
                    item(key = "section_history", contentType = "section") {
                        SectionLabel(
                            icon = Icons.Outlined.LineHistory,
                            text = stringResource(
                                if (trimmedQuery.isBlank()) R.string.browser_history_records else R.string.browser_history
                            ),
                        )
                    }
                    items(
                        items = historyItems,
                        key = { "hi_${it.id}" },
                        contentType = { "suggestion_row" },
                    ) { item ->
                        SuggestionItemRow(
                            url = item.url,
                            faviconUrl = item.favicon,
                            title = item.title.ifEmpty { item.url },
                            subtitle = item.url.extractDisplayHost().ifBlank { item.url },
                            fullUrl = item.url,
                            onClick = { onItemClick(item.url) },
                        )
                    }
                }

                if (bookmarkItems.isEmpty() && catalogItems.isEmpty() && historyItems.isEmpty() && trimmedQuery.isBlank()) {
                    item(key = "empty_hint", contentType = "empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.browser_no_matches),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = scheme.onSurfaceVariant,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SuggestionItemRow(
    url: String,
    faviconUrl: String,
    title: String,
    subtitle: String,
    fullUrl: String,
    onClick: () -> Unit,
    iconName: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(ThemeCorners(14.dp))
            .focusProperties { canFocus = false }
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SiteMonogramBadge(
            url = url,
            faviconUrl = faviconUrl,
            title = title,
            iconName = iconName,
            containerSize = 36.dp,
            iconSize = 18.dp,
            cornerRadius = 11.dp,
            style = GlassStyle.Thin,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (fullUrl.isNotBlank()) {
            GlassIconButton(
                onClick = { Clipboard.copy(fullUrl) },
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineCopy,
                    contentDescription = stringResource(R.string.browser_copy_link),
                    modifier = Modifier.size(18.dp),
                    tint = scheme.onSurfaceVariant,
                )
            }
        }
    }
}
