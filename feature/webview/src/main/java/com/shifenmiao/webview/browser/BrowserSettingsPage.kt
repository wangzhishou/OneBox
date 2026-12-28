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

package com.shifenmiao.webview.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.webkit.WebViewCompat
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.webview.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBugReport
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDarkMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDevices
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLocHome
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePublic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSecurity
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShield
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewCompact
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineZoomIn
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.webview.browser.ui.BrowserClearDataDialog
import com.wanbaohe.webview.browser.ui.BrowserCustomSearchEngineDialog
import kotlin.math.roundToInt

@Composable
fun BrowserSettingsPage(
    component: BrowserComponent,
    isWideLayout: Boolean = false,
    isTabHost: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val state by component.state.collectAsState()
    val settings = state.settings
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val pagePad = AppTheme.dimens.pageHorizontal

    var showClearDataDialog by remember { mutableStateOf(false) }
    var showCustomUaDialog by remember { mutableStateOf(false) }
    var showCustomEngineDialog by remember { mutableStateOf(false) }
    var showCustomHomeDialog by remember { mutableStateOf(false) }

    val webViewKernelVersion = remember(context) {
        runCatching {
            val pkg = WebViewCompat.getCurrentWebViewPackage(context)
            if (pkg != null) "${pkg.versionName} (${pkg.packageName.substringAfterLast('.')})"
            else "System WebView"
        }.getOrDefault("System WebView")
    }

    val customPreset = remember(settings.customUserAgent) {
        UserAgentPreset(BrowserSettings.CUSTOM_PRESET_ID, "", settings.customUserAgent)
    }
    val allUaEntries = remember(customPreset) { UserAgentPreset.all + customPreset }
    val selectedUaEntry = remember(settings.userAgentPresetId, allUaEntries) {
        allUaEntries.find { it.id == settings.userAgentPresetId } ?: UserAgentPreset.DEFAULT
    }

    // navigationBarsPadding 放在 verticalScroll 外层（Tab 宿主态容器已避让底栏与导航栏）
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (isTabHost) Modifier else Modifier.navigationBarsPadding())
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxWidth()
                .padding(horizontal = pagePad, vertical = 14.dp)
                .padding(
                    bottom = when {
                        isWideLayout -> 28.dp
                        isTabHost -> 24.dp
                        else -> 84.dp
                    }
                ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = stringResource(R.string.browser_settings),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
            )

            // 1. 搜索引擎（含自定义搜索引擎管理）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DataSelector(
                    value = settings.currentSearchEngine,
                    onValueChange = { engine ->
                        component.updateSettings(settings.copy(searchEngineName = engine.name))
                    },
                    entries = settings.allSearchEngines,
                    title = stringResource(R.string.browser_search_engine),
                    titleIcon = Icons.Outlined.LinePublic,
                    itemContentText = { it.name },
                    itemEqualityDelegate = { a, b -> a.name == b.name },
                    wrapItems = true,
                    initialExpanded = true,
                    canExpand = false,
                    selectedItemColor = scheme.primaryContainer,
                )
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.End)
                        columnGap(8.dp)
                        rowGap(6.dp)
                    },
                ) {
                    settings.customSearchEngines.forEach { custom ->
                        GlassFilterChip(
                            selected = false,
                            onClick = { component.removeCustomSearchEngine(custom.name) },
                            label = { Text(custom.name, style = MaterialTheme.typography.labelSmall) },
                            trailingIcon = {
                                Icon(Icons.Outlined.LineClose, null, Modifier.size(14.dp))
                            },
                        )
                    }
                    GlassTonalButton(onClick = { showCustomEngineDialog = true }) {
                        Icon(Icons.Outlined.LineAddCircleOutline, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.browser_add_search_engine))
                    }
                }
            }

            // 2. 启动行为 & 自定义主页
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val startupRestoreLabel = stringResource(R.string.browser_startup_restore)
                val startupStartLabel = stringResource(R.string.browser_startup_start_page)
                val startupHomeLabel = stringResource(R.string.browser_startup_custom_home)
                DataSelector(
                    value = settings.startupMode,
                    onValueChange = { mode ->
                        component.updateSettings(settings.copy(startupMode = mode))
                        if (mode == StartupMode.CUSTOM_HOME && settings.homeUrl.isBlank()) {
                            showCustomHomeDialog = true
                        }
                    },
                    entries = StartupMode.entries,
                    title = stringResource(R.string.browser_startup_mode),
                    titleIcon = Icons.Outlined.LineLocHome,
                    itemContentText = {
                        when (it) {
                            StartupMode.RESTORE_TABS -> startupRestoreLabel
                            StartupMode.START_PAGE -> startupStartLabel
                            StartupMode.CUSTOM_HOME -> startupHomeLabel
                        }
                    },
                    wrapItems = true,
                    initialExpanded = true,
                    canExpand = false,
                    selectedItemColor = scheme.primaryContainer,
                )
                if (settings.startupMode == StartupMode.CUSTOM_HOME) {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ThemeCorners(18.dp),
                        style = GlassStyle.Regular,
                        color = scheme.surfaceContainer,
                        borderWidth = 0.dp,
                    ) {
                        SettingsItem(
                            icon = Icons.Outlined.LineLocHome,
                            title = stringResource(R.string.browser_custom_home_url),
                            subtitle = settings.homeUrl.ifBlank { stringResource(R.string.browser_custom_home_hint) },
                            onClick = { showCustomHomeDialog = true },
                        )
                    }
                }
            }

            // 3. 浏览器标识 UA & 平板桌面版
            val customLabel = stringResource(R.string.browser_custom)
            DataSelector(
                value = selectedUaEntry,
                onValueChange = { preset ->
                    component.updateSettings(settings.copy(userAgentPresetId = preset.id))
                    if (preset.id == BrowserSettings.CUSTOM_PRESET_ID) {
                        showCustomUaDialog = true
                    }
                },
                entries = allUaEntries,
                title = stringResource(R.string.browser_user_agent),
                titleIcon = Icons.Outlined.LineDevices,
                itemContentText = {
                    when (it.id) {
                        BrowserSettings.CUSTOM_PRESET_ID -> customLabel
                        UserAgentPreset.DEFAULT.id -> stringResource(R.string.browser_ua_default)
                        else -> it.displayName
                    }
                },
                itemEqualityDelegate = { a, b -> a.id == b.id },
                wrapItems = true,
                initialExpanded = false,
                canExpand = true,
                selectedItemColor = scheme.primaryContainer,
            )

            // 4. 阅读、字号与显示
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionTitle(stringResource(R.string.browser_section_reading))
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(20.dp),
                    style = GlassStyle.Regular,
                    color = scheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                IconBadge(Icons.Outlined.LineText)
                                Text(
                                    text = stringResource(R.string.browser_text_size),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurface,
                                )
                            }
                            Text(
                                text = "${settings.textSize}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.onPrimaryContainer,
                            )
                        }
                        GlassCustomSlider(
                            value = settings.textSize.toFloat(),
                            onValueChange = { v ->
                                val stepped = ((v / 5f).roundToInt() * 5).coerceIn(75, 150)
                                if (stepped != settings.textSize) {
                                    component.updateSettings(settings.copy(textSize = stepped))
                                }
                            },
                            valueRange = 75f..150f,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = stringResource(R.string.browser_text_size_preview),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = (14f * settings.textSize / 100f).sp,
                            ),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                if (!isWideLayout) {
                    val topBarLabel = stringResource(R.string.browser_bar_pos_top)
                    val bottomBarLabel = stringResource(R.string.browser_bar_pos_bottom)
                    DataSelector(
                        value = settings.addressBarPosition,
                        onValueChange = { pos ->
                            component.updateSettings(settings.copy(addressBarPosition = pos))
                        },
                        entries = AddressBarPosition.entries,
                        title = stringResource(R.string.browser_address_bar_pos),
                        titleIcon = Icons.Outlined.LineTune,
                        itemContentText = {
                            if (it == AddressBarPosition.TOP) topBarLabel else bottomBarLabel
                        },
                        wrapItems = true,
                        initialExpanded = true,
                        canExpand = false,
                        selectedItemColor = scheme.primaryContainer,
                    )
                }

                val imgAlways = stringResource(R.string.browser_img_policy_always)
                val imgWifi = stringResource(R.string.browser_img_policy_wifi)
                val imgNone = stringResource(R.string.browser_img_policy_none)
                DataSelector(
                    value = settings.imageLoadingPolicy,
                    onValueChange = { policy ->
                        component.updateSettings(settings.copy(imageLoadingPolicy = policy))
                    },
                    entries = ImageLoadingPolicy.entries,
                    title = stringResource(R.string.browser_img_policy),
                    titleIcon = Icons.Outlined.LineImage,
                    itemContentText = {
                        when (it) {
                            ImageLoadingPolicy.ALWAYS -> imgAlways
                            ImageLoadingPolicy.WIFI_ONLY -> imgWifi
                            ImageLoadingPolicy.NO_IMAGES -> imgNone
                        }
                    },
                    wrapItems = true,
                    initialExpanded = true,
                    canExpand = false,
                    selectedItemColor = scheme.primaryContainer,
                )

                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(20.dp),
                    style = GlassStyle.Regular,
                    color = scheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Column {
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineZoomIn,
                            title = stringResource(R.string.browser_force_zoom),
                            subtitle = stringResource(R.string.browser_force_zoom_subtitle),
                            checked = settings.forceEnableZoom,
                            onCheckedChange = { component.updateSettings(settings.copy(forceEnableZoom = it)) },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineDevices,
                            title = stringResource(R.string.browser_desktop_on_tablet),
                            subtitle = stringResource(R.string.browser_desktop_on_tablet_subtitle),
                            checked = settings.desktopModeOnTablet,
                            onCheckedChange = { component.updateSettings(settings.copy(desktopModeOnTablet = it)) },
                        )
                    }
                }
            }

            // 5. 体验、媒体与轻脚本
            Column {
                SettingsSectionTitle(stringResource(R.string.browser_section_experience))
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(20.dp),
                    style = GlassStyle.Regular,
                    color = scheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Column {
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineDarkMode,
                            title = stringResource(R.string.browser_force_dark_web),
                            subtitle = stringResource(R.string.browser_force_dark_web_subtitle),
                            checked = settings.forceDarkWebContent,
                            onCheckedChange = { component.updateSettings(settings.copy(forceDarkWebContent = it)) },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineViewCompact,
                            title = stringResource(R.string.browser_auto_hide_bars),
                            subtitle = stringResource(R.string.browser_auto_hide_bars_subtitle),
                            checked = settings.autoHideBarsOnScroll,
                            onCheckedChange = { component.updateSettings(settings.copy(autoHideBarsOnScroll = it)) },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineRestartAlt,
                            title = stringResource(R.string.browser_pull_to_refresh),
                            subtitle = stringResource(R.string.browser_pull_to_refresh_subtitle),
                            checked = settings.pullToRefreshEnabled,
                            onCheckedChange = { component.updateSettings(settings.copy(pullToRefreshEnabled = it)) },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineVolumeUp,
                            title = stringResource(R.string.browser_sound_effects),
                            subtitle = stringResource(R.string.browser_sound_effects_subtitle),
                            checked = settings.enableSoundEffects,
                            onCheckedChange = { component.updateSettings(settings.copy(enableSoundEffects = it)) },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LinePlay,
                            title = stringResource(R.string.browser_block_autoplay),
                            subtitle = stringResource(R.string.browser_block_autoplay_subtitle),
                            checked = settings.mediaPlaybackRequiresUserGesture,
                            onCheckedChange = {
                                component.updateSettings(settings.copy(mediaPlaybackRequiresUserGesture = it))
                            },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LinePlay,
                            title = stringResource(R.string.browser_bg_media_play),
                            subtitle = stringResource(R.string.browser_bg_media_play_subtitle),
                            checked = settings.allowBackgroundMediaPlay,
                            onCheckedChange = {
                                component.updateSettings(settings.copy(allowBackgroundMediaPlay = it))
                            },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineCopy,
                            title = stringResource(R.string.browser_unlock_copy),
                            subtitle = stringResource(R.string.browser_unlock_copy_subtitle),
                            checked = settings.unlockCopyPaste,
                            onCheckedChange = { component.updateSettings(settings.copy(unlockCopyPaste = it)) },
                        )
                        if (state.customSpeedDials != null) {
                            SettingsItem(
                                icon = Icons.Outlined.LineRestartAlt,
                                title = stringResource(R.string.browser_reset_speed_dials),
                                subtitle = stringResource(R.string.browser_reset_speed_dials_subtitle),
                                onClick = { component.saveCustomSpeedDials(null) },
                            )
                        }
                    }
                }
            }

            // 6. 隐私与安全
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSectionTitle(stringResource(R.string.browser_section_privacy))
                val extAsk = stringResource(R.string.browser_ext_policy_ask)
                val extSys = stringResource(R.string.browser_ext_policy_system)
                val extBlock = stringResource(R.string.browser_ext_policy_block)
                DataSelector(
                    value = settings.externalAppPolicy,
                    onValueChange = { policy ->
                        component.updateSettings(settings.copy(externalAppPolicy = policy))
                    },
                    entries = ExternalAppPolicy.entries,
                    title = stringResource(R.string.browser_ext_app_policy),
                    titleIcon = Icons.Outlined.LineOpenInBrowser,
                    itemContentText = {
                        when (it) {
                            ExternalAppPolicy.ASK -> extAsk
                            ExternalAppPolicy.SYSTEM_ONLY -> extSys
                            ExternalAppPolicy.BLOCK_ALL -> extBlock
                        }
                    },
                    wrapItems = true,
                    initialExpanded = true,
                    canExpand = false,
                    selectedItemColor = scheme.primaryContainer,
                )

                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(20.dp),
                    style = GlassStyle.Regular,
                    color = scheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Column {
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineLock,
                            title = stringResource(R.string.browser_privacy_mode),
                            subtitle = stringResource(
                                if (component.supportsNativeIncognitoProfile) {
                                    R.string.browser_privacy_mode_profile_subtitle
                                } else {
                                    R.string.browser_privacy_mode_subtitle
                                }
                            ),
                            checked = settings.enablePrivacyMode,
                            onCheckedChange = { component.togglePrivacyMode() },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineShield,
                            title = stringResource(R.string.browser_block_ads),
                            subtitle = stringResource(R.string.browser_block_ads_subtitle),
                            checked = settings.blockAds,
                            onCheckedChange = { component.updateSettings(settings.copy(blockAds = it)) },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineSecurity,
                            title = stringResource(R.string.browser_block_3p_cookies),
                            subtitle = stringResource(R.string.browser_block_3p_cookies_subtitle),
                            checked = settings.blockThirdPartyCookies,
                            onCheckedChange = { component.updateSettings(settings.copy(blockThirdPartyCookies = it)) },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineShield,
                            title = stringResource(R.string.browser_safe_browsing),
                            subtitle = stringResource(R.string.browser_safe_browsing_subtitle),
                            checked = settings.enableSafeBrowsing,
                            onCheckedChange = { component.updateSettings(settings.copy(enableSafeBrowsing = it)) },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineCode,
                            title = stringResource(R.string.browser_enable_js),
                            subtitle = stringResource(R.string.browser_enable_js_subtitle),
                            checked = settings.enableJavaScript,
                            onCheckedChange = { component.updateSettings(settings.copy(enableJavaScript = it)) },
                        )
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineSecurity,
                            title = stringResource(R.string.browser_clear_on_exit),
                            subtitle = stringResource(R.string.browser_clear_on_exit_subtitle),
                            checked = settings.clearCacheOnExit,
                            onCheckedChange = { component.updateSettings(settings.copy(clearCacheOnExit = it)) },
                        )
                        SettingsItem(
                            icon = Icons.Outlined.LineDeleteOutline,
                            title = stringResource(R.string.browser_clear_browsing_data),
                            subtitle = stringResource(R.string.browser_clear_browsing_data_subtitle),
                            onClick = { showClearDataDialog = true },
                        )
                    }
                }
            }

            // 7. 高级与关于
            Column {
                SettingsSectionTitle(stringResource(R.string.browser_section_about))
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(20.dp),
                    style = GlassStyle.Regular,
                    color = scheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Column {
                        SettingsItemWithSwitch(
                            icon = Icons.Outlined.LineBugReport,
                            title = stringResource(R.string.browser_devtools),
                            subtitle = stringResource(R.string.browser_devtools_subtitle),
                            checked = settings.developerToolsEnabled,
                            onCheckedChange = { component.updateSettings(settings.copy(developerToolsEnabled = it)) },
                        )
                        val aboutSubtitle = "${stringResource(R.string.browser_version, "2.1.0")} · $webViewKernelVersion"
                        val copiedMsg = stringResource(R.string.browser_about_copied)
                        SettingsItem(
                            icon = Icons.Outlined.LineInfo,
                            title = stringResource(R.string.browser_about),
                            subtitle = aboutSubtitle,
                            trailingIcon = Icons.Outlined.LineCopy,
                            onClick = {
                                Clipboard.copy("OneBox Browser $aboutSubtitle")
                                AppToastHost.showToast(copiedMsg)
                            },
                        )
                    }
                }
            }
        }
    }

    BrowserClearDataDialog(
        visible = showClearDataDialog,
        onDismiss = { showClearDataDialog = false },
        onConfirm = { options -> component.clearBrowsingData(options) },
    )

    BrowserCustomSearchEngineDialog(
        visible = showCustomEngineDialog,
        onAdd = { name, url -> component.addCustomSearchEngine(name, url) },
        onDismiss = { showCustomEngineDialog = false },
    )

    if (showCustomHomeDialog) {
        val homeState = rememberTextFieldState(initialText = settings.homeUrl)
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showCustomHomeDialog = false },
            title = { Text(stringResource(R.string.browser_custom_home_url)) },
            text = {
                GlassOutlinedTextField(
                    state = homeState,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.browser_custom_home_hint)) },
                )
            },
            confirmButton = {
                GlassTonalButton(
                    onClick = {
                        component.updateSettings(
                            settings.copy(
                                startupMode = StartupMode.CUSTOM_HOME,
                                homeUrl = homeState.text.toString().trim(),
                            )
                        )
                        showCustomHomeDialog = false
                    },
                ) {
                    Text(stringResource(R.string.browser_confirm))
                }
            },
            dismissButton = {
                GlassTonalButton(onClick = { showCustomHomeDialog = false }) {
                    Text(stringResource(R.string.browser_cancel))
                }
            },
        )
    }

    if (showCustomUaDialog) {
        val uaState = rememberTextFieldState(initialText = settings.customUserAgent)
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = { showCustomUaDialog = false },
            title = { Text(stringResource(R.string.browser_custom_ua)) },
            text = {
                GlassOutlinedTextField(
                    state = uaState,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.browser_custom_ua_hint)) },
                )
            },
            confirmButton = {
                GlassTonalButton(
                    onClick = {
                        component.updateSettings(
                            settings.copy(
                                userAgentPresetId = BrowserSettings.CUSTOM_PRESET_ID,
                                customUserAgent = uaState.text.toString(),
                            )
                        )
                        showCustomUaDialog = false
                    },
                ) {
                    Text(stringResource(R.string.browser_confirm))
                }
            },
            dismissButton = {
                GlassTonalButton(onClick = { showCustomUaDialog = false }) {
                    Text(stringResource(R.string.browser_cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    OneBoxSectionHeader(
        title = text,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
    )
}

@Composable
private fun IconBadge(icon: ImageVector) {
    val scheme = MaterialTheme.colorScheme
    GlassSurface(
        modifier = Modifier.size(38.dp),
        shape = ThemeCorners(12.dp),
        style = GlassStyle.Thin,
        color = scheme.primaryContainer,
        borderWidth = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = scheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailingIcon: ImageVector? = Icons.Outlined.LineKeyboardArrowRight,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                tint = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsItemWithSwitch(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        GlassSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
