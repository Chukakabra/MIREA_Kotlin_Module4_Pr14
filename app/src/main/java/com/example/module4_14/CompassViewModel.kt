package com.example.module4_14

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

class CompassViewModel : ViewModel() {

    private var sensorManager: SensorManager? = null
    private var magnetometer: Sensor? = null
    private var accelerometer: Sensor? = null

    private val _azimuth = MutableStateFlow(0f)
    val azimuth: StateFlow<Float> = _azimuth.asStateFlow()

    private val _sensorAvailable = MutableStateFlow(true)
    val sensorAvailable: StateFlow<Boolean> = _sensorAvailable.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _smoothedAzimuth = MutableStateFlow(0f)
    val smoothedAzimuth: StateFlow<Float> = _smoothedAzimuth.asStateFlow()

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val lastAccelerometer = FloatArray(3)
    private val lastMagnetometer = FloatArray(3)
    private var isAccelerometerSet = false
    private var isMagnetometerSet = false

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> {
                    System.arraycopy(event.values, 0, lastAccelerometer, 0, event.values.size)
                    isAccelerometerSet = true
                }
                Sensor.TYPE_MAGNETIC_FIELD -> {
                    System.arraycopy(event.values, 0, lastMagnetometer, 0, event.values.size)
                    isMagnetometerSet = true
                }
            }

            if (isAccelerometerSet && isMagnetometerSet) {
                SensorManager.getRotationMatrix(rotationMatrix, null, lastAccelerometer, lastMagnetometer)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)

                var azimuthInDegrees = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                azimuthInDegrees = (azimuthInDegrees + 360) % 360

                _azimuth.value = azimuthInDegrees
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        }
    }

    fun initSensors(context: Context) {
        sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

        magnetometer = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (magnetometer == null || accelerometer == null) {
            _sensorAvailable.value = false
            _errorMessage.value = "Устройство не поддерживает датчик ориентации"
        } else {
            _sensorAvailable.value = true
            _errorMessage.value = null
        }
    }

    fun startSensors() {
        if (!_sensorAvailable.value) return

        sensorManager?.registerListener(
            sensorListener,
            accelerometer,
            SensorManager.SENSOR_DELAY_GAME
        )
        sensorManager?.registerListener(
            sensorListener,
            magnetometer,
            SensorManager.SENSOR_DELAY_GAME
        )

        startSmoothing()
    }

    fun stopSensors() {
        sensorManager?.unregisterListener(sensorListener)
    }

    private fun startSmoothing() {
        viewModelScope.launch {
            var currentSmoothed = 0f
            while (true) {
                delay(16)
                val target = _azimuth.value

                val diff = (target - currentSmoothed + 540) % 360 - 180
                val step = diff * 0.1f

                currentSmoothed = (currentSmoothed + step + 360) % 360

                if (abs(diff) < 1f) {
                    currentSmoothed = target
                }

                _smoothedAzimuth.value = currentSmoothed
            }
        }
    }

    fun getCardinalDirection(azimuth: Float): String {
        return when (azimuth) {
            in 337.5f..360f, in 0f..22.5f -> "С"
            in 22.5f..67.5f -> "СВ"
            in 67.5f..112.5f -> "В"
            in 112.5f..157.5f -> "ЮВ"
            in 157.5f..202.5f -> "Ю"
            in 202.5f..247.5f -> "ЮЗ"
            in 247.5f..292.5f -> "З"
            in 292.5f..337.5f -> "СЗ"
            else -> "С"
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopSensors()
    }
}