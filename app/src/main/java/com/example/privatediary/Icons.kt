package com.example.privatediary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Line icons drawn on a 24 x 24 grid. */
object Ic {
    const val HOME = "M4 11 L12 4 L20 11 M6 10 L6 20 L18 20 L18 10 M10 20 L10 14 L14 14 L14 20"
    const val BOOK = "M12 6 C10 4 7 4 4 5 L4 19 C7 18 10 18 12 20 C14 18 17 18 20 19 L20 5 C17 4 14 4 12 6 L12 20"
    const val CHART = "M4 20 L20 20 M7 20 L7 12 M12 20 L12 5 M17 20 L17 9"
    const val LOCK = "M6 11 L18 11 L18 20 L6 20 Z M8 11 L8 8 C8 3 16 3 16 8 L16 11 M12 14 L12 17"
    const val PEN = "M4 20 L5 15 L16 4 L20 8 L9 19 Z M14 6 L18 10"
    const val GEAR = "M12 9 C16 9 16 15 12 15 C8 15 8 9 12 9 Z M12 3 L12 6 M12 18 L12 21 M3 12 L6 12 M18 12 L21 12 M5.6 5.6 L7.8 7.8 M16.2 16.2 L18.4 18.4 M5.6 18.4 L7.8 16.2 M16.2 7.8 L18.4 5.6"
    const val BACK = "M15 5 L8 12 L15 19"
    const val NEXT = "M9 5 L16 12 L9 19"
    const val STAR = "M12 3 L14.7 8.8 L21 9.6 L16.4 14 L17.6 20.3 L12 17.2 L6.4 20.3 L7.6 14 L3 9.6 L9.3 8.8 Z"
    const val PIN = "M8 4 L16 4 L15 10 L18 14 L6 14 L9 10 Z M12 14 L12 21"
    const val MORE = "M5 12 L5.1 12 M12 12 L12.1 12 M19 12 L19.1 12"
    const val EYE = "M3 12 C7 5 17 5 21 12 C17 19 7 19 3 12 Z M12 10 C15 10 15 14 12 14 C9 14 9 10 12 10 Z"
    const val TRASH = "M5 7 L19 7 M10 7 L10 4 L14 4 L14 7 M7 7 L8 20 L16 20 L17 7 M10 11 L10 16 M14 11 L14 16"
    const val COPY = "M9 9 L19 9 L19 20 L9 20 Z M5 15 L5 4 L15 4"
    const val SHARE = "M12 15 L12 4 M8 8 L12 4 L16 8 M5 13 L5 20 L19 20 L19 13"
    const val UNDO = "M9 6 L4 11 L9 16 M4 11 L14 11 C21 11 21 19 14 19"
    const val REDO = "M15 6 L20 11 L15 16 M20 11 L10 11 C3 11 3 19 10 19"
    const val CHECK = "M5 13 L10 18 L19 6"
    const val BOX = "M5 5 L19 5 L19 19 L5 19 Z"
    const val LIST = "M9 6 L20 6 M9 12 L20 12 M9 18 L20 18 M4 6 L4.1 6 M4 12 L4.1 12 M4 18 L4.1 18"
    const val QUOTE = "M5 6 L5 18 M10 8 L20 8 M10 12 L20 12 M10 16 L16 16"
    const val LINE = "M4 12 L20 12 M10 7 L14 7 M10 17 L14 17"
    const val CLOCK = "M12 3 C24 3 24 21 12 21 C0 21 0 3 12 3 Z M12 7 L12 12 L16 14"
    const val CALENDAR = "M4 6 L20 6 L20 20 L4 20 Z M4 10 L20 10 M8 3 L8 7 M16 3 L16 7"
    const val SEARCH = "M10 4 C18 4 18 16 10 16 C2 16 2 4 10 4 Z M15 15 L20 20"
    const val CLOSE = "M6 6 L18 18 M18 6 L6 18"
    const val SHUFFLE = "M4 7 L8 7 L16 17 L20 17 M4 17 L8 17 L10 14.5 M14 9.5 L16 7 L20 7 M17 4 L20 7 L17 10 M17 14 L20 17 L17 20"
    const val FOCUS = "M4 9 L4 4 L9 4 M15 4 L20 4 L20 9 M20 15 L20 20 L15 20 M9 20 L4 20 L4 15"
    const val MAIL = "M4 6 L20 6 L20 18 L4 18 Z M4 7 L12 13 L20 7"
    const val TARGET = "M12 3 C24 3 24 21 12 21 C0 21 0 3 12 3 Z M12 8 C17 8 17 16 12 16 C7 16 7 8 12 8 Z"
    const val LEAF = "M5 19 C5 9 11 4 20 4 C20 14 15 19 5 19 Z M5 19 L14 10"
    const val MOON = "M20 15 C13 18 6 11 9 4 C4 6 2 12 5 17 C9 23 18 21 20 15 Z"
    const val SPARK = "M12 3 L14 10 L21 12 L14 14 L12 21 L10 14 L3 12 L10 10 Z"
    const val HEART = "M12 20 C2 13 3 5 8 5 C10 5 11.5 6.5 12 8 C12.5 6.5 14 5 16 5 C21 5 22 13 12 20 Z"
    const val SUN = "M12 8 C17 8 17 16 12 16 C7 16 7 8 12 8 Z M12 2 L12 5 M12 19 L12 22 M2 12 L5 12 M19 12 L22 12 M5 5 L7 7 M17 17 L19 19 M5 19 L7 17 M17 7 L19 5"
    const val CLOUD = "M7 18 C2 18 2 11 7 11 C8 4 18 5 17 11 C22 11 22 18 17 18 Z"
    const val RAIN = "M7 14 C2 14 2 8 7 8 C8 2 18 3 17 8 C22 8 22 14 17 14 Z M8 17 L7 20 M13 17 L12 20 M18 17 L17 20"
    const val STORM = "M7 13 C2 13 2 7 7 7 C8 1 18 2 17 7 C22 7 22 13 17 13 M13 11 L9 17 L13 17 L11 22"
    const val SNOW = "M12 3 L12 21 M4 7.5 L20 16.5 M4 16.5 L20 7.5"
    const val PLACE = "M12 21 C4 13 5 3 12 3 C19 3 20 13 12 21 Z M12 7 C15 7 15 11 12 11 C9 11 9 7 12 7 Z"
    const val FOLDER = "M4 6 L10 6 L12 8 L20 8 L20 19 L4 19 Z"
}

private val cache = HashMap<String, ImageVector>()

fun lineIcon(path: String): ImageVector = cache.getOrPut(path) {
    ImageVector.Builder(
        name = "line", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    ).build()
}

@Composable
fun LineIcon(path: String, tint: Color, size: Dp = 20.dp, label: String? = null, modifier: Modifier = Modifier) {
    val icon = remember(path) { lineIcon(path) }
    Icon(icon, contentDescription = label, modifier = modifier.size(size), tint = tint)
}

/** key is what gets saved in an entry. Keys match older versions so old moods still show. */
class Mood(val key: String, val name: String, val color: Color)

val Moods = listOf(
    Mood("\uD83D\uDE0A", "Happy", Color(0xFFE9A93B)),
    Mood("\uD83E\uDD70", "Loved", Color(0xFFD9648A)),
    Mood("\uD83D\uDE0C", "Calm", Color(0xFF5B9A78)),
    Mood("\uD83E\uDD29", "Excited", Color(0xFFDF7A3F)),
    Mood("\uD83D\uDE34", "Tired", Color(0xFF8A84A8)),
    Mood("\uD83D\uDE22", "Sad", Color(0xFF5A86C2)),
    Mood("\uD83D\uDE30", "Anxious", Color(0xFF8E6BB8)),
    Mood("\uD83D\uDE21", "Angry", Color(0xFFC4503E))
)

fun moodOf(key: String): Mood? = Moods.firstOrNull { it.key == key }

@Composable
fun MoodFace(mood: Mood, size: Dp = 26.dp) {
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 24f
        val ink = Color(0xFF2B2430)
        val pen = Stroke(1.6f * u, cap = StrokeCap.Round)
        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(ink, at(x1, y1), at(x2, y2), 1.6f * u, StrokeCap.Round)
        fun arc(x: Float, y: Float, w: Float, h: Float, start: Float, sweep: Float) =
            drawArc(ink, start, sweep, false, at(x, y), Size(w * u, h * u), style = pen)
        fun dot(x: Float, y: Float) = drawCircle(ink, 1.3f * u, at(x, y))

        drawCircle(mood.color, 11f * u, at(12f, 12f))
        when (mood.name) {
            "Happy" -> { dot(8.5f, 10f); dot(15.5f, 10f); arc(7.5f, 9f, 9f, 8f, 20f, 140f) }
            "Loved" -> { arc(6.5f, 8.5f, 4f, 3f, 180f, 180f); arc(13.5f, 8.5f, 4f, 3f, 180f, 180f); arc(8f, 10f, 8f, 7f, 20f, 140f) }
            "Calm" -> { line(7f, 10f, 10f, 10f); line(14f, 10f, 17f, 10f); arc(8.5f, 11f, 7f, 5f, 30f, 120f) }
            "Excited" -> { dot(8.5f, 9.5f); dot(15.5f, 9.5f); drawArc(ink, 0f, 180f, true, at(7.5f, 10f), Size(9f * u, 8f * u)) }
            "Tired" -> { line(7f, 10.5f, 10f, 10.5f); line(14f, 10.5f, 17f, 10.5f); drawCircle(ink, 2f * u, at(12f, 16f), style = pen) }
            "Sad" -> { dot(8.5f, 10f); dot(15.5f, 10f); arc(8f, 14.5f, 8f, 6f, 200f, 140f) }
            "Anxious" -> { dot(8.5f, 10f); dot(15.5f, 10f); line(8f, 16f, 10f, 15f); line(10f, 15f, 12f, 16f); line(12f, 16f, 14f, 15f); line(14f, 15f, 16f, 16f) }
            else -> { line(6.5f, 8f, 10.5f, 10f); line(17.5f, 8f, 13.5f, 10f); dot(9f, 11.5f); dot(15f, 11.5f); arc(8.5f, 15f, 7f, 5f, 200f, 140f) }
        }
    }
}

class Weather(val key: String, val name: String, val icon: String)

val Weathers = listOf(
    Weather("sun", "Sunny", Ic.SUN),
    Weather("cloud", "Cloudy", Ic.CLOUD),
    Weather("rain", "Rainy", Ic.RAIN),
    Weather("storm", "Stormy", Ic.STORM),
    Weather("snow", "Cold", Ic.SNOW)
)

fun weatherOf(key: String): Weather? = Weathers.firstOrNull { it.key == key }
