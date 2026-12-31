package com.example.privatediary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun dayNumber(ts: Long): String = SimpleDateFormat("d", Locale.getDefault()).format(Date(ts))
fun monthShort(ts: Long): String = SimpleDateFormat("MMM", Locale.getDefault()).format(Date(ts)).uppercase()

private class Sky(val top: Color, val bottom: Color, val far: Color, val near: Color, val orb: Color)

private fun skyFor(hour: Int): Sky = when {
    hour in 5..10 -> Sky(Color(0xFF6E8FB8), Color(0xFFF3BE94), Color(0xFF7C8C86), Color(0xFF445B52), Color(0xFFFFE3A8))
    hour in 11..16 -> Sky(Color(0xFF4F8FC4), Color(0xFFAFD4E8), Color(0xFF6F9A7C), Color(0xFF3E6B50), Color(0xFFFFF1C2))
    hour in 17..19 -> Sky(Color(0xFF4B4478), Color(0xFFE58F6A), Color(0xFF6B4C6A), Color(0xFF372B47), Color(0xFFFFC98A))
    else -> Sky(Color(0xFF10142E), Color(0xFF3A3F6B), Color(0xFF232849), Color(0xFF13162C), Color(0xFFF1EEDC))
}

/** A small landscape that changes with the time of day, with the greeting on top. */
@Composable
fun SkyHeader(hour: Int, greeting: String, date: String, onSettings: () -> Unit) {
    val sky = skyFor(hour)
    val night = hour < 5 || hour >= 20
    val shape = RoundedCornerShape(28.dp)
    Box(Modifier.fillMaxWidth().height(190.dp).shadow(8.dp, shape).clip(shape)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(Brush.verticalGradient(listOf(sky.top, sky.bottom)))
            val orb = Offset(w * 0.78f, h * 0.42f)
            drawCircle(sky.orb.copy(alpha = 0.22f), h * 0.22f, orb)
            drawCircle(sky.orb, h * 0.12f, orb)
            if (night) {
                // A second circle in the sky colour turns the moon into a crescent.
                drawCircle(sky.top, h * 0.10f, Offset(orb.x + h * 0.06f, orb.y - h * 0.04f))
                for (i in 0 until 28) {
                    val x = (i * 137 % 100) / 100f * w
                    val y = (i * 59 % 55) / 100f * h
                    drawCircle(Color.White.copy(alpha = 0.35f + (i % 4) * 0.15f), 1f + i % 3, Offset(x, y))
                }
            }
            val far = Path().apply {
                moveTo(0f, h * 0.76f)
                quadraticBezierTo(w * 0.25f, h * 0.52f, w * 0.55f, h * 0.74f)
                quadraticBezierTo(w * 0.8f, h * 0.92f, w, h * 0.66f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(far, sky.far)
            val near = Path().apply {
                moveTo(0f, h * 0.88f)
                quadraticBezierTo(w * 0.35f, h * 0.72f, w * 0.65f, h * 0.9f)
                quadraticBezierTo(w * 0.85f, h * 1.0f, w, h * 0.86f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(near, sky.near)
        }
        Column(Modifier.align(Alignment.TopStart).padding(20.dp).padding(end = 44.dp)) {
            Text(date, fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
            Spacer(Modifier.height(4.dp))
            Text(
                greeting, fontSize = 26.sp, lineHeight = 32.sp, color = Color.White,
                fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold
            )
        }
        Box(Modifier.align(Alignment.TopEnd).padding(14.dp)) {
            IconChip(Ic.GEAR, "Settings") { onSettings() }
        }
    }
}

/** An open book with a ribbon, used when there is nothing to show yet. */
@Composable
fun EmptyState(title: String, hint: String) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(150.dp, 100.dp)) {
            val u = size.width / 150f
            val corner = CornerRadius(8f * u, 8f * u)
            drawRoundRect(p.accent, Offset(4f * u, 14f * u), Size(142f * u, 80f * u), corner)
            drawRoundRect(p.card, Offset(10f * u, 8f * u), Size(64f * u, 80f * u), corner)
            drawRoundRect(p.card, Offset(76f * u, 8f * u), Size(64f * u, 80f * u), corner)
            for (i in 0 until 6) {
                val y = (24f + i * 10f) * u
                val line = p.soft.copy(alpha = 0.35f)
                drawLine(line, Offset(20f * u, y), Offset(64f * u, y), 2f * u)
                drawLine(line, Offset(86f * u, y), Offset(if (i == 5) 108f * u else 130f * u, y), 2f * u)
            }
            drawRect(p.accent2, Offset(112f * u, 6f * u), Size(9f * u, 42f * u))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, fontSize = 18.sp, color = p.ink, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(hint, fontSize = 13.sp, color = p.soft, textAlign = TextAlign.Center)
    }
}
