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

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanbaohe.base.ui.icon.IconRegistry
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassSearchTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class AuditSortMode(val label: String) {
    SEVERITY("最严重"),
    NAME("名称"),
    MARGIN("最贴边"),
    THINNEST("最细"),
    THICKEST("最粗"),
}

private const val FILTER_ALL = "ALL"
private const val FILTER_WARNINGS = "WARNINGS"

/**
 * 图标规范审查页：
 * - 按底层 [ImageVector] 实例去重，避免别名重复计数
 * - 后台线程用真实曲线边界 + 96×96 光栅化墨量做精确检测（消除贝塞尔控制点误报）
 * - 支持按具体异常项筛选、多维排序、真实矢量名展示与一键复制 TSV 异常清单
 */
@Composable
fun IconAuditScreen(
    entries: List<ProjectIconEntry>,
    modifier: Modifier = Modifier,
    totalRegistryKeys: Int = entries.size,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf(FILTER_WARNINGS) }
    var sortMode by rememberSaveable { mutableStateOf(AuditSortMode.SEVERITY) }
    var showKeylines by rememberSaveable { mutableStateOf(true) }
    var selected by remember { mutableStateOf<AuditedIcon?>(null) }
    var copiedMessage by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    LaunchedEffect(copiedMessage) {
        if (copiedMessage != null) {
            delay(2000)
            copiedMessage = null
        }
    }

    val audited by produceState<List<AuditedIcon>?>(initialValue = null, entries) {
        value = withContext(Dispatchers.Default) {
            auditProjectIcons(entries)
        }
    }

    val auditedList = audited
    if (auditedList == null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(320.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "正在精确审查 ${entries.size} 个图标…",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    val issueCounts = remember(auditedList) {
        val counts = LinkedHashMap<IconAuditIssue, Int>()
        for (issue in IconAuditIssue.entries) {
            val c = auditedList.count { issue in it.result.issues }
            if (c > 0) counts[issue] = c
        }
        counts
    }
    val warningCount = remember(auditedList) { auditedList.count { it.result.hasWarning } }

    val filtered = remember(auditedList, query, activeFilter, sortMode) {
        val matched = auditedList.filter { item ->
            val passFilter = when (activeFilter) {
                FILTER_ALL -> true
                FILTER_WARNINGS -> item.result.hasWarning
                else -> {
                    val issue = IconAuditIssue.entries.firstOrNull { it.name == activeFilter }
                    issue == null || issue in item.result.issues
                }
            }
            passFilter && item.entry.matchesQuery(query)
        }

        when (sortMode) {
            AuditSortMode.SEVERITY -> matched.sortedWith(
                compareByDescending<AuditedIcon> { it.result.severityScore }
                    .thenBy { it.entry.primaryKey.lowercase() },
            )
            AuditSortMode.NAME -> matched.sortedBy { it.entry.primaryKey.lowercase() }
            AuditSortMode.MARGIN -> matched.sortedBy { it.result.minMargin24 }
            AuditSortMode.THINNEST -> matched.sortedBy {
                if (it.result.effectiveStroke24 > 0f) it.result.effectiveStroke24 else Float.MAX_VALUE
            }
            AuditSortMode.THICKEST -> matched.sortedByDescending { it.result.effectiveStroke24 }
        }
    }

    val cacheWindow = remember {
        LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        GlassSearchTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = "搜注册名 / 别名 / 矢量名(如 LineSlideshow)…",
        )
        Spacer(Modifier.height(8.dp))

        AuditSummaryRow(
            uniqueCount = auditedList.size,
            totalRegistryKeys = totalRegistryKeys,
            warningCount = warningCount,
            filteredCount = filtered.size,
            copiedMessage = copiedMessage,
            onCopyReport = {
                copyText(context, "图标规范审查清单", formatAuditReport(filtered))
                copiedMessage = "已复制 ${filtered.size} 条"
            },
        )
        Spacer(Modifier.height(6.dp))

        IssueFilterRow(
            totalCount = auditedList.size,
            warningCount = warningCount,
            issueCounts = issueCounts,
            activeFilter = activeFilter,
            onSelectFilter = { activeFilter = it },
        )
        Spacer(Modifier.height(4.dp))

        ToolbarRow(
            sortMode = sortMode,
            showKeylines = showKeylines,
            onCycleSort = {
                val modes = AuditSortMode.entries
                sortMode = modes[(modes.indexOf(sortMode) + 1) % modes.size]
            },
            onToggleKeylines = { showKeylines = !showKeylines },
        )

        Text(
            text = "红虚=22安全区 | 蓝圆=20 | 绿方=18 | 橙=16×20 · 指标为真实曲线边界与等效线宽",
            fontSize = 10.sp,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp),
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(116.dp),
            cacheWindow = cacheWindow,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            items(
                items = filtered,
                key = { it.entry.id },
                contentType = { "icon_audit_card" },
            ) { item ->
                IconAuditCard(
                    item = item,
                    showKeylines = showKeylines,
                    onClick = { selected = item },
                )
            }
        }
    }

    selected?.let { item ->
        IconAuditDetailDialog(
            item = item,
            onCopySingle = {
                copyText(context, item.entry.vectorName, formatAuditReport(listOf(item)))
                copiedMessage = "已复制 ${item.entry.shortVectorName}"
            },
            onDismiss = { selected = null },
        )
    }
}

@Composable
private fun AuditSummaryRow(
    uniqueCount: Int,
    totalRegistryKeys: Int,
    warningCount: Int,
    filteredCount: Int,
    copiedMessage: String?,
    onCopyReport: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "实有 $uniqueCount 个（$totalRegistryKeys 键）· 异常 $warningCount 个",
                style = MaterialTheme.typography.titleSmall,
                color = colorScheme.onSurface,
            )
            Text(
                text = copiedMessage ?: "当前筛选命中 $filteredCount 个",
                fontSize = 11.sp,
                color = if (copiedMessage != null) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
            )
        }
        GlassFilterChip(
            selected = copiedMessage != null,
            onClick = onCopyReport,
            label = {
                Text(
                    text = if (copiedMessage != null) "已复制" else "复制清单",
                    fontSize = 12.sp,
                )
            },
        )
    }
}

@Composable
private fun IssueFilterRow(
    totalCount: Int,
    warningCount: Int,
    issueCounts: Map<IconAuditIssue, Int>,
    activeFilter: String,
    onSelectFilter: (String) -> Unit,
) {
    val entries = remember(issueCounts) { issueCounts.entries.toList() }
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item(key = FILTER_WARNINGS) {
            GlassFilterChip(
                selected = activeFilter == FILTER_WARNINGS,
                onClick = { onSelectFilter(FILTER_WARNINGS) },
                label = { Text("仅异常 $warningCount", fontSize = 11.sp) },
            )
        }
        item(key = FILTER_ALL) {
            GlassFilterChip(
                selected = activeFilter == FILTER_ALL,
                onClick = { onSelectFilter(FILTER_ALL) },
                label = { Text("全部 $totalCount", fontSize = 11.sp) },
            )
        }
        items(entries, key = { it.key.name }) { (issue, count) ->
            GlassFilterChip(
                selected = activeFilter == issue.name,
                onClick = { onSelectFilter(issue.name) },
                label = { Text("${issue.shortLabel} $count", fontSize = 11.sp) },
            )
        }
    }
}

@Composable
private fun ToolbarRow(
    sortMode: AuditSortMode,
    showKeylines: Boolean,
    onCycleSort: () -> Unit,
    onToggleKeylines: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlassFilterChip(
            selected = sortMode != AuditSortMode.NAME,
            onClick = onCycleSort,
            label = { Text("排序: ${sortMode.label}", fontSize = 11.sp) },
        )
        GlassFilterChip(
            selected = showKeylines,
            onClick = onToggleKeylines,
            label = { Text("关键线", fontSize = 11.sp) },
        )
    }
}

@Composable
private fun IconAuditCard(
    item: AuditedIcon,
    showKeylines: Boolean,
    onClick: () -> Unit,
) {
    val (entry, result) = item
    val colorScheme = MaterialTheme.colorScheme
    val primaryIssue = result.primaryIssue
    val (badgeBg, badgeFg) = issueColors(primaryIssue, colorScheme)
    val cardColor = when (primaryIssue) {
        IconAuditIssue.OVERFLOW_CANVAS,
        IconAuditIssue.EXCEEDS_SAFE_AREA,
        -> colorScheme.errorContainer
        IconAuditIssue.NON_STANDARD_VIEWPORT,
        IconAuditIssue.NON_LINE_STYLE,
        -> colorScheme.secondaryContainer
        IconAuditIssue.TOO_SMALL,
        IconAuditIssue.OFF_CENTER,
        IconAuditIssue.STROKE_TOO_THIN,
        IconAuditIssue.STROKE_TOO_THICK,
        -> colorScheme.tertiaryContainer
        null -> colorScheme.surfaceContainerLow
    }

    GlassSurface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = cardColor,
        style = if (result.hasWarning) GlassStyle.Regular else GlassStyle.Thin,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconKeylineCanvas(
                vector = entry.vector,
                boxSize = 84.dp,
                showKeylines = showKeylines,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (entry.aliases.isEmpty()) {
                    entry.primaryKey
                } else {
                    "${entry.primaryKey} +${entry.aliases.size}"
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = colorScheme.onSurface,
            )
            if (entry.shortVectorName != entry.primaryKey) {
                Text(
                    text = entry.shortVectorName,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "%.1f×%.1f · 边%.1f · 线%.1f".format(
                    result.width24,
                    result.height24,
                    result.minMargin24,
                    result.effectiveStroke24,
                ),
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = colorScheme.onSurfaceVariant,
            )
            if (primaryIssue != null) {
                Spacer(Modifier.height(4.dp))
                val extra = result.issues.size - 1
                Box(
                    modifier = Modifier
                        .background(badgeBg, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (extra > 0) "${primaryIssue.shortLabel} +$extra" else primaryIssue.shortLabel,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = badgeFg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun IconAuditDetailDialog(
    item: AuditedIcon,
    onCopySingle: () -> Unit,
    onDismiss: () -> Unit,
) {
    val (entry, res) = item
    val colorScheme = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        dismissButton = {
            TextButton(onClick = onCopySingle) { Text("复制详情") }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
        title = {
            Column {
                Text(entry.primaryKey, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "矢量名: ${entry.vectorName}",
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconKeylineCanvas(
                    vector = entry.vector,
                    boxSize = 180.dp,
                    measuredBounds = res,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "青虚线 = 实测真实曲线包围盒",
                    fontSize = 10.sp,
                    color = colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))

                if (res.issues.isNotEmpty()) {
                    FlexBox(
                        modifier = Modifier.fillMaxWidth(),
                        config = {
                            wrap(FlexWrap.Wrap)
                            columnGap(6.dp)
                            rowGap(6.dp)
                        },
                    ) {
                        res.issues.forEach { issue ->
                            val (bg, fg) = issueColors(issue, colorScheme)
                            Box(
                                modifier = Modifier
                                    .background(bg, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(issue.label, fontSize = 11.sp, color = fg)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (entry.aliases.isNotEmpty()) {
                        DetailMetricRow("复用别名", entry.aliases.joinToString(", "))
                    }
                    DetailMetricRow(
                        "原始视口",
                        "${res.viewportWidth.toInt()}×${res.viewportHeight.toInt()}",
                    )
                    DetailMetricRow(
                        "真实曲线占用",
                        "%.2f × %.2f (24基准)".format(res.width24, res.height24),
                    )
                    DetailMetricRow(
                        "四边距 (左/上/右/下)",
                        "%.2f / %.2f / %.2f / %.2f".format(
                            res.marginLeft24,
                            res.marginTop24,
                            res.marginRight24,
                            res.marginBottom24,
                        ),
                    )
                    DetailMetricRow(
                        "居中偏移 (X / Y)",
                        "%+.2f / %+.2f".format(res.centerOffsetX24, res.centerOffsetY24),
                    )
                    DetailMetricRow(
                        "等效线宽 / 墨量",
                        "%.2f / %.1f%%".format(res.effectiveStroke24, res.inkRatio * 100f),
                    )
                    if (res.declaredStrokeWidths.isNotEmpty()) {
                        DetailMetricRow(
                            "声明描边宽",
                            res.declaredStrokeWidths.joinToString(),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun DetailMetricRow(label: String, value: String) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 12.sp, color = colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun issueColors(
    issue: IconAuditIssue?,
    colorScheme: ColorScheme,
): Pair<Color, Color> = when (issue) {
    IconAuditIssue.OVERFLOW_CANVAS,
    IconAuditIssue.EXCEEDS_SAFE_AREA,
    -> colorScheme.error to colorScheme.onError
    IconAuditIssue.TOO_SMALL,
    IconAuditIssue.OFF_CENTER,
    IconAuditIssue.STROKE_TOO_THIN,
    IconAuditIssue.STROKE_TOO_THICK,
    -> colorScheme.tertiaryContainer to colorScheme.onTertiaryContainer
    IconAuditIssue.NON_STANDARD_VIEWPORT,
    IconAuditIssue.NON_LINE_STYLE,
    -> colorScheme.secondaryContainer to colorScheme.onSecondaryContainer
    null -> colorScheme.surfaceContainerHigh to colorScheme.onSurfaceVariant
}

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

/**
 * 单个图标 + 24×24 网格 + 关键线参考框 + 可选的实测包围盒叠层。
 */
@Composable
fun IconKeylineCanvas(
    vector: ImageVector,
    modifier: Modifier = Modifier,
    boxSize: Dp = 88.dp,
    showGrid: Boolean = true,
    showKeylines: Boolean = true,
    measuredBounds: VectorAuditResult? = null,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(
        modifier = modifier
            .size(boxSize)
            .background(surfaceColor, RoundedCornerShape(8.dp)),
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
            tint = onSurface,
        )

        if (showKeylines || measuredBounds != null) {
            Canvas(Modifier.fillMaxSize()) {
                val u = size.width / 24f
                if (showKeylines) {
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

                if (measuredBounds != null && measuredBounds.width24 > 0f && measuredBounds.height24 > 0f) {
                    val boundsStroke = Stroke(
                        2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f)),
                    )
                    drawRect(
                        color = Color(0xDD00BCD4),
                        topLeft = Offset(measuredBounds.marginLeft24 * u, measuredBounds.marginTop24 * u),
                        size = Size(measuredBounds.width24 * u, measuredBounds.height24 * u),
                        style = boundsStroke,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 400, heightDp = 700)
@Composable
private fun IconAuditScreenPreview() {
    val sample = listOf("CreateItem", "Close", "GridOn", "AddCircle").mapIndexedNotNull { idx, key ->
        IconRegistry.resolve(key)?.let { vec ->
            val rawName = vec.name.ifBlank { key }
            ProjectIconEntry(
                id = "$rawName#$idx",
                vectorName = rawName,
                shortVectorName = rawName.substringAfterLast('.'),
                primaryKey = key,
                aliases = emptyList(),
                vector = vec,
            )
        }
    }
    IconAuditScreen(entries = sample)
}
