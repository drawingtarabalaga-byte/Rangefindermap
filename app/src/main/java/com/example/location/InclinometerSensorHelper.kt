package com.example.location

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt

data class InclinometerReading(
    /**
     * Vertical elevation angle of the rear camera optical axis.
     * 0° = phone held perfectly vertical (upright, rear camera pointing horizontally).
     * Positive (+°) = tilted upward; Negative (-°) = tilted downward.
     */
    val pitchDegrees: Float = 0f,
    /** Raw uncalibrated pitch used for zero-offset calibration. */
    val rawPitchDegrees: Float = 0f,
    /** Sideways roll/bank angle in degrees relative to current display orientation (0° = level). */
    val rollDegrees: Float = 0f,
    /** User-defined zero calibration offset currently subtracted from rawPitchDegrees. */
    val zeroOffsetDegrees: Float = 0f,
    val isCalibrated: Boolean = false,
    val isSensorAvailable: Boolean = true,
)

/**
 * Gimbal-lock-free hardware inclinometer driven by TYPE_ROTATION_VECTOR (with TYPE_GRAVITY /
 * TYPE_ACCELEROMETER fallback) that defines 0.0° as the phone held strictly vertical (upright).
 *
 * Uses DisplayManager for API 24–37+ safe rotation lookup when computing horizon roll.
 */
class InclinometerSensorHelper(context: Context) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val displayManager = appContext.getSystemService(DisplayManager::class.java)

    private val rotationSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val gravitySensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _reading = MutableStateFlow(
        InclinometerReading(
            isSensorAvailable = rotationSensor != null || gravitySensor != null || accelerometer != null,
        ),
    )
    val reading: StateFlow<InclinometerReading> = _reading.asStateFlow()

    private val rotationMatrix = FloatArray(9)
    private var smoothedPitch = 0f
    private var smoothedRoll = 0f
    private var hasSample = false
    private var zeroOffset = 0f
    private var isStarted = false

    fun start() {
        if (isStarted) return
        val activeSensor = rotationSensor ?: gravitySensor ?: accelerometer
        if (activeSensor == null) {
            _reading.value = _reading.value.copy(isSensorAvailable = false)
            return
        }
        hasSample = false
        sensorManager.registerListener(this, activeSensor, SensorManager.SENSOR_DELAY_UI)
        isStarted = true
    }

    fun stop() {
        if (!isStarted) return
        sensorManager.unregisterListener(this)
        isStarted = false
    }

    fun calibrateZero() {
        zeroOffset = smoothedPitch
        emitReading()
    }

    fun resetCalibration() {
        zeroOffset = 0f
        emitReading()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return

        val upX: Float
        val upY: Float
        val upZ: Float

        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                // Row 2 of R maps device vectors onto world Z (UP/sky).
                upX = rotationMatrix[6]
                upY = rotationMatrix[7]
                upZ = rotationMatrix[8]
            }
            Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                val mag = sqrt(ax * ax + ay * ay + az * az)
                if (mag < 1e-3f) return
                upX = ax / mag
                upY = ay / mag
                upZ = az / mag
            }
            else -> return
        }

        // Rear camera points along device -Z.
        // Upright vertical: up = (0, +1, 0) => -upZ = 0 => 0.0°
        // Tilted UP (aimed high): -Z aligns toward sky => upZ < 0 => -upZ > 0 => +pitch°
        // Tilted DOWN (aimed low): upZ > 0 => -upZ < 0 => -pitch°
        val sinPitch = (-upZ).coerceIn(-1f, 1f)
        val rawPitchDeg = Math.toDegrees(asin(sinPitch.toDouble())).toFloat()

        // Horizon roll relative to current display orientation via DisplayManager
        val displayRotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        val screenRightUp: Float
        val screenUpDotUp: Float
        when (displayRotation) {
            Surface.ROTATION_90 -> {
                screenRightUp = -upY
                screenUpDotUp = upX
            }
            Surface.ROTATION_180 -> {
                screenRightUp = -upX
                screenUpDotUp = -upY
            }
            Surface.ROTATION_270 -> {
                screenRightUp = upY
                screenUpDotUp = -upX
            }
            else -> {
                screenRightUp = upX
                screenUpDotUp = upY
            }
        }
        val rawRollDeg = if (sqrt(screenRightUp * screenRightUp + screenUpDotUp * screenUpDotUp) > 0.12f) {
            Math.toDegrees(atan2(screenRightUp.toDouble(), screenUpDotUp.toDouble())).toFloat()
        } else {
            smoothedRoll
        }

        if (!hasSample) {
            smoothedPitch = rawPitchDeg
            smoothedRoll = rawRollDeg
            hasSample = true
        } else {
            // Smooth low-pass EMA filter eliminates hand tremor while remaining crisp & responsive
            val alpha = 0.22f
            smoothedPitch += (rawPitchDeg - smoothedPitch) * alpha
            var rollDelta = rawRollDeg - smoothedRoll
            while (rollDelta > 180f) rollDelta -= 360f
            while (rollDelta < -180f) rollDelta += 360f
            smoothedRoll += rollDelta * alpha
        }

        emitReading()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun emitReading() {
        val calibrated = (smoothedPitch - zeroOffset).coerceIn(-89f, 89f)
        _reading.value = InclinometerReading(
            pitchDegrees = calibrated,
            rawPitchDegrees = smoothedPitch,
            rollDegrees = smoothedRoll,
            zeroOffsetDegrees = zeroOffset,
            isCalibrated = kotlin.math.abs(zeroOffset) >= 0.05f,
            isSensorAvailable = true,
        )
    }
}
