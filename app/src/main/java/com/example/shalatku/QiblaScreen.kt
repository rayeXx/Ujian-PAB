package com.example.shalatku

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shalatku.ui.theme.ShalatkuTheme
import com.example.shalatku.ui.theme.UiiBlue
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * @author      masjohncook
 * @status      Development
 *
 * Own bottom-nav tab (feature request: "Kiblah should have a compass image... own menu
 * in the bottom"). [direction] is the Qibla bearing in degrees from true North, loaded
 * once via AlAdhan's free Qibla API (see PrayerRepository.getQiblaDirection) -- it does
 * not change as the phone moves, only as the phone *rotates*, which [rememberDeviceHeading]
 * tracks live from the device's rotation-vector sensor.
 *
 * How the needle math works: the whole compass face (the N/E/S/W labels and the Qibla
 * arrow, which is drawn at a FIXED angle of [direction] on that face) is rotated by
 * `-heading` degrees. That single rotation is what keeps N pointing at true north and
 * the arrow pointing at the real Qibla bearing in physical space as the user turns the
 * phone, without the arrow's own angle ever needing to be recomputed per frame.
 */
@Composable
fun QiblaScreen(direction: Double?, modifier: Modifier = Modifier) {
    val heading = rememberDeviceHeading()
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Qibla Finder", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (direction != null) "${direction.roundToInt()}\u00B0 from true North" else "Loading direction...",
            style = MaterialTheme.typography.bodyLarge
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CompassFace(qiblaDirection = direction ?: 0.0, deviceHeading = heading)
        }
        Text(
            "Hold the phone flat. The arrow points toward the Qibla once the compass " +
                "sensor has a reading.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

/**
 * Draws the compass face: N/E/S/W labels and the Qibla arrow, rotated as a whole
 * by `-deviceHeading` so it stays earth-fixed as the phone turns.
 *
 * EXAM TASK 2 (Jetpack Compose): the body below only draws a plain gray ring --
 * the N/E/S/W labels and the Qibla-direction arrow are missing. Implement them
 * using Canvas's drawCircle/drawLine/drawText, matching the Material3 color
 * scheme (see ui/theme/Color.kt for UiiBlue/UiiGold). You'll need basic
 * trigonometry to place each label and the arrow's tip at the right angle
 * around the circle -- see the class doc comment above for how the rotation
 * math works.
 *
 * @param qiblaDirection Qibla bearing in degrees from true North.
 * @param deviceHeading current device heading in degrees from magnetic North.
 */
@Composable
private fun CompassFace(qiblaDirection: Double, deviceHeading: Float, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    Box(modifier.size(260.dp), contentAlignment = Alignment.Center) {
        // Rotating the whole face by -heading is the one piece of math described in
        // QiblaScreen's doc comment above; everything drawn inside is at a fixed angle.
        Canvas(Modifier.fillMaxSize().rotate(-deviceHeading)) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = Color.Gray, radius = radius, center = center, style = Stroke(width = 4f))

            val labels = listOf("N" to 0f, "E" to 90f, "S" to 180f, "W" to 270f)
            val labelRadius = radius * 0.82f
            labels.forEach { (label, deg) ->
                val rad = Math.toRadians((deg - 90f).toDouble())
                val x = center.x + labelRadius * cos(rad).toFloat()
                val y = center.y + labelRadius * sin(rad).toFloat()
                val measured = textMeasurer.measure(
                    text = label,
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(x - measured.size.width / 2f, y - measured.size.height / 2f)
                )
            }

            val qiblaRad = Math.toRadians(qiblaDirection - 90.0)
            val arrowTip = Offset(
                center.x + (radius * 0.68f) * cos(qiblaRad).toFloat(),
                center.y + (radius * 0.68f) * sin(qiblaRad).toFloat()
            )
            drawLine(color = UiiBlue, start = center, end = arrowTip, strokeWidth = 8f)
            drawCircle(color = UiiBlue, radius = 12f, center = arrowTip)
            drawCircle(color = UiiBlue, radius = 8f, center = center)
        }
    }
}

/** Live device heading (0-360, degrees from magnetic North) from the rotation-vector sensor. */
@Composable
private fun rememberDeviceHeading(): Float {
    val context = LocalContext.current
    var heading by remember { mutableFloatStateOf(0f) }
    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rotationMatrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                val orientation = FloatArray(3)
                SensorManager.getOrientation(rotationMatrix, orientation)
                val degrees = Math.toDegrees(orientation[0].toDouble()).toFloat()
                heading = (degrees + 360f) % 360f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }
    return heading
}

/** Preview of [QiblaScreen] with a fixed sample Qibla direction. */
@Preview(showBackground = true)
@Composable
fun QiblaScreenPreview() {
    ShalatkuTheme {
        QiblaScreen(direction = 295.4)
    }
}
