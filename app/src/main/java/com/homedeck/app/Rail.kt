package com.homedeck.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.exp

const val RAIL_ALL = "★"

fun initialOf(name: String): String {
    val c = name.trim().firstOrNull()?.uppercaseChar()
    return if (c != null && c in 'A'..'Z') c.toString() else "#"
}

/** A to Z rail that bends out in a wave under your finger, with a hex showing the letter. */
@Composable
fun WaveRail(letters: List<String>, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val pick by rememberUpdatedState(onPick)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var touchY by remember { mutableFloatStateOf(0f) }
    var touching by remember { mutableStateOf(false) }
    var current by remember { mutableStateOf("") }
    val strength by animateFloatAsState(
        targetValue = if (touching) 1f else 0f,
        animationSpec = tween(180),
        label = "wave",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .width(32.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        val count = letters.size.coerceAtLeast(1)
        val slot = minOf(maxHeight * 0.75f / count, 20.dp)
        val slotPx = with(density) { slot.toPx() }

        Box(
            modifier = Modifier
                .width(32.dp)
                .height(slot * count)
                .pointerInput(letters, slotPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        fun move(y: Float) {
                            touchY = y.coerceIn(0f, slotPx * count)
                            val index = (y / slotPx).toInt().coerceIn(0, letters.size - 1)
                            val letter = letters[index]
                            if (letter != current) {
                                current = letter
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                pick(letter)
                            }
                        }
                        current = ""
                        touching = true
                        move(down.position.y)
                        down.consume()
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach {
                                if (it.pressed) move(it.position.y)
                                it.consume()
                            }
                        } while (event.changes.any { it.pressed })
                        touching = false
                    }
                },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                letters.forEachIndexed { i, letter ->
                    Box(
                        modifier = Modifier
                            .width(32.dp)
                            .height(slot)
                            .graphicsLayer {
                                val distance = ((i + 0.5f) * slotPx - touchY) / (slotPx * 3.2f)
                                val bump = exp(-distance * distance) * strength
                                translationX = -bump * 60.dp.toPx()
                                scaleX = 1f + 0.5f * bump
                                scaleY = 1f + 0.5f * bump
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(letter, color = Cream, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (strength > 0f) {
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = -112.dp.toPx()
                            translationY = touchY - 28.dp.toPx()
                            alpha = strength
                            scaleX = 0.5f + 0.5f * strength
                            scaleY = 0.5f + 0.5f * strength
                        }
                        .size(48.dp, 56.dp)
                        .clip(HexShape)
                        .background(Amber),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(current, color = Hive, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
