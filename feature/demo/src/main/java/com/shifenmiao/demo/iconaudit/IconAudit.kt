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
 */

package com.shifenmiao.demo.iconaudit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 图标审查命中的规范异常类型（按严重程度排序）。
 */
enum class IconAuditIssue(
    val label: String,
    val shortLabel: String,
    val severity: Int,
) {
    OVERFLOW_CANVAS("画布越界", "越界", 0),
    NON_STANDARD_VIEWPORT("非 24×24 视口", "非24视口", 1),
    EXCEEDS_SAFE_AREA("超出 22×22 安全区", "超安全区", 2),
    TOO_SMALL("尺寸偏小 (<15.5)", "偏小", 3),
    OFF_CENTER("明显偏心 (>1.0)", "偏心", 4),
    STROKE_TOO_THIN("线条偏细 (<0.78)", "偏细", 5),
    STROKE_TOO_THICK("线条过粗/实心", "过粗/实心", 6),
    NON_LINE_STYLE("非 Line 来源", "非Line", 7),
}

/**
 * 图标在 24×24 基准坐标系下的精确审查结果。
 *
 * 与简单 `Path.getBounds()`（仅测贝塞尔控制点外接框）不同，本结果基于：
 * 1. 完整仿射变换矩阵（含平移、缩放、旋转与 pivot）；
 * 2. `Path.approximate()` 真实曲线边界，消除控制点外探误报；
 * 3. `96×96` 光栅化墨量面积 + `PathMeasure` 轮廓周长，计算填充型线性图标的等效线宽（`2 * Area / Perimeter`）。
 */
@Immutable
data class VectorAuditResult(
    val width24: Float,
    val height24: Float,
    val marginLeft24: Float,
    val marginTop24: Float,
    val marginRight24: Float,
    val marginBottom24: Float,
    val centerOffsetX24: Float,
    val centerOffsetY24: Float,
    val viewportWidth: Float,
    val viewportHeight: Float,
    val declaredStrokeWidths: Set<Float>,
    val effectiveStroke24: Float,
    val inkRatio: Float,
    val isLineStyle: Boolean,
    val issues: List<IconAuditIssue>,
    val severityScore: Float,
) {
    val minMargin24: Float =
        minOf(marginLeft24, marginTop24, marginRight24, marginBottom24)

    val maxCenterOffset24: Float =
        maxOf(abs(centerOffsetX24), abs(centerOffsetY24))

    val hasWarning: Boolean = issues.isNotEmpty()

    val primaryIssue: IconAuditIssue? = issues.firstOrNull()
}

@Immutable
data class AuditedIcon(
    val entry: ProjectIconEntry,
    val result: VectorAuditResult,
)

private const val RASTER_SCALE = 4f
private const val RASTER_SIZE = (24 * RASTER_SCALE).toInt()
private const val PATH_APPROX_ERROR_24 = 0.04f
private val BRAND_ICON_NAMES = setOf("Qq", "DshWhale", "Github", "Box")

/**
 * 复用光栅化缓冲，批量审查数百个图标时避免重复分配 Bitmap/ByteArray。
 */
private class AuditScratch : AutoCloseable {
    val bitmap: Bitmap = Bitmap.createBitmap(RASTER_SIZE, RASTER_SIZE, Bitmap.Config.ALPHA_8)
    val canvas: Canvas = Canvas(bitmap)
    val fillPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.BLACK
    }
    val strokePaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.BLACK
    }
    val pixels: ByteArray = ByteArray(RASTER_SIZE * RASTER_SIZE)
    val tmpRect: RectF = RectF()
    val tmpMatrix: Matrix = Matrix()

    fun resetBitmap() {
        bitmap.eraseColor(Color.TRANSPARENT)
    }

    override fun close() {
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
    }
}

/**
 * 批量精确审查项目图标（建议在 `Dispatchers.Default` 上执行）。
 */
fun auditProjectIcons(entries: List<ProjectIconEntry>): List<AuditedIcon> =
    AuditScratch().use { scratch ->
        entries.map { entry ->
            AuditedIcon(
                entry = entry,
                result = auditWithScratch(
                    vector = entry.vector,
                    shortVectorName = entry.shortVectorName,
                    scratch = scratch,
                ),
            )
        }
    }

/**
 * 单个图标审查入口（供 Preview 或单次调用使用）。
 */
fun auditImageVector(vector: ImageVector): VectorAuditResult =
    AuditScratch().use { scratch ->
        auditWithScratch(
            vector = vector,
            shortVectorName = vector.name.substringAfterLast('.'),
            scratch = scratch,
        )
    }

private fun auditWithScratch(
    vector: ImageVector,
    shortVectorName: String,
    scratch: AuditScratch,
): VectorAuditResult {
    scratch.resetBitmap()

    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY

    val declaredStrokes = linkedSetOf<Float>()
    var maxScaledStroke24 = 0f
    var fillPerimeter24 = 0f
    var hasFillPaths = false

    val rootMatrix = Matrix().apply {
        val sx = if (vector.viewportWidth > 0f) 24f / vector.viewportWidth else 1f
        val sy = if (vector.viewportHeight > 0f) 24f / vector.viewportHeight else 1f
        setScale(sx, sy)
    }

    scratch.canvas.save()
    scratch.canvas.scale(RASTER_SCALE, RASTER_SCALE)

    fun walk(node: VectorNode, parentMatrix: Matrix) {
        when (node) {
            is VectorGroup -> {
                val local = Matrix().apply {
                    setTranslate(-node.pivotX, -node.pivotY)
                    postScale(node.scaleX, node.scaleY)
                    if (node.rotation != 0f) {
                        postRotate(node.rotation)
                    }
                    postTranslate(node.translationX + node.pivotX, node.translationY + node.pivotY)
                }
                val combined = Matrix(parentMatrix).apply {
                    preConcat(local)
                }
                node.forEach { child -> walk(child, combined) }
            }

            is VectorPath -> {
                val rawPath = PathParser().addPathNodes(node.pathData).toPath().asAndroidPath()
                val path24 = Path(rawPath)
                path24.transform(parentMatrix)
                path24.fillType = if (node.pathFillType == PathFillType.EvenOdd) {
                    Path.FillType.EVEN_ODD
                } else {
                    Path.FillType.WINDING
                }

                val hasStroke = node.stroke != null && node.strokeLineWidth > 0f
                val scaledStroke24 = if (hasStroke) {
                    declaredStrokes.add(node.strokeLineWidth)
                    val s = node.strokeLineWidth * parentMatrix.mapRadius(1f)
                    maxScaledStroke24 = max(maxScaledStroke24, s)
                    s
                } else {
                    0f
                }
                val halfStroke24 = scaledStroke24 / 2f

                // 用 Path.approximate 获取真实曲线采样点，避免贝塞尔控制点外探导致误报
                val pts = path24.approximate(PATH_APPROX_ERROR_24)
                if (pts.size >= 3) {
                    var i = 0
                    while (i + 2 < pts.size) {
                        val x = pts[i + 1]
                        val y = pts[i + 2]
                        minX = min(minX, x - halfStroke24)
                        minY = min(minY, y - halfStroke24)
                        maxX = max(maxX, x + halfStroke24)
                        maxY = max(maxY, y + halfStroke24)
                        i += 3
                    }
                } else {
                    path24.computeBounds(scratch.tmpRect, true)
                    if (!scratch.tmpRect.isEmpty) {
                        minX = min(minX, scratch.tmpRect.left - halfStroke24)
                        minY = min(minY, scratch.tmpRect.top - halfStroke24)
                        maxX = max(maxX, scratch.tmpRect.right + halfStroke24)
                        maxY = max(maxY, scratch.tmpRect.bottom + halfStroke24)
                    }
                }

                if (node.fill != null) {
                    hasFillPaths = true
                    val pm = PathMeasure(path24, false)
                    do {
                        fillPerimeter24 += pm.length
                    } while (pm.nextContour())
                    scratch.canvas.drawPath(path24, scratch.fillPaint)
                }

                if (hasStroke) {
                    scratch.strokePaint.strokeWidth = scaledStroke24
                    scratch.strokePaint.strokeCap = when (node.strokeLineCap) {
                        StrokeCap.Round -> Paint.Cap.ROUND
                        StrokeCap.Square -> Paint.Cap.SQUARE
                        else -> Paint.Cap.BUTT
                    }
                    scratch.strokePaint.strokeJoin = when (node.strokeLineJoin) {
                        StrokeJoin.Round -> Paint.Join.ROUND
                        StrokeJoin.Bevel -> Paint.Join.BEVEL
                        else -> Paint.Join.MITER
                    }
                    scratch.strokePaint.strokeMiter = node.strokeLineMiter
                    scratch.canvas.drawPath(path24, scratch.strokePaint)
                }
            }
        }
    }

    walk(vector.root, rootMatrix)
    scratch.canvas.restore()

    val left = if (minX.isFinite()) minX else 0f
    val top = if (minY.isFinite()) minY else 0f
    val right = if (maxX.isFinite()) maxX else 0f
    val bottom = if (maxY.isFinite()) maxY else 0f

    val width24 = (right - left).coerceAtLeast(0f)
    val height24 = (bottom - top).coerceAtLeast(0f)
    val marginRight24 = 24f - right
    val marginBottom24 = 24f - bottom
    val centerOffsetX24 = if (width24 > 0f) (left + right) / 2f - 12f else 0f
    val centerOffsetY24 = if (height24 > 0f) (top + bottom) / 2f - 12f else 0f

    // 按抗锯齿 Alpha 精确积分统计真实墨量面积，避免硬阈值裁掉细线/虚线边缘亚像素
    scratch.bitmap.copyPixelsToBuffer(ByteBuffer.wrap(scratch.pixels))
    var alphaSum = 0L
    for (b in scratch.pixels) {
        alphaSum += (b.toInt() and 0xFF).toLong()
    }
    val inkArea24 = (alphaSum / 255f) / (RASTER_SCALE * RASTER_SCALE)
    val inkRatio = inkArea24 / (24f * 24f)

    // 填充型线性图标用 2*Area/Perimeter 估算等效线宽；纯描边或以描边为主的图标直接取描边宽
    val effectiveStroke24 = when {
        !hasFillPaths && maxScaledStroke24 > 0f -> maxScaledStroke24
        maxScaledStroke24 > 0f && fillPerimeter24 < 30f -> maxScaledStroke24
        fillPerimeter24 > 0f -> 2f * inkArea24 / fillPerimeter24
        else -> 0f
    }

    val minMargin24 = minOf(left, top, marginRight24, marginBottom24)
    val maxCenterOffset24 = maxOf(abs(centerOffsetX24), abs(centerOffsetY24))
    val isBrandIcon = vector.name.startsWith("Brand.") || shortVectorName in BRAND_ICON_NAMES
    val isIntentionalFilled = shortVectorName.endsWith("Filled")
    val isLineStyle = shortVectorName.startsWith("Line")

    val issues = buildList {
        if (minMargin24 < -0.05f) {
            add(IconAuditIssue.OVERFLOW_CANVAS)
        }
        if (vector.viewportWidth != 24f || vector.viewportHeight != 24f) {
            add(IconAuditIssue.NON_STANDARD_VIEWPORT)
        }
        // 红虚线为 22×22（边距 1.0），留 0.05 浮点容差，确保视觉与规则一致
        if (minMargin24 >= -0.05f && minMargin24 < 0.95f) {
            add(IconAuditIssue.EXCEEDS_SAFE_AREA)
        }
        if (maxOf(width24, height24) < 15.5f) {
            add(IconAuditIssue.TOO_SMALL)
        }
        if (width24 > 0f && height24 > 0f && maxCenterOffset24 > 1.0f) {
            add(IconAuditIssue.OFF_CENTER)
        }
        if (!isBrandIcon && effectiveStroke24 in 0.01f..<0.78f) {
            add(IconAuditIssue.STROKE_TOO_THIN)
        }
        // 品牌 Logo 与显式 Filled 实心选中态豁免空心线宽检测；密集细线图标需高墨量与较粗线宽同时成立
        if (!isBrandIcon && !isIntentionalFilled &&
            (effectiveStroke24 > 1.95f || (inkRatio > 0.48f && effectiveStroke24 > 1.60f))
        ) {
            add(IconAuditIssue.STROKE_TOO_THICK)
        }
        if (!isLineStyle && !isBrandIcon) {
            add(IconAuditIssue.NON_LINE_STYLE)
        }
    }.sortedBy { it.severity }

    var score = 0f
    if (IconAuditIssue.OVERFLOW_CANVAS in issues) score += 120f + abs(minMargin24) * 30f
    if (IconAuditIssue.NON_STANDARD_VIEWPORT in issues) score += 70f
    if (IconAuditIssue.EXCEEDS_SAFE_AREA in issues) score += (1.0f - minMargin24).coerceAtLeast(0f) * 50f
    if (IconAuditIssue.TOO_SMALL in issues) score += (15.5f - maxOf(width24, height24)).coerceAtLeast(0f) * 6f
    if (IconAuditIssue.OFF_CENTER in issues) score += maxCenterOffset24 * 15f
    if (IconAuditIssue.STROKE_TOO_THIN in issues) score += (0.78f - effectiveStroke24) * 40f
    if (IconAuditIssue.STROKE_TOO_THICK in issues) {
        score += maxOf((effectiveStroke24 - 1.95f).coerceAtLeast(0f) * 15f, (inkRatio - 0.38f).coerceAtLeast(0f) * 100f)
    }
    if (IconAuditIssue.NON_LINE_STYLE in issues) score += 12f

    return VectorAuditResult(
        width24 = width24,
        height24 = height24,
        marginLeft24 = left,
        marginTop24 = top,
        marginRight24 = marginRight24,
        marginBottom24 = marginBottom24,
        centerOffsetX24 = centerOffsetX24,
        centerOffsetY24 = centerOffsetY24,
        viewportWidth = vector.viewportWidth,
        viewportHeight = vector.viewportHeight,
        declaredStrokeWidths = declaredStrokes,
        effectiveStroke24 = effectiveStroke24,
        inkRatio = inkRatio,
        isLineStyle = isLineStyle,
        issues = issues,
        severityScore = score,
    )
}

/**
 * 格式化审查清单文本，便于一键复制到剪贴板对接批量修复脚本。
 */
fun formatAuditReport(items: List<AuditedIcon>): String = buildString {
    appendLine("矢量名\t注册Key\t尺寸(24)\t最小边距\t偏心\t等效线宽\t墨量%\t异常项")
    for ((entry, res) in items) {
        val issueText = if (res.issues.isEmpty()) "正常" else res.issues.joinToString(",") { it.shortLabel }
        appendLine(
            "%s\t%s\t%.2f×%.2f\t%.2f\t%.2f\t%.2f\t%.1f%%\t%s".format(
                entry.vectorName,
                entry.primaryKey,
                res.width24,
                res.height24,
                res.minMargin24,
                res.maxCenterOffset24,
                res.effectiveStroke24,
                res.inkRatio * 100f,
                issueText,
            ),
        )
    }
}
