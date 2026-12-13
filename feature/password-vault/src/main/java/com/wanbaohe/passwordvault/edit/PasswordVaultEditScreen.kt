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

package com.wanbaohe.passwordvault.edit

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.components.category.CategoryManagementDialog
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.model.Source
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCasino
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFingerprint
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinus
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShieldKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff
import com.wanbaohe.base.ui.button.ConfirmButton
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.rememberBarcodeScanner
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.passwordvault.R
import com.wanbaohe.passwordvault.components.CategoryPickerField
import com.wanbaohe.passwordvault.components.OtpAdvancedParamsFields
import com.wanbaohe.passwordvault.components.PasswordGeneratorDialog
import com.wanbaohe.passwordvault.components.PasswordStrengthMeter
import com.wanbaohe.passwordvault.components.VaultMasterPasswordDialog
import com.wanbaohe.passwordvault.edit.screenLogic.PasswordVaultEditComponent
import com.wanbaohe.passwordvault.model.PasswordVaultCategoryEvent
import com.wanbaohe.passwordvault.model.PasswordVaultCategoryUi
import com.wanbaohe.passwordvault.model.PasswordVaultEditEvent
import com.wanbaohe.passwordvault.model.PasswordVaultEditState
import com.wanbaohe.passwordvault.model.SecretField
import com.wanbaohe.passwordvault.otp.Base32Codec
import com.wanbaohe.passwordvault.otp.OtpAlgorithm
import com.wanbaohe.passwordvault.otp.OtpGenerator
import com.wanbaohe.passwordvault.otp.OtpType
import com.wanbaohe.passwordvault.otp.VaultOtpConfig
import com.wanbaohe.passwordvault.util.PasswordGenerator
import com.wanbaohe.passwordvault.util.localizedCategoryName
import java.text.DateFormat
import java.util.Date

@Composable
fun PasswordVaultEditScreen(
    component: PasswordVaultEditComponent,
) {
    val uiState by component.uiState.collectAsState()
    val activity = LocalComponentActivity.current

    val barcodeScanner = rememberBarcodeScanner { qrType ->
        component.handleScannedOtpUri(qrType.raw)
    }
    val qrImagePicker = rememberImagePicker { uri: Uri ->
        component.decodeOtpQrFromGallery(uri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BaseScreen(
            title = stringResource(
                if (uiState.isNewEntry) R.string.password_vault_new_entry
                else R.string.password_vault_edit_entry
            ),
            onGoBack = component.onGoBack,
        ) {
            if (uiState.isAuthorized) {
                EditFormContent(
                    uiState = uiState,
                    onEvent = component::handleEvent,
                    onCategoryEvent = component::handleCategoryEvent,
                    onScanOtpQr = {
                        component.suppressNextAutoLockOnce()
                        barcodeScanner.scan(contextActivity = activity)
                    },
                    onPickOtpQrImage = {
                        component.suppressNextAutoLockOnce()
                        qrImagePicker.pickImage()
                    },
                )
            } else {
                LockedPlaceholder(
                    showBiometric = uiState.hasBiometricSlot && uiState.isBiometricSupported,
                    onUnlock = { component.handleEvent(PasswordVaultEditEvent.Unlock) },
                    onBiometricUnlock = { component.promptBiometricUnlock(activity) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(OneBoxDesignSystem.screenPadding),
                )
            }
        }

        if (uiState.showMasterPasswordUnlockDialog) {
            VaultMasterPasswordDialog(
                isRecoveryMode = uiState.unlockMismatchWithGlobalAuthCode,
                showBiometricButton = uiState.hasBiometricSlot && uiState.isBiometricSupported,
                onBiometricClick = { component.promptBiometricUnlock(activity) },
                onSubmit = component::unlockWithMasterPassword,
                onDismiss = { component.handleEvent(PasswordVaultEditEvent.DismissMasterPasswordDialog) },
            )
        }
    }
}

@Composable
private fun LockedPlaceholder(
    showBiometric: Boolean,
    onUnlock: () -> Unit,
    onBiometricUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = stringResource(R.string.password_vault_locked_notice),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.password_vault_locked_notice_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = OneBoxDesignSystem.blockSpacing),
            ) {
                EnhancedButton(
                    onClick = onUnlock,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(stringResource(R.string.password_vault_unlock_now))
                }
                if (showBiometric) {
                    GlassButton(
                        onClick = onBiometricUnlock,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineFingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.password_vault_biometric_unlock_short))
                    }
                }
            }
        }
    }
}

@Composable
private fun EditFormContent(
    uiState: PasswordVaultEditState,
    onEvent: (PasswordVaultEditEvent) -> Unit,
    onCategoryEvent: (PasswordVaultCategoryEvent) -> Unit,
    onScanOtpQr: () -> Unit,
    onPickOtpQrImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showGenerator by remember { mutableStateOf(false) }
    var showCategoryManager by remember { mutableStateOf(false) }
    val generator = remember { PasswordGenerator() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(OneBoxDesignSystem.screenPadding)
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
    ) {
        OneBoxOutlinedTextField(
            value = uiState.title,
            onValueChange = { onEvent(PasswordVaultEditEvent.TitleChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.password_vault_entry_title)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )

        CategoryPickerField(
            selectedCategoryId = uiState.categoryId,
            categories = uiState.availableCategories,
            onSelect = { id -> onEvent(PasswordVaultEditEvent.CategoryChanged(id)) },
            onManage = { showCategoryManager = true },
        )

        OneBoxOutlinedTextField(
            value = uiState.account,
            onValueChange = { onEvent(PasswordVaultEditEvent.AccountChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.password_vault_entry_account)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )

        Column(verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing)) {
            PasswordTextField(
                value = uiState.password,
                onValueChange = { onEvent(PasswordVaultEditEvent.PasswordChanged(it)) },
                label = stringResource(R.string.password_vault_entry_password),
                modifier = Modifier.fillMaxWidth(),
                isVisible = uiState.isPasswordVisible,
                onToggleVisibility = {
                    onEvent(PasswordVaultEditEvent.TogglePasswordVisibility(it))
                },
            )
            PasswordStrengthMeter(password = uiState.password)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                PasswordGeneratorButton(onClick = { showGenerator = true })
            }
        }

        // URL（完整 URL 加密存储，同时为后续系统自动填充预留域名索引）
        OneBoxOutlinedTextField(
            value = uiState.url,
            onValueChange = { onEvent(PasswordVaultEditEvent.UrlChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.password_vault_entry_url)) },
            placeholder = { Text(stringResource(R.string.password_vault_entry_url_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Next,
                keyboardType = KeyboardType.Uri,
            ),
        )

        // 2FA 两步验证绑定区块
        OtpBindingSection(
            otp = uiState.otp,
            defaultIssuer = uiState.title,
            defaultAccount = uiState.account,
            onScanQr = onScanOtpQr,
            onPickQrImage = onPickOtpQrImage,
            onUpdateOtp = { onEvent(PasswordVaultEditEvent.OtpChanged(it)) },
        )

        // 可选密码到期时间
        ExpiryDatePickerSection(
            expiresAt = uiState.expiresAt,
            onChange = { onEvent(PasswordVaultEditEvent.ExpiresAtChanged(it)) },
        )

        OneBoxOutlinedTextField(
            value = uiState.note,
            onValueChange = { onEvent(PasswordVaultEditEvent.NoteChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.password_vault_entry_note)) },
            maxLines = 4,
        )

        var showNewFieldForm by remember { mutableStateOf(false) }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = OneBoxDesignSystem.compactSpacing),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.password_vault_secret_fields),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            GlassIconButton(
                onClick = { showNewFieldForm = !showNewFieldForm },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = if (showNewFieldForm) {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineMinus
                    } else {
                        com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add
                    },
                    contentDescription = stringResource(R.string.password_vault_add_field),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        uiState.secretFields.forEach { field ->
            SecretFieldRow(
                field = field,
                onUpdate = { label, value ->
                    onEvent(PasswordVaultEditEvent.UpdateSecretField(field.id, label, value))
                },
                onCopy = {
                    onEvent(PasswordVaultEditEvent.CopySecretValue(field.value))
                },
                onRemove = {
                    onEvent(PasswordVaultEditEvent.RemoveSecretField(field.id))
                },
            )
        }

        var newFieldLabel by remember { mutableStateOf("") }
        var newFieldValue by remember { mutableStateOf("") }
        var newFieldVisible by remember { mutableStateOf(false) }

        AnimatedVisibility(visible = showNewFieldForm) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
            ) {
                OneBoxOutlinedTextField(
                    value = newFieldLabel,
                    onValueChange = { newFieldLabel = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.password_vault_new_field_label)) },
                    singleLine = true,
                )
                PasswordTextField(
                    value = newFieldValue,
                    onValueChange = { newFieldValue = it },
                    label = stringResource(R.string.password_vault_new_field_value),
                    modifier = Modifier.fillMaxWidth(),
                    isVisible = newFieldVisible,
                    onToggleVisibility = { newFieldVisible = it },
                )
                EnhancedButton(
                    onClick = {
                        if (newFieldLabel.isNotBlank()) {
                            onEvent(
                                PasswordVaultEditEvent.AddSecretField(
                                    label = newFieldLabel.trim(),
                                    value = newFieldValue,
                                )
                            )
                            newFieldLabel = ""
                            newFieldValue = ""
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add, contentDescription = null)
                    Text(stringResource(R.string.password_vault_add_field))
                }
            }
        }

        if (uiState.errorMessage != null) {
            Text(
                text = uiState.errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }

        ConfirmButton(
            text = stringResource(R.string.password_vault_save),
            onClick = { onEvent(PasswordVaultEditEvent.Save) },
            modifier = Modifier.fillMaxWidth(),
            enabled = uiState.isValid && !uiState.isLoading,
        )
    }

    if (showGenerator) {
        PasswordGeneratorDialog(
            generator = generator,
            onCopySensitive = { generated ->
                onEvent(PasswordVaultEditEvent.CopySecretValue(generated))
            },
            onDismiss = { showGenerator = false },
            onConfirm = { generated ->
                onEvent(PasswordVaultEditEvent.PasswordChanged(generated))
                showGenerator = false
            },
        )
    }

    if (showCategoryManager) {
        CategoryManagementDialog(
            items = uiState.availableCategories.map {
                it.toManageable(localizedCategoryName(it.id, it.name))
            },
            title = stringResource(R.string.password_vault_category_manage),
            onDismiss = { showCategoryManager = false },
            onAdd = { name -> onCategoryEvent(PasswordVaultCategoryEvent.Add(name)) },
            onDelete = { item -> onCategoryEvent(PasswordVaultCategoryEvent.Delete(item.categoryId)) },
            onRename = { item, newName ->
                onCategoryEvent(PasswordVaultCategoryEvent.Rename(item.categoryId, newName))
            },
            onReorder = { orderedItems ->
                onCategoryEvent(
                    PasswordVaultCategoryEvent.Reorder(orderedItems.map { it.categoryId })
                )
            },
        )
    }
}

@Composable
private fun OtpBindingSection(
    otp: VaultOtpConfig?,
    defaultIssuer: String,
    defaultAccount: String,
    onScanQr: () -> Unit,
    onPickQrImage: () -> Unit,
    onUpdateOtp: (VaultOtpConfig?) -> Unit,
) {
    var showManualEditor by remember { mutableStateOf(false) }
    var secretInput by remember(otp) { mutableStateOf(otp?.secretBase32.orEmpty()) }
    var issuerInput by remember(otp) { mutableStateOf(otp?.issuer.orEmpty()) }
    var otpType by remember(otp) { mutableStateOf(otp?.type ?: OtpType.TOTP) }
    var algorithm by remember(otp) { mutableStateOf(otp?.algorithm ?: OtpAlgorithm.SHA1) }
    var digits by remember(otp) { mutableIntStateOf(otp?.digits ?: 6) }
    var periodSeconds by remember(otp) { mutableIntStateOf(otp?.periodSeconds ?: 30) }
    var counter by remember(otp) { mutableLongStateOf(otp?.counter ?: 0L) }

    val livePreview = remember(otp) {
        otp?.let { OtpGenerator.generateSnapshot(it) }
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(OneBoxDesignSystem.screenPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShieldKey,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.password_vault_2fa_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (otp != null) {
                    TextButton(
                        onClick = {
                            onUpdateOtp(null)
                            showManualEditor = false
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.password_vault_2fa_remove),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            if (otp != null && livePreview != null && !showManualEditor) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = livePreview.formattedCode,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${otp.type.name} · ${otp.algorithm.uriValue} · ${otp.digits}d",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { showManualEditor = true }) {
                        Text(stringResource(R.string.password_vault_2fa_edit))
                    }
                }
            } else {
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        columnGap(8.dp)
                        rowGap(8.dp)
                    },
                ) {
                    GlassButton(
                        onClick = onScanQr,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQrScanner,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.password_vault_2fa_scan_qr), style = MaterialTheme.typography.labelMedium)
                    }
                    GlassButton(
                        onClick = onPickQrImage,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.password_vault_2fa_pick_qr_image), style = MaterialTheme.typography.labelMedium)
                    }
                    GlassButton(
                        onClick = { showManualEditor = !showManualEditor },
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineKey,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.password_vault_2fa_manual_input), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            AnimatedVisibility(visible = showManualEditor) {
                val validSecret = Base32Codec.isValid(secretInput)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OneBoxOutlinedTextField(
                        value = secretInput,
                        onValueChange = { secretInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.password_vault_2fa_secret_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    )
                    OneBoxOutlinedTextField(
                        value = issuerInput,
                        onValueChange = { issuerInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.password_vault_2fa_issuer_label)) },
                        singleLine = true,
                    )
                    OtpAdvancedParamsFields(
                        otpType = otpType,
                        onOtpTypeChange = { otpType = it },
                        algorithm = algorithm,
                        onAlgorithmChange = { algorithm = it },
                        digits = digits,
                        onDigitsChange = { digits = it },
                        periodSeconds = periodSeconds,
                        onPeriodChange = { periodSeconds = it },
                        counter = counter,
                        onCounterChange = { counter = it },
                    )
                    if (secretInput.isNotBlank() && !validSecret) {
                        Text(
                            text = stringResource(R.string.password_vault_2fa_invalid_secret),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                    EnhancedButton(
                        enabled = validSecret,
                        onClick = {
                            onUpdateOtp(
                                VaultOtpConfig(
                                    type = otpType,
                                    secretBase32 = Base32Codec.normalize(secretInput),
                                    issuer = issuerInput.trim().ifBlank { defaultIssuer.trim() },
                                    label = defaultAccount.trim(),
                                    algorithm = algorithm,
                                    digits = digits,
                                    periodSeconds = periodSeconds,
                                    counter = counter,
                                )
                            )
                            showManualEditor = false
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.password_vault_2fa_apply))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpiryDatePickerSection(
    expiresAt: Long?,
    onChange: (Long?) -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val formatted = remember(expiresAt) {
        expiresAt?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)) }
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(OneBoxDesignSystem.screenPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAccessTime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.password_vault_expiry_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = formatted ?: stringResource(R.string.password_vault_expiry_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(6.dp)
                    rowGap(6.dp)
                },
            ) {
                GlassFilterChip(
                    selected = expiresAt == null,
                    onClick = { onChange(null) },
                    label = { Text(stringResource(R.string.password_vault_expiry_none)) },
                )
                GlassFilterChip(
                    selected = false,
                    onClick = { onChange(System.currentTimeMillis() + 30L * DAY_MS) },
                    label = { Text(stringResource(R.string.password_vault_expiry_30d)) },
                )
                GlassFilterChip(
                    selected = false,
                    onClick = { onChange(System.currentTimeMillis() + 90L * DAY_MS) },
                    label = { Text(stringResource(R.string.password_vault_expiry_90d)) },
                )
                GlassFilterChip(
                    selected = false,
                    onClick = { onChange(System.currentTimeMillis() + 365L * DAY_MS) },
                    label = { Text(stringResource(R.string.password_vault_expiry_1y)) },
                )
                GlassFilterChip(
                    selected = false,
                    onClick = { showDatePicker = true },
                    label = { Text(stringResource(R.string.password_vault_expiry_custom)) },
                )
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = expiresAt ?: (System.currentTimeMillis() + 90L * DAY_MS)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let(onChange)
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.password_vault_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.password_vault_cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun PasswordVaultCategoryUi.toManageable(displayName: String): VaultCategoryManageableItem =
    VaultCategoryManageableItem(this, displayName, if (isDefault) Source.SYSTEM else Source.LOCAL)

@Composable
private fun PasswordGeneratorButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCasino,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = stringResource(R.string.password_vault_generate_password),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

private data class VaultCategoryManageableItem(
    private val categoryUi: PasswordVaultCategoryUi,
    override val name: String,
    override val source: Source,
) : com.shifenmiao.common.components.category.ManageableItem {
    val categoryId: String get() = categoryUi.id
    override val id: Int get() = categoryUi.id.hashCode()
    override val order: Int get() = categoryUi.sortOrder
    override val canEdit: Boolean? get() = !categoryUi.isDefault
}

@Composable
private fun SecretFieldRow(
    field: SecretField,
    onUpdate: (String, String) -> Unit,
    onCopy: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isVisible by remember(field.id) { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
    ) {
        OneBoxOutlinedTextField(
            value = field.label,
            onValueChange = { newLabel -> onUpdate(newLabel, field.value) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.password_vault_field_label)) },
            singleLine = true,
        )
        PasswordTextField(
            value = field.value,
            onValueChange = { newValue -> onUpdate(field.label, newValue) },
            label = stringResource(R.string.password_vault_field_value),
            modifier = Modifier.fillMaxWidth(),
            isVisible = isVisible,
            onToggleVisibility = { isVisible = it },
            trailingIcon = {
                Row {
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCopy,
                            contentDescription = stringResource(R.string.password_vault_copy_password),
                        )
                    }
                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.password_vault_remove_field),
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun PasswordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isVisible: Boolean,
    onToggleVisibility: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    OneBoxOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Next,
            keyboardType = KeyboardType.Password,
        ),
        trailingIcon = {
            Row {
                IconButton(onClick = { onToggleVisibility(!isVisible) }) {
                    Icon(
                        imageVector = if (isVisible) {
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibilityOff
                        } else {
                            com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibility
                        },
                        contentDescription = null,
                    )
                }
                trailingIcon?.invoke()
            }
        },
    )
}

private const val DAY_MS = 24L * 60 * 60 * 1000
