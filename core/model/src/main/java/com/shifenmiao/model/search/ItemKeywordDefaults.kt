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

package com.shifenmiao.model.search

/**
 * 条目搜索关键词兜底表(documentId -> keywords)。
 *
 * 权威来源是 Strapi `item-list.keywords`(非本地化字段);本表用于:
 * - CMS 尚未填词的条目;
 * - 老安装不重新同步(默认 3 天间隔)时的即时生效。
 *
 * 同步写入时以 CMS 值为准,只在 CMS 为空时保留本地值(见 ItemEntityDao.updateItemFromSync)。
 * 由 onebox-doc/scripts/gen_item_keywords.py 生成,勿手改。
 */
object ItemKeywordDefaults {

    val byDocumentId: Map<String, String> = mapOf(
        "a0s7hkky58u224slwhqn8s6v" to "reverse breakdown analysis deduce reasoning",
        "a2jn3jd2e2t6bxqsr292bfd2" to "item manager loc locker organize collection library",
        "ai2vybkgf2ymhpx9e08hdsh1" to "text card quote share typography",
        "aifb61k1cyz5qaid2z4qkhlo" to "life design plan goal career direction",
        "ao3htgc4aanxehr8kki5yt4d" to "watermark camera photo stamp timestamp",
        "ao8sihrsaq37wfwn5xdwy2lw" to "hash calculator & checker hash calculator checker checksum tools md5 sha1 sha256 verify digest integrity",
        "b7xk2ny9b02y9qqqkgi0nfqw" to "uncover hidden talents strength self discovery potential",
        "b8hg4b4j3ldakud41lm3amo2" to "gomoku router five in a row board game",
        "bkukbel2wsa2t1vo1yohwlq5" to "gradient maker background blur mesh",
        "c20zfoynttidkeg6ojkzbds5" to "snake game classic wrap arcade",
        "c4d3vpgi7x0eje7tip1m2joy" to "network speed test bandwidth ping latency internet",
        "c4lrgw4siotk4ii03ywjjivm" to "fact check verify truth rumor debunk claim",
        "d0kge8l7wchzeg8vzfrrhdw9" to "wallpaper export wallpapers background home screen",
        "d3scw2r3paf7zrrt53u4eb8v" to "add filters effect preset adjust",
        "d8ks5nfww54v0qwlnzdqxj74" to "lu xun style writing literary author",
        "dbxximypx2qj1ptwmrj5cm4m" to "edit image exif metadata tag gps camera info",
        "dllpeuzgir5ug04b0tytomyx" to "health records favorite medical weight blood pressure history blood pressure",
        "dpclv7mp5l74ayld34l4x2sn" to "senior software engineer code review architecture developer interview",
        "e1be50t5cx5a9qrqtmg4o9lj" to "survive 30 seconds survive30s game arcade",
        "e5jnk6dnf8um6zs111o3lluv" to "image stacking and blending overlay merge layers",
        "eiot199gl29gsitklgbaqrxs" to "image comparison compare diff difference spot the duplicate",
        "epmytqrfpkpapstrplogc3kn" to "zip tool unzip archive compress extract rar 7z",
        "evxrrz2o4h7u9gw25wqxy5v4" to "pdf & image to text pdf image to text ocr document from extract scan recognize handwriting text from image image to text scan text",
        "f34mfmti4g74mgz9j562ihq9" to "teleprompter script speech cue autocue",
        "fosd6bhe13bv0981wpq2t7cx" to "measurement tools ruler protractor level angle distance compass",
        "g5j0vg8tiqviqqpa7xznev99" to "color style generate palette colour theme",
        "gn07diy3z3x93bai90lli4ys" to "image to svg maker vector trace convert",
        "hfq0b5kqxiw9yymjfiwxhvmp" to "ascii art text convert image to",
        "hgzmhbzpk3dc48hz2q5xnse6" to "blessing generator wish greeting message luck",
        "hoq4t3x8zo7si967xc2afg2r" to "pdf and image to word doc convert document docx office",
        "hq7dfhdyyl9fqdsma13y9won" to "altitude and weather height temperature pressure elevation",
        "hqgxwpct0fzae1wqwpd8t5eg" to "minimum experiment over speculation validate test hypothesis mvp",
        "ht5heayvynbsa6efevz1ygq6" to "image resizing and conversion resize convert scale format compress change size tasveer photo",
        "hz4srg2s02ctx6fbnf0y83ej" to "domestic travel plan explore trip itinerary route",
        "idb54yioeurk4yfd9r1nh2pj" to "image stitching join merge panorama long screenshot scrolling",
        "iqqxf4im1fpyfl2rfj92tcbd" to "file viewer open document offline preview",
        "ir0wa6insrs71jj01nzuwy6z" to "baby naming assistant name boy girl newborn",
        "ivzgtvsscwf2m8o5j6cj9qib" to "image compression single edit shrink reduce size optimize quality tasveer",
        "iwp7pynkcpjqjy2i4q4nc9l1" to "first principles reasoning logic thinking first principle",
        "iwy0bz45k0e5511zj523n012" to "i ching divination hexagram fortune casting yijing",
        "j0ju8rc6yzinhhv25au6re7q" to "article title generator headline clickbait",
        "j9rlad8ms53nft89t0ez6owm" to "notepad create notes text memo diary kitab likhna",
        "jazopyagjb3g2epim1avbv47" to "to-do list to do list mark todo task checklist reminder plan kaam task list todo list",
        "jlxvz6o8v59qvdb4zh5s3xj1" to "image creation markup layers create layer design poster compose",
        "jqx2dzupow705zn2td5pdegk" to "dual-layer explanation dual layer explanation explain simple deep",
        "k7j3j8x9kad9gxafqsu96iep" to "noise image generation grain texture film",
        "krd5qoccjsp8hngy8dkmzeml" to "browser web internet surf url",
        "kxm4swhhuhdb5bmw06aa06va" to "ai face-off ai face off chat screen debate battle roleplay two models",
        "l0t0gxtiab42bhrhlqu3twt3" to "cloud drive storage backup file sync",
        "l7ybkpoujkzx0q5xz9ruqije" to "pdf tools merge split compress rotate convert reader",
        "l99a3oe816tzq57t5f9h6ygk" to "gif tools animation animated",
        "lgxfxo90wbs40k5slkikik25" to "text polishing assistant proofread grammar rewrite improve copywriting",
        "ll7lkpgw72oz7cd5u2cwxfnx" to "period tracker menstrual cycle ovulation women health",
        "lq03yq01nopid7kaktm7ppxf" to "habit tracker waterdrop routine daily streak check in check in",
        "lso2h2bu40vo4t0g5grpm5eg" to "web page saver create html archive bookmark offline",
        "mxobgeuun3zxbb44yeb5txrb" to "audio cover extractor album art mp3 id3 album art cover art",
        "n1ho8fvgijl3dq0v4cakgbln" to "markdown editor md text format readme",
        "n4rixr5hossaay2kpvyhidam" to "qr code generation scan barcode generator qr code scan code",
        "n70opfixgz45v66udhle32n8" to "color tools colour palette swatch",
        "nhaa3fj47e17y31cozfq837r" to "id photo maker passport visa size background id photo passport photo visa photo",
        "nuoiilhgh4ajjczrtsh08hde" to "article style converter rewrite tone",
        "o2msrpv083unwdsj788fq7od" to "unit conversion converter convert measurement length weight temperature currency",
        "of4uph9bu8pcyi77kck3n42o" to "file transfer share send lan wifi ftp airdrop nearby",
        "okrp4kdhd2sl41rg4pdcs34s" to "image splitter splitting slice grid cut puzzle",
        "ot1e7914rt3v79xyk6e060wf" to "color generator tools colour palette generate scheme",
        "p3tjyg9urxnj73q1o6xzaktb" to "blessing wall luck wish daily fortune tap",
        "pfxuavgudnf6nsw3hghr4wk8" to "dead pixel detector test stuck screen display defect dead pixel stuck pixel",
        "pjbxsdezmjnwblqj9fei4h6i" to "tactful replies reply response polite communication answer",
        "pkf9r8am3fo54ffpp7t7db3h" to "handheld banner marquee ticker led scroll text big marquesina",
        "posytk5rt72z1ob2206n08iu" to "expert consultation panel advice perspective multi",
        "q2z7ei64ktmbyqlbealca3s8" to "decision wheel screen spin random decide roulette picker lottery",
        "qjauny2vx4vuhkwk7xf04s84" to "resize with constraints limit aspect ratio max",
        "qpmdmm2xd6du3dz05m2ztzj2" to "loan calculator mortgage emi interest repayment installment monthly payment",
        "r2apqg8skpw7egupmyiskyqg" to "xiangqi router chinese chess board game",
        "rarq1cg9c4df9lxx6rwl0s8j" to "file browser manager folder explorer storage documents",
        "rbzivuynpc05b3bnd5ll0elt" to "name destiny decoder perm contact calendar fortune analysis chinese",
        "ryf5c0ivwetggkvw7l63ymgt" to "master of roasting burn savage funny comeback insult",
        "ryo1ljnis9nk4lgpxsjpty23" to "perpetual calendar date almanac month lunar festival",
        "s7om0a4o6wz2krulhtwaf7x3" to "two-way steelmanning two way steelmanning argument debate opposing view",
        "sgliiajda0xse3cru765jone" to "bmi calculator body mass index weight height health body mass",
        "sqvitn8p7uzhh9ckawit7yta" to "remove exif data delete metadata privacy strip gps",
        "t6ylcungi2fgd3ppg3blssrb" to "mock interviewer practice job career hr",
        "t81d1uv3mjj2f48sxejdzfgr" to "compass direction azimuth calibration north",
        "tswp4ae90z5klostllbnxq8e" to "minesweeper puzzle game",
        "tuhv5erjysu45qb6z6ttwn3l" to "noise meter decibel sound level audio measurement",
        "tut56xfc5znznwrn3cmfr0mb" to "text & code editor text code editor ide programming syntax",
        "tzodvs7x35tpk7118eldqs4x" to "ai detector search content zhuque aigc plagiarism ai detection",
        "u1cy5tejw7wjbr480790vrae" to "file encryption cipher decrypt password lock secure protect",
        "ukhrh2tzv1x5f7y3birxnvle" to "ad watch reward points earn video",
        "umiuock6vvyz2l0c7n6zntwc" to "base64 tools encode decode",
        "v9m1s9pzrvmuf3r7hqhkhzcc" to "ai chat screen gpt assistant bot conversation llm",
        "vnip0mvdog6zl0wdyxcqbi83" to "image cropping trim cut aspect ratio rotate tasveer",
        "vzyvrs2t8ouwjk4bw0dlhv13" to "color picker from image colour eyedropper hex",
        "wk46krw2wyerzs8fpkmroyyz" to "drawing board sketch paint canvas brush doodle",
        "wle94g9k25cs306tpiei5073" to "bookkeeping expense income budget ledger accounting money hisaab kharch ginti",
        "wyz9jt6kwx71h2evr2sm21x6" to "image collage maker grid combine photo layout",
        "xdb44pm57k6lbif1fxoa0gx1" to "prompt generator ai write system",
        "xmj3sio6g3ycxirlf9yytimj" to "socratic questioning critical thinking",
        "xopodit3s5evdxjqpy4dhqpe" to "resize image file weight compress reduce shrink",
        "xrnnmkriublyy09mr2u7yk28" to "synonyms thesaurus similar words replace wording",
        "xw1vjyw4pusrbu3ds2ehlsay" to "chess router board game international",
        "y72unc1drk5p30koqwmsf9jv" to "batch image converter format conversion bulk multiple images",
        "yjsd7h6xjf9hv1xiorc7dwbw" to "chinese poetry poem verse kavita",
        "yltwctba2ludecna1yd50cp2" to "vertical & horizontal analysis vertical horizontal analysis compare framework",
        "ynn1eyrszlhl7s2roo65b9z9" to "scale image single edit resize enlarge shrink size tasveer",
        "yrlanoofhkyvwithvuezlcj7" to "time hourglass life timer countdown clock",
        "z63c7efb1l0vwk8dk067vcwq" to "group name assistant team naming chat nickname",
        "z7yoj9bpqb82rniz69wiuttg" to "image watermark watermarking logo brand stamp copyright",
        "ze9msqblirql5b7uui4qcvfy" to "cross-domain borrowing cross domain borrowing analogy inspiration innovation",
        "zl676n2ogcuvkxjvvpwas3hg" to "password vault credential secure login autofill",
    )

    /**
     * 历史默认词 → 需要被 [byDocumentId] 新值替换的条目。
     * 兜底写入只跑一次(MMKV 标记),已装机用户的 keywords 停留在旧默认值上;
     * 同步启动时用本表把仍持有旧默认值的行刷新为新值(CMS 填过的词值不同,不会命中)。
     */
    val stalePrevious: Map<String, String> = mapOf(
        "pkf9r8am3fo54ffpp7t7db3h" to "handheld banner marquee ticker led scroll text big",
    )

    operator fun get(documentId: String?): String =
        documentId?.let { byDocumentId[it] }.orEmpty()
}
