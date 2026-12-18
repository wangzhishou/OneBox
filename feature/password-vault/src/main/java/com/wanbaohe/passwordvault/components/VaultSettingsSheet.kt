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

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddToHome
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFingerprint
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImportExport
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff
import com.wanbaohe.base.ui.button.CancelButton
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.utils.helper.ContextUtils.createScreenShortcut
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.core.ui.widget.system.OpenSourceTrustTip
import com.wanbaohe.passwordvault.R
import com.wanbaohe.passwordvault.crypto.VaultSessionManager
import kotlinx.coroutines.launch

/**
 * 密码保险箱安全设置独立 Tab 页面：
 * - 进入即要求解锁（隐私优先开关）；
 * - 退后台自动锁定超时（立即 / 30 秒 / 1 分钟 / 5 分钟 / 永不）；
 * - 可选指纹 / 面容生物识别解锁（Android Keystore Slot 2）；
 * - 主密钥策略：默认复用全局授权码（Argon2id + DEK），可选升级/修改/回切独立高强度主口令；
 * - 浏览器密码 CSV 批量导入；
 * - 一键钉选「2FA 验证码」桌面快捷方式；
 * - 开源透明与本地加密提示（可跳转 GitHub）。
 */
@Composable
fun VaultSettingsTabContent(
    isUnlocked: Boolean,
    requireUnlockOnEnter: Boolean,
    autoLockTimeoutSeconds: Int,
    usesIndependentMasterPassword: Boolean,
    hasBiometricSlot: Boolean,
    isBiometricSupported: Boolean,
    onSetRequireUnlockOnEnter: (Boolean) -> Unit,
    onSetAutoLockTimeoutSeconds: (Int) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onRequestUnlockFirst: () -> Unit,
    onImportCsv: () -> Unit,
    onUpgradeIndependentPassword: suspend (String) -> Result<Unit>,
    onChangeIndependentPassword: suspend (oldPwd: String, newPwd: String) -> Result<Unit>,
    onRevertToGlobalAuthCode: suspend (globalCode: String) -> Result<Unit>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showUpgradeDialog by remember { mutableStateOf(false) }
    var showChangeIndependentDialog by remember { mutableStateOf(false) }
    var showRevertDialog by remember { mutableStateOf(false) }

    val timeoutOptions = listOf(
        0 to R.string.password_vault_autolock_immediate,
        30 to R.string.password_vault_autolock_30s,
        60 to R.string.password_vault_autolock_1m,
        300 to R.string.password_vault_autolock_5m,
        -1 to R.string.password_vault_autolock_never,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
            // 1. 进入即要求解锁开关
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.password_vault_setting_require_unlock),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.password_vault_setting_require_unlock_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    GlassSwitch(
                        checked = requireUnlockOnEnter,
                        onCheckedChange = onSetRequireUnlockOnEnter,
                    )
                }
            }

            // 2. 后台自动锁定超时
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.password_vault_setting_autolock),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlexBox(
                        modifier = Modifier.fillMaxWidth(),
                        config = {
                            wrap(FlexWrap.Wrap)
                            columnGap(6.dp)
                            rowGap(6.dp)
                        },
                    ) {
                        timeoutOptions.forEach { (seconds, labelRes) ->
                            GlassFilterChip(
                                selected = autoLockTimeoutSeconds == seconds,
                                onClick = { onSetAutoLockTimeoutSeconds(seconds) },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }
                }
            }

            // 3. 生物识别解锁（Android 9+ 支持强生物识别时显示）
            if (isBiometricSupported) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.password_vault_setting_biometric),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.password_vault_setting_biometric_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        GlassSwitch(
                            checked = hasBiometricSlot,
                            onCheckedChange = { enable ->
                                if (enable && !isUnlocked) {
                                    onRequestUnlockFirst()
                                } else {
                                    onToggleBiometric(enable)
                                }
                            },
                        )
                    }
                }
            }

            // 4. 主密钥模式（全局授权码 <-> 独立高强度主口令）
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKey,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.password_vault_setting_master_key_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(
                            if (usesIndependentMasterPassword) {
                                R.string.password_vault_setting_master_key_independent_desc
                            } else {
                                R.string.password_vault_setting_master_key_global_desc
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!usesIndependentMasterPassword) {
                        GlassButton(
                            onClick = {
                                if (!isUnlocked) onRequestUnlockFirst() else showUpgradeDialog = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(stringResource(R.string.password_vault_upgrade_independent_password))
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GlassButton(
                                onClick = { showChangeIndependentDialog = true },
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.password_vault_change_independent_password),
                                    maxLines = 1,
                                )
                            }
                            GlassButton(
                                onClick = {
                                    if (!isUnlocked) onRequestUnlockFirst() else showRevertDialog = true
                                },
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ) {
                                Text(
                                    text = stringResource(R.string.password_vault_revert_global_auth),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // 5. 导入浏览器密码（Apple / Chrome / Edge / Firefox 等 CSV）
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImportExport,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.password_vault_csv_import_entry_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(R.string.password_vault_csv_import_entry_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GlassButton(
                        onClick = onImportCsv,
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImportExport,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.password_vault_csv_pick_file))
                    }
                }
            }

            // 6. 独立「2FA 验证码」桌面快捷方式
            GlassButton(
                onClick = {
                    scope.launch {
                        context.createScreenShortcut(
                            screen = Screen.Authenticator2FA,
                            onFailure = {
                                Toast.makeText(
                                    context,
                                    R.string.password_vault_shortcut_failed,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAddToHome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.password_vault_pin_2fa_shortcut))
            }

            // 7. 开源透明与本地加密提示
            OpenSourceTrustTip(
                description = stringResource(R.string.password_vault_open_source_tip_desc),
            )
    }

    if (showUpgradeDialog) {
        SetIndependentPasswordDialog(
            requireOldPassword = false,
            onDismiss = { showUpgradeDialog = false },
            onSubmit = { _, newPwd -> onUpgradeIndependentPassword(newPwd) },
        )
    }

    if (showChangeIndependentDialog) {
        SetIndependentPasswordDialog(
            requireOldPassword = true,
            onDismiss = { showChangeIndependentDialog = false },
            onSubmit = { oldPwd, newPwd -> onChangeIndependentPassword(oldPwd, newPwd) },
        )
    }

    if (showRevertDialog) {
        RevertToGlobalAuthCodeDialog(
            onDismiss = { showRevertDialog = false },
            onSubmit = onRevertToGlobalAuthCode,
        )
    }
}

@Composable
private fun SetIndependentPasswordDialog(
    requireOldPassword: Boolean,
    onDismiss: () -> Unit,
    onSubmit: suspend (oldPwd: String, newPwd: String) -> Result<Unit>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var oldPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var showPwd by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val tooShortMsg = stringResource(
        R.string.password_vault_independent_password_min_len,
        VaultSessionManager.MIN_INDEPENDENT_PASSWORD_LENGTH,
    )
    val mismatchMsg = stringResource(R.string.password_vault_independent_password_mismatch)
    val wrongPwdMsg = stringResource(R.string.password_vault_wrong_password)
    val successMsg = stringResource(R.string.password_vault_independent_password_saved)

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = stringResource(
                    if (requireOldPassword) R.string.password_vault_change_independent_password
                    else R.string.password_vault_upgrade_independent_password
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (requireOldPassword) {
                    OneBoxOutlinedTextField(
                        value = oldPwd,
                        onValueChange = { oldPwd = it; errorText = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.password_vault_current_master_password)) },
                        singleLine = true,
                        visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                }
                OneBoxOutlinedTextField(
                    value = newPwd,
                    onValueChange = { newPwd = it; errorText = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.password_vault_new_master_password)) },
                    singleLine = true,
                    visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPwd = !showPwd }) {
                            Icon(
                                imageVector = if (showPwd) {
                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibilityOff
                                } else {
                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibility
                                },
                                contentDescription = null,
                            )
                        }
                    },
                )
                PasswordStrengthMeter(password = newPwd)
                OneBoxOutlinedTextField(
                    value = confirmPwd,
                    onValueChange = { confirmPwd = it; errorText = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.password_vault_confirm_master_password)) },
                    singleLine = true,
                    visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.password_vault_save),
                enabled = !isSaving && newPwd.isNotEmpty() && confirmPwd.isNotEmpty() &&
                    (!requireOldPassword || oldPwd.isNotEmpty()),
                onClick = {
                    when {
                        newPwd.length < VaultSessionManager.MIN_INDEPENDENT_PASSWORD_LENGTH -> {
                            errorText = tooShortMsg
                        }
                        newPwd != confirmPwd -> {
                            errorText = mismatchMsg
                        }
                        else -> {
                            isSaving = true
                            errorText = null
                            scope.launch {
                                val res = onSubmit(oldPwd, newPwd)
                                isSaving = false
                                if (res.isSuccess) {
                                    Toast.makeText(context, successMsg, Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                } else {
                                    errorText = wrongPwdMsg
                                }
                            }
                        }
                    }
                },
            )
        },
        dismissButton = {
            CancelButton(onClick = { if (!isSaving) onDismiss() })
        },
    )
}

@Composable
private fun RevertToGlobalAuthCodeDialog(
    onDismiss: () -> Unit,
    onSubmit: suspend (String) -> Result<Unit>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var globalCode by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val wrongMsg = stringResource(R.string.password_vault_wrong_password)
    val okMsg = stringResource(R.string.password_vault_revert_global_auth_done)

    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = stringResource(R.string.password_vault_revert_global_auth),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.password_vault_revert_global_auth_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OneBoxOutlinedTextField(
                    value = globalCode,
                    onValueChange = { raw ->
                        if (raw.length <= 6 && raw.all { it.isDigit() }) {
                            globalCode = raw
                            errorText = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.password_vault_global_auth_code_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(R.string.password_vault_save),
                enabled = globalCode.length == 6 && !isSaving,
                onClick = {
                    isSaving = true
                    errorText = null
                    scope.launch {
                        val res = onSubmit(globalCode)
                        isSaving = false
                        if (res.isSuccess) {
                            Toast.makeText(context, okMsg, Toast.LENGTH_SHORT).show()
                            onDismiss()
                        } else {
                            errorText = wrongMsg
                        }
                    }
                },
            )
        },
        dismissButton = {
            CancelButton(onClick = { if (!isSaving) onDismiss() })
        },
    )
}
