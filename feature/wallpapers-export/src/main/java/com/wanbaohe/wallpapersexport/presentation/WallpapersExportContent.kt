/*
 * OneBox is a free AI agent and toolbox for Android
 * This file is part of OneBox, a derivative work based on
 * ImageToolbox (https://github.com/T8RIN/ImageToolbox) by T8RIN.
 *
 * Copyright (c) 2025 T8RIN (Malik Mukhametzyanov)
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file has been modified from the original ImageToolbox source.
 *
 * Origin: ImageToolbox derivative, modified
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

package com.wanbaohe.wallpapersexport.presentation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.core.R as OneBoxRes
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportCapabilities
import com.t8rin.imagetoolbox.core.domain.image.export.ImageExportSummary
import com.t8rin.imagetoolbox.core.domain.image.export.imageExportConfigOf
import com.t8rin.imagetoolbox.core.domain.image.export.toQuality
import com.t8rin.imagetoolbox.core.domain.image.model.ImageFormat
import com.t8rin.imagetoolbox.core.resources.Icons as CoreIcons
import com.t8rin.imagetoolbox.core.resources.R as CoreRes
import com.t8rin.imagetoolbox.core.resources.icons.ImageEdit
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAlbum
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLandscape
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePortrait
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWallpapersExport
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.base.ui.button.PrimaryButton
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.helper.ContextUtils.isInstalledFromPlayStore
import com.wanbaohe.core.ui.utils.provider.rememberCurrentLifecycleEvent
import com.wanbaohe.core.ui.widget.dialogs.LoadingDialog
import com.wanbaohe.core.ui.widget.editor.CollapsibleFloatingBar
import com.wanbaohe.core.ui.widget.editor.EditorPagedPanel
import com.wanbaohe.core.ui.widget.editor.EditorPanelTab
import com.wanbaohe.core.ui.widget.editor.GlassEditorBottomChrome
import com.wanbaohe.core.ui.widget.editor.GlassEditorTab
import com.wanbaohe.core.ui.widget.enhanced.EnhancedDropdownMenu
import com.wanbaohe.core.ui.widget.enhanced.EnhancedIconButton
import com.wanbaohe.core.ui.widget.export.ImageExportSheet
import com.wanbaohe.core.ui.widget.export.rememberExportSaveLocationState
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.core.ui.widget.other.FeatureNotAvailableContent
import com.wanbaohe.core.ui.widget.sheets.ProcessImagesPreferenceSheet
import com.wanbaohe.core.ui.widget.sheets.ZoomModalSheet
import com.wanbaohe.core.ui.widget.text.marquee
import com.wanbaohe.core.ui.widget.utils.AutoContentBasedColors
import com.wanbaohe.wallpapersexport.domain.model.BingWallpaperOrientation
import com.wanbaohe.wallpapersexport.domain.model.WallpapersResult
import com.wanbaohe.wallpapersexport.presentation.components.BingWallpapersPane
import com.wanbaohe.wallpapersexport.presentation.components.WallpapersControls
import com.wanbaohe.wallpapersexport.presentation.components.WallpapersPreview
import com.wanbaohe.wallpapersexport.presentation.screenLogic.WallpapersExportComponent
import java.util.Locale

private const val TAB_SELECT = "select"

private enum class WallpapersMainTab {
    BING,
    DEVICE_EXPORT,
}

@Composable
fun WallpapersExportContent(
    component: WallpapersExportComponent,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val currentLocale = remember(configuration) {
        configuration.locales.get(0) ?: Locale.getDefault()
    }
    val isPlayStoreBuild = remember(context) { context.isInstalledFromPlayStore() }

    var activeMainTab by rememberSaveable { mutableStateOf(WallpapersMainTab.BING) }

    LaunchedEffect(currentLocale.toLanguageTag()) {
        component.loadBingWallpapers(locale = currentLocale)
    }

    val lifecycleEvent = rememberCurrentLifecycleEvent()
    LaunchedEffect(lifecycleEvent, activeMainTab, isPlayStoreBuild) {
        if (activeMainTab == WallpapersMainTab.DEVICE_EXPORT && !isPlayStoreBuild) {
            component.loadWallpapers()
        }
    }

    if (activeMainTab == WallpapersMainTab.DEVICE_EXPORT) {
        AutoContentBasedColors(component.wallpapers.firstOrNull()?.imageUri)
    }

    val immersiveModeState = rememberImmersiveModeState()
    var activeBottomTab by rememberSaveable { mutableStateOf<String?>(null) }
    var floatingBarExpanded by rememberSaveable { mutableStateOf(true) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showExportSheet by rememberSaveable { mutableStateOf(false) }
    var showZoomSheet by rememberSaveable { mutableStateOf(false) }
    var editSheetData by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val saveLocation = rememberExportSaveLocationState()

    val hasWallpapers = component.wallpapers.isNotEmpty()
    val hasSelection = component.selectedImages.isNotEmpty()
    val isExportEnabled = hasSelection && !component.isSaving
    val zoomUri = component.selectedImages.firstOrNull()?.let { idx ->
        component.wallpapers.getOrNull(idx)?.imageUri
    } ?: component.wallpapers.firstOrNull { !it.imageUri.isNullOrBlank() }?.imageUri

    val onBack: () -> Unit = {
        when {
            activeMainTab == WallpapersMainTab.DEVICE_EXPORT && activeBottomTab != null -> {
                activeBottomTab = null
            }

            activeMainTab == WallpapersMainTab.DEVICE_EXPORT && immersiveModeState.isImmersive -> {
                immersiveModeState.exitImmersive()
            }

            else -> component.onGoBack()
        }
    }

    val keyboardBottomPadding = with(LocalDensity.current) {
        WindowInsets.ime.getBottom(this).toDp()
    }

    val bottomTabs = listOf(
        GlassEditorTab(
            id = TAB_SELECT,
            label = stringResource(CoreRes.string.wallpapers_export),
            icon = CoreIcons.Outlined.LineAlbum,
        ),
    )

    val bingTabLabel = stringResource(OneBoxRes.string.bing_wallpapers)
    val deviceExportTabLabel = stringResource(OneBoxRes.string.device_wallpapers_export)
    val mainNavItems = remember(bingTabLabel, deviceExportTabLabel) {
        listOf(
            BottomNavItem(
                id = WallpapersMainTab.BING.name,
                label = bingTabLabel,
                icon = CoreIcons.Outlined.LinePhotoLibrary,
            ),
            BottomNavItem(
                id = WallpapersMainTab.DEVICE_EXPORT.name,
                label = deviceExportTabLabel,
                icon = CoreIcons.Outlined.LineWallpapersExport,
            ),
        )
    }

    BaseScreen(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = keyboardBottomPadding),
        title = stringResource(
            if (activeMainTab == WallpapersMainTab.BING) {
                OneBoxRes.string.bing_wallpapers
            } else {
                CoreRes.string.wallpapers_export
            }
        ),
        onGoBack = onBack,
        showNavigationBarsPadding = false,
        isShowDefaultActions = false,
        immersiveModeState = if (activeMainTab == WallpapersMainTab.DEVICE_EXPORT) {
            immersiveModeState
        } else {
            null
        },
        actions = {
            if (activeMainTab == WallpapersMainTab.BING) {
                val isPortrait = component.bingOrientation == BingWallpaperOrientation.PORTRAIT
                GlassIconButton(onClick = component::toggleBingOrientation) {
                    Icon(
                        imageVector = if (isPortrait) {
                            CoreIcons.Outlined.LineLandscape
                        } else {
                            CoreIcons.Outlined.LinePortrait
                        },
                        contentDescription = stringResource(
                            if (isPortrait) {
                                OneBoxRes.string.wallpaper_orientation_landscape
                            } else {
                                OneBoxRes.string.wallpaper_orientation_portrait
                            }
                        ),
                    )
                }
            } else if (!isPlayStoreBuild && hasWallpapers) {
                Box {
                    GlassIconButton(onClick = { showMoreMenu = true }) {
                        Icon(
                            imageVector = CoreIcons.Outlined.LineMore,
                            contentDescription = stringResource(CoreRes.string.edit),
                        )
                    }
                    EnhancedDropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.share)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.LineShare, contentDescription = null)
                            },
                            enabled = isExportEnabled,
                            onClick = {
                                showMoreMenu = false
                                component.performSharing(AppToastHost::showConfetti)
                            },
                        )
                        if (component.wallpapers.size == 1) {
                            DropdownMenuItem(
                                text = { Text(stringResource(CoreRes.string.copy)) },
                                leadingIcon = {
                                    Icon(CoreIcons.Outlined.LineCopy, contentDescription = null)
                                },
                                enabled = isExportEnabled,
                                onClick = {
                                    showMoreMenu = false
                                    component.cacheImages { it.firstOrNull()?.let(Clipboard::copy) }
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.edit)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.ImageEdit, contentDescription = null)
                            },
                            enabled = isExportEnabled,
                            onClick = {
                                showMoreMenu = false
                                component.cacheImages { editSheetData = it }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(CoreRes.string.refresh)) },
                            leadingIcon = {
                                Icon(CoreIcons.Outlined.Refresh, contentDescription = null)
                            },
                            onClick = {
                                showMoreMenu = false
                                component.loadWallpapers()
                            },
                        )
                    }
                }
            }
        },
    ) {
        when (activeMainTab) {
            WallpapersMainTab.BING -> {
                BingWallpapersPane(
                    state = component.bingWallpapersState,
                    orientation = component.bingOrientation,
                    selectedCategoryId = component.bingCategoryId,
                    isRefreshing = component.bingWallpapersRefreshing,
                    onCategoryChange = component::setBingCategory,
                    onWallpaperClick = component::openBingWallpaperInViewer,
                    onPortraitVariantFailed = component::markPortraitVariantFailed,
                    onRetry = {
                        component.loadBingWallpapers(
                            locale = currentLocale,
                            forceRefresh = true,
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }

            WallpapersMainTab.DEVICE_EXPORT -> {
                if (isPlayStoreBuild) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        FeatureNotAvailableContent(
                            title = {
                                Text(
                                    text = stringResource(CoreRes.string.wallpapers_export),
                                    modifier = Modifier.marquee(),
                                )
                            },
                            onGoBack = { activeMainTab = WallpapersMainTab.BING },
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (activeBottomTab != null) {
                                        activeBottomTab = null
                                    } else if (hasWallpapers) {
                                        immersiveModeState.toggle()
                                    }
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (hasWallpapers) {
                            WallpapersPreview(
                                component = component,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 56.dp),
                            )

                            if (immersiveModeState.isUiVisible) {
                                CollapsibleFloatingBar(
                                    expanded = floatingBarExpanded,
                                    onExpandedChange = { floatingBarExpanded = it },
                                    expandContentDescription = stringResource(CoreRes.string.edit),
                                    collapseContentDescription = stringResource(CoreRes.string.close),
                                    collapsedIcon = CoreIcons.Outlined.LineTune,
                                    collapseIcon = CoreIcons.Outlined.LineKeyboardArrowUp,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 8.dp),
                                ) {
                                    if (!zoomUri.isNullOrBlank()) {
                                        EnhancedIconButton(
                                            onClick = { showZoomSheet = true },
                                            modifier = Modifier.size(38.dp),
                                        ) {
                                            Icon(
                                                imageVector = CoreIcons.Outlined.LineZoomIn,
                                                contentDescription = stringResource(CoreRes.string.zoom),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }

                                    EnhancedIconButton(
                                        onClick = component::loadWallpapers,
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Icon(
                                            imageVector = CoreIcons.Outlined.Refresh,
                                            contentDescription = stringResource(CoreRes.string.refresh),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                WallpapersControls(component = component)
                                if (component.wallpapersState is WallpapersResult.Failed.NoPermissions) {
                                    PrimaryButton(
                                        text = stringResource(CoreRes.string.refresh),
                                        onClick = component::loadWallpapers,
                                        icon = {
                                            Icon(
                                                imageVector = CoreIcons.Outlined.Refresh,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.width(16.dp),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (hasWallpapers) {
                        AnimatedVisibility(visible = immersiveModeState.isUiVisible) {
                            GlassEditorBottomChrome(
                                tabs = bottomTabs,
                                activeTabId = activeBottomTab,
                                onTabClick = { tabId ->
                                    activeBottomTab = if (activeBottomTab == tabId) null else tabId
                                },
                                maxPanelHeight = 200.dp,
                                navigationBarsPadding = false,
                                trailingAction = {
                                    PrimaryButton(
                                        text = stringResource(CoreRes.string.save),
                                        enable = isExportEnabled,
                                        onClick = { showExportSheet = true },
                                        icon = {
                                            Icon(
                                                imageVector = CoreIcons.Outlined.LineSave,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.width(16.dp),
                                            )
                                        },
                                    )
                                },
                                panelContent = {
                                    val tabLabel = stringResource(CoreRes.string.wallpapers_export)
                                    EditorPagedPanel(
                                        tabs = remember(tabLabel) {
                                            listOf(EditorPanelTab(id = TAB_SELECT, label = tabLabel))
                                        },
                                        userScrollEnabled = false,
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            component.wallpapers.forEachIndexed { index, wallpaper ->
                                                val selected = index in component.selectedImages
                                                GlassFilterChip(
                                                    selected = selected,
                                                    onClick = { component.toggleSelection(index) },
                                                    enabled = !wallpaper.imageUri.isNullOrBlank(),
                                                    label = { Text(stringResource(wallpaper.nameRes)) },
                                                )
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        BottomNavigationBar(
            items = mainNavItems,
            selectedItemId = activeMainTab.name,
            onItemClick = { item ->
                val nextTab = WallpapersMainTab.valueOf(item.id)
                if (nextTab != activeMainTab) {
                    activeMainTab = nextTab
                    activeBottomTab = null
                    immersiveModeState.exitImmersive()
                }
            },
            showBar = activeMainTab == WallpapersMainTab.BING || immersiveModeState.isUiVisible,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    ImageExportSheet(
        visible = showExportSheet,
        config = imageExportConfigOf(
            format = component.imageFormat,
            quality = component.quality,
        ),
        capabilities = ImageExportCapabilities(
            formats = ImageFormat.entries,
            supportsSaveLocation = true,
        ),
        summary = ImageExportSummary(
            itemCount = component.selectedImages.size.coerceAtLeast(1),
        ),
        saveLocation = saveLocation.displayName,
        onChooseSaveLocation = saveLocation.choose,
        onConfigChange = { updated ->
            if (updated.format != component.imageFormat) {
                component.setImageFormat(updated.format)
            }
            val nextQuality = updated.toQuality()
            if (nextQuality != component.quality) {
                component.setQuality(nextQuality)
            }
        },
        onDismiss = { showExportSheet = false },
        onSave = {
            showExportSheet = false
            component.saveBitmaps(
                oneTimeSaveLocationUri = saveLocation.uri,
                onResult = component::parseSaveResults,
            )
        },
        onShare = {
            showExportSheet = false
            component.performSharing(AppToastHost::showConfetti)
        },
        saveEnabled = isExportEnabled,
        shareEnabled = isExportEnabled,
    )

    ZoomModalSheet(
        data = zoomUri,
        visible = showZoomSheet,
        onDismiss = { showZoomSheet = false },
    )

    ProcessImagesPreferenceSheet(
        uris = editSheetData,
        visible = editSheetData.isNotEmpty(),
        onDismiss = { editSheetData = emptyList() },
        onNavigate = component.onNavigate,
    )

    LoadingDialog(
        visible = activeMainTab == WallpapersMainTab.DEVICE_EXPORT &&
            !isPlayStoreBuild &&
            (component.isSaving || component.wallpapersState is WallpapersResult.Loading),
        done = component.done,
        left = component.left,
        onCancelLoading = component::cancelSaving,
        canCancel = component.isSaving,
    )
}
