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

package com.shifenmiao.online.ui

import com.wanbaohe.base.ui.card.TonalCardPalette
import com.shifenmiao.common.components.CompactItem
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenuItem
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wanbaohe.base.ui.card.CardAction
import com.wanbaohe.base.ui.card.GenericTonalCard
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.base.ui.card.TonalCardVisualVariant
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.components.OperateBar
import com.shifenmiao.common.handle.ItemScreenResolver
import com.shifenmiao.core.R
import com.shifenmiao.database.item.entity.Category
import com.shifenmiao.database.item.entity.ItemWithCategoriesAndStats
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.model.ListItemType
import com.shifenmiao.online.component.ItemListComponent
import com.shifenmiao.storage.AppSharedStorage
import com.shifenmiao.base.provider.LocalDataDraftHelper
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.ContextUtils.createScreenShortcut
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.PushPin
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUnlock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRemove
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavoriteFilled
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddToHome
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLaunchEntry
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVerticalAlignTop

@Composable
fun VerticalStaggeredCard(
    itemListComponent: ItemListComponent,
    itemWithStats: ItemWithCategoriesAndStats,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onDeleteRequest: ((itemId: Int, itemTitle: String) -> Unit)? = null,
    onCategoryClick: ((categoryId: Int?) -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.large,
    index: Int = 0,
    maxTitleLines: Int = 2,
    commentCount: Int? = null,
    onCommentClick: (() -> Unit)? = null,
    // 搜索结果场景传入搜索词, 对标题/描述做高亮; 默认 null 时渲染与列表页完全一致
    highlightKeyword: String? = null,
    useHomeColorCycle: Boolean = false,
) {
    val item = itemWithStats.item
    val title = remember(item.title) { item.title }
    val scope = rememberCoroutineScope()
    // 紧凑布局仅在打开长按菜单时解析操作、快捷方式和本地化标签。
    @Composable
    fun cardActions(resolvedPalette: TonalCardPalette): List<CardAction> {
        val isFavorited = itemWithStats.isFavorited
        val isPinned = itemWithStats.isPinned
        val requiresAuth = itemWithStats.requiresAuth
        val canEdit = itemWithStats.userState?.canEdit == true
        val onNavigator = LocalOnNavigate.current
        val dataDraftHelper = LocalDataDraftHelper.current
        val context = LocalContext.current
        val favoriteLabel = stringResource(R.string.favorite)
        val unpinLabel = stringResource(R.string.unpin)
        val bringToTopLabel = stringResource(R.string.bring_to_top)
        val pinLabel = stringResource(R.string.pin)
        val editLabel = stringResource(R.string.edit)
        val deleteLabel = stringResource(R.string.delete)
        val addToHomeScreenLabel = stringResource(R.string.add_to_home_screen)
        val lockLabel = stringResource(R.string.item_action_lock)
        val unlockLabel = stringResource(R.string.item_action_unlock)
        val startEntryLabel = stringResource(R.string.item_action_start_entry)

        return remember(
            item,
            index,
            title,
            isFavorited,
            isPinned,
            requiresAuth,
            canEdit,
            favoriteLabel,
            unpinLabel,
            bringToTopLabel,
            pinLabel,
            editLabel,
            deleteLabel,
            addToHomeScreenLabel,
            lockLabel,
            unlockLabel,
            startEntryLabel,
            itemListComponent,
            dataDraftHelper,
            onNavigator,
            onDeleteRequest,
            scope,
            context,
            resolvedPalette.iconContentColor,
            resolvedPalette.iconContainerColor,
        ) {
            buildList {
                add(
                    CardAction(
                        icon = if (isFavorited) com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavoriteFilled else com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite,
                        contentDescription = favoriteLabel,
                        onClick = {
                            itemListComponent.setFavorite(item)
                        }
                    )
                )

                if (isPinned) {
                    add(
                        CardAction(
                            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineRemove,
                            contentDescription = unpinLabel,
                            onClick = {
                                itemListComponent.togglePin(item.id, true)
                            }
                        )
                    )

                    if (index > 0) {
                        add(
                            CardAction(
                                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVerticalAlignTop,
                                contentDescription = bringToTopLabel,
                                onClick = {
                                    itemListComponent.bringToTop(item.id)
                                }
                            )
                        )
                    }
                } else {
                    add(
                        CardAction(
                            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.PushPin,
                            contentDescription = pinLabel,
                            onClick = {
                                itemListComponent.togglePin(item.id, false)
                            }
                        )
                    )
                }

                add(
                    CardAction(
                        // 图标表达点击动作:未加锁显示闭合锁(点我加锁),已加锁显示打开的锁(点我解锁)
                        icon = if (requiresAuth) com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineUnlock else com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock,
                        contentDescription = if (requiresAuth) unlockLabel else lockLabel,
                        onClick = {
                            // 锁 / 解锁都需先过授权码校验,避免未授权用户篡改安全标记
                            ActionUtils.showAuthCode(
                                source = "item_lock_toggle_${item.id}",
                                onSuccess = {
                                    itemListComponent.toggleRequiresAuth(item.id)
                                },
                            )
                        }
                    )
                )

                if (canEdit) {
                    add(
                        CardAction(
                            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                            contentDescription = editLabel,
                            onClick = {
                                val openEditor: () -> Unit = {
                                    scope.launch {
                                        val resolution = ItemScreenResolver.resolveForEdit(
                                            item = item,
                                            dataDraftHelper = dataDraftHelper
                                        )
                                        val targetScreen = resolution.screen
                                        if (targetScreen != null) {
                                            onNavigator(targetScreen)
                                        } else {
                                            AppToastHost.showToast(
                                                resolution.message
                                                    ?: AppContext.getString(R.string.cannot_edit)
                                            )
                                        }
                                    }
                                }
                                // 加锁 item 进入编辑前同样先过授权码
                                if (requiresAuth) {
                                    ActionUtils.showAuthCode(
                                        source = "item_edit_lock_${item.id}",
                                        onSuccess = openEditor,
                                    )
                                } else {
                                    openEditor()
                                }
                            }
                        )
                    )
                    add(
                        CardAction(
                            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                            contentDescription = deleteLabel,
                            onClick = {
                                // 加锁 item 删除前同样先过授权码,避免被越权删除
                                if (requiresAuth) {
                                    ActionUtils.showAuthCode(
                                        source = "item_delete_lock_${item.id}",
                                        onSuccess = { onDeleteRequest?.invoke(item.id, title) },
                                    )
                                } else {
                                    onDeleteRequest?.invoke(item.id, title)
                                }
                            }
                        )
                    )
                }

                if (ListItemType.NORMAL == ListItemType.fromId(item.listType)) {
                    // 仅「应用」类条目提供:一键设为 App 启动入口,下次冷启动直达
                    item.miniProgramId.toIntOrNull()
                        ?.let { id -> Screen.entries.find { it.id == id } }
                        ?.let { screen ->
                            add(
                                CardAction(
                                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLaunchEntry,
                                    contentDescription = startEntryLabel,
                                    onClick = {
                                        AppSharedStorage.saveStartEntryScreenId(screen.id)
                                        scope.launch {
                                            AppToastHost.showToast(
                                                AppContext.getString(R.string.start_entry_set_toast, title)
                                            )
                                        }
                                    }
                                )
                            )
                        }
                    add(
                        CardAction(
                            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAddToHome,
                            contentDescription = addToHomeScreenLabel,
                            onClick = {
                                // 是否支持 pin shortcut 交给 createScreenShortcut 判断:
                                // 小米/HyperOS 的私有权限会让预检查说谎, 这里提前拦一道只会
                                // 让按钮永远静默。所有失败统一给可见反馈。
                                val screen = item.miniProgramId.toIntOrNull()
                                    ?.let { id -> Screen.entries.find { it.id == id } }
                                if (screen == null) {
                                    scope.launch {
                                        AppToastHost.showToast(
                                            AppContext.getString(R.string.cannot_create_shortcut)
                                        )
                                    }
                                    return@CardAction
                                }
                                scope.launch {
                                    context.createScreenShortcut(
                                        screen = screen,
                                        tint = resolvedPalette.iconContentColor,
                                        backgroundColor = resolvedPalette.iconContainerColor,
                                        onFailure = {
                                            scope.launch {
                                                AppToastHost.showToast(
                                                    AppContext.getString(R.string.cannot_create_shortcut)
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        )
                    )
                }
            }
        }
    }

    // 仅在传入搜索词时计算高亮(复用搜索卡片的同款高亮配色), 否则保持原样
    val highlightKeywordNonBlank = highlightKeyword?.takeIf { it.isNotBlank() }
    // 命中词高亮用主题强调色,不要用 errorContainer —— 红底读起来像报错。
    val highlightColor = MaterialTheme.colorScheme.onPrimaryContainer
    val highlightBackgroundColor = MaterialTheme.colorScheme.primaryContainer
    val highlightedTitle = remember(title, highlightKeywordNonBlank, highlightColor, highlightBackgroundColor) {
        highlightKeywordNonBlank?.let {
            StringUtils.getHighlightedDescription(title, it, highlightColor, highlightBackgroundColor)
        }
    }
    if (LocalSettingsState.current.itemListStyle != ItemListStyle.Columns) {
        CompactItem(
            item = itemWithStats,
            modifier = modifier,
            highlightedTitle = highlightedTitle,
            menu = { dismiss ->
                cardActions(TonalCardPaletteDefaults.forIndex(item.id)).forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.contentDescription) },
                        leadingIcon = { Icon(action.icon, contentDescription = null) },
                        onClick = {
                            dismiss()
                            action.onClick()
                        },
                    )
                }
                if (onCommentClick != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.comments_title)) },
                        onClick = {
                            dismiss()
                            onCommentClick()
                        },
                    )
                }
                val category = firstCategoryName(itemWithStats)
                if (onCategoryClick != null && category != null) {
                    DropdownMenuItem(
                        text = { Text(category) },
                        onClick = {
                            dismiss()
                            onCategoryClick(firstCategoryId(itemWithStats))
                        },
                    )
                }
            },
            onClick = { onClick?.invoke() },
        )
        return
    }

    val visualVariant = remember(item.isHighlighted, item.recommend) {
        when {
            item.isHighlighted -> TonalCardVisualVariant.Highlighted
            item.recommend -> TonalCardVisualVariant.Recommend
            else -> TonalCardVisualVariant.Default
        }
    }
    val resolvedPalette = if (useHomeColorCycle) {
        TonalCardPaletteDefaults.forIndex(index)
    } else {
        TonalCardPaletteDefaults.palette(variant = visualVariant)
    }

    val requiresAuth = itemWithStats.requiresAuth
    val lockedPreviewLabel = stringResource(R.string.item_locked_preview)
    // 加锁的 item 不在列表泄露摘要,用统一占位文案代替
    val description = remember(item.description, requiresAuth, lockedPreviewLabel) {
        if (requiresAuth) lockedPreviewLabel else item.description
    }

    val supportingContentColor =
        resolvedPalette.supportingContentColor

    val highlightedDescription = remember(description, highlightKeywordNonBlank, highlightColor, highlightBackgroundColor) {
        highlightKeywordNonBlank?.let {
            StringUtils.getHighlightedDescription(description, it, highlightColor, highlightBackgroundColor)
        }
    }

    GenericTonalCard(
        id = item.id,
        supportingContentColor = supportingContentColor,
        themeColor = resolvedPalette.containerColor,
        iconContentColor = resolvedPalette.iconContentColor,
        iconContainerColor = resolvedPalette.iconContainerColor,
        actionContainerColor = resolvedPalette.actionContainerColor,
        actionContentColor = resolvedPalette.actionContentColor,
        title = title,
        description = description,
        // iconName 只放图标注册表 key;为空(null/"")时回退为标题,由 LetterIcon 取当前语言标题首字
        iconName = item.iconName?.takeIf { it.isNotEmpty() } ?: title,
        maxTitleLines = maxTitleLines,
        modifier = modifier,
        shape = shape,
        actions = cardActions(resolvedPalette),
        palette = resolvedPalette,
        onClick = onClick,
        onLongClick = onLongClick,
        highlightedTitle = highlightedTitle,
        highlightedDescription = highlightedDescription,
        stateBar = { _, _ ->
            OperateBar(
                dataItem = item,
                palette = resolvedPalette,
                tagText = firstCategoryName(itemWithStats),
                onTagClick = onCategoryClick?.let { handler ->
                    { handler(firstCategoryId(itemWithStats)) }
                },
                commentCount = commentCount,
                onCommentClick = onCommentClick,
            )
        }
    )
}

/**
 * chip 展示用的"主分类"。
 *
 * 关联查询(Room Junction)无 ORDER BY,直接 firstOrNull 会落到本地行 id 最小者;
 * 而分类表按语种名各存一行(中英分属不同 id 区间),同一 item 切换语言后
 * min(id) 指向不同逻辑分类,中英 chip 不一致。document_id 是各语种行共享的
 * Strapi 稳定标识,按它排序(空值靠后、id 兜底)可保证跨语言选中同一逻辑分类。
 */
private fun primaryCategory(item: ItemWithCategoriesAndStats): Category? =
    item.categories.minWithOrNull(
        compareBy<Category>({ it.documentId == null }, { it.documentId ?: "" }, { it.id })
    )

private fun firstCategoryName(item: ItemWithCategoriesAndStats): String? =
    primaryCategory(item)?.name

private fun firstCategoryId(item: ItemWithCategoriesAndStats): Int? =
    primaryCategory(item)?.id
