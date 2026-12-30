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

package com.wanbaohe.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shifenmiao.common.components.Avatar
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.core.R
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBadge
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGroup
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNotifications
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.notification.di.NotificationEntryPoint
import com.wanbaohe.profile.screen.vipLevelList
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch

@Composable
internal fun ProfileIdentityHeader(
    state: LazyListState,
    paneWidth: Dp,
    loginComponent: LoginComponent,
) {
    val login = LocalLoginState.current
    val navigate = LocalOnNavigate.current
    val horizontal = AppTheme.dimens.pageHorizontal
    val density = LocalDensity.current
    val threshold = with(density) { 28.dp.toPx() }
    val scrolled by remember(state, threshold) {
        computedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset >= threshold }
    }
    // 预留头像、间距和两个带标签的入口，账号名至少能容纳五个字。
    val minAccountWidth = 40.dp + 12.dp + with(density) { 16.sp.toDp() * 5 }
    val compact = scrolled || paneWidth - horizontal * 2 < minAccountWidth + (76.dp + 8.dp) * 2

    Row(
        modifier = Modifier.fillMaxWidth().padding(
            start = (horizontal - 16.dp).coerceAtLeast(0.dp),
            end = (horizontal - 4.dp).coerceAtLeast(0.dp),
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
    ) {
        ProfileAccount(Modifier.weight(1f))
        InvitationCodeAction(loginComponent) { open ->
            ProfileHeaderAction(
                label = stringResource(R.string.profile_user_info_invitation_code),
                icon = Icons.Outlined.LineGroup,
                compact = compact,
                onClick = open,
            )
        }
        if (login.isLogin) {
            MessageCenterAction(compact)
        } else {
            ProfileHeaderAction(
                label = stringResource(R.string.local_profile_short),
                icon = Icons.Outlined.LineBadge,
                compact = compact,
                onClick = { navigate(Screen.LocalPersonalProfile) },
            )
        }
    }
}

@Composable
private fun ProfileAccount(modifier: Modifier = Modifier) {
    val login = LocalLoginState.current
    val navigate = LocalOnNavigate.current
    Row(
        modifier = modifier
            .wrapContentWidth(Alignment.Start)
            .heightIn(min = 48.dp)
            .clip(ThemeCorners(12.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(
                    if (login.isLogin) R.string.profile_edit_profile else R.string.profile_sign_in
                ),
            ) { navigate(if (login.isLogin) Screen.UserInfo() else Screen.Login()) },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(
            username = login.username,
            nickname = login.nickname,
            avatar = login.avatar,
            isLogin = login.isLogin,
            size = 40.dp,
        )
        Column(Modifier.weight(1f, fill = false)) {
            Text(
                text = if (login.isLogin) BaseUtils.getDisplayName(login.nickname, login.username)
                    else stringResource(R.string.default_user_name),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 22.sp),
            )
            if (login.isLogin) {
                val level = vipLevelList.getOrNull(login.vipLevel) ?: vipLevelList.first()
                Text(
                    text = stringResource(R.string.profile_level_label, login.vipLevel, stringResource(level.nameRes)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(ThemeCorners(8.dp))
                        .clickable(role = Role.Button) { navigate(Screen.VipLevel()) }
                        .padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ProfileHeaderAction(
    label: String,
    icon: ImageVector,
    compact: Boolean,
    onClick: () -> Unit,
    unread: Boolean = false,
) {
    val actionIcon: @Composable () -> Unit = {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = if (compact) label else null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
            if (unread) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(3.dp, (-3).dp).size(8.dp)
                        .background(MaterialTheme.colorScheme.error, CircleShape),
                )
            }
        }
    }
    if (compact) {
        GlassIconButton(onClick = onClick) { actionIcon() }
    } else {
        Column(
            modifier = Modifier
                .widthIn(min = 48.dp, max = 76.dp)
                .heightIn(min = 48.dp)
                .clip(ThemeCorners(12.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            actionIcon()
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp),
            )
        }
    }
}

@Composable
private fun MessageCenterAction(compact: Boolean) {
    val context = LocalComponentActivity.current
    val navigate = LocalOnNavigate.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext, NotificationEntryPoint::class.java,
        ).notificationRepository()
    }
    LifecycleResumeEffect(repository) {
        val refresh = scope.launch { repository.refreshUnreadCount() }
        onPauseOrDispose { refresh.cancel() }
    }
    val unread by repository.unreadCount.collectAsState()
    ProfileHeaderAction(
        label = stringResource(R.string.notification_center),
        icon = Icons.Outlined.LineNotifications,
        compact = compact,
        onClick = { navigate(Screen.Notification) },
        unread = unread > 0,
    )
}
