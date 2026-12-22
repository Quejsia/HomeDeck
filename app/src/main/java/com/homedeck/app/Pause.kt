package com.homedeck.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** A short breather before opening an app the user chose to slow down. */
@Composable
fun PauseOverlay(
    entry: AppEntry,
    name: String,
    seconds: Int,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
) {
    var left by remember(entry.key) { mutableIntStateOf(seconds) }
    LaunchedEffect(entry.key) {
        while (left > 0) {
            delay(1000)
            left -= 1
        }
    }
    val transition = rememberInfiniteTransition(label = "breathe")
    val breath by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(2500), RepeatMode.Reverse),
        label = "breath",
    )
    BackHandler { onCancel() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF20D0A06))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(150.dp, 173.dp)
                    .graphicsLayer {
                        scaleX = breath
                        scaleY = breath
                    }
                    .clip(HexShape)
                    .background(Amber.copy(alpha = 0.22f))
                    .border(2.dp, Amber, HexShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(bitmap = entry.icon, contentDescription = name, modifier = Modifier.size(64.dp))
            }
            Spacer(Modifier.height(48.dp))
            Text("Take a breath", color = Cream, fontSize = 28.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Do you really want to open $name?",
                color = Cream.copy(alpha = 0.75f),
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            val ready = left <= 0
            Text(
                text = if (ready) "Open" else "Open in $left",
                color = if (ready) Hive else Cream.copy(alpha = 0.5f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (ready) Amber else Color(0x22FFFFFF))
                    .clickable(enabled = ready, onClick = onOpen)
                    .padding(horizontal = 40.dp, vertical = 14.dp),
            )
            Text(
                text = "Not now",
                color = Amber,
                fontSize = 16.sp,
                modifier = Modifier
                    .clickable(onClick = onCancel)
                    .padding(20.dp),
            )
        }
    }
}
