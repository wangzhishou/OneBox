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

package com.shifenmiao.common.manager

import com.shifenmiao.base.utils.RateLimiter
import com.shifenmiao.database.ai.entity.AiEngineEntity
import com.shifenmiao.database.ai.entity.AiModelEntity
import com.shifenmiao.model.ai.AiConfigSource
import com.shifenmiao.model.ai.AiModel
import com.shifenmiao.model.ai.AiProvider
import com.shifenmiao.model.ai.config.AiConfigData
import com.shifenmiao.model.ai.AiRequestProtocol
import com.shifenmiao.network.api.ApiService
import com.shifenmiao.storage.AiConfigVersionStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.t8rin.logger.makeLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AIEngineSyncManager @Inject constructor(
    private val aiEngineRepository: AIEngineRepository,
    private val apiService: ApiService,
    dispatchersHolder: DispatchersHolder,
) : DispatchersHolder by dispatchersHolder {

    private data class RefreshCallbacks(
        val onSuccess: () -> Unit,
        val onFailure: (String) -> Unit,
    )

    private sealed interface RefreshOutcome {
        data object Success : RefreshOutcome
        data class Failure(val message: String) : RefreshOutcome
    }

    private val managerScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val stateLock = Any()
    private var isRunning = false
    private var inFlightForceUpdate = false
    private val activeWaiters = mutableListOf<RefreshCallbacks>()
    private val pendingForceWaiters = mutableListOf<RefreshCallbacks>()

    fun refreshEnginesFromRemote(
        forceUpdate: Boolean = false,
        onSuccess: () -> Unit = {},
        onFailure: (String) -> Unit = {}
    ) {
        val callbacks = RefreshCallbacks(onSuccess, onFailure)
        val shouldStart = synchronized(stateLock) {
            if (!isRunning) {
                isRunning = true
                inFlightForceUpdate = forceUpdate
                activeWaiters.add(callbacks)
                true
            } else if (forceUpdate && !inFlightForceUpdate) {
                makeLog { "AIEngineSyncManager: Refresh in progress, queueing force refresh" }
                pendingForceWaiters.add(callbacks)
                false
            } else {
                makeLog { "AIEngineSyncManager: Refresh already in progress, joining in-flight request" }
                activeWaiters.add(callbacks)
                false
            }
        }
        if (!shouldStart) return

        managerScope.launch {
            var currentForceUpdate = forceUpdate
            try {
                while (true) {
                    val outcome = executeRefreshOnce(currentForceUpdate)
                    val completedWaiters: List<RefreshCallbacks>
                    val hasNextForceRefresh: Boolean
                    synchronized(stateLock) {
                        completedWaiters = activeWaiters.toList()
                        activeWaiters.clear()
                        if (pendingForceWaiters.isNotEmpty()) {
                            activeWaiters.addAll(pendingForceWaiters)
                            pendingForceWaiters.clear()
                            inFlightForceUpdate = true
                            currentForceUpdate = true
                            hasNextForceRefresh = true
                        } else {
                            isRunning = false
                            inFlightForceUpdate = false
                            hasNextForceRefresh = false
                        }
                    }
                    completedWaiters.forEach { waiter ->
                        when (outcome) {
                            RefreshOutcome.Success -> waiter.onSuccess()
                            is RefreshOutcome.Failure -> waiter.onFailure(outcome.message)
                        }
                    }
                    if (!hasNextForceRefresh) break
                }
            } catch (t: Throwable) {
                val strandedWaiters = synchronized(stateLock) {
                    val all = activeWaiters.toList() + pendingForceWaiters.toList()
                    activeWaiters.clear()
                    pendingForceWaiters.clear()
                    isRunning = false
                    inFlightForceUpdate = false
                    all
                }
                val message = t.message ?: "Refresh cancelled"
                strandedWaiters.forEach { it.onFailure(message) }
                throw t
            }
        }
    }

    private suspend fun executeRefreshOnce(forceUpdate: Boolean): RefreshOutcome {
        return try {
            val sevenDaysMillis = TimeUnit.DAYS.toMillis(7)
            if (!forceUpdate && !AiConfigVersionStorage.shouldUpdate(sevenDaysMillis)) {
                makeLog { "AIEngineSyncManager: Refresh skipped, last update within 7 days" }
                return RefreshOutcome.Success
            }

            if (!forceUpdate && !RateLimiter.shouldProceed(
                    "refreshEnginesFromRemote",
                    TimeUnit.MINUTES.toMillis(10)
                )
            ) {
                makeLog { "AIEngineSyncManager: Refresh rate limited" }
                return RefreshOutcome.Success
            }

            val currentVersion = AiConfigVersionStorage.getConfigVersion()
            val response = apiService.fetchAiConfig(currentVersion)
            if (response.isSuccessful) {
                val configResponse = response.body()
                val configData = configResponse?.data
                if (configResponse != null && configResponse.code == 0 && configData != null) {
                    if (configData.engines.isNotEmpty() || configData.models.isNotEmpty()) {
                        performReplaceUpdate(configData)
                        AiConfigVersionStorage.saveConfigVersion(configData.version)
                        AiConfigVersionStorage.saveLastUpdateTime()
                        makeLog { "AIEngineSyncManager: Config updated to version ${configData.version}" }
                    }
                    RefreshOutcome.Success
                } else {
                    val message = configResponse?.message ?: "Unknown error"
                    makeLog { "AIEngineSyncManager: Refresh failed: $message" }
                    RefreshOutcome.Failure(message)
                }
            } else {
                val message = "HTTP ${response.code()}"
                makeLog { "AIEngineSyncManager: Refresh failed: $message" }
                RefreshOutcome.Failure(message)
            }
        } catch (e: Exception) {
            makeLog { "AIEngineSyncManager: Refresh exception: $e" }
            RefreshOutcome.Failure(e.message ?: "Unknown error")
        }
    }

    private suspend fun performReplaceUpdate(configData: AiConfigData) {
        val existingEngineList = aiEngineRepository.getAllEnginesList()
        val existingEnginesByIdentity = existingEngineList.associateBy {
            AiEngineEntity.buildIdentityKey(it.name, it.requestProtocol)
        }
        val existingModelList = aiEngineRepository.getAllModelsList()
        val existingModelsByIdentity = existingModelList.associateBy {
            AiModelEntity.buildIdentityKey(it.name, it.engineName)
        }
        val existingModelsByRemoteIdentity = existingModelList.mapNotNull { model ->
            model.remoteId?.let { remoteId ->
                AiModelEntity.buildRemoteIdentityKey(remoteId, model.engineName) to model
            }
        }.toMap()
        val availableModelNamesByEngine = existingModelList
            .groupBy { it.engineName.lowercase() }
            .mapValues { (_, models) -> models.mapTo(linkedSetOf()) { it.name } }
            .toMutableMap()
        val renamedModelNamesByEngine = mutableMapOf<String, MutableMap<String, String>>()

        // 远程模型对账：服务端已下架/禁用的模型，要从本地 REMOTE 行里删除。
        // 只处理本次响应中有模型下发的引擎，跳过本地自有引擎；remoteId 仍出现在响应中的重命名模型会走原有 upsert。
        val incomingModelsByEngine = configData.models
            .asSequence()
            .filter { it.enabled != false }
            .mapNotNull { config ->
                val modelName = config.name?.trim().orEmpty()
                val engineName = config.provider?.trim().orEmpty()
                if (modelName.isBlank() || engineName.isBlank()) {
                    null
                } else {
                    engineName.lowercase() to config
                }
            }
            .groupBy({ it.first }, { it.second })
        val incomingModelNamesByEngine = incomingModelsByEngine.mapValues { (_, models) ->
            models.mapNotNull { it.name?.trim() }.toSet()
        }
        val incomingRemoteIdsByEngine = incomingModelsByEngine.mapValues { (_, models) ->
            models.mapNotNull { it.remoteId }.toSet()
        }
        val incomingEngineNames = configData.engines
            .asSequence()
            .filter { it.enabled != false }
            .mapNotNull { engine ->
                engine.name?.trim()?.takeIf { it.isNotBlank() }?.lowercase()
            }
            .toSet()
        val localOwnedEngineNames = existingEngineList
            .asSequence()
            .filter { it.isLocalOwned() }
            .map { it.name.lowercase() }
            .toSet()
        val staleRemoteModels = if (configData.models.isNotEmpty() && configData.engines.isNotEmpty()) {
            incomingModelNamesByEngine.keys
                .asSequence()
                .filter { it in incomingEngineNames && it !in localOwnedEngineNames }
                .flatMap { engineName ->
                    val keepNames = incomingModelNamesByEngine[engineName].orEmpty()
                    val keepRemoteIds = incomingRemoteIdsByEngine[engineName].orEmpty()
                    existingModelList.asSequence().filter { model ->
                        val remoteId = model.remoteId
                        model.engineName.equals(engineName, ignoreCase = true) &&
                            model.sourceType() == AiConfigSource.REMOTE &&
                            !model.isLocalOwned() &&
                            remoteId != null &&
                            remoteId !in keepRemoteIds &&
                            model.name !in keepNames
                    }
                }
                .toList()
        } else {
            emptyList()
        }
        if (staleRemoteModels.isNotEmpty()) {
            staleRemoteModels.forEach { model ->
                aiEngineRepository.deleteModel(model)
                availableModelNamesByEngine[model.engineName.lowercase()]?.remove(model.name)
            }
            makeLog {
                "AIEngineSyncManager: Removed ${staleRemoteModels.size} stale remote models: " +
                    staleRemoteModels.joinToString { "${it.engineName}/${it.name}" }
            }
        }

        makeLog { "AIEngineSyncManager: Received ${configData.engines.size} engines, ${configData.models.size} models from server" }

        if (configData.models.isNotEmpty()) {
            val modelEntities = configData.models
                .asSequence()
                .filter { it.enabled != false }
                .mapNotNull { config ->
                    val modelName = config.name?.trim().orEmpty()
                    val engineName = config.provider?.trim().orEmpty()
                    val existingByName = existingModelsByIdentity[
                        AiModelEntity.buildIdentityKey(modelName, engineName)
                    ]
                    val existing = config.remoteId?.let { remoteId ->
                        existingModelsByRemoteIdentity[
                            AiModelEntity.buildRemoteIdentityKey(remoteId, engineName)
                        ]
                    } ?: existingByName?.takeIf {
                        config.remoteId == null || it.remoteId == null || it.remoteId == config.remoteId
                    }

                    when {
                        modelName.isBlank() -> {
                            makeLog { "AIEngineSyncManager: Skip model with blank name: $config" }
                            null
                        }

                        engineName.isBlank() -> {
                            makeLog { "AIEngineSyncManager: Skip model with blank engineName/provider: $config" }
                            null
                        }

                        existingByName?.isLocalOwned() == true || existing?.isLocalOwned() == true -> {
                            makeLog {
                                "AIEngineSyncManager: Skip remote model '$modelName' for engine '$engineName' because local-owned config exists"
                            }
                            null
                        }

                        else -> AiModelEntity.fromModelConfig(config, existing)
                    }
                }
                .toList()
            aiEngineRepository.upsertRemoteModels(modelEntities)
            modelEntities.forEach { model ->
                val engineName = model.engineName.lowercase()
                val modelNames = availableModelNamesByEngine.getOrPut(engineName) { linkedSetOf() }
                val previous = model.remoteId?.let { remoteId ->
                    existingModelsByRemoteIdentity[
                        AiModelEntity.buildRemoteIdentityKey(remoteId, model.engineName)
                    ]
                }
                if (previous != null && previous.name != model.name) {
                    modelNames -= previous.name
                    renamedModelNamesByEngine.getOrPut(engineName) { mutableMapOf() }[previous.name] = model.name
                }
                modelNames += model.name
            }
            makeLog { "AIEngineSyncManager: Updated ${modelEntities.size} models" }
        }

        if (configData.engines.isNotEmpty()) {
            val engineEntities = configData.engines
                .asSequence()
                .filter { it.enabled != false }
                .mapNotNull { config ->
                    val engineName = config.name?.trim().orEmpty()
                    val requestProtocol = AiRequestProtocol.fromValue(config.requestProtocol).name
                    if (engineName.isBlank()) {
                        makeLog { "AIEngineSyncManager: Skip engine with blank name: $config" }
                        null
                    } else {
                        val existingByIdentity = existingEnginesByIdentity[
                            AiEngineEntity.buildIdentityKey(engineName, requestProtocol)
                        ]

                        when {
                            existingByIdentity?.isLocalOwned() == true -> {
                                makeLog {
                                    "AIEngineSyncManager: Skip remote engine '$engineName' protocol=$requestProtocol because local-owned config exists"
                                }
                                null
                            }

                            else -> AiEngineEntity.fromEngineConfig(config, existingByIdentity).copy(
                                selectedModelName = resolveSyncedModelName(
                                    engineName = engineName,
                                    existingSelectedModelName = existingByIdentity?.selectedModelName?.let { selected ->
                                        renamedModelNamesByEngine[engineName.lowercase()]?.get(selected) ?: selected
                                    },
                                    availableModelNamesByEngine = availableModelNamesByEngine,
                                )
                            )
                        }
                    }
                }
                .toList()
            aiEngineRepository.saveEngines(engineEntities)
            makeLog { "AIEngineSyncManager: Updated ${engineEntities.size} engines" }
        }
    }

    private fun resolveSyncedModelName(
        engineName: String,
        existingSelectedModelName: String?,
        availableModelNamesByEngine: Map<String, Set<String>>,
    ): String {
        val availableModelNames = availableModelNamesByEngine[engineName.lowercase()].orEmpty()
        if (existingSelectedModelName != null && existingSelectedModelName in availableModelNames) {
            return existingSelectedModelName
        }

        val defaultModelName = AiProvider.fromValue(engineName)
            .takeUnless { it == AiProvider.Default }
            ?.let(AiModel::getDefaultModelForProvider)
            ?.name

        return defaultModelName
            ?.takeIf { it in availableModelNames }
            ?: availableModelNames.firstOrNull().orEmpty()
    }
}
