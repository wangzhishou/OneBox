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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.model.login.LoginMethod
import com.shifenmiao.model.login.LoginState
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.base.ui.EmailTextField
import com.wanbaohe.base.ui.PasswordTextField
import com.wanbaohe.core.ui.widget.glass.GlassTextButton

@Composable
fun LoginInputs(
    loginState: LoginState,
    emailOrMobileState: TextFieldState,
    passwordState: TextFieldState,
    captchaState: TextFieldState,
    isUserAgreementChecked: MutableState<Boolean>,
    onEmailChangedForCaptcha: () -> Unit,
    onClearEmailOrMobileError: () -> Unit,
    onClearPasswordError: () -> Unit,
    onClearCaptchaError: () -> Unit,
    onCaptchaRefresh: () -> Unit,
    onSubmit: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    onNavigateToRegistration: () -> Unit
) {
    var previousEmail by remember { mutableStateOf(emailOrMobileState.text.toString()) }
    LaunchedEffect(emailOrMobileState.text) {
        val current = emailOrMobileState.text.toString()
        if (current != previousEmail) {
            previousEmail = current
            onEmailChangedForCaptcha()
        }
        if (loginState.errorState.emailOrMobileErrorState.hasError) {
            onClearEmailOrMobileError()
        }
    }
    LaunchedEffect(passwordState.text) {
        if (loginState.errorState.passwordErrorState.hasError) {
            onClearPasswordError()
        }
    }

    // Login Inputs Section
    Column(modifier = Modifier.fillMaxWidth()) {

        // Email or Mobile Number
        EmailTextField(
            state = emailOrMobileState,
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(id = R.string.login_email_id_or_phone_label),
            isError = loginState.errorState.emailOrMobileErrorState.hasError,
            errorText = stringResource(id = loginState.errorState.emailOrMobileErrorState.errorMessageStringResource)
        )

        // Password
        PasswordTextField(
            state = passwordState,
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(id = R.string.login_password_label),
            isError = loginState.errorState.passwordErrorState.hasError,
            errorText = stringResource(id = loginState.errorState.passwordErrorState.errorMessageStringResource),
        )

        if (loginState.captchaRequired) {
            CaptchaInputRow(
                state = captchaState,
                captchaImageBase64 = loginState.captchaImageBase64,
                isLoading = loginState.isCaptchaLoading,
                isError = loginState.errorState.captchaErrorState.hasError,
                errorText = stringResource(loginState.errorState.captchaErrorState.errorMessageStringResource),
                onRefresh = onCaptchaRefresh,
                modifier = Modifier.padding(top = AppTheme.dimens.paddingNormal),
                onClearError = onClearCaptchaError,
            )
        }

        // Register (left) & Forgot Password (right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingSmall),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(id = R.string.do_not_have_account),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GlassTextButton(
                    onClick = onNavigateToRegistration,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(id = R.string.register),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            GlassTextButton(
                onClick = onForgotPasswordClick,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.forgot_password),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        LoginAgreementRow(
            isUserAgreementChecked = isUserAgreementChecked,
            modifier = Modifier.padding(top = AppTheme.dimens.paddingSmall),
        )

        Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))

        // Login Submit Button
        LoginSubmitButton(
            enabled = !loginState.isLoggingIn && !loginState.isCaptchaLoading,
            isLoading = loginState.loggingInMethod == LoginMethod.ACCOUNT,
            onClick = onSubmit,
        )
    }
}
