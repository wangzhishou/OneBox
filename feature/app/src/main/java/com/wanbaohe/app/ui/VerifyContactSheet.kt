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

package com.wanbaohe.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.ErrorTextInputField
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.core.R
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.login.LoginChannelConfig
import com.shifenmiao.model.user.event.BindPhoneEvent
import com.shifenmiao.storage.TokenStorage
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import kotlinx.coroutines.delay

/**
 * 联系方式验证引导弹层: 未验证用户使用 AI 功能前触发, 单弹层完成验证。
 * 已绑真实邮箱 → 直接向该邮箱发码验证; 未绑邮箱 → 输入新邮箱发码绑定(验证码通过即视为已验证);
 * 国内渠道额外提供手机号验证入口(跳转全局 BindPhoneSheet 流程)。
 */
@Composable
fun VerifyContactSheet(
    loginComponent: LoginComponent,
    onVerified: () -> Unit,
    onDismiss: () -> Unit,
    onSwitchToBindPhone: () -> Unit = onDismiss,
) {
    // 已绑真实邮箱: 验证现有邮箱(confirm-email); 否则: 绑定新邮箱(bind-email, 服务端同时置 confirmed)
    val boundEmail = remember { boundRealEmail() }
    val confirmMode = boundEmail != null

    val emailState = rememberTextFieldState(initialText = boundEmail.orEmpty())
    val codeState = rememberTextFieldState()
    var isEmailError by remember { mutableStateOf(false) }
    var isCodeError by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    LaunchedEffect(emailState.text) {
        if (isEmailError) isEmailError = false
    }
    LaunchedEffect(codeState.text) {
        if (isCodeError) isCodeError = false
    }

    EnhancedModalBottomSheet(
        visible = true,
        onDismiss = { onDismiss() },
        title = stringResource(R.string.identity_verification),
        enableBackHandler = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = AppTheme.dimens.pageHorizontal)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(id = R.string.verify_contact_ai_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (confirmMode) {
                Text(
                    text = stringResource(R.string.profile_code_send_to, emailState.text.toString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start,
                )
            } else {
                GlassOutlinedTextField(
                    state = emailState,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(text = stringResource(id = R.string.profile_user_info_email))
                    },
                    isError = isEmailError,
                    supportingText = {
                        if (isEmailError) {
                            ErrorTextInputField(text = stringResource(id = R.string.forgot_password_error_invalid_email))
                        }
                    },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Start),
                    colors = AppTheme.colors.getOutlinedTextFieldColors(),
                    keyboardOptions = KeyboardOptions.Default.copy(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    onKeyboardAction = KeyboardActionHandler { focusManager.clearFocus() }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassOutlinedTextField(
                    state = codeState,
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(text = stringResource(R.string.code_number))
                    },
                    label = {
                        Text(
                            text = stringResource(id = R.string.input_code_number),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    isError = isCodeError,
                    supportingText = {
                        if (isCodeError) {
                            ErrorTextInputField(text = stringResource(id = R.string.code_number_error))
                        }
                    },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Start),
                    colors = AppTheme.colors.getOutlinedTextFieldColors(),
                    keyboardOptions = KeyboardOptions.Default.copy(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    onKeyboardAction = KeyboardActionHandler { focusManager.clearFocus() }
                )
                Spacer(modifier = Modifier.width(8.dp))
                SendVerifyContactCodeButton(
                    loginComponent = loginComponent,
                    confirmMode = confirmMode,
                    email = { emailState.text.toString().trim() },
                    onInvalidEmail = { isEmailError = true }
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            OnePrimaryButton(
                text = stringResource(id = R.string.button_confirm),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val code = codeState.text.toString().trim()
                    isCodeError = !StringUtils.isValidCode(code)
                    if (confirmMode) {
                        if (!isCodeError) {
                            loginComponent.confirmEmail(
                                code = code,
                                onSuccess = {
                                    ActionUtils.showToast(R.string.profile_email_verified_success)
                                    onVerified()
                                },
                                onFail = { ActionUtils.showError(it) }
                            )
                        }
                    } else {
                        val trimmedEmail = emailState.text.toString().trim()
                        isEmailError = !StringUtils.isValidEmail(trimmedEmail)
                        if (!isEmailError && !isCodeError) {
                            loginComponent.bindEmail(
                                email = trimmedEmail,
                                code = code,
                                onSuccess = {
                                    ActionUtils.showToast(R.string.profile_email_verified_success)
                                    onVerified()
                                },
                                onFail = { ActionUtils.showError(it) }
                            )
                        }
                    }
                },
            )
            // 海外渠道不提供绑定手机功能
            if (LoginChannelConfig.getConfigByFlavor().bindPhoneSupported) {
                Spacer(modifier = Modifier.height(8.dp))
                OneSecondaryButton(
                    text = stringResource(id = R.string.verify_contact_by_phone),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        AppEventBus.emit(
                            BindPhoneEvent(
                                source = "VerifyContactSheet",
                                onSuccess = onVerified,
                            )
                        )
                        onSwitchToBindPhone()
                    },
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SendVerifyContactCodeButton(
    loginComponent: LoginComponent,
    confirmMode: Boolean,
    email: () -> String,
    onInvalidEmail: () -> Unit,
) {
    val countdown = remember { mutableIntStateOf(0) }
    var isSending by remember { mutableStateOf(false) }

    if (countdown.intValue > 0) {
        LaunchedEffect(countdown.intValue) {
            delay(1000L)
            countdown.intValue -= 1
        }
    }

    GlassTonalButton(
        onClick = {
            if (isSending) return@GlassTonalButton
            val onError: (String) -> Unit = { error: String ->
                ActionUtils.showError(error)
                isSending = false
            }
            val onSuccess: () -> Unit = {
                ActionUtils.showToast(R.string.forgot_password_code_sent)
                countdown.intValue = 60
                isSending = false
            }
            if (confirmMode) {
                isSending = true
                loginComponent.sendConfirmEmailCode(onError = onError, onSuccess = onSuccess)
            } else {
                val trimmedEmail = email()
                if (StringUtils.isValidEmail(trimmedEmail)) {
                    isSending = true
                    loginComponent.sendBindEmailCode(
                        email = trimmedEmail,
                        onError = onError,
                        onSuccess = onSuccess
                    )
                } else {
                    onInvalidEmail()
                }
            }
        },
        enabled = countdown.intValue == 0 && !isSending,
        borderWidth = 0.dp,
        colors = AppTheme.colors.getSecondaryContainerButtonColors()
    ) {
        if (isSending) {
            GlassCircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
        } else {
            Text(
                text = if (countdown.intValue > 0) {
                    stringResource(R.string.get_code_ed) + " (${countdown.intValue}s)"
                } else {
                    stringResource(R.string.get_code)
                }
            )
        }
    }
}

/** 当前账号绑定的真实邮箱(排除短信/ Google 一键登录的占位邮箱), 未绑定返回 null */
private fun boundRealEmail(): String? {
    val email = TokenStorage.getLoginInfo()?.user?.email.orEmpty()
    if (!StringUtils.isValidEmail(email)) return null
    if (email.endsWith("@example.com") || email.endsWith("@google.user")) return null
    return email
}
