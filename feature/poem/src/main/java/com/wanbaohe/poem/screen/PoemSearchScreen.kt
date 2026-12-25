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

package com.wanbaohe.poem.screen

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCloudDownload
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavoriteFilled
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassLinearProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassSearchTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.coloredGlass
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.poem.R
import com.wanbaohe.poem.component.PoemSearchComponent
import com.wanbaohe.poem.component.PoemSearchUiState
import com.wanbaohe.poem.model.Poem
import com.wanbaohe.poem.model.PoemImageryCollection
import com.wanbaohe.poem.model.PoemMoodAnalyzer
import com.wanbaohe.poem.model.dynastySealText
import com.wanbaohe.poem.service.PoemOfflineState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PoemSearchScreen(component: PoemSearchComponent) {
    val uiState by component.uiState.collectAsState()

    BaseScreen(
        title = stringResource(R.string.poem_search),
        onGoBack = component.onGoBack,
        consumeImeInsets = true,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
        ) {
            val isWide = maxWidth >= 760.dp || (maxWidth > maxHeight * 1.10f && maxWidth >= 600.dp)
            if (isWide) {
                PoemSearchWideLayout(
                    uiState = uiState,
                    onQueryChange = component::onQueryChange,
                    onSearch = component::search,
                    onTypeSelected = component::onTypeSelected,
                    onDynastySelected = component::onDynastySelected,
                    onAuthorSelected = component::onAuthorSelected,
                    onPickImagery = { imagery ->
                        component.onQueryChange(imagery.query)
                        component.search()
                    },
                    onOpenPoem = component::openPoem,
                    onToggleFavorite = component::toggleFavorite,
                    onDownloadOffline = component::startOfflineDownload,
                    onCancelOffline = component::cancelOfflineDownload,
                )
            } else {
                PoemSearchCompactLayout(
                    uiState = uiState,
                    onQueryChange = component::onQueryChange,
                    onSearch = component::search,
                    onTypeSelected = component::onTypeSelected,
                    onDynastySelected = component::onDynastySelected,
                    onAuthorSelected = component::onAuthorSelected,
                    onPickImagery = { imagery ->
                        component.onQueryChange(imagery.query)
                        component.search()
                    },
                    onOpenPoem = component::openPoem,
                    onToggleFavorite = component::toggleFavorite,
                    onDownloadOffline = component::startOfflineDownload,
                    onCancelOffline = component::cancelOfflineDownload,
                )
            }
        }
    }
}

/** 手机端：顶部固定搜索栏 + 懒加载 LazyColumn（筛选组 + 意象雅集发现 / 检索结果） */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PoemSearchCompactLayout(
    uiState: PoemSearchUiState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onTypeSelected: (String?) -> Unit,
    onDynastySelected: (String?) -> Unit,
    onAuthorSelected: (String?) -> Unit,
    onPickImagery: (PoemImageryCollection) -> Unit,
    onOpenPoem: (Poem) -> Unit,
    onToggleFavorite: (Poem) -> Unit,
    onDownloadOffline: () -> Unit,
    onCancelOffline: () -> Unit,
) {
    val cacheWindow = remember { LazyLayoutCacheWindow(ahead = 160.dp, behind = 100.dp) }
    val horizontalPad = AppTheme.dimens.pageHorizontal

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPad),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassSearchTextField(
            value = uiState.query,
            onValueChange = onQueryChange,
            placeholder = stringResource(R.string.poem_search_hint),
            onSubmit = onSearch,
        )

        if (uiState.offlineState !is PoemOfflineState.Ready) {
            PoemOfflineGuideBanner(
                offlineState = uiState.offlineState,
                hintText = stringResource(R.string.poem_offline_search_hint),
                onDownload = onDownloadOffline,
                onCancel = onCancelOffline,
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            cacheWindow = cacheWindow,
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "filter_type", contentType = "filter_group") {
                PoemFilterStrip(
                    label = stringResource(R.string.poem_filter_type),
                    options = uiState.types,
                    selected = uiState.selectedType,
                    onSelected = onTypeSelected,
                )
            }
            item(key = "filter_dynasty", contentType = "filter_group") {
                PoemFilterStrip(
                    label = stringResource(R.string.poem_filter_dynasty),
                    options = uiState.dynasties,
                    selected = uiState.selectedDynasty,
                    onSelected = onDynastySelected,
                )
            }
            item(key = "filter_author", contentType = "filter_group") {
                PoemFilterStrip(
                    label = stringResource(R.string.poem_filter_author),
                    options = PoemSearchComponent.FIXED_AUTHORS,
                    selected = uiState.selectedAuthor,
                    onSelected = onAuthorSelected,
                )
            }

            when {
                uiState.isSearching -> {
                    item(key = "loading", contentType = "state") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                uiState.error != null -> {
                    item(key = "error", contentType = "state") {
                        Text(
                            text = stringResource(R.string.poem_load_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                        )
                    }
                }

                uiState.hasSearched -> {
                    val displayed = uiState.displayedResults
                    item(key = "result_header", contentType = "header") {
                        PoemResultHeader(count = displayed.size)
                    }
                    if (displayed.isEmpty()) {
                        item(key = "empty", contentType = "state") {
                            Text(
                                text = stringResource(R.string.poem_search_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                            )
                        }
                    } else {
                        items(
                            items = displayed,
                            key = { it.id },
                            contentType = { "poem_result" },
                        ) { poem ->
                            PoemResultItem(
                                poem = poem,
                                onClick = { onOpenPoem(poem) },
                                onToggleFavorite = { onToggleFavorite(poem) },
                            )
                        }
                    }
                }

                else -> {
                    // 未搜索前呈现「意象雅集 / 飞花令」2 列网格，彻底消灭下半屏空白
                    item(key = "imagery_header", contentType = "header") {
                        Text(
                            text = stringResource(R.string.poem_imagery_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    val pairs = PoemMoodAnalyzer.imageryCollections.chunked(2)
                    items(
                        items = pairs,
                        key = { pair -> "imagery_${pair.first().query}" },
                        contentType = { "imagery_row" },
                    ) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowItems.forEach { imagery ->
                                PoemImageryCard(
                                    imagery = imagery,
                                    onClick = { onPickImagery(imagery) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Pad 横屏双栏搜诗：左侧 38% 固定搜索与筛选，右侧 62% 双列意象雅集 / 结果网格 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PoemSearchWideLayout(
    uiState: PoemSearchUiState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onTypeSelected: (String?) -> Unit,
    onDynastySelected: (String?) -> Unit,
    onAuthorSelected: (String?) -> Unit,
    onPickImagery: (PoemImageryCollection) -> Unit,
    onOpenPoem: (Poem) -> Unit,
    onToggleFavorite: (Poem) -> Unit,
    onDownloadOffline: () -> Unit,
    onCancelOffline: () -> Unit,
) {
    val cacheWindow = remember { LazyLayoutCacheWindow(ahead = 180.dp, behind = 120.dp) }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppTheme.dimens.pageHorizontal),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // 左栏：搜索框 + 三维筛选器
        GlassSurface(
            style = GlassStyle.Thin,
            borderWidth = 0.dp,
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
            modifier = Modifier
                .weight(0.38f)
                .fillMaxHeight()
                .padding(bottom = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                GlassSearchTextField(
                    value = uiState.query,
                    onValueChange = onQueryChange,
                    placeholder = stringResource(R.string.poem_search_hint),
                    onSubmit = onSearch,
                )
                if (uiState.offlineState !is PoemOfflineState.Ready) {
                    PoemOfflineGuideBanner(
                        offlineState = uiState.offlineState,
                        hintText = stringResource(R.string.poem_offline_search_hint),
                        onDownload = onDownloadOffline,
                        onCancel = onCancelOffline,
                    )
                }
                PoemFilterStrip(
                    label = stringResource(R.string.poem_filter_type),
                    options = uiState.types,
                    selected = uiState.selectedType,
                    onSelected = onTypeSelected,
                )
                PoemFilterStrip(
                    label = stringResource(R.string.poem_filter_dynasty),
                    options = uiState.dynasties,
                    selected = uiState.selectedDynasty,
                    onSelected = onDynastySelected,
                )
                PoemFilterStrip(
                    label = stringResource(R.string.poem_filter_author),
                    options = PoemSearchComponent.FIXED_AUTHORS,
                    selected = uiState.selectedAuthor,
                    onSelected = onAuthorSelected,
                )
            }
        }

        // 右栏：意象雅集或 2 列搜索结果网格
        Box(
            modifier = Modifier
                .weight(0.62f)
                .fillMaxHeight(),
        ) {
            when {
                uiState.isSearching -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                uiState.error != null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.poem_load_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }

                uiState.hasSearched -> {
                    val displayed = uiState.displayedResults
                    if (displayed.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.poem_search_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            cacheWindow = cacheWindow,
                            contentPadding = PaddingValues(bottom = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            item(
                                key = "wide_result_header",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "header",
                            ) {
                                PoemResultHeader(count = displayed.size)
                            }
                            items(
                                items = displayed,
                                key = { it.id },
                                contentType = { "poem_result" },
                            ) { poem ->
                                PoemResultItem(
                                    poem = poem,
                                    onClick = { onOpenPoem(poem) },
                                    onToggleFavorite = { onToggleFavorite(poem) },
                                )
                            }
                        }
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(bottom = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(
                            key = "wide_imagery_header",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "header",
                        ) {
                            Text(
                                text = stringResource(R.string.poem_imagery_section_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        items(
                            items = PoemMoodAnalyzer.imageryCollections,
                            key = { it.query },
                            contentType = { "imagery_card" },
                        ) { imagery ->
                            PoemImageryCard(
                                imagery = imagery,
                                onClick = { onPickImagery(imagery) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 离线诗词库引导条（未下载时提供一键下载，下载中展示实时进度，就绪后自动隐藏） */
@Composable
internal fun PoemOfflineGuideBanner(
    offlineState: PoemOfflineState,
    hintText: String,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        style = GlassStyle.Thin,
        borderWidth = 0.dp,
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        modifier = modifier.fillMaxWidth(),
    ) {
        when (offlineState) {
            is PoemOfflineState.Downloading -> {
                val progress = offlineState.progress
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (progress != null) {
                                stringResource(R.string.poem_offline_downloading_pct, (progress * 100).toInt())
                            } else {
                                stringResource(R.string.poem_offline_downloading)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        GlassTextButton(onClick = onCancel) {
                            Icon(
                                imageVector = Icons.Outlined.LineClose,
                                contentDescription = stringResource(R.string.poem_cancel),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    if (progress != null) {
                        GlassLinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        GlassLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            is PoemOfflineState.Extracting -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.poem_offline_extracting_short),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    GlassLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineCloudDownload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = hintText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    GlassTonalButton(
                        onClick = onDownload,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Text(
                            text = stringResource(
                                if (offlineState is PoemOfflineState.Failed) {
                                    R.string.poem_retry
                                } else {
                                    R.string.poem_offline_quick_download
                                }
                            ),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PoemResultHeader(count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.poem_search_results),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = stringResource(R.string.poem_result_count, count),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 固定两行联动横滑筛选条：「全部」打头按奇偶位拆行，超出部分横向滚动，减少单行走距离 */
@Composable
private fun PoemFilterStrip(
    label: String,
    options: List<String>,
    selected: String?,
    onSelected: (String?) -> Unit,
) {
    val chips = buildList {
        add(stringResource(R.string.poem_filter_all) to null)
        options.forEach { add(it to it) }
    }
    val topRow = chips.filterIndexed { index, _ -> index % 2 == 0 }
    val bottomRow = chips.filterIndexed { index, _ -> index % 2 == 1 }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(topRow, bottomRow).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (text, value) ->
                            PoemFilterChipItem(
                                text = text,
                                selected = selected == value,
                                onClick = { onSelected(value) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PoemFilterChipItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    GlassFilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = text) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        glassSelectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    )
}

/** 意象雅集卡片（飞花令快捷入口）：朱文小印 + 意象主题 + 名句引子 */
@Composable
private fun PoemImageryCard(
    imagery: PoemImageryCollection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PoemCinnabarSeal(
                text = imagery.sealGlyph,
                filled = false,
                size = 28.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = imagery.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = imagery.excerpt,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Serif,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 精致结果卡：朝代小印 + 诗名 + 体裁微标 + 作者 + 前两句摘录 + 朱砂心印 */
@Composable
private fun PoemResultItem(
    poem: Poem,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val sealText = remember(poem.dynasty) { poem.dynastySealText() }
    val sealRed = poemSealColor()

    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PoemCinnabarSeal(
                text = sealText,
                filled = poem.isFavorite,
                size = 24.dp,
            )
            Column(
                modifier = Modifier
                    .padding(start = 12.dp)
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = poem.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (poem.type.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .coloredGlass(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                                    borderWidth = 0.dp,
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = poem.type,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
                Text(
                    text = listOf(poem.author, poem.dynasty)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (poem.content.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = poem.content.take(2).joinToString(""),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Serif,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                colors = AppTheme.colors.iconButtonColors(),
            ) {
                Icon(
                    imageVector = if (poem.isFavorite) {
                        Icons.Outlined.LineFavoriteFilled
                    } else {
                        Icons.Outlined.LineFavorite
                    },
                    contentDescription = stringResource(
                        if (poem.isFavorite) R.string.poem_favorited else R.string.poem_favorite
                    ),
                    tint = if (poem.isFavorite) sealRed else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
