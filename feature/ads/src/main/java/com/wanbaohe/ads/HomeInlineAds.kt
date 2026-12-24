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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.shifenmiao.base.utils.CoreUtils
import com.shifenmiao.model.ListItemType
import com.shifenmiao.model.remote.HomeFeedAdsConfig
import com.shifenmiao.storage.RemoteConfigStorage
import com.shifenmiao.storage.TokenStorage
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

const val INLINE_AD_DEFAULT_START_INDEX = 8
const val INLINE_AD_DEFAULT_INTERVAL = 12
const val INLINE_AD_DEFAULT_MAX_ADS = 2

/** 最底部一条广告之后保留的正常条目数，保证广告不在列表最后一张业务卡片之后。 */
const val INLINE_AD_BOTTOM_MARGIN_ITEMS = 2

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
 * 底部优先的广告插入边界（升序，元素为「第几条正常数据之后插入」）：
 * - 最靠底部的一条广告固定放在列表末尾倒数第 [INLINE_AD_BOTTOM_MARGIN_ITEMS] 条正常数据之后，
 *   因此 maxAds=1 时只有滑到接近底部才看得到广告；
 * - 每多一条广告（maxAds=2、3…），依次往上按 interval 间隔往前放，满足快到底部时先遇到广告；
 * - 全部边界落在 [startIndex, itemCount) 区间且严格递增，不在最后一张业务卡片之后压广告。
 */
fun HomeFeedAdsConfig.adBoundaries(itemCount: Int): IntArray {
    if (itemCount <= 0) return IntArray(0)
    val maxAds = effectiveMaxAds()
    if (maxAds <= 0) return IntArray(0)
    val minLead = effectiveStartIndex()
    val interval = effectiveInterval()
    val bottomMargin = INLINE_AD_BOTTOM_MARGIN_ITEMS.coerceAtLeast(1)
    val pickedFromBottom = ArrayList<Int>(maxAds)
    for (k in 0 until maxAds) {
        val rawBoundary = itemCount - bottomMargin - k * interval
        if (rawBoundary < minLead) break
        if (rawBoundary >= itemCount) continue
        if (pickedFromBottom.isNotEmpty() && pickedFromBottom.last() - rawBoundary < interval) continue
        pickedFromBottom.add(rawBoundary)
    }
    return pickedFromBottom.sorted().toIntArray()
}

/** Columns（LazyVerticalStaggeredGrid）使用的底部优先混排槽位列表。 */
fun HomeFeedAdsConfig.buildInlineFeedEntries(itemCount: Int): List<InlineFeedEntry> {
    if (itemCount <= 0) return emptyList()
    val boundaries = adBoundaries(itemCount)
    if (boundaries.isEmpty()) return List(itemCount) { InlineFeedEntry.Item(it) }
    val result = ArrayList<InlineFeedEntry>(itemCount + boundaries.size)
    var adIndex = 0
    for (dataIndex in 0 until itemCount) {
        while (adIndex < boundaries.size && boundaries[adIndex] <= dataIndex) {
            result.add(InlineFeedEntry.Ad(adIndex))
            adIndex++
        }
        result.add(InlineFeedEntry.Item(dataIndex))
    }
    return result
}

/**
 * 胶囊/网格的分组间广告位选择（只在「组与组之间」放广告，不插进组内）：
 * 从底部往倒数取最后 maxAds 个分组间隙（maxAds=1 取最后一个间隙，maxAds=2 取最后两个间隙），
 * 只过滤掉太靠前（小于 startIndex 正常条目数）的间隙，保证广告集中在列表底部区域。
 */
fun selectBottomSectionGaps(candidateGapOffsets: IntArray, config: HomeFeedAdsConfig): IntArray {
    if (candidateGapOffsets.isEmpty()) return IntArray(0)
    val maxAds = config.effectiveMaxAds()
    if (maxAds <= 0) return IntArray(0)
    val minLead = config.effectiveStartIndex()
    val eligible = candidateGapOffsets.filter { it >= minLead }
    if (eligible.isEmpty()) return IntArray(0)
    val count = minOf(maxAds, eligible.size)
    return eligible.subList(eligible.size - count, eligible.size).toIntArray()
}

/** Columns 模式下广告的形态：默认卡片，远程可切单列 Banner。 */
fun HomeFeedAdsConfig.columnsFormat(): InlineAdFormat =
    if (columnsUseBanner == true) InlineAdFormat.BANNER else InlineAdFormat.CARD

/**
 * 组合层统一门控：渠道支持 + 总开关 + tab 白名单（默认排除笔记） + 隐私协议已同意 +
 * 稳定分桶灰度命中 + VIP 免广告。
 * 调用处不使用 remember 缓存结果，配置下发或页面重组时实时读取最新隐私/VIP 状态。
 */
fun isInlineAdsAllowed(
    config: HomeFeedAdsConfig?,
    controller: InlineAdController,
    listType: ListItemType,
    format: InlineAdFormat,
    rolloutBucket: Int,
): Boolean {
    if (config == null || config.enabled != true) return false
    if (!controller.isSupported) return false
    if (controller.unitIdFor(format, config) == null) return false
    if (CoreUtils.isShowPrivacyPolicyDialog()) return false
    val listTypes = config.listTypes
    if (listTypes != null) {
        if (listType.id !in listTypes) return false
    } else if (listType == ListItemType.NOTE) {
        return false
    }
    val rollout = config.effectiveRolloutPercent()
    if (rollout <= 0 || (rollout < 100 && rolloutBucket >= rollout)) return false
    if (config.vipFree == true && TokenStorage.getUserVipLevel() > 0) return false
    return true
}

/** 本机稳定的灰度分桶（0~99），进程内内存缓存 + 首次读 SharedPreferences 同步持久化。 */
fun inlineAdRolloutBucket(context: Context): Int {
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
fun rememberInlineAdController(): InlineAdController {
    val context = LocalContext.current.applicationContext
    return remember {
        EntryPointAccessors.fromApplication(context, InlineAdsEntryPoint::class.java)
            .inlineAdController()
    }
}

@Composable
fun rememberHomeFeedAdsConfig(): HomeFeedAdsConfig? {
    val config by produceState(initialValue = RemoteConfigStorage.getRemoteConfig().homeFeedAds) {
        RemoteConfigStorage.rulesChanged.collect {
            value = RemoteConfigStorage.getRemoteConfig().homeFeedAds
        }
    }
    return config
}
