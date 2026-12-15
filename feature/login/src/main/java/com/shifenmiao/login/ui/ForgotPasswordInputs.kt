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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.shifenmiao.core.R
import com.shifenmiao.login.state.ForgotPasswordState
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.base.ui.EmailTextField
import com.wanbaohe.base.ui.ErrorTextInputField
import com.wanbaohe.base.ui.PasswordTextField
import com.wanbaohe.base.ui.clearFocusOnKeyboardDismiss
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun ForgotPasswordInputs(
    forgotPasswordState: ForgotPasswordState,
    onEmailChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSendCode: () -> Unit,
    onSubmit: () -> Unit,
) {
    val emailState = rememberTextFieldState(initialText = forgotPasswordState.email)
    val codeState = rememberTextFieldState(initialText = forgotPasswordState.code)
    val newPasswordState = rememberTextFieldState(initialText = forgotPasswordState.newPassword)
    val confirmPasswordState = rememberTextFieldState(initialText = forgotPasswordState.confirmPassword)
    val latestEmailChange by rememberUpdatedState(onEmailChange)
    val latestCodeChange by rememberUpdatedState(onCodeChange)
    val latestNewPasswordChange by rememberUpdatedState(onNewPasswordChange)
    val latestConfirmPasswordChange by rememberUpdatedState(onConfirmPasswordChange)

    LaunchedEffect(emailState) {
        snapshotFlow { emailState.text.toString() }
            .distinctUntilChanged()
            .collect { latestEmailChange(it) }
    }
    LaunchedEffect(forgotPasswordState.email) {
        if (forgotPasswordState.email != emailState.text.toString()) {
            emailState.setTextAndPlaceCursorAtEnd(forgotPasswordState.email)
        }
    }
    LaunchedEffect(codeState) {
        snapshotFlow { codeState.text.toString() }
            .distinctUntilChanged()
            .collect { latestCodeChange(it) }
    }
    LaunchedEffect(forgotPasswordState.code) {
        if (forgotPasswordState.code != codeState.text.toString()) {
            codeState.setTextAndPlaceCursorAtEnd(forgotPasswordState.code)
        }
    }
    LaunchedEffect(newPasswordState) {
        snapshotFlow { newPasswordState.text.toString() }
            .distinctUntilChanged()
            .collect { latestNewPasswordChange(it) }
    }
    LaunchedEffect(forgotPasswordState.newPassword) {
        if (forgotPasswordState.newPassword != newPasswordState.text.toString()) {
            newPasswordState.setTextAndPlaceCursorAtEnd(forgotPasswordState.newPassword)
        }
    }
    LaunchedEffect(confirmPasswordState) {
        snapshotFlow { confirmPasswordState.text.toString() }
            .distinctUntilChanged()
            .collect { latestConfirmPasswordChange(it) }
    }
    LaunchedEffect(forgotPasswordState.confirmPassword) {
        if (forgotPasswordState.confirmPassword != confirmPasswordState.text.toString()) {
            confirmPasswordState.setTextAndPlaceCursorAtEnd(forgotPasswordState.confirmPassword)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        EmailTextField(
            state = emailState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingLarge),
            label = stringResource(id = R.string.forgot_password_email_hint),
            isError = forgotPasswordState.errorState.emailErrorState.hasError,
            errorText = stringResource(id = forgotPasswordState.errorState.emailErrorState.errorMessageStringResource),
            imeAction = ImeAction.Next
        )

        Spacer(modifier = Modifier.height(AppTheme.dimens.paddingNormal))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val focusManager = LocalFocusManager.current
            GlassOutlinedTextField(
                state = codeState,
                modifier = Modifier
                    .weight(1f)
                    .clearFocusOnKeyboardDismiss(),
                label = {
                    Text(text = stringResource(id = R.string.forgot_password_code_hint))
                },
                lineLimits = TextFieldLineLimits.SingleLine,
                isError = forgotPasswordState.errorState.codeErrorState.hasError,
                supportingText = {
                    if (forgotPasswordState.errorState.codeErrorState.hasError) {
                        ErrorTextInputField(text = stringResource(id = forgotPasswordState.errorState.codeErrorState.errorMessageStringResource))
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                ),
                onKeyboardAction = KeyboardActionHandler { focusManager.clearFocus() },
            )

            Spacer(modifier = Modifier.width(8.dp))

            GlassTonalButton(
                onClick = onSendCode,
                enabled = forgotPasswordState.countdown == 0,
                colors = AppTheme.colors.getSecondaryContainerButtonColors(),
                shape = OneBoxDesignSystem.pillShape,
            ) {
                Text(
                    text = if (forgotPasswordState.countdown > 0) {
                        stringResource(R.string.forgot_password_resend_code, forgotPasswordState.countdown)
                    } else {
                        stringResource(R.string.forgot_password_send_code)
                    }
                )
            }
        }

        PasswordTextField(
            state = newPasswordState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingLarge),
            label = stringResource(id = R.string.forgot_password_new_password_hint),
            isError = forgotPasswordState.errorState.newPasswordErrorState.hasError,
            errorText = stringResource(id = forgotPasswordState.errorState.newPasswordErrorState.errorMessageStringResource),
            imeAction = ImeAction.Next,
        )

        PasswordTextField(
            state = confirmPasswordState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingLarge),
            label = stringResource(id = R.string.forgot_password_confirm_password_hint),
            isError = forgotPasswordState.errorState.confirmPasswordErrorState.hasError,
            errorText = stringResource(id = forgotPasswordState.errorState.confirmPasswordErrorState.errorMessageStringResource),
        )

        OnePrimaryButton(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AppTheme.dimens.paddingExtraLarge)
                .heightIn(min = AppTheme.dimens.normalButtonHeight),
            text = stringResource(id = R.string.forgot_password_submit),
            onClick = onSubmit
        )
    }
}
