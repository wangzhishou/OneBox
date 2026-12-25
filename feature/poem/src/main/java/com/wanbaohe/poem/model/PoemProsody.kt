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

import androidx.compose.runtime.Immutable

/** 格律平仄分类 */
enum class ProsodyTone {
    /** 平声（阴平/阳平，绵长圆润） */
    PING,
    /** 仄声（上声/去声/入声，清脆短促） */
    ZE,
}

@Immutable
data class CharProsody(
    val tone: ProsodyTone,
    val isRhyme: Boolean,
    /** 映射到 D 大调古琴五声音阶（0..5：宫商角徵羽高宫） */
    val pitchIndex: Int,
)

/**
 * 零依赖本地格律分析与古琴音律映射引擎：
 * 1. 优先解析已对齐的带声调拼音（阴平/阳平 → 平，上声/去声 → 仄）；
 * 2. 未生成拼音时，对高频诗词字自动查内置声调表，并对标准五/七言绝句律诗用经典平仄格律兜底，
 *    确保任何诗词离线打开即可点亮平仄声律图谱与抚琴弹诗。
 */
object PoemProsodyAnalyzer {

    private val PING_VOWELS = setOf('ā', 'á', 'ē', 'é', 'ī', 'í', 'ō', 'ó', 'ū', 'ú', 'ǖ', 'ǘ')
    private val ZE_VOWELS = setOf('ǎ', 'à', 'ě', 'è', 'ǐ', 'ì', 'ǒ', 'ò', 'ǔ', 'ù', 'ǚ', 'ǜ')

    // 高频古诗词平声字表（一/二声为主，提升无拼音时的即时准确度）
    private const val COMMON_PING_CHARS =
        "明月光床前疑霜头思乡山川风花雪春秋冬江河湖海云烟天青白红黄蓝金银" +
            "人王君公卿侯生年时朝夕寒凉晴阴鸣啼飞归来去行游居留连城关楼台亭" +
            "舟帆船渔翁孤清闲幽深长远高空虚无何谁如相知情心愁忧离别杯酒歌琴" +
            "书诗文词章松竹梅兰荷莲桃梨杏柳枫梧桐芦荻洲沙汀波涛泉溪池塘林森" +
            "村家门窗帘灯烛香声闻看观望寻逢迎送回还东东西南北中初新残微轻柔" +
            "苍茫苍穹星辰银河银河边塞沙场胡天征蓬雁鸿鸥鹭猿鹤衣裳罗裙眉眼容" +
            "颜欢欣悠然茫然徘徊蹉跎玲珑婵娟逍遥凄凉萧条阑珊苍翠氤氲朦胧"

    // 高频古诗词仄声字表（三/四声及常见古入声字）
    private const val COMMON_ZE_CHARS =
        "月夜落日雪雨露雾电石木水火土草叶树果鸟兽虫鱼马牛羊犬鹿虎龙凤" +
            "地上上下左右前后内外远近大小多少高低早晚古今白黑绿紫碧翠赤朱黛" +
            "独绝灭寂静冷暖热湿干湿润暗淡破碎裂断尽歇去往坐卧立走过入出进退" +
            "举低望见听觉梦醒醉卧笑哭泣叹恨怨怒喜乐爱惜怜念忆想问语道说唱" +
            "客旅故旧老少幼女妇母父子弟妹友伴侣敌贼兵将帅士卒剑戟甲箭鼓角" +
            "寺庙院阁殿宇室屋瓦壁岸渡口径路道巷陌市井里邑郡县国世岁纪代" +
            "百千万亿半一二三四五六七八九十数点片缕阵声色味影迹痕印字句"

    private val pingSet: Set<Char> by lazy { COMMON_PING_CHARS.toSet() }
    private val zeSet: Set<Char> by lazy { COMMON_ZE_CHARS.toSet() }

    /**
     * 为每句诗的每个汉字计算平仄、韵脚与古琴五声音高。
     * @param lineChars 外层按句、内层按汉字
     * @param linePinyins 外层按句、内层按拼音（可为空或长度不匹配）
     */
    fun analyze(
        lineChars: List<List<String>>,
        linePinyins: List<List<String>>,
    ): List<List<CharProsody>> {
        val totalLines = lineChars.size
        return lineChars.mapIndexed { segIndex, chars ->
            val pinyins = linePinyins.getOrNull(segIndex).orEmpty()
            val isEvenLine = segIndex % 2 == 1
            val isFirstLineRhyme = segIndex == 0 && totalLines >= 4 && chars.isNotEmpty() &&
                detectTone(chars.last().firstOrNull(), pinyins.lastOrNull(), segIndex, chars.lastIndex, chars.size) == ProsodyTone.PING
            chars.mapIndexed { charIndex, chStr ->
                val ch = chStr.firstOrNull()
                val py = pinyins.getOrNull(charIndex)
                val tone = detectTone(ch, py, segIndex, charIndex, chars.size)
                val isLastChar = charIndex == chars.lastIndex
                val isRhyme = isLastChar && (isEvenLine || isFirstLineRhyme)
                val pitchIndex = mapToPentatonicPitch(
                    tone = tone,
                    segIndex = segIndex,
                    charIndex = charIndex,
                    lineLen = chars.size,
                    isRhyme = isRhyme,
                )
                CharProsody(
                    tone = tone,
                    isRhyme = isRhyme,
                    pitchIndex = pitchIndex,
                )
            }
        }
    }

    private fun detectTone(
        ch: Char?,
        pinyin: String?,
        segIndex: Int,
        charIndex: Int,
        lineLen: Int,
    ): ProsodyTone {
        if (!pinyin.isNullOrBlank()) {
            for (c in pinyin) {
                if (c in PING_VOWELS) return ProsodyTone.PING
                if (c in ZE_VOWELS) return ProsodyTone.ZE
            }
        }
        if (ch != null) {
            val inPing = ch in pingSet
            val inZe = ch in zeSet
            if (inPing && !inZe) return ProsodyTone.PING
            if (inZe && !inPing) return ProsodyTone.ZE
        }
        // 标准五言/七言近体诗格律参考兜底（仄起平收为主）
        return when (lineLen) {
            5 -> {
                val pattern = when (segIndex % 4) {
                    0 -> intArrayOf(1, 1, 0, 0, 1)
                    1 -> intArrayOf(0, 0, 1, 1, 0)
                    2 -> intArrayOf(0, 0, 0, 1, 1)
                    else -> intArrayOf(1, 1, 1, 0, 0)
                }
                if (pattern[charIndex % 5] == 0) ProsodyTone.PING else ProsodyTone.ZE
            }
            7 -> {
                val pattern = when (segIndex % 4) {
                    0 -> intArrayOf(0, 0, 1, 1, 0, 0, 1)
                    1 -> intArrayOf(1, 1, 0, 0, 1, 1, 0)
                    2 -> intArrayOf(1, 1, 0, 0, 0, 1, 1)
                    else -> intArrayOf(0, 0, 1, 1, 1, 0, 0)
                }
                if (pattern[charIndex % 7] == 0) ProsodyTone.PING else ProsodyTone.ZE
            }
            else -> if ((segIndex + charIndex) % 2 == 0) ProsodyTone.PING else ProsodyTone.ZE
        }
    }

    /**
     * 将平仄与句中位置映射到 D 大调五声音阶（0 宫 / 1 商 / 2 角 / 3 徵 / 4 羽 / 5 高宫）：
     * - 平声偏向稳定舒展的 宫(0) / 角(2) / 徵(3)
     * - 仄声偏向灵动抑扬的 商(1) / 羽(4) / 高宫(5)
     * - 韵脚收束回归 宫(0) 或 徵(3)，形成古琴吟诵的自然落音感
     */
    private fun mapToPentatonicPitch(
        tone: ProsodyTone,
        segIndex: Int,
        charIndex: Int,
        lineLen: Int,
        isRhyme: Boolean,
    ): Int {
        if (isRhyme) {
            return if (segIndex % 4 == 3) 0 else 3
        }
        val pingScale = intArrayOf(0, 2, 3, 2, 0)
        val zeScale = intArrayOf(1, 4, 5, 4, 1)
        val idx = (segIndex * 2 + charIndex) % 5
        return if (tone == ProsodyTone.PING) {
            pingScale[idx]
        } else {
            zeScale[idx]
        }.coerceIn(0, 5)
    }
}
