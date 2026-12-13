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

package com.wanbaohe.passwordvault.edit.screenLogic

import android.app.Activity
import android.content.Context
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
import com.wanbaohe.passwordvault.model.PasswordVaultCategoryEvent
import com.wanbaohe.passwordvault.model.PasswordVaultCategoryUi
import com.wanbaohe.passwordvault.model.PasswordVaultEditEvent
import com.wanbaohe.passwordvault.model.PasswordVaultEditState
import com.wanbaohe.passwordvault.model.SecretField
import com.wanbaohe.passwordvault.model.VaultEntry
import com.wanbaohe.passwordvault.otp.GalleryQrDecoder
import com.wanbaohe.passwordvault.otp.GoogleAuthMigrationParser
import com.wanbaohe.passwordvault.otp.OtpAuthUriParser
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class PasswordVaultEditComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val entryId: String?,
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
        PasswordVaultEditState(
            isBiometricSupported = biometricKeystoreManager.isSupported(context),
        )
    )
    val uiState: StateFlow<PasswordVaultEditState> = _uiState.asStateFlow()

    init {
        componentScope.launch {
            service.ensureDefaultCategories()
            val unlocked = sessionManager.ensureUnlockedIfGlobalAuthorized()
            if (unlocked) {
                entryId?.let { loadEntry(it) }
            } else {
                requestInitialAuth()
            }
        }
        observeSession()
        observeCategories()
    }

    fun handleEvent(event: PasswordVaultEditEvent) {
        when (event) {
            is PasswordVaultEditEvent.TitleChanged -> _uiState.update { it.copy(title = event.value) }
            is PasswordVaultEditEvent.CategoryChanged -> _uiState.update { it.copy(categoryId = event.categoryId) }
            is PasswordVaultEditEvent.AccountChanged -> _uiState.update { it.copy(account = event.value) }
            is PasswordVaultEditEvent.PasswordChanged -> _uiState.update { it.copy(password = event.value) }
            is PasswordVaultEditEvent.UrlChanged -> _uiState.update { it.copy(url = event.value) }
            is PasswordVaultEditEvent.ExpiresAtChanged -> _uiState.update { it.copy(expiresAt = event.expiresAt) }
            is PasswordVaultEditEvent.OtpChanged -> _uiState.update { it.copy(otp = event.otp) }
            is PasswordVaultEditEvent.NoteChanged -> _uiState.update { it.copy(note = event.value) }
            is PasswordVaultEditEvent.TogglePasswordVisibility -> _uiState.update {
                it.copy(isPasswordVisible = event.visible)
            }
            is PasswordVaultEditEvent.AddSecretField -> addSecretField(event.label, event.value)
            is PasswordVaultEditEvent.UpdateSecretField -> updateSecretField(
                event.fieldId,
                event.label,
                event.value,
            )
            is PasswordVaultEditEvent.RemoveSecretField -> removeSecretField(event.fieldId)
            is PasswordVaultEditEvent.CopySecretValue -> {
                clipboardHelper.copySensitive(event.value, label = "password_vault_secret")
            }
            PasswordVaultEditEvent.Save -> save()
            PasswordVaultEditEvent.Unlock -> requestInitialAuth()
            PasswordVaultEditEvent.DismissMasterPasswordDialog -> _uiState.update {
                it.copy(showMasterPasswordUnlockDialog = false)
            }
        }
    }

    fun handleCategoryEvent(event: PasswordVaultCategoryEvent) {
        when (event) {
            is PasswordVaultCategoryEvent.Add -> componentScope.launch {
                service.addCategory(event.name)
            }
            is PasswordVaultCategoryEvent.Rename -> componentScope.launch {
                service.renameCategory(event.categoryId, event.newName)
            }
            is PasswordVaultCategoryEvent.Delete -> componentScope.launch {
                service.deleteCategory(event.categoryId)
                if (_uiState.value.categoryId == event.categoryId) {
                    _uiState.update { it.copy(categoryId = null) }
                }
            }
            is PasswordVaultCategoryEvent.Reorder -> componentScope.launch {
                service.reorderCategories(event.orderedIds)
            }
        }
    }

    fun suppressNextAutoLockOnce() {
        sessionManager.suppressNextAutoLockOnce()
    }

    fun handleScannedOtpUri(raw: String) {
        val trimmed = raw.trim()
        val parsed = when {
            OtpAuthUriParser.isOtpAuthUri(trimmed) -> OtpAuthUriParser.parse(trimmed).getOrNull()
            GoogleAuthMigrationParser.isMigrationUri(trimmed) -> {
                val list = GoogleAuthMigrationParser.parse(trimmed).getOrNull()
                if (list != null && list.size > 1) {
                    Toast.makeText(
                        context,
                        R.string.password_vault_2fa_migration_use_list_hint,
                        Toast.LENGTH_LONG,
                    ).show()
                }
                list?.firstOrNull()
            }
            else -> null
        }
        if (parsed == null) {
            Toast.makeText(context, R.string.password_vault_2fa_unsupported_qr, Toast.LENGTH_SHORT).show()
            return
        }
        _uiState.update { state ->
            state.copy(
                otp = parsed,
                title = state.title.ifBlank { parsed.issuer.ifBlank { parsed.label } },
                account = state.account.ifBlank { parsed.label },
            )
        }
        Toast.makeText(context, R.string.password_vault_2fa_bound_toast, Toast.LENGTH_SHORT).show()
    }

    fun decodeOtpQrFromGallery(uri: Uri) {
        componentScope.launch {
            GalleryQrDecoder.decodeFromUri(context, uri)
                .onSuccess(::handleScannedOtpUri)
                .onFailure {
                    Toast.makeText(context, R.string.password_vault_2fa_qr_not_found, Toast.LENGTH_SHORT).show()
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
                    requestInitialAuth()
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
                    )
                }
                if (unlocked && !wasAuthorized && entryId != null && _uiState.value.entryId == null) {
                    loadEntry(entryId)
                }
            }
        }
    }

    private fun observeCategories() {
        componentScope.launch {
            service.observeCategories().collect { categories: List<PasswordVaultCategoryUi> ->
                _uiState.update { current ->
                    val resolvedCategoryId = current.categoryId
                        ?: categories.firstOrNull { it.isDefault }?.id
                        ?: categories.firstOrNull()?.id
                    current.copy(
                        availableCategories = categories,
                        categoryId = resolvedCategoryId,
                    )
                }
            }
        }
    }

    private fun requestInitialAuth() {
        if (sessionManager.usesIndependentMasterPassword ||
            sessionManager.unlockMismatchWithGlobalAuthCode.value
        ) {
            _uiState.update { it.copy(showMasterPasswordUnlockDialog = true) }
            return
        }
        ActionUtils.showAuthCode(
            source = "vault_edit_initial",
            onSuccess = {
                componentScope.launch {
                    sessionManager.ensureUnlockedIfGlobalAuthorized()
                }
            },
        )
    }

    private fun loadEntry(entryId: String) {
        componentScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val entry = service.getEntry(entryId)
            if (entry != null) {
                _uiState.update {
                    it.copy(
                        entryId = entry.id,
                        title = entry.title,
                        categoryId = entry.categoryId,
                        account = entry.account ?: "",
                        password = entry.password,
                        url = entry.url,
                        expiresAt = entry.expiresAt,
                        otp = entry.otp,
                        secretFields = entry.secretFields,
                        note = entry.note,
                        createdAt = entry.createdAt,
                        isAuthorized = sessionManager.isUnlocked.value,
                        isLoading = false,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = context.getString(R.string.password_vault_error_entry_not_found),
                    )
                }
            }
        }
    }

    private fun addSecretField(label: String, value: String) {
        if (label.isBlank()) return
        val fields = _uiState.value.secretFields + SecretField(
            id = UUID.randomUUID().toString(),
            label = label.trim(),
            value = value,
        )
        _uiState.update { it.copy(secretFields = fields) }
    }

    private fun updateSecretField(fieldId: String, label: String, value: String) {
        val fields = _uiState.value.secretFields.map {
            if (it.id == fieldId) it.copy(label = label, value = value) else it
        }
        _uiState.update { it.copy(secretFields = fields) }
    }

    private fun removeSecretField(fieldId: String) {
        val fields = _uiState.value.secretFields.filter { it.id != fieldId }
        _uiState.update { it.copy(secretFields = fields) }
    }

    private fun save() {
        if (!sessionManager.isUnlocked.value) {
            _uiState.update {
                it.copy(errorMessage = context.getString(R.string.password_vault_error_not_unlocked))
            }
            requestInitialAuth()
            return
        }
        val state = _uiState.value
        if (!state.isValid || state.isLoading) return

        componentScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val now = System.currentTimeMillis()
            val newEntryId = state.entryId ?: UUID.randomUUID().toString()
            val createdAt = state.createdAt.takeIf { it > 0 } ?: now

            service.saveEntry(
                entry = VaultEntry(
                    id = newEntryId,
                    title = state.title.trim(),
                    categoryId = state.categoryId.orEmpty(),
                    categoryName = state.availableCategories
                        .firstOrNull { it.id == state.categoryId }
                        ?.name
                        .orEmpty(),
                    account = state.account.trim().takeIf { it.isNotBlank() },
                    password = state.password,
                    url = state.url.trim(),
                    expiresAt = state.expiresAt,
                    hasTotp = state.otp != null,
                    totpIssuer = state.otp?.issuer?.takeIf { it.isNotBlank() },
                    otp = state.otp,
                    secretFields = state.secretFields,
                    note = state.note.trim(),
                    createdAt = createdAt,
                    updatedAt = now,
                )
            )
            onNavigateToType(Screen.PasswordVault.Type.Detail(newEntryId))
        }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            entryId: String?,
            onGoBack: () -> Unit,
            onNavigateToType: (Screen.PasswordVault.Type) -> Unit,
        ): PasswordVaultEditComponent
    }
}
