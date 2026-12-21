package com.wanbaohe.constellation.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class SkyAttitude(
    val forwardX: Float,
    val forwardY: Float,
    val forwardZ: Float,
    val upX: Float,
    val upY: Float,
    val upZ: Float,
)

/**
 * 免摄像头陀螺仪寻星传感器源：
 * 读取 RotationVector（回退 GameRotationVector），将手机背部朝向映射为 3D 天球视线向量与上方向，
 * 无需相机权限且低功耗。
 */
@Singleton
class SkyGyroSensorSource @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val sensorManager: SensorManager?
        get() = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    fun isAvailable(): Boolean {
        val manager = sensorManager ?: return false
        return manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null ||
            manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null
    }

    fun observeAttitude(): Flow<SkyAttitude> = callbackFlow {
        val manager = sensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: manager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        if (manager == null || sensor == null) {
            close()
            return@callbackFlow
        }

        val rotMatrix = FloatArray(9)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                // Android 设备坐标系（世界坐标 X=东, Y=北, Z=天顶）：
                // 手机屏幕背面视线 = 设备 -Z 轴 -> 矩阵第 3 列取反
                // 手机顶部朝向 = 设备 +Y 轴 -> 矩阵第 2 列
                // 映射到 C++ 天球坐标（X=东, Y=天顶, Z=-北）：
                val worldBackX = -rotMatrix[2]
                val worldBackY = -rotMatrix[5]
                val worldBackZ = -rotMatrix[8]

                val worldTopX = rotMatrix[1]
                val worldTopY = rotMatrix[4]
                val worldTopZ = rotMatrix[7]

                trySend(
                    SkyAttitude(
                        forwardX = worldBackX,
                        forwardY = worldBackZ,
                        forwardZ = -worldBackY,
                        upX = worldTopX,
                        upY = worldTopZ,
                        upZ = -worldTopY,
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        awaitClose { manager.unregisterListener(listener) }
    }
}
