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
    /** 通栏 Banner（胶囊 / Grid 模式）。 */
    BANNER,

    /** 单列卡片广告（Columns 瀑布流，原生/模板渲染）。 */
    CARD,
}

data class InlineAdRequest(
    /** 广告位稳定 key（如 home_banner_0），用于缓存与跨 Lazy 回收复用素材。 */
    val key: String,
    val format: InlineAdFormat,
    /** 广告位 ID（AdMob 广告单元 ID 或 GroMore 代码位 ID）。 */
    val unitId: String,
    val widthDp: Float,
    val heightDp: Float,
    /** 是否在广告卡片下方展示「任意打赏，永久免广告」小字入口（仅广告实际展示时出现）。 */
    val showVipPromo: Boolean = false,
)

/**
 * 信息流/Banner 广告控制器。
 *
 * main 源集只声明接口，不 import 任何广告 SDK 类：
 *   - google: src/google 的 GmsInlineAdController (AdMob)
 *   - 国内 6 渠道: src/domestic 的 GmInlineAdController (GroMore)
 *   - foss: src/nogms 的 NoopInlineAdController (空实现)
 * 三侧各有同包同名的 InlineAdModule 负责 Hilt 绑定，互斥编译。
 */
interface InlineAdController {
    /** 当前渠道是否内置了广告 SDK（foss 为 false）。 */
    val isSupported: Boolean

    /** 当前渠道该形态解析出的广告位 ID（远端下发优先，其次内置默认）；null 表示未配置不可请求。 */
    fun unitIdFor(format: InlineAdFormat, config: HomeFeedAdsConfig): String?

    /** 提前预加载指定广告槽位，滑到可见区前先准备好素材；已缓存或加载中时幂等跳过。 */
    fun preload(request: InlineAdRequest, context: Context) = Unit

    /**
     * 渲染一个内嵌广告位。未加载完成、加载失败或用户关闭广告时一律不输出任何占位高度，
     * 避免空白块和列表跳动；View 与素材由控制器内部按 request.key 缓存复用。
     *
     * @param onAdReady 广告在本次组合期间首次从“未就绪”变为“已就绪”时触发（命中缓存秒出时不触发），
     *   用于列表贴底时平滑滚出新展开的广告。
     */
    @Composable
    fun Render(
        request: InlineAdRequest,
        modifier: Modifier = Modifier,
        onAdReady: (() -> Unit)? = null,
    )

    /** 释放已脱离窗口的广告缓存（广告总开关关闭、VIP 生效等场景调用），不影响仍在屏上的广告。 */
    fun releaseDetached() = Unit
}
