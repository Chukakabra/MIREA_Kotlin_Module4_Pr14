package com.example.module4_14

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

class MainActivity : ComponentActivity() {

    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private var magnetometer: Sensor? = null

    private val azimuthState = mutableStateOf(0f)
    private val sensorAvailableState = mutableStateOf(true)
    private val errorMessageState = mutableStateOf<String?>(null)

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

                azimuthState.value = azimuthInDegrees
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (accelerometer == null || magnetometer == null) {
            sensorAvailableState.value = false
            errorMessageState.value = "Устройство не поддерживает датчик ориентации"
        }

        setContent {
            MaterialTheme {
                CompassScreen(
                    azimuth = azimuthState.value,
                    sensorAvailable = sensorAvailableState.value,
                    errorMessage = errorMessageState.value
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (sensorAvailableState.value) {
            accelerometer?.let {
                sensorManager.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_GAME)
            }
            magnetometer?.let {
                sensorManager.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(sensorListener)
    }
}

@Composable
fun CompassScreen(
    azimuth: Float,
    sensorAvailable: Boolean,
    errorMessage: String?
) {
    val smoothedAzimuth = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(azimuth) {
        var currentSmoothed = smoothedAzimuth.value
        while (true) {
            val diff = (azimuth - currentSmoothed + 540) % 360 - 180
            val step = diff * 0.1f

            currentSmoothed = (currentSmoothed + step + 360) % 360

            if (abs(diff) < 0.5f) {
                currentSmoothed = azimuth
            }

            smoothedAzimuth.value = currentSmoothed
            kotlinx.coroutines.delay(16)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "🧭 Компас",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                modifier = Modifier.padding(top = 32.dp, bottom = 24.dp)
            )

            if (!sensorAvailable) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFFF4444)
                        )
                    ) {
                        Text(
                            text = errorMessage ?: "Ошибка сенсоров",
                            color = Color.White,
                            fontSize = 18.sp,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            } else {
                CompassView(
                    azimuth = smoothedAzimuth.value,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .padding(16.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF333333)
                    ),
                    modifier = Modifier.padding(8.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Азимут: ${azimuth.toInt()}°",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        Text(
                            text = getCardinalDirection(azimuth),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFD700),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompassView(
    azimuth: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = minOf(size.width, size.height) / 2
        val arrowLength = radius * 0.8f
        val arrowHeadLength = radius * 0.15f
        val arrowWidth = radius * 0.08f

        drawCircle(
            color = Color(0xFF444444),
            radius = radius,
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f)
        )

        val directions = listOf("N" to 0f, "E" to 90f, "S" to 180f, "W" to 270f)
        directions.forEach { (text, angle) ->
            rotate(angle - 90f) {
                drawContext.canvas.nativeCanvas.drawText(
                    text,
                    center.x,
                    center.y - radius + 40f,
                    android.graphics.Paint().apply {
                        color = android.graphics.Color.WHITE
                        textSize = 30f
                        textAlign = android.graphics.Paint.Align.CENTER
                        isFakeBoldText = true
                    }
                )
            }
        }

        rotate(-azimuth, pivot = center) {
            drawLine(
                color = Color.Red,
                start = center,
                end = Offset(center.x, center.y - arrowLength),
                strokeWidth = arrowWidth
            )

            drawLine(
                color = Color.Gray,
                start = center,
                end = Offset(center.x, center.y + arrowLength),
                strokeWidth = arrowWidth
            )

            drawCircle(
                color = Color.Red,
                radius = arrowHeadLength,
                center = Offset(center.x, center.y - arrowLength - arrowHeadLength)
            )

            drawCircle(
                color = Color.Gray,
                radius = arrowHeadLength,
                center = Offset(center.x, center.y + arrowLength + arrowHeadLength)
            )
        }

        drawCircle(
            color = Color(0xFFFFD700),
            radius = radius * 0.1f,
            center = center
        )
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