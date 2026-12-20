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

package com.wanbaohe.xiangqi.data

import android.content.Context
import android.content.SharedPreferences
import com.wanbaohe.xiangqi.application.port.outbound.XiangqiAiConfig
import com.wanbaohe.xiangqi.application.port.outbound.XiangqiAiSource
import com.wanbaohe.xiangqi.application.port.outbound.XiangqiAiStore
import com.wanbaohe.xiangqi.application.port.outbound.storageKey
import dagger.hilt.android.qualifiers.ApplicationContext
import com.wanbaohe.xiangqi.application.port.outbound.EngineSlot
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class XiangqiAiPrefsAdapter @Inject constructor(
    private val engine: com.wanbaohe.xiangqi.data.local.LocalXiangqiEngine,
    @ApplicationContext context: Context,
) : XiangqiAiStore {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun observe(): Flow<XiangqiAiConfig> {
        val changes = callbackFlow {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(Unit) }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            trySend(Unit)
            awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        val installed = engine.installState.map {
            it is com.wanbaohe.boardgame.engine.EngineWeights.InstallState.Installed
        }.distinctUntilChanged()
        return combine(changes, installed) { _, _ -> load() }.distinctUntilChanged().flowOn(engine.ioDispatcher)
    }

    override suspend fun get(): XiangqiAiConfig = withContext(engine.ioDispatcher) { load() }

    // 只写用户实际选择的槽位，其他槽继续跟随模型的安装状态。
    override suspend fun update(slot: EngineSlot, source: XiangqiAiSource) {
        val key = when (slot) {
            EngineSlot.FAST -> KEY_FAST
            EngineSlot.DUEL_A -> KEY_DUEL_A
            EngineSlot.DUEL_B -> KEY_DUEL_B
        }
        prefs.edit().putString(key, source.storageKey()).apply()
    }

    private fun load(): XiangqiAiConfig {
        val ready = engine.isReady()
        fun source(key: String): XiangqiAiSource {
            val value = prefs.getString(key, null)
            val selected = XiangqiAiSource.fromKey(value)
            return when {
                value == null && ready -> XiangqiAiSource.LocalEngine
                selected == XiangqiAiSource.LocalEngine && !ready -> XiangqiAiSource.default
                else -> selected
            }
        }
        return XiangqiAiConfig(source(KEY_FAST), source(KEY_DUEL_A), source(KEY_DUEL_B))
    }

    companion object {
        private const val PREFS_NAME = "xiangqi_ai_source"
        private const val KEY_FAST = "fast_source"
        private const val KEY_DUEL_A = "duel_a_source"
        private const val KEY_DUEL_B = "duel_b_source"
    }
}
