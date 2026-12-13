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

package com.wanbaohe.passwordvault.router.screenLogic

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.childContext
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.passwordvault.crypto.VaultSessionManager
import com.wanbaohe.passwordvault.detail.screenLogic.PasswordVaultDetailComponent
import com.wanbaohe.passwordvault.edit.screenLogic.PasswordVaultEditComponent
import com.wanbaohe.passwordvault.list.screenLogic.PasswordVaultListComponent
import com.wanbaohe.passwordvault.model.VaultListTab
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 密码保险箱路由组件：在 List / Detail / Add / Edit 之间切换，透传初始 Tab（全部 / 2FA）与外部扫码待导入的 OTP URI。
 */
class PasswordVaultRouterComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted initialType: Screen.PasswordVault.Type?,
    @Assisted private val initialTab: Int,
    @Assisted private val pendingOtpUri: String?,
    @Assisted val onGoBack: () -> Unit,
    private val listFactory: PasswordVaultListComponent.Factory,
    private val detailFactory: PasswordVaultDetailComponent.Factory,
    private val editFactory: PasswordVaultEditComponent.Factory,
    private val sessionManager: VaultSessionManager,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    private val _currentType = MutableStateFlow<Screen.PasswordVault.Type>(Screen.PasswordVault.Type.List)
    val currentType: StateFlow<Screen.PasswordVault.Type> = _currentType.asStateFlow()

    init {
        sessionManager.lockOnVaultEntryIfRequired()
        initialType?.let { _currentType.value = it }
    }

    fun navigateTo(type: Screen.PasswordVault.Type) {
        if (type is Screen.PasswordVault.Type.Add || type is Screen.PasswordVault.Type.Edit) {
            cachedEditComponent = null
        }
        _currentType.value = type
    }

    fun navigateBack() {
        when (val type = currentType.value) {
            is Screen.PasswordVault.Type.List -> onGoBack()
            is Screen.PasswordVault.Type.Detail -> navigateTo(Screen.PasswordVault.Type.List)
            is Screen.PasswordVault.Type.Add -> {
                cachedEditComponent = null
                navigateTo(Screen.PasswordVault.Type.List)
            }
            is Screen.PasswordVault.Type.Edit -> {
                cachedEditComponent = null
                navigateTo(Screen.PasswordVault.Type.Detail(type.entryId))
            }
        }
    }

    private val listCtx = componentContext.childContext("password_vault_list")
    private val detailCtx = componentContext.childContext("password_vault_detail")
    private val editCtx = componentContext.childContext("password_vault_edit")

    val listComponent: PasswordVaultListComponent by lazy {
        listFactory(
            componentContext = listCtx,
            initialTab = if (initialTab == Screen.PasswordVault.TAB_TOTP) {
                VaultListTab.TOTP
            } else {
                VaultListTab.ALL
            },
            pendingOtpUri = pendingOtpUri,
            onGoBack = onGoBack,
            onNavigateToType = ::navigateTo,
        )
    }

    private var cachedDetailComponent: PasswordVaultDetailComponent? = null
    private var cachedEditComponent: PasswordVaultEditComponent? = null

    fun detailComponent(entryId: String): PasswordVaultDetailComponent {
        return cachedDetailComponent?.takeIf { it.entryId == entryId }
            ?: detailFactory(
                componentContext = detailCtx,
                entryId = entryId,
                onGoBack = ::navigateBack,
                onNavigateToType = ::navigateTo,
            ).also { cachedDetailComponent = it }
    }

    fun editComponent(entryId: String?): PasswordVaultEditComponent {
        return cachedEditComponent?.takeIf { it.entryId == entryId }
            ?: editFactory(
                componentContext = editCtx,
                entryId = entryId,
                onGoBack = ::navigateBack,
                onNavigateToType = ::navigateTo,
            ).also { cachedEditComponent = it }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            initialType: Screen.PasswordVault.Type?,
            initialTab: Int = Screen.PasswordVault.TAB_ALL,
            pendingOtpUri: String? = null,
            onGoBack: () -> Unit,
        ): PasswordVaultRouterComponent
    }
}
