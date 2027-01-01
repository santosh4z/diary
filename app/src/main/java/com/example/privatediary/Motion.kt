package com.example.privatediary

import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.*

/** Springs a card up into place when it first appears. */
fun Modifier.popIn() = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, spring(0.65f, 180f)) }
    graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationY = (1 - a.value) * 90f; scaleX = 0.92f + 0.08f * a.value; scaleY = scaleX }
}

/** A light that travels around a card's edge. */
fun Modifier.shimmer(a: Color, b: Color) = composed {
    val t = rememberInfiniteTransition(label = "s").animateFloat(
        -1f, 2f, infiniteRepeatable(tween(4500, easing = LinearEasing)), label = "x")
    drawWithContent {
        drawContent()
        val x = t.value * size.width
        drawRoundRect(
            Brush.linearGradient(listOf(a.copy(alpha = 0.15f), b, a.copy(alpha = 0.15f)),
                Offset(x - size.width / 2, 0f), Offset(x + size.width / 2, size.height)),
            cornerRadius = CornerRadius(22.dp.toPx()), style = Stroke(1.5.dp.toPx()))
    }
}

/** Gentle up and down movement. */
fun Modifier.floating() = composed {
    val t = rememberInfiniteTransition(label = "f").animateFloat(
        -1f, 1f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "y")
    graphicsLayer { translationY = t.value * 5.dp.toPx() }
}

/** Sparks burst from wherever you touch. Touches still reach the buttons. */
fun Modifier.tapSparkles(color: Color) = composed {
    var at by remember { mutableStateOf(Offset.Zero) }
    val a = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    pointerInput(Unit) {
        awaitEachGesture {
            at = awaitFirstDown(false, PointerEventPass.Initial).position
            scope.launch { a.snapTo(0f); a.animateTo(1f, tween(500)) }
        }
    }.drawWithContent {
        drawContent()
        val v = a.value
        if (v < 1f) for (i in 0 until 8) {
            val r = i * PI.toFloat() / 4
            drawCircle(color.copy(alpha = 1 - v), 4.dp.toPx() * (1 - v), at + Offset(cos(r), sin(r)) * (44.dp.toPx() * v))
        }
    }
}
