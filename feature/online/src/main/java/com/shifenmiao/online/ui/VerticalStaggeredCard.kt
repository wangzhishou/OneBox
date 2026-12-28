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

import com.wanbaohe.online.home.HomeShortcut
import com.wanbaohe.online.home.HomeCardRole
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.components.CompactItem
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChatBubble
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.base.ui.card.CardContextMenuContent
import com.wanbaohe.base.ui.card.CardDropdownMenu
import com.wanbaohe.base.ui.card.CardListMenuAction
import com.wanbaohe.base.ui.card.CardQuickMenuAction
import com.wanbaohe.base.ui.card.TonalCardPalette
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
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
import com.wanbaohe.core.ui.atelier.LocalLandscapeAssistantSend
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.ContextUtils.createScreenShortcut
import kotlinx.coroutines.launch
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMessage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSend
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
    semanticContentSpacing: Boolean = false,
    commentCount: Int? = null,
    onCommentClick: (() -> Unit)? = null,
    // 搜索结果场景传入搜索词, 对标题/描述做高亮; 默认 null 时渲染与列表页完全一致
    highlightKeyword: String? = null,
    useHomeColorCycle: Boolean = false,
    homeRole: HomeCardRole = HomeCardRole.Catalog,
    // 首页已按分类分组时关闭底栏重复/冲突分类标签，并将真实评论计数轻量化收口至右上角
    showCategoryFooter: Boolean = true,
) {
    val item = itemWithStats.item
    val title = remember(item.title) { item.title }
    val compact = LocalSettingsState.current.itemListStyle != ItemListStyle.Columns
    val haptic = LocalHapticFeedback.current

    @Composable
    fun actionMenu(palette: TonalCardPalette, dismiss: () -> Unit) {
        val (quickActions, listActions) = rememberItemContextMenuActions(
            itemListComponent = itemListComponent,
            itemWithStats = itemWithStats,
            resolvedPalette = palette,
            index = index,
            onCommentClick = onCommentClick,
            onDeleteRequest = onDeleteRequest,
        )
        CardContextMenuContent(
            quickActions = quickActions,
            listActions = listActions,
            onDismiss = dismiss,
        )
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
    if (compact) {
        CompactItem(
            item = itemWithStats,
            modifier = modifier,
            highlightedTitle = highlightedTitle,
            menu = { dismiss ->
                actionMenu(TonalCardPaletteDefaults.forIndex(item.id), dismiss)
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

    if (homeRole != HomeCardRole.Catalog) {
        HomeShortcut(
            entry = itemWithStats,
            role = homeRole,
            palette = resolvedPalette,
            modifier = modifier,
            onClick = { onClick?.invoke() },
            menu = { dismiss -> actionMenu(resolvedPalette, dismiss) },
        )
        return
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

    // 仅多列卡片的单个标签需要选主分类。Room 关联无序，用跨语言稳定的 documentId 排序。
    val category = remember(itemWithStats.categories) {
        itemWithStats.categories.minWithOrNull(primaryCategoryOrder)
    }
    val statusBadges = remember(itemWithStats.isPinned, itemWithStats.isFavorited, requiresAuth) {
        buildList {
            if (itemWithStats.isPinned) add(Icons.Outlined.PushPin)
            if (requiresAuth) add(Icons.Outlined.LineLock)
            if (itemWithStats.isFavorited) add(Icons.Outlined.LineFavoriteFilled)
        }
    }
    val resolvedCommentCount = commentCount ?: 0
    val showTopCommentPill = !showCategoryFooter && onCommentClick != null && resolvedCommentCount > 0
    val commentDescription = if (resolvedCommentCount > 0) {
        pluralStringResource(
            R.plurals.comments_count_format,
            resolvedCommentCount,
            resolvedCommentCount,
        )
    } else {
        stringResource(R.string.comment)
    }

    var showContextMenu by remember(item.id) { mutableStateOf(false) }

    Box(modifier = modifier) {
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
            semanticContentSpacing = semanticContentSpacing,
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            palette = resolvedPalette,
            onClick = onClick,
            onLongClick = {
                AppSharedStorage.markOnboardingHintShown(AppSharedStorage.ONBOARDING_HINT_CARD_LONG_PRESS)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                showContextMenu = true
                onLongClick?.invoke()
            },
            highlightedTitle = highlightedTitle,
            highlightedDescription = highlightedDescription,
            statusBadges = statusBadges,
            headerTrailing = if (showTopCommentPill) {
                {
                    Row(
                        modifier = Modifier
                            .clip(ThemeCorners(50))
                            .clickable(onClick = onCommentClick)
                            .clearAndSetSemantics { contentDescription = commentDescription }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineChatBubble,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = resolvedPalette.supportingContentColor,
                        )
                        Text(
                            text = if (resolvedCommentCount > 99) "99+" else resolvedCommentCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                            ),
                            color = resolvedPalette.supportingContentColor,
                            maxLines = 1,
                        )
                    }
                }
            } else {
                null
            },
            stateBar = if (showCategoryFooter) {
                { _, _ ->
                    OperateBar(
                        dataItem = item,
                        palette = resolvedPalette,
                        tagText = category?.name,
                        onTagClick = onCategoryClick?.let { handler ->
                            { handler(category?.id) }
                        },
                        commentCount = commentCount,
                        onCommentClick = onCommentClick,
                    )
                }
            } else {
                null
            },
        )
        if (showContextMenu) {
            CardDropdownMenu(
                onDismiss = { showContextMenu = false },
                content = { dismiss -> actionMenu(resolvedPalette, dismiss) },
            )
        }
    }
}

internal val primaryCategoryOrder = compareBy<Category>({ it.documentId == null }, { it.documentId }, { it.id })

/**
 * 统一的卡片长按上下文操作生成器（多列 / 网格 / 胶囊全共用）：
 * - 顶部 3 枚高频快钮：置顶、收藏、加锁（带激活态高亮）；
 * - 下方精简列表：移到最前、问助手、设为启动入口、添加到桌面、评论、编辑、删除。
 */
@Composable
private fun rememberItemContextMenuActions(
    itemListComponent: ItemListComponent,
    itemWithStats: ItemWithCategoriesAndStats,
    resolvedPalette: TonalCardPalette,
    index: Int,
    onCommentClick: (() -> Unit)?,
    onDeleteRequest: ((itemId: Int, itemTitle: String) -> Unit)?,
): Pair<List<CardQuickMenuAction>, List<CardListMenuAction>> {
    val item = itemWithStats.item
    val title = item.title
    // 菜单关闭后，鉴权回调及编辑跳转仍需在当前页面完成。
    val scope = itemListComponent.componentScope
    val isFavorited = itemWithStats.isFavorited
    val isPinned = itemWithStats.isPinned
    val requiresAuth = itemWithStats.requiresAuth
    val canEdit = itemWithStats.userState?.canEdit == true
    val onNavigator = LocalOnNavigate.current
    val dataDraftHelper = LocalDataDraftHelper.current
    val context = LocalContext.current
    val favoriteLabel = stringResource(if (isFavorited) R.string.cancel_favorite else R.string.favorite)
    val unpinLabel = stringResource(R.string.home_catalog_unpin)
    val bringToTopLabel = stringResource(R.string.home_catalog_move_first)
    val pinLabel = stringResource(R.string.pin)
    val editLabel = stringResource(R.string.edit)
    val deleteLabel = stringResource(R.string.delete)
    val addToHomeScreenLabel = stringResource(R.string.home_catalog_shortcut)
    val lockLabel = stringResource(R.string.item_action_lock)
    val unlockLabel = stringResource(R.string.item_action_unlock)
    val startEntryLabel = stringResource(R.string.home_catalog_launch_screen)
    val sendToAssistant = LocalLandscapeAssistantSend.current
    val sendToAssistantLabel = stringResource(R.string.home_action_send_to_assistant)
    val sendToAssistantPrompt = stringResource(
        R.string.home_send_to_assistant_prompt,
        title,
        item.description.take(120),
    )
    val commentLabel = stringResource(R.string.comments_title)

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
        sendToAssistant,
        sendToAssistantLabel,
        sendToAssistantPrompt,
        commentLabel,
        onCommentClick,
        itemListComponent,
        dataDraftHelper,
        onNavigator,
        onDeleteRequest,
        scope,
        context,
        resolvedPalette.iconContentColor,
        resolvedPalette.iconContainerColor,
    ) {
        val quick = listOf(
            CardQuickMenuAction(
                icon = if (isPinned) Icons.Outlined.LineRemove else Icons.Outlined.PushPin,
                label = if (isPinned) unpinLabel else pinLabel,
                active = isPinned,
                onClick = { itemListComponent.togglePin(item.id, isPinned) },
            ),
            CardQuickMenuAction(
                icon = if (isFavorited) Icons.Outlined.LineFavoriteFilled else Icons.Outlined.LineFavorite,
                label = favoriteLabel,
                active = isFavorited,
                onClick = { itemListComponent.setFavorite(item) },
            ),
            CardQuickMenuAction(
                icon = if (requiresAuth) Icons.Outlined.LineUnlock else Icons.Outlined.LineLock,
                label = if (requiresAuth) unlockLabel else lockLabel,
                active = requiresAuth,
                onClick = {
                    ActionUtils.showAuthCode(
                        source = "item_lock_toggle_${item.id}",
                        onSuccess = {
                            itemListComponent.toggleRequiresAuth(item.id)
                        },
                    )
                },
            ),
        )

        val list = buildList {
            if (isPinned && index > 0) {
                add(
                    CardListMenuAction(
                        icon = Icons.Outlined.LineVerticalAlignTop,
                        label = bringToTopLabel,
                        onClick = { itemListComponent.bringToTop(item.id) },
                    )
                )
            }

            if (sendToAssistant != null && !requiresAuth) {
                add(
                    CardListMenuAction(
                        icon = Icons.Outlined.LineSend,
                        label = sendToAssistantLabel,
                        onClick = { sendToAssistant(sendToAssistantPrompt) },
                    )
                )
            }

            if (ListItemType.NORMAL == ListItemType.fromId(item.listType)) {
                val target = item.miniProgramId.toIntOrNull()?.let { Screen.findById(it) }
                target?.let { screen ->
                    add(
                        CardListMenuAction(
                            icon = Icons.Outlined.LineLaunchEntry,
                            label = startEntryLabel,
                            onClick = {
                                AppSharedStorage.saveStartEntryScreenId(screen.id)
                                scope.launch {
                                    AppToastHost.showToast(
                                        AppContext.getString(R.string.start_entry_set_toast, title)
                                    )
                                }
                            },
                        )
                    )
                }
                add(
                    CardListMenuAction(
                        icon = Icons.Outlined.LineAddToHome,
                        label = addToHomeScreenLabel,
                        onClick = {
                            val screen = target
                            if (screen == null) {
                                scope.launch {
                                    AppToastHost.showToast(
                                        AppContext.getString(R.string.cannot_create_shortcut)
                                    )
                                }
                                return@CardListMenuAction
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
                                    },
                                )
                            }
                        },
                    )
                )
            }

            if (onCommentClick != null) {
                add(
                    CardListMenuAction(
                        icon = Icons.Outlined.LineMessage,
                        label = commentLabel,
                        onClick = onCommentClick,
                    )
                )
            }

            if (canEdit) {
                add(
                    CardListMenuAction(
                        icon = Icons.Outlined.Edit,
                        label = editLabel,
                        onClick = {
                            val openEditor: () -> Unit = {
                                scope.launch {
                                    val resolution = ItemScreenResolver.resolveForEdit(
                                        item = item,
                                        dataDraftHelper = dataDraftHelper,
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
                            if (requiresAuth) {
                                ActionUtils.showAuthCode(
                                    source = "item_edit_lock_${item.id}",
                                    onSuccess = openEditor,
                                )
                            } else {
                                openEditor()
                            }
                        },
                    )
                )
                add(
                    CardListMenuAction(
                        icon = Icons.Outlined.Delete,
                        label = deleteLabel,
                        destructive = true,
                        onClick = {
                            if (requiresAuth) {
                                ActionUtils.showAuthCode(
                                    source = "item_delete_lock_${item.id}",
                                    onSuccess = { onDeleteRequest?.invoke(item.id, title) },
                                )
                            } else {
                                onDeleteRequest?.invoke(item.id, title)
                            }
                        },
                    )
                )
            }
        }

        quick to list
    }
}
