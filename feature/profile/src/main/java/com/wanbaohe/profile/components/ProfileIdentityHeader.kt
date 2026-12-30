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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shifenmiao.common.components.Avatar
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.core.R
import com.shifenmiao.login.viewModel.LoginComponent
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNotifications
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.notification.di.NotificationEntryPoint
import com.wanbaohe.profile.screen.vipLevelList
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch

private val headerStyle
    @Composable get() = MaterialTheme.typography.headlineSmallEmphasized.copy(fontSize = 28.sp, lineHeight = 34.sp)

/** 用实际译文和字号判断能否并排，放不下时保留第二行的完整操作。 */
@Composable
internal fun canInlineGuestActions(paneWidth: Dp): Boolean {
    if (LocalLoginState.current.isLogin) return false
    val measurer = rememberTextMeasurer()
    val title = stringResource(R.string.profile)
    val local = stringResource(R.string.local_profile_short)
    val login = stringResource(R.string.profile_sign_in)
    val style = headerStyle
    val label = MaterialTheme.typography.titleSmallEmphasized
    val density = LocalDensity.current
    val needed = remember(measurer, density, title, local, login, style, label) {
        val width = measurer.measure(title, style).size.width +
            measurer.measure(local, label).size.width + measurer.measure(login, label).size.width
        with(density) { width.toDp() } + 112.dp
    }
    return paneWidth >= needed
}

/** 只在图层读取滚动偏移，列表和通知订阅不随每帧位移重组。 */
@Composable
internal fun ProfileIdentityHeader(state: LazyListState, inlineActions: Boolean) {
    val login = LocalLoginState.current
    val navigate = LocalOnNavigate.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val openProfile = { navigate(Screen.UserInfo()) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (login.isLogin) BaseUtils.getDisplayName(login.nickname, login.username)
                else stringResource(R.string.profile),
            style = headerStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
                .then(if (login.isLogin) Modifier.clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.profile_edit_profile),
                    onClick = openProfile,
                ) else Modifier)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(if (rtl) 1f else 0f, .5f)
                    val fraction = collapseFraction(state)
                    scaleX = 1f - fraction * (8f / 28f)
                    scaleY = scaleX
                },
        )
        if (login.isLogin) {
            MessageCenterAction()
            Avatar(
                username = login.username,
                nickname = login.nickname,
                avatar = login.avatar,
                modifier = Modifier.clip(CircleShape).clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.profile_edit_profile),
                    onClick = openProfile,
                ),
            )
        } else if (inlineActions) {
            Text(
                text = stringResource(R.string.local_profile_short),
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clip(MaterialTheme.shapes.medium)
                    .clickable(role = Role.Button) { navigate(Screen.LocalPersonalProfile) }
                    .padding(horizontal = 8.dp).heightIn(min = 48.dp).wrapContentHeight(),
            )
            GlassSurface(
                onClick = { navigate(Screen.Login()) },
                shape = OneBoxDesignSystem.pillShape,
                pressedShape = OneBoxDesignSystem.pillShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                style = GlassStyle.Medium,
                borderWidth = 0.dp,
            ) {
                Text(
                    text = stringResource(R.string.profile_sign_in),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
            }
        }
    }
}

private fun GraphicsLayerScope.collapseFraction(state: LazyListState): Float =
    if (state.firstVisibleItemIndex > 0) 1f
    else (state.firstVisibleItemScrollOffset / 56.dp.toPx()).coerceIn(0f, 1f)

@Composable
internal fun ProfileActions(loginComponent: LoginComponent) {
    val login = LocalLoginState.current
    val navigate = LocalOnNavigate.current
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            columnGap(24.dp)
        },
    ) {
        if (login.isLogin) {
            val level = vipLevelList.getOrNull(login.vipLevel) ?: vipLevelList.first()
            IdentityLink(
                stringResource(R.string.profile_level_label, login.vipLevel, stringResource(level.nameRes)),
                primary = true,
            ) { navigate(Screen.VipLevel()) }
            InvitationCodeAction(loginComponent) { open ->
                IdentityLink(stringResource(R.string.profile_user_info_invitation_code), onClick = open)
            }
        } else {
            IdentityLink(stringResource(R.string.profile_sign_in), primary = true) {
                navigate(Screen.Login())
            }
            IdentityLink(stringResource(R.string.local_profile_short)) {
                navigate(Screen.LocalPersonalProfile)
            }
        }
    }
}

@Composable
private fun IdentityLink(text: String, primary: Boolean = false, onClick: () -> Unit) {
    val color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text,
            modifier = Modifier.weight(1f, fill = false),
            style = if (primary) MaterialTheme.typography.titleSmallEmphasized else MaterialTheme.typography.bodyMedium,
            color = color,
        )
        Icon(Icons.Outlined.LineKeyboardArrowRight, null, Modifier.size(OneBoxDesignSystem.chevronSize), color)
    }
}

@Composable
private fun MessageCenterAction() {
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
    GlassIconButton(onClick = { navigate(Screen.Notification) }) {
        Box {
            Icon(
                Icons.Outlined.LineNotifications,
                contentDescription = stringResource(R.string.notification_center),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (unread > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(3.dp, (-3).dp).size(8.dp)
                        .background(MaterialTheme.colorScheme.error, CircleShape),
                )
            }
        }
    }
}
