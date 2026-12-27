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

package com.wanbaohe.profile

import com.shifenmiao.common.components.CompactItemGroup
import com.t8rin.imagetoolbox.core.settings.domain.model.ItemListStyle
import android.net.Uri
import android.os.Environment
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.base.entrypoint.ChannelConfigEntryPoint
import com.wanbaohe.base.ui.ConfirmDialog
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.components.Avatar
import com.shifenmiao.common.logic.AppComponent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFolder
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMedal
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNotifications
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.core.BuildConfig
import com.shifenmiao.core.R
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.data.utils.SafUriUtils
import com.t8rin.imagetoolbox.core.settings.presentation.provider.LocalSettingsState
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBarType
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.glass.tintedGlassCardColors
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxSectionHeader
import com.wanbaohe.core.ui.widget.system.OneBoxThemedIconBadge
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.t8rin.imagetoolbox.feature.settings.presentation.screenLogic.SettingsComponent
import com.wanbaohe.notification.di.NotificationEntryPoint
import com.wanbaohe.profile.components.InvitationCodeAction
import com.wanbaohe.profile.components.ProfileActionLabel
import com.wanbaohe.profile.model.ProfileSetting
import com.wanbaohe.profile.screen.vipLevelList
import com.wanbaohe.profile.service.ProfileAssetStatsService
import com.wanbaohe.profile.settingItem.ProfileGroup
import com.wanbaohe.profile.settingItem.ProfileSettingItem
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch
import java.io.File
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLogout
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineProfile

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ProfileAssetStatsEntryPoint {
    fun assetStatsService(): ProfileAssetStatsService
}

@Composable
fun ProfileScreen(
    settingsComponent: SettingsComponent,
    appComponent: AppComponent,
    loginComponent: LoginComponent
) {
    val loginState = LocalLoginState.current
    val onNavigate = LocalOnNavigate.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    BaseScreen(
        title = {
            ProfileUserSection(
                loginComponent = loginComponent,
                collapsedFraction = scrollBehavior.state.collapsedFraction,
                onEditProfile = {
                    if (loginState.isLogin) {
                        onNavigate(Screen.UserInfo())
                    } else {
                        onNavigate(Screen.Login())
                    }
                },
                onNavigateToVipLevel = {
                    onNavigate(Screen.VipLevel())
                }
            )
        },
        type = EnhancedTopAppBarType.Medium,
        scrollBehavior = scrollBehavior,
        onGoBack = { appComponent.onGoBack() },
        isShowDefaultActions = false,
        supportGlassEffect = true,
        navigationIcon = {}
    ) {
        ProfileContent(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            settingsComponent = settingsComponent,
            appComponent = appComponent,
            loginComponent = loginComponent
        )
    }
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProfileContent(
    modifier: Modifier = Modifier,
    settingsComponent: SettingsComponent,
    appComponent: AppComponent,
    loginComponent: LoginComponent
) {
    val initialSettingGroups = remember {
        ProfileSetting.entries.filter {
            !(it.isDebug)
        }
    }
    val context = LocalComponentActivity.current
    val channelConfig = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ChannelConfigEntryPoint::class.java
        ).getChannelConfig()
    }
    // 仅打包了多语言资源的渠道(如 google)展示语言切换入口, 由渠道 buildConfigField 控制
    val showLanguageSetting = channelConfig.showLanguageSetting
    // FOSS 渠道页内走外部浏览器打赏 + 免费路径, 同样放开入口; 社区入口全渠道展示
    val showDonateSetting = channelConfig.enablePayment || FlavorType.fromName() == FlavorType.FOSS
    val showCommunitySetting = true
    // Ko-fi 打赏入口仅海外渠道(google / foss)展示; 国内渠道走 Donate 积分/支付体系
    val showSupportDevSetting = FlavorType.fromName().isOverseas
    val listStyle = LocalSettingsState.current.itemListStyle
    val loginState = LocalLoginState.current
    val onNavigate = LocalOnNavigate.current
    val showExitDialog = remember { mutableStateOf(false) }

    // Logout confirm dialog
    if (showExitDialog.value) {
        ConfirmDialog(
            showDialog = showExitDialog,
            title = stringResource(R.string.login_closing),
            onConfirm = {
                loginComponent.loginExit()
                showExitDialog.value = false
            },
            confirmButtonText = stringResource(R.string.button_confirm),
            dismissButtonText = stringResource(R.string.button_cancel),
            onDismiss = {
                showExitDialog.value = false
            },
            icon = {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLogout,
                    contentDescription = null
                )
            },
            message = stringResource(R.string.login_closing_sub)
        )
    }

    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    LazyColumn(
        modifier = modifier
            .fillMaxSize(),
        cacheWindow = cacheWindow,
        contentPadding = PaddingValues(
            horizontal = AppTheme.dimens.pageHorizontal
        )
    ) {
        item(key = "top_spacer", contentType = "spacer") {
            Spacer(modifier = Modifier.height(OneBoxDesignSystem.screenTopSpacing))
        }

        // 2. Stats & Personal Assets Bento (adapts to Columns / Grid / Capsule)
        item(key = "stats_row", contentType = "stats") {
            ProfileStatsRow(
                listStyle = listStyle,
                onNavigate = onNavigate,
            )
        }

        // 3. Setting groups with section headers
        var globalThemeIndex = 0
        initialSettingGroups.forEach { group ->
            val groupStartIndex = globalThemeIndex
            val groupItems = if (group.settingsList != null) {
                group.settingsList.filter {
                    (showLanguageSetting || it != ProfileSetting.LanguageSetting) &&
                        (showDonateSetting || it != ProfileSetting.Donate) &&
                        (showCommunitySetting || it != ProfileSetting.Community) &&
                        (showSupportDevSetting || it != ProfileSetting.SupportDeveloper)
                }
            } else {
                listOf(group)
            }
            globalThemeIndex += groupItems.size
            item(key = "group_${group::class.simpleName}_${group.title}", contentType = "setting_group") {
                Spacer(modifier = Modifier.height(OneBoxDesignSystem.sectionSpacing))
                // Section header
                val groupTitleRes = group.groupTitle
                if (groupTitleRes != R.string.empty_string) {
                    OneBoxSectionHeader(
                        title = stringResource(groupTitleRes),
                        modifier = Modifier.padding(
                            start = OneBoxDesignSystem.microSpacing,
                            bottom = OneBoxDesignSystem.compactSpacing
                        )
                    )
                }
                val renderSetting = @Composable { index: Int, cell: Modifier ->
                    ProfileSettingItem(
                        modifier = cell,
                        settingsComponent = settingsComponent,
                        setting = groupItems[index],
                        appComponent = appComponent,
                        themeIndex = groupStartIndex + index,
                    )
                }
                if (listStyle == ItemListStyle.Columns) {
                    ProfileGroup {
                        Column {
                            groupItems.indices.forEach { renderSetting(it, Modifier) }
                        }
                    }
                } else {
                    CompactItemGroup(groupItems.size, renderSetting)
                }
            }
        }

        if (loginState.isLogin) {
            // 4. Logout button
            item(key = "logout_btn", contentType = "logout") {
                Spacer(modifier = Modifier.height(24.dp))
                OneSecondaryButton(
                    text = stringResource(R.string.profile_user_info_exit),
                    onClick = {
                        showExitDialog.value = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }


        // 5. Version text
        item(key = "version_text", contentType = "version") {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "${stringResource(R.string.app_name)} V${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            )
        }
    }
}

@Composable
private fun ProfileUserSection(
    onEditProfile: () -> Unit,
    onNavigateToVipLevel: () -> Unit,
    loginComponent: LoginComponent,
    collapsedFraction: Float = 0f
) {
    val loginState = LocalLoginState.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditProfile() }
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Avatar(
            username = loginState.username,
            nickname = loginState.nickname,
            avatar = loginState.avatar,
            size = 40.dp,
            isLogin = loginState.isLogin
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = BaseUtils.getDisplayName(loginState.nickname, loginState.username),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (loginState.isLogin) {
                Spacer(modifier = Modifier.height(2.dp))
                val levelInfo = vipLevelList.getOrNull(loginState.vipLevel) ?: vipLevelList[0]
                Text(
                    text = "VIP ${loginState.vipLevel} · ${stringResource(levelInfo.nameRes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(ThemeCorners(8.dp))
                        .clickable { onNavigateToVipLevel() }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
        // 顶栏折叠后收成纯图标, 展开时为图标+文字标签, 两个入口风格统一
        // 未登录时，消息中心位置替换为「个人档案」入口
        val compact = collapsedFraction > 0.5f
        InvitationCodeAction(
            loginComponent = loginComponent,
            compact = compact
        )
        Spacer(modifier = Modifier.width(if (compact) 4.dp else 8.dp))
        if (loginState.isLogin) {
            MessageCenterAction(compact = compact)
        } else {
            LocalProfileAction(compact = compact)
        }
    }
}

/** 未登录时顶栏右侧的「个人档案」入口，与消息中心保持完全一致的折叠/展开样式 */
@Composable
private fun LocalProfileAction(compact: Boolean = false) {
    val onNavigate = LocalOnNavigate.current
    val profileIcon: @Composable () -> Unit = {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineProfile,
            contentDescription = stringResource(R.string.local_profile_short),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (compact) {
        GlassIconButton(onClick = { onNavigate(Screen.LocalPersonalProfile) }) {
            profileIcon()
        }
    } else {
        Column(
            modifier = Modifier
                .widthIn(max = 76.dp)
                .minimumInteractiveComponentSize()
                .clip(ThemeCorners(12.dp))
                .clickable { onNavigate(Screen.LocalPersonalProfile) }
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            profileIcon()
            ProfileActionLabel(text = stringResource(R.string.local_profile_short))
        }
    }
}

/** 消息中心入口:未读数 >0 时图标右上角红点,进入个人中心/返回时(ON_RESUME)刷新未读数;
 *  展开态图标+文字标签,折叠态纯图标 */
@Composable
private fun MessageCenterAction(compact: Boolean = false) {
    val context = LocalComponentActivity.current
    val onNavigate = LocalOnNavigate.current
    val scope = rememberCoroutineScope()
    val notificationRepository = remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            NotificationEntryPoint::class.java
        ).notificationRepository()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    // 首次组合立即刷一次(进程冷启动后 ON_RESUME 先于组合触发, 仅靠观察者会漏刷)
    LaunchedEffect(Unit) {
        notificationRepository.refreshUnreadCount()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch { notificationRepository.refreshUnreadCount() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val unreadCount by notificationRepository.unreadCount.collectAsState()
    val bellWithBadge: @Composable () -> Unit = {
        Box {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineNotifications,
                contentDescription = stringResource(R.string.notification_center),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .size(8.dp)
                        .background(MaterialTheme.colorScheme.error, CircleShape)
                )
            }
        }
    }
    if (compact) {
        GlassIconButton(onClick = { onNavigate(Screen.Notification) }) {
            bellWithBadge()
        }
    } else {
        Column(
            modifier = Modifier
                .widthIn(max = 76.dp)
                .minimumInteractiveComponentSize()
                .clip(ThemeCorners(12.dp))
                .clickable { onNavigate(Screen.Notification) }
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            bellWithBadge()
            ProfileActionLabel(text = stringResource(R.string.notification_center))
        }
    }
}

private data class ProfileAssetEntry(
    val id: String,
    val value: String,
    val label: String,
    val icon: ImageVector,
    val themeIndex: Int,
    val hint: String? = null,
    val onClick: () -> Unit,
)

@Composable
private fun ProfileStatsRow(
    listStyle: ItemListStyle,
    onNavigate: (Screen) -> Unit,
) {
    val context = LocalComponentActivity.current
    val loginState = LocalLoginState.current
    val settingsState = LocalSettingsState.current

    val assetStatsService = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ProfileAssetStatsEntryPoint::class.java,
        ).assetStatsService()
    }
    val favoritedCount by remember(assetStatsService) {
        assetStatsService.observeVisibleFavoritedCount()
    }.collectAsState(initial = 0)
    val recentCount by remember(assetStatsService) {
        assetStatsService.observeRecentActivityCount()
    }.collectAsState(initial = 0)

    // Resolve the folder URI for navigation — 转为 file:// URI 避免 SAF 权限过期
    val folderUri: Uri? = remember(settingsState.saveFolderUri) {
        settingsState.saveFolderUri?.let { SafUriUtils.treeUriToFileUri(it) }
    }

    // Count files in the save folder directory
    val fileCount = remember(folderUri) {
        try {
            if (folderUri != null) {
                val dir = File(folderUri.path ?: return@remember 0)
                if (dir.exists() && dir.isDirectory) {
                    dir.listFiles()?.size ?: 0
                } else 0
            } else {
                val defaultDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                    "OneBox"
                )
                if (defaultDir.exists() && defaultDir.isDirectory) {
                    defaultDir.listFiles()?.size ?: 0
                } else 0
            }
        } catch (_: Exception) {
            0
        }
    }

    val assets = listOf(
        ProfileAssetEntry(
            id = "points",
            value = StringUtils.formatNumber(loginState.points),
            label = stringResource(R.string.profile_stats_points),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMedal,
            themeIndex = 0,
            hint = stringResource(R.string.profile_stats_points_earn_hint),
            onClick = { onNavigate(Screen.BuyCoffee()) },
        ),
        ProfileAssetEntry(
            id = "files",
            value = StringUtils.formatNumber(fileCount),
            label = stringResource(R.string.profile_stats_files),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFolder,
            themeIndex = 1,
            onClick = { onNavigate(Screen.FileBrowser(folderUri)) },
        ),
        ProfileAssetEntry(
            id = "favorites",
            value = StringUtils.formatNumber(favoritedCount),
            label = stringResource(R.string.my_favorites_title),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFavorite,
            themeIndex = 2,
            onClick = { onNavigate(Screen.Favorites()) },
        ),
        ProfileAssetEntry(
            id = "recent",
            value = StringUtils.formatNumber(recentCount),
            label = stringResource(R.string.recent_activity_title),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineHistory,
            themeIndex = 3,
            onClick = { onNavigate(Screen.RecentActivity()) },
        ),
    )

    // 随全局展示风格（多列 / 网格 / 胶囊）丝滑变形，与下方设置分组保持完全一致的排版秩序
    when (listStyle) {
        ItemListStyle.Columns -> {
            val gap = AppTheme.dimens.contentGap
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wideRow = maxWidth >= 680.dp
                if (wideRow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        assets.forEach { asset ->
                            ProfileBentoAssetCard(
                                entry = asset,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        assets.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                            ) {
                                pair.forEach { asset ->
                                    ProfileBentoAssetCard(
                                        entry = asset,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        ItemListStyle.Grid -> {
            CompactItemGroup(count = assets.size) { index, cell ->
                val asset = assets[index]
                val palette = TonalCardPaletteDefaults.forIndex(asset.themeIndex)
                Column(
                    modifier = cell
                        .clip(MaterialTheme.shapes.large)
                        .glassBackground(
                            shape = MaterialTheme.shapes.large,
                            style = GlassStyle.Thin,
                            color = palette.containerColor,
                            borderWidth = 0.dp,
                        )
                        .clickable(onClick = asset.onClick)
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.height(46.dp), contentAlignment = Alignment.Center) {
                        OneBoxThemedIconBadge(
                            icon = asset.icon,
                            themeIndex = asset.themeIndex,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = asset.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.titleColor,
                        textAlign = TextAlign.Center,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = asset.value,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.supportingContentColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        ItemListStyle.Capsule -> {
            CompactItemGroup(count = assets.size) { index, cell ->
                val asset = assets[index]
                val palette = TonalCardPaletteDefaults.forIndex(asset.themeIndex)
                Row(
                    modifier = cell
                        .heightIn(min = 48.dp)
                        .clip(OneBoxDesignSystem.pillShape)
                        .glassBackground(
                            shape = OneBoxDesignSystem.pillShape,
                            style = GlassStyle.Regular,
                            color = palette.containerColor,
                            borderWidth = 0.dp,
                        )
                        .clickable(onClick = asset.onClick)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = asset.icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = palette.iconContentColor,
                    )
                    Text(
                        text = asset.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = asset.value,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.iconContentColor,
                        maxLines = 1,
                        modifier = Modifier
                            .glassBackground(
                                shape = ThemeCorners(50),
                                style = GlassStyle.Medium,
                                color = palette.iconContainerColor,
                                borderWidth = 0.dp,
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileBentoAssetCard(
    entry: ProfileAssetEntry,
    modifier: Modifier = Modifier,
) {
    val palette = TonalCardPaletteDefaults.forIndex(entry.themeIndex)
    GlassCard(
        onClick = entry.onClick,
        modifier = modifier.heightIn(min = 104.dp),
        style = TonalCardPaletteDefaults.containerStyle,
        colors = tintedGlassCardColors(palette.containerColor),
    ) {
        ProfileStatSummary(
            value = entry.value,
            label = entry.label,
            icon = entry.icon,
            iconTint = palette.iconContentColor,
            hint = entry.hint,
        )
    }
}

@Composable
private fun ProfileStatSummary(
    value: String,
    label: String,
    icon: ImageVector,
    iconTint: Color,
    hint: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.cardContentPadding, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = iconTint,
            )
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMediumEmphasized.copy(
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = label,
                modifier = if (hint != null) Modifier.weight(1f, fill = false) else Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (hint != null) {
                Text(
                    text = hint,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
