package com.wanbaohe.diagram

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import com.hrm.diagram.core.draw.Color
import com.hrm.diagram.core.ir.ArgbColor
import com.hrm.diagram.core.theme.DiagramTheme
import com.hrm.diagram.render.theme.material3

fun oneBoxDiagramTheme(colorScheme: ColorScheme): DiagramTheme {
    val base = DiagramTheme.material3(colorScheme)
    val accent = Color(colorScheme.onPrimaryContainer.toArgb())
    val nodeFill = Color(colorScheme.primaryContainer.toArgb())
    val labelBackground = Color(colorScheme.surfaceContainer.toArgb())
    return base.copy(
        background = Color.Transparent,
        nodeDefaults = base.nodeDefaults.copy(
            fill = ArgbColor(nodeFill.argb),
            stroke = ArgbColor(accent.argb),
            textColor = ArgbColor(accent.argb),
        ),
        edgeDefaults = base.edgeDefaults.copy(color = ArgbColor(accent.argb)),
        arrowDefaults = base.arrowDefaults.copy(color = accent),
        graphColors = base.graphColors.copy(
            background = Color.Transparent,
            nodeFill = nodeFill,
            nodeStroke = accent,
            nodeText = accent,
            edge = accent,
            edgeLabelText = accent,
            edgeLabelBackground = labelBackground,
        ),
    )
}

/**
 * 适配图文卡片信纸底色的图表主题：节点描边与文字随信纸前景色联动，背景保持透明。
 */
fun oneBoxCardDiagramTheme(
    isDark: Boolean,
    contentColor: androidx.compose.ui.graphics.Color,
): DiagramTheme {
    val base = if (isDark) DiagramTheme.Dark else DiagramTheme.Default
    val accent = Color(contentColor.toArgb())
    val nodeFill = Color(contentColor.copy(alpha = if (isDark) 0.14f else 0.08f).toArgb())
    val labelBackground = Color(
        if (isDark) {
            androidx.compose.ui.graphics.Color(0xCC1C1C1E).toArgb()
        } else {
            androidx.compose.ui.graphics.Color(0xDDFFFFFF).toArgb()
        }
    )
    return base.copy(
        background = Color.Transparent,
        nodeDefaults = base.nodeDefaults.copy(
            fill = ArgbColor(nodeFill.argb),
            stroke = ArgbColor(accent.argb),
            textColor = ArgbColor(accent.argb),
        ),
        edgeDefaults = base.edgeDefaults.copy(color = ArgbColor(accent.argb)),
        arrowDefaults = base.arrowDefaults.copy(color = accent),
        graphColors = base.graphColors.copy(
            background = Color.Transparent,
            nodeFill = nodeFill,
            nodeStroke = accent,
            nodeText = accent,
            edge = accent,
            edgeLabelText = accent,
            edgeLabelBackground = labelBackground,
        ),
    )
}
