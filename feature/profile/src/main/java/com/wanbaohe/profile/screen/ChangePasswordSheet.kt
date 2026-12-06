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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wanbaohe.base.ui.ErrorTextInputField
import com.wanbaohe.base.ui.PasswordTextField
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.core.R
import com.shifenmiao.login.state.LoginUiEvent
import com.shifenmiao.login.ui.CaptchaInputRow
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlinx.coroutines.delay

/**
 * 修改密码底部弹层:已绑手机走短信验证码,未绑手机但有真实邮箱走邮箱验证码
 */
@Composable
fun ChangePasswordSheet(
    loginComponent: LoginComponent,
    onDismiss: () -> Unit,
) {
    val loginState = LocalLoginState.current
    val usePhone = loginState.phone.isNotEmpty()
    val account = if (usePhone) maskPhone(loginState.phone) else loginState.emailOrMobile
    val codeNumber = remember { mutableStateOf("") }
    val newPassword = remember { mutableStateOf("") }
    val confirmPassword = remember { mutableStateOf("") }
    var isCodeError by remember { mutableStateOf(false) }
    var isPasswordError by remember { mutableStateOf(false) }
    var isConfirmError by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(usePhone) {
        if (usePhone) loginComponent.prepareSmsCaptcha()
    }

    EnhancedModalBottomSheet(
        visible = true,
        onDismiss = { onDismiss() },
        title = stringResource(R.string.profile_change_password),
        enableBackHandler = true,
    ) {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .fillMaxSize()
                .padding(horizontal = AppTheme.dimens.paddingNormal)
        ) {
            Spacer(modifier = Modifier.height(AppTheme.dimens.paddingSmall))
            Text(
                text = stringResource(R.string.profile_code_send_to, account),
                style = MaterialTheme.typography.labelMedium.copy(
                    textAlign = TextAlign.Start,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            )
            if (usePhone && loginState.captchaRequired) {
                CaptchaInputRow(
                    captchaCode = loginState.captchaCode,
                    captchaImageBase64 = loginState.captchaImageBase64,
                    isLoading = loginState.isCaptchaLoading,
                    isError = loginState.errorState.captchaErrorState.hasError,
                    errorText = stringResource(loginState.errorState.captchaErrorState.errorMessageStringResource),
                    onCodeChange = {
                        loginComponent.onUiEvent(LoginUiEvent.CaptchaCodeChanged(it))
                    },
                    onRefresh = loginComponent::refreshLoginCaptcha,
                )
                Spacer(modifier = Modifier.height(AppTheme.dimens.paddingSmall))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassOutlinedTextField(
                    modifier = Modifier.width(160.dp),
                    value = codeNumber.value,
                    onValueChange = { newValue: String ->
                        codeNumber.value = newValue
                        isCodeError = false
                    },
                    placeholder = {
                        Text(text = stringResource(R.string.code_number))
                    },
                    label = {
                        Text(text = stringResource(id = R.string.input_code_number))
                    },
                    isError = isCodeError,
                    supportingText = {
                        if (isCodeError) {
                            ErrorTextInputField(text = stringResource(id = R.string.code_number_error))
                        }
                    },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Start),
                    colors = AppTheme.colors.getOutlinedTextFieldColors(),
                    keyboardOptions = KeyboardOptions.Default.copy(
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { focusManager.clearFocus() }
                    )
                )
                Spacer(modifier = Modifier.width(AppTheme.dimens.paddingExtraSmall))
                SendChangePasswordCodeButton(
                    usePhone = usePhone,
                    phone = loginState.phone,
                    loginComponent = loginComponent,
                    captchaReady = loginState.captchaToken.isNotEmpty() &&
                        loginState.captchaCode.length == 6,
                    captchaLoading = loginState.isCaptchaLoading,
                )
            }
            Spacer(modifier = Modifier.height(AppTheme.dimens.paddingSmall))
            PasswordTextField(
                modifier = Modifier.fillMaxWidth(),
                value = newPassword.value,
                onValueChange = {
                    newPassword.value = it
                    isPasswordError = false
                },
                label = stringResource(R.string.profile_new_password),
                isError = isPasswordError,
                errorText = stringResource(R.string.profile_password_min_length),
                imeAction = ImeAction.Next
            )
            Spacer(modifier = Modifier.height(AppTheme.dimens.paddingSmall))
            PasswordTextField(
                modifier = Modifier.fillMaxWidth(),
                value = confirmPassword.value,
                onValueChange = {
                    confirmPassword.value = it
                    isConfirmError = false
                },
                label = stringResource(R.string.profile_confirm_new_password),
                isError = isConfirmError,
                errorText = stringResource(R.string.profile_password_mismatch),
            )
            Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
            Button(
                onClick = {
                    val code = codeNumber.value.trim()
                    val password = newPassword.value
                    isCodeError = !StringUtils.isValidCode(code)
                    isPasswordError = password.length < 6
                    isConfirmError = !isPasswordError && confirmPassword.value != password
                    if (!isCodeError && !isPasswordError && !isConfirmError) {
                        loginComponent.changePassword(
                            code = code,
                            newPassword = password,
                            onSuccess = {
                                ActionUtils.showToast(R.string.profile_password_changed)
                                onDismiss()
                            },
                            onFail = {
                                ActionUtils.showError(it)
                            }
                        )
                    }
                },
                colors = AppTheme.colors.getPrimaryButtonColors()
            ) {
                Text(
                    text = stringResource(id = R.string.button_confirm),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun SendChangePasswordCodeButton(
    usePhone: Boolean,
    phone: String,
    loginComponent: LoginComponent,
    captchaReady: Boolean,
    captchaLoading: Boolean,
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
            if (usePhone && !captchaReady) {
                loginComponent.prepareSmsCaptcha()
                ActionUtils.showToast(R.string.captcha_code_required)
                return@GlassTonalButton
            }
            isSending = true
            val onSendSuccess = {
                if (!usePhone) {
                    ActionUtils.showToast(R.string.forgot_password_code_sent)
                }
                countdown.intValue = 60
                isSending = false
            }
            val onSendError = { error: String ->
                ActionUtils.showError(error)
                isSending = false
            }
            if (usePhone) {
                loginComponent.sendCode(
                    value = phone,
                    sendType = 0,
                    onError = onSendError,
                    onSuccess = onSendSuccess
                )
            } else {
                loginComponent.sendChangePasswordEmailCode(
                    onError = onSendError,
                    onSuccess = onSendSuccess
                )
            }
        },
        enabled = countdown.intValue == 0 && !isSending && !captchaLoading,
        colors = AppTheme.colors.getSecondaryContainerButtonColors(),
        shape = OneBoxDesignSystem.pillShape,
    ) {
        if (isSending) {
            CircularProgressIndicator(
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

private fun maskPhone(phone: String): String {
    return if (phone.length >= 7) {
        phone.take(3) + "****" + phone.takeLast(4)
    } else {
        phone
    }
}
