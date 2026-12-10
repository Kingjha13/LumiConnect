package com.oceanx.lumiconnect

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class Preset(val name: String, val rgb: Int)

private val presets = listOf(
    Preset("Warm", 0xFFB347),
    Preset("White", 0xFFFFFF),
    Preset("Red", 0xFF1744),
    Preset("Orange", 0xFF6D00),
    Preset("Yellow", 0xFFEA00),
    Preset("Green", 0x00E676),
    Preset("Cyan", 0x00E5FF),
    Preset("Blue", 0x2979FF),
    Preset("Purple", 0xAA00FF),
    Preset("Pink", 0xFF4081)
)

private fun rgbToColor(rgb: Int) = Color(0xFF000000.toInt() or rgb)

class MainActivity : ComponentActivity() {

    private lateinit var mqtt: MqttManager
    private var connected by mutableStateOf(false)
    private var light by mutableStateOf(LightState())

    private var dragging = false
    private var lastSent = 0L

    private fun push(force: Boolean = false) {
        val now = SystemClock.uptimeMillis()
        if (force || now - lastSent >= 70) {
            lastSent = now
            mqtt.send(light)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        mqtt = MqttManager(
            onConnected = { runOnUiThread { connected = it } },
            onRawState = { raw ->
                runOnUiThread {
                    if (!dragging) light = LightState.parse(raw, light)
                }
            }
        )
        mqtt.connect()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                LumiScreen(
                    light = light,
                    connected = connected,
                    onToggle = {
                        light = light.copy(on = !light.on)
                        push(force = true)
                    },
                    onDragStart = { dragging = true },
                    onBrightness = { value ->
                        light = light.copy(brightness = value, on = true)
                        push()
                    },
                    onDragEnd = {
                        dragging = false
                        push(force = true)
                    },
                    onColor = { rgb ->
                        light = light.copy(color = rgb, on = true)
                        push(force = true)
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        mqtt.disconnect()
        super.onDestroy()
    }
}

@Composable
private fun LumiScreen(
    light: LightState,
    connected: Boolean,
    onToggle: () -> Unit,
    onDragStart: () -> Unit,
    onBrightness: (Int) -> Unit,
    onDragEnd: () -> Unit,
    onColor: (Int) -> Unit
) {
    val lightColor = rgbToColor(light.color)
    val glow by animateColorAsState(
        if (light.on) lightColor.copy(alpha = 0.10f + 0.35f * light.brightness / 100f)
        else Color.Transparent,
        tween(300), label = "glow"
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0B0D14), Color(0xFF151824)))
            )
            .background(Brush.radialGradient(listOf(glow, Color.Transparent)))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("PhoneNode", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Smart IoT Light Controller", color = Color.White.copy(alpha = 0.6f))

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (connected) Color(0xFF00E676) else Color(0xFFFFB300))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (connected) "Connected" else "Connecting to MQTT…",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }

            Spacer(Modifier.weight(1f))

            BrightnessDial(
                brightness = light.brightness,
                color = lightColor,
                isOn = light.on,
                enabled = connected,
                onToggle = onToggle,
                onDragStart = onDragStart,
                onBrightness = onBrightness,
                onDragEnd = onDragEnd,
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .widthIn(max = 340.dp)
            )

            Spacer(Modifier.weight(1f))

            Text("COLOR", fontSize = 12.sp, color = Color.White.copy(alpha = 0.5f))
            Spacer(Modifier.height(12.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                items(presets) { p ->
                    val selected = p.rgb == light.color
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(rgbToColor(p.rgb))
                            .then(
                                if (selected) Modifier.border(3.dp, Color.White, CircleShape)
                                else Modifier.border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                            )
                            .clickable(enabled = connected) { onColor(p.rgb) }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun BrightnessDial(
    brightness: Int,
    color: Color,
    isOn: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onDragStart: () -> Unit,
    onBrightness: (Int) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnBrightness by rememberUpdatedState(onBrightness)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    val activeColor by animateColorAsState(
        if (isOn) color else Color(0xFF3A3F52), tween(250), label = "dial"
    )

    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    var active = false
                    detectDragGestures(
                        onDragStart = { o ->
                            active = isOnRing(o, size)
                            if (active) {
                                currentOnDragStart()
                                currentOnBrightness(offsetToBrightness(o, size))
                            }
                        },
                        onDragEnd = { if (active) currentOnDragEnd(); active = false },
                        onDragCancel = { if (active) currentOnDragEnd(); active = false },
                        onDrag = { change, _ ->
                            if (active) {
                                change.consume()
                                currentOnBrightness(offsetToBrightness(change.position, size))
                            }
                        }
                    )
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { o ->
                        if (isOnRing(o, size)) {
                            currentOnDragStart()
                            currentOnBrightness(offsetToBrightness(o, size))
                            currentOnDragEnd()
                        }
                    }
                }
        ) {
            val stroke = 26.dp.toPx()
            val inset = stroke / 2 + 12.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val fraction = brightness / 100f
            val sweep = 270f * fraction

            // track
            drawArc(
                color = Color.White.copy(alpha = 0.08f),
                startAngle = 135f, sweepAngle = 270f, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            // glow
            drawArc(
                color = activeColor.copy(alpha = 0.25f),
                startAngle = 135f, sweepAngle = sweep, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(stroke + 18.dp.toPx(), cap = StrokeCap.Round)
            )
            // progress
            drawArc(
                color = activeColor,
                startAngle = 135f, sweepAngle = sweep, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            // thumb
            val radius = arcSize.width / 2
            val center = Offset(size.width / 2, size.height / 2)
            val rad = Math.toRadians((135f + sweep).toDouble())
            val thumb = Offset(
                center.x + radius * cos(rad).toFloat(),
                center.y + radius * sin(rad).toFloat()
            )
            drawCircle(Color.White, radius = stroke * 0.62f, center = thumb)
            drawCircle(activeColor, radius = stroke * 0.30f, center = thumb)
        }

        // center power button
        Box(
            Modifier
                .fillMaxSize(0.52f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            activeColor.copy(alpha = if (isOn) 0.28f else 0.08f),
                            Color(0xFF1B1F2E)
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                .clickable(enabled = enabled, onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (isOn) "💡" else "🌑", fontSize = 40.sp)
                Text(
                    "$brightness%",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isOn) Color.White else Color.White.copy(alpha = 0.4f)
                )
                Text(
                    if (isOn) "TAP TO TURN OFF" else "TAP TO TURN ON",
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.5f)
                )
            }
        }
    }
}

/** Only react to touches on the ring, not the center button */
private fun isOnRing(o: Offset, size: IntSize): Boolean {
    val dx = o.x - size.width / 2f
    val dy = o.y - size.height / 2f
    val dist = kotlin.math.sqrt(dx * dx + dy * dy)
    return dist > size.width / 2f * 0.55f
}

/** Ring starts at 135° (bottom-left), sweeps 270° clockwise to 45° (bottom-right) */
private fun offsetToBrightness(o: Offset, size: IntSize): Int {
    val dx = o.x - size.width / 2f
    val dy = o.y - size.height / 2f
    var deg = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
    if (deg < 0) deg += 360f
    var rel = (deg - 135f + 360f) % 360f
    if (rel > 270f) rel = if (rel < 315f) 270f else 0f   // snap in the bottom dead zone
    return (rel / 270f * 100f).roundToInt().coerceIn(1, 100)
}
