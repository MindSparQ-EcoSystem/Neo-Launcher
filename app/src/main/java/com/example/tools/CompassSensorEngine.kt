package com.example.tools

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

data class CompassReading(
    val azimuthDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
    val rollDegrees: Float = 0f,
    val sensorAvailable: Boolean = true,
    val accuracyLabel: String = "Active"
) {
    val cardinalDirection: String
        get() {
            val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            val index = (((azimuthDegrees + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
            return dirs[index]
        }

    val roundedDegrees: Int get() = azimuthDegrees.roundToInt() % 360
}

class CompassSensorEngine(private val context: Context) {

    fun observeCompass(): Flow<CompassReading> = callbackFlow {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            trySend(CompassReading(sensorAvailable = false, accuracyLabel = "No Sensor Service"))
            awaitClose {}
            return@callbackFlow
        }

        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotationSensor == null && (accelSensor == null || magSensor == null)) {
            trySend(CompassReading(sensorAvailable = false, accuracyLabel = "Magnetometer unavailable"))
            awaitClose {}
            return@callbackFlow
        }

        var smoothedAzimuth = 0f
        var initialized = false
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasGeo = false
        var accuracyText = "High"

        fun emitAngles(azimuthRad: Float, pitchRad: Float, rollRad: Float) {
            val rawDeg = ((Math.toDegrees(azimuthRad.toDouble()).toFloat()) + 360f) % 360f
            if (!initialized) {
                smoothedAzimuth = rawDeg
                initialized = true
            } else {
                var diff = rawDeg - smoothedAzimuth
                if (diff > 180f) diff -= 360f
                if (diff < -180f) diff += 360f
                smoothedAzimuth = (smoothedAzimuth + diff * 0.22f + 360f) % 360f
            }
            trySend(
                CompassReading(
                    azimuthDegrees = smoothedAzimuth,
                    pitchDegrees = Math.toDegrees(pitchRad.toDouble()).toFloat(),
                    rollDegrees = Math.toDegrees(rollRad.toDouble()).toFloat(),
                    sensorAvailable = true,
                    accuracyLabel = accuracyText
                )
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        val rotMatrix = FloatArray(9)
                        val orientation = FloatArray(3)
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        SensorManager.getOrientation(rotMatrix, orientation)
                        emitAngles(orientation[0], orientation[1], orientation[2])
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasGravity = true
                        if (hasGeo) {
                            val r = FloatArray(9)
                            val i = FloatArray(9)
                            if (SensorManager.getRotationMatrix(r, i, gravity, geomagnetic)) {
                                val orientation = FloatArray(3)
                                SensorManager.getOrientation(r, orientation)
                                emitAngles(orientation[0], orientation[1], orientation[2])
                            }
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                        hasGeo = true
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                accuracyText = when (accuracy) {
                    SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "High"
                    SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Medium"
                    SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "Calibrate (Figure-8)"
                    else -> "Unreliable"
                }
            }
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }
}
