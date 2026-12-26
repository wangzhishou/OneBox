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

package com.wanbaohe.app.hub.favorites

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.model.ListItemType

/**
 * 收藏分域筛选（自动隐藏空分域；支持 DeepLink `scope=` 参数直达）。
 */
enum class FavoriteScope(
    val slug: String,
    @StringRes val labelRes: Int,
) {
    ALL("all", CoreR.string.ai_history_filter_all),
    TOOL("tool", CoreR.string.home_tab_tools),
    AGENT("agent", CoreR.string.type_agent),
    PROMPT("prompt", CoreR.string.type_prompt),
    WEB("web", CoreR.string.home_tab_web_title),
    NOTE("note", CoreR.string.item_note_title),
    OTHER("other", CoreR.string.hub_favorites_scope_other),
    CREATED("created", CoreR.string.hub_favorites_scope_created),
    ;

    fun matchesCatalogItem(entry: ItemWithCategoriesAndStats): Boolean = when (this) {
        ALL -> true
        TOOL -> entry.item.listType == ListItemType.NORMAL.id
        AGENT -> entry.item.listType == ListItemType.AGENT.id
        PROMPT -> entry.item.listType == ListItemType.PROMPT.id
        WEB -> entry.item.listType == ListItemType.HTML.id
        NOTE -> entry.item.listType == ListItemType.NOTE.id
        OTHER -> entry.item.listType !in KNOWN_PRIMARY_TYPES
        CREATED -> entry.userState?.canEdit == true
    }

    companion object {
        private val KNOWN_PRIMARY_TYPES = setOf(
            ListItemType.NORMAL.id,
            ListItemType.AGENT.id,
            ListItemType.PROMPT.id,
            ListItemType.HTML.id,
            ListItemType.NOTE.id,
        )

        fun fromSlug(raw: String?): FavoriteScope {
            if (raw.isNullOrBlank()) return ALL
            val normalized = raw.trim().lowercase()
            return entries.firstOrNull { it.slug == normalized } ?: ALL
        }
    }
}

enum class FavoriteSortOrder(@StringRes val labelRes: Int) {
    RECENT(CoreR.string.hub_favorites_sort_recent),
    MOST_USED(CoreR.string.hub_favorites_sort_usage),
}

@Immutable
data class UndoUnfavoriteNotice(
    val itemId: Int,
    val title: String,
    val originalUpdatedAt: Long,
)

@Immutable
data class FavoritesHubUiState(
    val isLoaded: Boolean = false,
    val selectedScope: FavoriteScope = FavoriteScope.ALL,
    val sortOrder: FavoriteSortOrder = FavoriteSortOrder.RECENT,
    val searchQuery: String = "",
    val availableScopes: List<FavoriteScope> = listOf(FavoriteScope.ALL),
    val scopeCounts: Map<FavoriteScope, Int> = emptyMap(),
    val pinnedItems: List<ItemWithCategoriesAndStats> = emptyList(),
    val regularItems: List<ItemWithCategoriesAndStats> = emptyList(),
    val totalFavoritedCount: Int = 0,
    val totalCreatedCount: Int = 0,
    val undoNotice: UndoUnfavoriteNotice? = null,
) {
    val isEmptyInCurrentScope: Boolean
        get() = pinnedItems.isEmpty() && regularItems.isEmpty()
}
