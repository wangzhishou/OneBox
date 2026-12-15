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
import androidx.compose.ui.unit.dp
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.core.R
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.base.ui.ErrorTextInputField
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassCircularProgressIndicator
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import kotlinx.coroutines.delay

/**
 * 验证邮箱底部弹层:向当前账号绑定的邮箱发验证码 → 输入验证码 → 确认验证
 */
@Composable
fun VerifyEmailSheet(
    loginComponent: LoginComponent,
    onDismiss: () -> Unit,
) {
    val loginState = LocalLoginState.current
    val email = loginState.emailOrMobile
    val codeState = rememberTextFieldState()
    var isCodeError by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(codeState.text) {
        if (isCodeError) isCodeError = false
    }

    EnhancedModalBottomSheet(
        visible = true,
        onDismiss = { onDismiss() },
        title = stringResource(R.string.profile_verify_email),
        enableBackHandler = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 12.dp)
        ) {
            Text(
                text = stringResource(R.string.profile_code_send_to, email),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassOutlinedTextField(
                    modifier = Modifier.weight(1f),
                    state = codeState,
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
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Start),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    onKeyboardAction = KeyboardActionHandler { focusManager.clearFocus() }
                )
                Spacer(modifier = Modifier.width(8.dp))
                SendConfirmEmailCodeButton(loginComponent = loginComponent)
            }
            Spacer(modifier = Modifier.height(16.dp))
            OnePrimaryButton(
                text = stringResource(id = R.string.button_confirm),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val code = codeState.text.toString().trim()
                    isCodeError = !StringUtils.isValidCode(code)
                    if (!isCodeError) {
                        loginComponent.confirmEmail(
                            code = code,
                            onSuccess = {
                                ActionUtils.showToast(R.string.profile_email_verified_success)
                                onDismiss()
                            },
                            onFail = {
                                ActionUtils.showError(it)
                            }
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun SendConfirmEmailCodeButton(
    loginComponent: LoginComponent,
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
            isSending = true
            loginComponent.sendConfirmEmailCode(
                onError = { error: String ->
                    ActionUtils.showError(error)
                    isSending = false
                },
                onSuccess = {
                    ActionUtils.showToast(R.string.forgot_password_code_sent)
                    countdown.intValue = 60
                    isSending = false
                }
            )
        },
        enabled = countdown.intValue == 0 && !isSending,
        colors = AppTheme.colors.getSecondaryContainerButtonColors(),
        shape = OneBoxDesignSystem.pillShape,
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
