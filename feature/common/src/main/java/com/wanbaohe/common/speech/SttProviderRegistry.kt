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

package com.wanbaohe.common.speech

import com.wanbaohe.model.speech.SttProviderDescriptor
import com.wanbaohe.model.speech.SttProviderType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * STT 引擎注册表，与 `TTSProviderRegistry` 对称。
 *
 * 新增引擎只需实现 [SttProvider] 并通过 Hilt `@Binds @IntoSet` 绑定。
 */
@Singleton
class SttProviderRegistry @Inject constructor(
    providers: Set<@JvmSuppressWildcards SttProvider>,
) {
    private val providerMap: Map<SttProviderType, SttProvider> =
        providers.associateBy { it.descriptor.providerType }

    fun get(providerType: SttProviderType): SttProvider {
        return providerMap[providerType]
            ?: providerMap[SttProviderType.SYSTEM]
            ?: providerMap.values.first()
    }

    fun getDescriptors(): List<SttProviderDescriptor> {
        return providerMap.values
            .map { it.descriptor }
            .sortedBy { it.providerType.ordinal }
    }
}
