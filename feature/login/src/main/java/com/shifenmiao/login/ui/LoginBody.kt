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

package com.shifenmiao.login.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.core.R
import com.shifenmiao.login.state.LoginShowType
import com.shifenmiao.login.state.LoginUiEvent
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.model.login.LoginMethod
import com.shifenmiao.model.login.LoginState
import com.shifenmiao.model.login.LoginType
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLogin
import com.wanbaohe.base.ui.EmailTextField
import com.wanbaohe.core.ui.utils.navigation.LocalOnNavigate
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.system.OneBoxButtonIcon
import com.wanbaohe.core.ui.widget.system.OneBoxPillButton

@Composable
fun LoginBody(
    loginState: LoginState,
    loginComponent: LoginComponent,
    loginShowType: LoginShowType = LoginShowType.SCREEN,
    isUserAgreementChecked: MutableState<Boolean>,
    showAgreementDialog: MutableState<Boolean>,
    setConfirmAction: ((() -> Unit)) -> Unit
) {
    val focusManager = LocalFocusManager.current
    Column(
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                focusManager.clearFocus()
            }
            .padding(horizontal = AppTheme.dimens.pageHorizontal)
    ) {
        val options = loginComponent.getLoginList()
        var selectedLoginType by remember { mutableStateOf(loginComponent.getLoginType()) }
        GlassSegmentedButtonRow(
            options = options,
            selectedOption = selectedLoginType,
            onOptionSelected = {
                selectedLoginType = it
                loginComponent.onLoginMethodChanged()
            },
            modifier = Modifier.fillMaxWidth(),
            label = { loginType ->
                Text(
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    text = loginType.title,
                    style = MaterialTheme.typography.labelLarge,
                )
            },
        )

        Spacer(modifier = Modifier.padding(AppTheme.dimens.paddingNormal))
        when (selectedLoginType) {
            LoginType.EMAIL_LOGIN -> {
                EmailLoginBox(
                    loginShowType = loginShowType,
                    loginState = loginState,
                    loginComponent = loginComponent,
                    isUserAgreementChecked = isUserAgreementChecked,
                    showAgreementDialog = showAgreementDialog,
                    setConfirmAction = setConfirmAction
                )
            }
            LoginType.CODE_LOGIN -> {
                CodeLoginBox(
                    loginState = loginState,
                    loginComponent = loginComponent,
                    isUserAgreementChecked = isUserAgreementChecked,
                    showAgreementDialog = showAgreementDialog,
                    setConfirmAction = setConfirmAction
                )
            }
            LoginType.PHONE_LOGIN -> {
                PhoneLoginBox(
                    loginState = loginState,
                    loginComponent = loginComponent,
                    isUserAgreementChecked = isUserAgreementChecked,
                    showAgreementDialog = showAgreementDialog,
                    setConfirmAction = setConfirmAction
                )
            }
        }
    }
}

@Composable
internal fun LoginAgreementRow(
    isUserAgreementChecked: MutableState<Boolean>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAgreement(isUserAgreementChecked = isUserAgreementChecked)
    }
}

@Composable
internal fun LoginSubmitButton(
    enabled: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OneBoxPillButton(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AppTheme.dimens.normalButtonHeight),
        text = stringResource(id = R.string.login_button_text),
        enabled = enabled,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        leadingIcon = {
            if (isLoading) {
                GlassCircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                OneBoxButtonIcon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLogin,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        },
        onClick = onClick,
    )
}

@Composable
fun PhoneLoginBox(
    loginState: LoginState,
    loginComponent: LoginComponent,
    isUserAgreementChecked: MutableState<Boolean>,
    showAgreementDialog: MutableState<Boolean>,
    setConfirmAction: ((() -> Unit)) -> Unit
) {
    val phoneState = rememberTextFieldState()
    val codeState = rememberTextFieldState()
    val loginFun = {
        val phone = phoneState.text.toString()
        val code = codeState.text.toString()
        if (StringUtils.isValidChinesePhoneNumber(phone)
            && StringUtils.isValidCode(code)
        ) {
            loginComponent.loginByPhone(
                phone = phone,
                code = code,
                onSuccess = {
                },
                onFail = {
                    ActionUtils.showError(it)
                }
            )
        } else {
            ActionUtils.showError(R.string.please_enter_correct_phone_number_and_verification_code)
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        PhoneBody(
            phoneState = phoneState,
            codeState = codeState,
            captchaState = loginComponent.loginCaptchaFieldState,
            loginComponent = loginComponent,
            sendType = 1
        )
        LoginAgreementRow(
            isUserAgreementChecked = isUserAgreementChecked,
            modifier = Modifier.padding(top = AppTheme.dimens.paddingNormal),
        )
        Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
        LoginSubmitButton(
            enabled = !loginState.isLoggingIn,
            isLoading = loginState.loggingInMethod == LoginMethod.PHONE,
            onClick = {
                loginWithAgreementCheck(
                    isUserAgreementChecked = isUserAgreementChecked.value,
                    showAgreementDialog = showAgreementDialog,
                    setConfirmAction = setConfirmAction,
                ) {
                    loginFun.invoke()
                }
            }
        )
    }
}

@Composable
fun CodeLoginBox(
    loginState: LoginState,
    loginComponent: LoginComponent,
    isUserAgreementChecked: MutableState<Boolean>,
    showAgreementDialog: MutableState<Boolean>,
    setConfirmAction: ((() -> Unit)) -> Unit
) {
    val confirmFunction = {
        loginComponent.onUiEvent(loginUiEvent = LoginUiEvent.SubmitCode)
    }
    val verificationCodeState = loginComponent.verificationCodeFieldState
    LaunchedEffect(verificationCodeState.text) {
        if (loginState.errorState.verificationCodeErrorState.hasError) {
            loginComponent.clearVerificationCodeError()
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        WeChatQRCodeBox()

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(R.string.wechat_login_tips),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Start
        )

        EmailTextField(
            state = verificationCodeState,
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(id = R.string.login_verification_code_label),
            isError = loginState.errorState.verificationCodeErrorState.hasError,
            errorText = stringResource(id = loginState.errorState.verificationCodeErrorState.errorMessageStringResource)
        )

        LoginAgreementRow(
            isUserAgreementChecked = isUserAgreementChecked,
            modifier = Modifier.padding(top = AppTheme.dimens.paddingNormal),
        )
        Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))
        LoginSubmitButton(
            enabled = !loginState.isLoggingIn,
            isLoading = loginState.loggingInMethod == LoginMethod.CODE,
            onClick = {
                loginWithAgreementCheck(
                    isUserAgreementChecked = isUserAgreementChecked.value,
                    showAgreementDialog = showAgreementDialog,
                    setConfirmAction = setConfirmAction,
                ) {
                    confirmFunction.invoke()
                }
            }
        )
    }
}

@Composable
fun EmailLoginBox(
    loginState: LoginState,
    loginComponent: LoginComponent,
    isUserAgreementChecked: MutableState<Boolean>,
    loginShowType: LoginShowType,
    showAgreementDialog: MutableState<Boolean>,
    setConfirmAction: ((()->Unit)) -> Unit
) {
    val onNavigate = LocalOnNavigate.current
    val confirmFunction = {
        loginComponent.onUiEvent(loginUiEvent = LoginUiEvent.Submit)
    }
    // Login Inputs Composable
    LoginInputs(
        loginState = loginState,
        emailOrMobileState = loginComponent.emailOrMobileFieldState,
        passwordState = loginComponent.passwordFieldState,
        captchaState = loginComponent.loginCaptchaFieldState,
        isUserAgreementChecked = isUserAgreementChecked,
        onEmailChangedForCaptcha = loginComponent::resetLoginCaptchaState,
        onClearEmailOrMobileError = loginComponent::clearEmailOrMobileError,
        onClearPasswordError = loginComponent::clearPasswordError,
        onClearCaptchaError = loginComponent::clearLoginCaptchaError,
        onCaptchaRefresh = loginComponent::refreshLoginCaptcha,
        onSubmit = {
            loginWithAgreementCheck(
                isUserAgreementChecked = isUserAgreementChecked.value,
                showAgreementDialog = showAgreementDialog,
                setConfirmAction = setConfirmAction,
            ) {
                confirmFunction.invoke()
            }
        },

        onForgotPasswordClick = {
            loginComponent.showForgotPassword()
        },

        onNavigateToRegistration = {
            if (loginShowType == LoginShowType.SCREEN) {
                onNavigate(
                    Screen.Registration(
                        onLoginSuccess = {}
                    ))
            } else {
                loginComponent.showRegistration()
            }
        }
    )
}
