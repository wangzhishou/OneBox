package com.wanbaohe.online.home

import com.shifenmiao.common.handle.ItemResourceResolver
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.item.entity.Category
import com.shifenmiao.database.item.entity.ItemEntity
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.model.ListItemType
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

internal data class HomeSection(
    val category: Category?,
    val items: List<ItemWithCategoriesAndStats>,
) {
    // 置顶项只在最前面的独立分组出现，取消置顶后回到原分类。
    val key = category?.let { "category_${it.id}" } ?: "pinned"
}

// Room 关联无序，跨语言用共享的 documentId 选主分类，和多列卡片的标签保持一致。
private val primaryOrder = compareBy<Category>({ it.documentId == null }, { it.documentId }, { it.id })

internal fun ItemWithCategoriesAndStats.primaryCategory() = categories.minWithOrNull(primaryOrder)

internal class HomeCatalogRepository @Inject constructor(
    private val database: AppDatabase,
    private val dispatchers: DispatchersHolder,
) {
    suspend fun resolveResource(item: ItemEntity) =
        ItemResourceResolver.resolve(database, item.id, item.listType)

    fun sections(type: ListItemType): Flow<List<HomeSection>> =
        database.itemEntityDao().observeHomeCatalog(type.id)
            .distinctUntilChanged()
            .map { rows ->
                val groups = linkedMapOf<Category?, MutableList<ItemWithCategoriesAndStats>>()
                for (row in rows) {
                    if (!BaseUtils.isShowByIdString(row.item.miniProgramId) ||
                        BaseUtils.isHiddenId(row.item.id)
                    ) continue
                    val item = ItemWithCategoriesAndStats(row.item, row.categories, userState = row.userState)
                    val category = if (item.isPinned) null else item.primaryCategory() ?: continue
                    groups.getOrPut(category) { mutableListOf() }.add(item)
                }
                // 与多列的分类筛选顺序一致，组内沿用查询的置顶时间、推荐和更新时间顺序。
                groups.map { (category, items) -> HomeSection(category, items) }
                    .sortedWith(
                        compareBy<HomeSection> { it.category != null }
                            .thenByDescending { it.category?.updatedAt }
                            .thenBy { it.category?.id }
                    )
            }
            .flowOn(dispatchers.defaultDispatcher)
}
