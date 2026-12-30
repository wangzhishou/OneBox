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

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBadge
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGroup
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLogin
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNotifications
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStar
import com.wanbaohe.base.ui.card.TonalCardPaletteDefaults
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.AutoCornersShape
import com.wanbaohe.core.ui.widget.modifier.shapeByInteraction
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.notification.di.NotificationEntryPoint
import com.wanbaohe.profile.screen.vipLevelList
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch

private val headerStyle
    @Composable get() = MaterialTheme.typography.headlineSmallEmphasized.copy(fontSize = 28.sp, lineHeight = 34.sp)

private val HeaderPillVisualHeight = 34.dp
private val HeaderPillIconSize = 16.dp
private val HeaderPillIconGap = 6.dp
private val HeaderAvatarVisualSize = 40.dp

/** 用实际译文、图标和字号判断能否并排，放不下时在第二行展示完整胶囊操作。 */
@Composable
internal fun canInlineGuestActions(paneWidth: Dp): Boolean {
    if (LocalLoginState.current.isLogin) return false
    val measurer = rememberTextMeasurer()
    val title = stringResource(R.string.profile)
    val local = stringResource(R.string.local_profile_short)
    val login = stringResource(R.string.profile_sign_in)
    val style = headerStyle
    val secondaryLabel = MaterialTheme.typography.labelLarge
    val primaryLabel = MaterialTheme.typography.labelLargeEmphasized
    val pageHorizontal = AppTheme.dimens.pageHorizontal
    val density = LocalDensity.current
    val needed = remember(measurer, density, title, local, login, style, secondaryLabel, primaryLabel, pageHorizontal) {
        val textWidth = measurer.measure(title, style).size.width +
            measurer.measure(local, secondaryLabel).size.width +
            measurer.measure(login, primaryLabel).size.width
        // 双胶囊固定占位：两枚图标与间距 + 胶囊左右内边距 + 标题与胶囊间距 + 左右页边距
        with(density) { textWidth.toDp() } + pageHorizontal * 2 + 112.dp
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
    val pageHorizontal = AppTheme.dimens.pageHorizontal
    // 校正 TopAppBar 默认 16dp 起始与 4dp 尾部 inset，使顶栏视觉边界与下方卡片严格对齐。
    val startAdjust = (pageHorizontal - 16.dp).coerceAtLeast(0.dp)
    val endAdjust = if (login.isLogin) {
        (pageHorizontal - 8.dp).coerceAtLeast(0.dp)
    } else {
        (pageHorizontal - 4.dp).coerceAtLeast(0.dp)
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = startAdjust, end = endAdjust),
        horizontalArrangement = Arrangement.spacedBy(if (login.isLogin) 0.dp else 8.dp),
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
            HeaderAvatarAction(
                username = login.username,
                nickname = login.nickname,
                avatar = login.avatar,
                onClick = openProfile,
            )
        } else if (inlineActions) {
            HeaderActionPill(
                text = stringResource(R.string.local_profile_short),
                icon = Icons.Outlined.LineBadge,
                primary = false,
                onClick = { navigate(Screen.LocalPersonalProfile) },
            )
            HeaderActionPill(
                text = stringResource(R.string.profile_sign_in),
                icon = Icons.Outlined.LineLogin,
                primary = true,
                onClick = { navigate(Screen.Login()) },
            )
        }
    }
}

@Composable
private fun HeaderAvatarAction(
    username: String,
    nickname: String?,
    avatar: String?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = stringResource(R.string.profile_edit_profile),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Avatar(
            username = username,
            nickname = nickname,
            avatar = avatar,
            size = HeaderAvatarVisualSize,
            shape = CircleShape,
            modifier = Modifier
                .clip(CircleShape)
                .indication(interactionSource, LocalIndication.current),
        )
    }
}

/**
 * 顶栏与次行统一的轻量玻璃胶囊：视觉高度收敛至 34dp 与大标题等高，
 * 外层保留 48dp 最小触控热区，避免 M3 默认最小尺寸把胶囊本体撑成笨重椭圆。
 */
@Composable
private fun HeaderActionPill(
    text: String,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingChevron: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val animatedShape = shapeByInteraction(
        shape = OneBoxDesignSystem.pillShape,
        pressedShape = AutoCornersShape(OneBoxDesignSystem.smallRadius),
        interactionSource = interactionSource,
    )
    val scheme = MaterialTheme.colorScheme
    val containerColor = if (primary) {
        TonalCardPaletteDefaults.tonedContainer(scheme.primaryContainer)
    } else {
        scheme.surfaceContainer
    }
    val textColor = if (primary) {
        TonalCardPaletteDefaults.tonedContent(scheme.primaryContainer)
    } else {
        scheme.onSurface
    }
    val iconColor = if (primary) textColor else scheme.onSurfaceVariant
    val glassStyle = if (primary) GlassStyle.Dense else GlassStyle.Thin
    val startPadding = if (primary) 12.dp else 10.dp
    val endPadding = when {
        trailingChevron -> 8.dp
        primary -> 14.dp
        else -> 12.dp
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = HeaderPillVisualHeight)
                .glassBackground(
                    style = glassStyle,
                    color = containerColor,
                    shape = animatedShape,
                    borderWidth = 0.dp,
                )
                .clip(animatedShape)
                .indication(interactionSource, LocalIndication.current)
                .padding(start = startPadding, end = endPadding, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HeaderPillIconGap),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(HeaderPillIconSize),
                tint = iconColor,
            )
            Text(
                text = text,
                style = if (primary) {
                    MaterialTheme.typography.labelLargeEmphasized
                } else {
                    MaterialTheme.typography.labelLarge
                },
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailingChevron) {
                Icon(
                    imageVector = Icons.Outlined.LineKeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                    tint = iconColor,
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
            columnGap(8.dp)
        },
    ) {
        if (login.isLogin) {
            val level = vipLevelList.getOrNull(login.vipLevel) ?: vipLevelList.first()
            HeaderActionPill(
                text = stringResource(R.string.profile_level_label, login.vipLevel, stringResource(level.nameRes)),
                icon = Icons.Outlined.LineStar,
                primary = true,
                trailingChevron = true,
                onClick = { navigate(Screen.VipLevel()) },
            )
            InvitationCodeAction(loginComponent) { open ->
                HeaderActionPill(
                    text = stringResource(R.string.profile_user_info_invitation_code),
                    icon = Icons.Outlined.LineGroup,
                    primary = false,
                    trailingChevron = true,
                    onClick = open,
                )
            }
        } else {
            HeaderActionPill(
                text = stringResource(R.string.profile_sign_in),
                icon = Icons.Outlined.LineLogin,
                primary = true,
                onClick = { navigate(Screen.Login()) },
            )
            HeaderActionPill(
                text = stringResource(R.string.local_profile_short),
                icon = Icons.Outlined.LineBadge,
                primary = false,
                onClick = { navigate(Screen.LocalPersonalProfile) },
            )
        }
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
