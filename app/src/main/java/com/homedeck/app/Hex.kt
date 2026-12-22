package com.homedeck.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Pointy-top hexagon. */
val HexShape = GenericShape { size, _ ->
    moveTo(size.width / 2f, 0f)
    lineTo(size.width, size.height * 0.25f)
    lineTo(size.width, size.height * 0.75f)
    lineTo(size.width / 2f, size.height)
    lineTo(0f, size.height * 0.75f)
    lineTo(0f, size.height * 0.25f)
    close()
}

/**
 * One honeycomb cell. It reports only 75% of its height to the parent, so
 * the next row nests into the gaps like a real honeycomb.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HexCell(
    entry: AppEntry,
    label: String,
    cellWidth: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    badge: Int = 0,
    popDelay: Int = -1,
) {
    // popDelay < 0 means no pop-in animation
    val pop = remember { Animatable(if (popDelay >= 0) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (pop.value < 1f) {
            delay(popDelay.coerceAtLeast(0).toLong())
            pop.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        }
    }
    val cellHeight = cellWidth * 1.1547f
    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, (placeable.height * 0.75f).roundToInt()) {
                    placeable.place(0, 0)
                }
            }
            .size(cellWidth, cellHeight)
            .graphicsLayer {
                val p = pop.value
                scaleX = 0.6f + 0.4f * p
                scaleY = 0.6f + 0.4f * p
                alpha = p
            }
            .padding(2.dp)
            .clip(HexShape)
            .background(Brush.verticalGradient(listOf(Amber.copy(alpha = 0.25f), Amber.copy(alpha = 0.1f))))
            .border(1.dp, Amber.copy(alpha = 0.45f), HexShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                bitmap = entry.icon,
                contentDescription = label,
                modifier = Modifier.size(cellWidth * 0.42f),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                color = Cream,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
        if (badge > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 12.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF5252)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badge > 99) "99" else badge.toString(),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** Small label-less hex used in the dock. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DockHex(
    entry: AppEntry,
    width: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width, width * 1.1547f)
            .clip(HexShape)
            .background(Brush.verticalGradient(listOf(Amber.copy(alpha = 0.35f), Amber.copy(alpha = 0.2f))))
            .border(1.dp, Amber.copy(alpha = 0.6f), HexShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = entry.icon,
            contentDescription = entry.label,
            modifier = Modifier.size(width * 0.5f),
        )
    }
}
