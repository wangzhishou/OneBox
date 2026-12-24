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

package com.wanbaohe.iching.data

import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Singleton
class IChingHistoryRepository @Inject constructor(
    private val storage: IChingHistoryStorage,
    private val dispatchersHolder: DispatchersHolder,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchersHolder.ioDispatcher)
    private val initialLoad = CompletableDeferred<Unit>()

    private val _records = MutableStateFlow<List<IChingHistoryRecord>>(emptyList())
    val records = _records.asStateFlow()

    init {
        scope.launch {
            runCatching { storage.loadHistory() }
                .onSuccess { _records.value = it }
            initialLoad.complete(Unit)
        }
    }

    fun find(id: String): IChingHistoryRecord? = _records.value.firstOrNull { it.id == id }

    /** 等待首次异步加载完成后查找记录，避免冷启动深链读到空列表。 */
    suspend fun findOrLoad(id: String): IChingHistoryRecord? {
        initialLoad.await()
        return _records.value.firstOrNull { it.id == id }
    }

    suspend fun append(record: IChingHistoryRecord) {
        initialLoad.await()
        val updated = withContext(dispatchersHolder.ioDispatcher) {
            storage.append(record)
        }
        _records.value = updated
    }

    suspend fun restore(record: IChingHistoryRecord) {
        initialLoad.await()
        val updated = withContext(dispatchersHolder.ioDispatcher) {
            storage.restore(record)
        }
        _records.value = updated
    }

    suspend fun updateAIContent(id: String, content: String, styleKey: String? = null) {
        initialLoad.await()
        val updated = withContext(dispatchersHolder.ioDispatcher) {
            storage.updateAIContent(id, content, styleKey)
        }
        _records.value = updated
    }

    suspend fun remove(id: String) {
        initialLoad.await()
        val updated = withContext(dispatchersHolder.ioDispatcher) {
            storage.remove(id)
        }
        _records.value = updated
    }

    suspend fun clear() {
        initialLoad.await()
        withContext(dispatchersHolder.ioDispatcher) {
            storage.clear()
        }
        _records.value = emptyList()
    }
}
