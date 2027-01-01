package com.luc4n3x.levyra.feature.assistant

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal fun ambientShift(lux: Float?, movingSamples: Int): Int = when {
    movingSamples >= 2 -> 12
    lux == null -> 0
    lux < 15f -> -12
    lux >= 3000f -> 6
    else -> 0
}

internal fun DjPlan.adaptToRoom(shift: Int): DjPlan {
    if (shift == 0 || replaceLast > 0 || curve != DjPlan().curve) return this
    return copy(curve = curve.map { (it + shift).coerceIn(0, 100) })
}

internal suspend fun sampleDjRoom(context: Context): Int? = withContext(Dispatchers.Main.immediate) {
    val manager = context.getSystemService(SensorManager::class.java) ?: return@withContext null
    var lux: Float? = null
    var samples = 0
    var moving = 0
    val listener = object : SensorEventListener {
        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit

        override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
                Sensor.TYPE_LIGHT -> lux = event.values[0].takeIf { it.isFinite() && it >= 0 }
                Sensor.TYPE_ACCELEROMETER -> {
                    val (x, y, z) = event.values
                    val strength = sqrt(x * x + y * y + z * z)
                    if (abs(strength - SensorManager.GRAVITY_EARTH) > 1.6f) moving++
                    samples++
                }
            }
        }
    }
    fun register(type: Int): Boolean {
        val sensor = manager.getDefaultSensor(type) ?: return false
        return manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }
    try {
        val light = register(Sensor.TYPE_LIGHT)
        val motion = register(Sensor.TYPE_ACCELEROMETER)
        if (!light && !motion) return@withContext null
        delay(850)
        if (lux == null && samples == 0) null else ambientShift(lux, moving)
    } finally {
        manager.unregisterListener(listener)
    }
}
