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

package com.shifenmiao.demo.iconaudit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.base.ui.icon.IconRegistry

/**
 * 图标规范审查页：24×24 网格 + 关键线叠加，批量可视化，自动筛选异常图标。
 *
 * 颜色语义（沿用设计规范）：
 * - 红虚线 = 22×22 极限安全区
 * - 蓝圆   = 20×20 圆形基准
 * - 绿方   = 18×18 正方形基准
 * - 橙框   = 16×20 竖矩形 / 20×16 横矩形
 *
 * 卡片边框颜色（异常类型）：
 * - 红 = 触边/偏大（minMargin < 0.8）
 * - 橙 = 偏小（max 边长 < 15.5）
 * - 紫 = 视口非 24×24
 */
@Composable
fun IconAuditScreen(
    icons: List<Pair<String, ImageVector>>,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var onlyWarnings by rememberSaveable { mutableStateOf(false) }
    var showKeylines by rememberSaveable { mutableStateOf(true) }
    var selected by remember { mutableStateOf<Triple<String, ImageVector, VectorAuditResult>?>(null) }

    val audited = remember(icons) {
        icons.map { (name, vec) -> Triple(name, vec, auditImageVector(vec)) }
    }
    val warningCount = remember(audited) { audited.count { it.third.hasWarning } }

    val filtered = remember(audited, query, onlyWarnings) {
        audited.filter { (name, _, res) ->
            (!onlyWarnings || res.hasWarning) &&
                (query.isBlank() || name.contains(query, ignoreCase = true))
        }
    }

    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colorScheme.surface)
            .padding(12.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("搜索图标名称…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "共 ${audited.size} 个 · 异常 $warningCount 个",
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.weight(1f))
            FilterChip(
                selected = showKeylines,
                onClick = { showKeylines = !showKeylines },
                label = { Text("关键线", fontSize = 12.sp) },
            )
            Spacer(Modifier.width(6.dp))
            FilterChip(
                selected = onlyWarnings,
                onClick = { onlyWarnings = !onlyWarnings },
                label = { Text("仅异常", fontSize = 12.sp) },
            )
        }

        Text(
            text = "红虚线=22×22极限 | 蓝圆=20×20 | 绿方=18×18 | 橙框=16×20/20×16",
            fontSize = 11.sp,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp),
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(116.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            items(filtered, key = { it.first }) { item ->
                val (name, vector, result) = item
                val borderColor = warningColor(result, colorScheme)
                Column(
                    modifier = Modifier
                        .background(colorScheme.surfaceContainerLow, RoundedCornerShape(10.dp))
                        .border(1.5.dp, borderColor, RoundedCornerShape(10.dp))
                        .clickable { selected = item }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IconKeylineCanvas(
                        vector = vector,
                        boxSize = 84.dp,
                        showKeylines = showKeylines,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = name,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "%.1f×%.1f | 边%.1f".format(
                            result.width24,
                            result.height24,
                            result.minMargin24,
                        ),
                        fontSize = 10.sp,
                        color = if (result.hasWarning) borderColor else colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    selected?.let { (name, vector, res) ->
        AlertDialog(
            onDismissRequest = { selected = null },
            confirmButton = {
                TextButton(onClick = { selected = null }) { Text("关闭") }
            },
            title = { Text(name, fontSize = 16.sp) },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconKeylineCanvas(vector = vector, boxSize = 180.dp)
                    Spacer(Modifier.height(12.dp))
                    Text("原始视口: ${res.viewportWidth.toInt()}×${res.viewportHeight.toInt()}", fontSize = 13.sp)
                    Text("归一化占用: %.2f × %.2f".format(res.width24, res.height24), fontSize = 13.sp)
                    Text(
                        "边距 (左/上/右/下): %.2f / %.2f / %.2f / %.2f".format(
                            res.marginLeft24,
                            res.marginTop24,
                            res.marginRight24,
                            res.marginBottom24,
                        ),
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariant,
                    )
                    if (res.strokeWidths.isNotEmpty()) {
                        Text(
                            "描边宽度: ${res.strokeWidths.joinToString()}",
                            fontSize = 12.sp,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun warningColor(
    result: VectorAuditResult,
    colorScheme: ColorScheme,
): Color = when {
    result.isTooCloseToEdge -> Color(0xFFFF3B30)
    result.isTooSmall -> Color(0xFFFF9500)
    result.isNonStandardViewport -> Color(0xFFAF52DE)
    else -> colorScheme.outlineVariant
}

/**
 * 单个图标 + 24×24 网格 + 关键线参考框。
 */
@Composable
fun IconKeylineCanvas(
    vector: ImageVector,
    modifier: Modifier = Modifier,
    boxSize: Dp = 88.dp,
    showGrid: Boolean = true,
    showKeylines: Boolean = true,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(
        modifier = modifier
            .size(boxSize)
            .background(surfaceColor, RoundedCornerShape(6.dp)),
    ) {
        if (showGrid) {
            Canvas(Modifier.fillMaxSize()) {
                val u = size.width / 24f
                for (i in 1 until 24) {
                    val c = if (i == 12) {
                        onSurface.copy(alpha = 0.20f)
                    } else {
                        onSurface.copy(alpha = 0.08f)
                    }
                    drawLine(c, Offset(i * u, 0f), Offset(i * u, size.height), 1f)
                    drawLine(c, Offset(0f, i * u), Offset(size.width, i * u), 1f)
                }
            }
        }

        Icon(
            imageVector = vector,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            tint = MaterialTheme.colorScheme.onSurface,
        )

        if (showKeylines) {
            Canvas(Modifier.fillMaxSize()) {
                val u = size.width / 24f
                val thin = Stroke(1.2f)
                val dashed = Stroke(
                    1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
                )
                // 22×22 极限安全区（红虚线）
                drawRect(Color(0xAAFF3B30), Offset(1 * u, 1 * u), Size(22 * u, 22 * u), style = dashed)
                // 20×20 圆形基准（蓝）
                drawCircle(Color(0x99007AFF), radius = 10 * u, style = thin)
                // 18×18 正方形基准（绿）
                drawRect(Color(0x9934C759), Offset(3 * u, 3 * u), Size(18 * u, 18 * u), style = thin)
                // 16×20 竖矩形 & 20×16 横矩形（橙）
                drawRect(Color(0x77FF9500), Offset(4 * u, 2 * u), Size(16 * u, 20 * u), style = thin)
                drawRect(Color(0x77FF9500), Offset(2 * u, 4 * u), Size(20 * u, 16 * u), style = thin)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 400, heightDp = 700)
@Composable
private fun IconAuditScreenPreview() {
    val sample = listOf("CreateItem", "Close", "GridOn", "AddCircle").mapNotNull { key ->
        IconRegistry.resolve(key)?.let { key to it }
    }
    IconAuditScreen(icons = sample)
}
