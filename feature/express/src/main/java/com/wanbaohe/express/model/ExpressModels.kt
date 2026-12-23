package com.wanbaohe.express.model

import androidx.annotation.StringRes
import kotlinx.serialization.Serializable
import com.wanbaohe.express.R

data class ExpressRouteParams(
    val num: String? = null,
    val com: String? = null,
    val historyId: String? = null,
)

data class ExpressConfig(
    val enabled: Boolean = true,
    val queryPointsCost: Int = DEFAULT_QUERY_POINTS,
) {
    companion object {
        const val DEFAULT_QUERY_POINTS = 50
    }
}

data class CarrierInfo(
    val code: String,
    @StringRes val nameRes: Int,
    val shortLabel: String,
    val aliases: List<String> = emptyList(),
    val needsPhone: Boolean = false,
)

data class ExpressCandidate(
    val com: String,
    val name: String? = null,
)

@Serializable
data class ExpressPlaceInfo(
    val number: String = "",
    val name: String = "",
)

@Serializable
data class ExpressRoutePath(
    val from: ExpressPlaceInfo? = null,
    val cur: ExpressPlaceInfo? = null,
    val to: ExpressPlaceInfo? = null,
)

@Serializable
data class ExpressTraceItem(
    val time: String = "",
    val ftime: String = "",
    val context: String = "",
    val status: String = "",
    val statusCode: String = "",
    val areaName: String = "",
    val location: String = "",
)

@Serializable
data class ExpressPredictedItem(
    val arriveTime: String = "",
    val leaveTime: String = "",
    val province: String = "",
    val city: String = "",
    val district: String = "",
    val name: String = "",
    val state: String = "",
    val type: String = "",
)

data class ExpressHistorySummaryItem(
    val id: String,
    val com: String,
    val num: String,
    val phoneLast4: String?,
    val alias: String?,
    val isPinned: Boolean,
    val state: String,
    val statusCode: String?,
    val isCheck: Boolean,
    val latestContext: String,
    val latestTime: String,
    val curName: String?,
    val lastSuccessAt: Long,
    val lastErrorCode: String?,
)

data class ExpressHistoryDetailItem(
    val id: String,
    val com: String,
    val num: String,
    val phoneLast4: String?,
    val alias: String?,
    val isPinned: Boolean,
    val state: String,
    val statusCode: String?,
    val isCheck: Boolean,
    val isLoop: Boolean,
    val latestContext: String,
    val latestTime: String,
    val fromName: String?,
    val curName: String?,
    val toName: String?,
    val location: String,
    val etaText: String?,
    val courierName: String?,
    val courierPhone: String?,
    val traces: List<ExpressTraceItem>,
    val predictedRoute: List<ExpressPredictedItem>,
    val lastSuccessAt: Long,
    val lastErrorCode: String?,
) {
    val latestTraceStatusCode: String?
        get() = traces.firstOrNull()?.statusCode?.ifBlank { statusCode } ?: statusCode
}

data class ExpressQueryRequest(
    val num: String,
    val com: String? = null,
    val phone: String? = null,
    val to: String? = null,
    val withEta: Boolean = false,
)

enum class ExpressErrorCode {
    INVALID_NUMBER,
    INVALID_PARAMS,
    PHONE_REQUIRED,
    CARRIER_REQUIRED,
    UNSUPPORTED_COM,
    NO_RESULT,
    RATE_LIMITED,
    FEATURE_DISABLED,
    SERVICE_UNAVAILABLE,
    UPSTREAM_TIMEOUT,
    UPSTREAM_ERROR,
    NETWORK,
    LOGIN_REQUIRED,
    CONTACT_VERIFICATION,
    INSUFFICIENT_POINTS,
    COOLDOWN,
    UNKNOWN,
}

sealed interface ExpressQueryResult {
    data class Success(
        val id: String,
        val detail: ExpressHistoryDetailItem,
        val pointsCharged: Int,
        val pointsBalance: Int?,
        val fromCache: Boolean,
    ) : ExpressQueryResult

    data class Failure(
        val code: ExpressErrorCode,
        val requiredPoints: Int = 0,
        val cooldownSeconds: Int = 0,
    ) : ExpressQueryResult
}

enum class ExpressStatusGroup {
    ACTIVE,
    EXCEPTION,
    SIGNED,
}

enum class ExpressHistoryFilter {
    ALL,
    ACTIVE,
    EXCEPTION,
    SIGNED,
}

object ExpressStatusMapper {

    private val exceptionStatusCodes = setOf(
        "201", "202", "203", "204", "205", "206", "207", "208", "209", "210", "14",
    )

    fun groupOf(state: String, statusCode: String?, isCheck: Boolean): ExpressStatusGroup {
        val sc = statusCode.orEmpty()
        return when {
            isCheck || state == "3" -> ExpressStatusGroup.SIGNED
            state == "2" || state == "4" || state == "6" ||
                state == "13" || sc in exceptionStatusCodes -> ExpressStatusGroup.EXCEPTION
            else -> ExpressStatusGroup.ACTIVE
        }
    }

    fun matchesFilter(item: ExpressHistorySummaryItem, filter: ExpressHistoryFilter): Boolean = when (filter) {
        ExpressHistoryFilter.ALL -> true
        ExpressHistoryFilter.ACTIVE -> groupOf(item.state, item.statusCode, item.isCheck) == ExpressStatusGroup.ACTIVE
        ExpressHistoryFilter.EXCEPTION -> groupOf(item.state, item.statusCode, item.isCheck) == ExpressStatusGroup.EXCEPTION
        ExpressHistoryFilter.SIGNED -> groupOf(item.state, item.statusCode, item.isCheck) == ExpressStatusGroup.SIGNED
    }

    @StringRes
    fun labelRes(state: String, statusCode: String?, isCheck: Boolean): Int = when {
        statusCode == "501" && isCheck -> R.string.express_status_signed_cabinet
        isCheck || state == "3" -> when (statusCode) {
            "303" -> R.string.express_status_signed_proxy
            "304" -> R.string.express_status_signed_cabinet
            else -> R.string.express_status_signed
        }
        statusCode == "501" -> R.string.express_status_station
        statusCode == "101" -> R.string.express_status_ordered
        statusCode == "102" -> R.string.express_status_waiting_pickup
        state == "5" -> R.string.express_status_delivering
        state == "1" -> R.string.express_status_picked_up
        state == "2" -> R.string.express_status_problem
        state == "6" -> R.string.express_status_returning
        state == "4" -> R.string.express_status_returned
        state == "7" -> R.string.express_status_redirect
        state == "8" -> R.string.express_status_customs
        state == "10" -> R.string.express_status_customs_pending
        state == "11" -> R.string.express_status_customs
        state == "12" -> R.string.express_status_customs_done
        state == "13" -> R.string.express_status_customs_problem
        else -> R.string.express_status_in_transit
    }

    /** 三阶段里程碑索引: 0=揽收, 1=运输/清关, 2=派送/签收; 返回当前所处索引 */
    fun currentStage(state: String, statusCode: String?, isCheck: Boolean): Int {
        if (isCheck || state == "3" || state == "5" || statusCode == "501") return 2
        if (state == "1" || statusCode == "101" || statusCode == "102") return 0
        return 1
    }
}

fun shortRegionName(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return raw.split(',', '，').map { it.trim() }.lastOrNull { it.isNotEmpty() } ?: raw.trim()
}

fun formatGroupNumber(num: String): String =
    if (num.isNotEmpty() && num.all { it.isDigit() }) num.chunked(4).joinToString(" ") else num

fun extractTrackingCandidates(text: String): List<String> {
    val pattern = Regex("[A-Za-z]{0,4}[A-Za-z0-9]{5,39}")
    return pattern.findAll(text)
        .map { it.value.replace("-", "") }
        .filter { token ->
            val clean = token.filter { it.isLetterOrDigit() }
            clean.length in 6..40 && clean.any { it.isDigit() }
        }
        .distinct()
        .take(5)
        .toList()
}

object ExpressCarrierCatalog {

    val common: List<CarrierInfo> = listOf(
        CarrierInfo("shunfeng", R.string.carrier_shunfeng, "SF", listOf("sf", "顺丰"), needsPhone = true),
        CarrierInfo("yuantong", R.string.carrier_yuantong, "YT", listOf("yt", "圆通", "yto")),
        CarrierInfo("zhongtong", R.string.carrier_zhongtong, "ZTO", listOf("zto", "中通"), needsPhone = true),
        CarrierInfo("shentong", R.string.carrier_shentong, "STO", listOf("sto", "申通")),
        CarrierInfo("yunda", R.string.carrier_yunda, "YD", listOf("yd", "韵达")),
        CarrierInfo("jd", R.string.carrier_jd, "JD", listOf("京东", "jingdong", "jd")),
        CarrierInfo("jtexpress", R.string.carrier_jt, "JT", listOf("jt", "极兔", "j&t")),
        CarrierInfo("ems", R.string.carrier_ems, "EMS", listOf("邮政ems", "邮政速递")),
        CarrierInfo("youzhengguonei", R.string.carrier_post, "YZ", listOf("邮政", "邮政包裹", "china post")),
        CarrierInfo("debangkuaidi", R.string.carrier_debang, "DB", listOf("德邦", "debang")),
        CarrierInfo("huitongkuaidi", R.string.carrier_baishi, "BS", listOf("百世", "baishi")),
        CarrierInfo("kuayue", R.string.carrier_kuayue, "KY", listOf("跨越", "kuayue")),
        CarrierInfo("zhaijisong", R.string.carrier_zhaijisong, "ZJS", listOf("宅急送", "zjs")),
        CarrierInfo("shunfengkuaiyun", R.string.carrier_sf_freight, "SF", listOf("顺丰快运")),
        CarrierInfo("yuantongguoji", R.string.carrier_yt_intl, "YTG", listOf("圆通国际")),
        CarrierInfo("dhl", R.string.carrier_dhl_cn, "DHL", listOf("dhl", "中外运敦豪")),
        CarrierInfo("dhlen", R.string.carrier_dhl_global, "DHL", listOf("dhl全球")),
        CarrierInfo("fedex", R.string.carrier_fedex, "FDX", listOf("联邦", "联邦快递", "fedex")),
        CarrierInfo("ups", R.string.carrier_ups, "UPS", listOf("ups")),
        CarrierInfo("tnt", R.string.carrier_tnt, "TNT", listOf("tnt")),
        CarrierInfo("yw56", R.string.carrier_yanwen, "YW", listOf("燕文", "yanwen")),
        CarrierInfo("disifang", R.string.carrier_4px, "4PX", listOf("递四方", "4px")),
        CarrierInfo("cess", R.string.carrier_guotong, "GT", listOf("国通", "国通快递")),
    )

    val popular: List<CarrierInfo> = listOf(
        common[0], common[1], common[2], common[3], common[4], common[5], common[6], common[7],
    )

    private val byCodeMap: Map<String, CarrierInfo> = common.associateBy { it.code }

    fun byCode(code: String?): CarrierInfo? = code?.let { byCodeMap[it.lowercase()] }

    fun needsPhone(code: String): Boolean = byCode(code)?.needsPhone == true

    fun search(query: String): List<CarrierInfo> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return common
        return common.filter { info ->
            info.code.contains(q) ||
                info.aliases.any { it.lowercase().contains(q) } ||
                info.shortLabel.lowercase().contains(q)
        }
    }

    fun codeFromApiName(name: String?): String? {
        val n = name?.trim().orEmpty()
        if (n.isEmpty()) return null
        return common.firstOrNull { info ->
            n.contains(info.shortLabel, ignoreCase = true) || info.aliases.any { n.contains(it, ignoreCase = true) }
        }?.code
    }

    fun localPrefixCandidates(rawNum: String): List<ExpressCandidate> {
        val num = rawNum.filter { it.isLetterOrDigit() }.uppercase()
        if (num.length < 2) return emptyList()
        val codes = when {
            num.startsWith("SF") -> listOf("shunfeng", "shunfengkuaiyun")
            num.startsWith("YT") -> listOf("yuantong")
            num.startsWith("JT") -> listOf("jtexpress")
            num.startsWith("JD") -> listOf("jd")
            num.startsWith("EMS") || (num.startsWith("E") && num.endsWith("CN")) -> listOf("ems")
            num.startsWith("DPK") -> listOf("debangkuaidi")
            num.startsWith("KY") -> listOf("kuayue")
            else -> emptyList()
        }
        return codes.mapNotNull { code ->
            val info = byCode(code) ?: return@mapNotNull null
            ExpressCandidate(com = code)
        }
    }

    fun isConfidentLetterPrefix(rawNum: String): Boolean =
        localPrefixCandidates(rawNum).size == 1
}
