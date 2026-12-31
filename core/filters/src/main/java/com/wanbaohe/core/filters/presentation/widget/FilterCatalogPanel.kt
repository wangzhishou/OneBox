/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package com.wanbaohe.core.filters.presentation.widget

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.error
import coil3.request.transformations
import coil3.transform.Transformation
import com.t8rin.imagetoolbox.core.domain.utils.ListUtils.filterIsNotInstance
import com.t8rin.imagetoolbox.core.filters.domain.model.Filter
import com.t8rin.imagetoolbox.core.filters.domain.model.TemplateFilter
import com.t8rin.imagetoolbox.core.filters.presentation.model.UiCubeLutFilter
import com.t8rin.imagetoolbox.core.filters.presentation.model.UiFilter
import com.t8rin.imagetoolbox.core.filters.presentation.model.toUiFilter
import com.t8rin.imagetoolbox.core.filters.presentation.utils.collectAsUiState
import com.t8rin.imagetoolbox.core.filters.presentation.widget.CubeLutDownloadDialog
import com.t8rin.imagetoolbox.core.filters.presentation.widget.FilterSelectionCubeLutBottomContent
import com.t8rin.imagetoolbox.core.filters.presentation.widget.FilterTemplateAddingGroup
import com.t8rin.imagetoolbox.core.filters.presentation.widget.FilterTemplateCreationSheetComponent
import com.t8rin.imagetoolbox.core.filters.presentation.widget.FilterTemplateInfoSheet
import com.t8rin.imagetoolbox.core.filters.presentation.widget.addFilters.AddFiltersSheetComponent
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.R
import com.t8rin.imagetoolbox.core.resources.icons.ArrowBack
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookmark
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExtension
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImageSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTableChart
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.ContextUtils.getStringLocalized
import com.wanbaohe.core.ui.utils.helper.LocalFilterPreviewModelProvider
import com.wanbaohe.core.ui.utils.helper.toImageModel
import com.wanbaohe.core.ui.widget.controls.selection.ImageSelector
import com.wanbaohe.core.ui.widget.editor.LocalEditorPanelCollapse
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.image.Picture
import com.wanbaohe.core.ui.widget.modifier.ShapeDefaults
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch

/**
 * 方案 A 公共横向滤镜目录面板：直接嵌入底部非模态编辑面板，画布全程实时可见。
 *
 * - 顶行：横向滚动分类 Tab（收藏 / 模板 / 常用 / 色彩 / LUT / 光效 / 特效 / 模糊 / 像素 / 畸变 / 抖动）
 *   + 内联搜索 + 宿主自定义右侧操作按钮。选中分类后 Tab 尾部带向下箭头，
 *   再点一次收起整个浮动面板（与 [com.wanbaohe.core.ui.widget.editor.EditorPagedPanel] 口径一致）。
 * - 主行：横向 `LazyRow` 滤镜缩略图卡片，单击即实时应用，长按收藏/取消收藏；
 *   LUT 分组内置 LUT 库与空 LUT 导出快捷入口，模板分组支持新建/导入与套用整组模板。
 *   卡片标签按卡片宽度自动缩字号（不省略号），并统一放在等高标签行内，保证逐项对齐。
 */
@Composable
fun FilterCatalogPanel(
    component: AddFiltersSheetComponent,
    filterTemplateCreationSheetComponent: FilterTemplateCreationSheetComponent,
    selectedFilter: UiFilter<*>?,
    activeFilterCount: Int,
    previewSource: Any? = null,
    onFilterSelected: (UiFilter<*>) -> Unit,
    onTemplateSelected: (TemplateFilter) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
    canAddTemplates: Boolean = true,
    onCollapse: (() -> Unit)? = LocalEditorPanelCollapse.current,
    headerActions: @Composable RowScope.() -> Unit = {},
) {
    component.AttachLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    // 默认使用全局滤镜示例预览图（风景图），滤镜差异直观可见。
    // RootComponent 的全局预览状态目前未绑定 FilterParamsInteractor 的 Flow，
    // 所以切换器除了写回 DataStore，还在面板内用本地选择即时生效，避免点了没反应。
    val previewProvider = LocalFilterPreviewModelProvider.current
    val globalPreviewData = previewProvider.preview.data
    var previewChoice by rememberSaveable { mutableStateOf("global") }
    val effectiveChoice = if (previewChoice != "global") {
        previewChoice
    } else {
        when (globalPreviewData) {
            R.drawable.filter_preview_source -> "0"
            R.drawable.filter_preview_source_3 -> "1"
            else -> globalPreviewData.toString()
        }
    }
    val previewData = when (previewChoice) {
        "global" -> globalPreviewData
        "0" -> R.drawable.filter_preview_source
        "1" -> R.drawable.filter_preview_source_3
        "current" -> previewSource ?: globalPreviewData
        else -> previewChoice.toImageModel().data
    }
    val sourceHash = previewData.hashCode()
    val favoriteFilters by component.favoritesFlow.collectAsUiState()
    val templateFilters by component.templatesFlow.collectAsUiState()
    val showConfetti: () -> Unit = AppToastHost::showConfetti

    val groupedFilters by remember(context, canAddTemplates) {
        derivedStateOf {
            UiFilter.sortedGroupedEntries.let { lists ->
                if (canAddTemplates) lists
                else lists.map {
                    it.filterIsNotInstance(
                        Filter.PaletteTransfer::class,
                        Filter.LUT512x512::class,
                        Filter.PaletteTransferVariant::class,
                        Filter.CubeLut::class,
                        Filter.LensCorrection::class
                    )
                }
            }
        }
    }

    val categories by remember(canAddTemplates) {
        derivedStateOf {
            buildList {
                add(CatalogTab.Favorite(context.getString(R.string.favorite)))
                if (canAddTemplates) {
                    add(CatalogTab.Template(context.getString(R.string.template)))
                }
                val groupNames = listOf(
                    context.getString(R.string.simple_effects),
                    context.getString(R.string.color),
                    context.getString(R.string.lut),
                    context.getString(R.string.light_aka_illumination),
                    context.getString(R.string.effect),
                    context.getString(R.string.blur),
                    context.getString(R.string.pixelation),
                    context.getString(R.string.distortion),
                    context.getString(R.string.dithering)
                )
                groupedFilters.forEachIndexed { idx, filters ->
                    val title = groupNames.getOrNull(idx) ?: "#${idx + 1}"
                    add(CatalogTab.Group(title = title, groupIndex = idx, filters = filters))
                }
            }
        }
    }

    // 默认选中「常用 (Simple effects)」分组
    val defaultTabIndex = if (canAddTemplates) 2 else 1
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(defaultTabIndex) }
    val safeTabIndex = selectedTabIndex.coerceIn(0, (categories.lastIndex).coerceAtLeast(0))
    val currentTab = categories.getOrNull(safeTabIndex)

    var isSearching by rememberSaveable { mutableStateOf(false) }
    val searchState = rememberTextFieldState()
    val searchKeyword = searchState.text.toString()
    LaunchedEffect(isSearching) {
        if (!isSearching) searchState.clearText()
    }
    var searchResults by remember {
        mutableStateOf(groupedFilters.flatten().sortedBy { context.getString(it.title) })
    }
    LaunchedEffect(searchKeyword, isSearching, groupedFilters) {
        if (!isSearching) return@LaunchedEffect
        delay(220.milliseconds)
        val all = groupedFilters.flatten()
        searchResults = if (searchKeyword.isBlank()) {
            all.sortedBy { context.getString(it.title) }
        } else {
            all.filter {
                context.getString(it.title).contains(searchKeyword, ignoreCase = true) ||
                    context.getStringLocalized(it.title, Locale.ENGLISH)
                        .contains(searchKeyword, ignoreCase = true)
            }.sortedBy { context.getString(it.title) }
        }
    }

    // LUT 在线下载、模板管理与预览图切换弹窗状态
    var showPreviewSourceSheet by rememberSaveable { mutableStateOf(false) }
    var showCubeLutSheet by rememberSaveable { mutableStateOf(false) }
    var showLutDownloadDialog by rememberSaveable { mutableStateOf(false) }
    var lutForceUpdate by rememberSaveable { mutableStateOf(false) }
    var lutDownloadOnlyNew by rememberSaveable { mutableStateOf(false) }
    var showTemplateAddSheet by rememberSaveable { mutableStateOf(false) }
    var infoTemplate by remember { mutableStateOf<TemplateFilter?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        // 顶行：横向分类 Tab 或内联搜索框 + 右侧工具按钮
        AnimatedContent(
            targetState = isSearching,
            label = "filter_catalog_header"
        ) { searching ->
            if (searching) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    EnhancedIconButton(
                        onClick = {
                            searchState.clearText()
                            isSearching = false
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineChevronLeft,
                            contentDescription = stringResource(R.string.close),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp)
                    ) {
                        if (searchKeyword.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_here),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            state = searchState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchKeyword.isNotEmpty()) {
                        Spacer(Modifier.width(4.dp))
                        EnhancedIconButton(
                            onClick = { searchState.clearText() },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineClose,
                                contentDescription = stringResource(R.string.close),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(
                            items = categories.indices.toList(),
                            key = { idx -> "cat_${categories[idx].key}" },
                            contentType = { "category_tab" }
                        ) { idx ->
                            val tab = categories[idx]
                            val selected = idx == safeTabIndex
                            // 选中项带折叠箭头:再点当前分类 = 收起面板,未选中项单击切换
                            val collapsible = selected && onCollapse != null
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        if (collapsible) {
                                            onCollapse?.invoke()
                                        } else {
                                            selectedTabIndex = idx
                                        }
                                    }
                                    .padding(
                                        start = 10.dp,
                                        end = if (collapsible) 7.dp else 10.dp,
                                        top = 6.dp,
                                        bottom = 6.dp
                                    )
                            ) {
                                Text(
                                    text = tab.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                                if (collapsible) {
                                    // 装饰性箭头:不做独立语义,点击目标就是整个分类胶囊
                                    Icon(
                                        imageVector = Icons.Outlined.LineExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize)
                                    )
                                }
                            }
                        }
                    }
                    EnhancedIconButton(
                        onClick = { showPreviewSourceSheet = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineImageSearch,
                            contentDescription = stringResource(R.string.filter_preview_image),
                            tint = if (effectiveChoice == "current") {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    EnhancedIconButton(
                        onClick = { isSearching = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineSearch,
                            contentDescription = stringResource(R.string.search_here),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    headerActions()
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // 主内容行：横向滚动滤镜 / 模板卡片
        if (isSearching) {
            if (searchResults.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CATALOG_ROW_HEIGHT)
                ) {
                    Text(
                        text = stringResource(R.string.nothing_found_by_search),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                HorizontalFilterRow(
                    filters = searchResults,
                    favoriteFilters = favoriteFilters,
                    selectedFilter = selectedFilter,
                    activeFilterCount = activeFilterCount,
                    previewData = previewData,
                    sourceHash = sourceHash,
                    showOriginalItem = false,
                    onTransform = component::filterToTransformation,
                    onClearFilters = onClearFilters,
                    onFilterClick = { filter ->
                        if (filter is UiCubeLutFilter) showCubeLutSheet = true
                        else onFilterSelected(filter)
                    },
                    onToggleFavorite = { filter ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        component.toggleFavorite(filter)
                    }
                )
            }
        } else {
            when (currentTab) {
                is CatalogTab.Template -> {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = CATALOG_ROW_HEIGHT)
                    ) {
                        item(key = "template_add", contentType = "action") {
                            CatalogActionCard(
                                icon = Icons.Outlined.Add,
                                label = stringResource(R.string.create_template),
                                onClick = { showTemplateAddSheet = true }
                            )
                        }
                        if (templateFilters.isEmpty()) {
                            item(key = "template_empty", contentType = "empty") {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(THUMBNAIL_SIZE)
                                        .padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.no_template_filters),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(
                                items = templateFilters,
                                key = { "tpl_${it.name}_${it.filters.size}_${it.hashCode()}" },
                                contentType = { "template_card" }
                            ) { template ->
                                TemplateCatalogCard(
                                    template = template,
                                    previewData = previewData,
                                    sourceHash = sourceHash,
                                    onTransform = component::filterToTransformation,
                                    onClick = { onTemplateSelected(template) },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        infoTemplate = template
                                    }
                                )
                            }
                        }
                    }
                }

                is CatalogTab.Favorite -> {
                    val favorites = remember(favoriteFilters) {
                        favoriteFilters.map { it.toUiFilter() }
                    }
                    if (favorites.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(CATALOG_ROW_HEIGHT)
                        ) {
                            Text(
                                text = stringResource(R.string.no_favorite_filters),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        HorizontalFilterRow(
                            filters = favorites,
                            favoriteFilters = favoriteFilters,
                            selectedFilter = selectedFilter,
                            activeFilterCount = activeFilterCount,
                            previewData = previewData,
                            sourceHash = sourceHash,
                            showOriginalItem = true,
                            onTransform = component::filterToTransformation,
                            onClearFilters = onClearFilters,
                            onFilterClick = { filter ->
                                if (filter is UiCubeLutFilter) showCubeLutSheet = true
                                else onFilterSelected(filter)
                            },
                            onToggleFavorite = { filter ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                component.toggleFavorite(filter)
                            }
                        )
                    }
                }

                is CatalogTab.Group -> {
                    val isLutGroup = currentTab.groupIndex == 2
                    HorizontalFilterRow(
                        filters = currentTab.filters,
                        favoriteFilters = favoriteFilters,
                        selectedFilter = selectedFilter,
                        activeFilterCount = activeFilterCount,
                        previewData = previewData,
                        sourceHash = sourceHash,
                        showOriginalItem = currentTab.groupIndex == 0,
                        leadingItems = if (isLutGroup && canAddTemplates) {
                            {
                                item(key = "lut_library", contentType = "action") {
                                    CatalogActionCard(
                                        icon = Icons.Outlined.LineTableChart,
                                        label = stringResource(R.string.lut_library),
                                        onClick = { showCubeLutSheet = true }
                                    )
                                }
                                item(key = "lut_empty_save", contentType = "action") {
                                    CatalogActionCard(
                                        icon = Icons.Outlined.LineSave,
                                        label = stringResource(R.string.save_empty_lut),
                                        onClick = {
                                            component.saveNeutralLut(
                                                oneTimeSaveLocationUri = null,
                                                onComplete = component::parseSaveResult
                                            )
                                        }
                                    )
                                }
                            }
                        } else null,
                        onTransform = component::filterToTransformation,
                        onClearFilters = onClearFilters,
                        onFilterClick = { filter ->
                            if (filter is UiCubeLutFilter) showCubeLutSheet = true
                            else onFilterSelected(filter)
                        },
                        onToggleFavorite = { filter ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            component.toggleFavorite(filter)
                        }
                    )
                }

                null -> Unit
            }
        }
    }

    // Cube LUT 库与下载弹层（按需打开）
    if (showCubeLutSheet) {
        EnhancedModalBottomSheet(
            visible = true,
            onDismiss = { showCubeLutSheet = false },
            title = stringResource(R.string.lut_library),
            confirmButton = {},
            sheetContent = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterSelectionCubeLutBottomContent(
                        cubeLutRemoteResources = component.cubeLutRemoteResources,
                        shape = ShapeDefaults.large,
                        onShowDownloadDialog = { forceUpdate, onlyNew ->
                            lutForceUpdate = forceUpdate
                            lutDownloadOnlyNew = onlyNew
                            showLutDownloadDialog = true
                        },
                        onRequestFilterMapping = component::filterToTransformation,
                        onClick = { cubeLut ->
                            showCubeLutSheet = false
                            onFilterSelected(cubeLut)
                        }
                    )
                }
            }
        )
    }

    CubeLutDownloadDialog(
        visible = showLutDownloadDialog,
        onDismiss = { showLutDownloadDialog = false },
        onDownload = {
            component.updateCubeLuts(
                startDownloadIfNeeded = true,
                forceUpdate = lutForceUpdate,
                onFailure = AppToastHost::showFailureToast,
                downloadOnlyNewData = lutDownloadOnlyNew
            )
        },
        downloadOnlyNewData = lutDownloadOnlyNew,
        cubeLutDownloadProgress = component.cubeLutDownloadProgress
    )

    if (showTemplateAddSheet) {
        EnhancedModalBottomSheet(
            visible = true,
            onDismiss = { showTemplateAddSheet = false },
            title = stringResource(R.string.template),
            confirmButton = {},
            sheetContent = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    FilterTemplateAddingGroup(
                        onAddTemplateFilterFromString = component::addTemplateFilterFromString,
                        onAddTemplateFilterFromUri = component::addTemplateFilterFromUri,
                        component = filterTemplateCreationSheetComponent
                    )
                }
            }
        )
    }

    infoTemplate?.let { template ->
        FilterTemplateInfoSheet(
            visible = true,
            onDismiss = { if (!it) infoTemplate = null },
            templateFilter = template,
            onRequestFilterMapping = component::filterToTransformation,
            onShareImage = { component.shareImage(it, showConfetti) },
            onSaveImage = {
                component.saveImage(
                    bitmap = it,
                    onComplete = component::parseSaveResult
                )
            },
            onSaveFile = { fileUri, content ->
                component.saveContentTo(
                    content = content,
                    fileUri = fileUri,
                    onResult = component::parseFileSaveResult
                )
            },
            onConvertTemplateFilterToString = component::convertTemplateFilterToString,
            onRemoveTemplateFilter = {
                component.removeTemplateFilter(it)
                infoTemplate = null
            },
            onRequestTemplateFilename = { component.createTemplateFilename(template) },
            onShareFile = { content ->
                component.shareContent(
                    content = content,
                    filename = component.createTemplateFilename(template),
                    onComplete = showConfetti
                )
            },
            component = filterTemplateCreationSheetComponent
        )
    }

    if (showPreviewSourceSheet) {
        EnhancedModalBottomSheet(
            visible = true,
            onDismiss = { showPreviewSourceSheet = false },
            title = stringResource(R.string.filter_preview_image),
            confirmButton = {},
            sheetContent = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PreviewPresetCard(
                            model = R.drawable.filter_preview_source,
                            label = "1",
                            selected = effectiveChoice == "0",
                            onClick = {
                                component.setFilterPreviewModel("0")
                                previewChoice = "0"
                                showPreviewSourceSheet = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                        PreviewPresetCard(
                            model = R.drawable.filter_preview_source_3,
                            label = "2",
                            selected = effectiveChoice == "1",
                            onClick = {
                                component.setFilterPreviewModel("1")
                                previewChoice = "1"
                                showPreviewSourceSheet = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (previewSource != null) {
                            PreviewPresetCard(
                                model = previewSource,
                                label = stringResource(R.string.watermark_current_image),
                                selected = effectiveChoice == "current",
                                onClick = {
                                    component.setCanSetDynamicFilterPreview(true)
                                    previewChoice = "current"
                                    showPreviewSourceSheet = false
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    ImageSelector(
                        value = previewData,
                        onValueChange = {
                            component.setFilterPreviewModel(it.toString())
                            previewChoice = it.toString()
                            showPreviewSourceSheet = false
                        },
                        title = stringResource(R.string.filter_preview_image),
                        subtitle = stringResource(R.string.filter_preview_image_sub),
                        contentScale = ContentScale.Crop,
                        color = Color.Unspecified,
                        shape = ShapeDefaults.large,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        )
    }
}

@Composable
private fun PreviewPresetCard(
    model: Any?,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val textColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(ShapeDefaults.default)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        Picture(
            model = model,
            contentDescription = label,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(ShapeDefaults.small)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private sealed class CatalogTab(val key: String, val title: String) {
    class Favorite(title: String) : CatalogTab("favorite", title)
    class Template(title: String) : CatalogTab("template", title)
    class Group(title: String, val groupIndex: Int, val filters: List<UiFilter<*>>) :
        CatalogTab("group_$groupIndex", title)
}

@Composable
private fun HorizontalFilterRow(
    filters: List<UiFilter<*>>,
    favoriteFilters: List<Filter<*>>,
    selectedFilter: UiFilter<*>?,
    activeFilterCount: Int,
    previewData: Any?,
    sourceHash: Int,
    showOriginalItem: Boolean,
    onTransform: (UiFilter<*>) -> Transformation,
    onClearFilters: () -> Unit,
    onFilterClick: (UiFilter<*>) -> Unit,
    onToggleFavorite: (UiFilter<*>) -> Unit,
    leadingItems: (androidx.compose.foundation.lazy.LazyListScope.() -> Unit)? = null,
) {
    val favoriteClasses = remember(favoriteFilters) {
        favoriteFilters.map { it::class }.toSet()
    }
    val cacheWindow = remember {
        LazyLayoutCacheWindow(aheadFraction = 0.6f, behindFraction = 0.3f)
    }
    LazyRow(
        cacheWindow = cacheWindow,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CATALOG_ROW_HEIGHT)
    ) {
        if (showOriginalItem) {
            item(key = "original", contentType = "original") {
                FilterCatalogCard(
                    source = previewData,
                    transformation = null,
                    cacheKey = "original@$sourceHash",
                    label = stringResource(R.string.original),
                    selected = activeFilterCount == 0,
                    isFavorite = false,
                    onClick = onClearFilters,
                    onLongClick = null
                )
            }
        }
        leadingItems?.invoke(this)
        items(
            items = filters,
            key = { it::class.simpleName ?: it.title.toString() },
            contentType = { "filter_card" }
        ) { filter ->
            val isFav = filter::class in favoriteClasses
            FilterCatalogCard(
                source = previewData,
                transformation = remember(filter) { onTransform(filter) },
                cacheKey = "${filter::class.simpleName}@$sourceHash",
                label = stringResource(filter.title),
                selected = activeFilterCount == 1 &&
                    selectedFilter?.let { it::class == filter::class } == true,
                isFavorite = isFav,
                onClick = { onFilterClick(filter) },
                onLongClick = { onToggleFavorite(filter) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilterCatalogCard(
    source: Any?,
    transformation: Transformation?,
    cacheKey: String,
    label: String,
    selected: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val context = LocalContext.current
    val request = remember(source, transformation) {
        ImageRequest.Builder(context)
            .data(source)
            .error(R.drawable.filter_preview_source)
            .apply { transformation?.let { transformations(it) } }
            .diskCacheKey(cacheKey)
            .memoryCacheKey(cacheKey)
            .size(THUMBNAIL_PX, THUMBNAIL_PX)
            .build()
    }
    val painter = rememberAsyncImagePainter(model = request)
    val bgColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val textColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(THUMBNAIL_ITEM_WIDTH)
            .clip(ShapeDefaults.default)
            .background(bgColor)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(4.dp)
    ) {
        Box(modifier = Modifier.size(THUMBNAIL_SIZE)) {
            Picture(
                model = painter,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(ShapeDefaults.small)
            )
            if (isFavorite) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineBookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        FilterCardLabel(text = label, color = textColor)
    }
}

/**
 * 卡片图下的标签：最多折两行（英文长名如 "Channel Mixer" 换行显示完整），
 * 固定两行高度的块 + 顶部对齐，保证横排逐项等高、首行基线一致；
 * 仍放不下时按宽度自动缩字号（下限 8sp），最后才省略。
 */
@Composable
private fun FilterCardLabel(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val minHeight = with(LocalDensity.current) {
        (MaterialTheme.typography.labelSmall.lineHeight * LABEL_LINES).toDp()
    }
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            minLines = LABEL_LINES,
            maxLines = LABEL_LINES,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 8.sp,
                maxFontSize = MaterialTheme.typography.labelSmall.fontSize,
                stepSize = 0.25.sp
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TemplateCatalogCard(
    template: TemplateFilter,
    previewData: Any?,
    sourceHash: Int,
    onTransform: (UiFilter<*>) -> Transformation,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = LocalContext.current
    val transformations = remember(template) {
        template.filters.map { onTransform(it.toUiFilter()) }
    }
    val request = remember(previewData, transformations) {
        ImageRequest.Builder(context)
            .data(previewData)
            .error(R.drawable.filter_preview_source)
            .transformations(transformations)
            .diskCacheKey("tpl_${template.hashCode()}@$sourceHash")
            .memoryCacheKey("tpl_${template.hashCode()}@$sourceHash")
            .size(THUMBNAIL_PX, THUMBNAIL_PX)
            .build()
    }
    val painter = rememberAsyncImagePainter(model = request)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(THUMBNAIL_ITEM_WIDTH)
            .clip(ShapeDefaults.default)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(4.dp)
    ) {
        Box(modifier = Modifier.size(THUMBNAIL_SIZE)) {
            Picture(
                model = painter,
                contentDescription = template.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(ShapeDefaults.small)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineExtension,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        FilterCardLabel(
            text = template.name,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CatalogActionCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(THUMBNAIL_ITEM_WIDTH)
            .clip(ShapeDefaults.default)
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(THUMBNAIL_SIZE)
                .clip(ShapeDefaults.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        FilterCardLabel(text = label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val THUMBNAIL_SIZE = 56.dp
private val THUMBNAIL_ITEM_WIDTH = 68.dp

/** 缩略图行最小高度:大字系统下标签行可以继续把它撑高 */
private val CATALOG_ROW_HEIGHT = 104.dp

/** 标签最多折几行 */
private const val LABEL_LINES = 2
private const val THUMBNAIL_PX = 200
