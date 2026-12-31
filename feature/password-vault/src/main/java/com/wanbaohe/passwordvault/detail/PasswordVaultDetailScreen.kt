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

package com.wanbaohe.passwordvault.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFingerprint
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOpenInBrowser
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibility
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVisibilityOff
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.system.OneBoxDangerButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxOutlinedTextField
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.passwordvault.R
import com.wanbaohe.passwordvault.components.OtpDetailCard
import com.wanbaohe.passwordvault.components.OtpQrExportDialog
import com.wanbaohe.passwordvault.components.VaultMasterPasswordDialog
import com.wanbaohe.passwordvault.detail.screenLogic.PasswordVaultDetailComponent
import com.wanbaohe.passwordvault.model.PasswordVaultDetailEvent
import com.wanbaohe.passwordvault.model.SecretField
import com.wanbaohe.passwordvault.model.VaultEntry
import com.wanbaohe.passwordvault.util.localizedCategoryName
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

/** 掩码固定长度，不泄露真实密码长度 */
private const val PASSWORD_MASK = "••••••••"
private const val EXPIRY_SOON_WINDOW_MS = 7L * 24 * 60 * 60 * 1000

@Composable
fun PasswordVaultDetailScreen(
    component: PasswordVaultDetailComponent,
) {
    val uiState by component.uiState.collectAsState()
    val activity = LocalComponentActivity.current

    var nowEpochMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val hasActiveOtp = uiState.isAuthorized && uiState.entry?.otp != null
    LaunchedEffect(hasActiveOtp) {
        if (hasActiveOtp) {
            while (true) {
                nowEpochMillis = System.currentTimeMillis()
                delay(250L)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BaseScreen(
            title = uiState.entry?.title ?: stringResource(R.string.password_vault_title),
            onGoBack = component.onGoBack,
            actions = {
                if (uiState.isAuthorized) {
                    GlassIconButton(
                        onClick = { component.handleEvent(PasswordVaultDetailEvent.LockVault) }
                    ) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock,
                            contentDescription = stringResource(R.string.password_vault_lock),
                        )
                    }
                }
                uiState.entry?.let {
                    GlassIconButton(onClick = { component.handleEvent(PasswordVaultDetailEvent.Edit) }) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.password_vault_edit_entry),
                        )
                    }
                    GlassIconButton(onClick = { component.handleEvent(PasswordVaultDetailEvent.Delete) }) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.password_vault_delete_entry),
                        )
                    }
                }
            },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    uiState.isLoading -> CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )

                    uiState.errorMessage != null -> ErrorPlaceholder(
                        message = uiState.errorMessage.orEmpty(),
                        modifier = Modifier.align(Alignment.Center),
                    )

                    uiState.entry != null -> EntryDetailContent(
                        entry = uiState.entry!!,
                        nowEpochMillis = nowEpochMillis,
                        isPasswordRevealed = uiState.isPasswordRevealed,
                        revealedSecretFieldIds = uiState.revealedSecretFieldIds,
                        isAuthorized = uiState.isAuthorized,
                        showBiometric = uiState.hasBiometricSlot && uiState.isBiometricSupported,
                        onTogglePasswordReveal = {
                            component.handleEvent(PasswordVaultDetailEvent.RequestPasswordReveal)
                        },
                        onCopyPassword = {
                            component.handleEvent(PasswordVaultDetailEvent.RequestPasswordCopy)
                        },
                        onCopyAccount = {
                            component.handleEvent(PasswordVaultDetailEvent.RequestAccountCopy)
                        },
                        onCopyUrl = {
                            component.handleEvent(PasswordVaultDetailEvent.RequestUrlCopy)
                        },
                        onOpenUrl = {
                            component.handleEvent(PasswordVaultDetailEvent.OpenUrl)
                        },
                        onCopyOtp = { code ->
                            component.handleEvent(PasswordVaultDetailEvent.RequestOtpCopy(code))
                        },
                        onIncrementHotp = {
                            component.handleEvent(PasswordVaultDetailEvent.IncrementHotp)
                        },
                        onShowOtpQr = {
                            component.handleEvent(PasswordVaultDetailEvent.ShowOtpQr)
                        },
                        onToggleSecretFieldReveal = { fieldId ->
                            component.handleEvent(
                                PasswordVaultDetailEvent.RequestSecretFieldReveal(fieldId)
                            )
                        },
                        onCopySecretField = { fieldId ->
                            component.handleEvent(
                                PasswordVaultDetailEvent.RequestSecretFieldCopy(fieldId)
                            )
                        },
                        onUnlock = {
                            component.handleEvent(PasswordVaultDetailEvent.Unlock)
                        },
                        onBiometricUnlock = {
                            component.promptBiometricUnlock(activity)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        if (uiState.showDeleteConfirm) {
            DeleteConfirmDialog(
                entryTitle = uiState.entry?.title.orEmpty(),
                onConfirm = { component.handleEvent(PasswordVaultDetailEvent.ConfirmDelete) },
                onDismiss = { component.handleEvent(PasswordVaultDetailEvent.DismissDelete) },
            )
        }

        if (uiState.showOtpQrDialog) {
            uiState.entry?.let { entry ->
                OtpQrExportDialog(
                    entry = entry,
                    onDismiss = { component.handleEvent(PasswordVaultDetailEvent.DismissOtpQr) },
                )
            }
        }

        if (uiState.showMasterPasswordUnlockDialog) {
            VaultMasterPasswordDialog(
                isRecoveryMode = uiState.unlockMismatchWithGlobalAuthCode,
                showBiometricButton = uiState.hasBiometricSlot && uiState.isBiometricSupported,
                onBiometricClick = { component.promptBiometricUnlock(activity) },
                onSubmit = component::unlockWithMasterPassword,
                onDismiss = { component.handleEvent(PasswordVaultDetailEvent.DismissMasterPasswordDialog) },
            )
        }
    }
}

@Composable
private fun EntryDetailContent(
    entry: VaultEntry,
    nowEpochMillis: Long,
    isPasswordRevealed: Boolean,
    revealedSecretFieldIds: Set<String>,
    isAuthorized: Boolean,
    showBiometric: Boolean,
    onTogglePasswordReveal: () -> Unit,
    onCopyPassword: () -> Unit,
    onCopyAccount: () -> Unit,
    onCopyUrl: () -> Unit,
    onOpenUrl: () -> Unit,
    onCopyOtp: (String) -> Unit,
    onIncrementHotp: () -> Unit,
    onShowOtpQr: () -> Unit,
    onToggleSecretFieldReveal: (String) -> Unit,
    onCopySecretField: (String) -> Unit,
    onUnlock: () -> Unit,
    onBiometricUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayUrl = entry.url.ifBlank { entry.urlHost.orEmpty() }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(OneBoxDesignSystem.screenPadding),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
    ) {
        if (!isAuthorized) {
            LockedNoticeCard(
                showBiometric = showBiometric,
                onUnlock = onUnlock,
                onBiometricUnlock = onBiometricUnlock,
            )
        }

        entry.expiresAt?.let { expiresAt ->
            ExpiryNoticeCard(expiresAt = expiresAt)
        }

        ReadOnlyField(
            label = stringResource(R.string.password_vault_entry_title),
            value = entry.title,
        )

        ReadOnlyField(
            label = stringResource(R.string.password_vault_entry_category),
            value = localizedCategoryName(entry.categoryId, entry.categoryName)
                .ifBlank { stringResource(R.string.password_vault_default_category) },
        )

        entry.account?.takeIf { it.isNotBlank() }?.let { account ->
            ReadOnlyField(
                label = stringResource(R.string.password_vault_entry_account),
                value = account,
                copyContentDescription = stringResource(R.string.password_vault_copy_account),
                onCopy = onCopyAccount,
            )
        }

        if (!isAuthorized || entry.password.isNotBlank() || !entry.hasTotp) {
            PasswordField(
                label = stringResource(R.string.password_vault_entry_password),
                password = entry.password,
                isRevealed = isPasswordRevealed,
                isAuthorized = isAuthorized,
                onToggleReveal = onTogglePasswordReveal,
                onCopy = onCopyPassword,
            )
        }

        if (isAuthorized && entry.otp != null) {
            OtpDetailCard(
                otp = entry.otp,
                nowEpochMillis = nowEpochMillis,
                onCopyCode = onCopyOtp,
                onIncrementHotp = onIncrementHotp,
                onShowQr = onShowOtpQr,
            )
        }

        if (displayUrl.isNotBlank()) {
            UrlDetailCard(
                url = displayUrl,
                onCopy = onCopyUrl,
                onOpen = onOpenUrl,
            )
        }

        if (entry.note.isNotBlank()) {
            ReadOnlyField(
                label = stringResource(R.string.password_vault_entry_note),
                value = entry.note,
            )
        }

        if (entry.secretFields.isNotEmpty()) {
            Text(
                text = stringResource(R.string.password_vault_secret_fields),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = OneBoxDesignSystem.compactSpacing),
            )
            entry.secretFields.forEach { field ->
                SecretFieldCard(
                    field = field,
                    isRevealed = field.id in revealedSecretFieldIds,
                    isAuthorized = isAuthorized,
                    onToggleReveal = { onToggleSecretFieldReveal(field.id) },
                    onCopy = { onCopySecretField(field.id) },
                )
            }
        }
    }
}

@Composable
private fun ExpiryNoticeCard(
    expiresAt: Long,
    modifier: Modifier = Modifier,
) {
    val now = remember { System.currentTimeMillis() }
    val isExpired = expiresAt < now
    val isSoon = !isExpired && (expiresAt - now) <= EXPIRY_SOON_WINDOW_MS
    val formattedDate = remember(expiresAt) {
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(expiresAt))
    }

    val containerColor = when {
        isExpired -> MaterialTheme.colorScheme.errorContainer
        isSoon -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = when {
        isExpired -> MaterialTheme.colorScheme.onErrorContainer
        isSoon -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAccessTime,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = when {
                    isExpired -> stringResource(R.string.password_vault_expired_on, formattedDate)
                    isSoon -> stringResource(R.string.password_vault_expiring_on, formattedDate)
                    else -> stringResource(R.string.password_vault_expires_on, formattedDate)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun UrlDetailCard(
    url: String,
    onCopy: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onOpen,
    ) {
        Column(modifier = Modifier.padding(OneBoxDesignSystem.screenPadding)) {
            Text(
                text = stringResource(R.string.password_vault_entry_url),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row {
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCopy,
                            contentDescription = stringResource(R.string.password_vault_copy_url),
                        )
                    }
                    IconButton(onClick = onOpen) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineOpenInBrowser,
                            contentDescription = stringResource(R.string.password_vault_open_url),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedNoticeCard(
    showBiometric: Boolean,
    onUnlock: () -> Unit,
    onBiometricUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(OneBoxDesignSystem.screenPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.compactSpacing),
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = stringResource(R.string.password_vault_locked_notice),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.password_vault_locked_notice_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = OneBoxDesignSystem.compactSpacing),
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
private fun ReadOnlyField(
    label: String,
    value: String,
    onCopy: (() -> Unit)? = null,
    copyContentDescription: String = stringResource(R.string.password_vault_copy_password),
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(OneBoxDesignSystem.screenPadding)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (onCopy != null) {
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCopy,
                            contentDescription = copyContentDescription,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordField(
    label: String,
    password: String,
    isRevealed: Boolean,
    isAuthorized: Boolean,
    onToggleReveal: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayValue = if (isAuthorized && isRevealed) password else PASSWORD_MASK

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(OneBoxDesignSystem.screenPadding)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OneBoxOutlinedTextField(
                value = displayValue,
                onValueChange = {},
                modifier = Modifier.fillMaxWidth(),
                readOnly = true,
                trailingIcon = {
                    Row {
                        IconButton(onClick = onToggleReveal) {
                            Icon(
                                imageVector = if (isRevealed) {
                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibilityOff
                                } else {
                                    com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibility
                                },
                                contentDescription = stringResource(
                                    if (isRevealed) R.string.password_vault_hide_password
                                    else R.string.password_vault_show_password
                                ),
                            )
                        }
                        IconButton(onClick = onCopy) {
                            Icon(
                                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCopy,
                                contentDescription = stringResource(R.string.password_vault_copy_password),
                            )
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun SecretFieldCard(
    field: SecretField,
    isRevealed: Boolean,
    isAuthorized: Boolean,
    onToggleReveal: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayValue = if (isAuthorized && isRevealed) field.value else PASSWORD_MASK

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(OneBoxDesignSystem.screenPadding)) {
            Text(
                text = field.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Row {
                    IconButton(onClick = onToggleReveal) {
                        Icon(
                            imageVector = if (isRevealed) {
                                com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibilityOff
                            } else {
                                com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineVisibility
                            },
                            contentDescription = stringResource(
                                if (isRevealed) R.string.password_vault_hide_password
                                else R.string.password_vault_show_password
                            ),
                        )
                    }
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineCopy,
                            contentDescription = stringResource(R.string.password_vault_copy_password),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorPlaceholder(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(OneBoxDesignSystem.screenPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

@Composable
private fun DeleteConfirmDialog(
    entryTitle: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    EnhancedAlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Delete,
                contentDescription = null,
            )
        },
        title = { Text(stringResource(R.string.password_vault_delete_title)) },
        text = {
            Text(
                text = stringResource(R.string.password_vault_delete_message, entryTitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            OneBoxDangerButton(
                text = stringResource(R.string.password_vault_delete),
                onClick = onConfirm,
            )
        },
        dismissButton = {
            OneSecondaryButton(
                text = stringResource(R.string.password_vault_cancel),
                onClick = onDismiss,
            )
        },
    )
}
