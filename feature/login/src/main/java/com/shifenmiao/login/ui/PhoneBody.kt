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

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.core.R
import com.shifenmiao.login.state.LoginUiEvent
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVerifiedUser
import com.wanbaohe.base.ui.ErrorTextInputField
import com.wanbaohe.base.ui.clearFocusOnKeyboardDismiss
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged


@Composable
fun PhoneBody(
    phoneNumber: MutableState<String>,
    codeNumber: MutableState<String>,
    loginComponent: LoginComponent,
    sendType: Int = 0
) {
    val loginState = LocalLoginState.current
    val isError = remember { mutableStateOf(false) }
    val sendOkPhone = remember { mutableStateOf("") }
    val phoneState = rememberTextFieldState(initialText = phoneNumber.value)
    val codeState = rememberTextFieldState(initialText = codeNumber.value)
    LaunchedEffect(loginComponent, sendType) {
        loginComponent.prepareSmsCaptcha()
    }
    LaunchedEffect(phoneState) {
        snapshotFlow { phoneState.text.toString() }
            .distinctUntilChanged()
            .collect { newValue ->
                phoneNumber.value = newValue
                if (sendOkPhone.value.isNotEmpty() && sendOkPhone.value != newValue) {
                    sendOkPhone.value = ""
                }
            }
    }
    LaunchedEffect(phoneNumber.value) {
        if (phoneNumber.value != phoneState.text.toString()) {
            phoneState.setTextAndPlaceCursorAtEnd(phoneNumber.value)
        }
    }
    LaunchedEffect(codeState) {
        snapshotFlow { codeState.text.toString() }
            .distinctUntilChanged()
            .collect { newValue ->
                codeNumber.value = newValue
            }
    }
    LaunchedEffect(codeNumber.value) {
        if (codeNumber.value != codeState.text.toString()) {
            codeState.setTextAndPlaceCursorAtEnd(codeNumber.value)
        }
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused = interactionSource.collectIsFocusedAsState().value
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    GlassOutlinedTextField(
        state = phoneState,
        modifier = Modifier
            .clearFocusOnKeyboardDismiss()
            .focusRequester(focusRequester)
            .padding(top = AppTheme.dimens.paddingSmall)
            .fillMaxWidth(),
        leadingIcon = {
            Text(text = "+86", color = MaterialTheme.colorScheme.primary)
        },
        placeholder = {
            Text(text = stringResource(R.string.phone_placeholder))
        },
        label = {
            Text(text = stringResource(id = R.string.input_phone_number))
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        isError = isError.value,
        supportingText = {
            if (isError.value) {
                ErrorTextInputField(text = stringResource(id = R.string.phone_number_error))
            }
        },
        trailingIcon = {
            if (sendOkPhone.value.isNotEmpty()) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Start),
        interactionSource = interactionSource,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Phone,
            imeAction = ImeAction.Done
        ),
        onKeyboardAction = KeyboardActionHandler { focusManager.clearFocus() }
    )
    LaunchedEffect(isFocused) {
        if (!isFocused && phoneNumber.value.isNotEmpty()) {
            isError.value = !StringUtils.isValidChinesePhoneNumber(phoneNumber.value)
        } else {
            isError.value = false
        }
    }
    if (loginState.captchaRequired) {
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
            modifier = Modifier.padding(top = AppTheme.dimens.paddingSmall),
        )
    }
    Spacer(modifier = Modifier.height(AppTheme.dimens.paddingSmall))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isCodeError = remember { mutableStateOf(false) }
        val codeInteractionSource = remember { MutableInteractionSource() }
        val codeIsFocused = codeInteractionSource.collectIsFocusedAsState().value
        GlassOutlinedTextField(
            state = codeState,
            modifier = Modifier.weight(1f),
            placeholder = {
                Text(text = stringResource(R.string.code_number))
            },
            label = {
                Text(text = stringResource(id = R.string.input_code_number))
            },
            isError = isCodeError.value,
            supportingText = {
                if (isCodeError.value) {
                    ErrorTextInputField(text = stringResource(id = R.string.code_number_error))
                }
            },
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Start),
            interactionSource = codeInteractionSource,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            onKeyboardAction = KeyboardActionHandler { focusManager.clearFocus() }
        )
        LaunchedEffect(codeIsFocused) {
            if (!codeIsFocused && codeNumber.value.isNotEmpty()) {
                isCodeError.value = !StringUtils.isValidCode(codeNumber.value)
            } else {
                isCodeError.value = false
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        SendCodeButton(
            phoneNumber = phoneNumber.value,
            validatedFail = {
                isError.value = true
            },
            loginComponent = loginComponent,
            onSendSuccess = {
                sendOkPhone.value = phoneNumber.value
            },
            sendType = sendType,
            captchaReady = loginState.captchaToken.isNotEmpty() &&
                loginState.captchaCode.length == 6 &&
                !loginState.isCaptchaLoading,
        )
    }
}

@Composable
fun SendCodeButton(
    phoneNumber: String,
    loginComponent: LoginComponent,
    validatedFail: () -> Unit,
    onSendSuccess: () -> Unit,
    sendType: Int,
    captchaReady: Boolean,
) {
    val countdown = remember { mutableIntStateOf(0) }
    val captchaRequiredMessage = stringResource(R.string.captcha_code_required)

    if (countdown.intValue > 0) {
        LaunchedEffect(countdown.intValue) {
            delay(1000L)
            countdown.intValue -= 1
        }
    }

    GlassTonalButton(
        onClick = {
            when {
                !StringUtils.isValidChinesePhoneNumber(phoneNumber) -> validatedFail.invoke()
                !captchaReady -> {
                    loginComponent.prepareSmsCaptcha()
                    AppToastHost.showToast(captchaRequiredMessage)
                }
                else -> loginComponent.sendCode(
                    value = phoneNumber,
                    sendType = sendType,
                    onError = {
                        AppToastHost.showToast(it, icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineError)
                    }
                ) {
                    onSendSuccess.invoke()
                    countdown.intValue = 60
                }
            }
        },
        enabled = countdown.intValue == 0,
        colors = AppTheme.colors.getSecondaryContainerButtonColors(),
        shape = OneBoxDesignSystem.pillShape,
    ) {
        Text(
            text = if (countdown.intValue > 0) {
                stringResource(R.string.get_code_ed) + " (${countdown.intValue}s)"
            } else {
                stringResource(R.string.get_code)
            }
        )
    }
}