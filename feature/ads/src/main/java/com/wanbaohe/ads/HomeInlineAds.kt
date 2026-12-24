/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.ads

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.shifenmiao.base.utils.CoreUtils
import com.shifenmiao.interfaces.ads.AdsConsentEntryPoint
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.remote.HomeFeedAdsConfig
import com.shifenmiao.storage.RemoteConfigStorage
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import dagger.hilt.android.EntryPointAccessors
import java.util.Random
import java.util.concurrent.atomic.AtomicReference

/** 内置默认代码位：远端未下发时回退使用；留空表示该渠道/形态暂不请求。 */
object HomeInlineAdDefaults {
    /** AdMob 官方 Banner 测试单元（仅 debug 构建兜底）。 */
    const val ADMOB_TEST_BANNER_ID = "ca-app-pub-3940256099942544/6300978111"

    /** AdMob 官方 Native 测试单元（仅 debug 构建兜底）。 */
    const val ADMOB_TEST_NATIVE_ID = "ca-app-pub-3940256099942544/2247696110"

    /** 国内 GroMore Banner 默认代码位（万宝盒应用 5882609 下「主列表Banner」广告位 ID）。 */
    const val GM_BANNER_SLOT_ID = "105087392"

    /** 国内 GroMore 信息流模板默认代码位（「主列表信息流」广告位 ID）。 */
    const val GM_FEED_SLOT_ID = "105089611"

    /** AdMob 正式 Banner / Native 默认广告单元（google debug 构建优先用上面的官方测试单元）。 */
    const val ADMOB_BANNER_ID = "ca-app-pub-2510840726350411/5600548982"
    const val ADMOB_NATIVE_ID = "ca-app-pub-2510840726350411/2251321755"
}

private const val INLINE_AD_DEFAULT_START_INDEX = 8
private const val INLINE_AD_DEFAULT_INTERVAL = 12
private const val INLINE_AD_DEFAULT_MAX_ADS = 2

private const val ROLLOUT_PREFS_NAME = "inline_ad_rollout"
private const val ROLLOUT_BUCKET_KEY = "bucket_v1"
private val rolloutBucketMemoryCache = AtomicReference<Int?>(null)

/** Columns 瀑布流里混排后的槽位模型：业务数据或广告槽位。 */
sealed interface InlineFeedEntry {
    data class Item(val dataIndex: Int) : InlineFeedEntry

    data class Ad(val ordinal: Int) : InlineFeedEntry
}

fun HomeFeedAdsConfig.effectiveStartIndex(): Int =
    (startIndex ?: INLINE_AD_DEFAULT_START_INDEX).coerceAtLeast(3)

fun HomeFeedAdsConfig.effectiveInterval(): Int =
    (interval ?: INLINE_AD_DEFAULT_INTERVAL).coerceAtLeast(4)

fun HomeFeedAdsConfig.effectiveMaxAds(): Int =
    (maxAds ?: INLINE_AD_DEFAULT_MAX_ADS).coerceIn(0, 20)

fun HomeFeedAdsConfig.effectiveRolloutPercent(): Int =
    (rolloutPercent ?: 0).coerceIn(0, 100)

/**
 * 底部优先的广告插入边界（升序，元素为「第几条正常数据之后插入」，取值 [minLead, itemCount]）：
 * - maxAds=1 时边界恒为 itemCount，即紧贴主列表末尾的最后一条正常数据之后；
 * - 每多一条广告（maxAds=2、3…），依次往上按 interval 间隔往前放；
 * - 列表过短（边界小于 startIndex）时少放或不放，保证广告不往前挤。
 *
 * 注意：Paging 3 流式列表应在 endOfPaginationReached 为 true 后再调用，避免分页追加时位置漂移。
 */
private fun HomeFeedAdsConfig.adBoundaries(itemCount: Int): IntArray {
    if (itemCount <= 0) return IntArray(0)
    val maxAds = effectiveMaxAds()
    if (maxAds <= 0) return IntArray(0)
    val minLead = effectiveStartIndex()
    val interval = effectiveInterval()
    val pickedFromBottom = ArrayList<Int>(maxAds)
    for (k in 0 until maxAds) {
        val rawBoundary = itemCount - k * interval
        if (rawBoundary < minLead || rawBoundary > itemCount) break
        pickedFromBottom.add(rawBoundary)
    }
    return pickedFromBottom.sorted().toIntArray()
}

/** Columns（LazyVerticalStaggeredGrid）使用的底部优先混排槽位列表，末尾广告排在所有正常数据之后。 */
fun HomeFeedAdsConfig.buildInlineFeedEntries(itemCount: Int): List<InlineFeedEntry> {
    if (itemCount <= 0) return emptyList()
    val boundaries = adBoundaries(itemCount)
    if (boundaries.isEmpty()) return List(itemCount) { InlineFeedEntry.Item(it) }
    val result = ArrayList<InlineFeedEntry>(itemCount + boundaries.size)
    var adIndex = 0
    for (dataIndex in 0..itemCount) {
        while (adIndex < boundaries.size && boundaries[adIndex] <= dataIndex) {
            result.add(InlineFeedEntry.Ad(adIndex))
            adIndex++
        }
        if (dataIndex < itemCount) result.add(InlineFeedEntry.Item(dataIndex))
    }
    return result
}

/**
 * 分组网格/胶囊的候选广告槽位选择（从底部往上按间隔挑，返回候选数组中被选中的下标升序）：
 * 候选数组按视觉从上到下排列，调用方把「主列表末尾」作为最后一个候选放入；
 * 因此 maxAds=1 时选中最后一个候选（列表最底部），maxAds>1 时向上按 interval 间隔取位。
 */
fun selectBottomAdSlotIndices(candidateOffsets: IntArray, config: HomeFeedAdsConfig): IntArray {
    if (candidateOffsets.isEmpty()) return IntArray(0)
    val maxAds = config.effectiveMaxAds()
    if (maxAds <= 0) return IntArray(0)
    val minLead = config.effectiveStartIndex()
    val interval = config.effectiveInterval()
    val picked = ArrayList<Int>()
    var lastPickedOffset: Int? = null
    for (i in candidateOffsets.indices.reversed()) {
        if (picked.size >= maxAds) break
        val offset = candidateOffsets[i]
        if (offset < minLead) continue
        val prev = lastPickedOffset
        if (prev != null && prev - offset < interval) continue
        picked.add(i)
        lastPickedOffset = offset
    }
    return picked.sorted().toIntArray()
}

/** Columns 模式下广告的形态：默认卡片，远程可切单列 Banner。 */
fun HomeFeedAdsConfig.columnsFormat(): InlineAdFormat =
    if (columnsUseBanner == true) InlineAdFormat.BANNER else InlineAdFormat.CARD

private fun HomeFeedAdsConfig.isListTypeAllowed(listType: ListItemType): Boolean {
    val listTypes = listTypes
    if (listTypes != null) return listType.id in listTypes
    return listType != ListItemType.NOTE
}

/**
 * 组合层统一门控：渠道支持 + 总开关 + tab 白名单（默认排除笔记） + 隐私协议已同意 +
 * 稳定分桶灰度命中 + 会员/任意充值免广告（默认开启，vipFree=false 可显式关闭）。
 */
private fun isInlineAdsAllowed(
    config: HomeFeedAdsConfig?,
    controller: InlineAdController,
    listType: ListItemType,
    format: InlineAdFormat,
    rolloutBucket: Int,
    vipLevel: Int,
    totalRechargeAmount: Double,
): Boolean {
    if (config == null || config.enabled != true) return false
    if (!controller.isSupported) return false
    if (controller.unitIdFor(format, config) == null) return false
    if (CoreUtils.isShowPrivacyPolicyDialog()) return false
    if (!config.isListTypeAllowed(listType)) return false
    val rollout = config.effectiveRolloutPercent()
    if (rollout <= 0 || (rollout < 100 && rolloutBucket >= rollout)) return false
    if (config.vipFree != false && hasAdFreeMembership(vipLevel, totalRechargeAmount)) return false
    return true
}

private fun hasAdFreeMembership(vipLevel: Int, totalRechargeAmount: Double): Boolean =
    vipLevel > 0 || totalRechargeAmount > 0.0

/** 本机稳定的灰度分桶（0~99），进程内内存缓存 + 首次读 SharedPreferences 同步持久化。 */
private fun inlineAdRolloutBucket(context: Context): Int {
    rolloutBucketMemoryCache.get()?.let { return it }
    return synchronized(rolloutBucketMemoryCache) {
        rolloutBucketMemoryCache.get()?.let { return@synchronized it }
        val prefs = context.applicationContext
            .getSharedPreferences(ROLLOUT_PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getInt(ROLLOUT_BUCKET_KEY, -1)
        val value = if (existing in 0..99) existing else Random().nextInt(100)
        if (existing !in 0..99) prefs.edit().putInt(ROLLOUT_BUCKET_KEY, value).apply()
        rolloutBucketMemoryCache.set(value)
        value
    }
}

@Composable
private fun rememberHomeFeedAdsConfig(): HomeFeedAdsConfig? {
    val config by produceState(initialValue = RemoteConfigStorage.getRemoteConfig().homeFeedAds) {
        RemoteConfigStorage.rulesChanged.collect {
            value = RemoteConfigStorage.getRemoteConfig().homeFeedAds
        }
    }
    return config
}

/** 首页内嵌广告一次组装的完整门控结果；enabled=false 时 controller 与 unitId 均为 null。 */
class InlineAdsGate internal constructor(
    val enabled: Boolean,
    val config: HomeFeedAdsConfig?,
    val controller: InlineAdController?,
    val format: InlineAdFormat,
    val unitId: String?,
    val showVipPromo: Boolean,
)

/**
 * 统一广告门控入口（胶囊/网格与瀑布流共用）：
 * 广告关闭、灰度为 0、未过隐私协议或已是 VIP 时，提前短路返回 enabled=false，
 * 不实例化控制器、不读分桶 SharedPreferences、不订阅额外状态；仅全量放量(rollout=100)不读分桶。
 */
@Composable
fun rememberInlineAdsGate(
    listType: ListItemType,
    formatSelector: (HomeFeedAdsConfig?) -> InlineAdFormat,
): InlineAdsGate {
    val context = LocalContext.current.applicationContext
    val activity = LocalComponentActivity.current
    val config = rememberHomeFeedAdsConfig()
    val adsConsent = remember(context) {
        EntryPointAccessors.fromApplication(context, AdsConsentEntryPoint::class.java).adsConsentService()
    }
    val canRequestAds by remember(adsConsent) { adsConsent.canRequestAdsFlow }
        .collectAsState(initial = adsConsent.canRequestAds())
    val format = formatSelector(config)
    val loginState = LocalLoginState.current
    val hasMembership = hasAdFreeMembership(loginState.vipLevel, loginState.totalRechargeAmount)
    val needsInlineAdsForUser = config?.vipFree == false || !hasMembership
    LaunchedEffect(activity, config?.enabled, needsInlineAdsForUser) {
        if (config?.enabled == true && needsInlineAdsForUser && !CoreUtils.isShowPrivacyPolicyDialog()) {
            adsConsent.requestConsentIfNeeded(activity)
        }
    }
    val rolloutPercent = config?.effectiveRolloutPercent() ?: 0
    val preAllowed = config?.enabled == true &&
        rolloutPercent > 0 &&
        canRequestAds &&
        (config.vipFree == false || !hasMembership) &&
        config.isListTypeAllowed(listType) &&
        !CoreUtils.isShowPrivacyPolicyDialog()

    val controller = remember(preAllowed) {
        if (!preAllowed) {
            null
        } else {
            EntryPointAccessors.fromApplication(context, InlineAdsEntryPoint::class.java)
                .inlineAdController()
        }
    }
    val unitId = if (controller != null && config != null) {
        val bucket = if (rolloutPercent in 1..99) inlineAdRolloutBucket(context) else 0
        if (
            isInlineAdsAllowed(
                config, controller, listType, format, bucket,
                loginState.vipLevel, loginState.totalRechargeAmount,
            )
        ) {
            controller.unitIdFor(format, config)
        } else {
            null
        }
    } else {
        null
    }
    val enabled = unitId != null

    val lastController = remember { AtomicReference<InlineAdController?>(null) }
    if (controller != null) lastController.set(controller)
    LaunchedEffect(enabled, controller) {
        if (!enabled) lastController.get()?.releaseDetached()
    }

    return InlineAdsGate(
        enabled = enabled,
        config = if (enabled) config else null,
        controller = if (enabled) controller else null,
        format = format,
        unitId = unitId,
        showVipPromo = enabled && config?.vipFree != false && !hasMembership,
    )
}
