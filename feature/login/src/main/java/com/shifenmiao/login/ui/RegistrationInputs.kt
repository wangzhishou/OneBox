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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.shifenmiao.core.R
import com.shifenmiao.login.state.RegistrationState
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.base.ui.EmailTextField
import com.wanbaohe.base.ui.PasswordTextField
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun RegistrationInputs(
    registrationState: RegistrationState,
    enabled: Boolean,
    onEmailIdChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onCaptchaCodeChange: (String) -> Unit,
    onCaptchaRefresh: () -> Unit,
    onSubmit: () -> Unit,
) {
    val emailState = rememberTextFieldState(initialText = registrationState.emailId)
    val passwordState = rememberTextFieldState(initialText = registrationState.password)
    val confirmPasswordState = rememberTextFieldState(initialText = registrationState.confirmPassword)
    val latestEmailChange by rememberUpdatedState(onEmailIdChange)
    val latestPasswordChange by rememberUpdatedState(onPasswordChange)
    val latestConfirmChange by rememberUpdatedState(onConfirmPasswordChange)

    LaunchedEffect(emailState) {
        snapshotFlow { emailState.text.toString() }
            .distinctUntilChanged()
            .collect { latestEmailChange(it) }
    }
    LaunchedEffect(registrationState.emailId) {
        if (registrationState.emailId != emailState.text.toString()) {
            emailState.setTextAndPlaceCursorAtEnd(registrationState.emailId)
        }
    }
    LaunchedEffect(passwordState) {
        snapshotFlow { passwordState.text.toString() }
            .distinctUntilChanged()
            .collect { latestPasswordChange(it) }
    }
    LaunchedEffect(registrationState.password) {
        if (registrationState.password != passwordState.text.toString()) {
            passwordState.setTextAndPlaceCursorAtEnd(registrationState.password)
        }
    }
    LaunchedEffect(confirmPasswordState) {
        snapshotFlow { confirmPasswordState.text.toString() }
            .distinctUntilChanged()
            .collect { latestConfirmChange(it) }
    }
    LaunchedEffect(registrationState.confirmPassword) {
        if (registrationState.confirmPassword != confirmPasswordState.text.toString()) {
            confirmPasswordState.setTextAndPlaceCursorAtEnd(registrationState.confirmPassword)
        }
    }

    // Login Inputs Section
    Column(modifier = Modifier.fillMaxWidth()) {
        // Email ID
        EmailTextField(
            state = emailState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingLarge),
            label = stringResource(id = R.string.registration_email_label),
            isError = registrationState.errorState.emailIdErrorState.hasError,
            errorText = stringResource(id = registrationState.errorState.emailIdErrorState.errorMessageStringResource),
            imeAction = ImeAction.Next
        )

        // Password
        PasswordTextField(
            state = passwordState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingLarge),
            label = stringResource(id = R.string.registration_password_label),
            isError = registrationState.errorState.passwordErrorState.hasError,
            errorText = stringResource(id = registrationState.errorState.passwordErrorState.errorMessageStringResource),
            imeAction = ImeAction.Next,
        )

        // Confirm Password
        PasswordTextField(
            state = confirmPasswordState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingLarge),
            label = stringResource(id = R.string.registration_confirm_password_label),
            isError = registrationState.errorState.confirmPasswordErrorState.hasError,
            errorText = stringResource(id = registrationState.errorState.confirmPasswordErrorState.errorMessageStringResource),
        )

        if (registrationState.captchaRequired) {
            CaptchaInputRow(
                captchaCode = registrationState.captchaCode,
                captchaImageBase64 = registrationState.captchaImageBase64,
                isLoading = registrationState.isCaptchaLoading,
                isError = registrationState.errorState.captchaErrorState.hasError,
                errorText = stringResource(registrationState.errorState.captchaErrorState.errorMessageStringResource),
                onCodeChange = onCaptchaCodeChange,
                onRefresh = onCaptchaRefresh,
                modifier = Modifier.padding(top = AppTheme.dimens.paddingLarge),
            )
        }

        // Registration Submit Button
        OnePrimaryButton(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingExtraLarge)
                .heightIn(min = AppTheme.dimens.normalButtonHeight),
            text = stringResource(id = R.string.registration_button_text),
            enabled = enabled && !registrationState.isCaptchaLoading,
            onClick = onSubmit
        )
    }
}