package com.homedeck.app

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Thin strip on the right edge: tap or slide to jump between groups. */
@Composable
fun GroupRail(names: List<String>, onJump: (Int) -> Unit, modifier: Modifier = Modifier) {
    val jump by rememberUpdatedState(onJump)
    Column(
        modifier = modifier
            .padding(end = 3.dp)
            .width(22.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0x99090806))
            .pointerInput(names) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var last = -1
                    fun pick(y: Float) {
                        val slot = size.height.toFloat() / names.size
                        val index = (y / slot).toInt().coerceIn(0, names.size - 1)
                        if (index != last) {
                            last = index
                            jump(index)
                        }
                    }
                    pick(down.position.y)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach {
                            if (it.pressed) pick(it.position.y)
                            it.consume()
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        names.forEach { name ->
            Box(Modifier.height(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = name.take(1),
                    color = Amber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
