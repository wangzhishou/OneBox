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

import com.shifenmiao.model.ai.AiEngine
import com.shifenmiao.model.ai.AiModel
import com.shifenmiao.model.ai.AiProvider
import com.shifenmiao.model.ai.AiWorkingModelSlot
import com.shifenmiao.model.remote.AiEngineConfig
import com.shifenmiao.model.remote.RemoteConfig
import com.shifenmiao.storage.AiConfigVersionStorage
import com.t8rin.logger.makeLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI 引擎管理器
 *
 * 设计要点：
 * - 引擎/模型目录来自数据库（远程更新后入库）
 * - 当前默认模型与快速模型直接持久化在 MMKV
 * - 即使数据库加载失败，也能使用硬编码默认引擎继续工作
 * - 支持 RemoteConfig 控制默认值（仅在用户未手动选择时生效）
 */
@Singleton
class AIEngineManager @Inject constructor(
    private val aiEngineRepository: AIEngineRepository,
){

    private val fallbackDefaultEngine = flavorFallbackEngine(AiWorkingModelSlot.DEFAULT)
    private val fallbackFastEngine = flavorFallbackEngine(AiWorkingModelSlot.FAST)
    private val fallbackDuelEngineA = fallbackDefaultEngine
    private val fallbackDuelEngineB = fallbackFastEngine

    // 当前默认引擎和模型（MMKV + 硬编码兜底）
    private val _currentAIEngine = MutableStateFlow(
        loadInitialEngine(
            hasUserSelection = AiConfigVersionStorage.hasUserSetDefault(),
            storedEngine = AiConfigVersionStorage.getDefaultEngine(),
            fallbackEngine = fallbackDefaultEngine,
        )
    )
    val currentAIEngine: StateFlow<AiEngine> = _currentAIEngine

    private val _currentAIModel = MutableStateFlow(_currentAIEngine.value.model)
    val currentAIModel: StateFlow<AiModel> = _currentAIModel

    // 快速任务引擎和模型（MMKV + 硬编码兜底）
    private val _fastAIEngine = MutableStateFlow(
        loadInitialEngine(
            hasUserSelection = AiConfigVersionStorage.hasUserSetFast(),
            storedEngine = AiConfigVersionStorage.getFastEngine(),
            fallbackEngine = fallbackFastEngine,
        )
    )
    val fastAIEngine: StateFlow<AiEngine> = _fastAIEngine

    private val _fastAIModel = MutableStateFlow(_fastAIEngine.value.model)
    val fastAIModel: StateFlow<AiModel> = _fastAIModel

    // AI 互聊双模型（独立 MMKV 键）
    private val _duelEngineA = MutableStateFlow(
        loadInitialEngine(
            hasUserSelection = AiConfigVersionStorage.hasUserSetDuelA(),
            storedEngine = AiConfigVersionStorage.getDuelEngineA(),
            fallbackEngine = fallbackDuelEngineA,
        )
    )
    val duelEngineA: StateFlow<AiEngine> = _duelEngineA

    private val _duelEngineB = MutableStateFlow(
        loadInitialEngine(
            hasUserSelection = AiConfigVersionStorage.hasUserSetDuelB(),
            storedEngine = AiConfigVersionStorage.getDuelEngineB(),
            fallbackEngine = fallbackDuelEngineB,
        )
    )
    val duelEngineB: StateFlow<AiEngine> = _duelEngineB

    init {
        persistSelections()
    }

    fun switchEngine(engine: AiEngine) {
        setDefaultEngine(engine)
    }

    fun switchModel(engine: AiEngine, model: AiModel, onComplete: () -> Unit = {}) {
        setDefaultEngine(engine.copy(model = model))
        onComplete()
    }

    fun getCurrentAiEngine(): AiEngine {
        return _currentAIEngine.value
    }

    fun getFastAiEngine(): AiEngine {
        return _fastAIEngine.value
    }

    fun getEngineForFastTask(): AiEngine {
        return _fastAIEngine.value
    }

    fun getDuelEngineA(): AiEngine {
        return _duelEngineA.value
    }

    fun getDuelEngineB(): AiEngine {
        return _duelEngineB.value
    }

    fun setDefaultEngine(engine: AiEngine) {
        if (!isValidProviderName(engine.name)) {
            makeLog { "AIEngineManager: Ignore invalid default engine name=${engine.name}" }
            return
        }
        applyDefaultEngine(engine = engine, markUserSelection = true)
    }

    fun setFastEngine(engine: AiEngine) {
        if (!isValidProviderName(engine.name)) {
            makeLog { "AIEngineManager: Ignore invalid fast engine name=${engine.name}" }
            return
        }
        applyFastEngine(engine = engine, markUserSelection = true)
    }

    fun switchFastEngine(engine: AiEngine) {
        setFastEngine(engine)
    }

    fun switchFastModel(engine: AiEngine, model: AiModel, onComplete: () -> Unit = {}) {
        setFastEngine(engine.copy(model = model))
        onComplete()
    }

    fun setDuelEngineA(engine: AiEngine) {
        if (!isValidProviderName(engine.name)) {
            makeLog { "AIEngineManager: Ignore invalid duel engineA name=${engine.name}" }
            return
        }
        applyDuelEngineA(engine = engine, markUserSelection = true)
    }

    fun setDuelEngineB(engine: AiEngine) {
        if (!isValidProviderName(engine.name)) {
            makeLog { "AIEngineManager: Ignore invalid duel engineB name=${engine.name}" }
            return
        }
        applyDuelEngineB(engine = engine, markUserSelection = true)
    }

    fun switchDuelModelA(model: AiModel, onComplete: () -> Unit = {}) {
        setDuelEngineA(_duelEngineA.value.copy(model = model))
        onComplete()
    }

    fun switchDuelModelB(model: AiModel, onComplete: () -> Unit = {}) {
        setDuelEngineB(_duelEngineB.value.copy(model = model))
        onComplete()
    }

    /**
     * 应用 RemoteConfig 中的默认值到工作引擎槽位。
     * 仅在用户从未手动设置过对应槽位时生效，避免覆盖用户选择。
     */
    suspend fun applyRemoteConfigDefaults(remoteConfig: RemoteConfig) {
        // DEFAULT 槽位
        if (!AiConfigVersionStorage.hasUserSetDefault()) {
            val slotConfig = AiEngineConfig.getDefaultSlotConfig(
                slot = AiWorkingModelSlot.DEFAULT,
                configuredEngines = remoteConfig.defaultEngines,
            )
            val engine = resolveEngineFromRemoteConfig(
                engineName = remoteConfig.defaultWorkingEngine
                    .takeIf { it == null || isConfiguredEngineName(it, remoteConfig) }
                    ?: slotConfig.engineName,
                modelName = remoteConfig.defaultWorkingModel
                    .takeIf { remoteConfig.defaultWorkingEngine?.let { engineName -> isConfiguredEngineName(engineName, remoteConfig) } != false }
                    ?: slotConfig.modelName,
                fallback = fallbackForSlot(slotConfig.engineName, fallbackDefaultEngine),
            )
            if (_currentAIEngine.value != engine) {
                applyDefaultEngine(engine = engine, markUserSelection = false)
                makeLog { "AIEngineManager: Applied remote default engine=${engine.name} model=${engine.model.name}" }
            }
        }

        // FAST 槽位
        if (!AiConfigVersionStorage.hasUserSetFast()) {
            val slotConfig = AiEngineConfig.getDefaultSlotConfig(
                slot = AiWorkingModelSlot.FAST,
                configuredEngines = remoteConfig.defaultEngines,
            )
            val engine = resolveEngineFromRemoteConfig(
                engineName = remoteConfig.defaultFastEngine
                    .takeIf { it == null || isConfiguredEngineName(it, remoteConfig) }
                    ?: slotConfig.engineName,
                modelName = remoteConfig.defaultFastModel
                    .takeIf { remoteConfig.defaultFastEngine?.let { engineName -> isConfiguredEngineName(engineName, remoteConfig) } != false }
                    ?: slotConfig.modelName,
                fallback = fallbackForSlot(slotConfig.engineName, fallbackFastEngine),
            )
            if (_fastAIEngine.value != engine) {
                applyFastEngine(engine = engine, markUserSelection = false)
                makeLog { "AIEngineManager: Applied remote fast engine=${engine.name} model=${engine.model.name}" }
            }
        }

        // DUEL_A 槽位
        if (!AiConfigVersionStorage.hasUserSetDuelA()) {
            val slotConfig = AiEngineConfig.getDefaultSlotConfig(
                slot = AiWorkingModelSlot.DUEL_A,
                configuredEngines = remoteConfig.defaultEngines,
            )
            val engine = resolveEngineFromRemoteConfig(
                engineName = remoteConfig.defaultDuelAEngine
                    .takeIf { it == null || isConfiguredEngineName(it, remoteConfig) }
                    ?: slotConfig.engineName,
                modelName = remoteConfig.defaultDuelAModel
                    .takeIf { remoteConfig.defaultDuelAEngine?.let { engineName -> isConfiguredEngineName(engineName, remoteConfig) } != false }
                    ?: slotConfig.modelName,
                fallback = fallbackForSlot(slotConfig.engineName, fallbackDuelEngineA),
            )
            if (_duelEngineA.value != engine) {
                applyDuelEngineA(engine = engine, markUserSelection = false)
                makeLog { "AIEngineManager: Applied remote duelA engine=${engine.name} model=${engine.model.name}" }
            }
        }

        // DUEL_B 槽位
        if (!AiConfigVersionStorage.hasUserSetDuelB()) {
            val slotConfig = AiEngineConfig.getDefaultSlotConfig(
                slot = AiWorkingModelSlot.DUEL_B,
                configuredEngines = remoteConfig.defaultEngines,
            )
            val engine = resolveEngineFromRemoteConfig(
                engineName = remoteConfig.defaultDuelBEngine
                    .takeIf { it == null || isConfiguredEngineName(it, remoteConfig) }
                    ?: slotConfig.engineName,
                modelName = remoteConfig.defaultDuelBModel
                    .takeIf { remoteConfig.defaultDuelBEngine?.let { engineName -> isConfiguredEngineName(engineName, remoteConfig) } != false }
                    ?: slotConfig.modelName,
                fallback = fallbackForSlot(slotConfig.engineName, fallbackDuelEngineB),
            )
            if (_duelEngineB.value != engine) {
                applyDuelEngineB(engine = engine, markUserSelection = false)
                makeLog { "AIEngineManager: Applied remote duelB engine=${engine.name} model=${engine.model.name}" }
            }
        }
    }

    private suspend fun resolveEngineFromRemoteConfig(
        engineName: String?,
        modelName: String?,
        fallback: AiEngine,
    ): AiEngine {
        if (engineName.isNullOrBlank()) return fallback

        return try {
            val engine = aiEngineRepository.getResolvedEngineByName(engineName)
            if (engine == null) {
                makeLog { "AIEngineManager: Remote config engine '$engineName' not found in DB, fallback to ${fallback.name}" }
                return fallback
            }

            // 如果 remote config 指定了模型名，尝试精确匹配
            if (!modelName.isNullOrBlank()) {
                val exactModel = aiEngineRepository.getModelByNameAndEngineName(
                    name = modelName,
                    engineName = engineName,
                )
                if (exactModel != null) {
                    return engine.copy(model = exactModel.toAiModel())
                } else {
                    makeLog { "AIEngineManager: Remote config model '$modelName' for engine '$engineName' not found, use engine default" }
                }
            }

            engine
        } catch (e: Exception) {
            makeLog { "AIEngineManager: resolveEngineFromRemoteConfig failed: $e" }
            fallback
        }
    }

    fun reconcileAvailableEngines(availableEngines: List<AiEngine>) {
        val resolvedDefault = resolveSelection(
            current = _currentAIEngine.value,
            availableEngines = availableEngines,
            preferredFallback = fallbackDefaultEngine,
            hasUserSelection = AiConfigVersionStorage.hasUserSetDefault(),
        )
        if (_currentAIEngine.value != resolvedDefault.engine) {
            applyDefaultEngine(engine = resolvedDefault.engine, markUserSelection = false)
            clearUserSelectionOnSilentFallback(kind = resolvedDefault.kind) {
                AiConfigVersionStorage.setHasUserSetDefault(false)
            }
        }

        val resolvedFast = resolveSelection(
            current = _fastAIEngine.value,
            availableEngines = availableEngines,
            preferredFallback = fallbackFastEngine,
            hasUserSelection = AiConfigVersionStorage.hasUserSetFast(),
        )
        if (_fastAIEngine.value != resolvedFast.engine) {
            applyFastEngine(engine = resolvedFast.engine, markUserSelection = false)
            clearUserSelectionOnSilentFallback(kind = resolvedFast.kind) {
                AiConfigVersionStorage.setHasUserSetFast(false)
            }
        }

        val resolvedDuelA = resolveSelection(
            current = _duelEngineA.value,
            availableEngines = availableEngines,
            preferredFallback = fallbackDuelEngineA,
            hasUserSelection = AiConfigVersionStorage.hasUserSetDuelA(),
        )
        if (_duelEngineA.value != resolvedDuelA.engine) {
            applyDuelEngineA(engine = resolvedDuelA.engine, markUserSelection = false)
            clearUserSelectionOnSilentFallback(kind = resolvedDuelA.kind) {
                AiConfigVersionStorage.setHasUserSetDuelA(false)
            }
        }

        val resolvedDuelB = resolveSelection(
            current = _duelEngineB.value,
            availableEngines = availableEngines,
            preferredFallback = fallbackDuelEngineB,
            hasUserSelection = AiConfigVersionStorage.hasUserSetDuelB(),
        )
        if (_duelEngineB.value != resolvedDuelB.engine) {
            applyDuelEngineB(engine = resolvedDuelB.engine, markUserSelection = false)
            clearUserSelectionOnSilentFallback(kind = resolvedDuelB.kind) {
                AiConfigVersionStorage.setHasUserSetDuelB(false)
            }
        }
    }

    /**
     * 静默跨引擎兜底(用户引擎已从目录消失, 落到 MiMo 等兜底引擎)时清掉用户选择标记。
     *
     * 兜底不是用户主动选择: 若保留标记, 快照会永远自锁在兜底引擎上,
     * 后续 remoteConfig 默认值/reconcile 都无法再修正。同名重绑(SAME_NAME)不清 ——
     * 用户选的引擎还在(只是协议变了), 用户意图仍然成立。
     */
    private fun clearUserSelectionOnSilentFallback(
        kind: SelectionMatchKind,
        clear: () -> Unit,
    ) {
        if (kind == SelectionMatchKind.FALLBACK) {
            clear()
        }
    }

    /**
     * 本地引擎编辑保存成功后同步各槽位快照。
     *
     * 默认/快速/互聊A/B 槽位持久化的当前引擎若仍指向被编辑引擎的旧 identityKey(或同名),
     * 就地替换为编辑后的新引擎, 避免用户还要手动重选模型聊天才生效。
     * 不标记为用户主动选择: 这里只是跟随编辑刷新快照, 后续 reconcile 仍会按 identityKey 收敛。
     */
    fun onLocalEngineEdited(oldEngine: AiEngine, newEngine: AiEngine) {
        fun AiEngine.isEditedEngine(): Boolean {
            return identityKey() == oldEngine.identityKey() ||
                name.equals(oldEngine.name, ignoreCase = true)
        }

        if (_currentAIEngine.value.isEditedEngine()) {
            applyDefaultEngine(engine = newEngine, markUserSelection = false)
        }
        if (_fastAIEngine.value.isEditedEngine()) {
            applyFastEngine(engine = newEngine, markUserSelection = false)
        }
        if (_duelEngineA.value.isEditedEngine()) {
            applyDuelEngineA(engine = newEngine, markUserSelection = false)
        }
        if (_duelEngineB.value.isEditedEngine()) {
            applyDuelEngineB(engine = newEngine, markUserSelection = false)
        }
    }

    /**
     * 当某个端侧本地模型被删除时，联动检查全部 4 个工作槽位（默认 / 快速 / 互聊 A / 互聊 B）。
     * 凡指向该已删除本地模型的槽位均回退到对应兜底引擎，避免留下孤儿引用。
     */
    fun onLocalModelDeleted(
        modelName: String,
        defaultFallback: AiEngine = fallbackDefaultEngine,
        fastFallback: AiEngine = fallbackFastEngine,
    ): Boolean {
        fun AiEngine.matchesDeletedLocalModel(): Boolean {
            return requestProtocol == com.shifenmiao.model.ai.AiRequestProtocol.LOCAL_ON_DEVICE &&
                model.name.equals(modelName, ignoreCase = true)
        }

        var revertedAny = false
        if (_currentAIEngine.value.matchesDeletedLocalModel()) {
            applyDefaultEngine(engine = defaultFallback, markUserSelection = false)
            AiConfigVersionStorage.setHasUserSetDefault(false)
            revertedAny = true
        }
        if (_fastAIEngine.value.matchesDeletedLocalModel()) {
            applyFastEngine(engine = fastFallback, markUserSelection = false)
            AiConfigVersionStorage.setHasUserSetFast(false)
            revertedAny = true
        }
        if (_duelEngineA.value.matchesDeletedLocalModel()) {
            applyDuelEngineA(engine = defaultFallback, markUserSelection = false)
            AiConfigVersionStorage.setHasUserSetDuelA(false)
            revertedAny = true
        }
        if (_duelEngineB.value.matchesDeletedLocalModel()) {
            applyDuelEngineB(engine = fastFallback, markUserSelection = false)
            AiConfigVersionStorage.setHasUserSetDuelB(false)
            revertedAny = true
        }
        return revertedAny
    }

    private fun applyDefaultEngine(engine: AiEngine, markUserSelection: Boolean) {
        _currentAIEngine.value = engine
        _currentAIModel.value = engine.model
        AiConfigVersionStorage.saveDefaultEngine(engine)
        if (markUserSelection) {
            AiConfigVersionStorage.setHasUserSetDefault(true)
        }
    }

    private fun applyFastEngine(engine: AiEngine, markUserSelection: Boolean) {
        _fastAIEngine.value = engine
        _fastAIModel.value = engine.model
        AiConfigVersionStorage.saveFastEngine(engine)
        if (markUserSelection) {
            AiConfigVersionStorage.setHasUserSetFast(true)
        }
    }

    private fun applyDuelEngineA(engine: AiEngine, markUserSelection: Boolean) {
        _duelEngineA.value = engine
        AiConfigVersionStorage.saveDuelEngineA(engine)
        if (markUserSelection) {
            AiConfigVersionStorage.setHasUserSetDuelA(true)
        }
    }

    private fun applyDuelEngineB(engine: AiEngine, markUserSelection: Boolean) {
        _duelEngineB.value = engine
        AiConfigVersionStorage.saveDuelEngineB(engine)
        if (markUserSelection) {
            AiConfigVersionStorage.setHasUserSetDuelB(true)
        }
    }

    private fun persistSelections() {
        AiConfigVersionStorage.saveDefaultEngine(_currentAIEngine.value)
        AiConfigVersionStorage.saveFastEngine(_fastAIEngine.value)
        AiConfigVersionStorage.saveDuelEngineA(_duelEngineA.value)
        AiConfigVersionStorage.saveDuelEngineB(_duelEngineB.value)
    }

    /**
     * flavor 感知的槽位兜底引擎: Google 渠道下硬编码默认值(Mimo 等国内引擎)
     * 不在白名单内, getDefaultSlotConfig 会回落到白名单第一个引擎(如 openai),
     * 保证冷启动默认值与渠道可用目录一致。
     */
    private fun flavorFallbackEngine(slot: AiWorkingModelSlot): AiEngine {
        val engineName = AiEngineConfig.getDefaultSlotConfig(slot = slot).engineName
        return AiProvider.fromValue(engineName).takeUnless { it == AiProvider.Default }
            ?.let(AiEngine::builtInEngine) ?: AiEngine.defaultEngine()
    }

    private fun loadInitialEngine(
        hasUserSelection: Boolean,
        storedEngine: AiEngine?,
        fallbackEngine: AiEngine,
    ): AiEngine {
        if (!hasUserSelection) return fallbackEngine
        return storedEngine?.takeIf { engine -> isValidProviderName(engine.name) } ?: fallbackEngine
    }

    /** resolveSelection 的匹配方式: 用于区分用户主动选择 vs 静默兜底 */
    private enum class SelectionMatchKind {
        /** identityKey 精确命中: 同一引擎 */
        EXACT,

        /** 同名命中: 协议漂移/行重建, 用户意图仍成立 */
        SAME_NAME,

        /** 落到 preferredFallback: 用户引擎已消失, 纯兜底 */
        FALLBACK,

        /** 目录解析不出结果, 原样保留 current/兜底值 */
        NONE,
    }

    private data class SelectionResolution(
        val engine: AiEngine,
        val kind: SelectionMatchKind,
    )

    /**
     * 回落链: ① 精确 identityKey → ② 同名引擎(协议漂移/行重建, 如 cesh#OPENAI →
     * cesh#ANTHROPIC, 重新绑回这行而不是跳去兜底引擎) → ③ preferredFallback。
     * ②③ 都是静默兜底, 不算用户主动选择。
     *
     * 跨引擎兜底不携带外来模型: 仅当 current.model 确实属于目标引擎
     * (同一引擎, 或模型归属 engineName 匹配) 时才保留; 否则用目标引擎自己的模型 ——
     * 把外来模型名(如 deepseek-flash)贴到 MiMo 上会让聊天按 MiMo 代理 URL +
     * 外来模型名发请求直接 400, 且快照自锁。
     */
    private fun resolveSelection(
        current: AiEngine,
        availableEngines: List<AiEngine>,
        preferredFallback: AiEngine,
        hasUserSelection: Boolean,
    ): SelectionResolution {
        if (availableEngines.isEmpty()) {
            return SelectionResolution(
                engine = if (hasUserSelection) current else preferredFallback,
                kind = SelectionMatchKind.NONE,
            )
        }

        val exact = availableEngines.firstOrNull { it.identityKey() == current.identityKey() }
        val sameName = if (exact == null) {
            availableEngines.firstOrNull { it.name.equals(current.name, ignoreCase = true) }
        } else {
            null
        }
        val fallback = if (exact == null && sameName == null) {
            availableEngines.firstOrNull { it.identityKey() == preferredFallback.identityKey() }
        } else {
            null
        }

        val fromCatalog = exact ?: sameName ?: fallback
        if (fromCatalog == null) {
            return SelectionResolution(
                engine = if (hasUserSelection) current else preferredFallback,
                kind = SelectionMatchKind.NONE,
            )
        }
        val kind = when {
            exact != null -> SelectionMatchKind.EXACT
            sameName != null -> SelectionMatchKind.SAME_NAME
            else -> SelectionMatchKind.FALLBACK
        }

        val isSameEngine = fromCatalog.identityKey() == current.identityKey()
        val keepCurrentModel = hasUserSelection &&
            current.model.name.isNotBlank() &&
            (
                isSameEngine ||
                    // 同名引擎内用户选过的模型(模型行按 engineName 归属, 协议变了归属不变)
                    current.model.engineName.equals(fromCatalog.name, ignoreCase = true)
                )

        val engine = if (keepCurrentModel) {
            fromCatalog.copy(model = current.model)
        } else {
            fromCatalog
        }
        return SelectionResolution(engine = engine, kind = kind)
    }


    private fun isValidProviderName(name: String): Boolean {
        return name.isNotBlank()
    }

    private fun isConfiguredEngineName(engineName: String, remoteConfig: RemoteConfig): Boolean {
        val configuredEngineNames = AiEngineConfig.getDefaultEngines(remoteConfig.defaultEngines)
            .map(String::lowercase)
            .toSet()
        return configuredEngineNames.isEmpty() || configuredEngineNames.contains(engineName.lowercase())
    }

    private fun fallbackForSlot(engineName: String, fallback: AiEngine): AiEngine {
        val provider = AiProvider.fromValue(engineName)
        return provider.takeUnless { it == AiProvider.Default }
            ?.let(AiEngine::builtInEngine)
            ?: fallback
    }
}
