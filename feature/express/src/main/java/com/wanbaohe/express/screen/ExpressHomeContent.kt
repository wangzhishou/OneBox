package com.wanbaohe.express.screen

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineContentPaste
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineError
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePackage
import com.t8rin.imagetoolbox.core.resources.icons.line.LineQrScanner
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSearch
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.utils.helper.rememberBarcodeScanner
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassButton
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassFilterChip
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassOutlinedTextField
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.express.R
import com.wanbaohe.express.component.EmptyJourneyArtwork
import com.wanbaohe.express.component.ExpressRouterComponent
import com.wanbaohe.express.component.ExpressStatusPill
import com.wanbaohe.express.component.ExpressUiState
import com.wanbaohe.express.component.shortDayMonth
import com.wanbaohe.express.component.shortTimeHm
import com.wanbaohe.express.model.CarrierInfo
import com.wanbaohe.express.model.ExpressCandidate
import com.wanbaohe.express.model.ExpressCarrierCatalog
import com.wanbaohe.express.model.ExpressErrorCode
import com.wanbaohe.express.model.ExpressHistoryFilter
import com.wanbaohe.express.model.ExpressHistorySummaryItem
import com.wanbaohe.express.model.ExpressStatusMapper
import com.wanbaohe.express.model.extractTrackingCandidates
import com.wanbaohe.express.model.formatGroupNumber
import com.wanbaohe.express.model.shortRegionName
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun ExpressHomeContent(
    component: ExpressRouterComponent,
    uiState: ExpressUiState,
    inputState: TextFieldState,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(inputState) {
        snapshotFlow { inputState.text.toString() }
            .distinctUntilChanged()
            .collect { component.onNumInputChange(it) }
    }

    BaseScreen(
        title = stringResource(R.string.express_title),
        onGoBack = component::onBackArrow,
        isBackHandler = false,
        supportGlassEffect = true,
        showNavigationBarsPadding = true,
        actions = {
            if (uiState.totalCount > 0) {
                GlassIconButton(onClick = component::clearHistory) {
                    Icon(
                        imageVector = Icons.Outlined.LineDeleteOutline,
                        contentDescription = stringResource(R.string.express_clear_history),
                    )
                }
            }
        },
        content = {
            val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                        .imePadding(),
                    contentPadding = PaddingValues(
                        horizontal = 16.dp,
                        vertical = 12.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    cacheWindow = cacheWindow,
                ) {
                    item(key = "composer", contentType = "composer") {
                        ExpressQueryComposer(
                            component = component,
                            uiState = uiState,
                            inputState = inputState,
                            focusRequester = focusRequester,
                        )
                    }

                    if (uiState.totalCount > 0) {
                        item(key = "summary", contentType = "summary") {
                            ExpressSummaryLine(uiState = uiState)
                        }
                    }

                    if (uiState.totalCount >= 3) {
                        item(key = "filter", contentType = "filter") {
                            ExpressFilterRow(
                                selected = uiState.filter,
                                onSelect = component::setFilter,
                            )
                        }
                    }

                    if (uiState.totalCount == 0) {
                        item(key = "empty", contentType = "empty") {
                            ExpressEmptyBlock(
                                selectedCom = uiState.manualCom,
                                onQuickCarrier = { code ->
                                    component.selectCarrier(code)
                                    focusRequester.requestFocus()
                                    keyboard?.show()
                                },
                            )
                        }
                    } else if (uiState.history.isEmpty()) {
                        item(key = "filter_empty", contentType = "filter_empty") {
                            Text(
                                text = stringResource(R.string.express_filter_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 20.dp),
                            )
                        }
                    }

                    items(
                        items = uiState.history,
                        key = { it.id },
                        contentType = { "history_card" },
                    ) { item ->
                        ExpressHistoryCard(
                            item = item,
                            onClick = { component.openDetail(item.id) },
                            onMore = { component.openActionSheet(item.id) },
                        )
                    }
                }
            }
        },
    )


}

@Composable
private fun ExpressQueryComposer(
    component: ExpressRouterComponent,
    uiState: ExpressUiState,
    inputState: TextFieldState,
    focusRequester: FocusRequester,
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    val scanner = rememberBarcodeScanner(onSuccess = { qrType ->
        val raw = qrType.raw.trim()
        if (raw.isNotBlank()) {
            val extracted = extractTrackingCandidates(raw).firstOrNull()
                ?: raw.filter { it.isLetterOrDigit() }.take(40)
            inputState.setTextAndPlaceCursorAtEnd(extracted)
            component.onNumInputChange(extracted)
            if (extracted.length >= 6) {
                component.requestQueryFromInput(extracted)
            }
        }
    })

    val effectiveCom = uiState.effectiveCom
    val selectedCarrier = ExpressCarrierCatalog.byCode(effectiveCom)

    GlassSurface(
        style = GlassStyle.Medium,
        shape = ThemeCorners(20.dp),
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassSurface(
                    onClick = component::openCarrierSheet,
                    style = GlassStyle.Thin,
                    shape = ThemeCorners(50),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    borderWidth = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selectedCarrier != null) {
                            Text(
                                text = selectedCarrier.shortLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(selectedCarrier.nameRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.LinePackage,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.express_auto_carrier),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.LineExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                GlassIconButton(
                    onClick = { activity?.let { scanner.scan(it) } },
                    style = GlassStyle.Thin,
                    glassBorderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineQrScanner,
                        contentDescription = stringResource(R.string.express_scan_waybill),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            GlassOutlinedTextField(
                state = inputState,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                placeholder = {
                    Text(
                        text = stringResource(R.string.express_input_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                trailingIcon = {
                    GlassIconButton(
                        onClick = {
                            coroutineScope.launch {
                                val clip = clipboard.getClipEntry()?.readPlainText().orEmpty()
                                if (clip.isBlank()) {
                                    AppToastHost.showToast(R.string.express_clipboard_empty)
                                } else {
                                    val picked = extractTrackingCandidates(clip).firstOrNull()
                                        ?: clip.filter { it.isLetterOrDigit() }.take(40)
                                    if (picked.isNotBlank()) {
                                        inputState.setTextAndPlaceCursorAtEnd(picked)
                                        component.onNumInputChange(picked)
                                        focusRequester.requestFocus()
                                        keyboard?.show()
                                    } else {
                                        AppToastHost.showToast(R.string.express_clipboard_no_number)
                                    }
                                }
                            }
                        },
                        showBackground = false,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineContentPaste,
                            contentDescription = stringResource(R.string.express_paste_action),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = ThemeCorners(14.dp),
            )

            if (uiState.candidates.isNotEmpty() && inputState.text.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                FlexBox(
                    modifier = Modifier.fillMaxWidth(),
                    config = {
                        wrap(FlexWrap.Wrap)
                        columnGap(8.dp)
                        rowGap(6.dp)
                    },
                ) {
                    uiState.candidates.forEach { candidate ->
                        CandidateChip(
                            candidate = candidate,
                            selected = effectiveCom == candidate.com,
                            onClick = { component.selectCarrier(candidate.com) },
                        )
                    }
                }
            }

            val errorCode = uiState.queryErrorCode
            if (errorCode != null) {
                Spacer(Modifier.height(12.dp))
                ExpressErrorBanner(
                    code = errorCode,
                    onAction = when (errorCode) {
                        ExpressErrorCode.CARRIER_REQUIRED, ExpressErrorCode.UNSUPPORTED_COM ->
                            ({ component.openCarrierSheet() })
                        else -> null
                    },
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        R.string.express_cost_note,
                        uiState.config.queryPointsCost.coerceAtLeast(0),
                    ),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GlassButton(
                    onClick = {
                        keyboard?.hide()
                        component.requestQueryFromInput(inputState.text.toString())
                    },
                    enabled = !uiState.isQuerying,
                    borderWidth = 0.dp,
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                ) {
                    if (uiState.isQuerying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.LineSearch,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.express_action_query),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun CandidateChip(
    candidate: ExpressCandidate,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val info = ExpressCarrierCatalog.byCode(candidate.com)
    val label = when {
        info != null -> stringResource(info.nameRes)
        !candidate.name.isNullOrBlank() -> candidate.name
        else -> candidate.com.uppercase()
    }
    GlassFilterChip(
        selected = selected,
        onClick = onClick,
        elevation = null,
        label = { Text(text = label, maxLines = 1) },
    )
}

@Composable
private fun ExpressSummaryLine(uiState: ExpressUiState) {
    val parts = buildList {
        add(stringResource(R.string.express_count_total_short, uiState.totalCount))
        if (uiState.activeCount > 0) {
            add(stringResource(R.string.express_count_active_short, uiState.activeCount))
        }
        if (uiState.deliveringCount > 0) {
            add(stringResource(R.string.express_count_delivering_short, uiState.deliveringCount))
        }
        if (uiState.exceptionCount > 0) {
            add(stringResource(R.string.express_count_exception_short, uiState.exceptionCount))
        }
    }
    Text(
        text = parts.joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@Composable
private fun ExpressFilterRow(
    selected: ExpressHistoryFilter,
    onSelect: (ExpressHistoryFilter) -> Unit,
) {
    val options = listOf(
        ExpressHistoryFilter.ALL to R.string.express_filter_all,
        ExpressHistoryFilter.ACTIVE to R.string.express_filter_active,
        ExpressHistoryFilter.EXCEPTION to R.string.express_filter_exception,
        ExpressHistoryFilter.SIGNED to R.string.express_filter_signed,
    )
    FlexBox(
        modifier = Modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            columnGap(8.dp)
            rowGap(6.dp)
        },
    ) {
        options.forEach { (filter, labelRes) ->
            GlassFilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                elevation = null,
                label = { Text(text = stringResource(labelRes), maxLines = 1) },
            )
        }
    }
}

@Composable
private fun ExpressEmptyBlock(
    selectedCom: String?,
    onQuickCarrier: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 8.dp, start = 4.dp, end = 4.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            EmptyJourneyArtwork()
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.express_empty_title),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.express_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.express_popular_carriers),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        FlexBox(
            modifier = Modifier.fillMaxWidth(),
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(8.dp)
                rowGap(8.dp)
            },
        ) {
            ExpressCarrierCatalog.popular.forEach { info: CarrierInfo ->
                GlassFilterChip(
                    selected = selectedCom == info.code,
                    onClick = { onQuickCarrier(info.code) },
                    elevation = null,
                    label = { Text(text = stringResource(info.nameRes), maxLines = 1) },
                )
            }
        }
    }
}

@Composable
private fun ExpressHistoryCard(
    item: ExpressHistorySummaryItem,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    val group = ExpressStatusMapper.groupOf(item.state, item.statusCode, item.isCheck)
    val carrier = ExpressCarrierCatalog.byCode(item.com)
    val shortLabel = carrier?.shortLabel ?: item.com.take(3).uppercase()
    val title = item.alias?.takeIf { it.isNotBlank() }
        ?: carrier?.let { stringResource(it.nameRes) }
        ?: item.com.uppercase()
    val statusLabel = stringResource(
        ExpressStatusMapper.labelRes(item.state, item.statusCode, item.isCheck)
    )

    GlassCard(
        onClick = onClick,
        style = GlassStyle.Regular,
        shape = ThemeCorners(16.dp),
        border = null,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, end = 6.dp, bottom = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassSurface(
                    modifier = Modifier.size(40.dp),
                    style = GlassStyle.Thin,
                    shape = ThemeCorners(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    borderWidth = 0.dp,
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                FlexBox(
                    modifier = Modifier.weight(1f),
                    config = {
                        wrap(FlexWrap.Wrap)
                        columnGap(8.dp)
                        rowGap(4.dp)
                    },
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ExpressStatusPill(text = statusLabel, group = group)
                }
                GlassIconButton(
                    onClick = onMore,
                    showBackground = false,
                    glassBorderWidth = 0.dp,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LineMore,
                        contentDescription = stringResource(R.string.express_more_actions),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = formatGroupNumber(item.num),
                modifier = Modifier.padding(start = 52.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, letterSpacing = 0.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.latestContext.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.latestContext,
                    modifier = Modifier.padding(start = 52.dp, end = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val timeText = item.latestTime.takeIf { it.isNotBlank() }
                ?.let { "${shortDayMonth(it)} ${shortTimeHm(it)}" }
                .orEmpty()
            val curCity = shortRegionName(item.curName)
            if (timeText.isNotBlank() || curCity.isNotEmpty() || item.lastErrorCode != null) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.padding(start = 52.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (curCity.isNotEmpty()) {
                        Text(
                            text = curCity,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    if (timeText.isNotBlank()) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    if (item.lastErrorCode != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.express_refresh_failed_short),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExpressErrorBanner(
    code: ExpressErrorCode,
    modifier: Modifier = Modifier,
    onAction: (() -> Unit)? = null,
) {
    val resId = when (code) {
        ExpressErrorCode.INVALID_NUMBER -> R.string.express_err_invalid_number
        ExpressErrorCode.INVALID_PARAMS -> R.string.express_err_invalid_params
        ExpressErrorCode.PHONE_REQUIRED -> R.string.express_err_phone_required
        ExpressErrorCode.CARRIER_REQUIRED -> R.string.express_err_carrier_required
        ExpressErrorCode.UNSUPPORTED_COM -> R.string.express_err_unsupported_com
        ExpressErrorCode.NO_RESULT -> R.string.express_err_no_result
        ExpressErrorCode.RATE_LIMITED -> R.string.express_err_rate_limited
        ExpressErrorCode.FEATURE_DISABLED -> R.string.express_err_feature_disabled
        ExpressErrorCode.SERVICE_UNAVAILABLE, ExpressErrorCode.UPSTREAM_ERROR,
        ExpressErrorCode.UPSTREAM_TIMEOUT -> R.string.express_err_service_unavailable
        ExpressErrorCode.NETWORK -> R.string.express_err_network
        ExpressErrorCode.LOGIN_REQUIRED -> R.string.express_err_login_required
        ExpressErrorCode.CONTACT_VERIFICATION -> R.string.express_err_contact_verify
        ExpressErrorCode.INSUFFICIENT_POINTS -> R.string.express_no_points
        ExpressErrorCode.COOLDOWN -> R.string.express_err_cooldown_short
        ExpressErrorCode.UNKNOWN -> R.string.express_err_generic
    }
    val isErrorTone = code != ExpressErrorCode.COOLDOWN && code != ExpressErrorCode.CARRIER_REQUIRED

    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        style = GlassStyle.Thin,
        shape = ThemeCorners(12.dp),
        color = if (isErrorTone) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        borderWidth = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineError,
                contentDescription = null,
                tint = if (isErrorTone) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(resId),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (onAction != null && code == ExpressErrorCode.CARRIER_REQUIRED) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.express_choose_carrier_action),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .clickable(onClick = onAction)
                        .padding(6.dp),
                )
            }
        }
    }
}
