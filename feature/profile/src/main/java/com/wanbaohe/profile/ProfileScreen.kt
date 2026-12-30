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

import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.entrypoint.ChannelConfigEntryPoint
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.BuildConfig
import com.shifenmiao.core.R
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.model.channel.FlavorType
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLogout
import com.t8rin.imagetoolbox.feature.settings.presentation.screenLogic.SettingsComponent
import com.wanbaohe.base.ui.ConfirmDialog
import com.wanbaohe.core.ui.utils.helper.isShellPortraitOrientationAsState
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.enhanced.EnhancedTopAppBarType
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.profile.components.ProfileAssetSection
import com.wanbaohe.profile.components.ProfileIdentityHeader
import com.wanbaohe.profile.components.hasUnreadProfileMessages
import com.wanbaohe.profile.model.ProfileSetting
import com.wanbaohe.profile.settingItem.ProfileGroup
import com.wanbaohe.profile.settingItem.ProfileSettingItem
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    settingsComponent: SettingsComponent,
    appComponent: AppComponent,
    loginComponent: LoginComponent,
) {
    val groups = rememberProfileGroups()
    val isPortrait by isShellPortraitOrientationAsState()
    val state = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val barState = scrollBehavior.state
    val showCompactTitle by remember(barState) {
        computedStateOf { barState.heightOffset < 0f }
    }
    // Medium 顶栏会同时组合展开、折叠两份标题，未读数只在页面订阅一次。
    val unread = LocalLoginState.current.isLogin && hasUnreadProfileMessages()
    val scope = rememberCoroutineScope()
    val cache = remember { LazyLayoutCacheWindow(aheadFraction = .5f, behindFraction = .3f) }
    val horizontal = AppTheme.dimens.pageHorizontal
    val render: @Composable (ProfileSetting, Modifier) -> Unit = { item, cell ->
        ProfileSettingItem(
            modifier = cell,
            settingsComponent = settingsComponent,
            setting = item,
            appComponent = appComponent,
            themeIndex = item.id,
        )
    }
    // 竖屏导航壳已为底栏与手势区留白；横屏导航轨不消费主窗格的底部 inset。
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().then(if (isPortrait) Modifier else Modifier.navigationBarsPadding()),
        contentAlignment = Alignment.TopCenter,
    ) {
        val split = !isPortrait && maxWidth >= 840.dp
        val widthLimit = if (split) 1240.dp else AppTheme.dimens.contentMaxWidth
        val paneWidth = minOf(maxWidth, widthLimit) * if (split) .46f else 1f
        Row(Modifier.widthIn(max = widthLimit).fillMaxSize()) {
            BaseScreen(
                modifier = Modifier.weight(if (split) .46f else 1f),
                title = { ProfileIdentityHeader(false, paneWidth, loginComponent, unread) },
                collapsedTitle = {
                    // 完全展开时不挂载透明的交互控件，避免点击上方空白误进登录页。
                    if (showCompactTitle) ProfileIdentityHeader(true, paneWidth, loginComponent, unread)
                },
                type = EnhancedTopAppBarType.Medium,
                scrollBehavior = scrollBehavior,
                onGoBack = { appComponent.onGoBack() },
                onTitleClick = {
                    scope.launch {
                        state.animateScrollToItem(0)
                        if (barState.heightOffset < 0f) {
                            animate(barState.heightOffset, 0f) { offset, _ -> barState.heightOffset = offset }
                        }
                        barState.contentOffset = 0f
                    }
                },
                isShowDefaultActions = false,
                navigationIcon = {},
                showNavigationBarsPadding = false,
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
                    state = state,
                    cacheWindow = cache,
                    contentPadding = PaddingValues(start = horizontal, end = horizontal, bottom = 24.dp),
                ) {
                    item(key = "assets", contentType = "assets") {
                        Spacer(Modifier.height(OneBoxDesignSystem.screenTopSpacing))
                        ProfileAssetSection()
                    }
                    profileGroups(groups, render) { !split || it == ProfileSetting.AIGroup }
                    if (!split) profileFooter(loginComponent)
                }
            }
            if (split) {
                LazyColumn(
                    modifier = Modifier.weight(.54f).fillMaxHeight().statusBarsPadding(),
                    cacheWindow = cache,
                    contentPadding = PaddingValues(end = horizontal, bottom = 24.dp),
                ) {
                    profileGroups(groups, render) { it != ProfileSetting.AIGroup }
                    profileFooter(loginComponent)
                }
            }
        }
    }
}

@Composable
private fun rememberProfileGroups(): Map<ProfileSetting, List<ProfileSetting>> {
    val app = LocalContext.current.applicationContext
    return remember(app) {
        val channel = EntryPointAccessors.fromApplication(app, ChannelConfigEntryPoint::class.java)
            .getChannelConfig()
        val flavor = FlavorType.fromName()
        ProfileSetting.entries.filterNot { it.isDebug }.associateWith { group ->
            group.settingsList.orEmpty().filter {
                when (it) {
                    ProfileSetting.LanguageSetting -> channel.showLanguageSetting
                    ProfileSetting.Donate -> channel.enablePayment || flavor == FlavorType.FOSS
                    ProfileSetting.SupportDeveloper -> flavor.isOverseas
                    else -> true
                }
            }
        }
    }
}

private fun LazyListScope.profileGroups(
    groups: Map<ProfileSetting, List<ProfileSetting>>,
    render: @Composable (ProfileSetting, Modifier) -> Unit,
    include: (ProfileSetting) -> Boolean,
) {
    groups.forEach { (group, items) ->
        if (items.isNotEmpty() && include(group)) {
            item(key = group.groupTitle, contentType = "setting_group") {
                ProfileGroup(group, items, render)
            }
        }
    }
}

private fun LazyListScope.profileFooter(loginComponent: LoginComponent) {
    item(key = "footer", contentType = "footer") {
        Column(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (LocalLoginState.current.isLogin) {
                ProfileLogout(loginComponent)
                Spacer(Modifier.height(16.dp))
            }
            Text(
                text = "${stringResource(R.string.app_name)} V${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProfileLogout(loginComponent: LoginComponent) {
    val showDialog = remember { mutableStateOf(false) }
    OneSecondaryButton(
        text = stringResource(R.string.profile_user_info_exit),
        leadingIcon = Icons.Outlined.LineLogout,
        onClick = { showDialog.value = true },
    )
    if (showDialog.value) {
        ConfirmDialog(
            showDialog = showDialog,
            title = stringResource(R.string.login_closing),
            message = stringResource(R.string.login_closing_sub),
            confirmButtonText = stringResource(R.string.button_confirm),
            dismissButtonText = stringResource(R.string.button_cancel),
            icon = { Icon(Icons.Outlined.LineLogout, contentDescription = null) },
            onConfirm = {
                loginComponent.loginExit()
                showDialog.value = false
            },
            onDismiss = { showDialog.value = false },
        )
    }
}
