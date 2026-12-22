package com.wanbaohe.chinesezodiac.data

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

/**
 * 轻量级设备倾斜视差传感器流（用于让 3D 萌兽雕塑随握持微倾产生高级玉石光影与立体视差）。
 */
@Singleton
class ZodiacTiltSensorSource @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gravitySensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    fun tiltFlow(): Flow<Pair<Float, Float>> = callbackFlow {
        val manager = sensorManager
        val sensor = gravitySensor
        if (manager == null || sensor == null) {
            close()
            return@callbackFlow
        }
        var smoothX = 0f
        var smoothY = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = (event.values.getOrNull(0) ?: 0f) / 9.81f
                val gy = ((event.values.getOrNull(1) ?: 0f) - 5.2f) / 9.81f
                val targetX = (-gx).coerceIn(-1f, 1f)
                val targetY = gy.coerceIn(-1f, 1f)
                smoothX += (targetX - smoothX) * 0.16f
                smoothY += (targetY - smoothY) * 0.16f
                trySend(smoothX to smoothY)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        awaitClose { manager.unregisterListener(listener) }
    }
}
