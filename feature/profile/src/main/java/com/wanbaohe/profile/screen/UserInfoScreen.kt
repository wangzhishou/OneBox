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

package com.wanbaohe.profile.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.components.Avatar
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R
import com.shifenmiao.core.constants.Constants.COUNT_DOWN_TIME
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.model.login.LoginChannelConfig
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteForever
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDoorBack
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmail
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExitToApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhone
import com.wanbaohe.base.ui.ConfirmContentDialog
import com.wanbaohe.base.ui.ConfirmDialog
import com.wanbaohe.base.ui.ErrorTextInputField
import com.wanbaohe.core.profile.formatLocalProfileSummary
import com.wanbaohe.core.profile.rememberLocalPersonalProfileStore
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxListItem
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.profile.components.InvitationCodeAction
import com.wanbaohe.profile.ui.AboutGlassCard
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun UserInfoScreen(
    loginComponent: LoginComponent,
    onGoBack: () -> Unit = {},
    onNavigateToVipLevel: () -> Unit = {},
    onNavigateToLocalProfile: () -> Unit = {},
) {
    val loginState = LocalLoginState.current
    val showExitDialog = remember { mutableStateOf(false) }
    val showLogoutDialog = remember { mutableStateOf(false) }
    val showNicknameDialog = remember { mutableStateOf(false) }
    val showChangePasswordSheet = remember { mutableStateOf(false) }
    val showBindEmailSheet = remember { mutableStateOf(false) }
    val showVerifyEmailSheet = remember { mutableStateOf(false) }
    val localProfileStore = rememberLocalPersonalProfileStore()
    val localProfile by localProfileStore.profile.collectAsState()
    val countdownTime = remember { mutableIntStateOf(COUNT_DOWN_TIME) }

    if (!loginState.isLogin) {
        LaunchedEffect(key1 = true) {
            onGoBack.invoke()
        }
    } else {
        BaseScreen(
            title = stringResource(id = R.string.profile_user_info_title),
            onGoBack = onGoBack,
            supportGlassEffect = true,
            actions = {
                InvitationCodeAction(loginComponent = loginComponent, compact = true)
            },
            foreground = {
                // Countdown overlay for long-press logout
                if (countdownTime.intValue in 1 until COUNT_DOWN_TIME) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(120.dp)
                            .glassBackground(
                                style = GlassStyle.Thick,
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = CircleShape,
                                borderWidth = 0.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = countdownTime.intValue.toString(),
                            style = MaterialTheme.typography.displayLargeEmphasized,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    horizontal = AppTheme.dimens.pageHorizontal,
                    vertical = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // ── Profile info ──
                item(key = "profile_info", contentType = "card") {
                    AboutGlassCard {
                        GlassListItem(
                            headlineContent = {
                                Text(
                                    text = stringResource(R.string.profile_user_info_avatar),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            trailingContent = {
                                Avatar(
                                    username = loginState.username,
                                    nickname = loginState.nickname,
                                    avatar = loginState.avatar,
                                )
                            },
                        )
                        GlassListItemText(
                            headline = stringResource(R.string.profile_user_info_username),
                            value = loginState.username,
                        )
                        GlassListItem(
                            onClick = { showNicknameDialog.value = true },
                            headlineContent = {
                                Text(
                                    text = stringResource(R.string.profile_user_info_nickname),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = loginState.nickname,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Icon(
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                        )
                        // 未绑真实邮箱(占位邮箱或格式非法)时显示绑定按钮
                        if (isBoundRealEmail(loginState.emailOrMobile)) {
                            GlassListItemText(
                                headline = stringResource(R.string.profile_user_info_email),
                                value = loginState.emailOrMobile,
                            )
                            // 邮箱注册账号未完成验证时给出提示入口
                            if (!loginState.confirmed) {
                                GlassListItem(
                                    headlineContent = {
                                        Text(
                                            text = stringResource(R.string.profile_email_not_verified),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    trailingContent = {
                                        GlassTonalButton(
                                            onClick = { showVerifyEmailSheet.value = true },
                                            colors = AppTheme.colors.getSecondaryContainerButtonColors(),
                                        ) {
                                            Icon(
                                                modifier = Modifier.size(16.dp),
                                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmail,
                                                contentDescription = null,
                                            )
                                            Spacer(modifier = Modifier.size(8.dp))
                                            Text(
                                                text = stringResource(R.string.profile_verify_now),
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                    },
                                )
                            }
                        } else {
                            GlassListItem(
                                headlineContent = {
                                    Text(
                                        text = stringResource(R.string.profile_user_info_email),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                trailingContent = {
                                    GlassTonalButton(
                                        onClick = { showBindEmailSheet.value = true },
                                        colors = AppTheme.colors.getSecondaryContainerButtonColors(),
                                    ) {
                                        Icon(
                                            modifier = Modifier.size(16.dp),
                                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmail,
                                            contentDescription = null,
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text(
                                            text = stringResource(R.string.button_bind),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                },
                            )
                        }
                        // 海外渠道不提供绑定手机功能, 不展示手机号行
                        if (LoginChannelConfig.getConfigByFlavor().bindPhoneSupported) {
                            GlassListItem(
                                headlineContent = {
                                    Text(
                                        text = stringResource(R.string.profile_user_info_phone),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                trailingContent = {
                                    if (loginState.phone.isEmpty()) {
                                        GlassTonalButton(
                                            onClick = { loginComponent.showBindPhone() },
                                            colors = AppTheme.colors.getSecondaryContainerButtonColors(),
                                        ) {
                                            Icon(
                                                modifier = Modifier.size(16.dp),
                                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhone,
                                                contentDescription = null,
                                            )
                                            Spacer(modifier = Modifier.size(8.dp))
                                            Text(
                                                text = stringResource(R.string.button_bind),
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = loginState.phone,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                            )
                        }
                        // 已绑手机走短信验证码,未绑手机但有真实邮箱(非占位邮箱)走邮箱验证码
                        if (loginState.phone.isNotEmpty() || isBoundRealEmail(loginState.emailOrMobile)) {
                            GlassListItem(
                                onClick = { showChangePasswordSheet.value = true },
                                headlineContent = {
                                    Text(
                                        text = stringResource(R.string.profile_change_password),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                trailingContent = {
                                    Icon(
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                            )
                        }
                    }
                }

                // ── Local personal profile entry (navigates to LocalPersonalProfileScreen) ──
                item(key = "local_personal_profile", contentType = "card") {
                    val summaryText = formatLocalProfileSummary(
                        profile = localProfile,
                        notSetLabel = stringResource(R.string.local_profile_not_set),
                        maleLabel = stringResource(R.string.local_profile_gender_male),
                        femaleLabel = stringResource(R.string.local_profile_gender_female),
                    )
                    AboutGlassCard {
                        GlassListItem(
                            onClick = onNavigateToLocalProfile,
                            headlineContent = {
                                Text(
                                    text = stringResource(R.string.local_profile_title),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = summaryText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 180.dp),
                                        textAlign = TextAlign.End,
                                    )
                                    Icon(
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                        )
                    }
                }

                // ── Account info ──
                item(key = "account_info", contentType = "card") {
                    AboutGlassCard {
                        GlassListItemText(
                            headline = stringResource(R.string.profile_user_info_points),
                            value = StringUtils.formatNumber(loginState.points),
                        )
                        GlassListItem(
                            onClick = onNavigateToVipLevel,
                            headlineContent = {
                                Text(
                                    text = stringResource(R.string.vip_level_current),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val levelInfo = vipLevelList.getOrNull(loginState.vipLevel) ?: vipLevelList[0]
                                    Text(
                                        text = "VIP ${loginState.vipLevel} · ${stringResource(levelInfo.nameRes)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Icon(
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKeyboardArrowRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                        )
                        GlassListItem(
                            headlineContent = {
                                Text(
                                    text = stringResource(R.string.profile_user_info_invitation_code),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            trailingContent = {
                                GlassTonalButton(
                                    onClick = {
                                        Clipboard.copy(loginState.invitationCode)
                                    },
                                    colors = AppTheme.colors.getSecondaryContainerButtonColors(),
                                ) {
                                    Icon(
                                        modifier = Modifier.size(16.dp),
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(
                                        text = loginState.invitationCode,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            },
                        )
                    }
                }

                // ── Danger zone ──
                item(key = "danger_zone", contentType = "card") {
                    AboutGlassCard {
                        GlassLongPressItem(
                            countdownTime = countdownTime,
                            onLongPressTrigger = { showLogoutDialog.value = true },
                            headlineContent = {
                                Text(
                                    text = stringResource(R.string.profile_user_info_Logout),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    // 长语种下宁可省略号,也不要被 trailing 挤成一列竖排
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingContent = {
                                Row(
                                    // ListItem 先量 trailing:M3 的 headline 是 weight(1f),
                                    // 这里不封顶的话长提示(hi/de/ru…)会把标题压成一个字符宽
                                    modifier = Modifier.widthIn(max = 200.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.profile_Logout_desc),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.End,
                                        // 加权(不填充)让文字只占剩余宽度,保住右侧图标
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Icon(
                                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDeleteForever,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            },
                        )
                    }
                }

                // ── Exit button ──
                item(key = "exit_button", contentType = "button") {
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassButton(
                        onClick = { showExitDialog.value = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = AppTheme.dimens.normalButtonHeight),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineExitToApp,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.profile_user_info_exit),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                item(key = "bottom_spacer", contentType = "spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    // ── Dialogs ──
    ConfirmDialog(
        showDialog = showExitDialog,
        title = stringResource(R.string.login_closing),
        onConfirm = {
            loginComponent.loginExit()
            showExitDialog.value = false
        },
        confirmButtonText = stringResource(R.string.button_confirm),
        dismissButtonText = stringResource(R.string.button_cancel),
        onDismiss = { showExitDialog.value = false },
        icon = {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDoorBack,
                contentDescription = null,
            )
        },
        message = stringResource(R.string.login_closing_sub),
    )

    ConfirmContentDialog(
        showDialog = showLogoutDialog,
        title = stringResource(R.string.login_logout),
        onConfirm = {
            loginComponent.loginOut()
            showLogoutDialog.value = false
        },
        confirmButtonText = stringResource(R.string.button_confirm),
        dismissButtonText = stringResource(R.string.button_cancel),
        onDismiss = { showLogoutDialog.value = false },
        icon = {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineDoorBack,
                contentDescription = null,
            )
        },
    ) {
        Text(
            text = stringResource(R.string.login_out_sub),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Start,
        )
        Spacer(modifier = Modifier.size(8.dp))
        OneBoxListItem(
            headlineContent = {
                Text(
                    text = stringResource(R.string.profile_user_info_points),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            trailingContent = {
                Text(
                    text = loginState.points.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
        )
    }

    if (showNicknameDialog.value) {
        NicknameEditDialog(
            currentNickname = loginState.nickname,
            onDismiss = { showNicknameDialog.value = false },
            onConfirm = { nickname ->
                loginComponent.updateNickname(
                    nickname = nickname,
                    onSuccess = {
                        ActionUtils.showToast(R.string.profile_nickname_updated)
                        showNicknameDialog.value = false
                    },
                    onFail = {
                        ActionUtils.showError(it)
                    }
                )
            },
        )
    }

    if (showChangePasswordSheet.value) {
        ChangePasswordSheet(
            loginComponent = loginComponent,
            onDismiss = { showChangePasswordSheet.value = false },
        )
    }

    if (showBindEmailSheet.value) {
        BindEmailSheet(
            loginComponent = loginComponent,
            onDismiss = { showBindEmailSheet.value = false },
        )
    }

    if (showVerifyEmailSheet.value) {
        VerifyEmailSheet(
            loginComponent = loginComponent,
            onDismiss = { showVerifyEmailSheet.value = false },
        )
    }
}

// ──────────────────────────────────────────────────────────────
//  Glass-style list item helpers (private to this file)
// ──────────────────────────────────────────────────────────────

@Composable
private fun GlassListItem(
    headlineContent: @Composable ColumnScope.() -> Unit,
    trailingContent: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    OneBoxListItem(
        modifier = modifier,
        onClick = onClick,
        headlineContent = headlineContent,
        trailingContent = trailingContent,
    )
}

@Composable
private fun GlassListItemText(
    headline: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    GlassListItem(
        modifier = modifier,
        headlineContent = {
            Text(
                text = headline,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        trailingContent = {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun GlassLongPressItem(
    headlineContent: @Composable ColumnScope.() -> Unit,
    trailingContent: @Composable (RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onLongPressTrigger: () -> Unit = {},
    countdownTime: MutableIntState = remember { mutableIntStateOf(COUNT_DOWN_TIME) },
) {
    val coroutineScope = rememberCoroutineScope()
    var countdownJob: Job? by remember { mutableStateOf(null) }
    var isPressed by remember { mutableStateOf(false) }

    OneBoxListItem(
        modifier = modifier
            .pointerInteropFilter { event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        isPressed = true
                        countdownTime.intValue = COUNT_DOWN_TIME
                        countdownJob?.cancel()
                        countdownJob = coroutineScope.launch {
                            repeat(COUNT_DOWN_TIME) {
                                delay(1000.milliseconds)
                                countdownTime.intValue--
                            }
                            onLongPressTrigger()
                        }
                        true
                    }

                    android.view.MotionEvent.ACTION_UP,
                    android.view.MotionEvent.ACTION_CANCEL -> {
                        isPressed = false
                        countdownJob?.cancel()
                        countdownTime.intValue = COUNT_DOWN_TIME
                        true
                    }

                    else -> false
                }
            }
            .then(
                if (isPressed) {
                    Modifier.glassBackground(
                        style = GlassStyle.Thin,
                        color = MaterialTheme.colorScheme.errorContainer,
                        borderWidth = 0.dp,
                    )
                } else {
                    Modifier
                }
            ),
        headlineContent = headlineContent,
        trailingContent = trailingContent,
    )
}

@Composable
private fun NicknameEditDialog(
    currentNickname: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val nicknameState = rememberTextFieldState(initialText = currentNickname)
    var showError by remember { mutableStateOf(false) }
    LaunchedEffect(nicknameState.text) {
        if (showError) showError = false
    }
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.profile_change_nickname))
        },
        text = {
            GlassOutlinedTextField(
                state = nicknameState,
                modifier = Modifier.fillMaxWidth(),
                lineLimits = TextFieldLineLimits.SingleLine,
                isError = showError,
                supportingText = {
                    if (showError) {
                        ErrorTextInputField(text = stringResource(R.string.profile_nickname_rule))
                    }
                },
            )
        },
        confirmButton = {
            OnePrimaryButton(
                text = stringResource(R.string.button_confirm),
                onClick = {
                    val trimmed = nicknameState.text.toString().trim()
                    if (isValidNickname(trimmed)) {
                        onConfirm(trimmed)
                    } else {
                        showError = true
                    }
                },
            )
        },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(R.string.button_cancel),
                onClick = onDismiss,
            )
        },
    )
}

/**
 * 昵称规则:2~20 个字符,仅支持中英文、数字、空格以及 _ - ·
 */
private fun isValidNickname(nickname: String): Boolean {
    if (nickname.length !in 2..20) return false
    return nickname.all {
        it.isLetterOrDigit() || it == ' ' || it == '_' || it == '-' || it == '·'
    }
}

/**
 * 是否已绑定真实邮箱:合法邮箱格式且非占位域名(@example.com / @google.user)
 */
private fun isBoundRealEmail(emailOrMobile: String): Boolean {
    if (!StringUtils.isValidEmail(emailOrMobile)) return false
    return !emailOrMobile.endsWith("@example.com") &&
        !emailOrMobile.endsWith("@google.user")
}
