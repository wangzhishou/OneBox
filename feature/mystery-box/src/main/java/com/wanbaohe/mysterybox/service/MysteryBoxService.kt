package com.wanbaohe.mysterybox.service

import android.content.Context
import com.shifenmiao.common.handle.ItemScreenResolver
import com.shifenmiao.common.utils.BaseUtils
import com.shifenmiao.database.AppDatabase
import com.shifenmiao.interfaces.singleton.AppContext
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.user.Login
import com.shifenmiao.network.api.ApiService
import com.shifenmiao.network.utils.NetworkUtils
import com.shifenmiao.storage.RemoteConfigStorage
import com.shifenmiao.storage.TokenStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.model.points.MysteryBoxClaimRequest
import com.wanbaohe.core.model.points.MysteryBoxClaimResponse
import com.wanbaohe.core.model.points.MysteryBoxDrawRequest
import com.wanbaohe.core.model.points.MysteryBoxDrawResponse
import com.wanbaohe.core.model.points.MysteryBoxStatusResponse
import com.wanbaohe.core.model.user.RefreshUserEvent
import com.wanbaohe.core.ui.utils.navigation.Screen
import com.wanbaohe.mysterybox.component.MysteryBoxDiscoveredItem
import com.wanbaohe.mysterybox.component.MysteryBoxToolCandidate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MysteryBoxService @Inject constructor(
    private val database: AppDatabase,
    private val apiService: ApiService,
    private val dispatchers: DispatchersHolder,
) {
    private val secureRandom = SecureRandom()
    private val prefs by lazy {
        AppContext.getContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun observeToolCandidates(): Flow<List<MysteryBoxToolCandidate>> =
        database.itemEntityDao()
            .observeHomeCatalog(ListItemType.NORMAL.id)
            .distinctUntilChanged()
            .map { rows ->
                val seenKeys = HashSet<String>(rows.size)
                buildList {
                    for (row in rows) {
                        val item = row.item
                        if (!BaseUtils.isShowByIdString(item.miniProgramId) ||
                            BaseUtils.isHiddenId(item.id)
                        ) {
                            continue
                        }
                        if (item.miniProgramId == Screen.MysteryBox.id.toString()) {
                            continue
                        }
                        val resolved = ItemScreenResolver.resolveForOpen(row)
                        val screen = resolved.screen ?: continue
                        if (screen == Screen.MysteryBox) continue

                        val key = item.miniProgramId.ifBlank { "item_${item.id}" }
                        if (!seenKeys.add(key)) continue

                        add(
                            MysteryBoxToolCandidate(
                                itemId = item.id,
                                toolKey = key,
                                title = item.title,
                                description = item.description,
                                iconKey = item.iconName.orEmpty().ifBlank { screen.routeKey },
                                categoryName = row.categories.firstOrNull()?.name.orEmpty(),
                                targetScreen = screen,
                            )
                        )
                    }
                }
            }
            .flowOn(dispatchers.defaultDispatcher)

    /**
     * Weighted random tool picker:
     * - Strongly favors tools the user has NOT discovered yet (4x weight).
     * - Avoids picking the exact same tool twice in a row when alternatives exist.
     */
    fun pickNextTool(
        candidates: List<MysteryBoxToolCandidate>,
        discoveredKeys: Set<String>,
        lastToolKey: String?,
    ): MysteryBoxToolCandidate? {
        if (candidates.isEmpty()) return null
        val pool = if (candidates.size > 1 && !lastToolKey.isNullOrBlank()) {
            candidates.filterNot { it.toolKey == lastToolKey }.ifEmpty { candidates }
        } else {
            candidates
        }
        var totalWeight = 0
        val weights = IntArray(pool.size) { index ->
            val w = if (pool[index].toolKey in discoveredKeys) 1 else 4
            totalWeight += w
            w
        }
        if (totalWeight <= 0) return pool.first()
        var roll = secureRandom.nextInt(totalWeight)
        for (i in pool.indices) {
            roll -= weights[i]
            if (roll < 0) return pool[i]
        }
        return pool.last()
    }

    suspend fun fetchStatus(): Result<MysteryBoxStatusResponse> = withContext(dispatchers.ioDispatcher) {
        if (!TokenStorage.isLogin()) {
            val remote = RemoteConfigStorage.getRemoteConfig().mysteryBox
            return@withContext Result.success(
                MysteryBoxStatusResponse(
                    enabled = remote?.enabled != false,
                    dailyLimit = remote?.dailyLimit ?: DEFAULT_DAILY_LIMIT,
                    usedToday = 0,
                    remainingCount = remote?.dailyLimit ?: DEFAULT_DAILY_LIMIT,
                    cooldownSec = DEFAULT_COOLDOWN_SEC,
                    nextAvailableAt = 0L,
                    minClaimDelaySec = DEFAULT_MIN_CLAIM_DELAY_SEC,
                    maxPoints = remote?.maxPoints ?: DEFAULT_MAX_POINTS,
                )
            )
        }
        var networkError: String? = null
        val response = NetworkUtils.safeApiCall(
            onError = { networkError = it },
            apiCall = { apiService.getMysteryBoxStatus() },
        )
        if (response == null) {
            return@withContext Result.failure(IllegalStateException(networkError.orEmpty()))
        }
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) {
                return@withContext Result.success(body)
            }
        }
        val err = NetworkUtils.parseErrorResponse(response)
        Result.failure(MysteryBoxApiException(err.message, err.code, err.statusCode))
    }

    suspend fun draw(toolKey: String): Result<MysteryBoxDrawResponse> = withContext(dispatchers.ioDispatcher) {
        var networkError: String? = null
        val response = NetworkUtils.safeApiCall(
            onError = { networkError = it },
            apiCall = { apiService.drawMysteryBox(MysteryBoxDrawRequest(toolKey = toolKey)) },
        )
        if (response == null) {
            return@withContext Result.failure(IllegalStateException(networkError.orEmpty()))
        }
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) {
                return@withContext Result.success(body)
            }
        }
        val err = NetworkUtils.parseErrorResponse(response)
        Result.failure(MysteryBoxApiException(err.message, err.code, err.statusCode))
    }

    suspend fun claim(
        drawToken: String,
        toolKey: String,
    ): Result<MysteryBoxClaimResponse> = withContext(dispatchers.ioDispatcher) {
        var networkError: String? = null
        val response = NetworkUtils.safeApiCall(
            onError = { networkError = it },
            apiCall = {
                apiService.claimMysteryBox(
                    MysteryBoxClaimRequest(
                        drawToken = drawToken,
                        toolKey = toolKey,
                    )
                )
            },
        )
        if (response == null) {
            return@withContext Result.failure(IllegalStateException(networkError.orEmpty()))
        }
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) {
                syncRefreshedLogin(body)
                return@withContext Result.success(body)
            }
        }
        val err = NetworkUtils.parseErrorResponse(response)
        Result.failure(MysteryBoxApiException(err.message, err.code, err.statusCode))
    }

    private fun syncRefreshedLogin(claimResponse: MysteryBoxClaimResponse) {
        val currentLogin = TokenStorage.getLoginInfo()
        val updatedJwt = claimResponse.jwt?.takeIf { it.isNotBlank() } ?: currentLogin?.jwt
        val updatedUser = claimResponse.user ?: currentLogin?.user
        if (!updatedJwt.isNullOrBlank() && updatedUser != null) {
            TokenStorage.saveTokenToLocalStorage(Login(jwt = updatedJwt, user = updatedUser))
        }
        AppEventBus.emit(RefreshUserEvent())
    }

    fun isSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, true)

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
    }

    fun loadDiscoveredItems(): List<MysteryBoxDiscoveredItem> {
        val raw = prefs.getString(KEY_DISCOVERED_ITEMS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            AppJson.decodeFromString<List<StoredDiscoveredItem>>(raw).map { it.toModel() }
        }.getOrDefault(emptyList())
    }

    fun recordDiscoveredItem(
        tool: MysteryBoxToolCandidate,
        rewardPoints: Int,
    ): List<MysteryBoxDiscoveredItem> {
        val existing = loadDiscoveredItems().toMutableList()
        val idx = existing.indexOfFirst { it.toolKey == tool.toolKey }
        val updatedItem = MysteryBoxDiscoveredItem(
            toolKey = tool.toolKey,
            title = tool.title,
            description = tool.description,
            iconKey = tool.iconKey,
            categoryName = tool.categoryName,
            discoveredAtMillis = System.currentTimeMillis(),
            rewardPoints = maxOf(rewardPoints, existing.getOrNull(idx)?.rewardPoints ?: 0),
        )
        if (idx >= 0) {
            existing.removeAt(idx)
        }
        existing.add(0, updatedItem)
        val trimmed = existing.take(MAX_DISCOVERED_ITEMS)
        runCatching {
            val payload = AppJson.encodeToString(trimmed.map(StoredDiscoveredItem::fromModel))
            prefs.edit().putString(KEY_DISCOVERED_ITEMS, payload).apply()
        }
        return trimmed
    }

    @Serializable
    private data class StoredDiscoveredItem(
        val toolKey: String,
        val title: String,
        val description: String = "",
        val iconKey: String = "",
        val categoryName: String = "",
        val discoveredAtMillis: Long = 0L,
        val rewardPoints: Int = 0,
    ) {
        fun toModel() = MysteryBoxDiscoveredItem(
            toolKey = toolKey,
            title = title,
            description = description,
            iconKey = iconKey,
            categoryName = categoryName,
            discoveredAtMillis = discoveredAtMillis,
            rewardPoints = rewardPoints,
        )

        companion object {
            fun fromModel(item: MysteryBoxDiscoveredItem) = StoredDiscoveredItem(
                toolKey = item.toolKey,
                title = item.title,
                description = item.description,
                iconKey = item.iconKey,
                categoryName = item.categoryName,
                discoveredAtMillis = item.discoveredAtMillis,
                rewardPoints = item.rewardPoints,
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "mystery_box_prefs"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_DISCOVERED_ITEMS = "discovered_items_v1"
        private const val MAX_DISCOVERED_ITEMS = 120
        const val DEFAULT_DAILY_LIMIT = 3
        const val DEFAULT_COOLDOWN_SEC = 30
        const val DEFAULT_MIN_CLAIM_DELAY_SEC = 2
        const val DEFAULT_MAX_POINTS = 100
    }
}

class MysteryBoxApiException(
    override val message: String,
    val code: String = "",
    val statusCode: Int = 0,
) : RuntimeException(message)
