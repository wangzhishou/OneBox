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

package com.wanbaohe.textcard.domain.render

/**
 * 卡片排版几何与颜色常量:预览(Compose)与导出(android Canvas)双端共用。
 * 所有比例为相对画布宽度的比值。
 */
object CardLayout {

    /** 内容区四周内边距(相对画布宽) */
    const val CONTENT_PADDING_RATIO = 0.10f

    /** 标题基础字号(相对画布宽) */
    const val TITLE_BASE_SIZE_RATIO = 0.068f

    /** 正文基础字号(相对画布宽) */
    const val BODY_BASE_SIZE_RATIO = 0.036f

    /** 模板预览的正文起始位置;正式排版由排版引擎根据真实行高计算 */
    const val BODY_BASE_TOP_RATIO = 0.30f

    // ---- 文字框尺寸 ----

    /** 文字块默认框宽(相对画布宽):内容区宽 */
    const val DEFAULT_TEXT_WIDTH_RATIO = 1f - CONTENT_PADDING_RATIO * 2

    /** 卡片底色(背景层半透明时透出) */
    const val CARD_BASE_COLOR = 0xFFFAF7F1

    // ---- 自定义背景图 ----

    /**
     * 背景图过扫系数:Crop 铺满后再放大,为拖动留出余量,
     * 避免图片与画布宽高比接近时一拖动就露出卡片底色(预览/导出双端同步)
     */
    const val BACKGROUND_IMAGE_OVERSCAN = 1.15f

    /** 背景图归一化拖动偏移上限:过扫余量的一半,钳制在不出边的范围内 */
    const val BACKGROUND_IMAGE_MAX_OFFSET = (BACKGROUND_IMAGE_OVERSCAN - 1f) / 2f

    // ---- 纸张纹理（物理纸基色 + 微纹理参数）----

    /** 横笺纸底色与暖灰线条色 */
    const val PAPER_LINED_BASE_COLOR = 0xFFFAF7F0
    const val PAPER_LINE_COLOR = 0xFFDAD5C9
    const val PAPER_LINED_MARGIN_RATIO = 0.072f

    /** 横线纸行距(相对画布宽) */
    const val PAPER_LINE_SPACING_RATIO = 0.062f

    /** 方格纸底色与极淡格线色 */
    const val PAPER_GRID_BASE_COLOR = 0xFFF8F7F2
    const val PAPER_GRID_LINE_COLOR = 0xFFE2E0D8
    const val PAPER_GRID_SPACING_RATIO = 0.052f

    /** 原木牛皮纸底色 / 暗角色 */
    const val PAPER_KRAFT_COLOR = 0xFFDEC7A4
    const val PAPER_KRAFT_EDGE_COLOR = 0xFFAE8C5C

    /** 宣纸信笺底色 / 细框印色 */
    const val PAPER_LETTER_COLOR = 0xFFF8F3E8
    const val PAPER_LETTER_ACCENT_COLOR = 0xFFB8A892

    /** 曜石黑胶纸底色 / 中心柔和聚光色 */
    const val PAPER_OBSIDIAN_COLOR = 0xFF161618
    const val PAPER_OBSIDIAN_GLOW_COLOR = 0xFF232327

    /** 纸张边线装饰基准宽(相对画布宽) */
    const val PAPER_EDGE_WIDTH_RATIO = 0.002f
}
