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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.appmanager.R
import com.wanbaohe.appmanager.data.AppIconCache
import com.wanbaohe.appmanager.domain.AppArchitectureReport
import com.wanbaohe.appmanager.domain.ComponentItem
import com.wanbaohe.appmanager.domain.DetectedSdkInfo
import com.wanbaohe.appmanager.domain.InstalledAppInfo
import com.wanbaohe.appmanager.domain.NativeLibAlignmentStatus
import com.wanbaohe.appmanager.domain.NativeLibInfo
import com.wanbaohe.appmanager.domain.SdkCategory
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassSearchTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle

private enum class ArchDetailTab {
    NATIVE_LIBS,
    SDKS,
    COMPONENTS,
}

private enum class ComponentTypeTab {
    ACTIVITIES,
    SERVICES,
    RECEIVERS,
    PROVIDERS,
}

@Composable
internal fun AppArchitectureDetailView(
    app: InstalledAppInfo,
    report: AppArchitectureReport?,
    isLoading: Boolean,
    iconCache: AppIconCache,
    onCopyText: (String) -> Unit,
    onGoBack: () -> Unit,
) {
    var selectedTab by rememberSaveable(app.packageName) { mutableStateOf(ArchDetailTab.NATIVE_LIBS) }
    var onlyUnaligned by rememberSaveable(app.packageName) { mutableStateOf(false) }
    var componentType by rememberSaveable(app.packageName) { mutableStateOf(ComponentTypeTab.ACTIVITIES) }
    val componentQueryState = rememberTextFieldState()
    val cacheWindow = remember {
        LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f)
    }

    BaseScreen(
        title = stringResource(R.string.app_manager_arch_analysis),
        onGoBack = onGoBack,
    ) {
        if (isLoading || report == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    Text(
                        text = stringResource(R.string.app_manager_analyzing_app, app.appName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            return@BaseScreen
        }

        val unalignedCount = remember(report.nativeLibs) {
            report.nativeLibs.count { it.alignmentStatus == NativeLibAlignmentStatus.UNALIGNED }
        }
        val displayedLibs = remember(report.nativeLibs, onlyUnaligned) {
            if (onlyUnaligned) {
                report.nativeLibs.filter { it.alignmentStatus == NativeLibAlignmentStatus.UNALIGNED }
            } else {
                report.nativeLibs
            }
        }
        val activeComponents = remember(report, componentType) {
            when (componentType) {
                ComponentTypeTab.ACTIVITIES -> report.activities
                ComponentTypeTab.SERVICES -> report.services
                ComponentTypeTab.RECEIVERS -> report.receivers
                ComponentTypeTab.PROVIDERS -> report.providers
            }
        }
        val queryText = componentQueryState.text.toString().trim()
        val filteredComponents = remember(activeComponents, queryText) {
            if (queryText.isEmpty()) {
                activeComponents
            } else {
                activeComponents.filter {
                    it.name.contains(queryText, ignoreCase = true) ||
                        (it.extra?.contains(queryText, ignoreCase = true) == true)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            cacheWindow = cacheWindow,
            contentPadding = PaddingValues(
                start = AppTheme.dimens.pageHorizontal,
                end = AppTheme.dimens.pageHorizontal,
                top = 8.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header", contentType = "arch_header") {
                ArchDetailHeaderCard(
                    report = report,
                    unalignedCount = unalignedCount,
                    iconCache = iconCache,
                    onCopyText = onCopyText,
                )
            }

            item(key = "tab_bar", contentType = "arch_tabs") {
                val tabs = listOf(
                    ArchDetailTab.NATIVE_LIBS,
                    ArchDetailTab.SDKS,
                    ArchDetailTab.COMPONENTS,
                )
                GlassSegmentedButtonRow(
                    options = tabs,
                    selectedOption = selectedTab,
                    onOptionSelected = { selectedTab = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { tab ->
                        val text = when (tab) {
                            ArchDetailTab.NATIVE_LIBS -> stringResource(
                                R.string.app_manager_tab_native_libs,
                                report.nativeLibs.size,
                            )

                            ArchDetailTab.SDKS -> stringResource(
                                R.string.app_manager_tab_sdks,
                                report.detectedSdks.size,
                            )

                            ArchDetailTab.COMPONENTS -> stringResource(
                                R.string.app_manager_tab_components,
                                report.activities.size + report.services.size +
                                    report.receivers.size + report.providers.size,
                            )
                        }
                        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                )
            }

            when (selectedTab) {
                ArchDetailTab.NATIVE_LIBS -> {
                    if (unalignedCount > 0) {
                        item(key = "unaligned_filter", contentType = "filter") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                GlassFilterChip(
                                    selected = onlyUnaligned,
                                    onClick = { onlyUnaligned = !onlyUnaligned },
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.app_manager_filter_unaligned_only,
                                                unalignedCount,
                                            )
                                        )
                                    },
                                )
                            }
                        }
                    }

                    if (displayedLibs.isEmpty()) {
                        item(key = "empty_libs", contentType = "empty") {
                            EmptySectionCard(text = stringResource(R.string.app_manager_empty_native_libs))
                        }
                    } else {
                        items(
                            items = displayedLibs,
                            key = { "${it.sourceApkName}:${it.apkEntryName}" },
                            contentType = { "native_lib_row" },
                        ) { lib ->
                            NativeLibRowCard(lib = lib, onCopyText = onCopyText)
                        }
                    }
                }

                ArchDetailTab.SDKS -> {
                    if (report.detectedSdks.isEmpty()) {
                        item(key = "empty_sdks", contentType = "empty") {
                            EmptySectionCard(text = stringResource(R.string.app_manager_empty_sdks))
                        }
                    } else {
                        items(
                            items = report.detectedSdks,
                            key = { it.name },
                            contentType = { "sdk_row" },
                        ) { sdk ->
                            SdkRowCard(sdk = sdk, onCopyText = onCopyText)
                        }
                    }
                }

                ArchDetailTab.COMPONENTS -> {
                    item(key = "comp_filters", contentType = "comp_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val types = listOf(
                                Triple(ComponentTypeTab.ACTIVITIES, "Activity", report.activities.size),
                                Triple(ComponentTypeTab.SERVICES, "Service", report.services.size),
                                Triple(ComponentTypeTab.RECEIVERS, "Receiver", report.receivers.size),
                                Triple(ComponentTypeTab.PROVIDERS, "Provider", report.providers.size),
                            )
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(types, key = { it.first.name }) { (type, label, count) ->
                                    GlassFilterChip(
                                        selected = componentType == type,
                                        onClick = { componentType = type },
                                        label = { Text("$label ($count)", maxLines = 1) },
                                    )
                                }
                            }
                            GlassSearchTextField(
                                state = componentQueryState,
                                placeholder = stringResource(R.string.app_manager_search_components),
                            )
                        }
                    }

                    if (filteredComponents.isEmpty()) {
                        item(key = "empty_comp", contentType = "empty") {
                            EmptySectionCard(text = stringResource(R.string.app_manager_empty_components))
                        }
                    } else {
                        items(
                            items = filteredComponents,
                            key = { "${componentType.name}:${it.name}" },
                            contentType = { "component_row" },
                        ) { comp ->
                            ComponentRowCard(item = comp, onCopyText = onCopyText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchDetailHeaderCard(
    report: AppArchitectureReport,
    unalignedCount: Int,
    iconCache: AppIconCache,
    onCopyText: (String) -> Unit,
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onCopyText(report.app.packageName) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppIcon(
                    packageName = report.app.packageName,
                    iconCache = iconCache,
                    size = 48.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = report.app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = report.app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "v${report.app.versionName} · minSdk ${report.app.minSdk} · targetSdk ${report.app.targetSdk}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(6.dp)
                    rowGap(6.dp)
                },
            ) {
                Page16KbBadge(status = report.page16KbStatus)
                report.abis.forEach { abi ->
                    TonalTagPill(
                        text = abi,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (report.nativeLibs.isNotEmpty()) {
                    TonalTagPill(
                        text = "${report.nativeLibs.size} .so · ${AppManagerFormatters.formatBytes(report.totalNativeSizeBytes)}",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                if (unalignedCount > 0) {
                    TonalTagPill(
                        text = stringResource(R.string.app_manager_unaligned_so_count, unalignedCount),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun NativeLibRowCard(
    lib: NativeLibInfo,
    onCopyText: (String) -> Unit,
) {
    GlassCard(
        onClick = { onCopyText(lib.apkEntryName) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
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
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = lib.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = AppManagerFormatters.formatBytes(lib.sizeBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(6.dp)
                    rowGap(4.dp)
                },
            ) {
                TonalTagPill(
                    text = lib.abi,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                when (lib.alignmentStatus) {
                    NativeLibAlignmentStatus.ALIGNED_16KB -> {
                        TonalTagPill(
                            text = "p_align ${AppManagerFormatters.formatAlignment(lib.minLoadAlignment)}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    NativeLibAlignmentStatus.UNALIGNED -> {
                        TonalTagPill(
                            text = "p_align ${AppManagerFormatters.formatAlignment(lib.minLoadAlignment)}",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }

                    NativeLibAlignmentStatus.UNKNOWN -> {
                        TonalTagPill(
                            text = stringResource(R.string.app_manager_16kb_unknown),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    NativeLibAlignmentStatus.NOT_APPLICABLE_32BIT -> {
                        TonalTagPill(
                            text = "32-bit",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
                TonalTagPill(
                    text = lib.sourceApkName,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SdkRowCard(
    sdk: DetectedSdkInfo,
    onCopyText: (String) -> Unit,
) {
    val categoryLabel = stringResource(sdkCategoryLabelRes(sdk.category))
    GlassCard(
        onClick = { onCopyText(listOfNotNull(sdk.name, sdk.version).joinToString(" ")) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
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
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = sdk.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                sdk.version?.let { ver ->
                    TonalTagPill(
                        text = "v$ver",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                TonalTagPill(
                    text = categoryLabel,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = sdk.evidence,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ComponentRowCard(
    item: ComponentItem,
    onCopyText: (String) -> Unit,
) {
    GlassCard(
        onClick = { onCopyText(item.name) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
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
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = item.shortName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(6.dp)
                    rowGap(4.dp)
                },
            ) {
                if (item.exported) {
                    TonalTagPill(
                        text = "exported",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                if (!item.enabled) {
                    TonalTagPill(
                        text = stringResource(R.string.app_manager_component_disabled),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                item.extra?.takeIf { it.isNotBlank() }?.let { extra ->
                    TonalTagPill(
                        text = extra,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySectionCard(text: String) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        style = GlassStyle.Thin,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        borderWidth = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp, horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun sdkCategoryLabelRes(category: SdkCategory): Int = when (category) {
    SdkCategory.FRAMEWORK -> R.string.app_manager_sdk_cat_framework
    SdkCategory.NETWORK -> R.string.app_manager_sdk_cat_network
    SdkCategory.UI -> R.string.app_manager_sdk_cat_ui
    SdkCategory.ANALYTICS -> R.string.app_manager_sdk_cat_analytics
    SdkCategory.PUSH -> R.string.app_manager_sdk_cat_push
    SdkCategory.ADS -> R.string.app_manager_sdk_cat_ads
    SdkCategory.PAYMENT -> R.string.app_manager_sdk_cat_payment
    SdkCategory.MAP -> R.string.app_manager_sdk_cat_map
    SdkCategory.MEDIA -> R.string.app_manager_sdk_cat_media
    SdkCategory.STORAGE -> R.string.app_manager_sdk_cat_storage
    SdkCategory.AI -> R.string.app_manager_sdk_cat_ai
    SdkCategory.OTHER -> R.string.app_manager_sdk_cat_other
}
