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
 * You should have received a copy of the Apache License,
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.wanbaohe.diceroller.component

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Immutable
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.t8rin.imagetoolbox.core.domain.coroutines.DispatchersHolder
import com.wanbaohe.core.ui.utils.BaseComponent
import com.wanbaohe.diceroller.data.DiceHistoryStorage
import com.wanbaohe.engine.android.EngineController
import com.wanbaohe.engine.android.EngineSnapshot
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/** 摇晃检测的合力加速度阈值（m/s²），值越小越灵敏 */
private const val SHAKE_THRESHOLD = 15.5f

/** 摇晃防抖冷却时间（ms），避免一次摇晃触发多次 */
private const val SHAKE_COOLDOWN_MS = 850L

private const val CMD_DICE_SET_COUNT = 256
private const val CMD_DICE_ROLL = 257
private const val CMD_DICE_THEME = 258
private const val CMD_DICE_VIEWPORT = 259

@Immutable
data class DiceThemeColors(
    val tableColor: Int,
    val accentColor: Int,
    val bodyColor: Int,
    val pipColor: Int,
    val redPipColor: Int,
    val isDark: Boolean,
)

/**
 * 投骰子业务逻辑组件（一期：原生 3D D6 刚体物理引擎驱动）
 *
 * 职责：
 * 1. 持有 [EngineController]（`"dice"` 原生插件）并同步数量、主题色与物理抛掷指令
 * 2. 注册加速度传感器，摇晃手机时将真实加速度矢量作为 3D 冲量注入物理引擎
 * 3. 接收 C++ 物理引擎停稳后的真实点数快照，写入 MMKV 历史并更新 [uiState]
 */
class DiceRollerComponent @AssistedInject internal constructor(
    @Assisted componentContext: ComponentContext,
    @Assisted val onGoBack: () -> Unit,
    @ApplicationContext private val context: Context,
    dispatchersHolder: DispatchersHolder,
) : BaseComponent(dispatchersHolder, componentContext) {

    val engineController = EngineController("dice")

    private val initialCount = DiceHistoryStorage.loadDiceCount()
        .coerceIn(1, DiceRollerUiState.MAX_DICE)

    private val _uiState = MutableStateFlow(
        DiceRollerUiState(
            diceType = DiceType.D6,
            diceCount = initialCount,
            history = DiceHistoryStorage.loadHistory(),
        )
    )
    val uiState = _uiState.asStateFlow()

    private var lastRecordedGeneration = 0

    // ─── 传感器 ──────────────────────────────────────────────────────────────

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var lastShakeMs = 0L

    private val shakeListener = object : SensorEventListener {
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

        override fun onSensorChanged(event: SensorEvent) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val force = sqrt((x * x + y * y + z * z).toDouble()).toFloat()
            val now = System.currentTimeMillis()
            if (force > SHAKE_THRESHOLD && now - lastShakeMs > SHAKE_COOLDOWN_MS) {
                lastShakeMs = now
                rollWithImpulse(
                    vx = (-x * 0.65f).coerceIn(-9f, 9f),
                    vy = (force * 0.48f).coerceIn(5.5f, 10.5f),
                    vz = (y * 0.45f).coerceIn(-8f, 8f),
                )
            }
        }
    }

    init {
        dispatchCount(initialCount)
        accelerometer?.let {
            sensorManager.registerListener(
                shakeListener, it, SensorManager.SENSOR_DELAY_GAME
            )
        }
        componentContext.lifecycle.doOnDestroy {
            sensorManager.unregisterListener(shakeListener)
            engineController.close()
        }
    }

    // ─── 引擎桥接 ─────────────────────────────────────────────────────────────

    fun setPaused(paused: Boolean) {
        engineController.setPaused(paused)
    }

    fun updateViewport(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        val aspect = width.toFloat() / height.toFloat()
        val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(aspect)
        }.array()
        engineController.dispatch(CMD_DICE_VIEWPORT, payload)
    }

    fun updateTheme(theme: DiceThemeColors) {
        val payload = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(theme.tableColor)
            putInt(theme.accentColor)
            putInt(theme.bodyColor)
            putInt(theme.pipColor)
            putInt(theme.redPipColor)
            putFloat(if (theme.isDark) 1f else 0f)
        }.array()
        engineController.dispatch(CMD_DICE_THEME, payload)
    }

    fun updateSnapshot(snapshot: EngineSnapshot) {
        val generation = snapshot.integers[0]
        val isRolling = snapshot.integers[1] != 0
        val count = snapshot.integers[2].coerceIn(1, DiceRollerUiState.MAX_DICE)

        if (generation > lastRecordedGeneration && !isRolling) {
            lastRecordedGeneration = generation
            val results = List(count) { idx ->
                val value = snapshot.integers[4 + idx].coerceIn(1, 6)
                DiceResult(DiceType.D6, value)
            }
            DiceHistoryStorage.appendRecord(RollRecord(dice = results))
            _uiState.update { state ->
                state.copy(
                    isRolling = false,
                    currentRoll = results,
                    history = DiceHistoryStorage.loadHistory(),
                )
            }
            return
        }

        if (_uiState.value.isRolling != isRolling) {
            _uiState.update { it.copy(isRolling = isRolling) }
        }
    }

    // ─── 公开交互接口 ─────────────────────────────────────────────────────────

    /** 按钮触发标准 3D 抛掷 */
    fun roll() {
        engineController.dispatch(CMD_DICE_ROLL)
    }

    /** 带真实 3D 加速度冲量的抛掷 */
    private fun rollWithImpulse(vx: Float, vy: Float, vz: Float) {
        val payload = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(vx)
            putFloat(vy)
            putFloat(vz)
        }.array()
        engineController.dispatch(CMD_DICE_ROLL, payload)
    }

    /** 切换骰子类型（一期默认 D6，保留接口兼容二期扩展） */
    fun setDiceType(type: DiceType) {
        DiceHistoryStorage.saveDiceType(DiceType.D6)
        _uiState.update { it.copy(diceType = DiceType.D6) }
    }

    /** 调整骰子数量（1-[DiceRollerUiState.MAX_DICE]），自动持久化并同步 3D 舞台 */
    fun setDiceCount(count: Int) {
        val clamped = count.coerceIn(1, DiceRollerUiState.MAX_DICE)
        DiceHistoryStorage.saveDiceCount(clamped)
        dispatchCount(clamped)
        _uiState.update { it.copy(diceCount = clamped, currentRoll = emptyList()) }
    }

    private fun dispatchCount(count: Int) {
        val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(count)
        }.array()
        engineController.dispatch(CMD_DICE_SET_COUNT, payload)
    }

    /** 展开/收起历史面板 */
    fun toggleHistory() {
        _uiState.update { it.copy(showHistory = !it.showHistory) }
    }

    /** 清空历史记录 */
    fun clearHistory() {
        DiceHistoryStorage.clearHistory()
        _uiState.update { it.copy(history = emptyList()) }
    }

    @AssistedFactory
    interface Factory {
        operator fun invoke(
            componentContext: ComponentContext,
            onGoBack: () -> Unit
        ): DiceRollerComponent
    }
}
