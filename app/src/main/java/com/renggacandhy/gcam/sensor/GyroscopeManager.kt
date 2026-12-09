package com.renggacandhy.gcam.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.atan2

class GyroscopeManager(context: Context) {
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gyro = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accelerometer = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var lastTimestamp = 0L
    private var roll = 0f
    private var accelRoll = 0f

    var onRollChanged: ((Float) -> Unit)? = null

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> {
                    accelRoll = Math.toDegrees(
                        atan2(event.values[0].toDouble(), event.values[1].toDouble())
                    ).toFloat()
                }
                Sensor.TYPE_GYROSCOPE -> {
                    if (lastTimestamp != 0L) {
                        val dt = (event.timestamp - lastTimestamp) * 1e-9f
                        if (dt in 0f..0.1f) {
                            val gyroZ = Math.toDegrees(event.values[2].toDouble()).toFloat()
                            val predicted = roll + gyroZ * dt
                            val delta = ((accelRoll - predicted + 540f) % 360f) - 180f
                            roll = ((predicted + 0.04f * delta + 540f) % 360f) - 180f
                            onRollChanged?.invoke(roll.coerceIn(-45f, 45f))
                        }
                    }
                    lastTimestamp = event.timestamp
                }
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun start(): Boolean {
        if (gyro == null) return false
        lastTimestamp = 0L
        roll = 0f
        manager.registerListener(listener, gyro, SensorManager.SENSOR_DELAY_GAME)
        accelerometer?.let { manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        return true
    }

    fun stop() {
        manager.unregisterListener(listener)
        lastTimestamp = 0L
    }
}
