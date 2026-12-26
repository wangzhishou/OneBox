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

package com.wanbaohe.app.hub.recent

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.shifenmiao.common.components.SectionTheme
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.model.activity.ActivityCategory
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.TaijiBagua
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAgent
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiDuelChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineApp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArchive
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAudioFile
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlessingWall
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBlog
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBookkeeping
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineColorTools
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineImage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkdownEdit
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMovie
import com.t8rin.imagetoolbox.core.resources.icons.line.LineNote
import com.t8rin.imagetoolbox.core.resources.icons.line.LineOcrDocument
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePasswordVault
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePublic
import com.t8rin.imagetoolbox.core.resources.icons.line.LineResizeConvert
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStorage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineTeleprompter
import com.t8rin.imagetoolbox.core.resources.icons.line.LineViewList
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWeiqi
import com.t8rin.imagetoolbox.core.resources.icons.line.LineXiangqi

/**
 * 将 28 个细粒度 [ActivityCategory] 聚合为 6 个自然心智领域，
 * 既作为时光足迹的高效筛选胶囊，又作为语义色阶（替代旧版杂乱随机轮换）的唯一映射基准。
 */
enum class RecentActivityGroup(
    val slug: String,
    @StringRes val labelRes: Int,
    val categories: List<ActivityCategory>,
) {
    ALL(
        slug = "all",
        labelRes = CoreR.string.ai_history_filter_all,
        categories = emptyList(),
    ),
    AI(
        slug = "ai",
        labelRes = CoreR.string.hub_recent_group_ai,
        categories = listOf(
            ActivityCategory.AI_CHAT,
            ActivityCategory.AI_DUEL,
            ActivityCategory.AI_AGENT,
            ActivityCategory.TRANSLATION,
        ),
    ),
    CREATION(
        slug = "creation",
        labelRes = CoreR.string.hub_recent_group_creation,
        categories = listOf(
            ActivityCategory.IMAGE_EDIT,
            ActivityCategory.OCR_DOCUMENT,
            ActivityCategory.FILE_CONVERT,
            ActivityCategory.ARCHIVE,
            ActivityCategory.AUDIO_EDIT,
            ActivityCategory.VIDEO_TOOLS,
            ActivityCategory.COLOR_PALETTE,
        ),
    ),
    NOTES(
        slug = "notes",
        labelRes = CoreR.string.hub_recent_group_notes,
        categories = listOf(
            ActivityCategory.NOTE_EDIT,
            ActivityCategory.PROMPT_EDIT,
            ActivityCategory.HTML_EDIT,
            ActivityCategory.BLOG_POST,
            ActivityCategory.TODO,
            ActivityCategory.TELEPROMPTER,
            ActivityCategory.PASSWORD_VAULT,
            ActivityCategory.APP_MANAGER,
        ),
    ),
    LIFE(
        slug = "life",
        labelRes = CoreR.string.hub_recent_group_life,
        categories = listOf(
            ActivityCategory.BOOKKEEPING,
            ActivityCategory.RECORD_CENTER,
            ActivityCategory.HABIT,
            ActivityCategory.POEM,
            ActivityCategory.HOUSEHOLD,
            ActivityCategory.PERIOD,
            ActivityCategory.BLESSING_WALL,
        ),
    ),
    PLAY(
        slug = "play",
        labelRes = CoreR.string.hub_recent_group_play,
        categories = listOf(
            ActivityCategory.XIANGQI,
            ActivityCategory.WEIQI,
            ActivityCategory.ICHING,
        ),
    ),
    ;

    companion object {
        fun fromSlug(raw: String?): RecentActivityGroup {
            if (raw.isNullOrBlank()) return ALL
            val normalized = raw.trim().lowercase()
            return entries.firstOrNull { it.slug == normalized } ?: ALL
        }

        /** 按四大语义桶映射克制容器色（AI→主色、创作→次色、生活/棋牌→第三色、笔记/其他→中性面）。 */
        fun semanticThemeFor(category: ActivityCategory): SectionTheme = when (category) {
            in AI.categories -> SectionTheme.PRIMARY
            in CREATION.categories -> SectionTheme.SECONDARY
            in LIFE.categories,
            in PLAY.categories -> SectionTheme.TERTIARY
            else -> SectionTheme.SURFACE
        }

        fun iconFor(category: ActivityCategory): ImageVector = when (category) {
            ActivityCategory.AI_CHAT -> Icons.Outlined.LineAiChat
            ActivityCategory.AI_DUEL -> Icons.Outlined.LineAiDuelChat
            ActivityCategory.AI_AGENT -> Icons.Outlined.LineAgent
            ActivityCategory.TRANSLATION -> Icons.Outlined.LinePublic
            ActivityCategory.IMAGE_EDIT -> Icons.Outlined.LineImage
            ActivityCategory.FILE_CONVERT -> Icons.Outlined.LineResizeConvert
            ActivityCategory.ARCHIVE -> Icons.Outlined.LineArchive
            ActivityCategory.NOTE_EDIT -> Icons.Outlined.LineNote
            ActivityCategory.PROMPT_EDIT -> Icons.Outlined.LineNote
            ActivityCategory.HTML_EDIT -> Icons.Outlined.LineMarkdownEdit
            ActivityCategory.AUDIO_EDIT -> Icons.Outlined.LineAudioFile
            ActivityCategory.BLOG_POST -> Icons.Outlined.LineBlog
            ActivityCategory.OCR_DOCUMENT -> Icons.Outlined.LineOcrDocument
            ActivityCategory.BOOKKEEPING -> Icons.Outlined.LineBookkeeping
            ActivityCategory.RECORD_CENTER -> Icons.Outlined.LineFavorite
            ActivityCategory.TODO -> Icons.Outlined.LineViewList
            ActivityCategory.XIANGQI -> Icons.Outlined.LineXiangqi
            ActivityCategory.WEIQI -> Icons.Outlined.LineWeiqi
            ActivityCategory.TELEPROMPTER -> Icons.Outlined.LineTeleprompter
            ActivityCategory.HABIT -> Icons.Outlined.LineCheckCircleOutline
            ActivityCategory.POEM -> Icons.Outlined.LineBook
            ActivityCategory.HOUSEHOLD -> Icons.Outlined.LineStorage
            ActivityCategory.PERIOD -> Icons.Outlined.LineFavorite
            ActivityCategory.COLOR_PALETTE -> Icons.Outlined.LineColorTools
            ActivityCategory.BLESSING_WALL -> Icons.Outlined.LineBlessingWall
            ActivityCategory.ICHING -> Icons.Outlined.TaijiBagua
            ActivityCategory.VIDEO_TOOLS -> Icons.Outlined.LineMovie
            ActivityCategory.PASSWORD_VAULT -> Icons.Outlined.LinePasswordVault
            ActivityCategory.APP_MANAGER -> Icons.Outlined.LineApp
            ActivityCategory.OTHER -> Icons.Outlined.LineHistory
        }
    }
}
