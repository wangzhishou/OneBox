package com.wanbaohe.express.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCheckCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePackage
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.express.model.ExpressStatusGroup

@Composable
fun statusAccentColor(group: ExpressStatusGroup): Color = when (group) {
    ExpressStatusGroup.ACTIVE -> MaterialTheme.colorScheme.onPrimaryContainer
    ExpressStatusGroup.EXCEPTION -> MaterialTheme.colorScheme.error
    ExpressStatusGroup.SIGNED -> MaterialTheme.colorScheme.onTertiaryContainer
}

@Composable
fun statusContainerColor(group: ExpressStatusGroup): Color = when (group) {
    ExpressStatusGroup.ACTIVE -> MaterialTheme.colorScheme.primaryContainer
    ExpressStatusGroup.EXCEPTION -> MaterialTheme.colorScheme.errorContainer
    ExpressStatusGroup.SIGNED -> MaterialTheme.colorScheme.tertiaryContainer
}

@Composable
fun statusOnContainerColor(group: ExpressStatusGroup): Color = when (group) {
    ExpressStatusGroup.ACTIVE -> MaterialTheme.colorScheme.onPrimaryContainer
    ExpressStatusGroup.EXCEPTION -> MaterialTheme.colorScheme.onErrorContainer
    ExpressStatusGroup.SIGNED -> MaterialTheme.colorScheme.onTertiaryContainer
}

@Composable
fun ExpressStatusPill(
    text: String,
    group: ExpressStatusGroup,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier,
        style = GlassStyle.Thin,
        shape = ThemeCorners(50),
        color = statusContainerColor(group),
        borderWidth = 0.dp,
    ) {
        val accent = statusAccentColor(group)
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(modifier = Modifier.size(6.dp)) {
                drawCircle(color = accent)
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = statusOnContainerColor(group),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PostmarkSeal(
    group: ExpressStatusGroup,
    dateText: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val accent = statusAccentColor(group)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 5f)) }
    val chosenIcon = icon ?: if (group == ExpressStatusGroup.SIGNED) {
        Icons.Outlined.LineCheckCircleOutline
    } else {
        Icons.Outlined.LinePackage
    }

    Box(
        modifier = modifier.size(92.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val r = size.minDimension / 2f - 2.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = accent,
                radius = r,
                center = center,
                style = Stroke(width = 1.6.dp.toPx()),
            )
            drawCircle(
                color = accent,
                radius = r - 5.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx(), pathEffect = dashEffect),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = chosenIcon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(24.dp),
            )
            if (dateText.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                    ),
                    color = accent,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun MilestoneTrack(
    stage: Int,
    group: ExpressStatusGroup,
    labels: List<String>,
    modifier: Modifier = Modifier,
) {
    val accent = statusAccentColor(group)
    val baseColor = MaterialTheme.colorScheme.outlineVariant
    val futureFill = MaterialTheme.colorScheme.surfaceContainer
    val positionsFraction = listOf(1f / 6f, 3f / 6f, 5f / 6f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        ) {
            val y = size.height / 2f
            val xs = positionsFraction.map { size.width * it }
            drawLine(
                color = baseColor,
                start = Offset(xs[0], y),
                end = Offset(xs[2], y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            if (stage > 0) {
                drawLine(
                    color = accent,
                    start = Offset(xs[0], y),
                    end = Offset(xs[stage.coerceIn(0, 2)], y),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            xs.forEachIndexed { index, cx ->
                when {
                    index < stage -> {
                        drawCircle(color = accent, radius = 5.5.dp.toPx(), center = Offset(cx, y))
                    }
                    index == stage -> {
                        drawCircle(
                            color = accent,
                            radius = 10.dp.toPx(),
                            center = Offset(cx, y),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                        drawCircle(color = accent, radius = 5.5.dp.toPx(), center = Offset(cx, y))
                    }
                    else -> {
                        drawCircle(color = futureFill, radius = 5.5.dp.toPx(), center = Offset(cx, y))
                        drawCircle(
                            color = baseColor,
                            radius = 5.5.dp.toPx(),
                            center = Offset(cx, y),
                            style = Stroke(width = 1.6.dp.toPx()),
                        )
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.take(3).forEachIndexed { index, label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    style = if (index == stage) {
                        MaterialTheme.typography.labelLarge
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                    color = if (index == stage) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun EmptyJourneyArtwork(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary
    val kraft = scheme.secondaryContainer
    val tape = scheme.primaryContainer
    val paper = scheme.surfaceContainerLowest
    val ink = scheme.onSurfaceVariant
    val postmarkColor = scheme.tertiary
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(7f, 7f)) }

    Canvas(modifier = modifier.size(150.dp, 96.dp)) {
        val w = size.width
        val h = size.height
        // 航线虚线弧
        val arc = Path().apply {
            moveTo(w * 0.52f, h * 0.26f)
            cubicTo(w * 0.62f, h * 0.04f, w * 0.80f, h * 0.02f, w * 0.89f, h * 0.22f)
        }
        drawPath(
            path = arc,
            color = accent,
            style = Stroke(width = 1.6.dp.toPx(), pathEffect = dash, cap = StrokeCap.Round),
        )
        // 纸飞机三角
        val plane = Path().apply {
            val px = w * 0.89f
            val py = h * 0.23f
            moveTo(px + 11.dp.toPx(), py)
            lineTo(px - 9.dp.toPx(), py - 8.dp.toPx())
            lineTo(px - 4.dp.toPx(), py + 1.dp.toPx())
            lineTo(px - 7.dp.toPx(), py + 8.dp.toPx())
            close()
        }
        drawPath(path = plane, color = accent)

        // 纸箱主体与顶盖
        val boxLeft = w * 0.17f
        val boxTop = h * 0.34f
        val boxW = w * 0.36f
        val boxH = h * 0.48f
        drawRoundRect(
            color = kraft,
            topLeft = Offset(boxLeft, boxTop),
            size = androidx.compose.ui.geometry.Size(boxW, boxH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx(), 8.dp.toPx()),
        )
        // 胶带竖条
        drawRect(
            color = tape,
            topLeft = Offset(boxLeft + boxW * 0.44f, boxTop),
            size = androidx.compose.ui.geometry.Size(boxW * 0.14f, boxH),
        )
        // 面单
        val labelW = boxW * 0.38f
        val labelH = boxH * 0.52f
        val labelLeft = boxLeft + boxW * 0.07f
        val labelTop = boxTop + boxH * 0.2f
        drawRoundRect(
            color = paper,
            topLeft = Offset(labelLeft, labelTop),
            size = androidx.compose.ui.geometry.Size(labelW, labelH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
        val barStroke = 1.4.dp.toPx()
        repeat(3) { i ->
            val by = labelTop + labelH * (0.26f + i * 0.22f)
            drawLine(
                color = ink,
                start = Offset(labelLeft + 4.dp.toPx(), by),
                end = Offset(labelLeft + labelW * (0.75f - i * 0.1f), by),
                strokeWidth = barStroke,
                cap = StrokeCap.Round,
            )
        }

        // 右下角小邮戳圆环与两道波纹
        val stampCenter = Offset(boxLeft + boxW * 0.86f, boxTop + boxH * 0.78f)
        drawCircle(
            color = postmarkColor,
            radius = 13.dp.toPx(),
            center = stampCenter,
            style = Stroke(width = 1.4.dp.toPx()),
        )
        drawCircle(
            color = postmarkColor,
            radius = 9.dp.toPx(),
            center = stampCenter,
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}
