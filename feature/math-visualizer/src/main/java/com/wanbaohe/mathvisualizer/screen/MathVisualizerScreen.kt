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

package com.wanbaohe.mathvisualizer.screen

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.shifenmiao.common.ui.rememberImmersiveModeState
import com.shifenmiao.theme.AppTheme
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineAddCircleOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineDeleteOutline
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandLess
import com.t8rin.imagetoolbox.core.resources.icons.line.LineExpandMore
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineGridOn
import com.t8rin.imagetoolbox.core.resources.icons.line.LineMarkupLayers
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePause
import com.t8rin.imagetoolbox.core.resources.icons.line.LinePlay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineReplay
import com.t8rin.imagetoolbox.core.resources.icons.line.LineRotateRight
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSave
import com.t8rin.imagetoolbox.core.resources.icons.line.LineSingleEdit
import com.wanbaohe.core.ui.widget.glass.GlassCustomSlider
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.glass.GlassSegmentedButtonRow
import com.wanbaohe.core.ui.widget.glass.GlassStyle
import com.wanbaohe.core.ui.widget.glass.GlassSurface
import com.wanbaohe.core.ui.widget.glass.GlassSwitch
import com.wanbaohe.core.ui.widget.glass.GlassTonalButton
import com.wanbaohe.core.ui.widget.system.OneBoxDesignSystem
import com.wanbaohe.engine.android.surface.GameSurface
import com.wanbaohe.mathvisualizer.R
import com.wanbaohe.mathvisualizer.component.MathVisualizerComponent
import com.wanbaohe.mathvisualizer.model.MathCategory
import com.wanbaohe.mathvisualizer.model.MathThemeColors
import com.wanbaohe.mathvisualizer.model.MathVisualizerPage
import com.wanbaohe.mathvisualizer.model.MathVisualizerUiState
import com.wanbaohe.mathvisualizer.model.SurfaceRenderStyle
import com.wanbaohe.mathvisualizer.ui.AxisOverlay
import com.wanbaohe.mathvisualizer.ui.FormulaEditorSheet
import java.util.Locale
import kotlin.math.abs

/**
 * 函数可视化模块路由入口（收敛在模块内的双屏切换：瀑布流引导页 <-> 全屏 2D/3D 交互舞台）
 */
@Composable
fun MathVisualizerScreen(
    component: MathVisualizerComponent,
) {
    val state by component.uiState.collectAsState()
    val motionScheme = MaterialTheme.motionScheme

    AnimatedContent(
        targetState = state.currentPage,
        transitionSpec = {
            val enteringStage = targetState == MathVisualizerPage.STAGE
            val spatialSpec = motionScheme.defaultSpatialSpec<Float>()
            val enterEffects = motionScheme.defaultEffectsSpec<Float>()
            val exitEffects = motionScheme.fastEffectsSpec<Float>()
            if (enteringStage) {
                // Screen 1 -> Screen 2：纵深放大平滑飞入全屏舞台
                (fadeIn(enterEffects) + scaleIn(initialScale = 0.90f, animationSpec = spatialSpec)) togetherWith
                    (fadeOut(exitEffects) + scaleOut(targetScale = 1.05f, animationSpec = spatialSpec))
            } else {
                // Screen 2 -> Screen 1：平滑缩回瀑布流引导页
                (fadeIn(enterEffects) + scaleIn(initialScale = 1.05f, animationSpec = spatialSpec)) togetherWith
                    (fadeOut(exitEffects) + scaleOut(targetScale = 0.90f, animationSpec = spatialSpec))
            } using SizeTransform(clip = false)
        },
        label = "math_visualizer_page",
    ) { page ->
        when (page) {
            MathVisualizerPage.GALLERY -> {
                MathGalleryScreen(
                    activePresetId = state.activePresetId,
                    filter = state.galleryFilter,
                    onFilterChange = component::setGalleryFilter,
                    onSelectPreset = component::openPresetInStage,
                    onOpenStageDirect = component::openStageDirect,
                    onGoBack = component.onGoBack,
                )
            }

            MathVisualizerPage.STAGE -> {
                MathStageScreen(
                    component = component,
                    state = state,
                    onBackToGallery = component::backToGallery,
                )
            }
        }
    }
}

/**
 * Screen 2：函数可视化全屏舞台（100% 全屏 C++ GLES3 舞台 + 动态跟随系统主题色 + 液态玻璃浮层）
 */
@Composable
private fun MathStageScreen(
    component: MathVisualizerComponent,
    state: MathVisualizerUiState,
    onBackToGallery: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f
    val immersiveState = rememberImmersiveModeState()

    var renderView by remember { mutableStateOf<View?>(null) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }

    // 返回键优先级：先收起展开面板 -> 再退出全屏沉浸 -> 最后退回瀑布流引导页
    BackHandler {
        when {
            state.panelExpanded -> component.setPanelExpanded(false)
            immersiveState.isImmersive -> immersiveState.exitImmersive()
            else -> onBackToGallery()
        }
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

    // 实时跟随系统主题颜色与深浅色模式同步到 C++ 着色器
    // 深色模式下 M3 primary/secondary/tertiary 偏浅灰亮色，保持原色相适度提纯饱和度以呈现更通透的 3D 极光层次
    LaunchedEffect(colorScheme, isDark) {
        val bgColor = if (isDark) colorScheme.surfaceContainerLowest else colorScheme.surfaceContainerLow
        val surfaceColor = if (isDark) colorScheme.surfaceContainer else colorScheme.surfaceContainerHigh
        val gridColor = colorScheme.onSurfaceVariant
        val axisColor = colorScheme.onSurface
        val primaryPlot = if (isDark) vividThemeColor(colorScheme.primary) else colorScheme.primary
        val secondaryPlot = if (isDark) vividThemeColor(colorScheme.secondary) else colorScheme.secondary
        val tertiaryPlot = if (isDark) vividThemeColor(colorScheme.tertiary) else colorScheme.tertiary
        val fourthCurve = lerp(primaryPlot, colorScheme.error, 0.48f)
        component.updateTheme(
            MathThemeColors(
                bgColor = bgColor.toArgb(),
                surfaceColor = surfaceColor.toArgb(),
                primaryColor = primaryPlot.toArgb(),
                secondaryColor = secondaryPlot.toArgb(),
                tertiaryColor = tertiaryPlot.toArgb(),
                gridColor = gridColor.toArgb(),
                axisColor = axisColor.toArgb(),
                curveColors = intArrayOf(
                    primaryPlot.toArgb(),
                    tertiaryPlot.toArgb(),
                    secondaryPlot.toArgb(),
                    fourthCurve.toArgb(),
                ),
                isDark = isDark,
            )
        )
    }

    val curvePalette = remember(colorScheme) {
        listOf(
            colorScheme.primary,
            colorScheme.tertiary,
            colorScheme.secondary,
            lerp(colorScheme.primary, colorScheme.error, 0.52f),
        )
    }

    BaseScreen(
        title = stringResource(R.string.math_visualizer_title),
        onGoBack = onBackToGallery,
        showNavigationBarsPadding = false,
        isBackHandler = false,
        immersiveModeState = immersiveState,
        colors = topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = colorScheme.onSurface,
            navigationIconContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
        actions = {
            GlassIconButton(
                onClick = component::resetCamera,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineReplay,
                    contentDescription = stringResource(R.string.math_reset_view),
                )
            }
            GlassIconButton(
                onClick = { component.exportSnapshot(renderView) },
            ) {
                Icon(
                    imageVector = Icons.Outlined.LineSave,
                    contentDescription = stringResource(R.string.math_export_image),
                )
            }
        },
        background = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        stageSize = size
                        component.updateViewport(size.width, size.height)
                    },
            ) {
                GameSurface(
                    controller = component.engineController,
                    modifier = Modifier.fillMaxSize(),
                    onSnapshot = component::updateSnapshot,
                    translucent = true,
                    handleTouchInView = false,
                    onViewReady = { view -> renderView = view },
                )

                AxisOverlay(
                    overlay = state.axisOverlay,
                    showAxes = state.showAxes,
                    modifier = Modifier.fillMaxSize(),
                )

                // 全屏多指手势舞台层（单指旋转/平移、双指缩放平移、单击沉浸、双击复位）
                StageGestureLayer(
                    is3D = state.category != MathCategory.PLANE_CURVE,
                    stageSize = stageSize,
                    onOrbit = component::orbit3D,
                    onPanZoom = component::panZoom,
                    onSingleTap = {
                        if (state.panelExpanded) {
                            component.setPanelExpanded(false)
                        } else {
                            immersiveState.toggle()
                        }
                    },
                    onDoubleTap = component::resetCamera,
                )
            }
        },
        foreground = {
            // 顶部悬浮维度分段选择器
            AnimatedVisibility(
                visible = !immersiveState.isImmersive,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp, start = AppTheme.dimens.pageHorizontal, end = AppTheme.dimens.pageHorizontal),
            ) {
                GlassSegmentedButtonRow(
                    options = MathCategory.entries,
                    selectedOption = state.category,
                    onOptionSelected = component::selectCategory,
                    modifier = Modifier.fillMaxWidth(),
                    rowStyle = GlassStyle.Thin,
                    selectedStyle = GlassStyle.Medium,
                    rowBorderWidth = 0.dp,
                    buttonBorderWidth = 0.dp,
                    label = { cat ->
                        val labelRes = when (cat) {
                            MathCategory.PLANE_CURVE -> R.string.math_tab_plane
                            MathCategory.SPACE_CURVE -> R.string.math_tab_space_curve
                            MathCategory.SPACE_SURFACE -> R.string.math_tab_space_surface
                        }
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }

            // 底部悬浮可折叠液态玻璃控制舱
            AnimatedVisibility(
                visible = !immersiveState.isImmersive,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = AppTheme.dimens.pageHorizontal, vertical = 12.dp),
            ) {
                FloatingMathControlDock(
                    state = state,
                    curvePalette = curvePalette,
                    onToggleExpand = component::togglePanelExpanded,
                    onOpenFormulaEditor = { component.openFormulaEditor(it) },
                    onTogglePlaneFn = component::togglePlaneFunction,
                    onRemovePlaneFn = component::removePlaneFunction,
                    onParamAChange = component::setParamA,
                    onParamBChange = component::setParamB,
                    onToggleAnimate = component::toggleAnimateParam,
                    onCycleSurfaceStyle = component::cycleSurfaceStyle,
                    onToggleGrid = component::toggleGrid,
                    onToggleAutoRotate = component::toggleAutoRotate,
                )
            }
        },
    )

    val editingPlane = remember(state.editingPlaneId, state.planeFunctions) {
        state.editingPlaneId?.let { id -> state.planeFunctions.firstOrNull { it.id == id } }
    }
    FormulaEditorSheet(
        visible = state.showFormulaSheet,
        category = state.category,
        editingPlane = editingPlane,
        currentSpaceCurve = state.spaceCurve,
        currentSpaceSurface = state.spaceSurface,
        onDismiss = component::closeFormulaEditor,
        onSavePlane = component::savePlaneFunction,
        onSaveSpaceCurve = component::saveSpaceCurve,
        onSaveSpaceSurface = component::saveSpaceSurface,
    )
}

@Composable
private fun StageGestureLayer(
    is3D: Boolean,
    stageSize: IntSize,
    onOrbit: (Float, Float) -> Unit,
    onPanZoom: (Float, Float, Float, Float, Float) -> Unit,
    onSingleTap: () -> Unit,
    onDoubleTap: () -> Unit,
) {
    val latestIs3D by rememberUpdatedState(is3D)
    val latestSize by rememberUpdatedState(stageSize)
    val latestOrbit by rememberUpdatedState(onOrbit)
    val latestPanZoom by rememberUpdatedState(onPanZoom)
    val latestSingleTap by rememberUpdatedState(onSingleTap)
    val latestDoubleTap by rememberUpdatedState(onDoubleTap)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var lastTapTime = 0L
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val downTime = System.currentTimeMillis()
                    var totalMove = 0f
                    var multiTouch = false

                    do {
                        val event = awaitPointerEvent()
                        val activePointers = event.changes.filter { it.pressed }
                        val pointerCount = activePointers.size
                        val w = latestSize.width.coerceAtLeast(1).toFloat()
                        val h = latestSize.height.coerceAtLeast(1).toFloat()

                        if (pointerCount >= 2) {
                            multiTouch = true
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (abs(zoom - 1f) > 1e-4f || pan.getDistance() > 0.5f) {
                                latestPanZoom(
                                    pan.x / w,
                                    pan.y / h,
                                    zoom,
                                    (centroid.x / w).coerceIn(0f, 1f),
                                    (centroid.y / h).coerceIn(0f, 1f),
                                )
                            }
                            event.changes.forEach { it.consume() }
                        } else if (pointerCount == 1 && !multiTouch) {
                            val pan = event.calculatePan()
                            totalMove += pan.getDistance()
                            if (totalMove > 6f && pan.getDistance() > 0.1f) {
                                if (latestIs3D) {
                                    latestOrbit(-pan.x / w * 4.4f, pan.y / h * 3.8f)
                                } else {
                                    latestPanZoom(pan.x / w, pan.y / h, 1f, 0.5f, 0.5f)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    val upTime = System.currentTimeMillis()
                    if (!multiTouch && totalMove < 12f && (upTime - downTime) < 260L) {
                        if (upTime - lastTapTime < 280L) {
                            lastTapTime = 0L
                            latestDoubleTap()
                        } else {
                            lastTapTime = upTime
                            latestSingleTap()
                        }
                    }
                    firstDown.consume()
                }
            },
    )
}

@Composable
private fun FloatingMathControlDock(
    state: MathVisualizerUiState,
    curvePalette: List<Color>,
    onToggleExpand: () -> Unit,
    onOpenFormulaEditor: (String?) -> Unit,
    onTogglePlaneFn: (String) -> Unit,
    onRemovePlaneFn: (String) -> Unit,
    onParamAChange: (Float) -> Unit,
    onParamBChange: (Float) -> Unit,
    onToggleAnimate: () -> Unit,
    onCycleSurfaceStyle: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleAutoRotate: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val is3D = state.category != MathCategory.PLANE_CURVE

    val summaryFormula = remember(state.category, state.planeFunctions, state.spaceCurve, state.spaceSurface) {
        when (state.category) {
            MathCategory.PLANE_CURVE -> state.planeFunctions
                .filter { it.enabled }
                .joinToString("  |  ") { it.displayFormula() }
                .ifEmpty { "—" }
            MathCategory.SPACE_CURVE -> state.spaceCurve?.displayFormula()?.replace('\n', ' ') ?: "—"
            MathCategory.SPACE_SURFACE -> state.spaceSurface?.displayFormula()?.replace('\n', ' ') ?: "—"
        }
    }

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        style = GlassStyle.Thin,
        shape = RoundedCornerShape(26.dp),
        color = colorScheme.surfaceContainer,
        borderWidth = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 顶部信息行：当前函数名称 + 公式摘要 + 展开按钮
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (state.activeNameRes != 0) stringResource(state.activeNameRes) else (state.customTitle ?: ""),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (state.compileErrorMask != 0) {
                            Text(
                                text = stringResource(R.string.math_formula_error),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.error,
                            )
                        }
                    }
                    Text(
                        text = summaryFormula,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Icon(
                    imageVector = if (state.panelExpanded) Icons.Outlined.LineExpandMore else Icons.Outlined.LineExpandLess,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(OneBoxDesignSystem.chevronSize),
                )
            }

            // 动态参数滑块 a（带一键动画播放）
            if (state.hasParamA) {
                ParamSliderRow(
                    name = "a",
                    value = state.paramA,
                    range = state.paramAMin..state.paramAMax,
                    onValueChange = onParamAChange,
                    animatePlaying = state.animateParam,
                    onToggleAnimate = onToggleAnimate,
                )
            }

            // 展开区：参数 b + 多函数开关列表 + 添加/编辑按钮
            AnimatedVisibility(
                visible = state.panelExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.hasParamB) {
                        ParamSliderRow(
                            name = "b",
                            value = state.paramB,
                            range = state.paramBMin..state.paramBMax,
                            onValueChange = onParamBChange,
                            animatePlaying = null,
                            onToggleAnimate = null,
                        )
                    }

                    if (state.category == MathCategory.PLANE_CURVE) {
                        state.planeFunctions.forEach { fn ->
                            val dotColor = curvePalette[fn.colorIndex % curvePalette.size]
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                style = GlassStyle.Regular,
                                shape = RoundedCornerShape(14.dp),
                                color = colorScheme.surfaceContainerHigh,
                                borderWidth = 0.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenFormulaEditor(fn.id) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                    Text(
                                        text = fn.displayFormula(),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (state.planeFunctions.size > 1) {
                                        GlassIconButton(
                                            onClick = { onRemovePlaneFn(fn.id) },
                                            showBackground = false,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.LineDeleteOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    GlassSwitch(
                                        checked = fn.enabled,
                                        onCheckedChange = { onTogglePlaneFn(fn.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 底部快捷工具行（去掉重复示例入口，仅保留公式编辑 / 材质 / 旋转 / 网格）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val compactPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                GlassTonalButton(
                    onClick = { onOpenFormulaEditor(null) },
                    borderWidth = 0.dp,
                    contentPadding = compactPadding,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (state.category == MathCategory.PLANE_CURVE) {
                            Icons.Outlined.LineAddCircleOutline
                        } else {
                            Icons.Outlined.LineSingleEdit
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(
                            if (state.category == MathCategory.PLANE_CURVE) {
                                R.string.math_add_function
                            } else {
                                R.string.math_edit_formula
                            }
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                if (state.category == MathCategory.SPACE_SURFACE) {
                    val styleLabelRes = when (state.surfaceStyle) {
                        SurfaceRenderStyle.AURORA -> R.string.math_style_aurora
                        SurfaceRenderStyle.HOLOGRAM -> R.string.math_style_hologram
                        SurfaceRenderStyle.WIREFRAME -> R.string.math_style_wireframe
                    }
                    GlassTonalButton(
                        onClick = onCycleSurfaceStyle,
                        borderWidth = 0.dp,
                        contentPadding = compactPadding,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineMarkupLayers,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(styleLabelRes),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                if (is3D) {
                    GlassIconButton(
                        onClick = onToggleAutoRotate,
                        style = if (state.autoRotate) GlassStyle.Medium else GlassStyle.Thin,
                        glassBorderWidth = 0.dp,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LineRotateRight,
                            contentDescription = stringResource(R.string.math_auto_rotate),
                            tint = if (state.autoRotate) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                GlassIconButton(
                    onClick = onToggleGrid,
                    style = if (state.showGrid) GlassStyle.Medium else GlassStyle.Thin,
                    glassBorderWidth = 0.dp,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = if (state.showGrid) Icons.Outlined.LineGridOn else Icons.Outlined.LineGridOff,
                        contentDescription = stringResource(R.string.math_toggle_grid),
                        tint = if (state.showGrid) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ParamSliderRow(
    name: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    animatePlaying: Boolean?,
    onToggleAnimate: (() -> Unit)?,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (animatePlaying != null && onToggleAnimate != null) {
            GlassIconButton(
                onClick = onToggleAnimate,
                style = if (animatePlaying) GlassStyle.Medium else GlassStyle.Thin,
                glassBorderWidth = 0.dp,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = if (animatePlaying) Icons.Outlined.LinePause else Icons.Outlined.LinePlay,
                    contentDescription = stringResource(R.string.math_animate_param),
                    tint = if (animatePlaying) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Text(
            text = "$name = ${String.format(Locale.US, "%.2f", value)}",
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
            color = colorScheme.onSurface,
            modifier = Modifier.width(68.dp),
            maxLines = 1,
        )

        GlassCustomSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            glassBorderWidth = 0.dp,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * 保持系统主题色原色相不变，在深色 3D 光照与 Bloom 管线下适度提纯饱和度并避免过曝发白。
 */
private fun vividThemeColor(color: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[1] = (hsv[1] * 1.45f + 0.22f).coerceIn(0.42f, 0.92f)
    hsv[2] = hsv[2].coerceIn(0.62f, 0.88f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}
