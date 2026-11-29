/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * This file was newly written for OneBox and is not derived
 * from ImageToolbox source. The com.t8rin.* package name is retained
 * only for compatibility with the existing upstream module layout.
 *
 * Origin: OneBox original work (upstream package name retained)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.t8rin.imagetoolbox.core.settings.domain.model

/**
 * 预置渐变背景样式。
 *
 * 每种样式按名字决定色相范围、饱和度和网格密度
 * （顶点数不固定，双三次插值 + 贝塞尔控制点）。雾面收在邻近色里、饱和度低；
 * 流光溢彩才铺满色环。经典直接用当前 ColorScheme 的色调角色，不另调色相。
 * 玻璃本身保持薄霜，颜色从卡片里透出来。
 * 使用 [ordinal2] 持久化到 DataStore，通过 [fromOrdinal] 反序列化。
 *
 * | 名称        | 描述                                                   |
 * |-------------|--------------------------------------------------------|
 * | Classic     | 经典——当前 ColorScheme 的主色、辅色、三级色和容器色调点 |
 * | Aurora      | 极光——青绿与紫罗兰的薄幕，低饱和、半透明               |
 * | Ocean       | 深海——只有蓝和青绿，饱和度偏低                          |
 * | Sunset      | 日落——玫瑰 + 琥珀 + 金色，比焦糖余晖更淡                |
 * | SakuraMist  | 樱花雾——樱粉 + 蜜桃 + 淡紫，低饱和、少顶点              |
 * | MintBreeze  | 薄荷苏打——薄荷绿 + 汽水蓝 + 青柠 + 柠檬                 |
 * | StarryNight | 午夜星河——浅色银靛薄暮，深色海军蓝，饱和度低            |
 * | Lavender    | 薰衣草田——紫罗兰到丁香，横向铺开，低饱和                |
 * | WarmGlow    | 焦糖余晖——蜜桃 + 琥珀 + 焦糖，只有暖色                  |
 * | Ethereal    | 丝雾——主题色上的薄雾，饱和度最低、网格最疏              |
 * | NeonCyber   | 电子梦境——电青 + 品红 + 紫罗兰 + 荧光绿，饱和度最高     |
 * | PrismFlow   | 流光溢彩——色环铺满，网格最密                            |
 * | MorningMist | 极简晨雾——跟随当前主题色的 2×2 空气感雾面与右上柔光     |
 */
enum class GradientBackgroundStyle(val ordinal2: Int) {
    Classic(0),
    Aurora(1),
    Ocean(2),
    Sunset(3),
    SakuraMist(4),
    MintBreeze(5),
    StarryNight(6),
    Lavender(7),
    WarmGlow(8),
    Ethereal(9),
    NeonCyber(10),
    PrismFlow(11),
    MorningMist(12);

    companion object {
        val entries2: List<GradientBackgroundStyle> = values().toList()

        fun fromOrdinal(ordinal: Int?): GradientBackgroundStyle =
            values().firstOrNull { it.ordinal2 == ordinal } ?: Classic
    }
}
