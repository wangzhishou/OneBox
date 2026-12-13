/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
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

package com.wanbaohe.passwordvault.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFingerprint
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.passwordvault.R
import kotlinx.coroutines.launch

/**
 * 独立主口令解锁 / 历史口令迁移解锁对话框。
 *
 * - 当用户已将密码本升级为独立高强度主口令，或跨机恢复/历史改码导致全局授权码不匹配时弹出；
 * - 若设备已启用 Slot 2 本机生物识别，提供一键生物识别解锁快捷入口。
 */
@Composable
fun VaultMasterPasswordDialog(
    isRecoveryMode: Boolean,
    showBiometricButton: Boolean,
    onBiometricClick: () -> Unit,
    onSubmit: suspend (String) -> Result<Unit>,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var secret by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var isWorking by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val wrongPasswordMessage = stringResource(R.string.password_vault_wrong_password)

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = { if (!isWorking) onDismiss() },
        icon = {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock,
                contentDescription = null,
            )
        },
        title = {
            Text(
                text = stringResource(
                    if (isRecoveryMode) R.string.password_vault_recovery_unlock_title
                    else R.string.password_vault_unlock_title
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(
                        if (isRecoveryMode) R.string.password_vault_recovery_unlock_desc
                        else R.string.password_vault_master_password_unlock_desc
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OneBoxOutlinedTextField(
                    value = secret,
                    onValueChange = {
                        secret = it
                        errorText = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.password_vault_master_password)) },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Done,
                        keyboardType = KeyboardType.Password,
                    ),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                imageVector = if (visible) {
                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibilityOff
                                } else {
                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibility
                                },
                                contentDescription = null,
                            )
                        }
                    },
                )

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }

                if (showBiometricButton && !isRecoveryMode) {
                    GlassButton(
                        onClick = onBiometricClick,
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.password_vault_biometric_unlock))
                    }
                }
            }
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.password_vault_unlock),
                enabled = secret.isNotBlank() && !isWorking,
                onClick = {
                    isWorking = true
                    errorText = null
                    scope.launch {
                        val result = onSubmit(secret)
                        isWorking = false
                        if (result.isSuccess) {
                            onDismiss()
                        } else {
                            errorText = wrongPasswordMessage
                        }
                    }
                },
            )
        },
        dismissButton = {
            CancelButton(
                text = stringResource(R.string.password_vault_cancel),
                onClick = { if (!isWorking) onDismiss() },
            )
        },
    )
}
