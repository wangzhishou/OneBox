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

package com.wanbaohe.iching.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAiChat
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClear
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.iching.R
import com.wanbaohe.iching.component.IChingHistoryComponent
import com.wanbaohe.iching.data.IChingHistoryRecord
import java.text.DateFormat
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IChingHistoryScreen(component: IChingHistoryComponent) {
    val state by component.uiState.collectAsState()
    var showClearConfirm by remember { mutableStateOf(false) }
    val localeTag = component.currentLocaleTag
    val timeFormatter = remember(localeTag) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
    }
    val listState = rememberLazyListState()
    val cacheWindow = remember { LazyLayoutCacheWindow(ahead = 200.dp, behind = 120.dp) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deletedMsg = stringResource(R.string.iching_history_deleted)
    val undoLabel = stringResource(R.string.iching_history_undo)

    BaseScreen(
        title = stringResource(R.string.iching_history_title),
        onGoBack = component.onGoBack,
        actions = {
            if (state.records.isNotEmpty()) {
                GlassIconButton(
                    onClick = { showClearConfirm = true },
                    showBackground = false,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineClear,
                        contentDescription = stringResource(R.string.iching_history_clear),
                    )
                }
            }
        },
        supportGlassEffect = true,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (state.records.isEmpty()) {
                HistoryEmptyState(modifier = Modifier.align(Alignment.Center))
            } else {
                LazyColumn(
                    state = listState,
                    cacheWindow = cacheWindow,
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(
                        horizontal = AppTheme.dimens.pageHorizontal,
                        vertical = 12.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = state.records,
                        key = IChingHistoryRecord::id,
                        contentType = { "iching_history_record" },
                    ) { record ->
                        val primaryName = remember(record.primaryNumber, localeTag) {
                            component.hexagramText(record.primaryNumber).name
                        }
                        val changedName = remember(record.changedNumber, localeTag) {
                            record.changedNumber?.let { component.hexagramText(it).name }
                        }
                        val formattedTime = remember(record.createdAt, timeFormatter) {
                            timeFormatter.format(Date(record.createdAt))
                        }
                        HistoryRecordCard(
                            record = record,
                            primaryName = primaryName,
                            changedName = changedName,
                            formattedTime = formattedTime,
                            onClick = { component.openRecord(record.id) },
                            onDelete = {
                                component.deleteRecord(record.id)
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    val result = snackbarHostState.showSnackbar(
                                        message = deletedMsg,
                                        actionLabel = undoLabel,
                                        duration = SnackbarDuration.Short,
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        component.restoreRecord(record)
                                    }
                                }
                            },
                        )
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
            )
        }
    }

    EnhancedAlertDialog(
        visible = showClearConfirm,
        onDismissRequest = { showClearConfirm = false },
        title = { Text(stringResource(R.string.iching_history_clear)) },
        text = { Text(stringResource(R.string.iching_history_clear_confirm)) },
        confirmButton = {
            GlassTextButton(
                onClick = {
                    showClearConfirm = false
                    component.clearHistory()
                },
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) { Text(stringResource(R.string.iching_confirm)) }
        },
        dismissButton = {
            GlassTextButton(onClick = { showClearConfirm = false }) {
                Text(stringResource(R.string.iching_cancel))
            }
        },
    )
}

@Composable
private fun HistoryEmptyState(modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.padding(horizontal = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(modifier = Modifier.size(84.dp)) {
            val r = size.minDimension / 2f
            val center = Offset(r, r)
            val ringColor = colorScheme.outlineVariant.copy(alpha = 0.55f)
            val accentColor = colorScheme.primary.copy(alpha = 0.65f)
            drawCircle(
                color = ringColor,
                radius = r * 0.92f,
                center = center,
                style = Stroke(width = 1.2.dp.toPx()),
            )
            drawCircle(
                color = ringColor.copy(alpha = 0.35f),
                radius = r * 0.64f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
            // 八卦方位微刻度
            for (i in 0 until 8) {
                val angle = i * (PI / 4.0)
                val cosA = cos(angle).toFloat()
                val sinA = sin(angle).toFloat()
                drawLine(
                    color = ringColor,
                    start = Offset(center.x + cosA * r * 0.72f, center.y + sinA * r * 0.72f),
                    end = Offset(center.x + cosA * r * 0.86f, center.y + sinA * r * 0.86f),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            // 居中极简三爻（离卦 ☲ / 乾卦 ☰ 意象）
            val barW = r * 0.66f
            val barH = 3.dp.toPx()
            val gap = 6.dp.toPx()
            val ys = listOf(center.y - gap, center.y, center.y + gap)
            ys.forEachIndexed { idx, y ->
                if (idx == 1) {
                    val split = barW * 0.16f
                    val seg = (barW - split) / 2f
                    drawLine(
                        color = accentColor,
                        start = Offset(center.x - barW / 2f, y),
                        end = Offset(center.x - barW / 2f + seg, y),
                        strokeWidth = barH,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = accentColor,
                        start = Offset(center.x + barW / 2f - seg, y),
                        end = Offset(center.x + barW / 2f, y),
                        strokeWidth = barH,
                        cap = StrokeCap.Round,
                    )
                } else {
                    drawLine(
                        color = accentColor,
                        start = Offset(center.x - barW / 2f, y),
                        end = Offset(center.x + barW / 2f, y),
                        strokeWidth = barH,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.iching_history_empty),
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
            fontWeight = FontWeight.Medium,
            color = colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.iching_history_empty_hint),
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HistoryRecordCard(
    record: IChingHistoryRecord,
    primaryName: String,
    changedName: String?,
    formattedTime: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = ThemeCorners(OneBoxDesignSystem.mediumRadius),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            HistoryHexagram(record.lineValues)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = primaryName,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                )
                Text(
                    text = record.question.ifBlank { stringResource(R.string.iching_history_no_question) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (record.question.isBlank()) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = buildString {
                            append(formattedTime)
                            changedName?.let { append(" · ").append(it) }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (record.aiContent.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Outlined.LineAiChat,
                            contentDescription = stringResource(R.string.iching_ai_title),
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            GlassIconButton(
                onClick = onDelete,
                showBackground = false,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineDeleteOutline,
                    contentDescription = stringResource(R.string.iching_history_delete),
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

/** 去嵌套轻量微缩卦画：直接落于柔和底色块，零双层毛玻璃开销 */
@Composable
private fun HistoryHexagram(lineValues: List<Int>) {
    val colorScheme = MaterialTheme.colorScheme
    val steadyColor = colorScheme.primary
    val changingColor = colorScheme.tertiary
    Box(
        modifier = Modifier
            .size(width = 62.dp, height = 68.dp)
            .clip(ThemeCorners(14.dp))
            .background(colorScheme.surfaceContainerHigh),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 9.dp),
        ) {
            val reversed = lineValues.asReversed()
            if (reversed.isEmpty()) return@Canvas
            val barH = 3.2.dp.toPx()
            val trigramExtraGap = 3.dp.toPx()
            val totalGap = size.height - barH * 6f - trigramExtraGap
            val stepGap = (totalGap / 5f).coerceAtLeast(2.dp.toPx())
            val yinGap = 5.5.dp.toPx()
            val radius = CornerRadius(barH / 2f, barH / 2f)

            var y = 0f
            reversed.forEachIndexed { idx, value ->
                val isYang = value == 7 || value == 9
                val isChanging = value == 6 || value == 9
                val color = if (isChanging) changingColor else steadyColor
                if (isYang) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(0f, y),
                        size = Size(size.width, barH),
                        cornerRadius = radius,
                    )
                } else {
                    val segW = (size.width - yinGap) / 2f
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(0f, y),
                        size = Size(segW, barH),
                        cornerRadius = radius,
                    )
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(segW + yinGap, y),
                        size = Size(segW, barH),
                        cornerRadius = radius,
                    )
                }
                y += barH + stepGap + if (idx == 2) trigramExtraGap else 0f
            }
        }
    }
}
