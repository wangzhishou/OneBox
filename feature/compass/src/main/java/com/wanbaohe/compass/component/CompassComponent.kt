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

package com.wanbaohe.compass.component

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.hardware.SensorManager
import android.location.LocationManager
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.compass.data.sensor.CompassSensorSource
import com.wanbaohe.compass.ui.CompassDialTextureBaker
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.EngineSnapshot
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** 低通滤波平滑系数（用于低频文本读数防抖，3D 盘面由 C++ 120Hz 弹簧阻尼物理驱动） */
private const val LOW_PASS_ALPHA = 0.14f

private const val CMD_SET_MODE = 256
private const val CMD_SENSOR_POSE = 257
private const val CMD_ORBIT_DELTA = 258
private const val CMD_SET_THEME = 259
private const val CMD_UPLOAD_TEXTURE = 260
private const val CMD_RESET_CAMERA = 261
private const val CMD_ORBIT_RELEASE = 262
private const val CMD_SET_AUDIO_ENABLED = 263
private const val CMD_SET_FRAMING = 264

/**
 * 指南针 / 罗盘 UI 状态（低频快照，供 Compose 重组）
 */
@Immutable
data class CompassUiState(
    /** 取整后的方位角（度，0~359，0=正北，顺时针增大） */
    val degrees: Int = 0,
    /** 8 方位索引（0=北 … 7=西北，顺时针每 45° 一格） */
    val directionIndex: Int = 0,
    /** 当前表盘模式：0 = 罗经盘，1 = 经典指南针 */
    val selectedMode: Int = 0,
    /** 是否开启机械棘轮轻响 */
    val audioEnabled: Boolean = true,
    /** 设备是否具备旋转向量传感器 */
    val isSensorAvailable: Boolean = true,
    /** 传感器精度是否不可靠（需要校准） */
    val needsCalibration: Boolean = false,
    /** 磁偏角（度，东偏为正）；无位置授权或无缓存位置时为 null */
    val declination: Float? = null,
)

/**
 * 3D 指南针 & 罗盘主 Component
 *
 * 协调原生 OpenGL ES 3.0 引擎 (`compass_3d`)、三维姿态传感器与低频 Compose HUD。
 */
class CompassComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    private val dispatchersHolder: DispatchersHolder,
    private val sensorSource: CompassSensorSource,
    @ApplicationContext private val context: Context,
) : BaseComponent(dispatchersHolder, componentContext) {

    val engineController: EngineController = EngineController("compass_3d")

    private val _uiState = MutableStateFlow(
        CompassUiState(
            isSensorAvailable = sensorSource.isAvailable,
            declination = resolveDeclination(),
        )
    )
    val uiState = _uiState.asStateFlow()

    /** 高频平滑方位角（[0,360)），保留用于兼容或辅助读取 */
    private val _heading = MutableStateFlow(0f)
    val heading = _heading.asStateFlow()

    private var smoothedDegrees: Float = 0f

    init {
        if (sensorSource.isAvailable) {
            sensorSource.bearingFlow()
                .onEach { reading ->
                    // 原始高频三维姿态直达 C++ 120Hz 阻尼引擎
                    sendSensorPoseToNative(reading.degrees, reading.pitchRad, reading.rollRad)

                    val smoothed = lowPassFilter(reading.degrees, smoothedDegrees)
                    smoothedDegrees = smoothed
                    _heading.value = smoothed

                    val rounded = smoothed.roundToInt() % 360
                    val direction = toDirectionIndex(smoothed)
                    val calibrating = reading.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE

                    val current = _uiState.value
                    if (current.degrees != rounded ||
                        current.directionIndex != direction ||
                        current.needsCalibration != calibrating
                    ) {
                        _uiState.value = current.copy(
                            degrees = rounded,
                            directionIndex = direction,
                            needsCalibration = calibrating,
                        )
                    }
                }
                .catch { /* 传感器异常：保持现有状态，不崩溃 */ }
                .launchIn(componentScope)
        }

        lifecycle.doOnDestroy {
            engineController.close()
        }
    }

    fun setPaused(paused: Boolean) {
        engineController.setPaused(paused)
    }

    fun selectMode(mode: Int) {
        val clamped = mode.coerceIn(0, 1)
        if (_uiState.value.selectedMode == clamped) return
        _uiState.update { it.copy(selectedMode = clamped) }
        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(clamped)
        engineController.dispatchPayload(CMD_SET_MODE, buf.array())
    }

    fun toggleAudio() {
        val next = !_uiState.value.audioEnabled
        _uiState.update { it.copy(audioEnabled = next) }
        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(if (next) 1 else 0)
        engineController.dispatchPayload(CMD_SET_AUDIO_ENABLED, buf.array())
    }

    fun orbit3D(deltaYaw: Float, deltaPitch: Float, zoomFactor: Float) {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(deltaYaw)
            .putFloat(deltaPitch)
            .putFloat(zoomFactor)
        engineController.dispatchPayload(CMD_ORBIT_DELTA, buf.array())
    }

    fun releaseOrbit() {
        engineController.dispatchPayload(CMD_ORBIT_RELEASE, ByteArray(0))
    }

    fun resetCamera() {
        engineController.dispatchPayload(CMD_RESET_CAMERA, ByteArray(0))
    }

    fun updateFraming(
        safeScaleX: Float,
        safeScaleY: Float,
        safeOffsetX: Float,
        safeOffsetY: Float,
    ) {
        val buf = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(safeScaleX)
            .putFloat(safeScaleY)
            .putFloat(safeOffsetX)
            .putFloat(safeOffsetY)
        engineController.dispatchPayload(CMD_SET_FRAMING, buf.array())
    }

    fun syncThemeAndBakeTextures(
        palette: CompassDialTextureBaker.PaletteSnapshot,
        directionLabels: List<String>,
    ) {
        engineController.dispatchPayload(CMD_SET_THEME, palette.toNativeThemePayload())
        componentScope.launch {
            val luopanBytes = withContext(dispatchersHolder.defaultDispatcher) {
                CompassDialTextureBaker.bakeLuopanPayload(palette)
            }
            engineController.dispatchPayload(CMD_UPLOAD_TEXTURE, luopanBytes)

            val classicBytes = withContext(dispatchersHolder.defaultDispatcher) {
                CompassDialTextureBaker.bakeClassicPayload(palette, directionLabels)
            }
            engineController.dispatchPayload(CMD_UPLOAD_TEXTURE, classicBytes)
        }
    }

    fun updateSnapshot(@Suppress("UNUSED_PARAMETER") snapshot: EngineSnapshot) = Unit

    // ─── 私有工具 ─────────────────────────────────────────────────────────

    private fun sendSensorPoseToNative(azimuthDeg: Float, pitchRad: Float, rollRad: Float) {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(azimuthDeg)
            .putFloat(pitchRad)
            .putFloat(rollRad)
        engineController.dispatchPayload(CMD_SENSOR_POSE, buf.array())
    }

    @SuppressLint("MissingPermission")
    private fun resolveDeclination(): Float? {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return null

        return try {
            val locationManager =
                context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val location = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: return null
            GeomagneticField(
                location.latitude.toFloat(),
                location.longitude.toFloat(),
                location.altitude.toFloat(),
                System.currentTimeMillis()
            ).declination
        } catch (e: SecurityException) {
            null
        }
    }

    private fun lowPassFilter(newDeg: Float, prevDeg: Float): Float {
        var delta = newDeg - prevDeg
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        val result = prevDeg + LOW_PASS_ALPHA * delta
        return ((result % 360f) + 360f) % 360f
    }

    private fun toDirectionIndex(deg: Float): Int =
        ((deg + 22.5f) / 45f).toInt() % 8

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit,
        ): CompassComponent
    }
}
