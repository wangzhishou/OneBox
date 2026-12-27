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

package com.wanbaohe.decisionwheel.screen

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.database.decision_wheel.entity.WheelHistoryEntity
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Delete
import com.wanbaohe.base.ui.ClearHistoryConfirmDialog
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.glassRegular
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.decisionwheel.R
import com.wanbaohe.decisionwheel.component.DecisionWheel
import com.wanbaohe.decisionwheel.component.DecisionWheelRouterComponent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DecisionWheelHistoryScreen(
    router: DecisionWheelRouterComponent
) {
    val history by router.history.collectAsState()
    val wheels by router.wheels.collectAsState()
    var filterWheelId by remember { mutableStateOf<String?>(null) }
    val showClearConfirm = remember { mutableStateOf(false) }
    val colorScheme = MaterialTheme.colorScheme

    BaseScreen(
        title = stringResource(R.string.history),
        onGoBack = router::onTabBack,
        showNavigationBarsPadding = false,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            navigationIconContentColor = colorScheme.onSurface,
            titleContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
        actions = {
            if (history.isNotEmpty()) {
                GlassIconButton(onClick = { showClearConfirm.value = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.clear_history),
                    )
                }
            }
        }
    ) {
        DecisionWheelHistoryContent(
            history = history,
            wheels = wheels,
            filterWheelId = filterWheelId,
            onFilterChange = { filterWheelId = it },
            onDeleteHistory = router::deleteHistory,
            showFilterRow = true,
            modifier = Modifier.fillMaxSize(),
        )
    }

    ClearHistoryConfirmDialog(
        showDialog = showClearConfirm,
        onConfirm = router::clearHistory,
        message = stringResource(R.string.clear_history_confirm),
        confirmButtonText = stringResource(R.string.delete)
    )
}

/**
 * 可复用的历史足迹内容（同时服务历史 Tab、舞台历史抽屉与 Pad 右侧协同舱）。
 */
@Composable
fun DecisionWheelHistoryContent(
    history: List<WheelHistoryEntity>,
    wheels: List<DecisionWheel>,
    filterWheelId: String?,
    onFilterChange: (String?) -> Unit,
    onDeleteHistory: (Long) -> Unit,
    showFilterRow: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = OneBoxDesignSystem.screenPadding,
        vertical = 12.dp,
    ),
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val visible = remember(history, filterWheelId) {
        if (filterWheelId == null) history else history.filter { it.wheelId == filterWheelId }
    }
    val optionColorMap = remember(wheels, isDark) {
        buildMap {
            wheels.forEach { w ->
                w.options.forEach { opt ->
                    val harmonized = ColorGenerator.harmonizeSectorForTheme(opt.color, isDark)
                    put(opt.id, harmonized)
                    put("${w.id}|${opt.name}", harmonized)
                }
            }
        }
    }

    val topStats = remember(visible) {
        if (visible.size < 2) emptyList()
        else visible.groupingBy { it.selectedOptionName }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(4)
            .map { it.key to it.value }
    }

    val formatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    val listState = rememberLazyListState()
    val allLabel = stringResource(R.string.history_filter_all)

    Column(modifier = modifier) {
        if (showFilterRow && history.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = OneBoxDesignSystem.screenPadding, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassFilterChip(
                    selected = filterWheelId == null,
                    onClick = { onFilterChange(null) },
                    label = {
                        Text(
                            text = allLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
                wheels.forEach { wheel ->
                    GlassFilterChip(
                        selected = filterWheelId == wheel.id,
                        onClick = { onFilterChange(wheel.id) },
                        label = {
                            Text(
                                text = wheel.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }

        if (visible.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.no_history),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = listState,
                cacheWindow = cacheWindow,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (topStats.isNotEmpty()) {
                    item(key = "history_distribution", contentType = "stats") {
                        HistoryDistributionStrip(
                            stats = topStats,
                            total = visible.size,
                            resolveColor = { name ->
                                val wId = filterWheelId ?: visible.firstOrNull { it.selectedOptionName == name }?.wheelId.orEmpty()
                                optionColorMap["$wId|$name"] ?: colorScheme.primary
                            }
                        )
                    }
                }
                items(
                    items = visible,
                    key = { it.id },
                    contentType = { "history_row" }
                ) { record ->
                    val dotColor = optionColorMap[record.selectedOptionId]
                        ?: optionColorMap["${record.wheelId}|${record.selectedOptionName}"]
                        ?: colorScheme.primary
                    SwipeToDeleteHistoryRow(
                        record = record,
                        dotColor = dotColor,
                        formatter = formatter,
                        onDelete = { onDeleteHistory(record.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryDistributionStrip(
    stats: List<Pair<String, Int>>,
    total: Int,
    resolveColor: (String) -> Color,
) {
    val colorScheme = MaterialTheme.colorScheme
    GlassSurface(
        shape = OneBoxDesignSystem.listRowShape,
        style = GlassStyle.Thin,
        color = colorScheme.surfaceContainer,
        borderWidth = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(OneBoxDesignSystem.pillShape)
                    .background(colorScheme.surfaceContainerHigh),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                stats.forEach { (name, count) ->
                    val fraction = (count.toFloat() / total.coerceAtLeast(1)).coerceAtLeast(0.06f)
                    Box(
                        modifier = Modifier
                            .weight(fraction)
                            .fillMaxHeight()
                            .clip(OneBoxDesignSystem.pillShape)
                            .background(resolveColor(name))
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stats.take(3).forEach { (name, count) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(resolveColor(name))
                        )
                        Text(
                            text = "$name ×$count",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteHistoryRow(
    record: WheelHistoryEntity,
    dotColor: Color,
    formatter: SimpleDateFormat,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> {
                    onDelete()
                    true
                }

                else -> false
            }
        }
    )

    val backgroundColor by animateColorAsState(
        targetValue = if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            Color.Transparent
        },
        animationSpec = tween(200),
        label = "history_dismiss_bg"
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(OneBoxDesignSystem.listRowShape)
                    .background(backgroundColor)
                    .padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    ) {
        HistoryRow(record = record, dotColor = dotColor, formatter = formatter)
    }
}

@Composable
private fun HistoryRow(
    record: WheelHistoryEntity,
    dotColor: Color,
    formatter: SimpleDateFormat
) {
    val colorScheme = MaterialTheme.colorScheme
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = OneBoxDesignSystem.listRowShape,
        style = OneBoxDesignSystem.sectionGlassStyle,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .glassRegular(
                        shape = CircleShape,
                        color = colorScheme.surfaceContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.selectedOptionName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(formatter.format(Date(record.timestamp)))
                        if (record.wheelTitle.isNotBlank()) {
                            append(" · ")
                            append(record.wheelTitle)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
