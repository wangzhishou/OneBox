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

package com.wanbaohe.compass.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults.topAppBarColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shifenmiao.common.ui.BaseScreen
import com.t8rin.imagetoolbox.core.resources.Icons
import com.t8rin.imagetoolbox.core.resources.icons.line.LineCompass
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeOff
import com.t8rin.imagetoolbox.core.resources.icons.line.LineVolumeUp
import com.t8rin.imagetoolbox.core.resources.icons.line.LineWarning
import com.wanbaohe.compass.component.CompassComponent
import com.wanbaohe.compass.component.CompassUiState
import com.wanbaohe.compass.ui.CompassDialTextureBaker
import com.wanbaohe.compass.ui.luopan.MOUNTAINS
import com.wanbaohe.compass.ui.luopan.mountainDirectionIndex
import com.wanbaohe.compass.ui.luopan.mountainIndex
import com.wanbaohe.compass.ui.luopan.seatFacing
import com.wanbaohe.core.ui.widget.glass.GlassCard
import com.wanbaohe.core.ui.widget.glass.GlassIconButton
import com.wanbaohe.core.ui.widget.navigation.BottomNavItem
import com.wanbaohe.core.ui.widget.navigation.BottomNavigationBar
import com.wanbaohe.engine.android.surface.GameSurface
import java.util.Locale
import kotlin.math.abs
import com.shifenmiao.core.R as CoreR

/**
 * 3D 电子罗盘 & 传统风水罗盘主屏幕
 *
 * 单 `GameSurface` 透明背景贯穿全屏，切换“罗经盘 / 指南针”在 C++ 3D 场景内直接做翻转形变，
 * 避免多 Surface 切换闪烁；支持单指拖拽检视 3D 厚度、双指缩放、双击复位，松手自动回弹。
 */
@Composable
fun CompassScreen(component: CompassComponent) {
    val state by component.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val colorScheme = MaterialTheme.colorScheme
    val palette = remember(colorScheme) {
        CompassDialTextureBaker.PaletteSnapshot.fromColorScheme(colorScheme)
    }

    val directionNames = listOf(
        stringResource(CoreR.string.compass_dir_n),
        stringResource(CoreR.string.compass_dir_ne),
        stringResource(CoreR.string.compass_dir_e),
        stringResource(CoreR.string.compass_dir_se),
        stringResource(CoreR.string.compass_dir_s),
        stringResource(CoreR.string.compass_dir_sw),
        stringResource(CoreR.string.compass_dir_w),
        stringResource(CoreR.string.compass_dir_nw),
    )

    // 主题或语言变更时离线烘焙 1024×1024 高分盘面并上传至 C++ 渲染器
    LaunchedEffect(palette, directionNames) {
        component.syncThemeAndBakeTextures(palette, directionNames)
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

    BaseScreen(
        title = stringResource(CoreR.string.compass),
        onGoBack = component.onGoBack,
        showNavigationBarsPadding = false,
        colors = topAppBarColors().copy(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = colorScheme.onSurface,
            navigationIconContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurface,
        ),
        actions = {
            if (state.isSensorAvailable) {
                GlassIconButton(onClick = component::toggleAudio) {
                    Icon(
                        imageVector = if (state.audioEnabled) Icons.Outlined.LineVolumeUp else Icons.Outlined.LineVolumeOff,
                        contentDescription = stringResource(
                            if (state.audioEnabled) CoreR.string.compass_audio_mute
                            else CoreR.string.compass_audio_unmute
                        ),
                        tint = colorScheme.onSurface,
                    )
                }
            }
        },
        background = {
            if (state.isSensorAvailable) {
                Box(modifier = Modifier.fillMaxSize()) {
                    GameSurface(
                        controller = component.engineController,
                        modifier = Modifier.fillMaxSize(),
                        onSnapshot = component::updateSnapshot,
                        translucent = true,
                        handleTouchInView = false,
                    )

                    Compass3DGestureLayer(
                        onOrbit = component::orbit3D,
                        onRelease = component::releaseOrbit,
                        onDoubleTap = component::resetCamera,
                    )
                }
            }
        },
        foreground = {
            if (!state.isSensorAvailable) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SensorUnavailableCard(modifier = Modifier.fillMaxWidth())
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isLandscape = maxWidth > maxHeight
                    LaunchedEffect(isLandscape) {
                        if (isLandscape) {
                            component.updateFraming(0.62f, 0.78f, -0.26f, -0.04f)
                        } else {
                            component.updateFraming(0.90f, 0.56f, 0.0f, 0.06f)
                        }
                    }

                    val tabItems = listOf(
                        BottomNavItem(
                            id = "0",
                            label = stringResource(CoreR.string.compass_tab_luopan),
                            icon = Icons.Outlined.LineCompass,
                        ),
                        BottomNavItem(
                            id = "1",
                            label = stringResource(CoreR.string.compass_tab_compass),
                            icon = Icons.Outlined.LineCompass,
                        ),
                    )

                    // 顶部校准提示横幅
                    AnimatedVisibility(
                        visible = state.needsCalibration,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 64.dp, start = 16.dp, end = 16.dp),
                    ) {
                        CalibrationBanner(modifier = Modifier.fillMaxWidth())
                    }

                    if (isLandscape) {
                        // 横屏右侧自适应信息栏 + 切换栏，避免遮挡左侧盘面
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(240.dp)
                                .padding(end = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AnimatedContent(
                                targetState = state.selectedMode,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "compass_info_panel_landscape",
                                modifier = Modifier.fillMaxWidth(),
                            ) { mode ->
                                if (mode == 0) {
                                    LuopanInfoBar(
                                        uiState = state,
                                        directionNames = directionNames,
                                        compact = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    ClassicHeadingCard(
                                        degrees = state.degrees,
                                        directionName = directionNames[state.directionIndex.coerceIn(directionNames.indices)],
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            BottomNavigationBar(
                                items = tabItems,
                                selectedItemId = state.selectedMode.toString(),
                                onItemClick = { item ->
                                    item.id.toIntOrNull()?.let(component::selectMode)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        // 竖屏底部悬浮信息卡 + 表盘切换栏
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AnimatedContent(
                                targetState = state.selectedMode,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "compass_info_panel",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) { mode ->
                                if (mode == 0) {
                                    LuopanInfoBar(
                                        uiState = state,
                                        directionNames = directionNames,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    ClassicHeadingCard(
                                        degrees = state.degrees,
                                        directionName = directionNames[state.directionIndex.coerceIn(directionNames.indices)],
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            BottomNavigationBar(
                                items = tabItems,
                                selectedItemId = state.selectedMode.toString(),
                                onItemClick = { item ->
                                    item.id.toIntOrNull()?.let(component::selectMode)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun Compass3DGestureLayer(
    onOrbit: (Float, Float, Float) -> Unit,
    onRelease: () -> Unit,
    onDoubleTap: () -> Unit,
) {
    val latestOrbit by rememberUpdatedState(onOrbit)
    val latestRelease by rememberUpdatedState(onRelease)
    val latestDoubleTap by rememberUpdatedState(onDoubleTap)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var lastTapMs = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalMove = 0f
                    var multiTouch = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 2) multiTouch = true
                        val pan = event.calculatePan()
                        val zoom = event.calculateZoom()
                        totalMove += abs(pan.x) + abs(pan.y)
                        if (abs(pan.x) > 0.3f || abs(pan.y) > 0.3f || abs(zoom - 1f) > 0.002f) {
                            latestOrbit(
                                pan.x * 0.0065f,
                                -pan.y * 0.0048f,
                                if (multiTouch) zoom else 1f,
                            )
                            event.changes.forEach { it.consume() }
                        }
                        if (pressed == 0) break
                    }
                    latestRelease()
                    if (!multiTouch && totalMove < 18f) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapMs < 290L) {
                            lastTapMs = 0L
                            latestDoubleTap()
                        } else {
                            lastTapMs = now
                        }
                    }
                    down.consume()
                }
            },
    )
}

@Composable
private fun ClassicHeadingCard(
    degrees: Int,
    directionName: String,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "$degrees°",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFeatureSettings = "tnum",
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = directionName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun LuopanInfoBar(
    uiState: CompassUiState,
    directionNames: List<String>,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val mountainIdx = mountainIndex(uiState.degrees)
    val directionValue = buildString {
        append(MOUNTAINS[mountainIdx])
        append('(')
        append(directionNames[mountainDirectionIndex(mountainIdx)])
        append(") ")
        append(uiState.degrees)
        append('°')
    }
    val (sitting, facing) = seatFacing(uiState.degrees)
    val declinationValue = uiState.declination
        ?.let { String.format(Locale.US, "%.1f°", it) }
        ?: "--"

    val normalColor = MaterialTheme.colorScheme.onSurface
    val calibrationColor = if (uiState.needsCalibration) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val calibrationText = stringResource(
        if (uiState.needsCalibration) CoreR.string.compass_not_calibrated
        else CoreR.string.compass_calibrated
    )

    GlassCard(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = MaterialTheme.shapes.large,
    ) {
        if (compact) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    InfoCell(
                        label = stringResource(CoreR.string.compass_info_direction),
                        value = directionValue,
                        valueColor = normalColor,
                        modifier = Modifier.weight(1f),
                    )
                    InfoCell(
                        label = stringResource(CoreR.string.compass_info_seat),
                        value = "${sitting}山${facing}向",
                        valueColor = normalColor,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    InfoCell(
                        label = stringResource(CoreR.string.compass_info_declination),
                        value = declinationValue,
                        valueColor = normalColor,
                        modifier = Modifier.weight(1f),
                    )
                    InfoCell(
                        label = stringResource(CoreR.string.compass_info_calibration),
                        value = calibrationText,
                        valueColor = calibrationColor,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfoCell(
                    label = stringResource(CoreR.string.compass_info_direction),
                    value = directionValue,
                    valueColor = normalColor,
                    modifier = Modifier.weight(1f),
                )
                InfoCell(
                    label = stringResource(CoreR.string.compass_info_seat),
                    value = "${sitting}山${facing}向",
                    valueColor = normalColor,
                    modifier = Modifier.weight(1f),
                )
                InfoCell(
                    label = stringResource(CoreR.string.compass_info_declination),
                    value = declinationValue,
                    valueColor = normalColor,
                    modifier = Modifier.weight(1f),
                )
                InfoCell(
                    label = stringResource(CoreR.string.compass_info_calibration),
                    value = calibrationText,
                    valueColor = calibrationColor,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun InfoCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFeatureSettings = "tnum",
            ),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = valueColor,
        )
    }
}

@Composable
private fun CalibrationBanner(modifier: Modifier = Modifier) {
    GlassCard(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineWarning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(CoreR.string.compass_calibrate),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
private fun SensorUnavailableCard(modifier: Modifier = Modifier) {
    GlassCard(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.LineCompass,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(CoreR.string.compass_unavailable),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
