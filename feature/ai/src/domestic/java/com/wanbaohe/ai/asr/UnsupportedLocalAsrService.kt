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

package com.wanbaohe.ai.asr

import com.wanbaohe.interfaces.ai.LocalAsrError
import com.wanbaohe.interfaces.ai.LocalAsrEvent
import com.wanbaohe.interfaces.ai.LocalAsrPrepareResult
import com.wanbaohe.interfaces.ai.LocalAsrRequest
import com.wanbaohe.interfaces.ai.LocalAsrService
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * 国内渠道端侧语音转录降级实现：不携带 LiteRT-LM 原生库与端侧模型。
 */
@Singleton
class UnsupportedLocalAsrService @Inject constructor() : LocalAsrService {

    override fun isSupported(): Boolean = false

    override fun isModelInstalled(modelName: String): Boolean = false

    override suspend fun prepare(modelName: String): LocalAsrPrepareResult =
        LocalAsrPrepareResult.Failure(LocalAsrError.UnsupportedChannel)

    override fun transcribe(request: LocalAsrRequest): Flow<LocalAsrEvent> = flow {
        emit(LocalAsrEvent.Failed(LocalAsrError.UnsupportedChannel))
    }

    override suspend fun cancel(sessionId: String) = Unit

    override fun scheduleRelease() = Unit

    override suspend fun releaseAll() = Unit
}
