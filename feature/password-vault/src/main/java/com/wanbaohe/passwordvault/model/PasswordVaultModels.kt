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

package com.wanbaohe.passwordvault.model

import androidx.compose.runtime.Immutable
import com.wanbaohe.passwordvault.importexport.PasswordImportCandidate
import com.wanbaohe.passwordvault.otp.OtpImportCandidate
import com.wanbaohe.passwordvault.otp.VaultOtpConfig
import kotlinx.serialization.Serializable

enum class VaultListTab {
    ALL,
    TOTP,
    SETTINGS,
}

@Immutable
data class VaultEntry(
    val id: String,
    val title: String,
    val categoryId: String,
    val categoryName: String,
    val account: String? = null,
    val password: String = "",
    val url: String = "",
    val urlHost: String? = null,
    val iconKey: String? = null,
    val expiresAt: Long? = null,
    val hasTotp: Boolean = false,
    val totpIssuer: String? = null,
    val otp: VaultOtpConfig? = null,
    val secretFields: List<SecretField> = emptyList(),
    val note: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
@Immutable
data class SecretField(
    val id: String,
    val label: String,
    val value: String,
)

@Immutable
data class PasswordVaultCategoryUi(
    val id: String,
    val name: String,
    val sortOrder: Int = 0,
    val isDefault: Boolean = false,
)

@Immutable
data class PasswordVaultListUiState(
    val isLoading: Boolean = false,
    val activeTab: VaultListTab = VaultListTab.ALL,
    val entries: List<VaultEntry> = emptyList(),
    val totpEntries: List<VaultEntry> = emptyList(),
    val categories: List<PasswordVaultCategoryUi> = emptyList(),
    val selectedCategoryId: String? = null,
    val query: String = "",
    val isUnlocked: Boolean = false,
    val isUnlocking: Boolean = false,
    val requireUnlockOnEnter: Boolean = false,
    val autoLockTimeoutSeconds: Int = 60,
    val usesIndependentMasterPassword: Boolean = false,
    val hasBiometricSlot: Boolean = false,
    val isBiometricSupported: Boolean = false,
    val unlockMismatchWithGlobalAuthCode: Boolean = false,
    val showMasterPasswordUnlockDialog: Boolean = false,
    val showAddOtpSheet: Boolean = false,
    val migrationCandidates: List<OtpImportCandidate> = emptyList(),
    val passwordImportCandidates: List<PasswordImportCandidate> = emptyList(),
    val selectedPasswordImportIndices: Set<Int> = emptySet(),
    val passwordImportParseSkippedCount: Int = 0,
    val errorMessage: String? = null,
)

sealed interface PasswordVaultListEvent {
    data class SwitchTab(val tab: VaultListTab) : PasswordVaultListEvent
    data class OpenEntry(val entryId: String) : PasswordVaultListEvent
    data object CreateEntry : PasswordVaultListEvent
    data class SelectCategory(val categoryId: String?) : PasswordVaultListEvent
    data class QueryChanged(val query: String) : PasswordVaultListEvent
    data object ClearFilters : PasswordVaultListEvent
    data object RequestUnlock : PasswordVaultListEvent
    data object LockVault : PasswordVaultListEvent
    data class CopyOtpCode(val code: String) : PasswordVaultListEvent
    data class IncrementHotp(val entryId: String) : PasswordVaultListEvent
    data object OpenAddOtpSheet : PasswordVaultListEvent
    data object DismissAddOtpSheet : PasswordVaultListEvent
    data object DismissMasterPasswordDialog : PasswordVaultListEvent
    data class HandleScannedOtpPayload(val raw: String) : PasswordVaultListEvent
    data class SaveSingleOtp(
        val title: String,
        val account: String,
        val config: VaultOtpConfig,
    ) : PasswordVaultListEvent
    data class ToggleMigrationCandidate(val index: Int) : PasswordVaultListEvent
    data object ConfirmMigrationImport : PasswordVaultListEvent
    data object DismissMigrationImport : PasswordVaultListEvent
    data class TogglePasswordImportCandidate(val index: Int) : PasswordVaultListEvent
    data class SetAllPasswordImportCandidates(val selected: Boolean) : PasswordVaultListEvent
    data object ConfirmPasswordImport : PasswordVaultListEvent
    data object DismissPasswordImport : PasswordVaultListEvent
    data class SetRequireUnlockOnEnter(val enabled: Boolean) : PasswordVaultListEvent
    data class SetAutoLockTimeoutSeconds(val seconds: Int) : PasswordVaultListEvent
    data object DisableBiometric : PasswordVaultListEvent
}

@Immutable
data class PasswordVaultDetailUiState(
    val entry: VaultEntry? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val showDeleteConfirm: Boolean = false,
    val showOtpQrDialog: Boolean = false,
    val showMasterPasswordUnlockDialog: Boolean = false,
    val isAuthorized: Boolean = false,
    val usesIndependentMasterPassword: Boolean = false,
    val hasBiometricSlot: Boolean = false,
    val isBiometricSupported: Boolean = false,
    val unlockMismatchWithGlobalAuthCode: Boolean = false,
    val isPasswordRevealed: Boolean = false,
    val revealedSecretFieldIds: Set<String> = emptySet(),
    val pendingAction: PasswordVaultPendingAction? = null,
)

/**
 * 解锁成功后才允许继续执行的挂起动作。
 */
@Immutable
sealed interface PasswordVaultPendingAction {
    data object RevealPassword : PasswordVaultPendingAction
    data class RevealSecretField(val fieldId: String) : PasswordVaultPendingAction
    data object CopyPassword : PasswordVaultPendingAction
    data object CopyAccount : PasswordVaultPendingAction
    data object CopyUrl : PasswordVaultPendingAction
    data class CopyOtp(val code: String) : PasswordVaultPendingAction
    data class CopySecretField(val fieldId: String) : PasswordVaultPendingAction
    data object Delete : PasswordVaultPendingAction
    data object ShowOtpQr : PasswordVaultPendingAction
}

sealed interface PasswordVaultDetailEvent {
    data object Edit : PasswordVaultDetailEvent
    data object Delete : PasswordVaultDetailEvent
    data object ConfirmDelete : PasswordVaultDetailEvent
    data object DismissDelete : PasswordVaultDetailEvent
    data object RequestPasswordReveal : PasswordVaultDetailEvent
    data object RequestPasswordCopy : PasswordVaultDetailEvent
    data object RequestAccountCopy : PasswordVaultDetailEvent
    data object RequestUrlCopy : PasswordVaultDetailEvent
    data object OpenUrl : PasswordVaultDetailEvent
    data class RequestOtpCopy(val code: String) : PasswordVaultDetailEvent
    data object IncrementHotp : PasswordVaultDetailEvent
    data object ShowOtpQr : PasswordVaultDetailEvent
    data object DismissOtpQr : PasswordVaultDetailEvent
    data class RequestSecretFieldReveal(val fieldId: String) : PasswordVaultDetailEvent
    data class RequestSecretFieldCopy(val fieldId: String) : PasswordVaultDetailEvent
    data object Unlock : PasswordVaultDetailEvent
    data object DismissMasterPasswordDialog : PasswordVaultDetailEvent
    data object LockVault : PasswordVaultDetailEvent
}

@Immutable
data class PasswordVaultEditState(
    val entryId: String? = null,
    val title: String = "",
    val categoryId: String? = null,
    val account: String = "",
    val password: String = "",
    val url: String = "",
    val expiresAt: Long? = null,
    val otp: VaultOtpConfig? = null,
    val secretFields: List<SecretField> = emptyList(),
    val note: String = "",
    val createdAt: Long = 0L,
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isAuthorized: Boolean = false,
    val usesIndependentMasterPassword: Boolean = false,
    val hasBiometricSlot: Boolean = false,
    val isBiometricSupported: Boolean = false,
    val unlockMismatchWithGlobalAuthCode: Boolean = false,
    val showMasterPasswordUnlockDialog: Boolean = false,
    val availableCategories: List<PasswordVaultCategoryUi> = emptyList(),
) {
    /**
     * 支持 3 种条目形态：纯密码、密码 + 2FA、纯 2FA。
     */
    val isValid: Boolean
        get() = title.isNotBlank() && categoryId != null && (password.isNotBlank() || otp != null)

    val isNewEntry: Boolean
        get() = entryId == null
}

sealed interface PasswordVaultEditEvent {
    data class TitleChanged(val value: String) : PasswordVaultEditEvent
    data class CategoryChanged(val categoryId: String) : PasswordVaultEditEvent
    data class AccountChanged(val value: String) : PasswordVaultEditEvent
    data class PasswordChanged(val value: String) : PasswordVaultEditEvent
    data class UrlChanged(val value: String) : PasswordVaultEditEvent
    data class ExpiresAtChanged(val expiresAt: Long?) : PasswordVaultEditEvent
    data class OtpChanged(val otp: VaultOtpConfig?) : PasswordVaultEditEvent
    data class NoteChanged(val value: String) : PasswordVaultEditEvent
    data class TogglePasswordVisibility(val visible: Boolean) : PasswordVaultEditEvent
    data class AddSecretField(val label: String, val value: String) : PasswordVaultEditEvent
    data class UpdateSecretField(
        val fieldId: String,
        val label: String,
        val value: String,
    ) : PasswordVaultEditEvent
    data class RemoveSecretField(val fieldId: String) : PasswordVaultEditEvent
    data class CopySecretValue(val value: String) : PasswordVaultEditEvent
    data object Save : PasswordVaultEditEvent
    data object Unlock : PasswordVaultEditEvent
    data object DismissMasterPasswordDialog : PasswordVaultEditEvent
}

sealed interface PasswordVaultCategoryEvent {
    data class Add(val name: String) : PasswordVaultCategoryEvent
    data class Rename(val categoryId: String, val newName: String) : PasswordVaultCategoryEvent
    data class Delete(val categoryId: String) : PasswordVaultCategoryEvent
    data class Reorder(val orderedIds: List<String>) : PasswordVaultCategoryEvent
}
