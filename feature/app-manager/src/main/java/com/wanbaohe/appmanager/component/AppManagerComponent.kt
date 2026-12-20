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

package com.wanbaohe.appmanager.component

import androidx.compose.runtime.Immutable
import com.arkivanov.decompose.ComponentContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.appmanager.data.AppIconCache
import com.wanbaohe.appmanager.domain.AppArchitectureReport
import com.wanbaohe.appmanager.domain.AppExportResult
import com.wanbaohe.appmanager.domain.AppExtraInfo
import com.wanbaohe.appmanager.domain.AppManagerService
import com.wanbaohe.appmanager.domain.AppManagerTab
import com.wanbaohe.appmanager.domain.AppSortOption
import com.wanbaohe.appmanager.domain.ArchOverviewFilter
import com.wanbaohe.appmanager.domain.ArchitectureScanProgress
import com.wanbaohe.appmanager.domain.InstalledAppInfo
import com.wanbaohe.appmanager.domain.PreparedShareFile
import com.wanbaohe.core.ui.utils.BaseComponent
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
sealed interface AppManagerSubPage {
    data object Main : AppManagerSubPage
    data class ArchitectureDetail(val app: InstalledAppInfo) : AppManagerSubPage
}

@Immutable
data class AppManagerUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val allApps: List<InstalledAppInfo> = emptyList(),
    val selectedTab: AppManagerTab = AppManagerTab.USER,
    val sortOption: AppSortOption = AppSortOption.SIZE_DESC,
    val onlySplitApks: Boolean = false,
    val isMultiSelectMode: Boolean = false,
    val selectedPackages: Set<String> = emptySet(),
    val isSearchVisible: Boolean = false,
    val searchQuery: String = "",
    val activeActionApp: InstalledAppInfo? = null,
    val showSortSheet: Boolean = false,
    val infoApp: InstalledAppInfo? = null,
    val infoExtra: AppExtraInfo? = null,
    val isLoadingInfo: Boolean = false,
    val subPage: AppManagerSubPage = AppManagerSubPage.Main,
    val archOverviewProgress: ArchitectureScanProgress? = null,
    val archOverviewFilter: ArchOverviewFilter = ArchOverviewFilter.ALL,
    val archDetailReport: AppArchitectureReport? = null,
    val isLoadingArchDetail: Boolean = false,
    val isBusyExporting: Boolean = false,
)

sealed interface AppManagerEvent {
    data class ExportSuccess(val result: AppExportResult.Success, val isIcon: Boolean = false) : AppManagerEvent
    data class ExportFailure(val message: String) : AppManagerEvent
    data class ShareReady(val file: PreparedShareFile) : AppManagerEvent
    data class LaunchUninstall(val packageName: String) : AppManagerEvent
}

class AppManagerComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    dispatchersHolder: DispatchersHolder,
    private val service: AppManagerService,
    val iconCache: AppIconCache,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _state = MutableStateFlow(AppManagerUiState())
    val state: StateFlow<AppManagerUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<AppManagerEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AppManagerEvent> = _events.asSharedFlow()

    private val uninstallQueue = ArrayDeque<String>()
    private var loadJob: Job? = null
    private var infoJob: Job? = null
    private var archOverviewJob: Job? = null
    private var archDetailJob: Job? = null

    init {
        loadApps(isRefresh = false)
    }

    fun refresh() {
        val onArchTab = _state.value.selectedTab == AppManagerTab.ARCHITECTURE
        loadApps(isRefresh = true, rescanArchAfterLoad = onArchTab)
    }

    private fun loadApps(isRefresh: Boolean, rescanArchAfterLoad: Boolean = false) {
        loadJob?.cancel()
        loadJob = componentScope.launch {
            _state.update {
                it.copy(
                    isLoading = !isRefresh && it.allApps.isEmpty(),
                    isRefreshing = isRefresh,
                )
            }
            val apps = runCatching { service.loadInstalledApps() }.getOrDefault(emptyList())
            val validPkgs = apps.mapTo(HashSet(apps.size)) { it.packageName }
            _state.update { current ->
                current.copy(
                    isLoading = false,
                    isRefreshing = false,
                    allApps = apps,
                    selectedPackages = current.selectedPackages.filterTo(HashSet()) { it in validPkgs },
                )
            }
            if (rescanArchAfterLoad || _state.value.selectedTab == AppManagerTab.ARCHITECTURE) {
                startArchitectureScan(apps = apps, forceRescan = rescanArchAfterLoad)
            }
        }
    }

    fun selectTab(tab: AppManagerTab) {
        _state.update { current ->
            current.copy(
                selectedTab = tab,
                isMultiSelectMode = false,
                selectedPackages = emptySet(),
            )
        }
        if (tab == AppManagerTab.ARCHITECTURE) {
            startArchitectureScan(apps = _state.value.allApps, forceRescan = false)
        }
    }

    fun rescanArchitectureOverview() {
        startArchitectureScan(apps = _state.value.allApps, forceRescan = true)
    }

    private fun startArchitectureScan(apps: List<InstalledAppInfo>, forceRescan: Boolean) {
        if (apps.isEmpty() && _state.value.isLoading) return
        val existing = _state.value.archOverviewProgress
        if (!forceRescan && existing != null && existing.isComplete && existing.total == apps.size) {
            return
        }
        archOverviewJob?.cancel()
        archOverviewJob = componentScope.launch {
            service.scanArchitectureOverview(apps).collect { progress ->
                _state.update { it.copy(archOverviewProgress = progress) }
            }
        }
    }

    fun openSortSheet() {
        _state.update { it.copy(showSortSheet = true) }
    }

    fun dismissSortSheet() {
        _state.update { it.copy(showSortSheet = false) }
    }

    fun setSortOption(option: AppSortOption) {
        _state.update { it.copy(sortOption = option, showSortSheet = false) }
    }

    fun toggleOnlySplit() {
        _state.update { it.copy(onlySplitApks = !it.onlySplitApks) }
    }

    fun toggleMultiSelect() {
        _state.update { current ->
            val nextMode = !current.isMultiSelectMode
            current.copy(
                isMultiSelectMode = nextMode,
                selectedPackages = if (nextMode) current.selectedPackages else emptySet(),
            )
        }
    }

    fun enterMultiSelectWith(packageName: String) {
        _state.update { current ->
            current.copy(
                isMultiSelectMode = true,
                selectedPackages = current.selectedPackages + packageName,
            )
        }
    }

    fun togglePackageSelection(packageName: String) {
        _state.update { current ->
            val next = if (packageName in current.selectedPackages) {
                current.selectedPackages - packageName
            } else {
                current.selectedPackages + packageName
            }
            current.copy(selectedPackages = next)
        }
    }

    fun selectAll(packages: Collection<String>) {
        _state.update { current ->
            val allSelected = packages.isNotEmpty() && packages.all { it in current.selectedPackages }
            current.copy(
                selectedPackages = if (allSelected) emptySet() else packages.toSet(),
            )
        }
    }

    fun exitMultiSelect() {
        _state.update { it.copy(isMultiSelectMode = false, selectedPackages = emptySet()) }
    }

    fun toggleSearch() {
        _state.update { current ->
            val next = !current.isSearchVisible
            current.copy(
                isSearchVisible = next,
                searchQuery = if (next) current.searchQuery else "",
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun openActionSheet(app: InstalledAppInfo) {
        _state.update { it.copy(activeActionApp = app) }
    }

    fun dismissActionSheet() {
        _state.update { it.copy(activeActionApp = null) }
    }

    fun openAppInfo(app: InstalledAppInfo) {
        infoJob?.cancel()
        _state.update {
            it.copy(
                activeActionApp = null,
                infoApp = app,
                infoExtra = null,
                isLoadingInfo = true,
            )
        }
        infoJob = componentScope.launch {
            val extra = runCatching { service.loadAppExtraInfo(app) }.getOrNull()
            _state.update {
                if (it.infoApp?.packageName == app.packageName) {
                    it.copy(infoExtra = extra, isLoadingInfo = false)
                } else {
                    it
                }
            }
        }
    }

    fun dismissAppInfo() {
        infoJob?.cancel()
        _state.update { it.copy(infoApp = null, infoExtra = null, isLoadingInfo = false) }
    }

    fun setArchOverviewFilter(filter: ArchOverviewFilter) {
        _state.update { it.copy(archOverviewFilter = filter) }
    }

    fun openArchitectureDetail(app: InstalledAppInfo) {
        archDetailJob?.cancel()
        _state.update {
            it.copy(
                activeActionApp = null,
                subPage = AppManagerSubPage.ArchitectureDetail(app = app),
                archDetailReport = null,
                isLoadingArchDetail = true,
            )
        }
        archDetailJob = componentScope.launch {
            val report = runCatching { service.analyzeArchitecture(app) }.getOrNull()
            _state.update {
                it.copy(
                    archDetailReport = report,
                    isLoadingArchDetail = false,
                )
            }
        }
    }

    fun handleBack(): Boolean {
        val current = _state.value
        return when (current.subPage) {
            is AppManagerSubPage.ArchitectureDetail -> {
                archDetailJob?.cancel()
                _state.update {
                    it.copy(
                        subPage = AppManagerSubPage.Main,
                        archDetailReport = null,
                        isLoadingArchDetail = false,
                    )
                }
                true
            }

            AppManagerSubPage.Main -> {
                if (current.isMultiSelectMode) {
                    exitMultiSelect()
                    true
                } else if (current.isSearchVisible) {
                    toggleSearch()
                    true
                } else {
                    false
                }
            }
        }
    }

    fun extractApk(app: InstalledAppInfo) {
        if (_state.value.isBusyExporting) return
        _state.update { it.copy(activeActionApp = null, isBusyExporting = true) }
        componentScope.launch {
            val result = service.extractApk(app)
            _state.update { it.copy(isBusyExporting = false) }
            emitExportResult(result, isIcon = false)
        }
    }

    fun extractSelectedApks() {
        val current = _state.value
        if (current.isBusyExporting || current.selectedPackages.isEmpty()) return
        val targets = current.allApps.filter { it.packageName in current.selectedPackages }
        _state.update { it.copy(isBusyExporting = true) }
        componentScope.launch {
            val result = service.extractApksBatch(targets)
            _state.update {
                it.copy(
                    isBusyExporting = false,
                    isMultiSelectMode = false,
                    selectedPackages = emptySet(),
                )
            }
            emitExportResult(result, isIcon = false)
        }
    }

    fun requestUninstall(app: InstalledAppInfo) {
        if (!app.canUninstall) return
        _state.update { it.copy(activeActionApp = null) }
        uninstallQueue.clear()
        uninstallQueue.addLast(app.packageName)
        dispatchNextUninstall()
    }

    fun requestUninstallSelected() {
        val current = _state.value
        val targets = current.allApps
            .filter { it.packageName in current.selectedPackages && it.canUninstall }
            .map { it.packageName }
        if (targets.isEmpty()) return
        _state.update { it.copy(isMultiSelectMode = false, selectedPackages = emptySet()) }
        uninstallQueue.clear()
        targets.forEach { uninstallQueue.addLast(it) }
        dispatchNextUninstall()
    }

    fun onUninstallStepFinished() {
        if (uninstallQueue.isNotEmpty()) {
            dispatchNextUninstall()
        } else {
            loadApps(isRefresh = true)
        }
    }

    private fun dispatchNextUninstall() {
        val nextPkg = uninstallQueue.removeFirstOrNull() ?: return
        _events.tryEmit(AppManagerEvent.LaunchUninstall(nextPkg))
    }

    fun shareApk(app: InstalledAppInfo) {
        if (_state.value.isBusyExporting) return
        _state.update { it.copy(activeActionApp = null, isBusyExporting = true) }
        componentScope.launch {
            val result = service.prepareShareApk(app)
            _state.update { it.copy(isBusyExporting = false) }
            result.onSuccess { prepared ->
                _events.tryEmit(AppManagerEvent.ShareReady(prepared))
            }.onFailure { err ->
                _events.tryEmit(AppManagerEvent.ExportFailure(err.message ?: "Share failed"))
            }
        }
    }

    fun extractIcon(app: InstalledAppInfo) {
        if (_state.value.isBusyExporting) return
        _state.update { it.copy(activeActionApp = null, isBusyExporting = true) }
        componentScope.launch {
            val result = service.extractIcon(app)
            _state.update { it.copy(isBusyExporting = false) }
            emitExportResult(result, isIcon = true)
        }
    }

    private fun emitExportResult(result: AppExportResult, isIcon: Boolean) {
        when (result) {
            is AppExportResult.Success -> _events.tryEmit(AppManagerEvent.ExportSuccess(result, isIcon))
            is AppExportResult.Failure -> _events.tryEmit(AppManagerEvent.ExportFailure(result.errorMessage))
        }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
        ): AppManagerComponent
    }
}
