package com.wanbaohe.express.screen

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import kotlinx.coroutines.launch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAccessTime
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCopy
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePhone
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSync
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassPullToRefreshBox
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.express.R
import com.wanbaohe.express.component.ExpressRouterComponent
import com.wanbaohe.express.component.ExpressUiState
import com.wanbaohe.express.component.MilestoneTrack
import com.wanbaohe.express.component.PostmarkSeal
import com.wanbaohe.express.component.isTodayKey
import com.wanbaohe.express.component.rememberDayHeaderText
import com.wanbaohe.express.component.rememberEpochTimeText
import com.wanbaohe.express.component.shortTimeHm
import com.wanbaohe.express.component.stampDateText
import com.wanbaohe.express.component.statusAccentColor
import com.wanbaohe.express.model.ExpressHistoryDetailItem
import com.wanbaohe.express.model.ExpressStatusMapper
import com.wanbaohe.express.model.shortRegionName

@Composable
fun ExpressDetailContent(
    component: ExpressRouterComponent,
    uiState: ExpressUiState,
) {
    val detail = uiState.detail
    if (detail == null) {
        BaseScreen(
            title = stringResource(R.string.express_title),
            onGoBack = component::onBackArrow,
            isBackHandler = false,
            supportGlassEffect = true,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (!uiState.detailLoaded) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                } else Text(
                    text = stringResource(R.string.express_detail_missing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    val carrier = com.wanbaohe.express.model.ExpressCarrierCatalog.byCode(detail.com)
    val topTitle = detail.alias?.takeIf { it.isNotBlank() }
        ?: carrier?.let { stringResource(it.nameRes) }
        ?: detail.com.uppercase()

    BaseScreen(
        title = topTitle,
        onGoBack = component::onBackArrow,
        isBackHandler = false,
        supportGlassEffect = true,
        showNavigationBarsPadding = true,
        actions = {
            GlassIconButton(
                onClick = { component.refreshDetail(detail) },
                enabled = !uiState.isQuerying && uiState.detailCooldownSec == 0,
            ) {
                if (uiState.isQuerying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.LineSync,
                        contentDescription = stringResource(R.string.express_action_refresh),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            GlassIconButton(onClick = { component.openActionSheet(detail.id) }) {
                Icon(
                    imageVector = Icons.Outlined.LineMore,
                    contentDescription = stringResource(R.string.express_more_actions),
                )
            }
        },
        content = {
            GlassPullToRefreshBox(
                isRefreshing = uiState.isQuerying,
                onRefresh = { component.refreshDetail(detail) },
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        cacheWindow = cacheWindow,
                    ) {
                        val errorCode = uiState.queryErrorCode
                            ?: detail.lastErrorCode?.let { runCatching { com.wanbaohe.express.model.ExpressErrorCode.valueOf(it) }.getOrNull() }
                        if (errorCode != null) {
                            item(key = "detail_error", contentType = "error") {
                                Box(modifier = Modifier.padding(bottom = 12.dp)) {
                                    ExpressErrorBanner(code = errorCode)
                                }
                            }
                        }

                        item(key = "hero", contentType = "hero") {
                            ExpressHeroStage(
                                detail = detail,
                                cooldownSec = uiState.detailCooldownSec,
                                cost = uiState.config.queryPointsCost.coerceAtLeast(0),
                                isQuerying = uiState.isQuerying,
                                onRefresh = { component.refreshDetail(detail) },
                            )
                        }

                        item(key = "timeline_header", contentType = "section_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, top = 22.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.express_traces_count, detail.traces.size),
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        if (detail.traces.isEmpty()) {
                            item(key = "traces_empty", contentType = "empty") {
                                Text(
                                    text = stringResource(R.string.express_traces_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 28.dp, top = 10.dp, bottom = 12.dp),
                                )
                            }
                        }

                        itemsIndexed(
                            items = detail.traces,
                            key = { index, t -> "trace_${t.time}_${index}" },
                            contentType = { _, _ -> "trace" },
                        ) { index, trace ->
                            val rawTime = trace.ftime.ifBlank { trace.time }
                            val dayKey = rawTime.take(10)
                            val prevTime = detail.traces.getOrNull(index - 1)?.let { prev ->
                                prev.ftime.ifBlank { prev.time }
                            }.orEmpty()
                            val showDayHeader = index == 0 || dayKey != prevTime.take(10)
                            ExpressTimelineRow(
                                traceTime = shortTimeHm(rawTime),
                                contextText = trace.context,
                                statusText = trace.status,
                                locationText = trace.location,
                                dayKey = if (showDayHeader) dayKey else null,
                                isLatest = index == 0,
                            )
                        }

                        if (detail.predictedRoute.isNotEmpty()) {
                            item(key = "predicted_header", contentType = "section_header") {
                                Text(
                                    text = stringResource(R.string.express_predicted_section),
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 28.dp, top = 18.dp, bottom = 8.dp),
                                )
                            }
                            items(
                                items = detail.predictedRoute,
                                key = { p -> "pred_${p.name}_${p.arriveTime}" },
                                contentType = { "predicted" },
                            ) { node ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 28.dp, end = 4.dp, bottom = 14.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = shortTimeHm(node.arriveTime),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = stringResource(R.string.express_estimated_node),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                        if (node.name.isNotBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = node.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun ExpressHeroStage(
    detail: ExpressHistoryDetailItem,
    cooldownSec: Int,
    cost: Int,
    isQuerying: Boolean,
    onRefresh: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val group = ExpressStatusMapper.groupOf(detail.state, detail.latestTraceStatusCode, detail.isCheck)
    val accent = statusAccentColor(group)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) }
    val statusLabel = stringResource(
        ExpressStatusMapper.labelRes(detail.state, detail.latestTraceStatusCode, detail.isCheck)
    )
    val updatedAt = rememberEpochTimeText(detail.lastSuccessAt)
    val fromCity = shortRegionName(detail.fromName).ifBlank {
        stringResource(R.string.express_route_origin_fallback)
    }
    val toCity = shortRegionName(detail.toName).ifBlank {
        stringResource(R.string.express_route_dest_fallback)
    }

    GlassSurface(
        style = GlassStyle.Medium,
        shape = ThemeCorners(20.dp),
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp, top = 2.dp),
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    val placeLine = detail.location.ifBlank { detail.curName.orEmpty() }
                    if (placeLine.isNotBlank()) {
                        Text(
                            text = placeLine,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        text = stringResource(R.string.express_updated_at_format, updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PostmarkSeal(
                    group = group,
                    dateText = stampDateText(detail.latestTime, detail.lastSuccessAt),
                )
            }

            Spacer(Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = fromCity,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Canvas(
                    modifier = Modifier
                        .width(64.dp)
                        .height(20.dp),
                ) {
                    val cy = size.height / 2f
                    drawLine(
                        color = accent,
                        start = Offset(2.dp.toPx(), cy),
                        end = Offset(size.width - 6.dp.toPx(), cy),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                    drawCircle(
                        color = accent,
                        radius = 2.5.dp.toPx(),
                        center = Offset(size.width - 3.dp.toPx(), cy),
                    )
                }
                Text(
                    text = toCity,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                )
            }

            Spacer(Modifier.height(12.dp))

            MilestoneTrack(
                stage = ExpressStatusMapper.currentStage(
                    detail.state,
                    detail.latestTraceStatusCode,
                    detail.isCheck,
                ),
                group = group,
                labels = listOf(
                    stringResource(R.string.express_stage_picked),
                    stringResource(R.string.express_stage_transit),
                    stringResource(R.string.express_stage_delivery),
                ),
            )

            if (!detail.etaText.isNullOrBlank()) {
                Spacer(Modifier.height(16.dp))
                GlassSurface(
                    style = GlassStyle.Thin,
                    shape = ThemeCorners(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineAccessTime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.express_eta_format, detail.etaText),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            if (!detail.courierName.isNullOrBlank() || !detail.courierPhone.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = listOfNotNull(
                        detail.courierName?.takeIf { it.isNotBlank() },
                        detail.courierPhone?.takeIf { it.isNotBlank() },
                    ).joinToString("  "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(18.dp))

            FlexBox(
                modifier = Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    justifyContent(FlexJustifyContent.End)
                    columnGap(8.dp)
                    rowGap(8.dp)
                },
            ) {
                GlassTonalButton(
                    onClick = {
                        coroutineScope.launch {
                            clipboard.setClipEntry(
                                ClipEntry(android.content.ClipData.newPlainText("tracking_number", detail.num))
                            )
                        }
                        AppToastHost.showToast(R.string.express_copied)
                    },
                    elevation = null,
                    borderWidth = 0.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.express_copy_number),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                if (!detail.courierPhone.isNullOrBlank()) {
                    GlassTonalButton(
                        onClick = {
                            val tel = detail.courierPhone.filter { it.isDigit() || it == '+' }
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel"))
                                )
                            }
                        },
                        elevation = null,
                        borderWidth = 0.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LinePhone,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.express_call_courier),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                GlassButton(
                    onClick = onRefresh,
                    enabled = !isQuerying && cooldownSec == 0,
                    borderWidth = 0.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineSync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (cooldownSec > 0) {
                            stringResource(R.string.express_refresh_cooldown_format, cooldownSec)
                        } else {
                            stringResource(R.string.express_action_refresh)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.express_refresh_cost_note, cost),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun ExpressTimelineRow(
    traceTime: String,
    contextText: String,
    statusText: String,
    locationText: String,
    dayKey: String?,
    isLatest: Boolean,
) {
    val accent = MaterialTheme.colorScheme.primary
    val railColor = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = Modifier.fillMaxWidth()) {
        if (dayKey != null) {
            val baseLabel = rememberDayHeaderText(dayKey)
            val label = if (isTodayKey(dayKey)) {
                baseLabel + " · " + stringResource(R.string.express_today)
            } else {
                baseLabel
            }
            Text(
                text = label,
                modifier = Modifier.padding(start = 28.dp, top = 14.dp, bottom = 2.dp),
                style = MaterialTheme.typography.labelLarge,
                color = accent,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val x = 11.dp.toPx()
                    val cy = 22.dp.toPx()
                    drawLine(
                        color = railColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                    if (isLatest) {
                        drawCircle(
                            color = accent,
                            radius = 8.dp.toPx(),
                            center = Offset(x, cy),
                            style = Stroke(width = 1.8.dp.toPx()),
                        )
                        drawCircle(color = accent, radius = 4.dp.toPx(), center = Offset(x, cy))
                    } else {
                        drawCircle(color = railColor, radius = 4.dp.toPx(), center = Offset(x, cy))
                    }
                },
        ) {
            Spacer(Modifier.width(28.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp, bottom = 16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = traceTime,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, letterSpacing = 0.sp),
                        color = if (isLatest) onSurface else onSurfaceVariant,
                    )
                    if (statusText.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isLatest) accent else onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (contextText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = contextText,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = if (isLatest) onSurface else onSurfaceVariant,
                    )
                }
                val cleanLoc = locationText.trim()
                if (cleanLoc.isNotEmpty() && cleanLoc.length <= 24 && !contextText.contains(cleanLoc)) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = cleanLoc,
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariant,
                    )
                }
            }
        }
    }
}
