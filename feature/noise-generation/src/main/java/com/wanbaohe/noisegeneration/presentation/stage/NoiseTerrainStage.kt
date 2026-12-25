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

package com.wanbaohe.noisegeneration.presentation.stage

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.surface.GameSurface
import com.wanbaohe.noisegeneration.presentation.screenLogic.NoiseGenerationComponent
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

internal class NoiseStageCameraState {
    var yaw: Float = NoiseTerrainProtocol.DEFAULT_YAW
    var pitch: Float = NoiseTerrainProtocol.DEFAULT_PITCH
    var zoom: Float = NoiseTerrainProtocol.DEFAULT_ZOOM

    fun reset() {
        yaw = NoiseTerrainProtocol.DEFAULT_YAW
        pitch = NoiseTerrainProtocol.DEFAULT_PITCH
        zoom = NoiseTerrainProtocol.DEFAULT_ZOOM
    }
}

@Composable
internal fun NoiseTerrainStage(
    component: NoiseGenerationComponent,
    cameraState: NoiseStageCameraState,
    resetSignal: Int,
    sound: NoiseStageSound,
    soundEnabled: Boolean,
    windEnabled: Boolean,
    topSafePx: Float,
    bottomSafePx: Float,
    onEngineUnavailable: () -> Unit,
    onStageTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val controller = remember {
        runCatching { EngineController(NoiseTerrainProtocol.GAME_ID) }.getOrNull()
    }
    val scheme = MaterialTheme.colorScheme
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnEngineUnavailable by rememberUpdatedState(onEngineUnavailable)

    var stageWidthPx by remember { mutableIntStateOf(0) }
    var stageHeightPx by remember { mutableIntStateOf(0) }

    if (controller == null) {
        LaunchedEffect(Unit) { currentOnEngineUnavailable() }
        return
    }

    val currentTopSafe by rememberUpdatedState(topSafePx)
    val currentBottomSafe by rememberUpdatedState(bottomSafePx)
    val currentScheme by rememberUpdatedState(scheme)

    LaunchedEffect(controller) {
        runCatching {
            NoiseTerrainProtocol.sendCamera(
                controller,
                cameraState.yaw,
                cameraState.pitch,
                cameraState.zoom,
            )
        }
    }

    LaunchedEffect(controller, scheme) {
        runCatching { NoiseTerrainProtocol.sendTheme(controller, scheme) }
    }

    // 视口尺寸、自动旋转或沉浸态导致的安全区变化时同步 fit 参数；C++ 按包围球自动重算取景距离。
    LaunchedEffect(controller, stageWidthPx, stageHeightPx, topSafePx, bottomSafePx) {
        if (stageWidthPx > 0 && stageHeightPx > 0) {
            val aspect = stageWidthPx.toFloat() / stageHeightPx.toFloat()
            val topFrac = (topSafePx / stageHeightPx).coerceIn(0f, 0.38f)
            val bottomFrac = (bottomSafePx / stageHeightPx).coerceIn(0f, 0.38f)
            runCatching {
                NoiseTerrainProtocol.sendViewport(controller, aspect, topFrac, bottomFrac)
            }
        }
    }

    val initialSampleDone = remember { booleanArrayOf(false) }
    LaunchedEffect(controller, component.noiseParams) {
        delay(if (initialSampleDone[0]) 145L else 40L)
        val params = component.noiseParams
        val heights = component.sampleTerrainHeights(NoiseTerrainProtocol.GRID_SIZE, params)
        initialSampleDone[0] = true
        if (heights != null && currentCoroutineContext().isActive) {
            runCatching { NoiseTerrainProtocol.sendHeights(controller, heights) }
        }
    }

    LaunchedEffect(controller, resetSignal) {
        if (resetSignal > 0) {
            cameraState.reset()
            runCatching {
                NoiseTerrainProtocol.sendCamera(
                    controller,
                    cameraState.yaw,
                    cameraState.pitch,
                    cameraState.zoom,
                )
            }
        }
    }

    LaunchedEffect(soundEnabled) {
        sound.setSoundEnabled(soundEnabled)
    }
    LaunchedEffect(windEnabled, soundEnabled) {
        sound.setWindEnabled(windEnabled && soundEnabled, component.noiseParams.frequency)
    }
    LaunchedEffect(component.noiseParams.frequency, windEnabled) {
        if (windEnabled) sound.updateWindFrequency(component.noiseParams.frequency)
    }

    DisposableEffect(controller) {
        onDispose {
            sound.setWindEnabled(false, component.noiseParams.frequency)
        }
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    runCatching { controller.setPaused(true) }
                    sound.setPaused(true)
                }
                Lifecycle.Event.ON_RESUME -> {
                    runCatching {
                        controller.setPaused(false)
                        NoiseTerrainProtocol.sendTheme(controller, currentScheme)
                        NoiseTerrainProtocol.sendCamera(
                            controller,
                            cameraState.yaw,
                            cameraState.pitch,
                            cameraState.zoom,
                        )
                        if (stageWidthPx > 0 && stageHeightPx > 0) {
                            NoiseTerrainProtocol.sendViewport(
                                controller,
                                stageWidthPx.toFloat() / stageHeightPx.toFloat(),
                                (currentTopSafe / stageHeightPx).coerceIn(0f, 0.38f),
                                (currentBottomSafe / stageHeightPx).coerceIn(0f, 0.38f),
                            )
                        }
                    }
                    sound.setPaused(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { controller.setPaused(true) }
        }
    }

    DisposableEffect(controller) {
        onDispose {
            runCatching { controller.close() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                stageWidthPx = size.width
                stageHeightPx = size.height
            },
    ) {
        GameSurface(
            controller = controller,
            modifier = Modifier.fillMaxSize(),
            onSnapshot = {},
            translucent = true,
            hapticsStrength = 0,
            handleTouchInView = false,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(controller) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (pan != Offset.Zero || zoom != 1f) {
                            cameraState.yaw -= pan.x * 0.0068f
                            cameraState.pitch = (cameraState.pitch + pan.y * 0.0052f)
                                .coerceIn(NoiseTerrainProtocol.MIN_PITCH, NoiseTerrainProtocol.MAX_PITCH)
                            if (zoom != 1f && zoom.isFinite()) {
                                cameraState.zoom = (cameraState.zoom / zoom)
                                    .coerceIn(NoiseTerrainProtocol.MIN_ZOOM, NoiseTerrainProtocol.MAX_ZOOM)
                            }
                            runCatching {
                                NoiseTerrainProtocol.sendCamera(
                                    controller,
                                    cameraState.yaw,
                                    cameraState.pitch,
                                    cameraState.zoom,
                                )
                            }
                        }
                    }
                }
                .pointerInput(controller) {
                    detectTapGestures(
                        onDoubleTap = {
                            cameraState.reset()
                            runCatching {
                                NoiseTerrainProtocol.sendCamera(
                                    controller,
                                    cameraState.yaw,
                                    cameraState.pitch,
                                    cameraState.zoom,
                                )
                            }
                        },
                        onTap = { onStageTap() },
                    )
                },
        )
    }
}
