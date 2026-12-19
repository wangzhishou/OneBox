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

import com.wanbaohe.model.speech.SpeechEngineStatus
import com.wanbaohe.model.speech.SttEvent
import com.wanbaohe.model.speech.SttInputSource
import com.wanbaohe.model.speech.SttProviderDescriptor
import com.wanbaohe.model.speech.SttProviderType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class SttServiceImpl @Inject constructor(
    private val registry: SttProviderRegistry,
) : SttService {

    override fun getProviderDescriptors(): List<SttProviderDescriptor> = registry.getDescriptors()

    override fun isProxyRoute(providerType: SttProviderType): Boolean =
        registry.get(providerType).isProxyRoute()

    override suspend fun checkProviderStatus(providerType: SttProviderType): SpeechEngineStatus =
        registry.get(providerType).checkStatus()

    override fun recognize(
        providerType: SttProviderType,
        sessionId: String,
        input: SttInputSource,
    ): Flow<SttEvent> = registry.get(providerType).recognize(sessionId, input)

    override suspend fun finish(providerType: SttProviderType, sessionId: String) {
        registry.get(providerType).finish(sessionId)
    }

    override suspend fun cancel(providerType: SttProviderType, sessionId: String) {
        registry.get(providerType).cancel(sessionId)
    }
}
