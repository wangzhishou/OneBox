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
import androidx.compose.ui.Modifier
import com.shifenmiao.model.remote.HomeFeedAdsConfig

enum class InlineAdFormat {
    /** 通栏 Banner（国内聚合 Banner / 兜底形态）。 */
    BANNER,

    /** 原生 Glass 卡片广告（Google AdMob NativeAd）。 */
    CARD,
}

data class InlineAdRequest(
    /** 广告位稳定 key（如 home_card_0），用于缓存与跨 Lazy 回收复用素材。 */
    val key: String,
    val format: InlineAdFormat,
    /** 广告位 ID（AdMob 广告单元 ID 或 GroMore 代码位 ID）。 */
    val unitId: String,
    val widthDp: Float,
    val heightDp: Float,
    /** 是否在广告卡片下方展示「任意打赏，永久免广告」行动条。 */
    val showVipPromo: Boolean = false,
)

/**
 * 信息流/Banner 广告控制器。
 *
 * main 源集只声明接口，不 import 任何广告 SDK 类：
 *   - google: src/google 的 GmsInlineAdController (AdMob Native / Banner)
 *   - 国内 6 渠道: src/domestic 的 GmInlineAdController (GroMore)
 *   - foss: src/nogms 的 NoopInlineAdController (空实现)
 * 三侧各有同包同名的 InlineAdModule 负责 Hilt 绑定，互斥编译。
 */
interface InlineAdController {
    /** 当前渠道是否内置了广告 SDK（foss 为 false）。 */
    val isSupported: Boolean

    /** 本渠道在主列表优先采用的广告形态（Google 优先原生 Glass 卡片，国内采用聚合 Banner）。 */
    val preferredHomeFormat: InlineAdFormat
        get() = InlineAdFormat.BANNER

    /** 当前渠道该形态解析出的广告位 ID（远端下发优先，其次内置默认）；null 表示未配置不可请求。 */
    fun unitIdFor(format: InlineAdFormat, config: HomeFeedAdsConfig): String?

    /** 提前预加载指定广告槽位，滑到可见区前先准备好素材；已缓存或加载中时幂等跳过。 */
    fun preload(request: InlineAdRequest, context: Context) = Unit

    /**
     * 渲染一个零跳动（CLS = 0）的内嵌广告位：
     * - 加载前按确定尺寸提前占位并展示柔和液态玻璃骨架；
     * - 加载成功后原位淡入真实广告，不改变容器高度；
     * - 加载失败/无填充/超时/关闭时原位淡入自绘「虚位以待 · 联系商务」玻璃占位卡。
     */
    @Composable
    fun Render(
        request: InlineAdRequest,
        modifier: Modifier = Modifier,
    )

    /** 释放已脱离窗口的广告缓存（单个 tab 关闭等场景调用），不影响仍在屏上的广告。 */
    fun releaseDetached() = Unit

    /**
     * 释放全部广告缓存（包括仍挂载中的 Holder）。
     * 约束：仅限广告位即将整体退出组合的场景调用（如 VIP/充值生效或广告总开关关闭）；
     * 若广告仍留在组合树中请使用 [releaseDetached]，避免把在屏 Holder 销毁后卡在骨架屏。
     */
    fun releaseAll() = releaseDetached()
}
