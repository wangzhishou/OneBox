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
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.passwordvault.util

import java.security.SecureRandom
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ln

enum class PasswordGeneratorMode {
    RANDOM,
    PASSPHRASE,
}

/**
 * 随机字符密码生成选项。
 */
data class PasswordGeneratorOptions(
    val length: Int = 16,
    val includeUppercase: Boolean = true,
    val includeLowercase: Boolean = true,
    val includeDigits: Boolean = true,
    val includeSymbols: Boolean = true,
    val excludeAmbiguous: Boolean = true,
) {
    init {
        require(length in 4..128) { "length must be in 4..128" }
    }

    val isValid: Boolean
        get() = includeUppercase || includeLowercase || includeDigits || includeSymbols
}

/**
 * 易记词组（Passphrase）生成选项。
 */
data class PassphraseOptions(
    val wordCount: Int = 5,
    val separator: String = "-",
    val capitalize: Boolean = true,
    val includeNumber: Boolean = true,
) {
    init {
        require(wordCount in 3..8) { "wordCount must be in 3..8" }
    }
}

/**
 * 密码保险箱密码生成器（支持「随机强密码」与「易记词组 Passphrase」双模式）。
 *
 * - 随机模式确保勾选的每类字符至少出现 1 次，并经 [SecureRandom] Fisher-Yates 均匀洗牌；
 * - 词组模式内置 512 个高频易拼写英文单词（每词 9 bit 熵），零外部资源依赖；
 * - 提供实时熵值（bit）估算，用于界面强度可视化。
 */
@Singleton
class PasswordGenerator @Inject constructor() {

    private val random: SecureRandom = SecureRandom()

    fun generate(options: PasswordGeneratorOptions = PasswordGeneratorOptions()): String {
        if (!options.isValid) return ""

        val filteredPools = buildPools(options)
        if (filteredPools.isEmpty()) return ""

        val combined = filteredPools.joinToString(separator = "")
        val chars = CharArray(options.length)
        var idx = 0

        // 保证勾选的每一类字符至少出现一次（当长度 >= 类别数时）
        for (pool in filteredPools) {
            if (idx >= options.length) break
            chars[idx++] = pool[random.nextInt(pool.length)]
        }

        // 其余位置从合并字符池均匀抽取
        while (idx < options.length) {
            chars[idx++] = combined[random.nextInt(combined.length)]
        }

        // Fisher-Yates 洗牌，消除固定前几位类别顺序偏差
        for (i in chars.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }

        return String(chars)
    }

    fun generatePassphrase(options: PassphraseOptions = PassphraseOptions()): String {
        val numberIndex = if (options.includeNumber) random.nextInt(options.wordCount) else -1
        val words = List(options.wordCount) { index ->
            val raw = WORDLIST[random.nextInt(WORDLIST.size)]
            val formatted = if (options.capitalize) {
                raw.replaceFirstChar { it.titlecase(Locale.US) }
            } else {
                raw
            }
            if (index == numberIndex) {
                formatted + random.nextInt(100).toString().padStart(2, '0')
            } else {
                formatted
            }
        }
        return words.joinToString(separator = options.separator)
    }

    fun estimateEntropyBits(options: PasswordGeneratorOptions): Double {
        if (!options.isValid) return 0.0
        val poolSize = buildPools(options).sumOf { it.length }
        if (poolSize <= 1) return 0.0
        return options.length * log2(poolSize.toDouble())
    }

    fun estimateEntropyBits(options: PassphraseOptions): Double {
        val wordBits = options.wordCount * log2(WORDLIST.size.toDouble())
        val numberBits = if (options.includeNumber) {
            log2(100.0) + log2(options.wordCount.toDouble())
        } else {
            0.0
        }
        return wordBits + numberBits
    }

    private fun buildPools(options: PasswordGeneratorOptions): List<String> {
        val pools = mutableListOf<String>()
        if (options.includeUppercase) pools += UPPERCASE
        if (options.includeLowercase) pools += LOWERCASE
        if (options.includeDigits) pools += DIGITS
        if (options.includeSymbols) pools += SYMBOLS
        return pools.map { pool ->
            if (options.excludeAmbiguous) pool.filter { it !in AMBIGUOUS_CHARS } else pool
        }.filter { it.isNotEmpty() }
    }

    companion object {
        private const val UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        private const val LOWERCASE = "abcdefghijklmnopqrstuvwxyz"
        private const val DIGITS = "0123456789"
        private const val SYMBOLS = "!@#\$%^&*()-_=+[]{};:,.<>?/"
        private const val AMBIGUOUS_CHARS = "0Oo1lI|`'\""

        private val LN2 = ln(2.0)

        fun log2(value: Double): Double = if (value <= 0.0) 0.0 else ln(value) / LN2

        /**
         * 基于字符集跨度的单密码熵值估算（bits）。
         */
        fun estimatePasswordEntropyBits(password: String): Double {
            if (password.isEmpty()) return 0.0
            var poolSize = 0
            if (password.any { it.isLowerCase() }) poolSize += 26
            if (password.any { it.isUpperCase() }) poolSize += 26
            if (password.any { it.isDigit() }) poolSize += 10
            if (password.any { !it.isLetterOrDigit() }) poolSize += 32
            if (poolSize <= 1) return 0.0
            return password.length * log2(poolSize.toDouble())
        }

        // 512 个清晰、无歧义、易拼写的常用词（9 bits/word）
        private val WORDLIST: Array<String> = arrayOf(
            "acorn", "actor", "adapt", "adobe", "agate", "agent", "agree", "ahead",
            "album", "alder", "alert", "alibi", "align", "alive", "alley", "allow",
            "alloy", "almond", "aloft", "alpha", "altar", "alter", "amber", "amble",
            "amend", "amuse", "angel", "angle", "ankle", "annex", "anvil", "apple",
            "apron", "arbor", "arena", "argon", "arise", "armor", "aroma", "arrow",
            "aspen", "asset", "atlas", "attic", "audio", "audit", "auger", "avail",
            "avert", "avoid", "awake", "award", "aware", "axiom", "azure", "badge",
            "bagel", "baker", "balm", "bamboo", "banjo", "barge", "baron", "basil",
            "basin", "batch", "baton", "bayou", "beach", "beads", "beard", "beast",
            "beech", "begin", "beige", "bells", "bench", "berry", "berth", "bevel",
            "bison", "blade", "blame", "blank", "blast", "blaze", "blend", "bless",
            "blimp", "blink", "bliss", "block", "bloom", "bluff", "board", "boast",
            "bongo", "bonus", "booth", "botch", "bound", "boxer", "brace", "braid",
            "brain", "brake", "brand", "brass", "brave", "bread", "break", "breeze",
            "brick", "bride", "brief", "brine", "bring", "brink", "brisk", "broad",
            "broil", "brook", "broom", "broth", "brush", "buddy", "budge", "bugle",
            "build", "bulge", "bunch", "bunny", "buoy", "burro", "burst", "cabin",
            "cable", "cacao", "cache", "cadet", "cairn", "camel", "cameo", "canal",
            "candy", "canoe", "canon", "caper", "cargo", "carol", "carry", "carve",
            "catch", "cater", "cause", "cedar", "cello", "chain", "chair", "chalk",
            "champ", "chant", "charm", "chart", "chase", "check", "cheek", "cheer",
            "chess", "chest", "chime", "chimp", "china", "chirp", "chord", "chore",
            "cider", "cigar", "cinch", "circa", "civic", "civil", "claim", "clamp",
            "clang", "clasp", "class", "clean", "clear", "cleat", "cleft", "clerk",
            "click", "cliff", "climb", "cling", "cloak", "clock", "clone", "close",
            "cloth", "cloud", "clove", "clown", "coach", "coast", "cobra", "cocoa",
            "comet", "comic", "comma", "conch", "condo", "coral", "corny", "couch",
            "count", "court", "cover", "covet", "craft", "crane", "crank", "crate",
            "crave", "crawl", "craze", "creak", "cream", "credo", "creek", "crest",
            "crisp", "croak", "croft", "crone", "crook", "cross", "crowd", "crown",
            "crumb", "crush", "crust", "crypt", "cubic", "cumin", "cupid", "curio",
            "curly", "curry", "curve", "cycle", "cynic", "daisy", "dance", "dandy",
            "datum", "daunt", "dealt", "debut", "decal", "decoy", "decry", "deity",
            "delay", "delta", "delve", "denim", "dense", "depot", "depth", "derby",
            "deter", "detox", "deuce", "diary", "digit", "diner", "dingo", "disco",
            "ditch", "ditto", "diver", "dizzy", "dodge", "dogma", "doing", "dolly",
            "donor", "donut", "doubt", "dough", "douse", "dowry", "dozen", "draft",
            "drain", "drake", "drama", "drank", "drape", "drawl", "drawn", "dread",
            "dream", "dress", "drift", "drill", "drink", "drive", "droit", "droll",
            "drone", "drool", "droop", "dross", "drove", "drown", "druid", "dryer",
            "dryly", "duchy", "dully", "dunce", "dusky", "dusty", "duvet", "dwarf",
            "dwell", "dwelt", "eager", "eagle", "early", "earth", "easel", "eaten",
            "eater", "ebony", "eclat", "edict", "edify", "eerie", "egret", "eight",
            "eject", "eking", "elate", "elbow", "elder", "elect", "elegy", "elfin",
            "elide", "elite", "elope", "elude", "email", "embed", "ember", "emcee",
            "empty", "enact", "endow", "enema", "enjoy", "ennui", "ensue", "enter",
            "entry", "envoy", "epoch", "epoxy", "equal", "equip", "erase", "erect",
            "erode", "error", "erupt", "essay", "ester", "ether", "ethic", "ethos",
            "etude", "evade", "event", "every", "evict", "evoke", "exact", "exalt",
            "excel", "exert", "exile", "exist", "expel", "extol", "extra", "exult",
            "fable", "facet", "faint", "fairy", "faith", "fancy", "farce", "fatal",
            "fatty", "fault", "fauna", "favor", "feast", "fecal", "feign", "fella",
            "felon", "femme", "femur", "fence", "feral", "ferry", "fetal", "fetch",
            "fetid", "fetus", "fever", "fewer", "fiber", "fibre", "ficus", "field",
            "fiend", "fiery", "fifth", "fifty", "fight", "filer", "filet", "filly",
            "filmy", "filth", "final", "finch", "finer", "first", "fishy", "fixer",
            "fizzy", "fjord", "flack", "flail", "flair", "flake", "flaky", "flame",
            "flank", "flare", "flash", "flask", "fleck", "fleet", "flesh", "flick",
            "flier", "fling", "flint", "flirt", "float", "flock", "flood", "floor",
            "flora", "floss", "flour", "flout", "flown", "fluff", "fluid", "fluke",
            "flume", "flung", "flunk", "flush", "flute", "flyer", "foamy", "focal",
            "focus", "foggy", "foist", "folio", "folly", "foray", "force", "forge",
            "forgo", "forte", "forth", "forty", "forum", "found", "foyer", "frail",
            "frame", "frank", "fraud", "freak", "freed", "freer", "fresh", "friar",
        )
    }
}
