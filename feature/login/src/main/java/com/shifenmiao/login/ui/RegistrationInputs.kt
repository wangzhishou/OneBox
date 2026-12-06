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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.wanbaohe.base.ui.EmailTextField
import com.wanbaohe.base.ui.PasswordTextField
import com.wanbaohe.base.ui.button.PrimaryButton
import com.shifenmiao.login.state.RegistrationState
import com.shifenmiao.theme.AppTheme
import com.shifenmiao.core.R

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
    // Login Inputs Section
    Column(modifier = Modifier.fillMaxWidth()) {
        // Email ID
        EmailTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingLarge),
            value = registrationState.emailId,
            onValueChange = onEmailIdChange,
            label = stringResource(id = R.string.registration_email_label),
            isError = registrationState.errorState.emailIdErrorState.hasError,
            errorText = stringResource(id = registrationState.errorState.emailIdErrorState.errorMessageStringResource),
            imeAction = ImeAction.Next
        )


        // Password
        PasswordTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingLarge),
            value = registrationState.password,
            onValueChange = onPasswordChange,
            label = stringResource(id = R.string.registration_password_label),
            isError = registrationState.errorState.passwordErrorState.hasError,
            errorText = stringResource(id = registrationState.errorState.passwordErrorState.errorMessageStringResource),
            imeAction = ImeAction.Next,
        )

        // Confirm Password
        PasswordTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingLarge),
            value = registrationState.confirmPassword,
            onValueChange = onConfirmPasswordChange,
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
        PrimaryButton(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingExtraLarge)
                .requiredHeight(AppTheme.dimens.normalButtonHeight),
            text = stringResource(id = R.string.registration_button_text),
            enable = enabled && !registrationState.isCaptchaLoading,
            onClick = onSubmit
        )

    }
}