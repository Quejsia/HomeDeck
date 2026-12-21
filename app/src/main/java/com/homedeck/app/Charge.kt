package com.homedeck.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Live battery state, updated by a receiver that lives as long as the home screen. */
class ChargeState {
    var percent by mutableIntStateOf(-1)
    var charging by mutableStateOf(false)

    /** Goes up by one every time the charger is plugged in. */
    var plugEvent by mutableIntStateOf(0)
}

@Composable
fun rememberChargeState(): ChargeState {
    val ctx = LocalContext.current
    val state = remember { ChargeState() }
    DisposableEffect(ctx) {
        var previous: Boolean? = null
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (intent == null) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                if (level >= 0 && scale > 0) state.percent = level * 100 / scale
                val before = previous
                previous = charging
                state.charging = charging
                if (before == false && charging) state.plugEvent++
            }
        }
        ContextCompat.registerReceiver(
            ctx,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { ctx.unregisterReceiver(receiver) }
    }
    return state
}

@Composable
private fun HoneyHex(fill: Float, active: Boolean, pulse: Float, modifier: Modifier) {
    val accent = Amber
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w / 2f, 0f)
            lineTo(w, h * 0.25f)
            lineTo(w, h * 0.75f)
            lineTo(w / 2f, h)
            lineTo(0f, h * 0.75f)
            lineTo(0f, h * 0.25f)
            close()
        }
        drawPath(path, accent.copy(alpha = 0.12f))
        if (fill > 0f) {
            clipRect(top = h * (1f - fill)) {
                drawPath(path, accent.copy(alpha = if (active) pulse else 0.85f))
            }
        }
        drawPath(path, accent.copy(alpha = 0.8f), style = Stroke(width = 1.5.dp.toPx()))
    }
}

/**
 * Three hex cells beside the clock that fill up like honey with the battery level.
 * While charging, the cell that is filling pulses.
 */
@Composable
fun HoneyGauge(percent: Int, charging: Boolean) {
    val transition = rememberInfiniteTransition(label = "honey")
    val pulse by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse",
    )
    val level = if (percent < 0) 0f else percent / 100f * 3f
    val order = listOf(2, 0, 1) // bottom cell fills first, then top-left, then top-right

    fun fillOf(cell: Int): Float = (level - order.indexOf(cell)).coerceIn(0f, 1f)

    val f0 = fillOf(0)
    val f1 = fillOf(1)
    val f2 = fillOf(2)
    val w = 32.dp
    val h = 37.dp
    Box(Modifier.size(64.dp, 65.dp)) {
        HoneyHex(f0, charging && f0 > 0f && f0 < 1f, pulse, Modifier.offset(0.dp, 0.dp).size(w, h))
        HoneyHex(f1, charging && f1 > 0f && f1 < 1f, pulse, Modifier.offset(32.dp, 0.dp).size(w, h))
        HoneyHex(f2, charging && f2 > 0f && f2 < 1f, pulse, Modifier.offset(16.dp, 27.75.dp).size(w, h))
    }
}

/** Short full-screen animation when the charger is plugged in: hex rings spread out. */
@Composable
fun ChargeOverlay(percent: Int) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        t.animateTo(1f, tween(2300, easing = LinearEasing))
    }
    val progress = t.value
    val fade = if (progress > 0.8f) ((1f - progress) / 0.2f).coerceIn(0f, 1f) else 1f
    val grow = (0.6f + 1.6f * progress).coerceAtMost(1f)
    val accent = Amber

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color(0x99000000))
            val cx = size.width / 2f
            val cy = size.height / 2f
            for (k in 0..2) {
                val p = ((progress - k * 0.15f) / 0.6f).coerceIn(0f, 1f)
                if (p > 0f && p < 1f) {
                    val r = 40.dp.toPx() + p * size.width * 0.7f
                    val path = Path()
                    for (i in 0..5) {
                        val angle = (PI / 180.0 * (60.0 * i - 90.0)).toFloat()
                        val x = cx + r * cos(angle)
                        val y = cy + r * sin(angle)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(
                        path,
                        accent.copy(alpha = (1f - p) * 0.9f),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                scaleX = grow
                scaleY = grow
            },
        ) {
            Text(
                text = if (percent >= 0) "$percent%" else "",
                color = Cream,
                fontSize = 56.sp,
                fontWeight = FontWeight.Light,
            )
            Text(
                text = "Charging",
                color = accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
