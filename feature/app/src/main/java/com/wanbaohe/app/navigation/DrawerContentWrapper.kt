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

package com.wanbaohe.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.entrypoint.ChannelConfigEntryPoint
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.core.BuildConfig
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.Constants.DRAWER_WIDTH
import com.t8rin.imagetoolbox.core.resources.R as CoreR
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawerClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFeatures
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineServerModels
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTune
import com.wanbaohe.core.ui.utils.helper.ContextUtils.getCurrentLocaleString
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.floatingPanelTint
import com.wanbaohe.core.ui.widget.enhanced.isOverlayGlassAvailable
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxGroupDivider
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.theme.ThemePresetSelector
import com.wanbaohe.profile.components.ProfileLogin
import com.wanbaohe.profile.settingItem.ChangeLanguageSheet
import com.wanbaohe.setting.display.screen.DebugEnvironmentSettingItem
import com.wanbaohe.setting.display.screen.DisableRobotSettingItem
import com.wanbaohe.setting.display.screen.FontSizeQuickSettingItem
import com.wanbaohe.setting.display.screen.ItemListStyleSetting
import com.wanbaohe.setting.display.screen.ThemeSettingItem
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Job

@Composable
fun DrawerContentWrapper(
    appComponent: AppComponent,
    onCloseDrawer: () -> Job,
    contentLayoutDirection: LayoutDirection = LayoutDirection.Ltr,
) {
    LocalLayoutDirection.ProvidesValue(contentLayoutDirection) {
        val shape = ThemeCorners(
            topStart = 16.dp,
            bottomStart = 16.dp,
            bottomEnd = 0.dp,
            topEnd = 0.dp
        )
        val containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        Column(
            modifier = Modifier
                .then(
                    if (isOverlayGlassAvailable()) {
                        Modifier.floatingPanelTint(shape, containerColor)
                    } else {
                        Modifier.background(containerColor, shape)
                    }
                )
                .navigationBarsPadding()
                .statusBarsPadding()
                .fillMaxHeight()
                .width(DRAWER_WIDTH)
        ) {
            DrawerMenu(
                modifier = Modifier.weight(1f),
                onCloseDrawer = onCloseDrawer,
                appComponent = appComponent,
            )
        }
    }
}

@Composable
fun DrawerMenu(
    modifier: Modifier = Modifier,
    appComponent: AppComponent,
    onCloseDrawer: () -> Job = { Job() },
) {
    val onNavigate = LocalOnNavigate.current
    val context = LocalContext.current
    val showLanguageSetting = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ChannelConfigEntryPoint::class.java,
        ).getChannelConfig().showLanguageSetting
    }
    val currentLanguage = remember(context) { context.getCurrentLocaleString() }
    var showLanguageSheet by remember { mutableStateOf(false) }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(OneBoxDesignSystem.screenPadding),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "profile_login", contentType = "profile") {
            ProfileLogin(
                onClick = {
                    onCloseDrawer()
                }
            ) {
                // 抽屉的关闭入口:抽屉打开后顶栏被 scrim 盖住,关闭只能这里走。
                GlassIconButton(
                    onClick = { onCloseDrawer() },
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDrawerClose,
                        contentDescription = stringResource(id = R.string.close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 外观与显示: 即改即在抽屉后方的首页实时见效, 聚在首屏最上方
        item(key = "header_settings", contentType = "header") {
            OneBoxSectionHeader(
                title = stringResource(id = R.string.settings),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item(key = "theme_preset", contentType = "theme_preset") {
            ThemePresetSelector(
                onNavigateToThemeSettings = {
                    onCloseDrawer()
                    onNavigate(Screen.ThemeSettings)
                }
            )
        }
        item(key = "theme_mode", contentType = "setting_item") {
            ThemeSettingItem()
        }
        item(key = "item_list_style", contentType = "setting_item") {
            ItemListStyleSetting()
        }
        item(key = "font_size", contentType = "setting_item") {
            FontSizeQuickSettingItem()
        }

        // 快捷控制与高频入口: 轻量单行, 一次性偏好统一收口到「显示设置」
        item(key = "header_quick", contentType = "header") {
            OneBoxSectionHeader(
                title = stringResource(id = R.string.quick_setting),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        item(key = "disable_robot", contentType = "setting_item") {
            DisableRobotSettingItem(appComponent)
        }
        if (showLanguageSetting) {
            item(key = "language", contentType = "nav_entry") {
                DrawerNavEntryItem(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Language,
                    title = stringResource(id = CoreR.string.language),
                    trailingText = currentLanguage,
                    onClick = { showLanguageSheet = true },
                )
            }
        }
        item(key = "ai_models", contentType = "nav_entry") {
            DrawerNavEntryItem(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineServerModels,
                title = stringResource(id = R.string.profile_item_ai_service_and_models),
                onClick = {
                    onCloseDrawer()
                    onNavigate(Screen.AISettings())
                },
            )
        }
        item(key = "display_settings", contentType = "nav_entry") {
            DrawerNavEntryItem(
                icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineTune,
                title = stringResource(id = R.string.profile_item_dispaly),
                onClick = {
                    onCloseDrawer()
                    onNavigate(Screen.DisplaySettings)
                },
            )
        }

        // 调试项沉底, 保证 Debug 包内首屏排布与正式用户一致
        if (BuildConfig.DEBUG) {
            item(key = "debug_divider", contentType = "divider") {
                OneBoxGroupDivider()
            }
            item(key = "debug_env", contentType = "setting_item") {
                DebugEnvironmentSettingItem(appComponent)
            }
            item(key = "debug_demo", contentType = "nav_entry") {
                DrawerNavEntryItem(
                    icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFeatures,
                    title = stringResource(id = R.string.demo_title),
                    onClick = {
                        onCloseDrawer()
                        onNavigate(Screen.Demo())
                    },
                )
            }
        }
    }

    if (showLanguageSetting) {
        ChangeLanguageSheet(
            visible = showLanguageSheet,
            onDismiss = { showLanguageSheet = false },
        )
    }
}

@Composable
private fun DrawerNavEntryItem(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThemeCorners(OneBoxDesignSystem.mediumRadius))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
