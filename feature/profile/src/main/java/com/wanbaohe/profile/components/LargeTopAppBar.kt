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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.core.R
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.PersonAdd
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.wanbaohe.base.ui.ConfirmContentDialog
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.Clipboard
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem

@Composable
fun InvitationCodeAction(
    loginComponent: LoginComponent,
    compact: Boolean = false
) {
    val loginState = LocalLoginState.current

    val showDialog = remember { mutableStateOf(false) }
    val onClick = {
        if (loginState.isLogin) {
            showDialog.value = true
        } else {
            AppToastHost.showToast(AppContext.getString(R.string.login_first))
        }
    }
    // 展开态: 图标+文字标签(与消息中心入口风格统一); 折叠态: 纯图标按钮
    if (compact) {
        GlassIconButton(onClick = onClick) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.PersonAdd,
                contentDescription = stringResource(R.string.profile_user_info_invitation_code),
            )
        }
    } else {
        Column(
            modifier = Modifier
                .widthIn(max = 76.dp)
                .minimumInteractiveComponentSize()
                .clip(ThemeCorners(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.PersonAdd,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ProfileActionLabel(
                text = stringResource(R.string.profile_user_info_invitation_code),
            )
        }
    }

    if (showDialog.value) {
        ShowInvitationCodeDialog(
            isVisible = showDialog,
            onConfirmHandle = { invitationCode ->
                if (invitationCode.trim() == loginState.invitationCode) {
                    AppToastHost.showToast(AppContext.getString(R.string.profile_invitation_code_same))
                } else if (StringUtils.validateInvitationCode(invitationCode)) {
                    loginComponent.applyInvitationCode(
                        invitationCode = invitationCode,
                        onSuccess = {
                            showDialog.value = false
                        },
                        onFail = { tips ->
                            AppToastHost.showToast(tips)
                        }
                    )
                } else {
                    AppToastHost.showToast(AppContext.getString(R.string.profile_invitation_code_invalid))
                }
            },
            onDismissHandle = {
                // Optional: Handle dialog dismissal if needed
            }
        )
    }
}

/** 个人主页顶栏入口标签: 限宽内自适应字号并居中, 最多两行(超出省略), 避免长语种撑大按钮挤压昵称 */
@Composable
fun ProfileActionLabel(text: String) {
    val style = MaterialTheme.typography.labelMedium
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = style.copy(letterSpacing = 0.sp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        autoSize = TextAutoSize.StepBased(
            minFontSize = 9.sp,
            maxFontSize = style.fontSize,
            stepSize = 0.5.sp,
        ),
    )
}

@Composable
fun ShowInvitationCodeDialog(
    isVisible: MutableState<Boolean>,
    onConfirmHandle: (String) -> Unit = {},
    onDismissHandle: (() -> Unit)? = null
) {
    val invitationCodeState = rememberTextFieldState()
    var showError by remember { mutableStateOf(false) }
    val loginState = LocalLoginState.current
    val maxLengthFilter = remember {
        InputTransformation {
            if (length > 8) {
                revertAllChanges()
                showError = true
            } else {
                showError = false
            }
        }
    }

    if (isVisible.value) {
        ConfirmContentDialog(
            showDialog = isVisible,
            onDismiss = {
                onDismissHandle?.invoke()
                isVisible.value = false
            },
            title = stringResource(R.string.profile_input_invitation_code),
            confirmButtonText = stringResource(id = R.string.button_confirm),
            dismissButtonText = stringResource(id = R.string.button_cancel),
            onConfirm = {
                onConfirmHandle(invitationCodeState.text.toString())
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 16.dp)
            ) {
                // 我的邀请码玻璃卡片: 整行可点一键复制分享给好友, 与下方填写好友邀请码视觉分区
                GlassCard(
                    onClick = { Clipboard.copy(loginState.invitationCode) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = OneBoxDesignSystem.listRowShape,
                    style = GlassStyle.Regular,
                    borderWidth = 0.dp,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.copy_invitation_code_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SelectionContainer {
                                Text(
                                    text = loginState.invitationCode,
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Icon(
                                modifier = Modifier.size(16.dp),
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCopy,
                                contentDescription = stringResource(R.string.copy),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.size(AppTheme.dimens.paddingNormal))
                GlassOutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    state = invitationCodeState,
                    isError = showError,
                    inputTransformation = maxLengthFilter,
                    supportingText = {
                        if (showError) {
                            Text(
                                text = stringResource(R.string.profile_invitation_code_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.input_invitation_code),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    trailingIcon = {
                        GlassIconButton(
                            onClick = {
                                Clipboard.getText { text ->
                                    invitationCodeState.setTextAndPlaceCursorAtEnd(text.take(8))
                                    showError = text.length > 8
                                }
                            },
                            showBackground = false,
                        ) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineContentPaste,
                                contentDescription = stringResource(R.string.draw_import_paste),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }
        }
    }
}
