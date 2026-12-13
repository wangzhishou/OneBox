/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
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

package com.wanbaohe.setting.authcode.component

import com.arkivanov.decompose.ComponentContext
import com.shifenmiao.base.authcode.AuthCodeService
import com.shifenmiao.common.handle.ItemResourceRef
import com.shifenmiao.common.handle.ItemResourceResolver
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.database.item.entity.ItemWithCategories
import com.wanbaohe.core.ui.utils.BaseComponent
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * 授权码设置 / 修改页业务组件。
 *
 * 业务动作封装在 [AuthCodeService] 中(由 Hilt 注入,基于 Room 持久化);
 * item 关联资源解析由本组件直接调 [ItemResourceResolver] 编排(避免在
 * `core:base` 上引入对 `feature:common` 的反向依赖)。
 */
class AuthCodeSettingsComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    private val authCodeService: AuthCodeService,
    private val appDatabase: AppDatabase,
    dispatchersHolder: com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    suspend fun hasCode(): Boolean = withContext(ioDispatcher) {
        authCodeService.hasCode()
    }

    suspend fun verifyCode(code: String): Boolean = withContext(ioDispatcher) {
        authCodeService.verify(code)
    }

    suspend fun setCode(code: String) = withContext(ioDispatcher) {
        authCodeService.setCode(code)
    }

    suspend fun changeCode(oldCode: String, newCode: String) = withContext(ioDispatcher) {
        authCodeService.changeCode(oldCode = oldCode, newCode = newCode)
    }

    suspend fun clearCode() = withContext(ioDispatcher) {
        authCodeService.clear()
    }

    suspend fun clearCodeAndAllProtection() = withContext(ioDispatcher) {
        authCodeService.clearCodeAndAllProtection()
    }

    fun observeProtectedItems(): Flow<List<ItemWithCategories>> =
        authCodeService.observeProtectedItems()

    suspend fun disableProtection(itemId: Int) = withContext(ioDispatcher) {
        authCodeService.disableProtection(itemId)
    }

    suspend fun loadItemResource(itemId: Int, listType: Int?): ItemResourceRef =
        withContext(ioDispatcher) {
            ItemResourceResolver.resolve(appDatabase, itemId, listType)
        }

    @AssistedFactory
    fun interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
        ): AuthCodeSettingsComponent
    }
}
