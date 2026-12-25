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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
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
    var distance: Float = NoiseTerrainProtocol.DEFAULT_DISTANCE

    fun reset() {
        yaw = NoiseTerrainProtocol.DEFAULT_YAW
        pitch = NoiseTerrainProtocol.DEFAULT_PITCH
        distance = NoiseTerrainProtocol.DEFAULT_DISTANCE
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

    if (controller == null) {
        LaunchedEffect(Unit) { currentOnEngineUnavailable() }
        return
    }

    LaunchedEffect(controller) {
        runCatching {
            NoiseTerrainProtocol.sendCamera(
                controller,
                cameraState.yaw,
                cameraState.pitch,
                cameraState.distance,
            )
        }
    }

    LaunchedEffect(controller, scheme) {
        runCatching { NoiseTerrainProtocol.sendTheme(controller, scheme) }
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
                    cameraState.distance,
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
            runCatching { sound.setWindEnabled(false, component.noiseParams.frequency) }
        }
    }

    DisposableEffect(lifecycleOwner, controller, scheme) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    runCatching { controller.setPaused(true) }
                    sound.setPaused(true)
                }
                Lifecycle.Event.ON_RESUME -> {
                    runCatching {
                        controller.setPaused(false)
                        NoiseTerrainProtocol.sendTheme(controller, scheme)
                        NoiseTerrainProtocol.sendCamera(
                            controller,
                            cameraState.yaw,
                            cameraState.pitch,
                            cameraState.distance,
                        )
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

    Box(modifier = modifier.fillMaxSize()) {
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
                            if (zoom != 1f) {
                                cameraState.distance = (cameraState.distance / zoom)
                                    .coerceIn(NoiseTerrainProtocol.MIN_DISTANCE, NoiseTerrainProtocol.MAX_DISTANCE)
                            }
                            runCatching {
                                NoiseTerrainProtocol.sendCamera(
                                    controller,
                                    cameraState.yaw,
                                    cameraState.pitch,
                                    cameraState.distance,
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
                                    cameraState.distance,
                                )
                            }
                        },
                        onTap = { onStageTap() },
                    )
                },
        )
    }
}
