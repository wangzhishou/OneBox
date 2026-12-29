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
 * 采用低频 3×3 雕塑感贝塞尔网格 + Oklab 顺滑插值（模拟 iOS / macOS 壁纸光场），
 * 浅色保持高明度珍珠丝光，深色呈烟熏玻璃内发光质感；Aurora 保留品牌色薄幕极光。
 * 使用 [ordinal2] 持久化到 DataStore，通过 [fromOrdinal] 反序列化。
 *
 * | 名称        | 描述                                                   |
 * |-------------|--------------------------------------------------------|
 * | Classic     | 经典——跟随当前 ColorScheme 三色相的斜向丝绸流光        |
 * | Aurora      | 极光——青绿与紫罗兰的薄幕，低饱和、半透明（品牌色默认） |
 * | Ocean       | 深海——冰川海蓝与海沫白的地平线光穹，深色呈生物荧光青   |
 * | Sunset      | 日落——暖杏、柔玫与暮紫的黄金时刻光穹，零脏色过渡       |
 * | SakuraMist  | 樱花雾——瓷白底上的樱花瓣粉、蜜桃柔光与春丁香丝带       |
 * | MintBreeze  | 薄荷苏打——霜白底上的海薄荷、冰川水蓝与日光嫩玉流带     |
 * | StarryNight | 午夜星河——浅色月光银靛，深色星夜靛与星云紫光涡         |
 * | Lavender    | 薰衣草田——珍珠丁香底上的紫藤与长春花蓝非对称光晕       |
 * | WarmGlow    | 焦糖余晖——象牙白、香槟金与蜂蜜杏的沙漠钛金暖光丝带     |
 * | Ethereal    | 丝雾——主题邻近色薄纱与反色点缀（千色千面默认）         |
 * | NeonCyber   | 电子梦境——电青、品红与电光紫的虹彩玻璃折浪             |
 * | PrismFlow   | 流光溢彩——冰蓝、薰衣草、珊瑚粉、暖金与薄荷青的液态棱镜 |
 * | MorningMist | 极简晨雾——跟随主题色的极简珍珠雾面与右上克制日光晕     |
 * | Dusk        | 暮色山岚——主题取色的静态山景                           |
 * | AlpineMist  | 高山云海——导航栏处群山云海分界，下部纯净渐变突出卡片   |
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
    MorningMist(12),
    AlpineMist(13),
    Dusk(14);

    companion object {
        val entries2: List<GradientBackgroundStyle> = values().toList()

        fun fromOrdinal(ordinal: Int?): GradientBackgroundStyle =
            values().firstOrNull { it.ordinal2 == ordinal } ?: Classic
    }
}
