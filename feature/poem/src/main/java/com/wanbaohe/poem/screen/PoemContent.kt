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

package com.wanbaohe.poem.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAutoStories
import com.t8rin.imagetoolbox.core.resources.icons.line.LineBook
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavorite
import com.t8rin.imagetoolbox.core.resources.icons.line.LineFavoriteFilled
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMagic
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRecordVoiceOver
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRestartAlt
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.t8rin.imagetoolbox.core.resources.icons.line.LineStop
import com.wanbaohe.base.ui.StreamingMarkdownContent
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassSearchTextField
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.glass.glassBackground
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.text.ReasoningCollapseSection
import com.wanbaohe.poem.R
import com.wanbaohe.poem.component.PoemUiState
import com.wanbaohe.poem.model.CharProsody
import com.wanbaohe.poem.model.Poem
import com.wanbaohe.poem.model.PoemDisplayMode
import com.wanbaohe.poem.model.PoemMoodAnalyzer
import com.wanbaohe.poem.model.PoemProsodyAnalyzer
import com.wanbaohe.poem.model.PoemSealConfig
import com.wanbaohe.poem.model.PoemSealInk
import com.wanbaohe.poem.model.PoemSealShape
import com.wanbaohe.poem.model.PoemStudyTab
import com.wanbaohe.poem.model.ProsodyTone
import com.wanbaohe.poem.model.dynastySealText
import com.wanbaohe.poem.model.isPinyinAligned
import com.wanbaohe.poem.model.parsePinyinLines
import com.wanbaohe.poem.model.parseTitleParts
import java.io.File

/** 句读级标点：视觉行在这些标点处切分（全半角） */
private const val STRONG_PUNCTUATION = "\uFF0C\u3002\uFF01\uFF1F\uFF1B,;!?"

/** 诗句拆分单元：单个汉字与紧随其后的标点 */
internal data class VerseCell(val char: String, val trailing: String)

internal data class VerseSegment(
    val cells: List<VerseCell>,
    val pinyinTokens: List<String>,
)

internal fun splitPoemSegments(poem: Poem): List<VerseSegment> {
    val cellsPerLine = poem.content.map { splitVerseCells(it) }
    val tokens = parsePinyinLines(poem.pinyin).flatten()
    val usePinyin = tokens.isNotEmpty() && tokens.size == cellsPerLine.sumOf { it.size }
    val result = mutableListOf<VerseSegment>()
    var tokenOffset = 0
    cellsPerLine.forEach { cells ->
        var segmentStart = 0
        cells.forEachIndexed { i, cell ->
            val isLineEnd = i == cells.lastIndex
            if (cell.trailing.any { it in STRONG_PUNCTUATION } || isLineEnd) {
                val segment = cells.subList(segmentStart, i + 1)
                val segmentTokens = if (usePinyin) {
                    tokens.subList(tokenOffset, tokenOffset + segment.size)
                } else {
                    emptyList()
                }
                tokenOffset += segment.size
                result += VerseSegment(segment, segmentTokens)
                segmentStart = i + 1
            }
        }
    }
    return result
}

private fun splitVerseCells(line: String): List<VerseCell> {
    val cells = mutableListOf<VerseCell>()
    line.forEach { ch ->
        if (ch.isLetter()) {
            cells += VerseCell(char = ch.toString(), trailing = "")
        } else if (cells.isNotEmpty()) {
            val last = cells.last()
            cells[cells.lastIndex] = last.copy(trailing = last.trailing + ch)
        }
    }
    return cells
}

/** 诗词专属阅读字体（优先已选自定义/可下载书法字体，默认 0 KB 系统衬线 FontFamily.Serif） */
@Composable
internal fun rememberPoemReadingFontFamily(customFontPath: String?): FontFamily {
    return remember(customFontPath) {
        if (customFontPath.isNullOrBlank()) {
            FontFamily.Serif
        } else {
            runCatching {
                val file = File(customFontPath)
                if (file.exists() && file.canRead()) {
                    FontFamily(Typeface.createFromFile(file))
                } else {
                    FontFamily.Serif
                }
            }.getOrDefault(FontFamily.Serif)
        }
    }
}

/** 印章语义色：支持朱砂/石青/墨玉三色，衍生自当前主题，深浅色自适应 */
@Composable
internal fun poemSealColor(ink: PoemSealInk = PoemSealInk.CINNABAR): Color {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    return when (ink) {
        PoemSealInk.CINNABAR -> {
            val base = lerp(scheme.error, scheme.tertiary, 0.28f)
            if (isDark) lerp(base, Color(0xFFE86A5A), 0.35f) else lerp(base, Color(0xFFB73A2E), 0.45f)
        }
        PoemSealInk.MINERAL_BLUE -> {
            val target = if (isDark) Color(0xFF6BA6D9) else Color(0xFF28587B)
            lerp(scheme.primary, target, 0.42f)
        }
        PoemSealInk.INK_JADE -> {
            val target = if (isDark) Color(0xFF7FA89A) else Color(0xFF3A5C52)
            lerp(scheme.secondary, target, 0.42f)
        }
    }
}

/**
 * 动态程序化朱文/白文小印（纯矢量 Canvas 绘制，0 贴图体积）：
 * - 支持 1~4 字闲章（1 字方印 / 2 字竖排 / 3~4 字传统右起二乘二田格）
 * - 支持方印/椭圆印形、朱砂/石青/墨玉印泥，单击收藏落印、长按开启私人闲章工坊
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PoemCinnabarSeal(
    text: String,
    filled: Boolean,
    modifier: Modifier = Modifier,
    sealConfig: PoemSealConfig = PoemSealConfig(),
    size: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val sealTint = poemSealColor(sealConfig.ink)
    val isSolid = filled && sealConfig.preferSolidWhenFavorited
    val scale by animateFloatAsState(
        targetValue = if (filled) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "sealScale",
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSolid) sealTint else Color.Transparent,
        label = "sealBg",
    )
    val inkColor = if (isSolid) Color(0xFFFDF8F4) else sealTint
    val chars = text.take(4)
    val isGrid4 = chars.length >= 3
    val sealW = if (isGrid4) size * 1.24f else size
    val sealH = when {
        isGrid4 -> size * 1.24f
        chars.length == 2 -> size * 1.42f
        else -> size
    }
    val clipShape = if (sealConfig.shape == PoemSealShape.OVAL) RoundedCornerShape(50) else RoundedCornerShape(4.dp)
    val clickMod = if (onClick != null || onLongClick != null) {
        Modifier
            .clip(clipShape)
            .combinedClickable(
                onClick = { onClick?.invoke() },
                onLongClick = onLongClick,
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(clickMod)
            .size(width = sealW, height = sealH),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val radius = 3.5.dp.toPx()
            val strokeW = 1.25.dp.toPx()
            if (sealConfig.shape == PoemSealShape.OVAL) {
                if (isSolid) {
                    drawOval(color = bgColor)
                } else {
                    drawOval(color = sealTint.copy(alpha = 0.85f), style = Stroke(width = strokeW))
                }
            } else {
                if (isSolid) {
                    drawRoundRect(
                        color = bgColor,
                        cornerRadius = CornerRadius(radius, radius),
                    )
                } else {
                    drawRoundRect(
                        color = sealTint.copy(alpha = 0.85f),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = strokeW),
                    )
                }
            }
        }
        if (isGrid4) {
            val topRight = chars.getOrNull(0)?.toString().orEmpty()
            val botRight = chars.getOrNull(1)?.toString().orEmpty()
            val topLeft = chars.getOrNull(2)?.toString().orEmpty()
            val botLeft = chars.getOrNull(3)?.toString().orEmpty()
            val cellSp = (size.value * 0.36f).coerceIn(8f, 15f).sp
            val lineSp = (size.value * 0.42f).coerceIn(9f, 17f).sp
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = topLeft, color = inkColor, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = cellSp, lineHeight = lineSp)
                    Text(text = botLeft, color = inkColor, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = cellSp, lineHeight = lineSp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = topRight, color = inkColor, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = cellSp, lineHeight = lineSp)
                    Text(text = botRight, color = inkColor, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = cellSp, lineHeight = lineSp)
                }
            }
        } else {
            val charSp = (size.value * if (chars.length == 2) 0.42f else 0.50f).coerceIn(9f, 20f).sp
            val lineSp = (size.value * if (chars.length == 2) 0.48f else 0.54f).coerceIn(10f, 22f).sp
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                chars.forEach { ch ->
                    Text(
                        text = ch.toString(),
                        color = inkColor,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = charSp,
                        lineHeight = lineSp,
                    )
                }
            }
        }
    }
}

/**
 * 无框诗卷主舞台：承载标题（自适应长词牌/曲牌）、作者与朱文印、以及三种切换版式
 * （清赏横排 / 宣纸竖排长卷 / 升级版淡墨米字格），支持点击聚焦单句、长按复制金句、默背遮字。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PoemEditorialCanvas(
    poem: Poem,
    displayMode: PoemDisplayMode,
    fontFamily: FontFamily,
    memoryVeilEnabled: Boolean,
    revealedVeilKeys: Set<String>,
    focusedLineIndex: Int?,
    isWideStage: Boolean,
    sealConfig: PoemSealConfig = PoemSealConfig(),
    prosodyGuqinEnabled: Boolean = false,
    activeGuqinCharKey: String? = null,
    isAutoStrumming: Boolean = false,
    onPluckChar: (charKey: String, normX: Float, normYFromBottom: Float, prosody: CharProsody) -> Unit = { _, _, _, _ -> },
    onToggleAutoStrum: () -> Unit = {},
    onOpenSealWorkshop: () -> Unit = {},
    onOpenCalligraphyChar: (Int) -> Unit = {},
    onRevealVeil: (String) -> Unit,
    onRevealAllVeils: (Set<String>) -> Unit,
    onToggleFocusLine: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val segments = remember(poem.id, poem.content, poem.pinyin) { splitPoemSegments(poem) }
    val titleParts = remember(poem.title) { poem.parseTitleParts() }
    val sealText = remember(poem.dynasty, sealConfig) {
        sealConfig.resolveDisplayText(poem.dynastySealText())
    }
    val prosodyGrid = remember(poem.id, segments, prosodyGuqinEnabled) {
        if (prosodyGuqinEnabled) {
            PoemProsodyAnalyzer.analyze(
                lineChars = segments.map { seg -> seg.cells.map { it.char } },
                linePinyins = segments.map { it.pinyinTokens },
            )
        } else {
            emptyList()
        }
    }
    val allVeilKeys = remember(poem.id, segments) {
        buildSet {
            segments.forEachIndexed { idx, _ ->
                if (idx % 2 == 1) add("seg:$idx")
            }
        }
    }

    if (displayMode == PoemDisplayMode.VERTICAL_SCROLL) {
        PoemVerticalScrollCanvas(
            poem = poem,
            titleParts = titleParts,
            sealText = sealText,
            sealConfig = sealConfig,
            segments = segments,
            fontFamily = fontFamily,
            memoryVeilEnabled = memoryVeilEnabled,
            revealedVeilKeys = revealedVeilKeys,
            focusedLineIndex = focusedLineIndex,
            prosodyGuqinEnabled = prosodyGuqinEnabled,
            isAutoStrumming = isAutoStrumming,
            onToggleAutoStrum = onToggleAutoStrum,
            onRevealVeil = onRevealVeil,
            onToggleFocusLine = onToggleFocusLine,
            onToggleFavorite = onToggleFavorite,
            onOpenSealWorkshop = onOpenSealWorkshop,
            modifier = modifier,
        )
        return
    }

    Column(
        modifier = modifier
            .widthIn(max = if (isWideStage) 560.dp else 460.dp)
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 1. 词牌/曲牌微徽章（自动解救超长宋词/元曲标题）
        if (!titleParts.cipai.isNullOrBlank()) {
            GlassSurface(
                style = GlassStyle.Thin,
                borderWidth = 0.dp,
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(bottom = 10.dp),
            ) {
                Text(
                    text = titleParts.cipai,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = fontFamily,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        // 2. 自适应主标题（短题仪式感，长题自动收缩优雅折行）
        val titleStyle = when {
            titleParts.isLongTitle -> MaterialTheme.typography.titleLarge.copy(
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                lineHeight = 30.sp,
                lineHeightStyle = LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.None,
                    mode = LineHeightStyle.Mode.PerLine,
                ),
            )
            else -> MaterialTheme.typography.headlineMedium.copy(
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 4.sp,
                lineHeight = 38.sp,
            )
        }
        Text(
            text = titleParts.mainTitle,
            style = titleStyle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(12.dp))

        // 3. 作者 · 朝代 + 私人闲章（单击收藏落印，长按定制印章）
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PoemInkHairline(width = 18.dp)
            if (poem.author.isNotBlank()) {
                Text(
                    text = poem.author,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = fontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 2.sp,
                )
            }
            PoemCinnabarSeal(
                text = sealText,
                filled = poem.isFavorite,
                sealConfig = sealConfig,
                size = 22.dp,
                onClick = onToggleFavorite,
                onLongClick = onOpenSealWorkshop,
            )
            if (poem.type.isNotBlank()) {
                Text(
                    text = poem.type,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                )
            }
            PoemInkHairline(width = 18.dp)
        }

        // 平仄抚琴状态与一键弹诗控制条（清赏含平仄图例，习字/长卷同样保留自动弹诗入口）
        AnimatedVisibility(
            visible = prosodyGuqinEnabled,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Row(
                modifier = Modifier.padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (displayMode == PoemDisplayMode.EDITORIAL) {
                    ProsodyLegendBadge()
                }
                GuqinAutoStrumPill(
                    isAutoStrumming = isAutoStrumming,
                    onToggleAutoStrum = onToggleAutoStrum,
                )
            }
        }

        Spacer(modifier = Modifier.height(if (isWideStage) 28.dp else 22.dp))

        // 4. 诗句正文：清赏模式 vs 升级版米字格习字模式
        when (displayMode) {
            PoemDisplayMode.EDITORIAL -> PoemEditorialVerses(
                segments = segments,
                prosodyGrid = prosodyGrid,
                prosodyGuqinEnabled = prosodyGuqinEnabled,
                activeGuqinCharKey = activeGuqinCharKey,
                fontFamily = fontFamily,
                memoryVeilEnabled = memoryVeilEnabled,
                revealedVeilKeys = revealedVeilKeys,
                focusedLineIndex = focusedLineIndex,
                onPluckChar = onPluckChar,
                onRevealVeil = onRevealVeil,
                onToggleFocusLine = onToggleFocusLine,
            )

            PoemDisplayMode.CALLIGRAPHY_GRID -> PoemCalligraphyGridVerses(
                segments = segments,
                fontFamily = fontFamily,
                memoryVeilEnabled = memoryVeilEnabled,
                revealedVeilKeys = revealedVeilKeys,
                onRevealVeil = onRevealVeil,
                onOpenCalligraphyChar = onOpenCalligraphyChar,
            )

            PoemDisplayMode.VERTICAL_SCROLL -> Unit
        }

        // 5. 默背模式底部轻提示（仅当存在未揭示句时出现一键揭示）
        AnimatedVisibility(
            visible = memoryVeilEnabled && allVeilKeys.isNotEmpty() && !revealedVeilKeys.containsAll(allVeilKeys),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            GlassTextButton(
                onClick = { onRevealAllVeils(allVeilKeys) },
                modifier = Modifier.padding(top = 18.dp),
            ) {
                Text(
                    text = stringResource(R.string.poem_veil_reveal_all),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GuqinAutoStrumPill(
    isAutoStrumming: Boolean,
    onToggleAutoStrum: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        style = GlassStyle.Thin,
        borderWidth = 0.dp,
        color = if (isAutoStrumming) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        shape = RoundedCornerShape(50),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .combinedClickable(onClick = onToggleAutoStrum),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (isAutoStrumming) Icons.Outlined.LineStop else Icons.Outlined.LinePlay,
                contentDescription = null,
                tint = if (isAutoStrumming) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = stringResource(
                    if (isAutoStrumming) R.string.poem_guqin_strum_stop else R.string.poem_guqin_strum_play
                ),
                style = MaterialTheme.typography.labelSmall,
                color = if (isAutoStrumming) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

@Composable
private fun ProsodyLegendBadge() {
    val sealRed = poemSealColor()
    val toneColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            ProsodyToneDot(tone = ProsodyTone.PING, isRhyme = false, sealColor = sealRed, baseColor = toneColor)
            Text(text = stringResource(R.string.poem_prosody_ping), style = MaterialTheme.typography.labelSmall, color = toneColor)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            ProsodyToneDot(tone = ProsodyTone.ZE, isRhyme = false, sealColor = sealRed, baseColor = toneColor)
            Text(text = stringResource(R.string.poem_prosody_ze), style = MaterialTheme.typography.labelSmall, color = toneColor)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            ProsodyToneDot(tone = ProsodyTone.PING, isRhyme = true, sealColor = sealRed, baseColor = toneColor)
            Text(text = stringResource(R.string.poem_prosody_rhyme), style = MaterialTheme.typography.labelSmall, color = sealRed)
        }
    }
}

@Composable
private fun ProsodyToneDot(
    tone: ProsodyTone,
    isRhyme: Boolean,
    sealColor: Color,
    baseColor: Color,
) {
    Canvas(modifier = Modifier.size(8.dp)) {
        val r = size.minDimension * 0.36f
        val tint = if (isRhyme) sealColor else baseColor
        when {
            isRhyme -> {
                drawCircle(color = sealColor, radius = r, style = Stroke(width = 1.2.dp.toPx()))
                drawCircle(color = sealColor, radius = r * 0.42f)
            }
            tone == ProsodyTone.PING -> {
                drawCircle(color = tint.copy(alpha = 0.85f), radius = r, style = Stroke(width = 1.1.dp.toPx()))
            }
            else -> {
                drawCircle(color = tint.copy(alpha = 0.85f), radius = r)
            }
        }
    }
}

@Composable
private fun PoemInkHairline(width: Dp) {
    val color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Canvas(modifier = Modifier.size(width = width, height = 1.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

/**
 * 模式一：清赏无框版式（默认）
 * - 光学悬挂标点（句首透明标点平衡句尾标点，汉字群严格居中）
 * - 轻柔 Ruby 拼音（无框浮于字顶）
 * - 单击诗句聚焦该句，长按直接复制单句金句
 * - 默背模式将偶数句转为半透明墨雾胶囊，点击拂雾现字
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PoemEditorialVerses(
    segments: List<VerseSegment>,
    prosodyGrid: List<List<CharProsody>>,
    prosodyGuqinEnabled: Boolean,
    activeGuqinCharKey: String?,
    fontFamily: FontFamily,
    memoryVeilEnabled: Boolean,
    revealedVeilKeys: Set<String>,
    focusedLineIndex: Int?,
    onPluckChar: (String, Float, Float, CharProsody) -> Unit,
    onRevealVeil: (String) -> Unit,
    onToggleFocusLine: (Int) -> Unit,
) {
    val context = LocalContext.current
    val copiedMsg = stringResource(R.string.poem_verse_copied)
    val sealRed = poemSealColor()
    val baseDotColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        segments.forEachIndexed { segIndex, segment ->
            val veilKey = "seg:$segIndex"
            val isVeiled = memoryVeilEnabled && segIndex % 2 == 1 && veilKey !in revealedVeilKeys
            val isFocused = focusedLineIndex == null || focusedLineIndex == segIndex
            val lineAlpha by animateFloatAsState(
                targetValue = if (isFocused) 1f else 0.34f,
                label = "lineAlpha",
            )
            val lineText = remember(segment) {
                segment.cells.joinToString("") { it.char + it.trailing }
            }
            val lineProsody = prosodyGrid.getOrNull(segIndex).orEmpty()

            if (isVeiled) {
                GlassSurface(
                    style = GlassStyle.Medium,
                    borderWidth = 0.dp,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(onClick = { onRevealVeil(veilKey) })
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "· ".repeat(segment.cells.size.coerceIn(3, 7)).trim(),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = fontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        letterSpacing = 4.sp,
                    )
                }
            } else if (prosodyGuqinEnabled && lineProsody.size == segment.cells.size) {
                // 平仄抚琴模式：每字带平仄韵脚微标，点字即拨响 Oboe 五声音阶古琴泛音
                val hasPinyin = segment.pinyinTokens.size == segment.cells.size
                SoundEffectOnInteraction(enabled = false) {
                    FlexBox(
                        modifier = Modifier.alpha(lineAlpha),
                        config = {
                            wrap(FlexWrap.Wrap)
                            justifyContent(FlexJustifyContent.Center)
                            rowGap(8.dp)
                        },
                    ) {
                        segment.cells.forEachIndexed { idx, cell ->
                            val charProsody = lineProsody[idx]
                            val charKey = "$segIndex:$idx"
                            val isActive = activeGuqinCharKey == charKey
                            val charScale by animateFloatAsState(
                                targetValue = if (isActive) 1.18f else 1f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "guqinCharScale",
                            )
                            val charColor by animateColorAsState(
                                targetValue = when {
                                    isActive -> if (charProsody.isRhyme) sealRed else MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                label = "guqinCharColor",
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = charScale
                                        scaleY = charScale
                                    }
                                    .clip(RoundedCornerShape(8.dp))
                                    .combinedClickable(
                                        onClick = {
                                            val nx = 0.24f + (idx.toFloat() / segment.cells.size.coerceAtLeast(1)) * 0.52f
                                            val ny = (0.72f - (segIndex.toFloat() / segments.size.coerceAtLeast(1)) * 0.36f).coerceIn(0.25f, 0.80f)
                                            onPluckChar(charKey, nx, ny, charProsody)
                                        },
                                        onLongClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("poem_verse", lineText))
                                            AppToastHost.showToast(message = copiedMsg, icon = Icons.Outlined.LineCopy)
                                        },
                                    )
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            ) {
                                if (hasPinyin) {
                                    Text(
                                        text = segment.pinyinTokens[idx],
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    )
                                }
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = cell.char,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontFamily = fontFamily,
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                        color = charColor,
                                    )
                                    if (cell.trailing.isNotEmpty()) {
                                        Text(
                                            text = cell.trailing,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontFamily = fontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                ProsodyToneDot(
                                    tone = charProsody.tone,
                                    isRhyme = charProsody.isRhyme,
                                    sealColor = sealRed,
                                    baseColor = baseDotColor,
                                )
                            }
                        }
                    }
                }
            } else {
                val hasPinyin = segment.pinyinTokens.size == segment.cells.size
                val trailingPunct = segment.cells.lastOrNull()?.trailing.orEmpty()
                Box(
                    modifier = Modifier
                        .alpha(lineAlpha)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = {
                                if (memoryVeilEnabled && segIndex % 2 == 1) {
                                    onRevealVeil(veilKey)
                                } else {
                                    onToggleFocusLine(segIndex)
                                }
                            },
                            onLongClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("poem_verse", lineText))
                                AppToastHost.showToast(
                                    message = copiedMsg,
                                    icon = Icons.Outlined.LineCopy,
                                )
                            },
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    if (hasPinyin) {
                        FlexBox(
                            config = {
                                wrap(FlexWrap.Wrap)
                                justifyContent(FlexJustifyContent.Center)
                                rowGap(8.dp)
                            },
                        ) {
                            segment.cells.forEachIndexed { idx, cell ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                ) {
                                    Text(
                                        text = segment.pinyinTokens[idx],
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    )
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Text(
                                            text = cell.char,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontFamily = fontFamily,
                                            fontWeight = FontWeight.Normal,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (cell.trailing.isNotEmpty()) {
                                            Text(
                                                text = cell.trailing,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontFamily = fontFamily,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // 悬挂标点：句首隐形占位平衡句尾标点，视觉轴绝对居中
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (trailingPunct.isNotEmpty() && segment.cells.size <= 10) {
                                Text(
                                    text = trailingPunct,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontFamily = fontFamily,
                                    color = Color.Transparent,
                                )
                            }
                            Text(
                                text = lineText,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 3.sp,
                                    lineHeight = 36.sp,
                                    lineHeightStyle = LineHeightStyle(
                                        alignment = LineHeightStyle.Alignment.Center,
                                        trim = LineHeightStyle.Trim.None,
                                        mode = LineHeightStyle.Mode.PerLine,
                                    ),
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 模式二：宣纸右起竖排长卷（古籍右→左阅读顺序，支持横向平滑拖卷）
 * 在 Pad 横屏与手机端绝句/律诗场景极具古韵。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PoemVerticalScrollCanvas(
    poem: Poem,
    titleParts: com.wanbaohe.poem.model.PoemTitleParts,
    sealText: String,
    sealConfig: PoemSealConfig,
    segments: List<VerseSegment>,
    fontFamily: FontFamily,
    memoryVeilEnabled: Boolean,
    revealedVeilKeys: Set<String>,
    focusedLineIndex: Int?,
    prosodyGuqinEnabled: Boolean,
    isAutoStrumming: Boolean,
    onToggleAutoStrum: () -> Unit,
    onRevealVeil: (String) -> Unit,
    onToggleFocusLine: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenSealWorkshop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val reversedSegments = remember(segments) { segments.withIndex().toList().reversed() }
    val ruleColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            visible = prosodyGuqinEnabled,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            GuqinAutoStrumPill(
                isAutoStrumming = isAutoStrumming,
                onToggleAutoStrum = onToggleAutoStrum,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            contentAlignment = Alignment.Center,
        ) {
        Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // 左侧落款朱印（尾卷压印，长按可定制私人闲章）
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 36.dp),
            ) {
                PoemCinnabarSeal(
                    text = sealText,
                    filled = poem.isFavorite,
                    sealConfig = sealConfig,
                    size = 24.dp,
                    onClick = onToggleFavorite,
                    onLongClick = onOpenSealWorkshop,
                )
                if (poem.author.isNotBlank()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        poem.author.forEach { ch ->
                            Text(
                                text = ch.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = fontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 20.sp,
                            )
                        }
                    }
                }
            }

            // 竖排诗句列（自右向左阅读，列表倒序排布）
            reversedSegments.forEach { (segIndex, segment) ->
                val veilKey = "seg:$segIndex"
                val isVeiled = memoryVeilEnabled && segIndex % 2 == 1 && veilKey !in revealedVeilKeys
                val isFocused = focusedLineIndex == null || focusedLineIndex == segIndex
                val colAlpha by animateFloatAsState(
                    targetValue = if (isFocused) 1f else 0.34f,
                    label = "vColAlpha",
                )

                Row(verticalAlignment = Alignment.Top) {
                    // 极淡竖向乌丝栏参考线
                    Canvas(
                        modifier = Modifier
                            .width(1.dp)
                            .height((segment.cells.size.coerceAtLeast(5) * 34).dp)
                            .padding(top = 6.dp),
                    ) {
                        drawLine(
                            color = ruleColor,
                            start = Offset(0f, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = 0.75.dp.toPx(),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))

                    if (isVeiled) {
                        GlassSurface(
                            style = GlassStyle.Medium,
                            borderWidth = 0.dp,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(onClick = { onRevealVeil(veilKey) })
                                .padding(horizontal = 10.dp, vertical = 20.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                repeat(segment.cells.size.coerceIn(4, 7)) {
                                    Text(
                                        text = "·",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .alpha(colAlpha)
                                .clip(RoundedCornerShape(10.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (memoryVeilEnabled && segIndex % 2 == 1) {
                                            onRevealVeil(veilKey)
                                        } else {
                                            onToggleFocusLine(segIndex)
                                        }
                                    },
                                )
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            segment.cells.forEachIndexed { idx, cell ->
                                val py = segment.pinyinTokens.getOrNull(idx)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = cell.char,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontFamily = fontFamily,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            lineHeight = 30.sp,
                                        )
                                        if (!py.isNullOrBlank()) {
                                            Text(
                                                text = py,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 8.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                modifier = Modifier.padding(start = 2.dp),
                                            )
                                        }
                                    }
                                    if (cell.trailing.isNotEmpty()) {
                                        Text(
                                            text = cell.trailing,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = fontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 14.sp,
                                            modifier = Modifier.padding(start = 16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 最右侧卷首诗题列
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(start = 6.dp),
            ) {
                val verticalTitle = (titleParts.cipai?.let { "$it·" }.orEmpty() + titleParts.mainTitle)
                    .take(14)
                verticalTitle.forEach { ch ->
                    Text(
                        text = ch.toString(),
                        style = if (verticalTitle.length > 8) {
                            MaterialTheme.typography.titleMedium
                        } else {
                            MaterialTheme.typography.titleLarge
                        },
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 26.sp,
                    )
                }
            }
        }
        }
    }
}

/**
 * 模式三：升级版淡墨/朱砂虚线米字格习字模式（替代原硬实线灰框田字格）
 * 点击任意单字可展示大号单字与拼音聚焦浮签。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PoemCalligraphyGridVerses(
    segments: List<VerseSegment>,
    fontFamily: FontFamily,
    memoryVeilEnabled: Boolean,
    revealedVeilKeys: Set<String>,
    onRevealVeil: (String) -> Unit,
    onOpenCalligraphyChar: (Int) -> Unit,
) {
    val sealAccent = poemSealColor()
    var globalCharCursor = 0

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.poem_calligraphy_tap_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
        )

        segments.forEachIndexed { segIndex, segment ->
            val segStartOffset = globalCharCursor
            globalCharCursor += segment.cells.size
            val veilKey = "seg:$segIndex"
            val isVeiled = memoryVeilEnabled && segIndex % 2 == 1 && veilKey !in revealedVeilKeys
            if (isVeiled) {
                GlassSurface(
                    style = GlassStyle.Medium,
                    borderWidth = 0.dp,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(onClick = { onRevealVeil(veilKey) })
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.poem_veil_tap_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                FlexBox(
                    config = {
                        wrap(FlexWrap.Wrap)
                        justifyContent(FlexJustifyContent.Center)
                        rowGap(10.dp)
                    },
                ) {
                    segment.cells.forEachIndexed { cellIndex, cell ->
                        val py = segment.pinyinTokens.getOrNull(cellIndex)
                        val flatIndex = segStartOffset + cellIndex
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            if (py != null) {
                                Text(
                                    text = py,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(verticalAlignment = Alignment.Bottom) {
                                MiZiGeCell(
                                    text = cell.char,
                                    fontFamily = fontFamily,
                                    accentColor = sealAccent,
                                    onClick = { onOpenCalligraphyChar(flatIndex) },
                                )
                                if (cell.trailing.isNotEmpty()) {
                                    Text(
                                        text = cell.trailing,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = fontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 1.dp, bottom = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 淡墨虚线米字格（圆角微透外框 + 细虚线十字与对角线，温润克制） */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MiZiGeCell(
    text: String,
    fontFamily: FontFamily,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val outerColor = accentColor.copy(alpha = 0.30f)
    val guideColor = accentColor.copy(alpha = 0.16f)
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f) }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(6.dp))
            .combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 0.9.dp.toPx()
            val corner = 6.dp.toPx()
            drawRoundRect(
                color = outerColor,
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = stroke),
            )
            // 横竖中线（虚线）
            drawLine(
                color = guideColor,
                start = Offset(size.width / 2f, 2.dp.toPx()),
                end = Offset(size.width / 2f, size.height - 2.dp.toPx()),
                strokeWidth = stroke,
                pathEffect = dash,
            )
            drawLine(
                color = guideColor,
                start = Offset(2.dp.toPx(), size.height / 2f),
                end = Offset(size.width - 2.dp.toPx(), size.height / 2f),
                strokeWidth = stroke,
                pathEffect = dash,
            )
            // 极淡对角米字线
            drawLine(
                color = guideColor.copy(alpha = 0.09f),
                start = Offset(4.dp.toPx(), 4.dp.toPx()),
                end = Offset(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                strokeWidth = stroke,
                pathEffect = dash,
            )
            drawLine(
                color = guideColor.copy(alpha = 0.09f),
                start = Offset(size.width - 4.dp.toPx(), 4.dp.toPx()),
                end = Offset(4.dp.toPx(), size.height - 4.dp.toPx()),
                strokeWidth = stroke,
                pathEffect = dash,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * 统一品鉴面板（手机端在 BottomSheet 中复用，Pad 横屏作为右侧 42% 常驻青玉书案）。
 * 彻底消灭原主页占屏 55% 的两张空 AI 广告牌，提供克制、一触即达的赏析/译文/历史/搜诗协同体验。
 */
@Composable
internal fun PoemStudyPanel(
    poem: Poem,
    uiState: PoemUiState,
    includeSearchTab: Boolean,
    onSelectTab: (PoemStudyTab) -> Unit,
    onGenerateInsight: () -> Unit,
    onGenerateTranslation: () -> Unit,
    onGeneratePinyin: () -> Unit,
    onSelectPoem: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onToggleHistoryFavoritesOnly: () -> Unit,
    onDeskSearchQueryChange: (String) -> Unit,
    onDeskSearch: (String?) -> Unit,
    onOpenDeskPoem: (Poem) -> Unit,
    onDownloadOffline: () -> Unit = {},
    onCancelOffline: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tabs = remember(includeSearchTab) {
        if (includeSearchTab) {
            listOf(PoemStudyTab.INSIGHT, PoemStudyTab.TRANSLATION, PoemStudyTab.HISTORY, PoemStudyTab.SEARCH)
        } else {
            listOf(PoemStudyTab.INSIGHT, PoemStudyTab.TRANSLATION, PoemStudyTab.HISTORY)
        }
    }
    val activeTab = if (uiState.selectedStudyTab in tabs) uiState.selectedStudyTab else tabs.first()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 顶部分段切换器
        GlassSegmentedButtonRow(
            options = tabs,
            selectedOption = activeTab,
            onOptionSelected = onSelectTab,
            modifier = Modifier.fillMaxWidth(),
            label = { tab ->
                Text(
                    text = stringResource(tab.labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )

        // 拼音快捷状态胶囊（仅在赏析/译文页签显示，极轻不打扰主诗卷）
        if (activeTab == PoemStudyTab.INSIGHT || activeTab == PoemStudyTab.TRANSLATION) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val pinyinReady = poem.isPinyinAligned()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GlassFilterChip(
                        selected = pinyinReady,
                        onClick = onGeneratePinyin,
                        enabled = !uiState.isGeneratingPinyin,
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (uiState.isGeneratingPinyin) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 1.6.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.LineRecordVoiceOver,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        when {
                                            uiState.isGeneratingPinyin -> R.string.poem_generating_pinyin
                                            pinyinReady -> R.string.poem_pinyin_done
                                            else -> R.string.poem_ai_pinyin
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        },
                    )
                    if (pinyinReady && !uiState.isGeneratingPinyin) {
                        IconButton(
                            onClick = onGeneratePinyin,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineRestartAlt,
                                contentDescription = stringResource(R.string.poem_regenerate),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                // 已有赏析/译文时提供克制重生成按钮
                val canRegenerate = when (activeTab) {
                    PoemStudyTab.INSIGHT -> !poem.aiInsight.isNullOrBlank() && !uiState.isGeneratingInsight
                    PoemStudyTab.TRANSLATION -> !poem.translation.isNullOrBlank() && !uiState.isGeneratingTranslation
                    PoemStudyTab.HISTORY, PoemStudyTab.SEARCH -> false
                }
                if (canRegenerate) {
                    GlassTextButton(
                        onClick = {
                            if (activeTab == PoemStudyTab.INSIGHT) onGenerateInsight() else onGenerateTranslation()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineRestartAlt,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.poem_regenerate),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        // 页签内容区
        when (activeTab) {
            PoemStudyTab.INSIGHT -> {
                PoemAiBodyView(
                    content = uiState.streamingInsight ?: poem.aiInsight,
                    reasoning = uiState.streamingReasoning,
                    isGenerating = uiState.isGeneratingInsight,
                    generatingText = stringResource(R.string.poem_generating_insight),
                    error = uiState.insightError,
                    actionLabel = stringResource(R.string.poem_insight_title),
                    actionIcon = Icons.Outlined.LineBook,
                    onGenerate = onGenerateInsight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                )
            }

            PoemStudyTab.TRANSLATION -> {
                PoemAiBodyView(
                    content = poem.translation,
                    reasoning = null,
                    isGenerating = uiState.isGeneratingTranslation,
                    generatingText = stringResource(R.string.poem_generating_translation),
                    error = uiState.translationError,
                    actionLabel = stringResource(R.string.poem_translation_title),
                    actionIcon = Icons.Outlined.LineAutoStories,
                    onGenerate = onGenerateTranslation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                )
            }

            PoemStudyTab.HISTORY -> {
                PoemHistoryListContent(
                    history = uiState.history,
                    currentPoemId = poem.id,
                    favoritesOnly = uiState.historyFavoritesOnly,
                    onToggleFavoritesOnly = onToggleHistoryFavoritesOnly,
                    onSelect = onSelectPoem,
                    onClear = onClearHistory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                )
            }

            PoemStudyTab.SEARCH -> {
                PoemDeskQuickSearchContent(
                    query = uiState.deskSearchQuery,
                    results = uiState.deskSearchResults,
                    isSearching = uiState.isDeskSearching,
                    hasSearched = uiState.deskHasSearched,
                    currentPoemId = poem.id,
                    offlineState = uiState.offlineState,
                    onQueryChange = onDeskSearchQueryChange,
                    onSearch = onDeskSearch,
                    onSelectPoem = onOpenDeskPoem,
                    onDownloadOffline = onDownloadOffline,
                    onCancelOffline = onCancelOffline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                )
            }
        }
    }
}

@Composable
private fun PoemAiBodyView(
    content: String?,
    reasoning: String?,
    isGenerating: Boolean,
    generatingText: String,
    error: String?,
    actionLabel: String,
    actionIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onGenerate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!reasoning.isNullOrBlank()) {
            ReasoningCollapseSection(
                reasoning = reasoning,
                isStreaming = isGenerating && content.isNullOrBlank(),
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
        }

        when {
            isGenerating && content.isNullOrBlank() -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = generatingText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            !content.isNullOrBlank() -> {
                StreamingMarkdownContent(
                    content = content,
                    isStreaming = isGenerating,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (error != null) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                        )
                    }
                    GlassTonalButton(
                        onClick = onGenerate,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Icon(
                            imageVector = actionIcon,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(18.dp),
                        )
                        Text(text = stringResource(R.string.poem_generate_section_fmt, actionLabel))
                    }
                }
            }
        }
    }
}

/** Pad 右侧书案内置快捷搜诗（含飞花令意象胶囊，点击任意诗即刻联动左侧诗卷） */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PoemDeskQuickSearchContent(
    query: String,
    results: List<Poem>,
    isSearching: Boolean,
    hasSearched: Boolean,
    currentPoemId: Long,
    offlineState: com.wanbaohe.poem.service.PoemOfflineState,
    onQueryChange: (String) -> Unit,
    onSearch: (String?) -> Unit,
    onSelectPoem: (Poem) -> Unit,
    onDownloadOffline: () -> Unit,
    onCancelOffline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassSearchTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = stringResource(R.string.poem_search_hint),
            onSubmit = { onSearch(null) },
        )

        if (offlineState !is com.wanbaohe.poem.service.PoemOfflineState.Ready) {
            PoemOfflineGuideBanner(
                offlineState = offlineState,
                hintText = stringResource(R.string.poem_offline_search_hint),
                onDownload = onDownloadOffline,
                onCancel = onCancelOffline,
            )
        }

        if (!hasSearched && !isSearching) {
            Text(
                text = stringResource(R.string.poem_imagery_section_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlexBox(
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                PoemMoodAnalyzer.imageryCollections.forEach { item ->
                    GlassFilterChip(
                        selected = false,
                        onClick = { onSearch(item.query) },
                        label = { Text(text = "${item.sealGlyph} · ${item.title}") },
                    )
                }
            }
        } else if (isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        } else if (results.isEmpty()) {
            Text(
                text = stringResource(R.string.poem_search_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                results.forEach { item ->
                    val selected = item.id == currentPoemId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassBackground(
                                style = if (selected) GlassStyle.Medium else GlassStyle.Thin,
                                shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                            )
                            .combinedClickable(onClick = { onSelectPoem(item) })
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PoemCinnabarSeal(
                            text = item.dynastySealText(),
                            filled = item.isFavorite,
                            size = 20.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOf(item.author, item.content.firstOrNull().orEmpty())
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
