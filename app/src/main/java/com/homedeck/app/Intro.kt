package com.homedeck.app

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object StartupState {
    /** True once the splash has played in this process, so it does not replay on every Home press. */
    var splashShown = false
}

private val BootBackground = Brush.verticalGradient(listOf(Color(0xFF0D0A06), Color(0xFF1B1308)))

/** A flower of seven hexes that grow outward from the middle one. progress goes 0..1. */
@Composable
private fun HexBloom(progress: Float, modifier: Modifier = Modifier) {
    val accent = Amber
    Canvas(modifier) {
        val r = size.minDimension / 6f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val step = (sqrt(3.0) * r).toFloat()
        for (i in 0..6) {
            var px = 0f
            var py = 0f
            if (i > 0) {
                val a = (PI / 180.0 * (60.0 * (i - 1))).toFloat()
                px = step * cos(a)
                py = step * sin(a)
            }
            val local = ((progress - i * 0.09f) / 0.45f).coerceIn(0f, 1f)
            if (local <= 0f) continue
            val eased = 1f - (1f - local) * (1f - local) * (1f - local)
            val rr = r * 0.9f * eased
            val path = Path()
            for (k in 0..5) {
                val ang = (PI / 180.0 * (60.0 * k - 90.0)).toFloat()
                val x = cx + px + rr * cos(ang)
                val y = cy + py + rr * sin(ang)
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            val fillAlpha = if (i == 0) 1f else 0.18f + 0.3f * eased
            drawPath(path, accent.copy(alpha = fillAlpha))
            drawPath(path, accent, style = Stroke(width = 2.dp.toPx()))
        }
    }
}

/** Six small hexes in a ring that light up one after another. */
@Composable
fun HexLoader(modifier: Modifier = Modifier) {
    val accent = Amber
    val transition = rememberInfiniteTransition(label = "loader")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    Canvas(modifier) {
        val ring = size.minDimension * 0.36f
        val r = size.minDimension * 0.13f
        for (i in 0..5) {
            val a = (PI / 180.0 * (60.0 * i - 90.0)).toFloat()
            val cx = size.width / 2f + ring * cos(a)
            val cy = size.height / 2f + ring * sin(a)
            // how long ago the light passed this hex: 0 = now, towards 1 = long ago
            val age = ((phase - i + 6f) % 6f) / 6f
            val glow = 1f - age
            val rr = r * (0.7f + 0.3f * glow)
            val path = Path()
            for (k in 0..5) {
                val ang = (PI / 180.0 * (60.0 * k - 90.0)).toFloat()
                val x = cx + rr * cos(ang)
                val y = cy + rr * sin(ang)
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, accent.copy(alpha = 0.15f + 0.85f * glow * glow))
        }
    }
}

/** A single hex outline that spreads out and fades, once. */
@Composable
private fun HexRipple(progress: Float, modifier: Modifier = Modifier) {
    val accent = Amber
    Canvas(modifier) {
        if (progress <= 0f || progress >= 1f) return@Canvas
        val r = size.minDimension * (0.2f + 0.3f * progress)
        val path = Path()
        for (k in 0..5) {
            val ang = (PI / 180.0 * (60.0 * k - 90.0)).toFloat()
            val x = size.width / 2f + r * cos(ang)
            val y = size.height / 2f + r * sin(ang)
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, accent.copy(alpha = 1f - progress), style = Stroke(width = 3.dp.toPx()))
    }
}

/** Boot-style splash: the hive builds itself, the name fades in, then the home screen appears. */
@Composable
fun StartupSplash(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val ripple = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1100, easing = LinearOutSlowInEasing))
        ripple.animateTo(1f, tween(450, easing = LinearOutSlowInEasing))
        textAlpha.animateTo(1f, tween(300))
        delay(500)
        fade.animateTo(0f, tween(300))
        onFinished()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(BootBackground)
            .pointerInput(Unit) { detectTapGestures { onFinished() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                HexRipple(ripple.value, Modifier.size(300.dp))
                HexBloom(progress.value, Modifier.size(220.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "HomeDeck",
                color = Cream,
                fontSize = 30.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 6.sp,
                modifier = Modifier.graphicsLayer { alpha = textAlpha.value },
            )
            Spacer(Modifier.height(36.dp))
            HexLoader(
                Modifier
                    .size(56.dp)
                    .graphicsLayer { alpha = textAlpha.value },
            )
        }
    }
}

@Composable
private fun PillButton(text: String, onClick: () -> Unit) {
    val pill = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(pill)
            .background(Amber.copy(alpha = 0.12f))
            .border(2.dp, Amber, pill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Amber, fontSize = 17.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun OnboardPage(
    bloom: Float,
    title: String,
    body: String,
    primary: String,
    secondary: String?,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        HexBloom(bloom, Modifier.size(240.dp))
        Spacer(Modifier.height(28.dp))
        Text(
            text = title,
            color = Cream,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = body,
            color = Cream.copy(alpha = 0.75f),
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1.2f))
        PillButton(primary, onPrimary)
        if (secondary != null) {
            Text(
                text = secondary,
                color = Cream.copy(alpha = 0.7f),
                fontSize = 15.sp,
                modifier = Modifier
                    .clickable(onClick = onSecondary)
                    .padding(16.dp),
            )
        } else {
            Spacer(Modifier.height(24.dp))
        }
        Spacer(Modifier.height(16.dp))
    }
}

private val SUGGEST = listOf(
    "phone", "dialer", "messag", "chrome", "camera", "gallery", "photos", "youtube",
    "facebook", "instagram", "messenger", "tiktok", "whatsapp", "telegram", "maps", "settings",
)

private fun suggestRank(e: AppEntry): Int {
    val text = "${e.pkg} ${e.label}".lowercase()
    val i = SUGGEST.indexOfFirst { text.contains(it) }
    return if (i < 0) 1000 else i
}

@Composable
private fun FavouritesPage(apps: List<AppEntry>, selected: MutableList<String>, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val ranked = remember(apps) {
        apps.sortedWith(compareBy<AppEntry>({ suggestRank(it) }, { it.label.lowercase() }))
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(64.dp))
        Text(
            text = "Your favourites",
            color = Cream,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "They sit in a dock at the bottom of your home screen. Pick up to 5.",
            color = Cream.copy(alpha = 0.75f),
            fontSize = 15.sp,
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(ranked, key = { it.key }) { e ->
                val on = e.key in selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (on) {
                                selected.remove(e.key)
                            } else if (selected.size >= 5) {
                                Toast.makeText(ctx, "Pick up to 5", Toast.LENGTH_SHORT).show()
                            } else {
                                selected.add(e.key)
                            }
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        bitmap = e.icon,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = e.label,
                        color = Cream,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Checkbox(checked = on, onCheckedChange = null)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        PillButton("Done  ·  ${selected.size}/5", onDone)
        Spacer(Modifier.height(24.dp))
    }
}

/** First-run welcome: welcome, set as home app, pick favourites for the dock. */
@Composable
fun Onboarding(
    apps: List<AppEntry>,
    initialSelected: List<String>,
    isDefault: Boolean,
    onSetDefault: () -> Unit,
    onFinish: (List<String>) -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    val selected = remember { mutableStateListOf<String>().apply { addAll(initialSelected) } }
    val bloom = remember { Animatable(0f) }
    LaunchedEffect(step) {
        if (step < 2) {
            bloom.snapTo(0f)
            bloom.animateTo(1f, tween(1000, easing = LinearOutSlowInEasing))
        }
    }
    BackHandler(enabled = step > 0) { step -= 1 }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BootBackground)
            .pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Crossfade(targetState = step, label = "onboarding") { s ->
            when (s) {
                0 -> OnboardPage(
                    bloom = bloom.value,
                    title = "Welcome to HomeDeck",
                    body = "A home screen built like a honeycomb. Your apps sort themselves into groups and stay tidy.",
                    primary = "Continue",
                    secondary = null,
                    onPrimary = { step = 1 },
                    onSecondary = {},
                )
                1 -> OnboardPage(
                    bloom = bloom.value,
                    title = if (isDefault) "You're all set" else "Make it your home",
                    body = if (isDefault) {
                        "HomeDeck is already your home screen."
                    } else {
                        "Set HomeDeck as your home app. You can switch back any time in Settings, Apps, Default apps, Home app."
                    },
                    primary = if (isDefault) "Continue" else "Set as home app",
                    secondary = if (isDefault) null else "Not now",
                    onPrimary = {
                        if (!isDefault) onSetDefault()
                        step = 2
                    },
                    onSecondary = { step = 2 },
                )
                else -> FavouritesPage(apps, selected) { onFinish(selected.toList()) }
            }
        }
        Text(
            text = "Skip",
            color = Cream.copy(alpha = 0.7f),
            fontSize = 15.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clickable { onFinish(selected.toList()) }
                .padding(20.dp),
        )
    }
}
