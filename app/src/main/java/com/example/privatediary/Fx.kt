package com.example.privatediary
import android.app.Activity
import android.content.*
import android.hardware.*
import android.hardware.biometrics.BiometricPrompt
import android.os.*
import android.security.keystore.*
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.Base64
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec

/** Each theme gets its own moving background. */
@Composable
fun DiaryBackground(ruled: Boolean) {
    val p = LocalPalette.current
    val time = remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        if (android.animation.ValueAnimator.areAnimatorsEnabled())
            while (true) withFrameMillis { time.value = (it % 600_000) / 1000f }
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = time.value
        val w = size.width
        val h = size.height
        val d = density
        drawRect(Brush.verticalGradient(listOf(p.bg, p.bg2)))
        // Two soft colour glows that drift.
        listOf(p.accent, p.accent2).forEachIndexed { i, col ->
            val c = Offset(w * (0.5f + 0.4f * kotlin.math.sin(t / (7 + i * 3))), h * (0.25f + i * 0.5f))
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.22f), Color.Transparent), c, w * 0.8f), w * 0.8f, c)
        }
        if (ruled) {
            var y = 60 * d
            while (y < h) { drawLine(p.border.copy(alpha = 0.13f), Offset(0f, y), Offset(w, y)); y += 30 * d }
        }
        for (i in 0 until 36) {
            val x0 = (i * 137 % 101) / 101f * w
            val y0 = (i * 71 % 97) / 97f * h
            val speed = (14 + i % 5 * 7) * d
            val sway = kotlin.math.sin(t + i) * 14 * d
            val fall = Offset(x0 + sway, (y0 + t * speed) % h)
            val rise = Offset(x0 + sway, h - (h - y0 + t * speed) % h)
            val pulse = 0.5f + 0.5f * kotlin.math.sin(t * 2 + i)
            val s = (3 + i % 4) * d
            when (p.name) {
                "Lavender", "Ocean" -> drawCircle(p.accent.copy(alpha = 0.3f), s * 1.6f, rise, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * d))
                "Rose", "Forest" -> rotate(t * 40 + i * 30, fall) {
                    drawOval((if (i % 2 == 0) p.accent else p.accent2).copy(alpha = 0.55f), fall, Size(s * 2.4f, s * 1.3f))
                }
                "Midnight" -> drawCircle(Color.White.copy(alpha = 0.2f + 0.6f * pulse), s * 0.35f, Offset(x0, y0))
                "Ink Night" -> {
                    val f = Offset(x0 + sway * 2, y0 + kotlin.math.cos(t / 2 + i) * 30 * d)
                    drawCircle(p.accent2.copy(alpha = 0.15f * pulse), s * 2.5f, f)
                    drawCircle(p.accent2.copy(alpha = pulse), s * 0.5f, f)
                }
                "Graphite" -> {
                    val r = Offset(x0, (y0 + t * speed * 9) % h)
                    drawLine(p.accent.copy(alpha = 0.3f), r, r + Offset(0f, 16 * d), 1.5f * d)
                }
                else -> drawCircle(p.border.copy(alpha = 0.35f), s * 0.45f, rise)
            }
        }
    }
}

/** A burst of confetti the first time you reach your word goal each day. */
private var partyDay = -1L
@Composable
fun Celebrate(app: AppState) {
    val today = LocalDate.now().toEpochDay()
    val words = app.main.entries.filter { !it.trashed && entryDay(it) == today }.sumOf { wordCount(it.body) }
    val a = remember { Animatable(1f) }
    val p = LocalPalette.current
    LaunchedEffect(words >= app.wordGoal) {
        if (words >= app.wordGoal && partyDay != today) {
            partyDay = today
            a.snapTo(0f)
            a.animateTo(1f, tween(2600, easing = LinearEasing))
        }
    }
    if (a.value < 1f) Canvas(Modifier.fillMaxSize()) {
        val cols = listOf(p.accent, p.accent2, Color(0xFFFFC94D), Color(0xFF5BD6A2))
        for (i in 0 until 90) {
            val x = (i * 137 % 101) / 101f * size.width
            val y = -(i * 53 % 90) / 90f * size.height + a.value * size.height * 2
            rotate(a.value * 720 + i * 20, Offset(x, y)) {
                drawRect(cols[i % 4], Offset(x, y), Size(8 * density, 14 * density))
            }
        }
    }
}
