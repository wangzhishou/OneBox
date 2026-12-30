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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.ai.agent.routing

import com.shifenmiao.model.ai.tool.ToolCatalogItem
import com.shifenmiao.model.ai.tool.ToolCategory
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Represents one distinct user query token and its colloquial domain aliases.
 * Scoring takes the best single match per concept (never summing synonym clones).
 */
data class QueryConcept(
    val primary: String,
    val aliases: Set<String> = emptySet(),
    val isDictionaryTerm: Boolean = false,
)

/**
 * Expands colloquial user tokens into normalized bilingual domain concepts.
 * Abstracted behind an interface so domain dictionaries or on-device embeddings can extend it.
 */
interface ToolSynonymExpander {
    fun expandConcepts(tokens: Collection<String>): List<QueryConcept>
    fun isKnownTerm(term: String): Boolean = false
}

@Singleton
class DefaultToolSynonymExpander @Inject constructor() : ToolSynonymExpander {

    override fun isKnownTerm(term: String): Boolean = term.lowercase() in SYNONYM_INDEX

    override fun expandConcepts(tokens: Collection<String>): List<QueryConcept> {
        val normalized = tokens.asSequence()
            .map { it.trim().lowercase() }
            .filter { it.length >= 2 }
            .distinct()
            .toList()

        return normalized.map { token ->
            val aliases = LinkedHashSet<String>()
            val inDict = token in SYNONYM_INDEX
            SYNONYM_INDEX[token]?.forEach { group ->
                group.forEach { alias ->
                    if (alias != token) aliases += alias
                }
            }
            QueryConcept(primary = token, aliases = aliases, isDictionaryTerm = inDict)
        }
    }

    private companion object {
        // Keep terms domain-specific; avoid broad words like "size", "format", "record", "card", "task", "http", "file"
        // that cause false positives on casual explanations.
        val SYNONYM_GROUPS: List<List<String>> = listOf(
            // Image & visual tools
            listOf("图片", "照片", "相片", "图像", "image", "photo", "picture"),
            listOf("压缩", "变小", "瘦身", "compress", "resize", "shrink"),
            listOf("水印", "watermark"),
            listOf("转格式", "转成", "png", "jpg", "jpeg", "webp", "heic", "convert_image"),
            listOf("exif", "拍摄信息", "照片元数据"),
            listOf("二维码", "条形码", "扫码", "qrcode", "barcode"),
            listOf("画图", "生图", "生成图片", "ai绘画", "generate_image"),
            listOf("文字卡", "金句卡", "text_card"),
            // PDF & File
            listOf("pdf", "图片转pdf", "pdf转图"),
            listOf("文件夹", "目录", "folder", "workspace", "browse_files"),
            listOf("重命名", "批量改名", "改名", "rename", "batch_rename"),
            listOf("解压", "压缩包", "unzip", "archive"),
            listOf("搜索文件", "查找文件", "glob_files", "grep_files"),
            // Video & Audio
            listOf("视频", "剪辑", "裁剪视频", "提取音频", "video", "trim_video", "extract_audio", "mp4", "mp3"),
            listOf("朗读", "念出来", "播报", "tts", "read_text_aloud"),
            // Life & Personal records
            listOf("记账", "花销", "消费", "支出", "收入", "账单", "开销", "bookkeeping", "expense", "budget"),
            listOf("待办", "待办事项", "清单", "todo", "manage_todo"),
            listOf("日程", "行程", "日历", "schedule", "calendar"),
            listOf("习惯", "打卡", "签到", "habit", "check_in"),
            listOf("生理期", "经期", "大姨妈", "例假", "月经", "period"),
            listOf("健康记录", "体重", "血压", "心率", "血糖", "体检", "health_record"),
            listOf("收纳", "东西放哪", "居家物品", "放哪了", "household", "inventory"),
            listOf("倒数日", "纪念日", "里程碑", "countdown", "milestone", "lifetime"),
            listOf("笔记", "备忘录", "记下来", "create_note", "memo"),
            listOf("书签", "收藏网址", "bookmark"),
            listOf("提词器", "台词", "teleprompter"),
            // Lookup, culture & utility
            listOf("快递", "物流", "包裹", "单号", "运单", "express", "parcel", "delivery"),
            listOf("天气", "气温", "下雨", "温度", "weather", "forecast"),
            listOf("农历", "黄历", "宜忌", "吉日", "八字", "命理", "lunar", "bazi", "auspicious"),
            listOf("星座", "运势", "星盘", "合盘", "constellation", "horoscope"),
            listOf("生肖", "属相", "zodiac"),
            listOf("诗词", "古诗", "唐诗", "宋词", "poem", "poetry"),
            listOf("配色", "色板", "调色", "palette"),
            listOf("转盘", "抽签", "吃什么", "decision_wheel"),
            listOf("校验", "哈希", "md5", "sha256", "checksum"),
            listOf("base64", "base64编码", "base64解码"),
            listOf("ai检测", "鉴伪", "detect_ai"),
            // Network, browser & automation
            listOf("网页", "抓取网页", "webpage", "browser_navigate", "search_web"),
            listOf("下载文件", "download_file"),
            listOf("点屏幕", "自动操作", "自动化", "automate_ui", "act_on_ui"),
            // Settings & AI config (keep each setting tool in its own group to avoid cross-stealing)
            listOf("主题设置", "换主题", "配色主题", "theme_setting"),
            listOf("深色模式", "暗黑模式", "夜间模式", "night_mode"),
            listOf("字体大小", "字号", "调字号", "font_scale"),
            listOf("切换模型", "switch_ai_model"),
            // Board games
            listOf("象棋", "五子棋", "国际象棋", "下棋", "xiangqi", "gomoku", "chess"),
        )

        val SYNONYM_INDEX: Map<String, List<List<String>>> = buildMap<String, MutableList<List<String>>> {
            for (group in SYNONYM_GROUPS) {
                val normalized = group.map { it.lowercase() }
                for (term in normalized) {
                    getOrPut(term) { mutableListOf() }.add(normalized)
                }
            }
        }
    }
}

data class ScoredToolMatch(
    val tool: ToolCatalogItem,
    val score: Double,
    val strongConceptHits: Int = 0,
)

/**
 * Unified, lightweight query-to-tool matcher shared by Turn-0 [ToolPreRouter]
 * and [com.shifenmiao.ai.agent.tool.builtin.DiscoverToolsTool].
 */
@Singleton
class ToolQueryMatcher @Inject constructor(
    private val synonymExpander: ToolSynonymExpander,
) {
    fun rankByQuery(
        tools: List<ToolCatalogItem>,
        rawQuery: String,
        category: ToolCategory? = null,
        limit: Int = 8,
        minScore: Double = 0.0,
    ): List<ScoredToolMatch> {
        val tokens = tokenize(rawQuery)
        return rankConcepts(
            tools = tools,
            rawTokens = tokens,
            category = category,
            limit = limit,
            minScore = minScore,
        )
    }

    fun rankByKeywords(
        tools: List<ToolCatalogItem>,
        keywords: List<String>,
        category: ToolCategory? = null,
        limit: Int = 8,
        minScore: Double = 0.0,
    ): List<ScoredToolMatch> {
        val tokens = keywords.flatMap { kw ->
            val trimmed = kw.trim()
            if (trimmed.isEmpty()) emptyList() else buildList {
                add(trimmed.lowercase())
                addAll(tokenize(trimmed))
            }
        }.distinct()

        return rankConcepts(
            tools = tools,
            rawTokens = tokens,
            category = category,
            limit = limit,
            minScore = minScore,
        )
    }

    private fun rankConcepts(
        tools: List<ToolCatalogItem>,
        rawTokens: List<String>,
        category: ToolCategory?,
        limit: Int,
        minScore: Double,
    ): List<ScoredToolMatch> {
        val filtered = if (category != null) {
            tools.filter { it.category == category }
        } else {
            tools
        }
        if (filtered.isEmpty()) return emptyList()

        if (rawTokens.isEmpty()) {
            return filtered
                .sortedWith(compareBy<ToolCatalogItem> { it.sortOrder }.thenBy { it.title })
                .take(limit.coerceAtLeast(1))
                .map { ScoredToolMatch(it, 1.0, strongConceptHits = 1) }
        }

        val concepts = synonymExpander.expandConcepts(rawTokens)
        if (concepts.isEmpty()) return emptyList()

        return filtered.asSequence()
            .map { tool -> scoreTool(tool, concepts) }
            .filter { it.score > minScore }
            .sortedWith(
                compareByDescending<ScoredToolMatch> { it.score }
                    .thenBy { it.tool.sortOrder }
                    .thenBy { it.tool.title }
            )
            .take(limit.coerceAtLeast(1))
            .toList()
    }

    private fun scoreTool(
        tool: ToolCatalogItem,
        concepts: List<QueryConcept>,
    ): ScoredToolMatch {
        var score = 0.0
        var strongConceptHits = 0

        val nameLower = tool.name.lowercase()
        val nameParts = nameLower.split('_', '-').toSet()
        val titleLower = tool.title.lowercase()
        val summaryLower = tool.summary.lowercase()
        val descLower = tool.description.lowercase()
        val keywordsLower = tool.keywords.map { it.lowercase() }
        val examplesLower = tool.examples.map { it.lowercase() }

        // Track already-credited character spans so overlapping CJK bigrams hitting the same
        // substring in title/summary/description cannot double-count.
        val creditedTitleSpans = mutableListOf<IntRange>()
        val creditedSummarySpans = mutableListOf<IntRange>()
        val creditedDescSpans = mutableListOf<IntRange>()

        fun matchNonOverlapping(text: String, term: String, spans: MutableList<IntRange>): Boolean {
            var start = text.indexOf(term)
            while (start >= 0) {
                val range = start until (start + term.length)
                val overlaps = spans.any { existing -> range.first <= existing.last && existing.first <= range.last }
                if (!overlaps) {
                    spans += range
                    return true
                }
                start = text.indexOf(term, start + 1)
            }
            return false
        }

        fun singleTermScore(term: String, recordSpans: Boolean): Double {
            if (term.length < 2) return 0.0
            var s = 0.0
            when {
                nameLower == term -> s += 6.0
                term in nameParts -> s += 4.2
                nameLower.contains(term) -> s += 3.0
            }
            val titleHit = if (recordSpans) {
                matchNonOverlapping(titleLower, term, creditedTitleSpans)
            } else {
                titleLower.contains(term)
            }
            if (titleHit) s += 3.2
            if (keywordsLower.any { it == term }) {
                s += 3.0
            } else if (keywordsLower.any { it.contains(term) }) {
                s += 1.8
            }
            val summaryHit = if (recordSpans) {
                matchNonOverlapping(summaryLower, term, creditedSummarySpans)
            } else {
                summaryLower.contains(term)
            }
            if (summaryHit) s += 1.2

            val descHit = if (recordSpans) {
                matchNonOverlapping(descLower, term, creditedDescSpans)
            } else {
                descLower.contains(term)
            }
            if (descHit) s += 0.6

            if (examplesLower.any { it.contains(term) }) s += 0.5
            return s
        }

        // Score dictionary/longer terms first so they claim text spans before fallback CJK bigrams.
        val orderedConcepts = concepts.sortedWith(
            compareByDescending<QueryConcept> { it.isDictionaryTerm }
                .thenByDescending { it.primary.length }
        )

        for (concept in orderedConcepts) {
            var bestForConcept = singleTermScore(concept.primary, recordSpans = true)
            for (alias in concept.aliases) {
                val aliasScore = singleTermScore(alias, recordSpans = false) * ALIAS_WEIGHT
                if (aliasScore > bestForConcept) {
                    bestForConcept = aliasScore
                }
            }
            if (bestForConcept > 0.0) {
                score += bestForConcept
                if (bestForConcept >= STRONG_CONCEPT_THRESHOLD) {
                    strongConceptHits++
                }
            }
        }

        // Synergy bonus only when 2+ distinct strong concepts hit (e.g. name/title/keyword match),
        // preventing weak summary/description word overlaps from inflating scores.
        if (strongConceptHits >= 2) {
            score += minOf(strongConceptHits, 4) * 0.9
        }
        return ScoredToolMatch(tool = tool, score = score, strongConceptHits = strongConceptHits)
    }

    internal fun tokenize(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val result = LinkedHashSet<String>()
        val lower = text.trim().lowercase()

        ASCII_TOKEN_REGEX.findAll(lower).forEach { match ->
            val word = match.value
            if (word.length >= 2 && word !in STOP_WORDS) {
                result += word
                if ('_' in word) {
                    word.split('_').filter { it.length >= 2 && it !in STOP_WORDS }.forEach { result += it }
                }
            }
        }

        CJK_RUN_REGEX.findAll(lower).forEach { match ->
            val run = match.value
            if (run.length in 2..4 && run !in STOP_WORDS) {
                result += run
            }
            // Extract known dictionary terms (length 2..4) first; only emit fallback bigrams
            // (avoiding arbitrary overlapping trigrams like "文件大"/"件大小").
            for (len in 4 downTo 2) {
                if (run.length < len) continue
                for (i in 0..run.length - len) {
                    val sub = run.substring(i, i + len)
                    if (synonymExpander.isKnownTerm(sub)) {
                        result += sub
                    }
                }
            }
            if (run.length >= 2) {
                for (i in 0..run.length - 2) {
                    val bigram = run.substring(i, i + 2)
                    if (bigram !in STOP_WORDS) result += bigram
                }
            }
        }

        return result.toList()
    }

    private companion object {
        const val ALIAS_WEIGHT = 0.70
        const val STRONG_CONCEPT_THRESHOLD = 2.4
        val ASCII_TOKEN_REGEX = Regex("[a-z0-9_]{2,}")
        val CJK_RUN_REGEX = Regex("[\\u4e00-\\u9fff]{2,}")

        val STOP_WORDS = setOf(
            "the", "and", "for", "with", "this", "that", "from", "have", "what", "can", "you", "help", "please",
            "is", "are", "how", "why", "does", "about", "explain", "tell", "show",
            "帮我", "一下", "可以", "怎么", "什么", "这个", "那个", "现在", "今天", "一个", "我的", "给我", "能否", "请问", "是多少",
        )
    }
}
