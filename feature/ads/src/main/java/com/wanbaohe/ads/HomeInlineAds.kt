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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.shifenmiao.base.utils.CoreUtils
import com.shifenmiao.interfaces.ads.AdsConsentEntryPoint
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.event.AppEventBus
import com.shifenmiao.model.remote.HomeFeedAdsConfig
import com.shifenmiao.storage.RemoteConfigStorage
import com.tencent.mmkv.MMKV
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.utils.provider.LocalLoginState
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay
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

private const val ROLLOUT_MMKV_ID = "inline_ad_rollout"
private const val ROLLOUT_BUCKET_KEY = "bucket_v1"
private const val HOME_CONSENT_DELAY_MS = 1_200L
private val rolloutBucketMemoryCache = AtomicReference<Int?>(null)

fun HomeFeedAdsConfig.effectiveStartIndex(): Int =
    (startIndex ?: INLINE_AD_DEFAULT_START_INDEX).coerceAtLeast(3)

fun HomeFeedAdsConfig.effectiveInterval(): Int =
    (interval ?: INLINE_AD_DEFAULT_INTERVAL).coerceAtLeast(4)

fun HomeFeedAdsConfig.effectiveMaxAds(): Int =
    (maxAds ?: INLINE_AD_DEFAULT_MAX_ADS).coerceIn(0, 20)

fun HomeFeedAdsConfig.effectiveRolloutPercent(): Int =
    (rolloutPercent ?: 0).coerceIn(0, 100)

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

private fun HomeFeedAdsConfig.isListTypeAllowed(listType: ListItemType): Boolean {
    val listTypes = listTypes
    if (listTypes != null) return listType.id in listTypes
    return listType != ListItemType.NOTE
}

/**
 * 组合层统一门控：渠道支持 + 总开关 + tab 白名单（默认排除笔记） + 隐私协议已同意 +
 * 稳定分桶灰度命中 + 会员/任意充值永久免广告（客户端强制兜底，不受远端误配影响）。
 */
private fun isInlineAdsAllowed(
    config: HomeFeedAdsConfig?,
    controller: InlineAdController,
    listType: ListItemType,
    format: InlineAdFormat,
    rolloutBucket: Int,
    vipLevel: Int,
    totalRechargeAmount: Double,
    privacyAccepted: Boolean,
): Boolean {
    if (config == null || config.enabled != true) return false
    if (!controller.isSupported) return false
    if (controller.unitIdFor(format, config) == null) return false
    if (!privacyAccepted) return false
    if (!config.isListTypeAllowed(listType)) return false
    val rollout = config.effectiveRolloutPercent()
    if (rollout <= 0 || (rollout < 100 && rolloutBucket >= rollout)) return false
    if (hasAdFreeMembership(vipLevel, totalRechargeAmount)) return false
    return true
}

private fun hasAdFreeMembership(vipLevel: Int, totalRechargeAmount: Double): Boolean =
    vipLevel > 0 || totalRechargeAmount > 0.0

/** 本机稳定的灰度分桶（0~99），内存缓存 + MMKV 持久化（零主线程磁盘 IO）。 */
private fun inlineAdRolloutBucket(): Int {
    rolloutBucketMemoryCache.get()?.let { return it }
    return synchronized(rolloutBucketMemoryCache) {
        rolloutBucketMemoryCache.get()?.let { return@synchronized it }
        val mmkv = runCatching { MMKV.mmkvWithID(ROLLOUT_MMKV_ID) }.getOrNull()
        val existing = mmkv?.decodeInt(ROLLOUT_BUCKET_KEY, -1) ?: -1
        val value = if (existing in 0..99) existing else Random().nextInt(100)
        if (existing !in 0..99) mmkv?.encode(ROLLOUT_BUCKET_KEY, value)
        rolloutBucketMemoryCache.set(value)
        value
    }
}

@Composable
private fun rememberPrivacyPolicyAccepted(): Boolean {
    val accepted by produceState(initialValue = !CoreUtils.isShowPrivacyPolicyDialog()) {
        if (value) return@produceState
        AppEventBus.agreePrivacyPolicyEvents.collect { event ->
            if (event.isAgreed) {
                value = !CoreUtils.isShowPrivacyPolicyDialog()
            }
        }
    }
    return accepted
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
 * 首页分组 Banner 广告统一门控入口（胶囊/网格/多列统一使用 Banner）：
 * 登录态未恢复、广告关闭、未命中灰度、未过隐私协议或已充值/VIP 时，提前短路返回 enabled=false，
 * 既不实例化 AdsConsentService（避免首帧主线程 UMP IO）、也不实例化控制器，零启动开销。
 */
@Composable
fun rememberInlineAdsGate(
    listType: ListItemType,
): InlineAdsGate {
    val context = LocalContext.current.applicationContext
    val activity = LocalComponentActivity.current
    val config = rememberHomeFeedAdsConfig()
    val privacyAccepted = rememberPrivacyPolicyAccepted()
    val loginState = LocalLoginState.current
    val hasMembership = hasAdFreeMembership(loginState.vipLevel, loginState.totalRechargeAmount)
    val rolloutPercent = config?.effectiveRolloutPercent() ?: 0

    // 先用纯内存廉价判断做前置门控：VIP/已充值、未登录态恢复、未同意隐私、开关关闭或灰度外直接短路，
    // 绝不在首帧触达 AdsConsentService / UMP / InlineAdController。
    val basicEligible = loginState.isRestored &&
        privacyAccepted &&
        config?.enabled == true &&
        rolloutPercent > 0 &&
        !hasMembership &&
        config.isListTypeAllowed(listType)
    val bucket = if (basicEligible && rolloutPercent in 1..99) {
        inlineAdRolloutBucket()
    } else {
        0
    }
    val inRollout = basicEligible && (rolloutPercent >= 100 || bucket < rolloutPercent)

    val adsConsent = remember(inRollout, context) {
        if (!inRollout) {
            null
        } else {
            EntryPointAccessors.fromApplication(context, AdsConsentEntryPoint::class.java)
                .adsConsentService()
        }
    }
    val canRequestAds by produceState(
        initialValue = false,
        key1 = adsConsent,
    ) {
        val service = adsConsent ?: run {
            value = false
            return@produceState
        }
        service.canRequestAdsFlow.collect { allowed ->
            value = allowed
        }
    }
    LaunchedEffect(activity, adsConsent, inRollout) {
        val service = adsConsent ?: return@LaunchedEffect
        if (!inRollout) return@LaunchedEffect
        // 避开冷启动首帧与首屏交互窗口，再请求 UMP 同意态（非 google 渠道为无副作用空实现）。
        delay(HOME_CONSENT_DELAY_MS)
        if (!CoreUtils.isShowPrivacyPolicyDialog()) {
            service.requestConsentIfNeeded(activity)
        }
    }

    val preAllowed = inRollout && canRequestAds

    val controller = remember(preAllowed, context) {
        if (!preAllowed) {
            null
        } else {
            EntryPointAccessors.fromApplication(context, InlineAdsEntryPoint::class.java)
                .inlineAdController()
        }
    }
    val preferredFormat = controller?.preferredHomeFormat ?: InlineAdFormat.BANNER
    val resolvedPair: Pair<InlineAdFormat, String>? = if (controller != null && config != null) {
        val preferredUnitId = if (
            isInlineAdsAllowed(
                config, controller, listType, preferredFormat, bucket,
                loginState.vipLevel, loginState.totalRechargeAmount, privacyAccepted,
            )
        ) {
            controller.unitIdFor(preferredFormat, config)
        } else {
            null
        }
        when {
            preferredUnitId != null -> preferredFormat to preferredUnitId
            preferredFormat != InlineAdFormat.BANNER &&
                isInlineAdsAllowed(
                    config, controller, listType, InlineAdFormat.BANNER, bucket,
                    loginState.vipLevel, loginState.totalRechargeAmount, privacyAccepted,
                ) -> {
                controller.unitIdFor(InlineAdFormat.BANNER, config)?.let { InlineAdFormat.BANNER to it }
            }
            else -> null
        }
    } else {
        null
    }
    val format = resolvedPair?.first ?: preferredFormat
    val unitId = resolvedPair?.second
    val enabled = unitId != null

    val lastController = remember { AtomicReference<InlineAdController?>(null) }
    if (controller != null) lastController.set(controller)
    val shouldReleaseAll = hasMembership || config?.enabled != true
    LaunchedEffect(enabled, shouldReleaseAll, controller) {
        if (shouldReleaseAll) {
            lastController.get()?.releaseAll()
        } else if (!enabled) {
            lastController.get()?.releaseDetached()
        }
    }

    return InlineAdsGate(
        enabled = enabled,
        config = if (enabled) config else null,
        controller = if (enabled) controller else null,
        format = format,
        unitId = unitId,
        showVipPromo = enabled && !hasMembership,
    )
}
