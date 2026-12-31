/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.appmanager.screen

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.wanbaohe.appmanager.R
import com.wanbaohe.appmanager.data.AndroidAppManagerService
import com.wanbaohe.appmanager.data.AppIconCache
import com.wanbaohe.appmanager.domain.AppArchitectureSummary
import com.wanbaohe.appmanager.domain.ArchOverviewFilter
import com.wanbaohe.appmanager.domain.ArchitectureOverviewStats
import com.wanbaohe.appmanager.domain.ArchitectureScanProgress
import com.wanbaohe.appmanager.domain.InstalledAppInfo
import com.wanbaohe.appmanager.domain.Page16KbStatus
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
internal fun ArchitectureOverviewContent(
    progress: ArchitectureScanProgress?,
    selectedFilter: ArchOverviewFilter,
    searchQuery: String,
    iconCache: AppIconCache,
    onSelectFilter: (ArchOverviewFilter) -> Unit,
    onOpenDetail: (InstalledAppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cacheWindow = remember {
        LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f)
    }

    val stats = progress?.stats
    if (progress == null || !progress.isComplete || stats == null) {
        ScanningStateView(
            scanned = progress?.scanned ?: 0,
            total = progress?.total ?: 0,
            modifier = modifier.fillMaxWidth(),
        )
    } else {
        val trimmedQuery = searchQuery.trim()
        val filteredItems = remember(stats, selectedFilter, trimmedQuery) {
            val byFilter = when (selectedFilter) {
                ArchOverviewFilter.ALL -> stats.items
                ArchOverviewFilter.NEEDS_16KB -> stats.items.filter {
                    it.page16KbStatus == Page16KbStatus.NEEDS_ADAPTATION
                }

                ArchOverviewFilter.COMPATIBLE_16KB -> stats.items.filter {
                    it.page16KbStatus == Page16KbStatus.COMPATIBLE
                }

                ArchOverviewFilter.NO_NATIVE -> stats.items.filter {
                    it.page16KbStatus == Page16KbStatus.NO_NATIVE_LIBS
                }

                ArchOverviewFilter.ONLY_32_BIT -> stats.items.filter {
                    it.page16KbStatus == Page16KbStatus.ONLY_32_BIT
                }

                ArchOverviewFilter.UNKNOWN -> stats.items.filter {
                    it.page16KbStatus == Page16KbStatus.UNKNOWN
                }

                ArchOverviewFilter.SPLIT_APK -> stats.items.filter {
                    it.app.isSplitApk
                }
            }
            if (trimmedQuery.isEmpty()) {
                byFilter
            } else {
                byFilter.filter {
                    it.app.appName.contains(trimmedQuery, ignoreCase = true) ||
                        it.app.packageName.contains(trimmedQuery, ignoreCase = true)
                }
            }
        }

        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            cacheWindow = cacheWindow,
            contentPadding = PaddingValues(
                start = AppTheme.dimens.pageHorizontal,
                end = AppTheme.dimens.pageHorizontal,
                top = 6.dp,
                bottom = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero_16kb", contentType = "hero") {
                Page16KbHeroCard(
                    stats = stats,
                    onSelectFilter = onSelectFilter,
                )
            }

            item(key = "abi_and_framework", contentType = "distribution") {
                AbiAndFrameworkCard(stats = stats)
            }

            item(key = "filter_row", contentType = "filters") {
                OverviewFilterRow(
                    stats = stats,
                    selected = selectedFilter,
                    onSelect = onSelectFilter,
                )
            }

            items(
                items = filteredItems,
                key = { it.app.packageName },
                contentType = { "arch_summary_row" },
            ) { summary ->
                ArchSummaryAppRow(
                    summary = summary,
                    iconCache = iconCache,
                    onClick = { onOpenDetail(summary.app) },
                )
            }
        }
    }
}

@Composable
private fun ScanningStateView(
    scanned: Int,
    total: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            style = GlassStyle.Medium,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            borderWidth = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.app_manager_scanning_arch),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (total > 0) {
                    LinearProgressIndicator(
                        progress = { (scanned.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "$scanned / $total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Page16KbHeroCard(
    stats: ArchitectureOverviewStats,
    onSelectFilter: (ArchOverviewFilter) -> Unit,
) {
    val readyCount = stats.compatible16KbCount + stats.noNativeLibsCount
    val ratio = if (stats.totalScanned > 0) {
        readyCount.toFloat() / stats.totalScanned.toFloat()
    } else {
        0f
    }
    val percent = (ratio * 100f).toInt()

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        style = GlassStyle.Medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.app_manager_16kb_overview_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(
                            R.string.app_manager_16kb_ready_summary,
                            readyCount,
                            stats.totalScanned,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            LinearProgressIndicator(
                progress = { ratio.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile(
                    label = stringResource(R.string.app_manager_16kb_compatible),
                    count = stats.compatible16KbCount,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { onSelectFilter(ArchOverviewFilter.COMPATIBLE_16KB) },
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = stringResource(R.string.app_manager_16kb_needs_adaptation),
                    count = stats.needsAdaptation16KbCount,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = { onSelectFilter(ArchOverviewFilter.NEEDS_16KB) },
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = stringResource(R.string.app_manager_16kb_no_native),
                    count = stats.noNativeLibsCount,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { onSelectFilter(ArchOverviewFilter.NO_NATIVE) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    count: Int,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        style = GlassStyle.Medium,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AbiAndFrameworkCard(stats: ArchitectureOverviewStats) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        style = GlassStyle.Regular,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.app_manager_abi_distribution),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                stats.abiCounts.forEach { (abi, count) ->
                    val label = if (abi == AndroidAppManagerService.NO_NATIVE_ABI_KEY) {
                        stringResource(R.string.app_manager_16kb_no_native)
                    } else {
                        abi
                    }
                    TonalTagPill(
                        text = "$label · $count",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            if (stats.frameworkCounts.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.app_manager_framework_distribution),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    stats.frameworkCounts.forEach { (fw, count) ->
                        TonalTagPill(
                            text = "$fw · $count",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewFilterRow(
    stats: ArchitectureOverviewStats,
    selected: ArchOverviewFilter,
    onSelect: (ArchOverviewFilter) -> Unit,
) {
    val filters = listOf(
        Triple(ArchOverviewFilter.ALL, R.string.app_manager_filter_all, stats.totalScanned),
        Triple(ArchOverviewFilter.NEEDS_16KB, R.string.app_manager_16kb_needs_adaptation, stats.needsAdaptation16KbCount),
        Triple(ArchOverviewFilter.COMPATIBLE_16KB, R.string.app_manager_16kb_compatible, stats.compatible16KbCount),
        Triple(ArchOverviewFilter.NO_NATIVE, R.string.app_manager_16kb_no_native, stats.noNativeLibsCount),
        Triple(ArchOverviewFilter.ONLY_32_BIT, R.string.app_manager_16kb_only_32bit, stats.only32BitCount),
        Triple(ArchOverviewFilter.UNKNOWN, R.string.app_manager_16kb_unknown, stats.unknownCount),
        Triple(ArchOverviewFilter.SPLIT_APK, R.string.app_manager_filter_split_only, stats.splitApkCount),
    )

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(filters, key = { it.first.name }) { (filter, labelRes, count) ->
            GlassFilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = {
                    Text(
                        text = "${stringResource(labelRes)} ($count)",
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

@Composable
private fun ArchSummaryAppRow(
    summary: AppArchitectureSummary,
    iconCache: AppIconCache,
    onClick: () -> Unit,
) {
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        style = GlassStyle.Regular,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(
                packageName = summary.app.packageName,
                iconCache = iconCache,
                size = 42.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = summary.app.appName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Page16KbBadge(status = summary.page16KbStatus)
                }

                val subtitle = buildString {
                    if (summary.abis.isNotEmpty()) {
                        append(summary.abis.joinToString(" / "))
                    } else {
                        append(stringResource(R.string.app_manager_16kb_no_native))
                    }
                    if (summary.unaligned64LibCount > 0) {
                        append(" · ")
                        append(
                            stringResource(
                                R.string.app_manager_unaligned_so_count,
                                summary.unaligned64LibCount,
                            )
                        )
                    } else if (summary.nativeLibCount > 0) {
                        append(" · ")
                        append(stringResource(R.string.app_manager_so_count, summary.nativeLibCount))
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (summary.frameworks.isNotEmpty()) {
                    FlexBox(
                        modifier = Modifier.fillMaxWidth(),
                        config = {
                            wrap(FlexWrap.Wrap)
                            columnGap(6.dp)
                            rowGap(4.dp)
                        },
                    ) {
                        summary.frameworks.forEach { fw ->
                            TonalTagPill(
                                text = fw,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
