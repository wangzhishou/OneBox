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

package com.shifenmiao.model.remote

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

/**
 * 主列表信息流广告配置（远程灰度下发）。
 *
 * 放在 Strapi `remote-config` 的 `config` JSON 内（Go 网关原样透传），示例：
 * ```json
 * {
 *   "homeFeedAds": {
 *     "enabled": true,
 *     "rolloutPercent": 10,
 *     "startIndex": 8,
 *     "interval": 12,
 *     "maxAds": 2,
 *     "vipFree": true,
 *     "gmBannerSlotId": "GroMore Banner 广告位ID",
 *     "gmFeedSlotId": "GroMore 信息流模板广告位ID",
 *     "admobBannerId": "ca-app-pub-.../...",
 *     "admobNativeId": "ca-app-pub-.../..."
 *   }
 * }
 * ```
 *
 * 所有字段默认 `null`：未下发时客户端默认关闭广告、rollout 为 0%，不会影响线上用户。
 */
@Parcelize
@Serializable
data class HomeFeedAdsConfig(
    /** 信息流广告总开关；null / false 一律关闭。 */
    val enabled: Boolean? = null,
    /** 灰度放量比例 0~100，按安装维度稳定分桶；默认 0。 */
    val rolloutPercent: Int? = null,
    /** 广告区域之前至少保留的正常条目数（列表过短或广告位置太靠前时不展示），默认 8。 */
    val startIndex: Int? = null,
    /** 多列瀑布流底部多条广告之间间隔多少条正常条目；默认 12（胶囊/网格也用于底部槽位之间的最小间隔）。 */
    val interval: Int? = null,
    /** 单个列表页最多展示广告条数（1 条时紧贴主列表末尾，多条从末尾往上按 interval 间隔排布），默认 2。 */
    val maxAds: Int? = null,
    /** 会员/任意充值用户（vipLevel > 0 或累计充值 > 0）免看主列表广告；默认 true，显式传 false 才不启用。 */
    val vipFree: Boolean? = null,
    /** Columns（多列瀑布流）是否也改用单列 Banner 样式；默认 false（使用单列卡片广告）。 */
    val columnsUseBanner: Boolean? = null,
    /** 允许展示广告的 ListItemType.id 白名单；null 时默认排除笔记(NOTE=8)，其余列表 tab 生效。 */
    val listTypes: List<Int>? = null,
    /** 国内 GroMore Banner 代码位 ID（覆盖客户端默认值）。 */
    val gmBannerSlotId: String? = null,
    /** 国内 GroMore 信息流（模板）代码位 ID（覆盖客户端默认值）。 */
    val gmFeedSlotId: String? = null,
    /** AdMob Banner 广告单元 ID（覆盖客户端默认值；debug 包未下发时用官方测试单元）。 */
    val admobBannerId: String? = null,
    /** AdMob Native 广告单元 ID（覆盖客户端默认值；debug 包未下发时用官方测试单元）。 */
    val admobNativeId: String? = null,
) : Parcelable
