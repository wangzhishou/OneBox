package com.wanbaohe.express.service

import com.wanbaohe.core.ui.utils.navigation.ScreenExpress
import android.content.Context
import com.shifenmiao.database.activity.repository.ActivityLogRepository
import com.shifenmiao.model.ModelProvider.AppJson
import com.shifenmiao.model.activity.ActivityCategory
import com.shifenmiao.model.activity.ActivityLogEntry
import com.shifenmiao.storage.TokenStorage
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.database.express.entity.ExpressHistoryEntity
import com.wanbaohe.database.express.entity.ExpressHistorySummary
import com.wanbaohe.database.express.repo.ExpressHistoryRepository
import com.wanbaohe.express.R
import com.wanbaohe.express.data.remote.ExpressPredictedDto
import com.wanbaohe.express.data.remote.ExpressQueryDto
import com.wanbaohe.express.data.remote.ExpressRemoteDataSource
import com.wanbaohe.express.data.remote.ExpressTraceDto
import com.wanbaohe.express.data.remote.RemoteCallResult
import com.wanbaohe.express.model.ExpressCandidate
import com.wanbaohe.express.model.ExpressConfig
import com.wanbaohe.express.model.ExpressErrorCode
import com.wanbaohe.express.model.ExpressHistoryDetailItem
import com.wanbaohe.express.model.ExpressHistoryFilter
import com.wanbaohe.express.model.ExpressHistorySummaryItem
import com.wanbaohe.express.model.ExpressPredictedItem
import com.wanbaohe.express.model.ExpressQueryRequest
import com.wanbaohe.express.model.ExpressQueryResult
import com.wanbaohe.express.model.ExpressStatusMapper
import com.wanbaohe.express.model.ExpressTraceItem
import com.wanbaohe.express.model.ExpressCarrierCatalog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

interface ExpressService {
    suspend fun getConfig(forceRefresh: Boolean = false): ExpressConfig
    fun observeSummaries(): Flow<List<ExpressHistorySummaryItem>>
    fun observeDetail(id: String): Flow<ExpressHistoryDetailItem?>

    suspend fun query(request: ExpressQueryRequest): ExpressQueryResult

    /** 本地规则候选，零网络零积分，供输入联想 */
    fun suggestLocal(num: String): List<ExpressCandidate>

    /** 服务端智能识别（不消耗积分）；失败返回空列表 */
    suspend fun recognizeRemote(num: String): List<ExpressCandidate>

    suspend fun setPinned(id: String, pinned: Boolean)
    suspend fun updateAlias(id: String, alias: String?)
    suspend fun deleteHistory(id: String)
    suspend fun clearHistory()

    suspend fun undoClearHistory(): Boolean

    /** Agent 本地历史检索（不联网、不扣积分） */
    suspend fun findLocalHistory(
        filter: ExpressHistoryFilter = ExpressHistoryFilter.ALL,
        keyword: String? = null,
        limit: Int = 10,
    ): List<ExpressHistorySummaryItem>

    companion object {
        const val SOURCE_POINTS = "express_query"
        const val QUERY_COOLDOWN_SECONDS: Int = 20

        fun detailDeeplink(id: String): String =
            "onebox://screen/express?historyId=" + URLEncoder.encode(id, StandardCharsets.UTF_8.name())

        const val HOME_DEEPLINK: String = "onebox://screen/express"
    }
}

@Singleton
class DefaultExpressService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val remote: ExpressRemoteDataSource,
    private val repository: ExpressHistoryRepository,
    private val activityLogRepository: ActivityLogRepository,
    dispatchersHolder: DispatchersHolder,
) : ExpressService {

    private val ioDispatcher = dispatchersHolder.ioDispatcher
    private val defaultDispatcher = dispatchersHolder.defaultDispatcher
    private val json: Json = AppJson

    private val queryMutex = Mutex()
    private val lastAttemptAt = HashMap<String, Long>()
    @Volatile private var cachedConfig: ExpressConfig? = null
    @Volatile private var remoteAutoAvailable: Boolean = true
    private var lastClearedBackup: List<ExpressHistoryEntity>? = null

    override suspend fun getConfig(forceRefresh: Boolean): ExpressConfig {
        val cached = cachedConfig
        if (!forceRefresh && cached != null) return cached
        return when (val res = remote.fetchConfig()) {
            is RemoteCallResult.Ok -> {
                cachedConfig = res.value
                res.value
            }
            is RemoteCallResult.Err -> cached ?: ExpressConfig()
        }
    }

    override fun observeSummaries(): Flow<List<ExpressHistorySummaryItem>> =
        repository.observeSummaries()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeDetail(id: String): Flow<ExpressHistoryDetailItem?> =
        repository.observeById(id)
            .map { entity -> entity?.toDomain() }
            .flowOn(defaultDispatcher)

    override fun suggestLocal(num: String): List<ExpressCandidate> =
        ExpressCarrierCatalog.localPrefixCandidates(num)

    override suspend fun recognizeRemote(num: String): List<ExpressCandidate> {
        val clean = cleanNum(num)
        if (clean.length !in 6..40 || !TokenStorage.isLogin() || !remoteAutoAvailable) return emptyList()
        return when (val res = remote.autoDetect(clean)) {
            is RemoteCallResult.Ok -> {
                val (list, available) = res.value
                if (!available) remoteAutoAvailable = false
                list.map { ExpressCandidate(com = it.com, name = it.name) }
            }
            is RemoteCallResult.Err -> {
                if (res.code == ExpressErrorCode.SERVICE_UNAVAILABLE ||
                    res.code == ExpressErrorCode.UPSTREAM_ERROR ||
                    res.code == ExpressErrorCode.LOGIN_REQUIRED
                ) {
                    remoteAutoAvailable = false
                }
                emptyList()
            }
        }
    }

    override suspend fun query(request: ExpressQueryRequest): ExpressQueryResult {
        val cleanNum = cleanNum(request.num)
        if (!cleanNum.matches(Regex("^[A-Za-z0-9]{6,40}$"))) {
            return ExpressQueryResult.Failure(ExpressErrorCode.INVALID_NUMBER)
        }
        val phoneDigits = request.phone.orEmpty().filter { it.isDigit() }
        if (phoneDigits.isNotEmpty() && phoneDigits.length !in 4..15) {
            return ExpressQueryResult.Failure(ExpressErrorCode.PHONE_REQUIRED)
        }

        val resolvedCom = resolveCarrier(cleanNum, request.com)
            ?: return ExpressQueryResult.Failure(ExpressErrorCode.CARRIER_REQUIRED)
        val phoneParam = phoneDigits.ifBlank { null }

        if (phoneParam.isNullOrBlank() && ExpressCarrierCatalog.needsPhone(resolvedCom)) {
            return ExpressQueryResult.Failure(ExpressErrorCode.PHONE_REQUIRED)
        }

        if (!TokenStorage.isLogin()) {
            return ExpressQueryResult.Failure(ExpressErrorCode.LOGIN_REQUIRED)
        }
        if (!TokenStorage.isVerified()) {
            return ExpressQueryResult.Failure(ExpressErrorCode.CONTACT_VERIFICATION)
        }

        val config = getConfig()
        if (!config.enabled) {
            return ExpressQueryResult.Failure(ExpressErrorCode.FEATURE_DISABLED)
        }
        val cost = config.queryPointsCost.coerceAtLeast(0)
        if (cost > 0 && !TokenStorage.canConsumePoints(cost)) {
            return ExpressQueryResult.Failure(ExpressErrorCode.INSUFFICIENT_POINTS, requiredPoints = cost)
        }

        val cooldownKey = "$resolvedCom:$cleanNum"
        val nowBefore = System.currentTimeMillis()
        val lastAttempt = synchronized(lastAttemptAt) { lastAttemptAt[cooldownKey] ?: 0L }
        if (nowBefore - lastAttempt < QUERY_COOLDOWN_MS) {
            val remainSec = ((QUERY_COOLDOWN_MS - (nowBefore - lastAttempt)) / 1000L).toInt().coerceAtLeast(1)
            return ExpressQueryResult.Failure(ExpressErrorCode.COOLDOWN, cooldownSeconds = remainSec)
        }

        return queryMutex.withLock {
            val nowLocked = System.currentTimeMillis()
            val prev = synchronized(lastAttemptAt) { lastAttemptAt[cooldownKey] ?: 0L }
            if (nowLocked - prev < QUERY_COOLDOWN_MS) {
                val remainSec = ((QUERY_COOLDOWN_MS - (nowLocked - prev)) / 1000L).toInt().coerceAtLeast(1)
                return@withLock ExpressQueryResult.Failure(ExpressErrorCode.COOLDOWN, cooldownSeconds = remainSec)
            }
            synchronized(lastAttemptAt) { lastAttemptAt[cooldownKey] = nowLocked }

            val lang = if (java.util.Locale.getDefault().language == "zh") "zh" else "en"
            val body = com.wanbaohe.express.data.remote.ExpressQueryRequest(
                com = resolvedCom,
                num = cleanNum,
                phone = phoneParam,
                to = request.to?.trim()?.takeIf { it.isNotEmpty() },
                withEta = request.withEta && !request.to.isNullOrBlank(),
                lang = lang,
            )
            when (val res = remote.query(body)) {
                is RemoteCallResult.Ok -> {
                    val dto = res.value
                    val id = "$resolvedCom:$cleanNum"
                    val now = System.currentTimeMillis()
                    val entity = buildEntity(dto, id, resolvedCom, cleanNum, phoneParam, now)
                    try {
                        repository.saveSuccessSnapshot(entity)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Exception) {
                        return@withLock ExpressQueryResult.Failure(ExpressErrorCode.UNKNOWN)
                    }

                    val balance = dto.pointsBalance
                    if (balance != null) {
                        TokenStorage.getLoginInfo()?.let { login ->
                            TokenStorage.saveTokenToLocalStorage(
                                login.copy(user = login.user.copy(points = balance))
                            )
                        }
                    }
                    recordQueryActivity(entity, dto.pointsCharged)
                    ExpressQueryResult.Success(
                        id = id,
                        detail = entity.toDomain(),
                        pointsCharged = dto.pointsCharged,
                        pointsBalance = balance,
                        fromCache = dto.fromCache,
                    )
                }
                is RemoteCallResult.Err -> {
                    if (res.code == ExpressErrorCode.INSUFFICIENT_POINTS && cost > 0) {
                        // 服务端余额与本地缓存存在偏差时，触发一次用户信息刷新交由全局同步
                        TokenStorage.getLoginInfo()?.let {
                            runCatching { com.shifenmiao.model.event.AppEventBus.emit(com.wanbaohe.core.model.user.RefreshUserEvent()) }
                        }
                    }
                    if (repository.getById(id = "$resolvedCom:$cleanNum") != null) {
                        runCatching { repository.recordError("$resolvedCom:$cleanNum", res.code.name, nowLocked) }
                    }
                    ExpressQueryResult.Failure(code = res.code, requiredPoints = cost)
                }
            }
        }
    }

    private suspend fun resolveCarrier(cleanNum: String, preferredCom: String?): String? {
        val cleanPreferred = preferredCom?.trim()?.lowercase().orEmpty()
        if (cleanPreferred.matches(Regex("^[a-z0-9]{2,20}$"))) return cleanPreferred

        val local = ExpressCarrierCatalog.localPrefixCandidates(cleanNum)
        if (ExpressCarrierCatalog.isConfidentLetterPrefix(cleanNum) && local.isNotEmpty()) {
            return local.first().com
        }
        val remoteCandidates = recognizeRemote(cleanNum)
        if (remoteCandidates.isNotEmpty()) return remoteCandidates.first().com
        return local.firstOrNull()?.com
    }

    private fun buildEntity(
        dto: ExpressQueryDto,
        id: String,
        resolvedCom: String,
        cleanNum: String,
        phoneParam: String?,
        now: Long,
    ): ExpressHistoryEntity {
        val traces = dto.traces.take(MAX_TRACES_PER_PARCEL).map { it.toDomain() }
        val predicted = dto.predictedRoute.map { it.toDomain() }
        val latest = traces.firstOrNull()
        val courier = dto.courierInfo
        val courierName = courier?.deliveryManName?.takeIf { it.isNotBlank() }
            ?: courier?.pickupManName?.takeIf { it.isNotBlank() }
        val courierPhone = courier?.deliveryManPhone?.takeIf { it.isNotBlank() }
            ?: courier?.pickupManPhone?.takeIf { it.isNotBlank() }

        return ExpressHistoryEntity(
            id = id,
            com = resolvedCom,
            num = cleanNum,
            phoneLast4 = phoneParam?.takeLast(4),
            state = dto.state.ifBlank { "0" },
            statusCode = latest?.statusCode?.ifBlank { null },
            isCheck = dto.isCheck || dto.state == "3",
            latestContext = latest?.context.orEmpty(),
            latestTime = latest?.let { it.ftime.ifBlank { it.time } }.orEmpty(),
            fromName = dto.routeInfo?.from?.name?.ifBlank { null },
            curName = dto.routeInfo?.cur?.name?.ifBlank { null },
            toName = dto.routeInfo?.to?.name?.ifBlank { null },
            location = dto.location,
            etaText = dto.arrivalTime.takeIf { it.isNotBlank() },
            courierName = courierName,
            courierPhone = courierPhone,
            isLoop = dto.isLoop,
            tracesJson = json.encodeToString(traces),
            predictedJson = json.encodeToString(predicted),
            lastQueriedAt = now,
            lastSuccessAt = now,
            createdAt = now,
        )
    }

    private suspend fun recordQueryActivity(entity: ExpressHistoryEntity, charged: Int) {
        runCatching {
            activityLogRepository.record(
                ActivityLogEntry(
                    category = ActivityCategory.OTHER,
                    appTitle = context.getString(R.string.express_title),
                    title = "${carrierDisplayName(entity.com, entity.courierName)} ${entity.num}",
                    description = entity.latestContext.ifBlank {
                        context.getString(ExpressStatusMapper.labelRes(entity.state, entity.statusCode, entity.isCheck))
                    },
                    screenRoute = ScreenExpress.SCREEN_ID.toString(),
                    payload = JSONObject().put("expressId", entity.id).toString(),
                    dedupKey = "express:${entity.id}",
                )
            )
        }
    }

    override suspend fun setPinned(id: String, pinned: Boolean) = repository.setPinned(id, pinned)

    override suspend fun updateAlias(id: String, alias: String?) = repository.setAlias(id, alias)

    override suspend fun deleteHistory(id: String) = repository.deleteById(id)

    override suspend fun clearHistory() {
        val backup = repository.getAllEntities()
        repository.clearAll()
        lastClearedBackup = backup
    }

    override suspend fun undoClearHistory(): Boolean {
        val backup = lastClearedBackup ?: return false
        lastClearedBackup = null
        repository.restoreEntities(backup)
        return true
    }

    override suspend fun findLocalHistory(
        filter: ExpressHistoryFilter,
        keyword: String?,
        limit: Int,
    ): List<ExpressHistorySummaryItem> {
        val kw = keyword?.trim().orEmpty().lowercase()
        return repository.observeSummaries().first()
            .map { it.toDomain() }
            .filter { ExpressStatusMapper.matchesFilter(it, filter) }
            .filter { item ->
                kw.isEmpty() ||
                    item.num.lowercase().contains(kw) ||
                    item.com.contains(kw) ||
                    item.alias.orEmpty().lowercase().contains(kw) ||
                    carrierDisplayName(item.com, null).lowercase().contains(kw)
            }
            .take(limit.coerceIn(1, 20))
    }

    private fun carrierDisplayName(com: String, fallback: String?): String {
        val info = ExpressCarrierCatalog.byCode(com)
        return when {
            info != null -> context.getString(info.nameRes)
            !fallback.isNullOrBlank() -> fallback
            else -> com.uppercase()
        }
    }

    private fun cleanNum(num: String): String = num.trim().replace(Regex("[\\s-]"), "")

    private fun ExpressHistorySummary.toDomain() = ExpressHistorySummaryItem(
        id = id,
        com = com,
        num = num,
        phoneLast4 = phoneLast4,
        alias = alias,
        isPinned = isPinned,
        state = state,
        statusCode = statusCode,
        isCheck = isCheck,
        latestContext = latestContext,
        latestTime = latestTime,
        curName = curName,
        lastSuccessAt = lastSuccessAt,
        lastErrorCode = lastErrorCode,
    )

    private fun ExpressHistoryEntity.toDomain(): ExpressHistoryDetailItem {
        val traces = runCatching {
            json.decodeFromString<List<ExpressTraceItem>>(tracesJson)
        }.getOrDefault(emptyList())
        val predicted = runCatching {
            json.decodeFromString<List<ExpressPredictedItem>>(predictedJson)
        }.getOrDefault(emptyList())
        return ExpressHistoryDetailItem(
            id = id,
            com = com,
            num = num,
            phoneLast4 = phoneLast4,
            alias = alias,
            isPinned = isPinned,
            state = state,
            statusCode = statusCode ?: traces.firstOrNull()?.statusCode,
            isCheck = isCheck,
            isLoop = isLoop,
            latestContext = latestContext,
            latestTime = latestTime,
            fromName = fromName,
            curName = curName,
            toName = toName,
            location = location,
            etaText = etaText,
            courierName = courierName,
            courierPhone = courierPhone,
            traces = traces,
            predictedRoute = predicted,
            lastSuccessAt = lastSuccessAt,
            lastErrorCode = lastErrorCode,
        )
    }

    private fun ExpressTraceDto.toDomain() = ExpressTraceItem(
        time = time,
        ftime = ftime,
        context = context,
        status = status,
        statusCode = statusCode,
        areaName = areaName,
        location = location,
    )

    private fun ExpressPredictedDto.toDomain() = ExpressPredictedItem(
        arriveTime = arriveTime,
        leaveTime = leaveTime,
        province = province,
        city = city,
        district = district,
        name = name,
        state = state,
        type = type,
    )

    private companion object {
        const val QUERY_COOLDOWN_MS = ExpressService.QUERY_COOLDOWN_SECONDS * 1000L
        const val MAX_TRACES_PER_PARCEL = 100
    }
}
