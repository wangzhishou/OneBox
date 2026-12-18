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

package com.wanbaohe.passwordvault.list.screenLogic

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
import com.wanbaohe.passwordvault.crypto.VaultCrypto
import com.wanbaohe.passwordvault.crypto.VaultSessionManager
import com.wanbaohe.passwordvault.model.PasswordVaultCategoryUi
import com.wanbaohe.passwordvault.model.PasswordVaultListEvent
import com.wanbaohe.passwordvault.importexport.BrowserPasswordCsvParser
import com.wanbaohe.passwordvault.model.PasswordVaultListUiState
import com.wanbaohe.passwordvault.model.VaultEntry
import com.wanbaohe.passwordvault.model.VaultListTab
import com.wanbaohe.passwordvault.otp.GalleryQrDecoder
import com.wanbaohe.passwordvault.otp.GoogleAuthMigrationParser
import com.wanbaohe.passwordvault.otp.OtpAuthUriParser
import com.wanbaohe.passwordvault.otp.VaultOtpConfig
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PasswordVaultListComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted initialTab: VaultListTab,
    @Assisted private val pendingOtpUri: String?,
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
        PasswordVaultListUiState(
            activeTab = initialTab,
            isBiometricSupported = biometricKeystoreManager.isSupported(context),
        )
    )
    val uiState: StateFlow<PasswordVaultListUiState> = _uiState.asStateFlow()

    private val selectedCategoryId = MutableStateFlow<String?>(null)
    private val query = MutableStateFlow("")

    private var deferredActionAfterUnlock: (() -> Unit)? = null
    private var pendingIncomingOtpUri: String? = pendingOtpUri?.takeIf { it.isNotBlank() }
    private var isImportingPasswords: Boolean = false
    private var csvImportRequestId: Long = 0L
    private var otpImportRequestId: Long = 0L

    init {
        observeSession()
        observeData()
        componentScope.launch {
            service.ensureDefaultCategories()
            if (!sessionManager.requireUnlockOnEnter.value) {
                sessionManager.ensureUnlockedIfGlobalAuthorized()
            }
            handlePendingIncomingOtpIfAny()
        }
    }

    fun handleEvent(event: PasswordVaultListEvent) {
        when (event) {
            is PasswordVaultListEvent.SwitchTab -> {
                _uiState.update { it.copy(activeTab = event.tab) }
            }

            is PasswordVaultListEvent.OpenEntry -> {
                onNavigateToType(Screen.PasswordVault.Type.Detail(event.entryId))
            }

            PasswordVaultListEvent.CreateEntry -> {
                if (_uiState.value.activeTab == VaultListTab.TOTP) {
                    requireUnlockedThen { _uiState.update { it.copy(showAddOtpSheet = true) } }
                } else {
                    requireUnlockedThen { onNavigateToType(Screen.PasswordVault.Type.Add) }
                }
            }

            is PasswordVaultListEvent.SelectCategory -> {
                selectedCategoryId.value = event.categoryId
            }

            is PasswordVaultListEvent.QueryChanged -> {
                query.value = event.query
            }

            PasswordVaultListEvent.ClearFilters -> {
                query.value = ""
                selectedCategoryId.value = null
            }

            PasswordVaultListEvent.RequestUnlock -> requestUnlock()

            PasswordVaultListEvent.LockVault -> {
                sessionManager.lock()
                Toast.makeText(context, R.string.password_vault_locked_toast, Toast.LENGTH_SHORT).show()
            }

            is PasswordVaultListEvent.CopyOtpCode -> {
                clipboardHelper.copySensitive(
                    value = event.code,
                    label = "onebox_2fa_code",
                    toastResId = R.string.password_vault_2fa_copied,
                )
            }

            is PasswordVaultListEvent.IncrementHotp -> {
                componentScope.launch {
                    service.incrementHotpCounter(event.entryId)
                }
            }

            PasswordVaultListEvent.OpenAddOtpSheet -> {
                requireUnlockedThen { _uiState.update { it.copy(showAddOtpSheet = true) } }
            }

            PasswordVaultListEvent.DismissAddOtpSheet -> {
                _uiState.update { it.copy(showAddOtpSheet = false) }
            }

            PasswordVaultListEvent.DismissMasterPasswordDialog -> {
                deferredActionAfterUnlock = null
                _uiState.update { it.copy(showMasterPasswordUnlockDialog = false) }
            }

            is PasswordVaultListEvent.HandleScannedOtpPayload -> {
                requireUnlockedThen { processOtpPayload(event.raw) }
            }

            is PasswordVaultListEvent.SaveSingleOtp -> {
                requireUnlockedThen { saveSingleOtpEntry(event.title, event.account, event.config) }
            }

            is PasswordVaultListEvent.ToggleMigrationCandidate -> {
                _uiState.update { state ->
                    val updated = state.migrationCandidates.mapIndexed { idx, item ->
                        if (idx == event.index) item.copy(selected = !item.selected) else item
                    }
                    state.copy(migrationCandidates = updated)
                }
            }

            PasswordVaultListEvent.ConfirmMigrationImport -> confirmMigrationImport()

            PasswordVaultListEvent.DismissMigrationImport -> {
                otpImportRequestId++
                _uiState.update { it.copy(migrationCandidates = emptyList()) }
            }

            is PasswordVaultListEvent.TogglePasswordImportCandidate -> {
                _uiState.update { state ->
                    val candidate = state.passwordImportCandidates.getOrNull(event.index)
                        ?: return@update state
                    if (candidate.isDuplicate) return@update state
                    val next = if (event.index in state.selectedPasswordImportIndices) {
                        state.selectedPasswordImportIndices - event.index
                    } else {
                        state.selectedPasswordImportIndices + event.index
                    }
                    state.copy(selectedPasswordImportIndices = next)
                }
            }

            is PasswordVaultListEvent.SetAllPasswordImportCandidates -> {
                _uiState.update { state ->
                    val next = if (event.selected) {
                        state.passwordImportCandidates.indices
                            .filterTo(mutableSetOf()) { !state.passwordImportCandidates[it].isDuplicate }
                    } else {
                        emptySet()
                    }
                    state.copy(selectedPasswordImportIndices = next)
                }
            }

            PasswordVaultListEvent.ConfirmPasswordImport -> confirmPasswordImport()

            PasswordVaultListEvent.DismissPasswordImport -> {
                csvImportRequestId++
                _uiState.update {
                    it.copy(
                        passwordImportCandidates = emptyList(),
                        selectedPasswordImportIndices = emptySet(),
                        passwordImportParseSkippedCount = 0,
                    )
                }
            }

            is PasswordVaultListEvent.SetRequireUnlockOnEnter -> {
                sessionManager.setRequireUnlockOnEnter(event.enabled)
            }

            is PasswordVaultListEvent.SetAutoLockTimeoutSeconds -> {
                sessionManager.setAutoLockTimeoutSeconds(event.seconds)
            }

            PasswordVaultListEvent.DisableBiometric -> {
                componentScope.launch {
                    sessionManager.clearBiometricSlot()
                    Toast.makeText(
                        context,
                        R.string.password_vault_biometric_disabled,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    fun suppressNextAutoLockOnce() {
        sessionManager.suppressNextAutoLockOnce()
    }

    fun decodeQrFromGalleryUri(uri: Uri) {
        componentScope.launch {
            GalleryQrDecoder.decodeFromUri(context, uri)
                .onSuccess { raw ->
                    requireUnlockedThen { processOtpPayload(raw) }
                }
                .onFailure {
                    Toast.makeText(
                        context,
                        R.string.password_vault_2fa_qr_not_found,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
        }
    }

    fun importPasswordsFromCsvUri(uri: Uri) {
        val requestId = ++csvImportRequestId
        componentScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val out = ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var total = 0
                        val limit = MAX_CSV_IMPORT_BYTES + 1
                        while (total < limit) {
                            val read = input.read(buffer, 0, minOf(buffer.size, limit - total))
                            if (read <= 0) break
                            total += read
                            if (total > MAX_CSV_IMPORT_BYTES) {
                                return@use CsvReadResult.TooLarge
                            }
                            out.write(buffer, 0, read)
                        }
                        val text = out.toString(Charsets.UTF_8.name())
                        if (text.isBlank()) CsvReadResult.Failed else CsvReadResult.Success(text)
                    } ?: CsvReadResult.Failed
                }.getOrElse { CsvReadResult.Failed }
            }
            if (requestId != csvImportRequestId) return@launch
            val rawText = when (readResult) {
                CsvReadResult.TooLarge -> {
                    Toast.makeText(
                        context,
                        R.string.password_vault_csv_too_large,
                        Toast.LENGTH_LONG,
                    ).show()
                    return@launch
                }
                CsvReadResult.Failed -> {
                    Toast.makeText(
                        context,
                        R.string.password_vault_csv_read_failed,
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@launch
                }
                is CsvReadResult.Success -> readResult.text
            }
            val fallbackTitle = context.getString(R.string.password_vault_entry_password)
            val parseResult = withContext(Dispatchers.Default) {
                BrowserPasswordCsvParser.parse(rawText, fallbackTitle = fallbackTitle)
            }
            if (requestId != csvImportRequestId) return@launch
            parseResult.onFailure {
                Toast.makeText(
                    context,
                    R.string.password_vault_csv_parse_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }.onSuccess { parsed ->
                if (parsed.items.isEmpty()) {
                    Toast.makeText(
                        context,
                        R.string.password_vault_csv_empty,
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@onSuccess
                }
                requireUnlockedThen {
                    componentScope.launch {
                        if (requestId != csvImportRequestId || !sessionManager.isUnlocked.value) {
                            return@launch
                        }
                        val candidates = service.preparePasswordImportCandidates(parsed.items)
                        if (requestId != csvImportRequestId || !sessionManager.isUnlocked.value) {
                            return@launch
                        }
                        val initialSelected = candidates.indices
                            .filterTo(mutableSetOf()) {
                                !candidates[it].isDuplicate && candidates[it].selected
                            }
                        _uiState.update {
                            it.copy(
                                passwordImportCandidates = candidates,
                                selectedPasswordImportIndices = initialSelected,
                                passwordImportParseSkippedCount = parsed.skippedRowCount,
                            )
                        }
                    }
                }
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
            runDeferredActionIfAny()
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
                    runDeferredActionIfAny()
                }

                BiometricKeystoreManager.BiometricResult.KeyInvalidated -> {
                    componentScope.launch { sessionManager.clearBiometricSlot() }
                    Toast.makeText(
                        context,
                        R.string.password_vault_biometric_invalidated,
                        Toast.LENGTH_LONG,
                    ).show()
                    requestUnlock(preferMasterDialogOnly = false)
                }

                BiometricKeystoreManager.BiometricResult.Cancelled -> Unit

                is BiometricKeystoreManager.BiometricResult.Error -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun promptEnrollBiometric(activity: Activity) {
        val dekCopy = sessionManager.copyActiveDekOrNull()
        if (dekCopy == null) {
            requestUnlock()
            return
        }
        biometricKeystoreManager.promptEnrollAndWrapDek(
            activity = activity,
            dek = dekCopy,
            title = context.getString(R.string.password_vault_biometric_enroll_title),
            subtitle = context.getString(R.string.password_vault_biometric_enroll_subtitle),
            negativeText = context.getString(R.string.password_vault_cancel),
        ) { result ->
            VaultCrypto.wipe(dekCopy)
            when (result) {
                is BiometricKeystoreManager.BiometricResult.Success -> {
                    val (wrapped, alias) = result.data
                    componentScope.launch {
                        sessionManager.saveBiometricSlot(wrapped, alias)
                        Toast.makeText(
                            context,
                            R.string.password_vault_biometric_enabled,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }

                BiometricKeystoreManager.BiometricResult.Cancelled -> Unit

                BiometricKeystoreManager.BiometricResult.KeyInvalidated,
                is BiometricKeystoreManager.BiometricResult.Error -> {
                    Toast.makeText(
                        context,
                        R.string.password_vault_biometric_failed,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    suspend fun upgradeToIndependentPassword(newPassword: String): Result<Unit> =
        sessionManager.upgradeToIndependentMasterPassword(newPassword)

    suspend fun changeIndependentPassword(oldPassword: String, newPassword: String): Result<Unit> =
        sessionManager.changeIndependentMasterPassword(oldPassword, newPassword)

    suspend fun revertToGlobalAuthCode(globalAuthCode: String): Result<Unit> =
        sessionManager.revertToGlobalAuthCode(globalAuthCode)

    // ── Private helpers ─────────────────────────────────

    private fun observeSession() {
        var lastUnlocked = sessionManager.isUnlocked.value
        combine(
            sessionManager.isUnlocked,
            sessionManager.isUnlocking,
            sessionManager.requireUnlockOnEnter,
            sessionManager.autoLockTimeoutSeconds,
            sessionManager.meta,
        ) { unlocked, unlocking, requireEnter, timeoutSec, meta ->
            SessionSnapshot(
                isUnlocked = unlocked,
                isUnlocking = unlocking,
                requireUnlockOnEnter = requireEnter,
                autoLockTimeoutSeconds = timeoutSec,
                usesIndependent = meta?.usesIndependentMasterPassword == true,
                hasBiometricSlot = meta?.wrappedDekSlotBiometric != null &&
                    !meta.biometricKeyAlias.isNullOrBlank(),
            )
        }
            .onEach { snap ->
                if (!snap.isUnlocked && lastUnlocked) {
                    csvImportRequestId++
                    otpImportRequestId++
                }
                lastUnlocked = snap.isUnlocked
                _uiState.update { state ->
                    state.copy(
                        isUnlocked = snap.isUnlocked,
                        isUnlocking = snap.isUnlocking,
                        requireUnlockOnEnter = snap.requireUnlockOnEnter,
                        autoLockTimeoutSeconds = snap.autoLockTimeoutSeconds,
                        usesIndependentMasterPassword = snap.usesIndependent,
                        hasBiometricSlot = snap.hasBiometricSlot,
                        migrationCandidates = if (snap.isUnlocked) state.migrationCandidates else emptyList(),
                        passwordImportCandidates = if (snap.isUnlocked) state.passwordImportCandidates else emptyList(),
                        selectedPasswordImportIndices = if (snap.isUnlocked) state.selectedPasswordImportIndices else emptySet(),
                        passwordImportParseSkippedCount = if (snap.isUnlocked) state.passwordImportParseSkippedCount else 0,
                    )
                }
                if (snap.isUnlocked) {
                    runDeferredActionIfAny()
                }
            }
            .launchIn(componentScope)

        sessionManager.unlockMismatchWithGlobalAuthCode
            .onEach { mismatch ->
                _uiState.update { state ->
                    state.copy(
                        unlockMismatchWithGlobalAuthCode = mismatch,
                        showMasterPasswordUnlockDialog = if (mismatch) true else state.showMasterPasswordUnlockDialog,
                    )
                }
            }
            .launchIn(componentScope)
    }

    private fun observeData() {
        combine(
            service.observeEntrySummaries(),
            service.observeUnlockedTotpEntries(),
            service.observeCategories(),
            selectedCategoryId,
            query,
        ) { entries, totpEntries, categories, filter, search ->
            ListFilterResult(entries, totpEntries, categories, filter, search.trim())
        }
            .onEach { result ->
                val lower = result.search.lowercase()
                val filteredEntries = result.entries.asSequence()
                    .filter { entry -> result.filter == null || entry.categoryId == result.filter }
                    .filter { entry -> matchesQuery(entry, lower) }
                    .toList()
                val filteredTotp = result.totpEntries.asSequence()
                    .filter { entry -> matchesQuery(entry, lower) }
                    .toList()

                _uiState.update { state ->
                    state.copy(
                        entries = filteredEntries,
                        totpEntries = filteredTotp,
                        categories = result.categories,
                        selectedCategoryId = result.filter,
                        query = result.search,
                    )
                }
            }
            .launchIn(componentScope)
    }

    private fun matchesQuery(entry: VaultEntry, lowerQuery: String): Boolean {
        if (lowerQuery.isEmpty()) return true
        return entry.title.lowercase().contains(lowerQuery) ||
            entry.account?.lowercase()?.contains(lowerQuery) == true ||
            entry.urlHost?.lowercase()?.contains(lowerQuery) == true ||
            entry.totpIssuer?.lowercase()?.contains(lowerQuery) == true ||
            entry.otp?.label?.lowercase()?.contains(lowerQuery) == true
    }

    private fun handlePendingIncomingOtpIfAny() {
        val uri = pendingIncomingOtpUri ?: return
        pendingIncomingOtpUri = null
        _uiState.update { it.copy(activeTab = VaultListTab.TOTP) }
        requireUnlockedThen { processOtpPayload(uri) }
    }

    private fun requireUnlockedThen(action: () -> Unit) {
        if (sessionManager.isUnlocked.value) {
            action()
        } else {
            deferredActionAfterUnlock = action
            requestUnlock()
        }
    }

    private fun runDeferredActionIfAny() {
        val action = deferredActionAfterUnlock ?: return
        deferredActionAfterUnlock = null
        action()
    }

    private fun requestUnlock(preferMasterDialogOnly: Boolean = false) {
        if (sessionManager.usesIndependentMasterPassword ||
            sessionManager.unlockMismatchWithGlobalAuthCode.value ||
            preferMasterDialogOnly
        ) {
            _uiState.update { it.copy(showMasterPasswordUnlockDialog = true) }
            return
        }
        ActionUtils.showAuthCode(
            source = "vault_list_unlock",
            onSuccess = {
                componentScope.launch {
                    val ok = sessionManager.ensureUnlockedIfGlobalAuthorized()
                    if (ok) {
                        runDeferredActionIfAny()
                    }
                }
            },
            onFailure = {
                deferredActionAfterUnlock = null
            },
        )
    }

    private fun processOtpPayload(raw: String) {
        val trimmed = raw.trim()
        when {
            GoogleAuthMigrationParser.isMigrationUri(trimmed) -> {
                val requestId = ++otpImportRequestId
                GoogleAuthMigrationParser.parse(trimmed)
                    .onSuccess { configs ->
                        componentScope.launch {
                            if (requestId != otpImportRequestId || !sessionManager.isUnlocked.value) {
                                return@launch
                            }
                            val candidates = service.prepareOtpImportCandidates(configs)
                            if (requestId != otpImportRequestId || !sessionManager.isUnlocked.value) {
                                return@launch
                            }
                            _uiState.update {
                                it.copy(
                                    activeTab = VaultListTab.TOTP,
                                    migrationCandidates = candidates,
                                )
                            }
                        }
                    }
                    .onFailure {
                        Toast.makeText(
                            context,
                            R.string.password_vault_2fa_parse_failed,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
            }

            OtpAuthUriParser.isOtpAuthUri(trimmed) -> {
                OtpAuthUriParser.parse(trimmed)
                    .onSuccess { config ->
                        componentScope.launch {
                            val result = service.importOtpConfigs(listOf(config))
                            val msg = if (result.importedCount > 0) {
                                context.getString(R.string.password_vault_2fa_import_success_single)
                            } else {
                                context.getString(R.string.password_vault_2fa_already_exists)
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            _uiState.update { it.copy(activeTab = VaultListTab.TOTP) }
                        }
                    }
                    .onFailure {
                        Toast.makeText(
                            context,
                            R.string.password_vault_2fa_parse_failed,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
            }

            else -> {
                Toast.makeText(
                    context,
                    R.string.password_vault_2fa_unsupported_qr,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private fun saveSingleOtpEntry(
        title: String,
        account: String,
        config: VaultOtpConfig,
    ) {
        componentScope.launch {
            val resolvedTitle = title.trim().ifBlank { config.issuer.ifBlank { "2FA" } }
            val resolvedAccount = account.trim().takeIf { it.isNotBlank() }
                ?: config.label.takeIf { it.isNotBlank() && it != resolvedTitle }
            val now = System.currentTimeMillis()
            service.saveEntry(
                VaultEntry(
                    id = "",
                    title = resolvedTitle,
                    categoryId = "",
                    categoryName = "",
                    account = resolvedAccount,
                    password = "",
                    hasTotp = true,
                    totpIssuer = config.issuer.ifBlank { resolvedTitle },
                    otp = config.copy(
                        issuer = config.issuer.ifBlank { resolvedTitle },
                        label = config.label.ifBlank { resolvedAccount.orEmpty() },
                    ),
                    createdAt = now,
                    updatedAt = now,
                )
            )
            Toast.makeText(
                context,
                R.string.password_vault_2fa_import_success_single,
                Toast.LENGTH_SHORT,
            ).show()
            _uiState.update { it.copy(activeTab = VaultListTab.TOTP) }
        }
    }

    private fun confirmMigrationImport() {
        val selected = _uiState.value.migrationCandidates
            .filter { it.selected }
            .map { it.config }
        _uiState.update { it.copy(migrationCandidates = emptyList()) }
        if (selected.isEmpty()) return
        componentScope.launch {
            val result = service.importOtpConfigs(selected)
            Toast.makeText(
                context,
                context.getString(
                    R.string.password_vault_2fa_migration_done,
                    result.importedCount,
                    result.skippedDuplicateCount,
                ),
                Toast.LENGTH_LONG,
            ).show()
            _uiState.update { it.copy(activeTab = VaultListTab.TOTP) }
        }
    }

    private fun confirmPasswordImport() {
        if (isImportingPasswords) return
        val state = _uiState.value
        val allCandidates = state.passwordImportCandidates
        val selectedIndices = state.selectedPasswordImportIndices
        val selected = allCandidates.mapIndexedNotNull { idx, candidate ->
            if (idx in selectedIndices) candidate.item else null
        }
        if (selected.isEmpty()) return
        if (!sessionManager.isUnlocked.value) {
            Toast.makeText(
                context,
                R.string.password_vault_error_not_unlocked,
                Toast.LENGTH_SHORT,
            ).show()
            requestUnlock()
            return
        }
        val unselectedCount = allCandidates.size - selected.size
        val parseSkippedCount = state.passwordImportParseSkippedCount
        isImportingPasswords = true
        componentScope.launch {
            try {
                val importResult = runCatching { service.importPasswordEntries(selected) }
                importResult.onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            activeTab = VaultListTab.ALL,
                            passwordImportCandidates = emptyList(),
                            selectedPasswordImportIndices = emptySet(),
                            passwordImportParseSkippedCount = 0,
                        )
                    }
                    Toast.makeText(
                        context,
                        context.getString(
                            R.string.password_vault_csv_import_done,
                            result.importedCount,
                            unselectedCount + result.skippedDuplicateCount + parseSkippedCount,
                        ),
                        Toast.LENGTH_LONG,
                    ).show()
                }.onFailure { error ->
                    val msgRes = if (error.message == "vault_not_unlocked") {
                        R.string.password_vault_error_not_unlocked
                    } else {
                        R.string.password_vault_csv_import_failed
                    }
                    Toast.makeText(context, msgRes, Toast.LENGTH_LONG).show()
                }
            } finally {
                isImportingPasswords = false
            }
        }
    }

    private sealed interface CsvReadResult {
        data class Success(val text: String) : CsvReadResult
        data object TooLarge : CsvReadResult
        data object Failed : CsvReadResult
    }

    companion object {
        private const val MAX_CSV_IMPORT_BYTES = 10 * 1024 * 1024
    }

    private data class SessionSnapshot(
        val isUnlocked: Boolean,
        val isUnlocking: Boolean,
        val requireUnlockOnEnter: Boolean,
        val autoLockTimeoutSeconds: Int,
        val usesIndependent: Boolean,
        val hasBiometricSlot: Boolean,
    )

    private data class ListFilterResult(
        val entries: List<VaultEntry>,
        val totpEntries: List<VaultEntry>,
        val categories: List<PasswordVaultCategoryUi>,
        val filter: String?,
        val search: String,
    )

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialTab: VaultListTab,
            pendingOtpUri: String?,
            onGoBack: () -> Unit,
            onNavigateToType: (Screen.PasswordVault.Type) -> Unit,
        ): PasswordVaultListComponent
    }
}
