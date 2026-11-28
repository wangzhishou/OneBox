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

package com.wanbaohe.litert

import com.google.ai.edge.litert.Environment
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * FOSS 与国内 6 渠道实现：使用随包打包的官方 Maven 独立 LiteRT 运行时。
 */
@Singleton
class StandaloneLiteRtEnvironmentProvider @Inject constructor() : LiteRtEnvironmentProvider {
    private val mutex = Mutex()

    @Volatile
    private var cached: Environment? = null

    override suspend fun getEnvironment(): Environment {
        cached?.let { return it }
        return mutex.withLock {
            cached?.let { return@withLock it }
            val created = Environment.create()
            cached = created
            created
        }
    }
}
