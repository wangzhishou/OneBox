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

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.database.decision_wheel.entity.WheelHistoryEntity
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.Add
import com.t8rin.imagetoolbox.core.resources.icons.Check
import com.t8rin.imagetoolbox.core.resources.icons.ContentCopy
import com.t8rin.imagetoolbox.core.resources.icons.Edit
import com.t8rin.imagetoolbox.core.resources.icons.Refresh
import com.t8rin.imagetoolbox.core.resources.icons.line.LineArrowDropDown
import com.t8rin.imagetoolbox.core.resources.icons.line.LineChangeCircle
import com.t8rin.imagetoolbox.core.resources.icons.line.LineClose
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDecisionWheel
import com.t8rin.imagetoolbox.core.resources.icons.line.LineHistory
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMinus
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSettings
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.wanbaohe.com.color.ColorGenerator
import com.wanbaohe.core.ui.theme.DisabledAlpha
import com.wanbaohe.core.ui.utils.helper.AppToastHost
import com.wanbaohe.core.ui.widget.enhanced.EnhancedModalBottomSheet
import com.wanbaohe.core.ui.widget.glass.GlassBadge
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTextButton
import com.wanbaohe.core.ui.widget.modifier.ThemeCorners
import com.wanbaohe.core.ui.widget.other.computeWheelSectorRanges
import com.wanbaohe.core.ui.widget.other.findWheelSectorIndex
import com.wanbaohe.core.ui.widget.system.OneBoxButtonIcon
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.core.ui.widget.system.OneBoxPillButton
import com.wanbaohe.core.ui.widget.system.OnePrimaryButton
import com.wanbaohe.core.ui.widget.system.OneSecondaryButton
import com.wanbaohe.decisionwheel.R
import com.wanbaohe.decisionwheel.component.DecisionWheel
import com.wanbaohe.decisionwheel.component.DecisionWheelSpinComponent
import com.wanbaohe.decisionwheel.component.WheelOption
import com.wanbaohe.decisionwheel.component.WheelSettings
import com.wanbaohe.decisionwheel.component.WheelViewMode
import com.wanbaohe.decisionwheel.data.DecisionWheelPresetsProvider
import com.wanbaohe.engine.android.surface.GameSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private enum class PadCockpitTab { OPTIONS, WHEELS, HISTORY }

@Immutable
private data class SwitchableWheelEntry(
    val key: String,
    val title: String,
    val optionCount: Int,
    val colors: List<Color>,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val isCurrent: Boolean,
    val wheelId: String? = null,
    val template: DecisionWheelPresetsProvider.PresetDefinitionLocalized? = null,
)

@Composable
fun DecisionWheelSpinScreen(
    component: DecisionWheelSpinComponent
) {
    val uiState by component.uiState.collectAsState()
    val settings by component.settings.collectAsState()
    val history by component.history.collectAsState()

    val wheel = uiState.currentWheel
    val options = wheel?.options.orEmpty()
    val templates = remember(component) { component.templates }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val copiedMsg = stringResource(R.string.result_copied)

    // 合并已保存转盘 + 未入库预置模板（与大厅主列表 100% 完整一致）
    val allSwitchableEntries = remember(uiState.wheels, templates, wheel?.id, isDark) {
        val templateByTitle = templates.associateBy { it.title }
        val existingTitles = uiState.wheels.mapTo(HashSet()) { it.title }
        val saved = uiState.wheels.map { item ->
            val matchedTpl = templateByTitle[item.title]
            SwitchableWheelEntry(
                key = "w_${item.id}",
                title = item.title,
                optionCount = item.options.size,
                colors = item.options.map { ColorGenerator.harmonizeSectorForTheme(it.color, isDark) },
                icon = wheelPresetIconFor(matchedTpl?.id),
                isCurrent = item.id == wheel?.id,
                wheelId = item.id,
            )
        }
        val uncreated = templates
            .filterNot { it.title in existingTitles }
            .map { tpl ->
                SwitchableWheelEntry(
                    key = "t_${tpl.id}",
                    title = tpl.title,
                    optionCount = tpl.options.size,
                    colors = ColorGenerator.generateHarmoniousWheelColors(
                        baseColor = tpl.seedColor,
                        count = tpl.options.size.coerceAtLeast(2),
                        isDark = isDark
                    ),
                    icon = wheelPresetIconFor(tpl.id),
                    isCurrent = false,
                    template = tpl,
                )
            }
        saved + uncreated
    }

    var showQuickSwitch by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var inspectedIndex by remember { mutableStateOf<Int?>(null) }

    val stageController = remember(component) { component.acquireStageController() }
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    val sectorRanges = remember(options) {
        computeWheelSectorRanges(options.map { it.weight })
    }
    val removedSectorBaseColor = if (isDark) {
        colorScheme.surfaceContainerHigh
    } else {
        colorScheme.surfaceVariant
    }

    // 1. 生命周期暂停/恢复 + 退出取消旋转
    DisposableEffect(lifecycleOwner, component, reduceMotion) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    component.resumeSession()
                    component.syncPlayback(staticMode = reduceMotion, paused = false)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    component.syncPlayback(staticMode = reduceMotion, paused = true)
                    component.pauseSession()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            component.cancelSpin()
        }
    }

    // 2. 轻度重力/陀螺仪倾角监听：让 3D 金属外圈与指针投影随手持微倾自然流动
    DisposableEffect(context, lifecycleOwner, reduceMotion) {
        if (reduceMotion) return@DisposableEffect onDispose {}
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || sensor == null) return@DisposableEffect onDispose {}

        var smoothX = 0f
        var smoothY = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val nx = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
                val ny = (event.values[1] / 9.81f).coerceIn(-1f, 1f)
                smoothX += (nx - smoothX) * 0.09f
                smoothY += (ny - smoothY) * 0.09f
                component.syncTilt(smoothX * 0.72f, (smoothY - 0.5f) * 0.72f)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> sensorManager.registerListener(
                    listener,
                    sensor,
                    SensorManager.SENSOR_DELAY_UI
                )
                Lifecycle.Event.ON_PAUSE -> sensorManager.unregisterListener(listener)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorManager.unregisterListener(listener)
        }
    }

    // 3. 100% 同步当前 App 主题配色至 3D 着色器
    LaunchedEffect(colorScheme, isDark) {
        component.syncTheme(
            primary = colorScheme.primary,
            secondary = colorScheme.secondary,
            tertiary = colorScheme.tertiary,
            surface = colorScheme.surfaceContainer,
            onSurface = colorScheme.onSurface,
            isDark = isDark,
        )
    }

    // 4. 选项 / 权重 / 主题变化时异步烘焙 1024×1024 高分盘面与动态加权销钉
    LaunchedEffect(wheel?.id, options, isDark, removedSectorBaseColor) {
        inspectedIndex = null
        if (options.size >= 2) {
            component.syncDialTextureAndPegs(
                options = options,
                isDark = isDark,
                removedBaseColor = removedSectorBaseColor,
            )
        }
    }

    fun requestSpin(flingVelocityDegSec: Float = 0f) {
        if (uiState.isSpinning || uiState.activeCount < 2) return
        inspectedIndex = null
        scope.launch {
            component.syncHubPress(1f)
            delay(95L)
            component.syncHubPress(0f)
        }
        component.triggerSpin(flingVelocityDegSec)
    }

    fun copyResult(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("decision_wheel_result", text))
        AppToastHost.showToast(copiedMsg)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isSplitLayout = maxWidth >= 720.dp || (maxWidth > maxHeight * 1.10f && maxWidth >= 600.dp)
        val heroCenterX = if (isSplitLayout) 0.31f else 0.50f
        val heroCenterYFromBottom = if (isSplitLayout) 0.50f else 0.54f
        val heroScale = if (isSplitLayout) 1.00f else 0.99f

        LaunchedEffect(heroCenterX, heroCenterYFromBottom, heroScale, settings.viewMode, reduceMotion) {
            val mode = settings.viewMode
            component.syncLayout(
                heroCenterX = heroCenterX,
                heroCenterYFromBottom = heroCenterYFromBottom,
                heroScale = heroScale,
                pitchRad = mode.pitchRad,
                yawRad = 0f,
                depthFactor = mode.depthFactor,
            )
        }

        BaseScreen(
            title = stringResource(R.string.decision_wheel_title),
            onGoBack = component::goBack,
            supportGlassEffect = true,
            showNavigationBarsPadding = false,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                navigationIconContentColor = colorScheme.onSurface,
                titleContentColor = colorScheme.onSurface,
                actionIconContentColor = colorScheme.onSurface,
            ),
            actions = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassIconButton(onClick = component::toggleSound) {
                        Icon(
                            imageVector = if (settings.soundEnabled) {
                                Icons.Outlined.LineVolumeUp
                            } else {
                                Icons.Outlined.LineVolumeOff
                            },
                            contentDescription = stringResource(R.string.settings_sound),
                        )
                    }
                    if (!isSplitLayout) {
                        GlassIconButton(onClick = { showHistorySheet = true }) {
                            Icon(
                                imageVector = Icons.Outlined.LineHistory,
                                contentDescription = stringResource(R.string.history),
                            )
                        }
                    }
                    GlassIconButton(onClick = { showSettingsSheet = true }) {
                        Icon(
                            imageVector = Icons.Outlined.LineSettings,
                            contentDescription = stringResource(R.string.wheel_settings),
                        )
                    }
                }
            },
            // 全屏透明 3D 舞台直接叠加在 App 当前主题/壁纸背景之上
            background = {
                if (options.size >= 2) {
                    GameSurface(
                        controller = stageController,
                        translucent = true,
                        handleTouchInView = false,
                        onSnapshot = component::onStageSnapshot,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        ) {
            if (options.size < 2) {
                EmptyWheelNotice(
                    hasWheel = wheel != null,
                    onEdit = component::openEditor,
                )
            } else if (isSplitLayout) {
                LandscapeSplitStage(
                    uiState = uiState,
                    settings = settings,
                    history = history,
                    options = options,
                    switchableEntries = allSwitchableEntries,
                    sectorRanges = sectorRanges,
                    isDark = isDark,
                    heroCenterX = heroCenterX,
                    heroCenterYFromBottom = heroCenterYFromBottom,
                    heroScale = heroScale,
                    inspectedIndex = inspectedIndex,
                    rotationProvider = { component.rotationDeg },
                    onSpin = ::requestSpin,
                    onDragDelta = component::sendDragDelta,
                    onOrbit3D = component::orbit3D,
                    onResetPerspective = {
                        component.resetViewPerspective(heroCenterX, heroCenterYFromBottom, heroScale)
                    },
                    onTapSector = { idx ->
                        inspectedIndex = if (inspectedIndex == idx) null else idx
                        component.highlightSector(inspectedIndex)
                    },
                    onCopyResult = ::copyResult,
                    onDismissResult = component::dismissResult,
                    onRestoreAll = component::restoreRemovedOptions,
                    onOpenEditor = component::openEditor,
                    onSelectEntry = { entry ->
                        when {
                            entry.wheelId != null -> component.switchWheel(entry.wheelId)
                            entry.template != null -> component.selectTemplate(entry.template)
                        }
                    },
                    onOpenWheelList = component::openWheelList,
                    onAdjustWeight = component::adjustOptionWeight,
                    onSetOptionEnabled = component::setOptionEnabled,
                    onToggleRemoveOnSpin = component::toggleRemoveOnSpin,
                    onDeleteHistory = component::deleteHistory,
                    onCycleViewMode = component::cycleViewMode,
                )
            } else {
                PortraitStageOverlay(
                    uiState = uiState,
                    settings = settings,
                    options = options,
                    sectorRanges = sectorRanges,
                    isDark = isDark,
                    heroCenterX = heroCenterX,
                    heroCenterYFromBottom = heroCenterYFromBottom,
                    heroScale = heroScale,
                    inspectedIndex = inspectedIndex,
                    rotationProvider = { component.rotationDeg },
                    onOpenQuickSwitch = { if (allSwitchableEntries.isNotEmpty()) showQuickSwitch = true },
                    onSpin = ::requestSpin,
                    onDragDelta = component::sendDragDelta,
                    onOrbit3D = component::orbit3D,
                    onResetPerspective = {
                        component.resetViewPerspective(heroCenterX, heroCenterYFromBottom, heroScale)
                    },
                    onTapSector = { idx ->
                        inspectedIndex = if (inspectedIndex == idx) null else idx
                        component.highlightSector(inspectedIndex)
                    },
                    onCopyResult = ::copyResult,
                    onDismissResult = component::dismissResult,
                    onRestoreAll = component::restoreRemovedOptions,
                    onOpenEditor = component::openEditor,
                    onCycleViewMode = component::cycleViewMode,
                )
            }
        }
    }

    QuickSwitchWheelSheet(
        visible = showQuickSwitch,
        entries = allSwitchableEntries,
        onDismiss = { showQuickSwitch = false },
        onSelect = { entry ->
            when {
                entry.wheelId != null -> component.switchWheel(entry.wheelId)
                entry.template != null -> component.selectTemplate(entry.template)
            }
            showQuickSwitch = false
        },
        onManageAll = {
            showQuickSwitch = false
            component.openWheelList()
        }
    )

    EnhancedModalBottomSheet(
        visible = showHistorySheet,
        onDismiss = { if (!it) showHistorySheet = false },
        title = stringResource(R.string.history),
        sheetContent = {
            DecisionWheelHistoryContent(
                history = history,
                wheels = uiState.wheels,
                filterWheelId = wheel?.id,
                onFilterChange = {},
                onDeleteHistory = component::deleteHistory,
                showFilterRow = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .navigationBarsPadding(),
            )
        }
    )

    EnhancedModalBottomSheet(
        visible = showSettingsSheet,
        onDismiss = { if (!it) showSettingsSheet = false },
        title = stringResource(R.string.wheel_settings),
        sheetContent = {
            DecisionWheelSettingsContent(
                settings = settings,
                onUpdateSettings = component::updateSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = OneBoxDesignSystem.screenPadding),
            )
        }
    )
}

@Composable
private fun PortraitStageOverlay(
    uiState: com.wanbaohe.decisionwheel.component.DecisionWheelSpinUiState,
    settings: WheelSettings,
    options: List<WheelOption>,
    sectorRanges: List<com.wanbaohe.core.ui.widget.other.WheelSectorRange>,
    isDark: Boolean,
    heroCenterX: Float,
    heroCenterYFromBottom: Float,
    heroScale: Float,
    inspectedIndex: Int?,
    rotationProvider: () -> Float,
    onOpenQuickSwitch: () -> Unit,
    onSpin: (Float) -> Unit,
    onDragDelta: (Float, Boolean) -> Unit,
    onOrbit3D: (Float, Float) -> Unit,
    onResetPerspective: () -> Unit,
    onTapSector: (Int) -> Unit,
    onCopyResult: (String) -> Unit,
    onDismissResult: () -> Unit,
    onRestoreAll: () -> Unit,
    onOpenEditor: () -> Unit,
    onCycleViewMode: () -> Unit,
) {
    val wheel = uiState.currentWheel
    val colorScheme = MaterialTheme.colorScheme
    val removedCount = remember(options) { options.count { !it.enabled } }
    val totalEnabledWeight = remember(options) {
        options.asSequence().filter { it.enabled }.sumOf { it.weight.toDouble() }.toFloat()
    }
    val settledOption = uiState.settledIndex?.let { options.getOrNull(it) }

    Box(modifier = Modifier.fillMaxSize()) {
        // 3D 舞台交互手势层（盘内拨动转盘；3D/2.5D 下盘外拖动或双指拖动自由旋转视角，双击盘外复位）
        Wheel3DGestureLayer(
            enabled = !uiState.isSpinning,
            canOrbit = settings.viewMode != WheelViewMode.MODE_2D,
            heroCenterX = heroCenterX,
            heroCenterYFromBottom = heroCenterYFromBottom,
            heroScale = heroScale,
            sectorRanges = sectorRanges,
            rotationProvider = rotationProvider,
            onTapHub = { onSpin(0f) },
            onTapSector = onTapSector,
            onDragDelta = onDragDelta,
            onFlingSpin = onSpin,
            onOrbit3D = onOrbit3D,
            onResetPerspective = onResetPerspective,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = AppTheme.dimens.pageHorizontal),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // 顶部行：居中转盘切换胶囊 + 右侧单键循环 2D/2.5D/3D 切换按钮
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GlassCard(
                        onClick = onOpenQuickSwitch,
                        shape = OneBoxDesignSystem.pillShape,
                        style = GlassStyle.Regular,
                        borderWidth = 0.dp,
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = wheel?.title?.ifBlank { null } ?: stringResource(R.string.my_wheels),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 190.dp),
                            )
                            Icon(
                                imageVector = Icons.Outlined.LineArrowDropDown,
                                contentDescription = stringResource(R.string.switch_wheel),
                                modifier = Modifier.size(18.dp),
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (settings.removeOnSpin && removedCount > 0) {
                        GlassBadge(
                            containerColor = colorScheme.secondaryContainer,
                            contentColor = colorScheme.onSecondaryContainer,
                            style = GlassStyle.Regular,
                            borderWidth = 0.dp,
                        ) {
                            Text(
                                text = "${uiState.activeCount}/${options.size}",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                WheelViewModeCycleButton(
                    mode = settings.viewMode,
                    onClick = onCycleViewMode,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // 轻点某个扇区时的克制原位浮标（取代占满下半屏的 8 枚实色大药丸）
            AnimatedVisibility(
                visible = inspectedIndex != null && !uiState.showResult && !uiState.isSpinning,
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut(),
            ) {
                val opt = inspectedIndex?.let { options.getOrNull(it) }
                if (opt != null) {
                    val share = if (opt.enabled && totalEnabledWeight > 0f) {
                        ((opt.weight / totalEnabledWeight) * 100f).roundToInt()
                    } else null
                    GlassSurface(
                        shape = OneBoxDesignSystem.pillShape,
                        style = GlassStyle.Thin,
                        color = colorScheme.surfaceContainer,
                        borderWidth = 0.dp,
                        modifier = Modifier.padding(bottom = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (opt.enabled) ColorGenerator.harmonizeSectorForTheme(opt.color, isDark)
                                        else colorScheme.onSurfaceVariant
                                    )
                            )
                            Text(
                                text = buildString {
                                    append(opt.name)
                                    if (share != null) append(" · $share%")
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = colorScheme.onSurface,
                                textDecoration = if (opt.enabled) null else TextDecoration.LineThrough,
                            )
                        }
                    }
                }
            }

            // 底部原位变形浮岛：空闲控制坞 <-> 原位结果揭晓玻璃卡（绝不遮死上方 3D 转盘！）
            AnimatedContent(
                targetState = uiState.showResult && settledOption != null,
                transitionSpec = {
                    (fadeIn() + slideInVertically { it / 4 }) togetherWith
                        (fadeOut() + slideOutVertically { it / 4 })
                },
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                label = "portrait_bottom_dock",
            ) { showingResult ->
                if (showingResult && settledOption != null) {
                    InPlaceResultGlassCard(
                        option = settledOption,
                        isDark = isDark,
                        remaining = uiState.activeCount,
                        removeOnSpin = settings.removeOnSpin,
                        onCopy = { onCopyResult(settledOption.name) },
                        onDismiss = onDismissResult,
                        onSpinAgain = { onSpin(0f) },
                        onRestoreAll = {
                            onRestoreAll()
                            onDismissResult()
                        },
                    )
                } else {
                    PortraitControlDock(
                        isSpinning = uiState.isSpinning,
                        canSpin = uiState.activeCount >= 2,
                        removedCount = removedCount,
                        removeOnSpin = settings.removeOnSpin,
                        onSpin = { onSpin(0f) },
                        onOpenEditor = onOpenEditor,
                        onOpenSwitch = onOpenQuickSwitch,
                        onRestoreAll = onRestoreAll,
                    )
                }
            }
        }
    }
}

@Composable
private fun LandscapeSplitStage(
    uiState: com.wanbaohe.decisionwheel.component.DecisionWheelSpinUiState,
    settings: WheelSettings,
    history: List<WheelHistoryEntity>,
    options: List<WheelOption>,
    switchableEntries: List<SwitchableWheelEntry>,
    sectorRanges: List<com.wanbaohe.core.ui.widget.other.WheelSectorRange>,
    isDark: Boolean,
    heroCenterX: Float,
    heroCenterYFromBottom: Float,
    heroScale: Float,
    inspectedIndex: Int?,
    rotationProvider: () -> Float,
    onSpin: (Float) -> Unit,
    onDragDelta: (Float, Boolean) -> Unit,
    onOrbit3D: (Float, Float) -> Unit,
    onResetPerspective: () -> Unit,
    onTapSector: (Int) -> Unit,
    onCopyResult: (String) -> Unit,
    onDismissResult: () -> Unit,
    onRestoreAll: () -> Unit,
    onOpenEditor: () -> Unit,
    onSelectEntry: (SwitchableWheelEntry) -> Unit,
    onOpenWheelList: () -> Unit,
    onAdjustWeight: (String, Float) -> Unit,
    onSetOptionEnabled: (String, Boolean) -> Unit,
    onToggleRemoveOnSpin: () -> Unit,
    onDeleteHistory: (Long) -> Unit,
    onCycleViewMode: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val wheel = uiState.currentWheel
    val settledOption = uiState.settledIndex?.let { options.getOrNull(it) }
    var cockpitTab by remember { mutableStateOf(PadCockpitTab.OPTIONS) }

    Box(modifier = Modifier.fillMaxSize()) {
        // 全屏交互层（右侧控制舱会拦截自身区域事件，左侧自然留给 3D 转盘手势）
        Wheel3DGestureLayer(
            enabled = !uiState.isSpinning,
            canOrbit = settings.viewMode != WheelViewMode.MODE_2D,
            heroCenterX = heroCenterX,
            heroCenterYFromBottom = heroCenterYFromBottom,
            heroScale = heroScale,
            sectorRanges = sectorRanges,
            rotationProvider = rotationProvider,
            onTapHub = { onSpin(0f) },
            onTapSector = onTapSector,
            onDragDelta = onDragDelta,
            onFlingSpin = onSpin,
            onOrbit3D = onOrbit3D,
            onResetPerspective = onResetPerspective,
            modifier = Modifier.fillMaxSize(),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(
                    start = AppTheme.dimens.pageHorizontal,
                    end = AppTheme.dimens.pageHorizontal,
                    top = 4.dp,
                    bottom = 16.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 左侧开放 3D 舞台区：右上单键 2D/2.5D/3D 切换 + 底部原位结果卡
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                WheelViewModeCycleButton(
                    mode = settings.viewMode,
                    onClick = onCycleViewMode,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp),
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.showResult && settledOption != null,
                    enter = fadeIn() + slideInVertically { it / 3 },
                    exit = fadeOut() + slideOutVertically { it / 3 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = 420.dp)
                        .fillMaxWidth(),
                ) {
                    if (settledOption != null) {
                        InPlaceResultGlassCard(
                            option = settledOption,
                            isDark = isDark,
                            remaining = uiState.activeCount,
                            removeOnSpin = settings.removeOnSpin,
                            onCopy = { onCopyResult(settledOption.name) },
                            onDismiss = onDismissResult,
                            onSpinAgain = { onSpin(0f) },
                            onRestoreAll = {
                                onRestoreAll()
                                onDismissResult()
                            },
                        )
                    }
                }
            }

            // 右侧通透玻璃协同控制舱（Pad 横屏零跳转体验）
            GlassSurface(
                style = GlassStyle.Regular,
                shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
                color = colorScheme.surfaceContainer,
                borderWidth = 0.dp,
                modifier = Modifier
                    .width(376.dp)
                    .fillMaxHeight(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = wheel?.title?.ifBlank { null } ?: stringResource(R.string.my_wheels),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.options_count, options.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlassIconButton(onClick = onOpenEditor) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = stringResource(R.string.edit_options),
                                )
                            }
                            OnePrimaryButton(
                                text = stringResource(R.string.start),
                                leadingIcon = Icons.Outlined.LinePlay,
                                enabled = !uiState.isSpinning && uiState.activeCount >= 2,
                                onClick = { onSpin(0f) },
                            )
                        }
                    }

                    GlassSegmentedButtonRow(
                        options = PadCockpitTab.entries,
                        selectedOption = cockpitTab,
                        onOptionSelected = { cockpitTab = it },
                        modifier = Modifier.fillMaxWidth(),
                        rowBorderWidth = 0.dp,
                        buttonBorderWidth = 0.dp,
                        label = { tab ->
                            Text(
                                text = when (tab) {
                                    PadCockpitTab.OPTIONS -> stringResource(R.string.options_list)
                                    PadCockpitTab.WHEELS -> stringResource(R.string.my_wheels)
                                    PadCockpitTab.HISTORY -> stringResource(R.string.history)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )

                    when (cockpitTab) {
                        PadCockpitTab.OPTIONS -> {
                            PadLiveOptionsPanel(
                                options = options,
                                highlightedIndex = uiState.settledIndex ?: inspectedIndex,
                                isDark = isDark,
                                removeOnSpin = settings.removeOnSpin,
                                activeCount = uiState.activeCount,
                                onAdjustWeight = onAdjustWeight,
                                onSetOptionEnabled = onSetOptionEnabled,
                                onToggleRemoveOnSpin = onToggleRemoveOnSpin,
                                onRestoreAll = onRestoreAll,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                        }

                        PadCockpitTab.WHEELS -> {
                            PadWheelListPanel(
                                entries = switchableEntries,
                                onSelect = onSelectEntry,
                                onManageAll = onOpenWheelList,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                        }

                        PadCockpitTab.HISTORY -> {
                            DecisionWheelHistoryContent(
                                history = history,
                                wheels = uiState.wheels,
                                filterWheelId = wheel?.id,
                                onFilterChange = {},
                                onDeleteHistory = onDeleteHistory,
                                showFilterRow = false,
                                contentPadding = PaddingValues(vertical = 4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PadLiveOptionsPanel(
    options: List<WheelOption>,
    highlightedIndex: Int?,
    isDark: Boolean,
    removeOnSpin: Boolean,
    activeCount: Int,
    onAdjustWeight: (String, Float) -> Unit,
    onSetOptionEnabled: (String, Boolean) -> Unit,
    onToggleRemoveOnSpin: () -> Unit,
    onRestoreAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val totalEnabledWeight = remember(options) {
        options.asSequence().filter { it.enabled }.sumOf { it.weight.toDouble() }.toFloat()
    }
    val removedCount = remember(options) { options.count { !it.enabled } }
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    val listState = rememberLazyListState()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LazyColumn(
            state = listState,
            cacheWindow = cacheWindow,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(
                items = options,
                key = { _, opt -> opt.id },
                contentType = { _, _ -> "pad_option" }
            ) { index, opt ->
                val isHighlighted = highlightedIndex == index
                val share = if (opt.enabled && totalEnabledWeight > 0f) {
                    ((opt.weight / totalEnabledWeight) * 100f).roundToInt()
                } else null
                val dotColor = if (opt.enabled) {
                    ColorGenerator.harmonizeSectorForTheme(opt.color, isDark)
                } else {
                    colorScheme.onSurfaceVariant
                }

                GlassSurface(
                    shape = OneBoxDesignSystem.listRowShape,
                    style = if (isHighlighted) GlassStyle.Medium else GlassStyle.Thin,
                    color = if (isHighlighted) colorScheme.primaryContainer else colorScheme.surfaceContainer,
                    borderWidth = 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = opt.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                                color = if (isHighlighted) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                textDecoration = if (opt.enabled) null else TextDecoration.LineThrough,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (share != null) {
                                Text(
                                    text = "$share%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isHighlighted) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (!opt.enabled) {
                            GlassTextButton(
                                onClick = { onSetOptionEnabled(opt.id, true) },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.restore_all_action),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        } else {
                            // 实时调权：点一下左侧 3D 盘面与金属销钉同步重算
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .alpha(if (opt.weight > 0.5f) 1f else DisabledAlpha)
                                        .clickable(
                                            enabled = opt.weight > 0.5f,
                                            role = Role.Button,
                                            onClick = { onAdjustWeight(opt.id, -0.5f) },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LineMinus,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = if (isHighlighted) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = opt.weight.trimWeight(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isHighlighted) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    modifier = Modifier.widthIn(min = 24.dp),
                                    textAlign = TextAlign.Center,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .alpha(if (opt.weight < 10f) 1f else DisabledAlpha)
                                        .clickable(
                                            enabled = opt.weight < 10f,
                                            role = Role.Button,
                                            onClick = { onAdjustWeight(opt.id, 0.5f) },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = if (isHighlighted) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 底部规则快捷条：抽后移除 + 一键恢复
        GlassSurface(
            shape = OneBoxDesignSystem.listRowShape,
            style = GlassStyle.Thin,
            color = colorScheme.surfaceContainer,
            borderWidth = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_remove_on_spin),
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.onSurface,
                    )
                    if (removeOnSpin && removedCount > 0) {
                        Text(
                            text = stringResource(R.string.remaining_options, activeCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (removeOnSpin && removedCount > 0) {
                    GlassTextButton(
                        onClick = onRestoreAll,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.restore_all_action),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                GlassSwitch(
                    checked = removeOnSpin,
                    onCheckedChange = { onToggleRemoveOnSpin() },
                    colors = AppTheme.colors.switchColors(),
                )
            }
        }
    }
}

@Composable
private fun PadWheelListPanel(
    entries: List<SwitchableWheelEntry>,
    onSelect: (SwitchableWheelEntry) -> Unit,
    onManageAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.5f, behindFraction = 0.3f) }
    val listState = rememberLazyListState()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LazyColumn(
            state = listState,
            cacheWindow = cacheWindow,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(
                items = entries,
                key = { _, item -> item.key },
                contentType = { _, _ -> "pad_wheel" }
            ) { _, item ->
                val isCurrent = item.isCurrent
                GlassCard(
                    onClick = { onSelect(item) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = OneBoxDesignSystem.listRowShape,
                    style = if (isCurrent) GlassStyle.Medium else GlassStyle.Thin,
                    borderWidth = 0.dp,
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCurrent) colorScheme.primaryContainer else colorScheme.surfaceContainer
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PrecisionMiniWheelPreview(
                            colors = item.colors,
                            size = 38.dp,
                            centerIcon = item.icon,
                            centerBgColor = colorScheme.surfaceContainerHigh,
                            centerIconTint = colorScheme.onSurface,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isCurrent) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.options_count, item.optionCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrent) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        OneSecondaryButton(
            text = stringResource(R.string.hub_manage_wheels),
            onClick = onManageAll,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PortraitControlDock(
    isSpinning: Boolean,
    canSpin: Boolean,
    removedCount: Int,
    removeOnSpin: Boolean,
    onSpin: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenSwitch: () -> Unit,
    onRestoreAll: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    GlassSurface(
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        style = GlassStyle.Regular,
        color = colorScheme.surfaceContainer,
        borderWidth = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!canSpin && removeOnSpin && removedCount > 0) {
                Text(
                    text = stringResource(R.string.not_enough_active_options),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(onClick = onOpenSwitch) {
                    Icon(
                        imageVector = Icons.Outlined.LineChangeCircle,
                        contentDescription = stringResource(R.string.switch_wheel),
                    )
                }

                OneSecondaryButton(
                    text = stringResource(R.string.edit_options),
                    leadingIcon = Icons.Outlined.Edit,
                    onClick = onOpenEditor,
                    modifier = Modifier.weight(1f),
                )

                if (!canSpin && removeOnSpin && removedCount > 0) {
                    OnePrimaryButton(
                        text = stringResource(R.string.restore_all_action),
                        leadingIcon = Icons.Outlined.Refresh,
                        onClick = onRestoreAll,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    OnePrimaryButton(
                        text = stringResource(R.string.start),
                        leadingIcon = Icons.Outlined.LinePlay,
                        enabled = !isSpinning && canSpin,
                        onClick = onSpin,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun InPlaceResultGlassCard(
    option: WheelOption,
    isDark: Boolean,
    remaining: Int,
    removeOnSpin: Boolean,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
    onSpinAgain: () -> Unit,
    onRestoreAll: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val harmonized = remember(option.color, isDark) {
        ColorGenerator.harmonizeSectorForTheme(option.color, isDark)
    }
    val needsRestore = removeOnSpin && remaining < 2

    GlassSurface(
        shape = ThemeCorners(OneBoxDesignSystem.largeRadius),
        style = GlassStyle.Medium,
        color = colorScheme.surfaceContainer,
        borderWidth = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(harmonized)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.result_is),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = option.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (removeOnSpin) {
                        Text(
                            text = if (needsRestore) {
                                stringResource(
                                    if (remaining == 0) R.string.all_options_drawn
                                    else R.string.not_enough_active_options
                                )
                            } else {
                                stringResource(R.string.remaining_options, remaining)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
                GlassIconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.copy_result),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OneSecondaryButton(
                    text = stringResource(R.string.close),
                    leadingIcon = Icons.Outlined.LineClose,
                    onClick = onDismiss,
                )
                OneBoxPillButton(
                    text = stringResource(
                        if (needsRestore) R.string.restore_all_action
                        else R.string.spin_again_action
                    ),
                    onClick = if (needsRestore) onRestoreAll else onSpinAgain,
                    containerColor = colorScheme.primaryContainer,
                    contentColor = colorScheme.onPrimaryContainer,
                    leadingIcon = {
                        OneBoxButtonIcon(
                            imageVector = Icons.Outlined.Refresh,
                            tint = colorScheme.onPrimaryContainer,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun Wheel3DGestureLayer(
    enabled: Boolean,
    canOrbit: Boolean,
    heroCenterX: Float,
    heroCenterYFromBottom: Float,
    heroScale: Float,
    sectorRanges: List<com.wanbaohe.core.ui.widget.other.WheelSectorRange>,
    rotationProvider: () -> Float,
    onTapHub: () -> Unit,
    onTapSector: (Int) -> Unit,
    onDragDelta: (Float, Boolean) -> Unit,
    onFlingSpin: (Float) -> Unit,
    onOrbit3D: (Float, Float) -> Unit,
    onResetPerspective: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestEnabled by rememberUpdatedState(enabled)
    val latestCanOrbit by rememberUpdatedState(canOrbit)
    val latestRanges by rememberUpdatedState(sectorRanges)
    val latestOnTapHub by rememberUpdatedState(onTapHub)
    val latestOnTapSector by rememberUpdatedState(onTapSector)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnFlingSpin by rememberUpdatedState(onFlingSpin)
    val latestOnOrbit3D by rememberUpdatedState(onOrbit3D)
    val latestOnResetPerspective by rememberUpdatedState(onResetPerspective)

    SoundEffectOnInteraction(enabled = false) {
        Box(
            modifier = modifier
                .pointerInput(heroCenterX, heroCenterYFromBottom, heroScale) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            if (!latestCanOrbit) return@detectTapGestures
                            val cx = size.width * heroCenterX
                            val cy = size.height * (1f - heroCenterYFromBottom)
                            val wheelRadius = min(size.width, size.height) * 0.485f * heroScale
                            val dx = tap.x - cx
                            val dy = tap.y - cy
                            if (sqrt(dx * dx + dy * dy) > wheelRadius * 0.30f) {
                                latestOnResetPerspective()
                            }
                        },
                        onTap = { tap ->
                            if (!latestEnabled) return@detectTapGestures
                            val cx = size.width * heroCenterX
                            val cy = size.height * (1f - heroCenterYFromBottom)
                            val wheelRadius = min(size.width, size.height) * 0.485f * heroScale
                            val dx = tap.x - cx
                            val dy = tap.y - cy
                            val dist = sqrt(dx * dx + dy * dy)
                            if (dist <= wheelRadius * 0.24f) {
                                latestOnTapHub()
                                return@detectTapGestures
                            }
                            if (dist <= wheelRadius * 1.02f && latestRanges.isNotEmpty()) {
                                var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                if (deg < 0f) deg += 360f
                                val adjusted = (deg + 90f - (rotationProvider() % 360f) + 360f) % 360f
                                val idx = findWheelSectorIndex(latestRanges, adjusted)
                                if (idx >= 0) latestOnTapSector(idx)
                            }
                        }
                    )
                }
                // 双指任意区域拖拽自由旋转 3D/2.5D 视角（即使旋转中也支持实时检视！）
                .pointerInput(heroCenterX, heroCenterYFromBottom, heroScale) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val activeCount = event.changes.count { it.pressed }
                            if (activeCount >= 2 && latestCanOrbit) {
                                val pan = event.calculatePan()
                                if (pan != Offset.Zero) {
                                    event.changes.forEach { it.consume() }
                                    val w = size.width.coerceAtLeast(1).toFloat()
                                    val h = size.height.coerceAtLeast(1).toFloat()
                                    latestOnOrbit3D(
                                        -(pan.x / w) * 2.6f,
                                        (pan.y / h) * 2.2f,
                                    )
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                // 单指手势：盘内拨动转盘，3D/2.5D 下盘外拖动平滑旋转视角
                .pointerInput(heroCenterX, heroCenterYFromBottom, heroScale) {
                    var lastAngle: Float? = null
                    var lastTime = 0L
                    var velocity = 0f
                    var isOrbitDrag = false

                    fun angleOf(pt: Offset): Float {
                        val cx = size.width * heroCenterX
                        val cy = size.height * (1f - heroCenterYFromBottom)
                        return Math.toDegrees(atan2((pt.y - cy).toDouble(), (pt.x - cx).toDouble())).toFloat()
                    }

                    detectDragGestures(
                        onDragStart = { start ->
                            val cx = size.width * heroCenterX
                            val cy = size.height * (1f - heroCenterYFromBottom)
                            val wheelRadius = min(size.width, size.height) * 0.485f * heroScale
                            val dist = sqrt((start.x - cx) * (start.x - cx) + (start.y - cy) * (start.y - cy))
                            // 盘外起手（或在旋转中）直接进入 3D 视角手势旋转；盘内起手则拨动转盘
                            isOrbitDrag = latestCanOrbit && (dist > wheelRadius * 0.96f || !latestEnabled)
                            if (!isOrbitDrag && latestEnabled) {
                                lastAngle = angleOf(start)
                                lastTime = System.currentTimeMillis()
                                velocity = 0f
                            } else {
                                lastAngle = null
                            }
                        },
                        onDragEnd = {
                            if (!isOrbitDrag && latestEnabled) {
                                latestOnDragDelta(0f, false)
                                if (abs(velocity) > 220f) {
                                    latestOnFlingSpin(velocity)
                                }
                            }
                            lastAngle = null
                            isOrbitDrag = false
                        },
                        onDragCancel = {
                            if (!isOrbitDrag) latestOnDragDelta(0f, false)
                            lastAngle = null
                            isOrbitDrag = false
                        },
                        onDrag = { change, dragAmount ->
                            if (isOrbitDrag) {
                                change.consume()
                                val w = size.width.coerceAtLeast(1).toFloat()
                                val h = size.height.coerceAtLeast(1).toFloat()
                                latestOnOrbit3D(
                                    -(dragAmount.x / w) * 2.6f,
                                    (dragAmount.y / h) * 2.2f,
                                )
                                return@detectDragGestures
                            }
                            if (!latestEnabled) return@detectDragGestures
                            change.consume()
                            val angle = angleOf(change.position)
                            val prev = lastAngle
                            if (prev != null) {
                                var delta = angle - prev
                                if (delta > 180f) delta -= 360f
                                if (delta < -180f) delta += 360f

                                val now = System.currentTimeMillis()
                                val dt = (now - lastTime).coerceAtLeast(1L)
                                velocity = velocity * 0.6f + (delta / dt) * 1000f * 0.4f
                                lastTime = now
                                latestOnDragDelta(delta, true)
                            }
                            lastAngle = angle
                        }
                    )
                }
        )
    }
}

@Composable
private fun EmptyWheelNotice(
    hasWheel: Boolean,
    onEdit: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(AppTheme.dimens.pageHorizontal),
        contentAlignment = Alignment.Center,
    ) {
        GlassCard(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            shape = OneBoxDesignSystem.sectionCardShape,
            style = OneBoxDesignSystem.sectionGlassStyle,
            borderWidth = 0.dp,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(
                        if (!hasWheel) R.string.no_wheels
                        else R.string.delete_option_min_two_tip
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (hasWheel) {
                    OnePrimaryButton(
                        text = stringResource(R.string.edit_options),
                        leadingIcon = Icons.Outlined.Edit,
                        onClick = onEdit,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSwitchWheelSheet(
    visible: Boolean,
    entries: List<SwitchableWheelEntry>,
    onDismiss: () -> Unit,
    onSelect: (SwitchableWheelEntry) -> Unit,
    onManageAll: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    EnhancedModalBottomSheet(
        visible = visible,
        onDismiss = { if (!it) onDismiss() },
        title = stringResource(R.string.switch_wheel),
        confirmButton = {
            GlassTextButton(onClick = onManageAll) {
                Text(stringResource(R.string.hub_manage_wheels))
            }
        },
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = OneBoxDesignSystem.screenPadding, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                entries.forEach { item ->
                    val isCurrent = item.isCurrent
                    GlassCard(
                        onClick = { onSelect(item) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = OneBoxDesignSystem.listRowShape,
                        style = if (isCurrent) GlassStyle.Medium else OneBoxDesignSystem.sectionGlassStyle,
                        borderWidth = 0.dp,
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isCurrent) colorScheme.primaryContainer
                            else colorScheme.surfaceContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PrecisionMiniWheelPreview(
                                colors = item.colors,
                                size = 40.dp,
                                centerIcon = item.icon,
                                centerBgColor = colorScheme.surfaceContainerHigh,
                                centerIconTint = colorScheme.onSurface,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isCurrent) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.options_count, item.optionCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isCurrent) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant
                                )
                            }
                            if (isCurrent) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}

/**
 * 右侧单键循环切换按钮：轻点一次依次在 2D -> 2.5D -> 3D 间平滑切换。
 */
@Composable
private fun WheelViewModeCycleButton(
    mode: WheelViewMode,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    GlassCard(
        onClick = onClick,
        shape = OneBoxDesignSystem.pillShape,
        style = GlassStyle.Regular,
        borderWidth = 0.dp,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (mode == WheelViewMode.MODE_2D) {
                colorScheme.surfaceContainer
            } else {
                colorScheme.primaryContainer
            }
        ),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 52.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = mode.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (mode == WheelViewMode.MODE_2D) {
                    colorScheme.onSurface
                } else {
                    colorScheme.onPrimaryContainer
                },
                maxLines = 1,
            )
        }
    }
}

private fun Float.trimWeight(): String =
    if (this % 1f == 0f) toInt().toString() else String.format(Locale.US, "%.1f", this)
