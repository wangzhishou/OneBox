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

package com.wanbaohe.passwordvault.detail.screenLogic

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.base.utils.ActionUtils
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.passwordvault.R
import com.wanbaohe.passwordvault.crypto.BiometricKeystoreManager
import com.wanbaohe.passwordvault.crypto.VaultSessionManager
import com.wanbaohe.passwordvault.model.PasswordVaultDetailEvent
import com.wanbaohe.passwordvault.model.PasswordVaultDetailUiState
import com.wanbaohe.passwordvault.model.PasswordVaultPendingAction
import com.wanbaohe.passwordvault.security.VaultClipboardHelper
import com.wanbaohe.passwordvault.service.PasswordVaultService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PasswordVaultDetailComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val entryId: String,
    @Assisted val onGoBack: () -> Unit,
    @Assisted val onNavigateToType: (Screen.PasswordVault.Type) -> Unit,
    @ApplicationContext private val context: Context,
    dispatchersHolder: DispatchersHolder,
    private val service: PasswordVaultService,
    private val sessionManager: VaultSessionManager,
    private val biometricKeystoreManager: BiometricKeystoreManager,
    private val clipboardHelper: VaultClipboardHelper,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _uiState = MutableStateFlow(
        PasswordVaultDetailUiState(
            isLoading = true,
            isBiometricSupported = biometricKeystoreManager.isSupported(context),
        )
    )
    val uiState: StateFlow<PasswordVaultDetailUiState> = _uiState.asStateFlow()

    init {
        componentScope.launch { sessionManager.ensureUnlockedIfGlobalAuthorized() }
        observeSession()
        observeEntryUpdates()
        loadEntry()
    }

    fun handleEvent(event: PasswordVaultDetailEvent) {
        when (event) {
            PasswordVaultDetailEvent.Edit -> onNavigateToType(
                Screen.PasswordVault.Type.Edit(entryId)
            )

            PasswordVaultDetailEvent.Delete -> onRequestDelete()

            PasswordVaultDetailEvent.ConfirmDelete -> deleteEntry()

            PasswordVaultDetailEvent.DismissDelete -> _uiState.update {
                it.copy(showDeleteConfirm = false)
            }

            PasswordVaultDetailEvent.RequestPasswordReveal -> onRequestPasswordReveal()

            PasswordVaultDetailEvent.RequestPasswordCopy -> onRequestAction(
                PasswordVaultPendingAction.CopyPassword
            )

            PasswordVaultDetailEvent.RequestAccountCopy -> onCopyAccount()

            PasswordVaultDetailEvent.RequestUrlCopy -> onRequestAction(
                PasswordVaultPendingAction.CopyUrl
            )

            PasswordVaultDetailEvent.OpenUrl -> onOpenUrl()

            is PasswordVaultDetailEvent.RequestOtpCopy -> {
                clipboardHelper.copySensitive(
                    value = event.code,
                    label = "onebox_2fa_code",
                    toastResId = R.string.password_vault_2fa_copied,
                )
            }

            PasswordVaultDetailEvent.IncrementHotp -> {
                componentScope.launch {
                    val updated = service.incrementHotpCounter(entryId)
                    if (updated != null) {
                        _uiState.update { it.copy(entry = updated) }
                    }
                }
            }

            PasswordVaultDetailEvent.ShowOtpQr -> onRequestAction(
                PasswordVaultPendingAction.ShowOtpQr
            )

            PasswordVaultDetailEvent.DismissOtpQr -> _uiState.update {
                it.copy(showOtpQrDialog = false)
            }

            is PasswordVaultDetailEvent.RequestSecretFieldReveal -> onRequestSecretFieldReveal(
                event.fieldId
            )

            is PasswordVaultDetailEvent.RequestSecretFieldCopy -> onRequestAction(
                PasswordVaultPendingAction.CopySecretField(event.fieldId)
            )

            PasswordVaultDetailEvent.Unlock -> requestAuth()

            PasswordVaultDetailEvent.DismissMasterPasswordDialog -> _uiState.update {
                it.copy(showMasterPasswordUnlockDialog = false, pendingAction = null)
            }

            PasswordVaultDetailEvent.LockVault -> {
                sessionManager.lock()
                _uiState.update {
                    it.copy(
                        isPasswordRevealed = false,
                        revealedSecretFieldIds = emptySet(),
                        showOtpQrDialog = false,
                        showDeleteConfirm = false,
                        pendingAction = null,
                    )
                }
                loadEntry()
                Toast.makeText(context, R.string.password_vault_locked_toast, Toast.LENGTH_SHORT).show()
            }
        }
    }

    suspend fun unlockWithMasterPassword(secret: String): Result<Unit> {
        val result = if (sessionManager.unlockMismatchWithGlobalAuthCode.value) {
            sessionManager.recoverAndRebindToGlobalAuthCode(secret)
        } else {
            sessionManager.unlockWithSecret(secret)
        }
        if (result.isSuccess) {
            _uiState.update { it.copy(showMasterPasswordUnlockDialog = false) }
        }
        return result
    }

    fun promptBiometricUnlock(activity: Activity) {
        val meta = sessionManager.meta.value ?: return
        val wrapped = meta.wrappedDekSlotBiometric ?: return
        val alias = meta.biometricKeyAlias ?: return
        biometricKeystoreManager.promptUnwrapDek(
            activity = activity,
            wrappedDek = wrapped,
            keyAlias = alias,
            title = context.getString(R.string.password_vault_biometric_prompt_title),
            subtitle = context.getString(R.string.password_vault_biometric_prompt_subtitle),
            negativeText = context.getString(R.string.password_vault_cancel),
        ) { result ->
            when (result) {
                is BiometricKeystoreManager.BiometricResult.Success -> {
                    sessionManager.unlockWithBiometricDek(result.data)
                    _uiState.update { it.copy(showMasterPasswordUnlockDialog = false) }
                }

                BiometricKeystoreManager.BiometricResult.KeyInvalidated -> {
                    componentScope.launch { sessionManager.clearBiometricSlot() }
                    Toast.makeText(
                        context,
                        R.string.password_vault_biometric_invalidated,
                        Toast.LENGTH_LONG,
                    ).show()
                    requestAuth()
                }

                BiometricKeystoreManager.BiometricResult.Cancelled -> Unit

                is BiometricKeystoreManager.BiometricResult.Error -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ── Private helpers ─────────────────────────────────

    private fun observeSession() {
        componentScope.launch {
            combine(
                sessionManager.isUnlocked,
                sessionManager.meta,
                sessionManager.unlockMismatchWithGlobalAuthCode,
            ) { unlocked, meta, mismatch ->
                Triple(unlocked, meta, mismatch)
            }.collect { (unlocked, meta, mismatch) ->
                val wasAuthorized = _uiState.value.isAuthorized
                _uiState.update { state ->
                    state.copy(
                        isAuthorized = unlocked,
                        usesIndependentMasterPassword = meta?.usesIndependentMasterPassword == true,
                        hasBiometricSlot = meta?.wrappedDekSlotBiometric != null &&
                            !meta.biometricKeyAlias.isNullOrBlank(),
                        unlockMismatchWithGlobalAuthCode = mismatch,
                        showMasterPasswordUnlockDialog = if (mismatch) true else state.showMasterPasswordUnlockDialog,
                        isPasswordRevealed = if (!unlocked) false else state.isPasswordRevealed,
                        revealedSecretFieldIds = if (!unlocked) emptySet() else state.revealedSecretFieldIds,
                        showOtpQrDialog = if (!unlocked) false else state.showOtpQrDialog,
                        showDeleteConfirm = if (!unlocked) false else state.showDeleteConfirm,
                        pendingAction = if (!unlocked && wasAuthorized) null else state.pendingAction,
                    )
                }
                if (unlocked && !wasAuthorized) {
                    loadEntry(onLoaded = ::executePendingAction)
                } else if (!unlocked && wasAuthorized) {
                    loadEntry()
                }
            }
        }
    }

    private fun observeEntryUpdates() {
        componentScope.launch {
            service.observeEntrySummaries()
                .map { summaries -> summaries.firstOrNull { it.id == entryId }?.updatedAt }
                .distinctUntilChanged()
                .drop(1)
                .collect { updatedAt ->
                    if (updatedAt != null) loadEntry()
                }
        }
    }

    private fun loadEntry(onLoaded: (() -> Unit)? = null) {
        componentScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = it.entry == null,
                    errorMessage = null,
                )
            }
            val summary = service.getEntrySummary(entryId)
            if (summary == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = context.getString(R.string.password_vault_error_entry_not_found),
                    )
                }
                return@launch
            }
            val fullEntry = if (sessionManager.isUnlocked.value) {
                service.getEntry(entryId)
            } else {
                null
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    entry = fullEntry ?: summary,
                    errorMessage = null,
                )
            }
            onLoaded?.invoke()
        }
    }

    private fun onRequestPasswordReveal() {
        if (_uiState.value.isAuthorized) {
            _uiState.update { it.copy(isPasswordRevealed = !it.isPasswordRevealed) }
        } else {
            _uiState.update { it.copy(pendingAction = PasswordVaultPendingAction.RevealPassword) }
            requestAuth()
        }
    }

    private fun onRequestSecretFieldReveal(fieldId: String) {
        if (_uiState.value.isAuthorized) {
            toggleSecretFieldReveal(fieldId)
        } else {
            _uiState.update {
                it.copy(pendingAction = PasswordVaultPendingAction.RevealSecretField(fieldId))
            }
            requestAuth()
        }
    }

    private fun toggleSecretFieldReveal(fieldId: String) {
        val current = _uiState.value.revealedSecretFieldIds
        _uiState.update {
            it.copy(
                revealedSecretFieldIds = if (fieldId in current) current - fieldId else current + fieldId
            )
        }
    }

    private fun onRequestAction(action: PasswordVaultPendingAction) {
        if (_uiState.value.isAuthorized) {
            executeAction(action)
        } else {
            _uiState.update { it.copy(pendingAction = action) }
            requestAuth()
        }
    }

    private fun onCopyAccount() {
        val account = _uiState.value.entry?.account
        if (!account.isNullOrBlank()) {
            clipboardHelper.copyPlain(account, label = "password_vault_account")
        }
    }

    private fun onOpenUrl() {
        val entry = _uiState.value.entry ?: return
        val rawUrl = entry.url.takeIf { it.isNotBlank() }
            ?: entry.urlHost?.takeIf { it.isNotBlank() }
            ?: return
        val target = if ("://" in rawUrl) rawUrl else "https://$rawUrl"
        sessionManager.suppressNextAutoLockOnce()
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, R.string.password_vault_url_open_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun onRequestDelete() {
        if (_uiState.value.isAuthorized) {
            _uiState.update { it.copy(showDeleteConfirm = true) }
        } else {
            _uiState.update { it.copy(pendingAction = PasswordVaultPendingAction.Delete) }
            requestAuth()
        }
    }

    private fun executePendingAction() {
        val action = _uiState.value.pendingAction ?: return
        _uiState.update { it.copy(pendingAction = null) }
        executeAction(action)
    }

    private fun executeAction(action: PasswordVaultPendingAction) {
        val entry = _uiState.value.entry ?: return
        when (action) {
            PasswordVaultPendingAction.RevealPassword -> {
                _uiState.update { it.copy(isPasswordRevealed = true) }
            }

            is PasswordVaultPendingAction.RevealSecretField -> {
                toggleSecretFieldReveal(action.fieldId)
            }

            PasswordVaultPendingAction.Delete -> {
                _uiState.update { it.copy(showDeleteConfirm = true) }
            }

            PasswordVaultPendingAction.ShowOtpQr -> {
                if (entry.otp != null) {
                    _uiState.update { it.copy(showOtpQrDialog = true) }
                }
            }

            PasswordVaultPendingAction.CopyPassword -> {
                if (entry.password.isNotEmpty()) {
                    clipboardHelper.copySensitive(entry.password, label = "password_vault_password")
                }
            }

            PasswordVaultPendingAction.CopyAccount -> {
                entry.account?.takeIf { it.isNotBlank() }?.let {
                    clipboardHelper.copyPlain(it, label = "password_vault_account")
                }
            }

            PasswordVaultPendingAction.CopyUrl -> {
                val url = entry.url.ifBlank { entry.urlHost.orEmpty() }
                if (url.isNotBlank()) {
                    clipboardHelper.copyPlain(url, label = "password_vault_url")
                }
            }

            is PasswordVaultPendingAction.CopyOtp -> {
                clipboardHelper.copySensitive(
                    value = action.code,
                    label = "onebox_2fa_code",
                    toastResId = R.string.password_vault_2fa_copied,
                )
            }

            is PasswordVaultPendingAction.CopySecretField -> {
                entry.secretFields.firstOrNull { it.id == action.fieldId }?.value
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { clipboardHelper.copySensitive(it, label = "password_vault_field") }
            }
        }
    }

    private fun requestAuth() {
        if (sessionManager.usesIndependentMasterPassword ||
            sessionManager.unlockMismatchWithGlobalAuthCode.value
        ) {
            _uiState.update { it.copy(showMasterPasswordUnlockDialog = true) }
            return
        }
        ActionUtils.showAuthCode(
            source = "vault_detail_reveal",
            onSuccess = {
                componentScope.launch {
                    sessionManager.ensureUnlockedIfGlobalAuthorized()
                }
            },
            onFailure = {
                _uiState.update { it.copy(pendingAction = null) }
            },
        )
    }

    private fun deleteEntry() {
        if (!sessionManager.isUnlocked.value) {
            _uiState.update {
                it.copy(
                    showDeleteConfirm = false,
                    pendingAction = PasswordVaultPendingAction.Delete,
                )
            }
            requestAuth()
            return
        }
        componentScope.launch {
            val deleted = service.deleteEntry(entryId)
            if (deleted) {
                onGoBack()
            } else {
                _uiState.update {
                    it.copy(
                        showDeleteConfirm = false,
                        pendingAction = PasswordVaultPendingAction.Delete,
                    )
                }
                requestAuth()
            }
        }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            entryId: String,
            onGoBack: () -> Unit,
            onNavigateToType: (Screen.PasswordVault.Type) -> Unit,
        ): PasswordVaultDetailComponent
    }
}
