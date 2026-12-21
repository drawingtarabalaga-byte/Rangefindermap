package com.example.location

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

data class CompassReading(
    val azimuthDegrees: Float = 0f,
    val cardinalShort: String = "U",
    val cardinalFull: String = "Utara",
    val isSensorAvailable: Boolean = true,
)

class CompassSensorHelper(private val context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationVectorSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometerSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magneticSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val hasHardwareCompass = rotationVectorSensor != null ||
        (accelerometerSensor != null && magneticSensor != null)

    private val _reading = MutableStateFlow(
        CompassReading(isSensorAvailable = hasHardwareCompass),
    )
    val reading: StateFlow<CompassReading> = _reading.asStateFlow()

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var hasGravity = false
    private var hasMagnetic = false

    private var smoothedAzimuth = 0f
    private var hasInitialReading = false
    private var lastEmittedTimeMs = 0L

    fun start() {
        val sm = sensorManager ?: return
        if (rotationVectorSensor != null) {
            sm.registerListener(this, rotationVectorSensor, SensorManager.SENSOR_DELAY_UI)
        } else if (accelerometerSensor != null && magneticSensor != null) {
            sm.registerListener(this, accelerometerSensor, SensorManager.SENSOR_DELAY_UI)
            sm.registerListener(this, magneticSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            _reading.value = CompassReading(isSensorAvailable = false)
        }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val gotMatrix = when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                true
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val alpha = 0.8f
                gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]
                hasGravity = true
                if (hasMagnetic) {
                    SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)
                } else {
                    false
                }
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                val alpha = 0.8f
                geomagnetic[0] = alpha * geomagnetic[0] + (1f - alpha) * event.values[0]
                geomagnetic[1] = alpha * geomagnetic[1] + (1f - alpha) * event.values[1]
                geomagnetic[2] = alpha * geomagnetic[2] + (1f - alpha) * event.values[2]
                hasMagnetic = true
                if (hasGravity) {
                    SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)
                } else {
                    false
                }
            }
            else -> false
        }

        if (!gotMatrix) return

        remapForDisplayRotation()
        SensorManager.getOrientation(remappedMatrix, orientationAngles)
        val rawDeg = ((Math.toDegrees(orientationAngles[0].toDouble()).toFloat() + 360f) % 360f)

        // Shortest-angle low-pass smoothing to prevent 359° <-> 0° jitter
        if (!hasInitialReading) {
            smoothedAzimuth = rawDeg
            hasInitialReading = true
        } else {
            var delta = rawDeg - smoothedAzimuth
            if (delta > 180f) delta -= 360f
            if (delta < -180f) delta += 360f
            smoothedAzimuth = ((smoothedAzimuth + delta * 0.22f) + 360f) % 360f
        }

        val now = System.currentTimeMillis()
        if (now - lastEmittedTimeMs >= 50L || abs(rawDeg - smoothedAzimuth) > 2f) {
            lastEmittedTimeMs = now
            val (shortDir, fullDir) = cardinalDirection(smoothedAzimuth)
            _reading.value = CompassReading(
                azimuthDegrees = smoothedAzimuth,
                cardinalShort = shortDir,
                cardinalFull = fullDir,
                isSensorAvailable = true,
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    @Suppress("DEPRECATION")
    private fun remapForDisplayRotation() {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val displayRotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.display?.rotation }.getOrNull()
        } else {
            wm?.defaultDisplay?.rotation
        } ?: Surface.ROTATION_0

        when (displayRotation) {
            Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(
                rotationMatrix,
                SensorManager.AXIS_Y,
                SensorManager.AXIS_MINUS_X,
                remappedMatrix,
            )
            Surface.ROTATION_180 -> SensorManager.remapCoordinateSystem(
                rotationMatrix,
                SensorManager.AXIS_MINUS_X,
                SensorManager.AXIS_MINUS_Y,
                remappedMatrix,
            )
            Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(
                rotationMatrix,
                SensorManager.AXIS_MINUS_Y,
                SensorManager.AXIS_X,
                remappedMatrix,
            )
            else -> System.arraycopy(rotationMatrix, 0, remappedMatrix, 0, 9)
        }
    }

    companion object {
        fun cardinalDirection(degrees: Float): Pair<String, String> {
            val d = ((degrees % 360f) + 360f) % 360f
            return when {
                d >= 337.5f || d < 22.5f -> "U" to "Utara"
                d < 67.5f -> "TL" to "Timur Laut"
                d < 112.5f -> "T" to "Timur"
                d < 157.5f -> "TG" to "Tenggara"
                d < 202.5f -> "S" to "Selatan"
                d < 247.5f -> "BD" to "Barat Daya"
                d < 292.5f -> "B" to "Barat"
                else -> "BL" to "Barat Laut"
            }
        }
    }
}
