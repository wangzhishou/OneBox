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

package com.wanbaohe.poem.component

import androidx.compose.runtime.Immutable
import com.wanbaohe.poem.model.Poem
import com.wanbaohe.poem.model.PoemDisplayMode
import com.wanbaohe.poem.model.PoemMood
import com.wanbaohe.poem.model.PoemStudyTab
import com.wanbaohe.poem.service.PoemOfflineState

@Immutable
data class PoemUiState(
    val poem: Poem? = null,
    val mood: PoemMood = PoemMood.ZEN_INK,
    val isLoading: Boolean = false,
    val error: String? = null,
    val isGeneratingInsight: Boolean = false,
    val insightError: String? = null,
    /** 诗意解读流式生成中的累计内容快照(仅当前诗词有效,生成结束/切换诗词后清空) */
    val streamingInsight: String? = null,
    /** 深度思考内容快照(仅展示不落库;成功后保留至切换诗词/重新生成) */
    val streamingReasoning: String? = null,
    val isGeneratingTranslation: Boolean = false,
    val translationError: String? = null,
    /** 拼音生成中(静默后台任务) */
    val isGeneratingPinyin: Boolean = false,
    /** 诗朗诵语音合成中 */
    val isSynthesizingSpeech: Boolean = false,
    /** 诗朗诵播放中 */
    val isReciting: Boolean = false,
    /** 全部历史(时间倒序),含当前展示的诗词;主页滑动翻页与历史/书案共用 */
    val history: List<Poem> = emptyList(),
    /** 离线诗词语料库下载/安装状态 */
    val offlineState: PoemOfflineState = PoemOfflineState.NotDownloaded,
    /** 本地离线语料库收录诗词总数(已安装时展示) */
    val offlinePoemCount: Long = 0L,

    // ── 视觉与交互偏好 ─────────────────────────────────
    val displayMode: PoemDisplayMode = PoemDisplayMode.EDITORIAL,
    /** Oboe 古琴泛音 / 落印轻音开关（默认开启） */
    val audioEnabled: Boolean = true,
    /** 静态宣纸模式（低功耗/极简，停用 GL 粒子动画） */
    val staticBackdrop: Boolean = false,
    /** 默背遮字互动开关 */
    val memoryVeilEnabled: Boolean = false,
    /** 当前诗已点破揭示的遮罩词句键（按 "$segmentIndex:$tokenIndex" 记） */
    val revealedVeilKeys: Set<String> = emptySet(),
    /** 聚焦高亮句索引（点击某句诗时突出该句，再次点击取消） */
    val focusedLineIndex: Int? = null,
    /** 诗词专属阅读字体路径（来自全局可下载/自定义字体，空则用系统 Serif） */
    val customFontPath: String? = null,
    val customFontName: String? = null,
    /** 平仄格律视图与抚琴弹诗模式 */
    val prosodyGuqinEnabled: Boolean = false,
    /** 抚琴弹奏中当前点亮的字键（"$segIndex:$charIndex"） */
    val activeGuqinCharKey: String? = null,
    /** 正在按平仄自动抚琴演奏全诗 */
    val isAutoStrumming: Boolean = false,
    /** 私人闲章配置（印文/形态/印泥色/白文朱文） */
    val sealConfig: com.wanbaohe.poem.model.PoemSealConfig = com.wanbaohe.poem.model.PoemSealConfig(),
    /** 飞花令历史最高连胜 */
    val bestFeihuaStreak: Int = 0,
    /** 点字成诗历史最高连胜 */
    val bestMosaicStreak: Int = 0,

    // ── 品鉴面板 & Pad 书案状态 ────────────────────────
    val selectedStudyTab: PoemStudyTab = PoemStudyTab.INSIGHT,
    val historyFavoritesOnly: Boolean = false,
    /** Pad 横屏一键禅意全屏画卷（收起右侧书案与顶栏） */
    val zenFullscreen: Boolean = false,
    /** Pad 右侧书案快捷搜诗状态 */
    val deskSearchQuery: String = "",
    val deskSearchResults: List<Poem> = emptyList(),
    val isDeskSearching: Boolean = false,
    val deskHasSearched: Boolean = false,
)
