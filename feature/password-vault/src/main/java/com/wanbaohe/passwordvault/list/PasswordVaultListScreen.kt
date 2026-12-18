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

package com.wanbaohe.passwordvault.list

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.domain.model.MimeType
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Language
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccountBalance
import com.t8rin.imagetoolbox.core.resources.icons.line.LineEmail
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFingerprint
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImportExport
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLabel
import com.t8rin.imagetoolbox.core.resources.icons.line.LineLock
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePasswordVault
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhotoLibrary
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearchOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShieldKey
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWifi
import com.wanbaohe.core.ui.utils.content_pickers.rememberFilePicker
import com.wanbaohe.core.ui.utils.content_pickers.rememberImagePicker
import com.wanbaohe.core.ui.utils.helper.rememberBarcodeScanner
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.enhanced.EnhancedButton
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSearchTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxListItem
import com.wanbaohe.core.ui.widget.system.OpenSourceTrustTip
import com.wanbaohe.passwordvault.R
import com.wanbaohe.passwordvault.components.AddOtpSheet
import com.wanbaohe.passwordvault.components.OtpListCard
import com.wanbaohe.passwordvault.components.OtpMigrationImportSheet
import com.wanbaohe.passwordvault.components.PasswordCsvImportSheet
import com.wanbaohe.passwordvault.components.TwoFactorBadge
import com.wanbaohe.passwordvault.components.VaultMasterPasswordDialog
import com.wanbaohe.passwordvault.components.VaultSettingsTabContent
import com.wanbaohe.passwordvault.list.screenLogic.PasswordVaultListComponent
import com.wanbaohe.passwordvault.model.PasswordVaultListEvent
import com.wanbaohe.passwordvault.model.VaultEntry
import com.wanbaohe.passwordvault.model.VaultListTab
import com.wanbaohe.passwordvault.service.PasswordVaultServiceImpl
import com.wanbaohe.passwordvault.util.localizedCategoryName
import kotlinx.coroutines.delay

@Composable
fun PasswordVaultListScreen(
    component: PasswordVaultListComponent,
) {
    val uiState by component.uiState.collectAsState()
    val activity = LocalComponentActivity.current

    val barcodeScanner = rememberBarcodeScanner { qrType ->
        component.handleEvent(PasswordVaultListEvent.HandleScannedOtpPayload(qrType.raw))
    }
    val qrImagePicker = rememberImagePicker { uri: Uri ->
        component.decodeQrFromGalleryUri(uri)
    }
    val csvFilePicker = rememberFilePicker(
        mimeType = MimeType.All,
        onSuccess = { uri: Uri ->
            component.importPasswordsFromCsvUri(uri)
        },
    )

    val startCameraScan = {
        component.suppressNextAutoLockOnce()
        barcodeScanner.scan(contextActivity = activity)
    }
    val startGalleryPick = {
        component.suppressNextAutoLockOnce()
        qrImagePicker.pickImage()
    }
    val startCsvImport = {
        component.suppressNextAutoLockOnce()
        csvFilePicker.pickFile()
    }

    // 单个共享 200ms 计时器驱动全部 2FA 动态码卡片，避免每卡起独立协程
    var nowEpochMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(uiState.activeTab, uiState.isUnlocked, uiState.totpEntries.isNotEmpty()) {
        if (uiState.activeTab == VaultListTab.TOTP && uiState.isUnlocked && uiState.totpEntries.isNotEmpty()) {
            while (true) {
                nowEpochMillis = System.currentTimeMillis()
                delay(250L)
            }
        }
    }

    BaseScreen(
        title = stringResource(
            when (uiState.activeTab) {
                VaultListTab.ALL -> R.string.password_vault_title
                VaultListTab.TOTP -> R.string.password_vault_tab_2fa
                VaultListTab.SETTINGS -> R.string.password_vault_settings_title
            }
        ),
        onGoBack = component.onGoBack,
        actions = {
            if (uiState.isUnlocked) {
                GlassIconButton(
                    onClick = { component.handleEvent(PasswordVaultListEvent.LockVault) }
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock,
                        contentDescription = stringResource(R.string.password_vault_lock),
                    )
                }
            }
            if (uiState.activeTab != VaultListTab.SETTINGS) {
                GlassIconButton(
                    onClick = { component.handleEvent(PasswordVaultListEvent.CreateEntry) }
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.password_vault_add_entry),
                    )
                }
            }
        },
        bottomBar = {
            PasswordVaultBottomBar(
                activeTab = uiState.activeTab,
                showBar = !(uiState.requireUnlockOnEnter && !uiState.isUnlocked),
                onSwitch = { tab ->
                    component.handleEvent(PasswordVaultListEvent.SwitchTab(tab))
                },
            )
        },
    ) {
        if (uiState.requireUnlockOnEnter && !uiState.isUnlocked) {
            VaultLockedGate(
                showBiometric = uiState.hasBiometricSlot && uiState.isBiometricSupported,
                onUnlock = { component.handleEvent(PasswordVaultListEvent.RequestUnlock) },
                onBiometricUnlock = { component.promptBiometricUnlock(activity) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(OneBoxDesignSystem.screenPadding),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = OneBoxDesignSystem.screenPadding),
            ) {
                when (uiState.activeTab) {
                    VaultListTab.ALL -> AllEntriesTabContent(
                        entries = uiState.entries,
                        categories = uiState.categories,
                        selectedCategoryId = uiState.selectedCategoryId,
                        query = uiState.query,
                        onQueryChanged = { component.handleEvent(PasswordVaultListEvent.QueryChanged(it)) },
                        onSelectCategory = { component.handleEvent(PasswordVaultListEvent.SelectCategory(it)) },
                        onClearFilters = { component.handleEvent(PasswordVaultListEvent.ClearFilters) },
                        onOpenEntry = { component.handleEvent(PasswordVaultListEvent.OpenEntry(it)) },
                        onCreateEntry = { component.handleEvent(PasswordVaultListEvent.CreateEntry) },
                        onImportCsv = startCsvImport,
                        modifier = Modifier.fillMaxSize(),
                    )

                    VaultListTab.TOTP -> TwoFactorTabContent(
                        isUnlocked = uiState.isUnlocked,
                        showBiometric = uiState.hasBiometricSlot && uiState.isBiometricSupported,
                        entries = uiState.totpEntries,
                        query = uiState.query,
                        nowEpochMillis = nowEpochMillis,
                        onQueryChanged = { component.handleEvent(PasswordVaultListEvent.QueryChanged(it)) },
                        onUnlock = { component.handleEvent(PasswordVaultListEvent.RequestUnlock) },
                        onBiometricUnlock = { component.promptBiometricUnlock(activity) },
                        onCopyCode = { component.handleEvent(PasswordVaultListEvent.CopyOtpCode(it)) },
                        onIncrementHotp = { component.handleEvent(PasswordVaultListEvent.IncrementHotp(it)) },
                        onOpenDetail = { component.handleEvent(PasswordVaultListEvent.OpenEntry(it)) },
                        onScanCamera = startCameraScan,
                        onPickGalleryQr = startGalleryPick,
                        onOpenAddSheet = { component.handleEvent(PasswordVaultListEvent.OpenAddOtpSheet) },
                        modifier = Modifier.fillMaxSize(),
                    )

                    VaultListTab.SETTINGS -> VaultSettingsTabContent(
                        isUnlocked = uiState.isUnlocked,
                        requireUnlockOnEnter = uiState.requireUnlockOnEnter,
                        autoLockTimeoutSeconds = uiState.autoLockTimeoutSeconds,
                        usesIndependentMasterPassword = uiState.usesIndependentMasterPassword,
                        hasBiometricSlot = uiState.hasBiometricSlot,
                        isBiometricSupported = uiState.isBiometricSupported,
                        onSetRequireUnlockOnEnter = {
                            component.handleEvent(PasswordVaultListEvent.SetRequireUnlockOnEnter(it))
                        },
                        onSetAutoLockTimeoutSeconds = {
                            component.handleEvent(PasswordVaultListEvent.SetAutoLockTimeoutSeconds(it))
                        },
                        onToggleBiometric = { enable ->
                            if (enable) {
                                component.promptEnrollBiometric(activity)
                            } else {
                                component.handleEvent(PasswordVaultListEvent.DisableBiometric)
                            }
                        },
                        onRequestUnlockFirst = {
                            component.handleEvent(PasswordVaultListEvent.RequestUnlock)
                        },
                        onImportCsv = startCsvImport,
                        onUpgradeIndependentPassword = component::upgradeToIndependentPassword,
                        onChangeIndependentPassword = component::changeIndependentPassword,
                        onRevertToGlobalAuthCode = component::revertToGlobalAuthCode,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    AddOtpSheet(
        visible = uiState.showAddOtpSheet,
        onDismiss = { component.handleEvent(PasswordVaultListEvent.DismissAddOtpSheet) },
        onScanCamera = startCameraScan,
        onPickGalleryQr = startGalleryPick,
        onParseRawUri = { uri ->
            component.handleEvent(PasswordVaultListEvent.HandleScannedOtpPayload(uri))
        },
        onSaveManual = { title, account, config ->
            component.handleEvent(PasswordVaultListEvent.SaveSingleOtp(title, account, config))
        },
    )

    OtpMigrationImportSheet(
        candidates = uiState.migrationCandidates,
        onToggle = { component.handleEvent(PasswordVaultListEvent.ToggleMigrationCandidate(it)) },
        onConfirm = { component.handleEvent(PasswordVaultListEvent.ConfirmMigrationImport) },
        onDismiss = { component.handleEvent(PasswordVaultListEvent.DismissMigrationImport) },
    )

    PasswordCsvImportSheet(
        candidates = uiState.passwordImportCandidates,
        selectedIndices = uiState.selectedPasswordImportIndices,
        onToggle = { component.handleEvent(PasswordVaultListEvent.TogglePasswordImportCandidate(it)) },
        onSetAll = { component.handleEvent(PasswordVaultListEvent.SetAllPasswordImportCandidates(it)) },
        onConfirm = { component.handleEvent(PasswordVaultListEvent.ConfirmPasswordImport) },
        onDismiss = { component.handleEvent(PasswordVaultListEvent.DismissPasswordImport) },
    )

    if (uiState.showMasterPasswordUnlockDialog) {
        VaultMasterPasswordDialog(
            isRecoveryMode = uiState.unlockMismatchWithGlobalAuthCode,
            showBiometricButton = uiState.hasBiometricSlot && uiState.isBiometricSupported,
            onBiometricClick = { component.promptBiometricUnlock(activity) },
            onSubmit = component::unlockWithMasterPassword,
            onDismiss = { component.handleEvent(PasswordVaultListEvent.DismissMasterPasswordDialog) },
        )
    }
}

@Composable
private fun PasswordVaultBottomBar(
    activeTab: VaultListTab,
    showBar: Boolean,
    onSwitch: (VaultListTab) -> Unit,
) {
    val tabs = listOf(
        VaultListTab.ALL to BottomNavItem(
            id = VaultListTab.ALL.name,
            label = stringResource(R.string.password_vault_tab_all),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePasswordVault,
            contentDescription = stringResource(R.string.password_vault_tab_all),
        ),
        VaultListTab.TOTP to BottomNavItem(
            id = VaultListTab.TOTP.name,
            label = stringResource(R.string.password_vault_tab_2fa),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShieldKey,
            contentDescription = stringResource(R.string.password_vault_tab_2fa),
        ),
        VaultListTab.SETTINGS to BottomNavItem(
            id = VaultListTab.SETTINGS.name,
            label = stringResource(R.string.password_vault_tab_settings),
            icon = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSettings,
            contentDescription = stringResource(R.string.password_vault_tab_settings),
        ),
    )

    BottomNavigationBar(
        items = tabs.map { it.second },
        selectedItemId = activeTab.name,
        onItemClick = { clicked ->
            tabs.firstOrNull { it.second.id == clicked.id }?.first?.let(onSwitch)
        },
        modifier = Modifier.fillMaxWidth(),
        showBar = showBar,
    )
}

@Composable
private fun AllEntriesTabContent(
    entries: List<VaultEntry>,
    categories: List<com.wanbaohe.passwordvault.model.PasswordVaultCategoryUi>,
    selectedCategoryId: String?,
    query: String,
    onQueryChanged: (String) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onCreateEntry: () -> Unit,
    onImportCsv: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty() && query.isEmpty() && selectedCategoryId == null) {
        EmptyPlaceholder(
            onCreate = onCreateEntry,
            onImportCsv = onImportCsv,
            modifier = modifier,
        )
    } else {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassSearchTextField(
                value = query,
                onValueChange = onQueryChanged,
                placeholder = stringResource(R.string.password_vault_search_placeholder),
            )

            if (categories.isNotEmpty()) {
                CategoryFilterRow(
                    categories = categories.map {
                        it.id to localizedCategoryName(it.id, it.name)
                    },
                    selectedCategoryId = selectedCategoryId,
                    onSelect = onSelectCategory,
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                if (entries.isEmpty()) {
                    FilteredEmptyPlaceholder(
                        onClear = onClearFilters,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    EntriesList(
                        entries = entries,
                        onOpen = onOpenEntry,
                    )
                }
            }
        }
    }
}

@Composable
private fun TwoFactorTabContent(
    isUnlocked: Boolean,
    showBiometric: Boolean,
    entries: List<VaultEntry>,
    query: String,
    nowEpochMillis: Long,
    onQueryChanged: (String) -> Unit,
    onUnlock: () -> Unit,
    onBiometricUnlock: () -> Unit,
    onCopyCode: (String) -> Unit,
    onIncrementHotp: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onScanCamera: () -> Unit,
    onPickGalleryQr: () -> Unit,
    onOpenAddSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!isUnlocked) {
        VaultLockedGate(
            showBiometric = showBiometric,
            onUnlock = onUnlock,
            onBiometricUnlock = onBiometricUnlock,
            modifier = modifier,
        )
        return
    }

    if (entries.isEmpty() && query.isEmpty()) {
        TwoFactorEmptyPlaceholder(
            onScanCamera = onScanCamera,
            onPickGalleryQr = onPickGalleryQr,
            onOpenAddSheet = onOpenAddSheet,
            modifier = modifier,
        )
        return
    }

    val cacheWindow = remember {
        LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassSearchTextField(
            value = query,
            onValueChange = onQueryChanged,
            placeholder = stringResource(R.string.password_vault_2fa_search_placeholder),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassButton(
                onClick = onScanCamera,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQrScanner,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.password_vault_2fa_scan_qr),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
            GlassButton(
                onClick = onPickGalleryQr,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.password_vault_2fa_pick_qr_image),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }

        if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize()) {
                FilteredEmptyPlaceholder(
                    onClear = { onQueryChanged("") },
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        } else {
            LazyColumn(
                cacheWindow = cacheWindow,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(
                    items = entries,
                    key = { it.id },
                    contentType = { "otp_card" },
                ) { entry ->
                    OtpListCard(
                        entry = entry,
                        nowEpochMillis = nowEpochMillis,
                        onCopyCode = onCopyCode,
                        onIncrementHotp = { onIncrementHotp(entry.id) },
                        onOpenDetail = { onOpenDetail(entry.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultLockedGate(
    showBiometric: Boolean,
    onUnlock: () -> Unit,
    onBiometricUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    text = stringResource(R.string.password_vault_locked),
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
                    modifier = Modifier.padding(top = 4.dp),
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
}

@Composable
private fun CategoryFilterRow(
    categories: List<Pair<String, String>>,
    selectedCategoryId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
    ) {
        item(key = "filter_all") {
            GlassFilterChip(
                selected = selectedCategoryId == null,
                onClick = { onSelect(null) },
                label = { Text(text = stringResource(R.string.password_vault_filter_all)) },
            )
        }
        items(categories, key = { it.first }) { (id, name) ->
            GlassFilterChip(
                selected = id == selectedCategoryId,
                onClick = { onSelect(id) },
                label = { Text(text = name) },
            )
        }
    }
}

@Composable
private fun EntriesList(
    entries: List<VaultEntry>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cacheWindow = remember {
        LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f)
    }

    LazyColumn(
        cacheWindow = cacheWindow,
        modifier = modifier,
        contentPadding = PaddingValues(
            top = 4.dp,
            bottom = 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
    ) {
        items(
            items = entries,
            key = { it.id },
            contentType = { "vault_entry" },
        ) { entry ->
            PasswordEntryListItem(
                entry = entry,
                onClick = { onOpen(entry.id) },
            )
        }
    }
}

@Composable
private fun PasswordEntryListItem(
    entry: VaultEntry,
    onClick: () -> Unit,
) {
    val now = remember { System.currentTimeMillis() }
    val isExpired = entry.expiresAt != null && entry.expiresAt < now
    val isExpiringSoon = entry.expiresAt != null && !isExpired &&
        (entry.expiresAt - now) <= EXPIRY_SOON_WINDOW_MS

    val secondaryLine = entry.account?.takeIf { it.isNotBlank() }
        ?: entry.urlHost?.takeIf { it.isNotBlank() }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        OneBoxListItem(
            headlineContent = {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            subtitle = secondaryLine?.let { line ->
                {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            supportingContent = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = localizedCategoryName(entry.categoryId, entry.categoryName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isExpired || isExpiringSoon) {
                        GlassSurface(
                            style = GlassStyle.Thin,
                            shape = OneBoxDesignSystem.pillShape,
                            color = if (isExpired) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer
                            },
                            borderWidth = 0.dp,
                        ) {
                            Text(
                                text = stringResource(
                                    if (isExpired) R.string.password_vault_expired_badge
                                    else R.string.password_vault_expiring_soon_badge
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isExpired) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            },
            leadingContent = {
                CategoryAvatar(categoryId = entry.categoryId, hasTotpOnly = entry.hasTotp && entry.urlHost == null && entry.categoryId == PasswordVaultServiceImpl.DEFAULT_CATEGORY_OTHER)
            },
            trailingContent = if (entry.hasTotp) {
                { TwoFactorBadge() }
            } else {
                null
            },
        )
    }
}

@Composable
private fun CategoryAvatar(
    categoryId: String,
    hasTotpOnly: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val icon = when {
        hasTotpOnly -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShieldKey
        categoryId == PasswordVaultServiceImpl.DEFAULT_CATEGORY_LOGIN -> com.t8rin.imagetoolbox.core.resources.Icons.Rounded.Language
        categoryId == PasswordVaultServiceImpl.DEFAULT_CATEGORY_BANK -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineAccountBalance
        categoryId == PasswordVaultServiceImpl.DEFAULT_CATEGORY_EMAIL -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineEmail
        categoryId == PasswordVaultServiceImpl.DEFAULT_CATEGORY_WIFI -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineWifi
        else -> com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineLabel
    }
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun EmptyPlaceholder(
    onCreate: () -> Unit,
    onImportCsv: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OneBoxDesignSystem.itemSpacing),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShieldKey,
                    contentDescription = null,
                    modifier = Modifier.size(38.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.password_vault_empty_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.password_vault_empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Column(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .widthIn(max = 264.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassButton(
                    onClick = onCreate,
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.password_vault_add_first_entry))
                }
                GlassButton(
                    onClick = onImportCsv,
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineImportExport,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.password_vault_empty_import_csv))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            OpenSourceTrustTip(
                description = stringResource(R.string.password_vault_open_source_tip_desc),
            )
        }
    }
}

@Composable
private fun TwoFactorEmptyPlaceholder(
    onScanCamera: () -> Unit,
    onPickGalleryQr: () -> Unit,
    onOpenAddSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            Icon(
                imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineShieldKey,
                contentDescription = null,
                modifier = Modifier.size(52.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(R.string.password_vault_2fa_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.password_vault_2fa_empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassButton(
                    onClick = onScanCamera,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineQrScanner,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.password_vault_2fa_scan_qr), maxLines = 1)
                }
                GlassButton(
                    onClick = onPickGalleryQr,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Icon(
                        imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LinePhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.password_vault_2fa_pick_qr_image), maxLines = 1)
                }
            }
            GlassButton(
                onClick = onOpenAddSheet,
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Text(stringResource(R.string.password_vault_2fa_manual_or_migration))
            }
        }
    }
}

@Composable
private fun FilteredEmptyPlaceholder(
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = com.t8rin.imagetoolbox.core.resources.Icons.Outlined.LineSearchOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.password_vault_filter_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        EnhancedButton(
            onClick = onClear,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Text(stringResource(R.string.password_vault_filter_clear))
        }
    }
}

private const val EXPIRY_SOON_WINDOW_MS = 7L * 24 * 60 * 60 * 1000
