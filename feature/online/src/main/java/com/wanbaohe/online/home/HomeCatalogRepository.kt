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

internal data class HomeCatalog(
    val itemCount: Int,
    val sections: List<HomeSection>,
)

internal data class HomeSection(
    val category: Category?,
    val items: List<IndexedValue<ItemWithCategoriesAndStats>>,
) {
    val key = category?.let { "category_${it.id}" } ?: "pinned"
}

internal class HomeCatalogRepository @Inject constructor(
    private val database: AppDatabase,
    private val dispatchers: DispatchersHolder,
) {
    suspend fun resolveResource(item: ItemEntity) =
        ItemResourceResolver.resolve(database, item.id, item.listType)

    fun observe(type: ListItemType): Flow<HomeCatalog> =
        database.itemEntityDao().observeHomeCatalog(type.id)
            .distinctUntilChanged()
            .map { rows ->
                val groups = linkedMapOf<Category?, MutableList<IndexedValue<ItemWithCategoriesAndStats>>>()
                var itemCount = 0
                for (row in rows) {
                    if (!BaseUtils.isShowByIdString(row.item.miniProgramId) ||
                        BaseUtils.isHiddenId(row.item.id)
                    ) continue
                    val item = ItemWithCategoriesAndStats(row.item, row.categories, userState = row.userState)
                    // 同一条目在各分类和置顶组共享全局顺序，菜单的「移到最前」不能按组内位置判断。
                    val entry = IndexedValue(itemCount++, item)
                    if (item.isPinned) groups.getOrPut(null) { mutableListOf() }.add(entry)
                    for (category in row.categories) {
                        groups.getOrPut(category) { mutableListOf() }.add(entry)
                    }
                }
                // 与多列的分类筛选顺序一致：优先按服务端 sort_order 升序（> 0），未配置时回退更新时间倒序。
                val sections = groups.map { (category, items) -> HomeSection(category, items) }
                    .sortedWith(
                        compareBy<HomeSection> { it.category != null }
                            .thenBy { (it.category?.sortOrder ?: 0) <= 0 }
                            .thenBy { it.category?.sortOrder ?: 0 }
                            .thenByDescending { it.category?.updatedAt }
                            .thenBy { it.category?.id }
                    )
                HomeCatalog(itemCount, sections)
            }
            .flowOn(dispatchers.defaultDispatcher)
}
