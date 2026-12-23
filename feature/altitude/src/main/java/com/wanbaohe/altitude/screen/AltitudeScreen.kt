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

package com.wanbaohe.altitude.screen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.provider.Settings
import android.view.TextureView
import android.view.View
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.round
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.core.R as CoreR
import com.shifenmiao.model.event.PermissionRequest
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineShare
import com.wanbaohe.altitude.component.AltitudeComponent
import com.wanbaohe.altitude.component.AltitudeUiState
import com.wanbaohe.altitude.domain.AltitudeRecord
import com.wanbaohe.altitude.ui.SaveRecordFooterButton
import com.wanbaohe.altitude.ui.UnitToggleBar
import com.wanbaohe.altitude.ui.AltitudeBottomNavBar
import androidx.compose.ui.text.style.TextOverflow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.wanbaohe.altitude.ui.ElevationGaugeSection
import com.wanbaohe.altitude.ui.LocationInfoCard
import com.wanbaohe.altitude.ui.ObservationTimeBar
import com.wanbaohe.altitude.ui.SaveNoteDialog
import com.wanbaohe.altitude.ui.TrendBarChartSection
import com.wanbaohe.altitude.ui.WeatherBoard
import com.wanbaohe.altitude.ui.altitudeHistoryItems
import com.wanbaohe.core.ui.utils.capturable.CaptureController
import com.wanbaohe.core.ui.utils.capturable.capturable
import com.wanbaohe.core.ui.utils.capturable.rememberCaptureController
import com.wanbaohe.core.ui.utils.helper.ContextUtils.requestPermissions
import com.wanbaohe.core.ui.utils.provider.LocalComponentActivity
import com.wanbaohe.core.ui.widget.enhanced.EnhancedAlertDialog
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.engine.android.surface.GameSurface
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private data class HeroFocus(val x: Float, val y: Float, val r: Float)

private fun Float.r3(): Float = round(this * 1000f) / 1000f

private val previewDateFormatter = ThreadLocal.withInitial {
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
}

private fun AltitudeUiState.withHistoryRecord(record: AltitudeRecord): AltitudeUiState = copy(
    currentAltitudeMeters = record.altitudeMeters.takeIf { it.isFinite() },
    accuracyMeters = record.accuracyMeters.takeIf { it.isFinite() } ?: 0f,
    verticalAccuracyMeters = 0f,
    isVerticalAccuracyAvailable = false,
    isAcquiring = false,
    altitudeDeltaMeters = null,
    latitude = record.latitude,
    longitude = record.longitude,
    altitudeSource = record.source,
    cityInfo = record.citySnapshot?.toCityInfo(
        lat = record.latitude ?: 0.0,
        lon = record.longitude ?: 0.0,
    ),
    placeWeather = record.weatherSnapshot?.toPlaceWeather(),
    weatherInfo = record.weatherSnapshot?.toWeatherInfo(),
    weatherUnavailable = false,
    trendPoints = emptyList(),
)

/**
 * 海拔与天气主屏幕 — 大气观测站舞台 + 无框精密仪表 + 厚玻璃气象面板
 *
 * - 全屏单 `GameSurface(translucent = true)` 运行 `altitude_atmosphere` OpenGL ES 3.0 渲染器
 * - Hero 无框悬浮于天空之上，下方便捷切换 m / ft 与保存记录
 * - 横屏/平板自适应双栏（左侧沉浸大气舞台，右侧玻璃气象面板）
 */
@Composable
fun AltitudeScreen(component: AltitudeComponent) {
    val state by component.uiState.collectAsState()
    val previewRecord = state.selectedRecord
    val displayState = remember(state, previewRecord) {
        if (previewRecord == null) state else state.withHistoryRecord(previewRecord)
    }
    val activity = LocalComponentActivity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val captureController = rememberCaptureController()
    val instrumentScrollState = rememberScrollState()

    var engineView by remember { mutableStateOf<View?>(null) }
    var parallaxTiltX by remember { mutableFloatStateOf(0f) }
    var currentScrollProgress by remember { mutableFloatStateOf(0f) }
    var heroFocus by remember { mutableStateOf(HeroFocus(0.5f, 0.77f, 0.12f)) }

    LaunchedEffect(parallaxTiltX, currentScrollProgress, heroFocus) {
        component.updateInteraction(parallaxTiltX, 0f, currentScrollProgress, heroFocus.x, heroFocus.y, heroFocus.r)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> component.setPaused(true)
                Lifecycle.Event.ON_RESUME -> component.setPaused(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(colorScheme) {
        component.syncTheme(colorScheme)
    }
    LaunchedEffect(
        displayState.currentAltitudeMeters,
        displayState.weatherInfo,
        displayState.cityInfo?.tz,
    ) {
        component.syncAtmosphere(displayState)
    }

    val locationPermissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    fun isPermissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(
            activity,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    var permissionGranted by remember { mutableStateOf(isPermissionGranted()) }
    var isPermanentlyDenied by remember { mutableStateOf(false) }

    fun requestLocationPermission() {
        activity.requestPermissions(
            permissions = locationPermissions,
            permissionRequest = PermissionRequest.LOCATION,
            onSuccess = {
                permissionGranted = true
                isPermanentlyDenied = false
                component.onLocationPermissionGranted()
            },
            onFailed = {
                permissionGranted = false
                isPermanentlyDenied = !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                )
            },
        )
    }

    LifecycleResumeEffect(Unit) {
        val granted = isPermissionGranted()
        permissionGranted = granted
        if (granted && !state.locationPermissionGranted) {
            component.onLocationPermissionGranted()
        }
        onPauseOrDispose { }
    }

    val onSharePoster: () -> Unit = {
        scope.launch {
            val foregroundBitmap = captureController.bitmap()
            val composed = compositeAtmospherePoster(engineView, foregroundBitmap)
            component.shareBitmap(bitmap = composed, onComplete = {})
        }
    }

    BaseScreen(
        title = stringResource(CoreR.string.altitude),
        onGoBack = {
            if (previewRecord != null && state.selectedTab == 0) {
                component.backToHistoryFromPreview()
            } else {
                component.onGoBack()
            }
        },
        showNavigationBarsPadding = false,
        supportGlassEffect = true,
        onTitleClick = {
            if (state.selectedTab == 0) {
                scope.launch { instrumentScrollState.animateScrollTo(0) }
            }
        },
        colors = topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = colorScheme.onSurface,
            navigationIconContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
        actions = {
            if (state.selectedTab == 0) {
                GlassIconButton(onClick = onSharePoster) {
                    Icon(
                        imageVector = Icons.Outlined.LineShare,
                        contentDescription = stringResource(CoreR.string.altitude_share),
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        background = {
            GameSurface(
                controller = component.engineController,
                modifier = Modifier.fillMaxSize(),
                onSnapshot = component::updateEngineSnapshot,
                translucent = true,
                handleTouchInView = false,
                onViewReady = { view -> engineView = view },
            )
        },
        bottomBar = {
            AltitudeBottomNavBar(
                selectedTab = state.selectedTab,
                onTabSelected = component::selectTab,
            )
        },
        content = {
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth > maxHeight * 1.15f && maxWidth >= 400.dp
            val rootCoordsHolder = remember { arrayOfNulls<LayoutCoordinates>(1) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { rootCoordsHolder[0] = it }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = { parallaxTiltX = 0f },
                            onDragCancel = { parallaxTiltX = 0f },
                        ) { _, dragAmount ->
                            parallaxTiltX = (parallaxTiltX + dragAmount * 0.0028f).coerceIn(-1f, 1f)
                        }
                    },
            ) {
                when (state.selectedTab) {
                    0 -> InstrumentTab(
                        state = displayState,
                        previewRecord = previewRecord,
                        onExitPreview = component::backToHistoryFromPreview,
                        isWide = isWide,
                        dialDp = if (isWide) 142.dp else 210.dp,
                        rootCoordsProvider = { rootCoordsHolder[0] },
                        onHeroFocus = { heroFocus = it },
                        scrollState = instrumentScrollState,
                        captureController = captureController,
                        showLocationGrant = !permissionGranted && previewRecord == null,
                        isPermissionPermanentlyDenied = isPermanentlyDenied,
                        onScrollProgress = { progress -> currentScrollProgress = progress },
                        onToggleUnit = component::toggleUnit,
                        onRequestPermission = { requestLocationPermission() },
                        onOpenSettings = {
                            activity.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", activity.packageName, null)
                                },
                            )
                        },
                        onSaveRecord = {
                            if (state.currentAltitudeMeters != null) {
                                component.showSaveDialog()
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    1 -> HistoryTab(
                        state = state,
                        onClearAll = component::showClearAllDialog,
                        onDelete = component::requestDelete,
                        onClick = component::selectRecord,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            }
        },
    )

    AltitudeDialogs(
        state = state,
        component = component,
    )
}

/**
 * 合成 3D TextureView 大气层背景与 Compose 前景（天空居中裁切不变形）
 */
private fun compositeAtmospherePoster(
    engineView: View?,
    foregroundBitmap: Bitmap,
): Bitmap {
    val textureBitmap = (engineView as? TextureView)
        ?.takeIf { it.isAvailable && it.width > 0 && it.height > 0 }
        ?.let { runCatching { it.bitmap }.getOrNull() }
        ?: return foregroundBitmap

    return try {
        val w = foregroundBitmap.width
        val h = foregroundBitmap.height
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(result)
        val scale = maxOf(
            w.toFloat() / textureBitmap.width,
            h.toFloat() / textureBitmap.height,
        )
        val dx = (w - textureBitmap.width * scale) * 0.5f
        val dy = (h - textureBitmap.height * scale) * 0.5f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        canvas.drawBitmap(
            textureBitmap,
            matrix,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true },
        )
        canvas.drawBitmap(foregroundBitmap, 0f, 0f, null)
        result
    } catch (_: Throwable) {
        foregroundBitmap
    } finally {
        if (!textureBitmap.isRecycled) textureBitmap.recycle()
    }
}

// ─── Tab 0: 沉浸式仪表台 ────────────────────────────────────────────────

@Composable
private fun InstrumentTab(
    state: AltitudeUiState,
    previewRecord: AltitudeRecord?,
    onExitPreview: () -> Unit,
    isWide: Boolean,
    dialDp: Dp,
    rootCoordsProvider: () -> LayoutCoordinates?,
    onHeroFocus: (HeroFocus) -> Unit,
    scrollState: ScrollState,
    captureController: CaptureController,
    showLocationGrant: Boolean,
    isPermissionPermanentlyDenied: Boolean,
    onScrollProgress: (Float) -> Unit,
    onToggleUnit: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onSaveRecord: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(scrollState) {
        snapshotFlow {
            if (scrollState.maxValue <= 0) 0f
            else (scrollState.value.toFloat() / scrollState.maxValue.coerceAtLeast(1)).coerceIn(0f, 1f)
        }
            .distinctUntilChanged()
            .collect { onScrollProgress(it) }
    }

    val locationGrantAction: (() -> Unit)? = if (showLocationGrant) {
        if (isPermissionPermanentlyDenied) onOpenSettings else onRequestPermission
    } else {
        null
    }
    val density = LocalDensity.current
    val windowSize = LocalWindowInfo.current.containerSize
    val heroModifier = Modifier
        .fillMaxWidth()
        .onGloballyPositioned { coords ->
            val root = rootCoordsProvider() ?: return@onGloballyPositioned
            val posInRoot = root.localPositionOf(coords, Offset.Zero)
            val rootWin = root.localToWindow(Offset.Zero)
            val cw = windowSize.width.toFloat().coerceAtLeast(1f)
            val ch = windowSize.height.toFloat().coerceAtLeast(1f)
            val cx = rootWin.x + posInRoot.x + coords.size.width / 2f
            val cy = rootWin.y + posInRoot.y + coords.size.height / 2f
            val radiusPx = with(density) { (dialDp / 2).toPx() }
            onHeroFocus(
                HeroFocus(
                    x = (cx / cw).r3(),
                    y = (1f - cy / ch).r3(),
                    r = (radiusPx / ch).r3(),
                )
            )
        }
        .capturable(captureController)

    if (isWide) {
        Row(
            modifier = modifier.padding(horizontal = AppTheme.dimens.pageHorizontal),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            val leftScrollState = rememberScrollState()
            BoxWithConstraints(modifier = Modifier.weight(0.44f).fillMaxHeight()) {
                val contentFits = maxHeight >= 320.dp
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(leftScrollState),
                    verticalArrangement = if (contentFits) {
                        Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                    } else {
                        Arrangement.spacedBy(4.dp)
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (previewRecord != null) {
                        HistoryPreviewBanner(
                            record = previewRecord,
                            onClose = onExitPreview,
                        )
                    }
                    Column(
                        modifier = heroModifier,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ElevationGaugeSection(
                            state = state,
                            frameless = true,
                            onToggleUnit = onToggleUnit,
                            onRequestLocation = locationGrantAction,
                            locationAccessPermanentlyDenied = isPermissionPermanentlyDenied,
                            dialSize = dialDp,
                        )
                    }
                    UnitToggleBar(
                        unit = state.unit,
                        onToggleUnit = onToggleUnit,
                        compact = true,
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }

            Column(
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight()
                    .verticalScroll(scrollState)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                InstrumentWeatherStack(state = state)
                if (previewRecord == null) {
                    SaveRecordFooterButton(
                        onSaveRecord = onSaveRecord,
                        saveEnabled = state.currentAltitudeMeters != null,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    } else {
        Column(
            modifier = modifier
                .verticalScroll(scrollState)
                .padding(horizontal = AppTheme.dimens.pageHorizontal),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (previewRecord != null) {
                    HistoryPreviewBanner(
                        record = previewRecord,
                        onClose = onExitPreview,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Column(
                    modifier = heroModifier,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ElevationGaugeSection(
                        state = state,
                        frameless = true,
                        onToggleUnit = onToggleUnit,
                        onRequestLocation = locationGrantAction,
                        locationAccessPermanentlyDenied = isPermissionPermanentlyDenied,
                        dialSize = dialDp,
                    )
                }
                UnitToggleBar(
                    unit = state.unit,
                    onToggleUnit = onToggleUnit,
                    compact = true,
                )
            }

            InstrumentWeatherStack(state = state)
            if (previewRecord == null) {
                SaveRecordFooterButton(
                    onSaveRecord = onSaveRecord,
                    saveEnabled = state.currentAltitudeMeters != null,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HistoryPreviewBanner(
    record: AltitudeRecord,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeText = remember(record.recordedAt) {
        previewDateFormatter.get()?.format(Date(record.recordedAt)).orEmpty()
    }
    val label = remember(timeText, record.note) {
        listOf(timeText, record.note.trim()).filter { it.isNotBlank() }.joinToString(" · ")
    }
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = ThemeCorners(50),
        style = GlassStyle.Regular,
        containerAlpha = 0.42f,
        borderWidth = 0.dp,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                onClick = onClose,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineClose,
                    contentDescription = stringResource(android.R.string.cancel),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun InstrumentWeatherStack(state: AltitudeUiState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (state.trendPoints.size >= 2) {
            TrendBarChartSection(points = state.trendPoints, unit = state.unit)
        }

        val placeWeather = state.placeWeather
        if (placeWeather != null) {
            WeatherBoard(place = placeWeather)
        } else if (state.weatherUnavailable) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = ThemeCorners(22.dp),
                style = GlassStyle.Regular,
                containerAlpha = 0.42f,
                borderWidth = 0.dp,
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Text(
                    text = stringResource(CoreR.string.altitude_weather_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            }
        }

        val cityInfo = state.cityInfo
        if (cityInfo != null) {
            LocationInfoCard(cityInfo = cityInfo, frameless = true)
        }

        ObservationTimeBar(weather = state.weatherInfo)
    }
}

// ─── Tab 1: 历史记录 ────────────────────────────────────────────────────

@Composable
private fun HistoryTab(
    state: AltitudeUiState,
    onClearAll: () -> Unit,
    onDelete: (Long) -> Unit,
    onClick: (AltitudeRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    Column(modifier = modifier) {
        HistoryTitleBar(
            count = state.history.size,
            onClearAll = onClearAll,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(
                start = AppTheme.dimens.pageHorizontal,
                end = AppTheme.dimens.pageHorizontal,
                bottom = 16.dp,
            ),
        ) {
            altitudeHistoryItems(
                history = state.history,
                unit = state.unit,
                onDelete = onDelete,
                onClick = onClick,
            )
        }
    }
}

@Composable
private fun HistoryTitleBar(
    count: Int,
    onClearAll: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(CoreR.string.altitude_history),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (count > 0) {
            Text(
                text = stringResource(CoreR.string.altitude_history_count, count),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            GlassTextButton(
                onClick = onClearAll,
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineDeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(CoreR.string.altitude_clear_all),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

// ─── 对话框 & 弹窗 ──────────────────────────────────────────────────────

@Composable
private fun AltitudeDialogs(
    state: AltitudeUiState,
    component: AltitudeComponent,
) {
    if (state.showSaveDialog) {
        SaveNoteDialog(
            currentDisplay = state.displayAltitude,
            unit = state.unit.suffix,
            onConfirm = component::saveRecord,
            onDismiss = component::dismissSaveDialog,
        )
    }

    if (state.showClearAllDialog) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = component::dismissClearAllDialog,
            title = { Text(stringResource(CoreR.string.altitude_clear_all)) },
            text = {
                Text(
                    stringResource(
                        CoreR.string.altitude_clear_all_confirm,
                        state.history.size,
                    ),
                )
            },
            confirmButton = {
                FilledTonalButton(
                    onClick = component::clearAll,
                    colors = AppTheme.colors.filledTonalButtonColors(),
                ) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = component::dismissClearAllDialog) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (state.pendingDeleteId != null) {
        EnhancedAlertDialog(
            visible = true,
            onDismissRequest = component::dismissDeleteDialog,
            title = { Text(stringResource(CoreR.string.altitude_record_deleted)) },
            text = { Text(stringResource(CoreR.string.altitude_delete_confirm)) },
            confirmButton = {
                FilledTonalButton(
                    onClick = component::confirmDelete,
                    colors = AppTheme.colors.filledTonalButtonColors(),
                ) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = component::dismissDeleteDialog) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}
