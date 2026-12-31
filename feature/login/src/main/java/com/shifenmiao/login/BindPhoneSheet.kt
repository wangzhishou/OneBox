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

package com.shifenmiao.login

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.shifenmiao.base.utils.ActionUtils
import com.shifenmiao.base.utils.StringUtils
import com.shifenmiao.common.logic.AppComponent
import com.shifenmiao.core.R
import com.shifenmiao.login.ui.PhoneBody
import com.shifenmiao.login.viewModel.LoginComponent
import com.shifenmiao.model.webview.WebViewParams
import com.shifenmiao.theme.AppTheme
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.text.HtmlText

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BindPhoneSheet(
    loginComponent: LoginComponent,
    appComponent: AppComponent
) {
    val loginState = LocalLoginState.current
    if (loginState.showBind) {
        EnhancedModalBottomSheet(
            visible = true,
            onDismiss = {
                loginComponent.hideBind()
            },
            title = stringResource(id = R.string.identity_verification),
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
                    text = stringResource(id = R.string.login_bind_phone),
                    style = MaterialTheme.typography.titleMediumEmphasized
                )
                Spacer(modifier = Modifier.height(4.dp))
                val context = LocalComponentActivity.current
                HtmlText(
                    html = context.getString(R.string.login_bind_phone_desc),
                    style = MaterialTheme.typography.bodySmall.copy(
                        textDecoration = TextDecoration.None,
                        textAlign = TextAlign.Start,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    hyperlinkStyle = MaterialTheme.typography.bodySmall.copy(
                        textDecoration = TextDecoration.None,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    enableAutoLinkify = false
                ) { uriString ->
                    val uri = uriString.toUri()
                    appComponent.showWebView(
                        WebViewParams(
                            title = uri.host ?: "",
                            url = uriString,
                            enableShare = false,
                        )
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val phoneState = rememberTextFieldState()
                val codeState = rememberTextFieldState()
                PhoneBody(
                    phoneState = phoneState,
                    codeState = codeState,
                    captchaState = loginComponent.loginCaptchaFieldState,
                    loginComponent = loginComponent
                )
                Spacer(modifier = Modifier.height(16.dp))
                OnePrimaryButton(
                    text = stringResource(id = R.string.button_bind),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val phone = phoneState.text.toString()
                        val code = codeState.text.toString()
                        if (StringUtils.isValidChinesePhoneNumber(phone)
                            && StringUtils.isValidCode(code)
                        ) {
                            loginComponent.bindPhone(
                                phone = phone,
                                code = code,
                                onSuccess = {
                                    loginComponent.hideBind()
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
}
