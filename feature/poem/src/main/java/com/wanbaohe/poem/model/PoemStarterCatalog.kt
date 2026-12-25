/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.wanbaohe.poem.model

import java.util.Calendar

/**
 * 12 首四季与六大意境初遇名篇（< 3 KB 纯常量），彻底消灭首次进入时的冷清空态。
 * 使用负号稳定主键，与在线/离线诗泉正整数 ID 永不冲突，并完整支持收藏、AI 赏析、翻译与拼音。
 */
object PoemStarterCatalog {

    val poems: List<Poem> = listOf(
        Poem(
            id = -1001L,
            title = "静夜思",
            content = listOf("床前明月光，", "疑是地上霜。", "举头望明月，", "低头思故乡。"),
            author = "李白",
            dynasty = "唐",
            type = "五言绝句",
        ),
        Poem(
            id = -1002L,
            title = "江雪",
            content = listOf("千山鸟飞绝，", "万径人踪灭。", "孤舟蓑笠翁，", "独钓寒江雪。"),
            author = "柳宗元",
            dynasty = "唐",
            type = "五言绝句",
        ),
        Poem(
            id = -1003L,
            title = "春晓",
            content = listOf("春眠不觉晓，", "处处闻啼鸟。", "夜来风雨声，", "花落知多少。"),
            author = "孟浩然",
            dynasty = "唐",
            type = "五言绝句",
        ),
        Poem(
            id = -1004L,
            title = "山居秋暝",
            content = listOf(
                "空山新雨后，天气晚来秋。",
                "明月松间照，清泉石上流。",
                "竹喧归浣女，莲动下渔舟。",
                "随意春芳歇，王孙自可留。",
            ),
            author = "王维",
            dynasty = "唐",
            type = "五言律诗",
        ),
        Poem(
            id = -1005L,
            title = "饮湖上初晴后雨",
            content = listOf(
                "水光潋滟晴方好，",
                "山色空蒙雨亦奇。",
                "欲把西湖比西子，",
                "淡妆浓抹总相宜。",
            ),
            author = "苏轼",
            dynasty = "宋",
            type = "七言绝句",
        ),
        Poem(
            id = -1006L,
            title = "枫桥夜泊",
            content = listOf(
                "月落乌啼霜满天，",
                "江枫渔火对愁眠。",
                "姑苏城外寒山寺，",
                "夜半钟声到客船。",
            ),
            author = "张继",
            dynasty = "唐",
            type = "七言绝句",
        ),
        Poem(
            id = -1007L,
            title = "登鹳雀楼",
            content = listOf("白日依山尽，", "黄河入海流。", "欲穷千里目，", "更上一层楼。"),
            author = "王之涣",
            dynasty = "唐",
            type = "五言绝句",
        ),
        Poem(
            id = -1008L,
            title = "梅花",
            content = listOf("墙角数枝梅，", "凌寒独自开。", "遥知不是雪，", "为有暗香来。"),
            author = "王安石",
            dynasty = "宋",
            type = "五言绝句",
        ),
        Poem(
            id = -1009L,
            title = "竹里馆",
            content = listOf("独坐幽篁里，", "弹琴复长啸。", "深林人不知，", "明月来相照。"),
            author = "王维",
            dynasty = "唐",
            type = "五言绝句",
        ),
        Poem(
            id = -1010L,
            title = "泊船瓜洲",
            content = listOf(
                "京口瓜洲一水间，",
                "钟山只隔数重山。",
                "春风又绿江南岸，",
                "明月何时照我还。",
            ),
            author = "王安石",
            dynasty = "宋",
            type = "七言绝句",
        ),
        Poem(
            id = -1011L,
            title = "使至塞上",
            content = listOf(
                "单车欲问边，属国过居延。",
                "征蓬出汉塞，归雁入胡天。",
                "大漠孤烟直，长河落日圆。",
                "萧关逢候骑，都护在燕然。",
            ),
            author = "王维",
            dynasty = "唐",
            type = "五言律诗",
        ),
        Poem(
            id = -1012L,
            title = "如梦令·常记溪亭日暮",
            content = listOf(
                "常记溪亭日暮，沉醉不知归路。",
                "兴尽晚回舟，误入藕花深处。",
                "争渡，争渡，惊起一滩鸥鹭。",
            ),
            author = "李清照",
            dynasty = "宋",
            type = "宋词",
        ),
    )

    /** 按日期稳定挑选一首「今日初遇卷」 */
    fun pickDailyStarter(): Poem {
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        return poems[dayOfYear % poems.size]
    }
}
