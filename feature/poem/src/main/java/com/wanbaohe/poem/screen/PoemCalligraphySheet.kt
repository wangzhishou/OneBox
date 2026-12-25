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

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowLeft
import com.t8rin.imagetoolbox.core.resources.icons.line.LineKeyboardArrowRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.t8rin.imagetoolbox.core.resources.icons.line.LineUndo
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.poem.R
import java.io.File
import kotlin.math.hypot

@Immutable
internal data class CalligraphyCharItem(
    val char: String,
    val pinyin: String?,
)

private data class BrushSample(
    val normX: Float,
    val normY: Float,
    val widthRatio: Float,
)

private data class BrushStroke(
    val samples: List<BrushSample>,
    val color: Color,
)

private enum class CalligraphyInk(val labelRes: Int) {
    PINE_SOOT(R.string.poem_calligraphy_ink_black),
    CINNABAR(R.string.poem_calligraphy_ink_red),
    MINERAL_BLUE(R.string.poem_calligraphy_ink_blue),
}

/**
 * 米字格真·指尖毛笔临摹画板：
 * - 根据手指滑动速度动态估算毛笔顿笔粗细（慢则浓墨顿笔、快则提笔细锋）；
 * - 支持全诗逐字切换、撤销/重写、三色墨水、以及一键导出高清临摹墨宝图分享。
 */
@Composable
internal fun PoemCalligraphyPracticeSheet(
    visible: Boolean,
    chars: List<CalligraphyCharItem>,
    initialIndex: Int,
    fontFamily: FontFamily,
    customFontPath: String?,
    poemTitle: String,
    onShareBitmap: (Bitmap) -> Unit,
    onDismiss: () -> Unit,
) {
    if (chars.isEmpty()) return

    var currentIndex by remember(chars, initialIndex, visible) {
        mutableIntStateOf(initialIndex.coerceIn(0, chars.lastIndex))
    }
    var selectedInk by remember { mutableStateOf(CalligraphyInk.PINE_SOOT) }
    val strokes = remember(currentIndex, visible) { mutableStateListOf<BrushStroke>() }
    var activeSamples by remember(currentIndex, visible) { mutableStateOf<List<BrushSample>>(emptyList()) }
    var lastTimeMs by remember(currentIndex) { mutableStateOf(0L) }
    var lastWidthRatio by remember(currentIndex) { mutableStateOf(0.042f) }

    val colorScheme = MaterialTheme.colorScheme
    val sealRed = poemSealColor()
    val currentInkColor = when (selectedInk) {
        CalligraphyInk.PINE_SOOT -> colorScheme.onSurface
        CalligraphyInk.CINNABAR -> sealRed
        CalligraphyInk.MINERAL_BLUE -> colorScheme.primary
    }
    val currentItem = chars[currentIndex]

    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
    ) {
        SoundEffectOnInteraction(enabled = false) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal)
                    .padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 顶栏：当前字 + 拼音 + 逐字切换
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.poem_calligraphy_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = buildString {
                                append(currentItem.char)
                                if (!currentItem.pinyin.isNullOrBlank()) {
                                    append(" · ").append(currentItem.pinyin)
                                }
                                append("  (").append(currentIndex + 1).append('/').append(chars.size).append(')')
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        GlassIconButton(
                            onClick = { if (currentIndex > 0) currentIndex -= 1 },
                            enabled = currentIndex > 0,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineKeyboardArrowLeft,
                                contentDescription = stringResource(R.string.poem_calligraphy_prev),
                            )
                        }
                        GlassIconButton(
                            onClick = { if (currentIndex < chars.lastIndex) currentIndex += 1 },
                            enabled = currentIndex < chars.lastIndex,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineKeyboardArrowRight,
                                contentDescription = stringResource(R.string.poem_calligraphy_next),
                            )
                        }
                    }
                }

                // 大号米字格毛笔书写舞台
                GlassSurface(
                    style = GlassStyle.Thin,
                    borderWidth = 0.dp,
                    color = colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp)),
                ) {
                    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(currentIndex, currentInkColor) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        lastTimeMs = System.currentTimeMillis()
                                        lastWidthRatio = 0.056f
                                        activeSamples = listOf(
                                            BrushSample(
                                                normX = (offset.x / w).coerceIn(0f, 1f),
                                                normY = (offset.y / h).coerceIn(0f, 1f),
                                                widthRatio = lastWidthRatio,
                                            )
                                        )
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val nx = (change.position.x / w).coerceIn(0f, 1f)
                                        val ny = (change.position.y / h).coerceIn(0f, 1f)
                                        val prev = activeSamples.lastOrNull()
                                        val now = System.currentTimeMillis()
                                        val dt = (now - lastTimeMs).coerceAtLeast(8L)
                                        val dist = if (prev != null) hypot(nx - prev.normX, ny - prev.normY) else 0f
                                        val speed = dist / (dt / 1000f)
                                        // 速度越慢笔锋越粗（顿笔聚墨），速度越快笔锋越细（飞白提锋）
                                        val targetWidth = (0.062f - speed * 0.015f).coerceIn(0.018f, 0.064f)
                                        val smoothWidth = lastWidthRatio * 0.65f + targetWidth * 0.35f
                                        lastTimeMs = now
                                        lastWidthRatio = smoothWidth
                                        activeSamples = activeSamples + BrushSample(nx, ny, smoothWidth)
                                    },
                                    onDragEnd = {
                                        if (activeSamples.isNotEmpty()) {
                                            strokes += BrushStroke(activeSamples, currentInkColor)
                                            activeSamples = emptyList()
                                        }
                                    },
                                    onDragCancel = {
                                        activeSamples = emptyList()
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        // 底层淡墨描红字帖
                        Text(
                            text = currentItem.char,
                            fontFamily = fontFamily,
                            fontSize = 186.sp,
                            fontWeight = FontWeight.Normal,
                            color = colorScheme.onSurface.copy(alpha = 0.13f),
                        )

                        // 米字格虚线 + 毛笔笔锋路径
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val pad = 12.dp.toPx()
                            val outerColor = sealRed.copy(alpha = 0.35f)
                            val guideColor = sealRed.copy(alpha = 0.18f)
                            val gridStroke = 1.1.dp.toPx()

                            drawRoundRect(
                                color = outerColor,
                                topLeft = Offset(pad, pad),
                                size = androidx.compose.ui.geometry.Size(size.width - pad * 2, size.height - pad * 2),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                                style = Stroke(width = gridStroke),
                            )
                            drawLine(
                                color = guideColor,
                                start = Offset(size.width / 2f, pad),
                                end = Offset(size.width / 2f, size.height - pad),
                                strokeWidth = gridStroke,
                                pathEffect = dash,
                            )
                            drawLine(
                                color = guideColor,
                                start = Offset(pad, size.height / 2f),
                                end = Offset(size.width - pad, size.height / 2f),
                                strokeWidth = gridStroke,
                                pathEffect = dash,
                            )
                            drawLine(
                                color = guideColor.copy(alpha = 0.11f),
                                start = Offset(pad, pad),
                                end = Offset(size.width - pad, size.height - pad),
                                strokeWidth = gridStroke,
                                pathEffect = dash,
                            )
                            drawLine(
                                color = guideColor.copy(alpha = 0.11f),
                                start = Offset(size.width - pad, pad),
                                end = Offset(pad, size.height - pad),
                                strokeWidth = gridStroke,
                                pathEffect = dash,
                            )

                            fun drawBrushStroke(samples: List<BrushSample>, color: Color) {
                                if (samples.isEmpty()) return
                                if (samples.size == 1) {
                                    val s = samples.first()
                                    drawCircle(
                                        color = color,
                                        radius = (s.widthRatio * size.width) / 2f,
                                        center = Offset(s.normX * size.width, s.normY * size.height),
                                    )
                                    return
                                }
                                for (i in 1 until samples.size) {
                                    val p0 = samples[i - 1]
                                    val p1 = samples[i]
                                    val widthPx = ((p0.widthRatio + p1.widthRatio) * 0.5f) * size.width
                                    drawLine(
                                        color = color,
                                        start = Offset(p0.normX * size.width, p0.normY * size.height),
                                        end = Offset(p1.normX * size.width, p1.normY * size.height),
                                        strokeWidth = widthPx,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }

                            strokes.forEach { stroke ->
                                drawBrushStroke(stroke.samples, stroke.color)
                            }
                            if (activeSamples.isNotEmpty()) {
                                drawBrushStroke(activeSamples, currentInkColor)
                            }
                        }
                    }
                }

                // 墨色切换 + 撤销/清空/导出墨宝
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CalligraphyInk.entries.forEach { ink ->
                            GlassFilterChip(
                                selected = selectedInk == ink,
                                onClick = { selectedInk = ink },
                                label = { Text(text = stringResource(ink.labelRes)) },
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        GlassIconButton(
                            onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                            enabled = strokes.isNotEmpty(),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineUndo,
                                contentDescription = stringResource(R.string.poem_calligraphy_undo),
                            )
                        }
                        GlassIconButton(
                            onClick = { strokes.clear() },
                            enabled = strokes.isNotEmpty(),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LineDeleteOutline,
                                contentDescription = stringResource(R.string.poem_calligraphy_clear),
                            )
                        }
                    }
                }

                // 一键导出手写临摹墨宝
                GlassTonalButton(
                    onClick = {
                        val bmp = renderCalligraphyCard(
                            charText = currentItem.char,
                            poemTitle = poemTitle,
                            strokes = strokes.toList(),
                            customFontPath = customFontPath,
                            surfaceArgb = colorScheme.surface.toArgb(),
                            onSurfaceArgb = colorScheme.onSurface.toArgb(),
                            sealArgb = sealRed.toArgb(),
                        )
                        onShareBitmap(bmp)
                    },
                    enabled = strokes.isNotEmpty(),
                    color = colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineShare,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text(text = stringResource(R.string.poem_calligraphy_export))
                }
            }
        }
    }
}

private fun renderCalligraphyCard(
    charText: String,
    poemTitle: String,
    strokes: List<BrushStroke>,
    customFontPath: String?,
    surfaceArgb: Int,
    onSurfaceArgb: Int,
    sealArgb: Int,
): Bitmap {
    val size = 1080
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    canvas.drawColor(surfaceArgb)

    val pad = 110f
    val boxSize = size - pad * 2f

    // 淡朱砂米字格边框与虚线
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = sealArgb
        alpha = 90
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    canvas.drawRect(pad, pad, pad + boxSize, pad + boxSize, borderPaint)

    val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = sealArgb
        alpha = 46
        style = Paint.Style.STROKE
        strokeWidth = 2f
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(14f, 14f), 0f)
    }
    canvas.drawLine(size / 2f, pad, size / 2f, pad + boxSize, dashPaint)
    canvas.drawLine(pad, size / 2f, pad + boxSize, size / 2f, dashPaint)
    canvas.drawLine(pad, pad, pad + boxSize, pad + boxSize, dashPaint)
    canvas.drawLine(pad + boxSize, pad, pad, pad + boxSize, dashPaint)

    // 极淡底字印痕
    val typeface = customFontPath
        ?.let { path -> runCatching { File(path).takeIf { it.exists() }?.let { Typeface.createFromFile(it) } }.getOrNull() }
        ?: Typeface.SERIF
    val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        color = onSurfaceArgb
        alpha = 20
        textSize = boxSize * 0.72f
        textAlign = Paint.Align.CENTER
    }
    val fm = ghostPaint.fontMetrics
    val baseline = size / 2f - (fm.ascent + fm.descent) / 2f
    canvas.drawText(charText, size / 2f, baseline, ghostPaint)

    // 用户手写毛笔笔迹
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    strokes.forEach { stroke ->
        strokePaint.color = stroke.color.toArgb()
        val pts = stroke.samples
        if (pts.size == 1) {
            val s = pts.first()
            strokePaint.style = Paint.Style.FILL
            canvas.drawCircle(
                pad + s.normX * boxSize,
                pad + s.normY * boxSize,
                (s.widthRatio * boxSize) / 2f,
                strokePaint,
            )
            strokePaint.style = Paint.Style.STROKE
        } else {
            for (i in 1 until pts.size) {
                val p0 = pts[i - 1]
                val p1 = pts[i]
                strokePaint.strokeWidth = ((p0.widthRatio + p1.widthRatio) * 0.5f) * boxSize
                canvas.drawLine(
                    pad + p0.normX * boxSize,
                    pad + p0.normY * boxSize,
                    pad + p1.normX * boxSize,
                    pad + p1.normY * boxSize,
                    strokePaint,
                )
            }
        }
    }

    // 底部极克制诗题落款
    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        color = onSurfaceArgb
        alpha = 140
        textSize = 30f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("《$poemTitle》", size / 2f, size - 44f, footerPaint)
    return out
}
