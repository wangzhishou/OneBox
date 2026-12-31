package com.wanbaohe.chinesezodiac.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.wanbaohe.chinesezodiac.data.ChineseZodiacCatalog
import com.wanbaohe.chinesezodiac.model.ChineseZodiacUiState
import com.wanbaohe.core.interfaces.chinesezodiac.ChineseZodiacProfile
import com.wanbaohe.core.interfaces.chinesezodiac.SexagenaryYearInfo
import com.wanbaohe.core.interfaces.chinesezodiac.WuXingElement
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val TileShape = RoundedCornerShape(16.dp)
private val TileSize = 52.dp

/** 地支与当前生肖的关系，决定方位盘上的配色。 */
internal enum class BranchRole { NONE, ACTIVE, SAN_HE, LIU_HE, LIU_CHONG }

@Immutable
private data class BranchTone(val container: Color, val content: Color, val caption: Color, val style: GlassStyle)

private fun ColorScheme.toneOf(role: BranchRole): BranchTone = when (role) {
    BranchRole.NONE -> BranchTone(surfaceContainer, onSurface, onSurfaceVariant, GlassStyle.Thin)
    BranchRole.ACTIVE -> BranchTone(primaryContainer, onPrimaryContainer, onPrimaryContainer, GlassStyle.Dense)
    BranchRole.SAN_HE -> BranchTone(primaryContainer, primary, primary, GlassStyle.Medium)
    BranchRole.LIU_HE -> BranchTone(tertiaryContainer, tertiary, tertiary, GlassStyle.Medium)
    BranchRole.LIU_CHONG -> BranchTone(errorContainer, error, error, GlassStyle.Medium)
}

internal fun ColorScheme.relationColor(role: BranchRole): Color = toneOf(role).content

private fun ChineseZodiacUiState.roleOf(index: Int): BranchRole = when {
    index == activeZodiac.index -> BranchRole.ACTIVE
    compareCurrentYear && index == currentYearBranchIndex -> BranchRole.SAN_HE
    showSanHe && index in activeZodiac.sanHeIndices -> BranchRole.SAN_HE
    showLiuHe && index == activeZodiac.liuHeIndex -> BranchRole.LIU_HE
    showLiuChong && index == activeZodiac.liuChongIndex -> BranchRole.LIU_CHONG
    else -> BranchRole.NONE
}

/** 干支字牌：宋体大字 + 一行小注，可选右上角当前系统时辰微光点。 */
@Composable
internal fun GanZhiTile(
    glyph: String,
    caption: String,
    modifier: Modifier = Modifier,
    role: BranchRole = BranchRole.NONE,
    style: GlassStyle? = null,
    showHourDot: Boolean = false,
) {
    val tone = MaterialTheme.colorScheme.toneOf(role)
    val dotColor = if (role == BranchRole.ACTIVE) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer
    GlassSurface(
        modifier = modifier.size(TileSize),
        style = style ?: tone.style,
        shape = TileShape,
        color = tone.container,
        borderWidth = 0.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 3.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = glyph,
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tone.content,
                    maxLines = 1,
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp),
                    color = tone.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 11.sp, stepSize = 0.5.sp),
                )
            }
            if (showHourDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 5.dp, end = 5.dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
        }
    }
}

/** 头卡里的一对字牌，叠在玻璃面板上，用最厚一档保证深色下也看得清。 */
@Composable
private fun TilePair(
    first: Pair<String, WuXingElement>,
    firstRole: BranchRole,
    second: Pair<String, WuXingElement>,
    secondRole: BranchRole,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        GanZhiTile(first.first, stringResource(wuXingNameRes(first.second)), role = firstRole, style = GlassStyle.Dense)
        GanZhiTile(second.first, stringResource(wuXingNameRes(second.second)), role = secondRole, style = GlassStyle.Dense)
    }
}

/** 年柱：左天干、右地支，各自标注五行。 */
@Composable
internal fun YearPillar(info: SexagenaryYearInfo) = TilePair(
    first = info.heavenlyStem to info.stemElement,
    firstRole = BranchRole.LIU_HE,
    second = info.earthlyBranch to info.zodiac.fixedElement,
    secondRole = BranchRole.SAN_HE,
)

/** 合盘：双方的年支。 */
@Composable
internal fun SynastryBranches(first: ChineseZodiacProfile, second: ChineseZodiacProfile) = TilePair(
    first = first.earthlyBranch to first.fixedElement,
    firstRole = BranchRole.SAN_HE,
    second = second.earthlyBranch to second.fixedElement,
    secondRole = BranchRole.LIU_HE,
)

/** 十二地支横条，选中项自动居中，并微亮标出当前系统时辰。 */
@Composable
internal fun BranchRail(
    zodiacs: List<ChineseZodiacProfile>,
    activeIndex: Int,
    currentHourIndex: Int = -1,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        val layout = listState.layoutInfo
        val itemSize = layout.visibleItemsInfo.firstOrNull()?.size ?: 0
        listState.animateScrollToItem(activeIndex, -(layout.viewportSize.width - itemSize) / 2)
    }
    LazyRow(
        state = listState,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        modifier = modifier.fillMaxWidth(),
    ) {
        itemsIndexed(zodiacs, key = { _, z -> z.index }, contentType = { _, _ -> "branch" }) { _, z ->
            BranchButton(
                zodiac = z,
                role = if (z.index == activeIndex) BranchRole.ACTIVE else BranchRole.NONE,
                showHourDot = z.index == currentHourIndex,
                onSelect = onSelect,
            )
        }
    }
}

@Composable
private fun BranchButton(
    zodiac: ChineseZodiacProfile,
    role: BranchRole,
    onSelect: (Int) -> Unit,
    showHourDot: Boolean = false,
    modifier: Modifier = Modifier,
) {
    GanZhiTile(
        glyph = zodiac.earthlyBranch,
        caption = stringResource(zodiacNameRes(zodiac.index)),
        role = role,
        showHourDot = showHourDot,
        modifier = modifier
            .clip(TileShape)
            .selectable(
                selected = role == BranchRole.ACTIVE,
                role = Role.RadioButton,
                onClick = { onSelect(zodiac.index) },
            ),
    )
}

// ─── 十二支方位盘 ────────────────────────────────────────────────────────────

/** 与原生相机的取景规则一致：窄屏按宽度、宽屏按高度，盘面始终套在生肖外圈。 */
private fun dialRadius(width: Dp, height: Dp): Dp = min(width, height * 0.48f) * 0.40f

/** 传统方位：子在下（北）、午在上（南）、卯在左（东）、酉在右（西）。 */
private fun branchDirection(index: Int): Offset {
    val angle = index * PI / 6.0
    return Offset(-sin(angle).toFloat(), cos(angle).toFloat())
}

/** 三合、六合、六冲连线，铺在 3D 画布下方，生肖自然遮住中段。 */
@Composable
internal fun BranchDialLines(state: ChineseZodiacUiState, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    val clashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(16f, 14f)) }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val radius = dialRadius(maxWidth, maxHeight)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val active = state.activeZodiac
            val r = radius.toPx()
            if (state.showSanHe) {
                val trio = listOf(active.index) + active.sanHeIndices
                val color = colorScheme.relationColor(BranchRole.SAN_HE)
                trio.indices.forEach { i -> link(trio[i], trio[(i + 1) % trio.size], r, color) }
            }
            if (state.showLiuHe) {
                link(active.index, active.liuHeIndex, r, colorScheme.relationColor(BranchRole.LIU_HE))
            }
            if (state.showLiuChong) {
                link(active.index, active.liuChongIndex, r, colorScheme.relationColor(BranchRole.LIU_CHONG), clashEffect)
            }
            if (state.compareCurrentYear && state.currentYearBranchIndex != active.index) {
                val yrColor = if (state.currentYearBranchIndex == active.liuChongIndex) {
                    colorScheme.relationColor(BranchRole.LIU_CHONG)
                } else {
                    colorScheme.tertiary
                }
                link(active.index, state.currentYearBranchIndex, r, yrColor)
            }
        }
    }
}

private fun DrawScope.link(from: Int, to: Int, radius: Float, color: Color, effect: PathEffect? = null) {
    val a = center + branchDirection(from) * radius
    val b = center + branchDirection(to) * radius
    val delta = b - a
    val length = hypot(delta.x, delta.y)
    // 两端让开字牌，连线不从文字底下穿过。
    val inset = delta * ((TileSize.toPx() * 0.60f) / length)
    drawLine(
        color = color,
        start = a + inset,
        end = b - inset,
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
        pathEffect = effect,
    )
}

/** 方位盘上的十二枚字牌，可直接点选。 */
@Composable
internal fun BranchDial(
    state: ChineseZodiacUiState,
    zodiacs: List<ChineseZodiacProfile>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val radius = dialRadius(maxWidth, maxHeight)
        zodiacs.forEach { z ->
            val direction = branchDirection(z.index)
            BranchButton(
                zodiac = z,
                role = state.roleOf(z.index),
                onSelect = onSelect,
                modifier = Modifier.absoluteOffset(x = radius * direction.x, y = radius * direction.y),
            )
        }
    }
}

// ─── 干支字尺 ────────────────────────────────────────────────────────────────

/** 十天干与十二地支各一行，当前年份落在哪一格一目了然。 */
@Composable
internal fun GanZhiRuler(
    info: SexagenaryYearInfo,
    zodiacs: List<ChineseZodiacProfile>,
    onSelectYear: (Int) -> Unit,
    onSelectZodiac: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row {
            ChineseZodiacCatalog.heavenlyStems.forEachIndexed { index, stem ->
                RulerCell(
                    glyph = stem,
                    role = if (index == info.heavenlyStemIndex) BranchRole.LIU_HE else BranchRole.NONE,
                    onClick = { onSelectYear(nearestYearOfStem(index, info)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Row {
            zodiacs.forEach { z ->
                RulerCell(
                    glyph = z.earthlyBranch,
                    role = if (z.index == info.earthlyBranchIndex) BranchRole.SAN_HE else BranchRole.NONE,
                    onClick = { onSelectZodiac(z.index) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun nearestYearOfStem(stemIndex: Int, info: SexagenaryYearInfo): Int {
    val forward = (stemIndex - info.heavenlyStemIndex + 10) % 10
    val year = info.effectiveYear + if (forward > 5) forward - 10 else forward
    return when {
        year < 1900 -> year + 10
        year > 2100 -> year - 10
        else -> year
    }
}

@Composable
private fun RulerCell(
    glyph: String,
    role: BranchRole,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = role != BranchRole.NONE
    val tone = MaterialTheme.colorScheme.toneOf(role)
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier.size(width = 28.dp, height = 34.dp),
            style = if (selected) GlassStyle.Dense else GlassStyle.Transparent,
            shape = RoundedCornerShape(10.dp),
            color = tone.container,
            borderWidth = 0.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = glyph,
                    fontFamily = FontFamily.Serif,
                    fontSize = 16.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) tone.content else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
