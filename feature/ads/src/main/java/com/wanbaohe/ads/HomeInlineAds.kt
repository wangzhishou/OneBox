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
import kotlinx.coroutines.flow.collect
import java.util.Random
import kotlin.math.ceil
import kotlin.math.min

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
const val INLINE_AD_DEFAULT_MAX_ADS = 4

private const val ROLLOUT_PREFS_NAME = "inline_ad_rollout"
private const val ROLLOUT_BUCKET_KEY = "bucket_v1"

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
 * 每个列表页允许插入的广告条数。
 * 第 a 条广告（0 起）放在第 (startIndex + a * interval) 条正常数据之后，且边界严格小于 itemCount，
 * 保证列表最后一张业务卡片之后不再压广告。
 */
fun HomeFeedAdsConfig.adCountFor(itemCount: Int): Int {
    if (itemCount <= 0) return 0
    val maxAds = effectiveMaxAds()
    if (maxAds <= 0) return 0
    val start = effectiveStartIndex()
    val interval = effectiveInterval()
    if (itemCount <= start) return 0
    return min(maxAds, ceil((itemCount - start).toDouble() / interval).toInt())
}

/**
 * 各广告在第几条正常数据之后插入（升序）。
 * [roundTo] 用于对齐批次/整行（例如 Capsule 批大小或 Grid 列数），避免把通栏广告插到半行中间。
 */
fun HomeFeedAdsConfig.adBoundaries(itemCount: Int, roundTo: Int = 1): IntArray {
    val count = adCountFor(itemCount)
    if (count == 0) return IntArray(0)
    val unit = roundTo.coerceAtLeast(1)
    val start = effectiveStartIndex()
    val interval = effectiveInterval()
    val result = LinkedHashSet<Int>()
    var ordinal = 0
    while (result.size < count) {
        val boundary = start + ordinal * interval
        ordinal++
        val rounded = if (unit > 1) ((boundary + unit - 1) / unit) * unit else boundary
        if (rounded >= itemCount) break
        result.add(rounded)
        if (ordinal > count * 8 + 16) break
    }
    return result.sorted().toIntArray()
}

/** Columns（LazyVerticalStaggeredGrid）使用的混排槽位列表。 */
fun HomeFeedAdsConfig.buildInlineFeedEntries(itemCount: Int): List<InlineFeedEntry> {
    if (itemCount <= 0) return emptyList()
    val adCount = adCountFor(itemCount)
    if (adCount == 0) return List(itemCount) { InlineFeedEntry.Item(it) }
    val boundaries = adBoundaries(itemCount)
    val result = ArrayList<InlineFeedEntry>(itemCount + adCount)
    var adIndex = 0
    for (dataIndex in 0 until itemCount) {
        while (adIndex < adCount && boundaries[adIndex] <= dataIndex) {
            result.add(InlineFeedEntry.Ad(adIndex))
            adIndex++
        }
        result.add(InlineFeedEntry.Item(dataIndex))
    }
    return result
}

/** Columns 模式下广告的形态：默认卡片，远程可切单列 Banner。 */
fun HomeFeedAdsConfig.columnsFormat(): InlineAdFormat =
    if (columnsUseBanner == true) InlineAdFormat.BANNER else InlineAdFormat.CARD
/**
 * 组合层统一门控：渠道支持 + 总开关 + tab 白名单（默认排除笔记） + 隐私协议已同意 +
 * 稳定分桶灰度命中 + VIP 免广告。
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

/** 本机稳定的灰度分桶（0~99），首次生成后持久化，不随语言切换改变。 */
fun inlineAdRolloutBucket(context: Context): Int {
    val prefs = context.applicationContext
        .getSharedPreferences(ROLLOUT_PREFS_NAME, Context.MODE_PRIVATE)
    val existing = prefs.getInt(ROLLOUT_BUCKET_KEY, -1)
    if (existing in 0..99) return existing
    val generated = Random().nextInt(100)
    prefs.edit().putInt(ROLLOUT_BUCKET_KEY, generated).apply()
    return generated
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
