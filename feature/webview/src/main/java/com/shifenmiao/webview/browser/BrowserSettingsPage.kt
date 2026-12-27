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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.webview.R
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDarkMode
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDevices
import com.t8rin.imagetoolbox.core.resources.icons.line.LineInfo
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePublic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSecurity
import com.t8rin.imagetoolbox.core.resources.icons.line.LineText
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewCompact
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.base.ui.ClearHistoryConfirmDialog
import com.wanbaohe.core.ui.widget.controls.selection.DataSelector
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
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
    val pagePad = AppTheme.dimens.pageHorizontal
    val showClearCacheDialog = remember { mutableStateOf(false) }
    var showCustomUaDialog by remember { mutableStateOf(false) }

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
            .navigationBarsPadding()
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

            // 搜索引擎（复用 DataSelector(wrapItems = true)）
            DataSelector(
                value = settings.currentSearchEngine,
                onValueChange = { engine ->
                    component.updateSettings(settings.copy(searchEngineName = engine.name))
                },
                entries = SearchEngine.all,
                title = stringResource(R.string.browser_search_engine),
                titleIcon = Icons.Outlined.LinePublic,
                itemContentText = { it.name },
                wrapItems = true,
                initialExpanded = true,
                canExpand = false,
                selectedItemColor = scheme.primaryContainer,
            )

            // 浏览器标识 UA（复用 DataSelector(wrapItems = true)）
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
                itemContentText = { if (it.id == BrowserSettings.CUSTOM_PRESET_ID) customLabel else it.displayName },
                itemEqualityDelegate = { a, b -> a.id == b.id },
                wrapItems = true,
                initialExpanded = false,
                canExpand = true,
                selectedItemColor = scheme.primaryContainer,
            )

            // 网页字体大小（修复原空实现，提供实时滑块与预览）
            Column {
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
            }

            // 体验与沉浸感开关组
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
                            icon = Icons.Outlined.LineVolumeUp,
                            title = stringResource(R.string.browser_sound_effects),
                            subtitle = stringResource(R.string.browser_sound_effects_subtitle),
                            checked = settings.enableSoundEffects,
                            onCheckedChange = { component.updateSettings(settings.copy(enableSoundEffects = it)) },
                        )
                    }
                }
            }

            // 隐私与安全
            Column {
                SettingsSectionTitle(stringResource(R.string.browser_section_privacy))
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
                            subtitle = stringResource(R.string.browser_privacy_mode_subtitle),
                            checked = settings.enablePrivacyMode,
                            onCheckedChange = { component.updateSettings(settings.copy(enablePrivacyMode = it)) },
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
                            onClick = { showClearCacheDialog.value = true },
                        )
                    }
                }
            }

            // 关于
            Column {
                SettingsSectionTitle(stringResource(R.string.browser_section_about))
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ThemeCorners(20.dp),
                    style = GlassStyle.Regular,
                    color = scheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    SettingsItem(
                        icon = Icons.Outlined.LineInfo,
                        title = stringResource(R.string.browser_about),
                        subtitle = stringResource(R.string.browser_version, "2.0.0"),
                        onClick = { },
                    )
                }
            }
        }
    }

    ClearHistoryConfirmDialog(
        showDialog = showClearCacheDialog,
        onConfirm = {
            component.clearCache()
            component.clearHistory()
        },
        title = stringResource(R.string.browser_clear_browsing_data),
        message = stringResource(R.string.browser_clear_data_confirm),
        confirmButtonText = stringResource(R.string.browser_clear),
        dismissButtonText = stringResource(R.string.browser_cancel),
    )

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
        Icon(
            imageVector = Icons.Outlined.LineKeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
            tint = scheme.onSurfaceVariant,
        )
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
