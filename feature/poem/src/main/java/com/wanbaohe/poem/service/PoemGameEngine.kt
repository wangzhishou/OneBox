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

package com.wanbaohe.poem.service

import androidx.compose.runtime.Immutable
import com.wanbaohe.poem.model.Poem
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 飞花令单回合记录 */
@Immutable
data class FeihuaTurn(
    val speakerIsUser: Boolean,
    val verse: String,
    val title: String,
    val author: String,
    val poemId: Long? = null,
    val verifiedByLibrary: Boolean = true,
)

/** 点字成诗残卷题目 */
@Immutable
data class VerseMosaicPuzzle(
    val targetVerse: String,
    val targetChars: List<String>,
    val tiles: List<String>,
    val title: String,
    val author: String,
    val dynasty: String,
    val poemId: Long? = null,
)

/** 飞花令提交校验结果 */
sealed interface FeihuaSubmitResult {
    data class Accepted(
        val userTurn: FeihuaTurn,
        val botTurn: FeihuaTurn?,
    ) : FeihuaSubmitResult

    data class Rejected(val reason: FeihuaRejectReason) : FeihuaSubmitResult
}

enum class FeihuaRejectReason {
    EMPTY,
    MISSING_KEYWORD,
    TOO_SHORT,
    DUPLICATE,
}

/**
 * 诗词「风雅游乐场」核心引擎（飞花令雅集 + 点字成诗残卷）：
 * - 离线 SQLite 就绪时自动从 34 万首全量库实时抽题与验真；
 * - 未下载离线库时无缝回退内置百句精选名句库，保证零门槛即开即玩。
 */
@Singleton
class PoemGameEngine @Inject constructor(
    private val poemService: PoemService,
) {

    /** 飞花令开局：由诗童先出一句含 [keyword] 的经典诗句 */
    suspend fun startFeihua(keyword: String): FeihuaTurn = withContext(Dispatchers.IO) {
        val candidates = findCandidatesForKeyword(keyword, usedNormalized = emptySet())
        candidates.randomOrNull() ?: FeihuaTurn(
            speakerIsUser = false,
            verse = "举头望明月",
            title = "静夜思",
            author = "李白",
            poemId = -1001L,
        )
    }

    /** 校验用户接句并生成诗童反击 */
    suspend fun submitFeihua(
        keyword: String,
        rawInput: String,
        history: List<FeihuaTurn>,
    ): FeihuaSubmitResult = withContext(Dispatchers.IO) {
        val clean = rawInput.trim().replace(Regex("[\\s，。！？；、,.!?;《》「」]"), "")
        if (clean.isEmpty()) return@withContext FeihuaSubmitResult.Rejected(FeihuaRejectReason.EMPTY)
        if (!clean.contains(keyword)) {
            return@withContext FeihuaSubmitResult.Rejected(FeihuaRejectReason.MISSING_KEYWORD)
        }
        if (clean.length < 4) {
            return@withContext FeihuaSubmitResult.Rejected(FeihuaRejectReason.TOO_SHORT)
        }
        val usedNormalized = history.map { normalizeVerse(it.verse) }.toMutableSet()
        if (clean in usedNormalized) {
            return@withContext FeihuaSubmitResult.Rejected(FeihuaRejectReason.DUPLICATE)
        }

        // 尝试从内置名句或离线 SQLite 反查出处（即使未查到原诗也允许用户原创/生僻句通过，保持畅快体验）
        val matched = lookupVerseOrigin(clean)
        val userTurn = FeihuaTurn(
            speakerIsUser = true,
            verse = rawInput.trim(),
            title = matched?.title.orEmpty(),
            author = matched?.author.orEmpty(),
            poemId = matched?.poemId,
            verifiedByLibrary = matched != null,
        )
        usedNormalized += clean

        val botCandidates = findCandidatesForKeyword(keyword, usedNormalized)
        val botTurn = botCandidates.randomOrNull()
        FeihuaSubmitResult.Accepted(userTurn = userTurn, botTurn = botTurn)
    }

    /** 飞花令提示：为玩家找一句尚未用过的含 [keyword] 名句 */
    suspend fun hintFeihua(keyword: String, history: List<FeihuaTurn>): FeihuaTurn? = withContext(Dispatchers.IO) {
        val used = history.map { normalizeVerse(it.verse) }.toSet()
        findCandidatesForKeyword(keyword, used).randomOrNull()
    }

    /** 生成一题「点字成诗」九宫/十二宫残卷 */
    suspend fun nextMosaicPuzzle(excludeVerses: Set<String> = emptySet()): VerseMosaicPuzzle = withContext(Dispatchers.IO) {
        // 离线库就绪时 50% 概率从离线库鲜活抽题，50% 从传世名句抽题，兼顾熟悉感与探索感
        val offlineCandidate = if (poemService.isOfflineLibraryReady() && Random.nextBoolean()) {
            sampleOfflineMosaicVerse(excludeVerses)
        } else {
            null
        }
        val picked = offlineCandidate
            ?: CURATED_VERSES.filter { it.verse !in excludeVerses && it.verse.length in 5..7 }.randomOrNull()
            ?: CURATED_VERSES.random()

        val targetChars = picked.verse.map { it.toString() }
        val gridCount = if (targetChars.size <= 5) 9 else 12
        val distractorNeeded = (gridCount - targetChars.size).coerceAtLeast(2)
        val targetSet = targetChars.toSet()
        val distractors = DISTRACTOR_POOL
            .filter { it !in targetSet }
            .shuffled()
            .take(distractorNeeded)
        val tiles = (targetChars + distractors).shuffled()

        VerseMosaicPuzzle(
            targetVerse = picked.verse,
            targetChars = targetChars,
            tiles = tiles,
            title = picked.title,
            author = picked.author,
            dynasty = picked.dynasty,
            poemId = picked.poemId,
        )
    }

    private suspend fun sampleOfflineMosaicVerse(excludeVerses: Set<String>): CuratedVerse? {
        repeat(4) {
            val poem = poemService.fetchRandomPoem(recordLog = false).getOrNull() ?: return@repeat
            val clause = extractBestClause(poem) ?: return@repeat
            if (clause.length in 5..7 && clause !in excludeVerses) {
                return CuratedVerse(
                    verse = clause,
                    title = poem.title,
                    author = poem.author,
                    dynasty = poem.dynasty,
                    poemId = poem.id,
                )
            }
        }
        return null
    }

    private suspend fun findCandidatesForKeyword(
        keyword: String,
        usedNormalized: Set<String>,
    ): List<FeihuaTurn> {
        val result = mutableListOf<FeihuaTurn>()

        // 1. 优先汇总精选传世名句
        CURATED_VERSES
            .filter { it.verse.contains(keyword) && normalizeVerse(it.verse) !in usedNormalized }
            .forEach { v ->
                result += FeihuaTurn(
                    speakerIsUser = false,
                    verse = v.verse,
                    title = v.title,
                    author = v.author,
                    poemId = v.poemId,
                )
            }

        // 2. 若本地离线库已就绪，动态补充更多鲜活诗句
        if (poemService.isOfflineLibraryReady()) {
            val poems = poemService.searchPoems(query = keyword, limit = 18).getOrNull().orEmpty()
            poems.forEach { poem ->
                val clause = extractClauseContaining(poem, keyword) ?: return@forEach
                val norm = normalizeVerse(clause)
                if (norm !in usedNormalized && result.none { normalizeVerse(it.verse) == norm }) {
                    result += FeihuaTurn(
                        speakerIsUser = false,
                        verse = clause,
                        title = poem.title,
                        author = poem.author,
                        poemId = poem.id,
                    )
                }
            }
        }
        return result
    }

    private suspend fun lookupVerseOrigin(normalizedInput: String): CuratedVerse? {
        CURATED_VERSES.firstOrNull { normalizeVerse(it.verse).contains(normalizedInput) || normalizedInput.contains(normalizeVerse(it.verse)) }
            ?.let { return it }
        if (poemService.isOfflineLibraryReady() && normalizedInput.length >= 4) {
            val query = normalizedInput.take(6)
            val hit = poemService.searchPoems(query = query, limit = 5).getOrNull()?.firstOrNull()
            if (hit != null) {
                return CuratedVerse(
                    verse = normalizedInput,
                    title = hit.title,
                    author = hit.author,
                    dynasty = hit.dynasty,
                    poemId = hit.id,
                )
            }
        }
        return null
    }

    private fun extractClauseContaining(poem: Poem, keyword: String): String? {
        poem.content.forEach { line ->
            line.split(Regex("[，。！？；,.!?;]"))
                .map { it.trim() }
                .firstOrNull { it.length in 5..9 && it.contains(keyword) }
                ?.let { return it }
        }
        return null
    }

    private fun extractBestClause(poem: Poem): String? {
        val clauses = poem.content.flatMap { line ->
            line.split(Regex("[，。！？；,.!?;]"))
                .map { it.trim() }
                .filter { it.length in 5..7 && it.all { ch -> ch.isLetter() } }
        }
        return clauses.randomOrNull()
    }

    private fun normalizeVerse(text: String): String =
        text.trim().replace(Regex("[\\s，。！？；、,.!?;《》「」]"), "")

    private data class CuratedVerse(
        val verse: String,
        val title: String,
        val author: String,
        val dynasty: String = "唐",
        val poemId: Long? = null,
    )

    companion object {
        val FEIHUA_KEYWORDS: List<String> = listOf(
            "月", "花", "风", "雪", "山", "春", "秋", "水", "酒", "梦",
        )

        private val DISTRACTOR_POOL: List<String> = listOf(
            "风", "花", "雪", "月", "山", "水", "云", "烟", "雨", "霜",
            "春", "秋", "寒", "梅", "竹", "松", "柳", "舟", "江", "海",
            "天", "星", "光", "影", "声", "梦", "酒", "琴", "书", "归",
            "清", "幽", "深", "远", "孤", "明", "白", "青", "红", "绿",
        )

        /** 传世名句内置库：覆盖全部 10 个飞花令意象，离线未下载也能畅玩 */
        private val CURATED_VERSES: List<CuratedVerse> = listOf(
            // 月
            CuratedVerse("床前明月光", "静夜思", "李白", "唐", -1001L),
            CuratedVerse("举头望明月", "静夜思", "李白", "唐", -1001L),
            CuratedVerse("明月松间照", "山居秋暝", "王维", "唐", -1004L),
            CuratedVerse("明月来相照", "竹里馆", "王维", "唐", -1009L),
            CuratedVerse("月落乌啼霜满天", "枫桥夜泊", "张继", "唐", -1006L),
            CuratedVerse("明月何时照我还", "泊船瓜洲", "王安石", "宋", -1010L),
            CuratedVerse("海上生明月", "望月怀远", "张九龄", "唐"),
            CuratedVerse("秦时明月汉时关", "出塞", "王昌龄", "唐"),
            CuratedVerse("但愿人长久", "水调歌头", "苏轼", "宋"),
            CuratedVerse("千里共婵娟", "水调歌头", "苏轼", "宋"),
            CuratedVerse("明月几时有", "水调歌头", "苏轼", "宋"),
            CuratedVerse("月出惊山鸟", "鸟鸣涧", "王维", "唐"),
            // 花
            CuratedVerse("花落知多少", "春晓", "孟浩然", "唐", -1003L),
            CuratedVerse("感时花溅泪", "春望", "杜甫", "唐"),
            CuratedVerse("人面桃花相映红", "题都城南庄", "崔护", "唐"),
            CuratedVerse("乱花渐欲迷人眼", "钱塘湖春行", "白居易", "唐"),
            CuratedVerse("落红不是无情物", "己亥杂诗", "龚自珍", "清"),
            CuratedVerse("无可奈何花落去", "浣溪沙", "晏殊", "宋"),
            CuratedVerse("人闲桂花落", "鸟鸣涧", "王维", "唐"),
            CuratedVerse("忽如一夜春风来", "白雪歌送武判官归京", "岑参", "唐"),
            CuratedVerse("千树万树梨花开", "白雪歌送武判官归京", "岑参", "唐"),
            CuratedVerse("误入藕花深处", "如梦令", "李清照", "宋", -1012L),
            // 风
            CuratedVerse("夜来风雨声", "春晓", "孟浩然", "唐", -1003L),
            CuratedVerse("春风又绿江南岸", "泊船瓜洲", "王安石", "宋", -1010L),
            CuratedVerse("长风破浪会有时", "行路难", "李白", "唐"),
            CuratedVerse("不知细叶谁裁出", "咏柳", "贺知章", "唐"),
            CuratedVerse("二月春风似剪刀", "咏柳", "贺知章", "唐"),
            CuratedVerse("春风得意马蹄疾", "登科后", "孟郊", "唐"),
            CuratedVerse("相见时难别亦难", "无题", "李商隐", "唐"),
            CuratedVerse("东风无力百花残", "无题", "李商隐", "唐"),
            CuratedVerse("大风起兮云飞扬", "大风歌", "刘邦", "汉"),
            // 雪
            CuratedVerse("独钓寒江雪", "江雪", "柳宗元", "唐", -1002L),
            CuratedVerse("遥知不是雪", "梅花", "王安石", "宋", -1008L),
            CuratedVerse("窗含西岭千秋雪", "绝句", "杜甫", "唐"),
            CuratedVerse("柴门闻犬吠", "逢雪宿芙蓉山主人", "刘长卿", "唐"),
            CuratedVerse("风雪夜归人", "逢雪宿芙蓉山主人", "刘长卿", "唐"),
            CuratedVerse("晚来天欲雪", "问刘十九", "白居易", "唐"),
            CuratedVerse("孤舟蓑笠翁", "江雪", "柳宗元", "唐", -1002L),
            // 山
            CuratedVerse("千山鸟飞绝", "江雪", "柳宗元", "唐", -1002L),
            CuratedVerse("空山新雨后", "山居秋暝", "王维", "唐", -1004L),
            CuratedVerse("白日依山尽", "登鹳雀楼", "王之涣", "唐", -1007L),
            CuratedVerse("山色空蒙雨亦奇", "饮湖上初晴后雨", "苏轼", "宋", -1005L),
            CuratedVerse("会当凌绝顶", "望岳", "杜甫", "唐"),
            CuratedVerse("一览众山小", "望岳", "杜甫", "唐"),
            CuratedVerse("两岸青山相对出", "望天门山", "李白", "唐"),
            CuratedVerse("采菊东篱下", "饮酒", "陶渊明", "晋"),
            CuratedVerse("悠然见南山", "饮酒", "陶渊明", "晋"),
            CuratedVerse("不识庐山真面目", "题西林壁", "苏轼", "宋"),
            // 春
            CuratedVerse("春眠不觉晓", "春晓", "孟浩然", "唐", -1003L),
            CuratedVerse("野火烧不尽", "赋得古原草送别", "白居易", "唐"),
            CuratedVerse("春风吹又生", "赋得古原草送别", "白居易", "唐"),
            CuratedVerse("春江水暖鸭先知", "惠崇春江晚景", "苏轼", "宋"),
            CuratedVerse("红豆生南国", "相思", "王维", "唐"),
            CuratedVerse("春来发几枝", "相思", "王维", "唐"),
            CuratedVerse("随风潜入夜", "春夜喜雨", "杜甫", "唐"),
            CuratedVerse("润物细无声", "春夜喜雨", "杜甫", "唐"),
            // 秋
            CuratedVerse("天气晚来秋", "山居秋暝", "王维", "唐", -1004L),
            CuratedVerse("停车坐爱枫林晚", "山行", "杜牧", "唐"),
            CuratedVerse("霜叶红于二月花", "山行", "杜牧", "唐"),
            CuratedVerse("自古逢秋悲寂寥", "秋词", "刘禹锡", "唐"),
            CuratedVerse("我言秋日胜春朝", "秋词", "刘禹锡", "唐"),
            CuratedVerse("落霞与孤鹜齐飞", "滕王阁序", "王勃", "唐"),
            CuratedVerse("秋水共长天一色", "滕王阁序", "王勃", "唐"),
            // 水
            CuratedVerse("水光潋滟晴方好", "饮湖上初晴后雨", "苏轼", "宋", -1005L),
            CuratedVerse("黄河入海流", "登鹳雀楼", "王之涣", "唐", -1007L),
            CuratedVerse("清泉石上流", "山居秋暝", "王维", "唐", -1004L),
            CuratedVerse("桃花潭水深千尺", "赠汪伦", "李白", "唐"),
            CuratedVerse("小桥流水人家", "天净沙·秋思", "马致远", "元"),
            CuratedVerse("山重水复疑无路", "游山西村", "陆游", "宋"),
            CuratedVerse("柳暗花明又一村", "游山西村", "陆游", "宋"),
            // 酒
            CuratedVerse("劝君更尽一杯酒", "送元二使安西", "王维", "唐"),
            CuratedVerse("西出阳关无故人", "送元二使安西", "王维", "唐"),
            CuratedVerse("人生得意须尽欢", "将进酒", "李白", "唐"),
            CuratedVerse("莫使金樽空对月", "将进酒", "李白", "唐"),
            CuratedVerse("能饮一杯无", "问刘十九", "白居易", "唐"),
            CuratedVerse("葡萄美酒夜光杯", "凉州词", "王翰", "唐"),
            CuratedVerse("借问酒家何处有", "清明", "杜牧", "唐"),
            // 梦
            CuratedVerse("夜阑卧听风吹雨", "十一月四日风雨大作", "陆游", "宋"),
            CuratedVerse("铁马冰河入梦来", "十一月四日风雨大作", "陆游", "宋"),
            CuratedVerse("庄生晓梦迷蝴蝶", "锦瑟", "李商隐", "唐"),
            CuratedVerse("醉里挑灯看剑", "破阵子", "辛弃疾", "宋"),
            CuratedVerse("梦回吹角连营", "破阵子", "辛弃疾", "宋"),
            CuratedVerse("我欲因之梦吴越", "梦游天姥吟留别", "李白", "唐"),
            // 塞外及其他名句
            CuratedVerse("大漠孤烟直", "使至塞上", "王维", "唐", -1011L),
            CuratedVerse("长河落日圆", "使至塞上", "王维", "唐", -1011L),
            CuratedVerse("欲穷千里目", "登鹳雀楼", "王之涣", "唐", -1007L),
            CuratedVerse("更上一层楼", "登鹳雀楼", "王之涣", "唐", -1007L),
        )
    }
}
