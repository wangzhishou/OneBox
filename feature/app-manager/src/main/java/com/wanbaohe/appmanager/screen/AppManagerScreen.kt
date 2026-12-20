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

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArchive
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSort
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSync
import com.wanbaohe.appmanager.R
import com.wanbaohe.appmanager.component.AppManagerComponent
import com.wanbaohe.appmanager.component.AppManagerEvent
import com.wanbaohe.appmanager.component.AppManagerSubPage
import com.wanbaohe.appmanager.domain.AppManagerTab
import com.wanbaohe.appmanager.domain.AppSortOption
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassPullToRefreshBox
import com.wanbaohe.core.ui.widget.glass.GlassSearchTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import kotlinx.coroutines.flow.collectLatest
import com.shifenmiao.core.R as CoreR

@Composable
fun AppManagerScreen(component: AppManagerComponent) {
    val context = LocalContext.current
    val state by component.state.collectAsState()

    val uninstallLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        component.onUninstallStepFinished()
    }

    val openFailedText = stringResource(R.string.app_manager_open_failed)

    val copyToClipboard: (String) -> Unit = remember {
        { value ->
            Clipboard.copy(text = value, message = R.string.app_manager_copied)
        }
    }

    LaunchedEffect(component) {
        component.events.collectLatest { event ->
            when (event) {
                is AppManagerEvent.ExportSuccess -> {
                    val msg = when {
                        event.isIcon -> context.getString(
                            R.string.app_manager_icon_saved,
                            event.result.savedLocation,
                        )

                        event.result.exportedCount > 1 -> context.getString(
                            R.string.app_manager_batch_apk_saved,
                            event.result.exportedCount,
                        )

                        else -> context.getString(
                            R.string.app_manager_apk_saved,
                            event.result.savedLocation,
                        )
                    }
                    AppToastHost.showToast(msg)
                }

                is AppManagerEvent.ExportFailure -> {
                    AppToastHost.showToast(
                        context.getString(R.string.app_manager_export_failed, event.message)
                    )
                }

                is AppManagerEvent.ShareReady -> {
                    launchShareIntent(
                        context = context,
                        uri = event.file.uri,
                        mimeType = event.file.mimeType,
                        chooserTitle = context.getString(R.string.app_manager_action_share),
                    )
                }

                is AppManagerEvent.LaunchUninstall -> {
                    val intent = Intent(Intent.ACTION_DELETE).apply {
                        data = Uri.fromParts("package", event.packageName, null)
                    }
                    runCatching { uninstallLauncher.launch(intent) }
                        .onFailure {
                            openSystemAppDetails(context, event.packageName)
                            component.onUninstallStepFinished()
                        }
                }
            }
        }
    }

    BackHandler(
        enabled = state.subPage != AppManagerSubPage.Main ||
            state.isMultiSelectMode ||
            state.isSearchVisible,
    ) {
        if (!component.handleBack()) {
            component.onGoBack()
        }
    }

    when (val page = state.subPage) {
        is AppManagerSubPage.ArchitectureDetail -> {
            AppArchitectureDetailView(
                app = page.app,
                report = state.archDetailReport,
                isLoading = state.isLoadingArchDetail,
                iconCache = component.iconCache,
                onCopyText = copyToClipboard,
                onGoBack = { component.handleBack() },
            )
            return
        }

        AppManagerSubPage.Main -> Unit
    }

    val searchFieldState = rememberTextFieldState(initialText = state.searchQuery)
    LaunchedEffect(searchFieldState) {
        snapshotFlow { searchFieldState.text.toString() }.collect { text ->
            component.updateSearchQuery(text)
        }
    }
    LaunchedEffect(state.isSearchVisible) {
        if (!state.isSearchVisible && searchFieldState.text.isNotEmpty()) {
            searchFieldState.clearText()
        }
    }

    val displayedApps = remember(
        state.allApps,
        state.selectedTab,
        state.sortOption,
        state.onlySplitApks,
        state.searchQuery,
    ) {
        if (state.selectedTab == AppManagerTab.ARCHITECTURE) return@remember emptyList()
        val query = state.searchQuery.trim()
        val filtered = state.allApps.filter { app ->
            val tabMatches = when (state.selectedTab) {
                AppManagerTab.USER -> !app.isSystemApp
                AppManagerTab.SYSTEM -> app.isSystemApp
                AppManagerTab.ARCHITECTURE -> false
            }
            if (!tabMatches) return@filter false
            if (state.onlySplitApks && !app.isSplitApk) return@filter false
            if (query.isNotEmpty()) {
                app.appName.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true)
            } else {
                true
            }
        }
        when (state.sortOption) {
            AppSortOption.SIZE_DESC -> filtered.sortedByDescending { it.apkSizeBytes }
            AppSortOption.NAME_ASC -> filtered.sortedBy { it.appName.lowercase() }
            AppSortOption.UPDATE_TIME_DESC -> filtered.sortedByDescending { it.lastUpdateTime }
            AppSortOption.INSTALL_TIME_DESC -> filtered.sortedByDescending { it.firstInstallTime }
        }
    }

    val totalApkSizeBytes = remember(displayedApps) {
        displayedApps.sumOf { it.apkSizeBytes }
    }
    val uninstallableSelectedCount = remember(state.allApps, state.selectedPackages) {
        if (state.selectedPackages.isEmpty()) 0
        else state.allApps.count { it.packageName in state.selectedPackages && it.canUninstall }
    }
    val cacheWindow = remember {
        LazyLayoutCacheWindow(aheadFraction = 0.6f, behindFraction = 0.3f)
    }

    val bottomNavItems = listOf(
        BottomNavItem(
            id = AppManagerTab.USER.route,
            label = stringResource(R.string.app_manager_tab_user),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineApp,
        ),
        BottomNavItem(
            id = AppManagerTab.SYSTEM.route,
            label = stringResource(R.string.app_manager_tab_system),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettings,
        ),
        BottomNavItem(
            id = AppManagerTab.ARCHITECTURE.route,
            label = stringResource(R.string.app_manager_arch_overview),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMarkupLayers,
        ),
    )

    BaseScreen(
        title = stringResource(CoreR.string.app_manager),
        showNavigationBarsPadding = false,
        onGoBack = {
            if (!component.handleBack()) {
                component.onGoBack()
            }
        },
        actions = {
            GlassIconButton(onClick = component::toggleSearch) {
                Icon(
                    imageVector = if (state.isSearchVisible) {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineClose
                    } else {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearch
                    },
                    contentDescription = stringResource(CoreR.string.search),
                )
            }
            GlassIconButton(onClick = component::refresh) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSync,
                    contentDescription = stringResource(R.string.app_manager_refresh),
                )
            }
        },
        bottomBar = {
            AnimatedContent(
                targetState = state.isMultiSelectMode && state.selectedTab != AppManagerTab.ARCHITECTURE,
                label = "appManagerBottomBar",
            ) { inMultiSelect ->
                if (inMultiSelect) {
                    MultiSelectBottomBar(
                        selectedCount = state.selectedPackages.size,
                        uninstallableCount = uninstallableSelectedCount,
                        allSelected = displayedApps.isNotEmpty() &&
                            displayedApps.all { it.packageName in state.selectedPackages },
                        isBusy = state.isBusyExporting,
                        onToggleSelectAll = {
                            component.selectAll(displayedApps.map { it.packageName })
                        },
                        onUninstallSelected = component::requestUninstallSelected,
                        onExtractSelected = component::extractSelectedApks,
                        onCancel = component::exitMultiSelect,
                    )
                } else {
                    BottomNavigationBar(
                        items = bottomNavItems,
                        selectedItemId = state.selectedTab.route,
                        onItemClick = { item ->
                            component.selectTab(AppManagerTab.fromRoute(item.id))
                        },
                    )
                }
            }
        },
        foreground = {
            if (state.isBusyExporting) {
                ExportBusyOverlay()
            }
        },
    ) {
        AnimatedVisibility(visible = state.isSearchVisible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal)
                    .padding(top = 4.dp, bottom = 6.dp),
            ) {
                GlassSearchTextField(
                    state = searchFieldState,
                    placeholder = stringResource(R.string.app_manager_search_placeholder),
                )
            }
        }

        if (state.selectedTab == AppManagerTab.ARCHITECTURE) {
            ArchitectureOverviewContent(
                progress = state.archOverviewProgress,
                selectedFilter = state.archOverviewFilter,
                searchQuery = state.searchQuery,
                iconCache = component.iconCache,
                onSelectFilter = component::setArchOverviewFilter,
                onOpenDetail = component::openArchitectureDetail,
                modifier = Modifier.weight(1f),
            )
        } else {
            // 精简单行头部：左侧统计，右侧排序 / 仅多包 / 多选
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal)
                    .padding(top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(
                        R.string.app_manager_summary_format,
                        displayedApps.size,
                        AppManagerFormatters.formatBytes(totalApkSizeBytes),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                FlexBox(
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                        columnGap(6.dp)
                        rowGap(6.dp)
                    },
                ) {
                    GlassFilterChip(
                        selected = false,
                        onClick = component::openSortSheet,
                        leadingIcon = {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSort,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(sortChipLabelRes(state.sortOption)),
                                maxLines = 1,
                            )
                        },
                    )
                    GlassFilterChip(
                        selected = state.onlySplitApks,
                        onClick = component::toggleOnlySplit,
                        label = {
                            Text(
                                text = stringResource(R.string.app_manager_filter_split_only),
                                maxLines = 1,
                            )
                        },
                    )
                    GlassFilterChip(
                        selected = state.isMultiSelectMode,
                        onClick = component::toggleMultiSelect,
                        label = {
                            Text(
                                text = stringResource(R.string.app_manager_multi_select),
                                maxLines = 1,
                            )
                        },
                    )
                }
            }

            if (state.isLoading) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                }
            } else {
                GlassPullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = component::refresh,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    if (displayedApps.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.app_manager_empty_apps),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 160.dp),
                            cacheWindow = cacheWindow,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = AppTheme.dimens.pageHorizontal,
                                end = AppTheme.dimens.pageHorizontal,
                                top = 2.dp,
                                bottom = 16.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = displayedApps,
                                key = { it.packageName },
                                contentType = { "app_card" },
                            ) { app ->
                                val isSelected = app.packageName in state.selectedPackages
                                AppGridCard(
                                    app = app,
                                    iconCache = component.iconCache,
                                    isMultiSelectMode = state.isMultiSelectMode,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (state.isMultiSelectMode) {
                                            component.togglePackageSelection(app.packageName)
                                        } else {
                                            component.openActionSheet(app)
                                        }
                                    },
                                    onLongClick = {
                                        if (!state.isMultiSelectMode) {
                                            component.enterMultiSelectWith(app.packageName)
                                        } else {
                                            component.togglePackageSelection(app.packageName)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    AppActionBottomSheet(
        app = state.activeActionApp,
        iconCache = component.iconCache,
        onDismiss = component::dismissActionSheet,
        onCopyText = copyToClipboard,
        onOpenApp = { app ->
            component.dismissActionSheet()
            if (!launchApp(context, app.packageName)) {
                AppToastHost.showToast(openFailedText)
            }
        },
        onExtractApk = component::extractApk,
        onShareApp = component::shareApk,
        onExtractIcon = component::extractIcon,
        onShowAppInfo = component::openAppInfo,
        onOpenSystemDetails = { app ->
            component.dismissActionSheet()
            openSystemAppDetails(context, app.packageName)
        },
        onUninstallApp = component::requestUninstall,
        onOpenArchitecture = component::openArchitectureDetail,
    )

    AppInfoBottomSheet(
        app = state.infoApp,
        extra = state.infoExtra,
        isLoading = state.isLoadingInfo,
        onDismiss = component::dismissAppInfo,
        onCopyText = copyToClipboard,
    )

    AppSortBottomSheet(
        visible = state.showSortSheet,
        selectedOption = state.sortOption,
        onSelect = component::setSortOption,
        onDismiss = component::dismissSortSheet,
    )
}

@Composable
private fun MultiSelectBottomBar(
    selectedCount: Int,
    uninstallableCount: Int,
    allSelected: Boolean,
    isBusy: Boolean,
    onToggleSelectAll: () -> Unit,
    onUninstallSelected: () -> Unit,
    onExtractSelected: () -> Unit,
    onCancel: () -> Unit,
) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        style = GlassStyle.Thick,
        borderWidth = 0.dp,
    ) {
        FlexBox(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 12.dp),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.End)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            GlassTonalButton(
                onClick = onToggleSelectAll,
                enabled = !isBusy,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCheckCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (allSelected) {
                        stringResource(R.string.app_manager_deselect_all)
                    } else {
                        stringResource(R.string.app_manager_select_all)
                    },
                )
            }
            GlassTonalButton(
                onClick = onCancel,
                enabled = !isBusy,
            ) {
                Text(text = stringResource(R.string.app_manager_cancel))
            }
            if (uninstallableCount > 0) {
                GlassTonalButton(
                    onClick = onUninstallSelected,
                    enabled = !isBusy,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.app_manager_uninstall_selected, uninstallableCount),
                    )
                }
            }
            GlassButton(
                onClick = onExtractSelected,
                enabled = selectedCount > 0 && !isBusy,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineArchive,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.app_manager_extract_selected, selectedCount),
                )
            }
        }
    }
}

@Composable
private fun ExportBusyOverlay() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            style = GlassStyle.Dense,
            borderWidth = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                Text(
                    text = stringResource(R.string.app_manager_exporting),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

private fun sortChipLabelRes(option: AppSortOption): Int = when (option) {
    AppSortOption.SIZE_DESC -> R.string.app_manager_sort_chip_size
    AppSortOption.NAME_ASC -> R.string.app_manager_sort_chip_name
    AppSortOption.UPDATE_TIME_DESC -> R.string.app_manager_sort_chip_update
    AppSortOption.INSTALL_TIME_DESC -> R.string.app_manager_sort_chip_install
}

private fun launchApp(context: Context, packageName: String): Boolean {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

private fun openSystemAppDetails(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Throwable) {
        // 极端定制 ROM 无系统详情页时静默兜底
    }
}

private fun launchShareIntent(
    context: Context,
    uri: Uri,
    mimeType: String,
    chooserTitle: String,
) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(chooser)
    } catch (_: Throwable) {
        // 无可用分享目标时静默兜底
    }
}
