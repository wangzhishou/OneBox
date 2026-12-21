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

import com.wanbaohe.setting.display.screen.ItemListStyleSetting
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.DatabaseBackupRestoreSection
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.core.BuildConfig
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.Constants.DRAWER_WIDTH
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChevronRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDrawerClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFeatures
import com.wanbaohe.core.ui.utils.helper.ProvidesValue
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.floatingPanelTint
import com.wanbaohe.core.ui.widget.enhanced.isOverlayGlassAvailable
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.theme.ThemePresetSelector
import com.wanbaohe.profile.components.ProfileLogin
import com.wanbaohe.setting.display.screen.DebugEnvironmentSettingItem
import com.wanbaohe.setting.display.screen.DisableRobotSettingItem
import com.wanbaohe.setting.display.screen.FontSizeQuickSettingItem
import com.wanbaohe.setting.display.screen.PointsSettingItem
import com.wanbaohe.setting.display.screen.QuickSettingItem
import com.wanbaohe.setting.display.screen.StartEntrySettingItem
import com.wanbaohe.setting.display.screen.ThemeSettingItem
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
        val containerColor = MaterialTheme.colorScheme.surfaceContainer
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
        item(key = "header_settings", contentType = "header") {
            OneBoxSectionHeader(
                title = stringResource(id = R.string.settings),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item(key = "theme_preset", contentType = "theme_preset") {
            // 横向滚动主题预设选择器（复用组件）
            ThemePresetSelector(
                onNavigateToThemeSettings = {
                    onCloseDrawer()
                    onNavigate(Screen.ThemeSettings)
                }
            )
        }
        if (BuildConfig.DEBUG) {
            item(key = "debug_env", contentType = "setting_item") {
                DebugEnvironmentSettingItem(appComponent)
            }
            item(key = "debug_demo", contentType = "setting_item") {
                DebugDemoEntryItem(
                    onClick = {
                        onCloseDrawer()
                        onNavigate(Screen.Demo())
                    }
                )
            }
        }
        item(key = "start_entry", contentType = "setting_item") {
            StartEntrySettingItem(onBeforeNavigate = { onCloseDrawer() })
        }
        item(key = "quick_setting", contentType = "setting_item") {
            QuickSettingItem(appComponent, isMe = true)
        }
        item(key = "disable_robot", contentType = "setting_item") {
            DisableRobotSettingItem(appComponent)
        }
        item(key = "points_tip", contentType = "setting_item") {
            PointsSettingItem()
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
        item(key = "header_database", contentType = "header") {
            OneBoxSectionHeader(
                title = stringResource(id = R.string.data_database),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item(key = "backup_restore", contentType = "backup") {
            DatabaseBackupRestoreSection(
                onOpen = {
                    onCloseDrawer()
                    onNavigate(Screen.BackupCenter)
                }
            )
        }
    }
}

@Composable
private fun DebugDemoEntryItem(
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
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFeatures,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(id = R.string.demo_title),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineChevronRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
