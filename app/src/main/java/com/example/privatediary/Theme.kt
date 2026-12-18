@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.privatediary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Palette(
    val name: String,
    val bg: Color, val bg2: Color, val card: Color,
    val bar: Color, val barText: Color,
    val ink: Color, val soft: Color,
    val accent: Color, val accent2: Color,
    val border: Color, val dark: Boolean,
    val paper: Boolean = false
)

val Palettes = listOf(
    Palette(
        "Lavender Dream",
        Color(0xFFEFE6FF), Color(0xFFFBE3F3), Color(0xFFFFF9FF),
        Color(0xFFF2B5DF), Color(0xFF5B3A78),
        Color(0xFF4A3463), Color(0xFF8E78A8),
        Color(0xFFB48CE8), Color(0xFFF7A8D6),
        Color(0xFF9C7CC4), false
    ),
    Palette(
        "Strawberry Milk",
        Color(0xFFFFEEF3), Color(0xFFFFDDE8), Color(0xFFFFF9FB),
        Color(0xFFFFB3CB), Color(0xFF7A2E4D),
        Color(0xFF5E2A40), Color(0xFFA8708A),
        Color(0xFFFF8FB1), Color(0xFFFFC27A),
        Color(0xFFD9749A), false
    ),
    Palette(
        "Night Sky",
        Color(0xFF1E1B3A), Color(0xFF2F2A5C), Color(0xFF2A2650),
        Color(0xFF6C5FC7), Color(0xFFF3EEFF),
        Color(0xFFEDE7FF), Color(0xFFB3A8E0),
        Color(0xFF9C8CFF), Color(0xFFFF9ED2),
        Color(0xFF8A7FE0), true
    ),
    Palette(
        "Paper & Ink",
        Color(0xFFF7F1E5), Color(0xFFF1E8D6), Color(0xFFFFFCF5),
        Color(0xFFE9DCC3), Color(0xFF4A3B2A),
        Color(0xFF2E2A25), Color(0xFF8A7F70),
        Color(0xFFC8553D), Color(0xFFE8B86D),
        Color(0xFF6B5B45), false, true
    ),
    Palette(
        "Ink Night",
        Color(0xFF17161A), Color(0xFF1F1D24), Color(0xFF24222B),
        Color(0xFF3A3547), Color(0xFFEDE6D8),
        Color(0xFFEDE6D8), Color(0xFF9A93A6),
        Color(0xFFE5896B), Color(0xFFD9B76E),
        Color(0xFF6E6880), true, true
    )
)

val LocalPalette = staticCompositionLocalOf { Palettes[0] }

fun onAccent(p: Palette): Color =
    if (p.dark) Color(0xFF1E1B3A) else if (p.paper) Color(0xFF2E2A25) else Color(0xFF4A2A55)

private val mono = FontFamily.Serif
private val base = Typography()
val cuteTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = mono),
    displayMedium = base.displayMedium.copy(fontFamily = mono),
    displaySmall = base.displaySmall.copy(fontFamily = mono),
    headlineLarge = base.headlineLarge.copy(fontFamily = mono),
    headlineMedium = base.headlineMedium.copy(fontFamily = mono),
    headlineSmall = base.headlineSmall.copy(fontFamily = mono),
    titleLarge = base.titleLarge.copy(fontFamily = mono),
    titleMedium = base.titleMedium.copy(fontFamily = mono),
    titleSmall = base.titleSmall.copy(fontFamily = mono),
    bodyLarge = base.bodyLarge.copy(fontFamily = mono),
    bodyMedium = base.bodyMedium.copy(fontFamily = mono),
    bodySmall = base.bodySmall.copy(fontFamily = mono),
    labelLarge = base.labelLarge.copy(fontFamily = mono),
    labelMedium = base.labelMedium.copy(fontFamily = mono),
    labelSmall = base.labelSmall.copy(fontFamily = mono)
)

@Composable
fun DiaryTheme(p: Palette, content: @Composable () -> Unit) {
    val onAcc = if (p.dark) Color(0xFF1E1B3A) else Color.White
    val scheme = if (p.dark) {
        darkColorScheme(
            primary = p.accent, onPrimary = onAcc,
            primaryContainer = p.bar, onPrimaryContainer = p.barText,
            secondary = p.accent2, background = p.bg, onBackground = p.ink,
            surface = p.card, onSurface = p.ink,
            surfaceVariant = p.card, onSurfaceVariant = p.soft,
            outline = p.border, error = Color(0xFFFF8A9B)
        )
    } else {
        lightColorScheme(
            primary = p.accent, onPrimary = onAcc,
            primaryContainer = p.bar, onPrimaryContainer = p.barText,
            secondary = p.accent2, background = p.bg, onBackground = p.ink,
            surface = p.card, onSurface = p.ink,
            surfaceVariant = p.card, onSurfaceVariant = p.soft,
            outline = p.border, error = Color(0xFFD6405F)
        )
    }
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = cuteTypography, content = content)
    }
}

// ---------- helpers ----------

fun fmt(ts: Long): String =
    SimpleDateFormat("EEE, d MMM yyyy · HH:mm", Locale.getDefault()).format(Date(ts))

fun fmtDay(ts: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(ts))

fun dayKey(ts: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(ts))

fun isSealed(e: Entry): Boolean = e.revealAt > System.currentTimeMillis()

fun wordCount(s: String): Int = s.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

val Moods = listOf("😊", "🥰", "😌", "🤩", "😴", "😢", "😰", "😡")

val Prompts = listOf(
    "What made me smile today?",
    "What do I want to remember about this season of my life?",
    "Something I'm proud of lately…",
    "A tiny thing I'm grateful for right now.",
    "If today had a colour, what would it be and why?",
    "What is my heart asking for today?",
    "Describe a place where I feel safe.",
    "A message I'd send to myself a year ago.",
    "What did I learn this week?",
    "Three things I'm looking forward to.",
    "Who made my day better, and how?",
    "What would a perfect lazy day look like?",
    "Something I want to let go of.",
    "A song that's stuck in my head, and why."
)

fun todaysPrompt(): String = Prompts[(LocalDate.now().toEpochDay() % Prompts.size).toInt()]

class Template(val emoji: String, val name: String, val title: String, val body: String)

val Templates = listOf(
    Template("🌸", "Daily", "Today",
        "Today I feel…\n\nThree things that happened:\n1. \n2. \n3. \n\nTomorrow I want to…\n"),
    Template("🍓", "Gratitude", "Grateful for",
        "Three things I'm grateful for:\n1. \n2. \n3. \n\nSomeone I appreciate and why:\n"),
    Template("🎯", "Goals", "My goals",
        "Goal:\n\nWhy it matters to me:\n\nSmall steps:\n☐ \n☐ \n☐ \n"),
    Template("🌙", "Dream", "Dream journal",
        "Where was I?\n\nWho was there?\n\nWhat happened?\n\nHow did it feel?\n"),
    Template("🧠", "Brain dump", "Brain dump", "Everything on my mind, no rules:\n\n"),
    Template("💌", "Letter to future me", "Dear future me",
        "Dear future me,\n\nRight now I'm feeling…\n\nI hope that by the time you read this…\n\nLove,\nme\n")
)

/** Squishy press animation + soft pop sound. */
@Composable
fun Modifier.bouncyClick(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.92f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = src, indication = null, enabled = enabled) {
            Sfx.pop()
            onClick()
        }
}

/** Fades + slides content in after a small staggered delay. */
@Composable
fun Appear(index: Int, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 80L)
        shown = true
    }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(400)) + slideInVertically(tween(400)) { it / 6 } + expandVertically(tween(400))
    ) { content() }
}

// ---------- animated dreamy sky ----------

@Composable
fun DreamBackground(animated: Boolean) {
    if (LocalPalette.current.paper) PaperBackground() else DreamSky(animated)
}

@Composable
fun PaperBackground() {
    val p = LocalPalette.current
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(p.bg, p.bg2)))
        val gap = 30.dp.toPx()
        val line = p.border.copy(alpha = if (p.dark) 0.14f else 0.16f)
        var y = gap * 2
        while (y < size.height) {
            drawLine(line, Offset(0f, y), Offset(size.width, y), 1f)
            y += gap
        }
        val mx = 8.dp.toPx()
        drawLine(
            Color(0xFFD9776B).copy(alpha = if (p.dark) 0.25f else 0.35f),
            Offset(mx, 0f), Offset(mx, size.height), 1.5f
        )
    }
}

@Composable
private fun DreamSky(animated: Boolean) {
    val p = LocalPalette.current
    val phase: State<Float> = if (animated) {
        rememberInfiniteTransition(label = "sky").animateFloat(
            0f, 1f, infiniteRepeatable(tween(40000, easing = LinearEasing)), label = "ph"
        )
    } else {
        remember { mutableStateOf(0f) }
    }
    val stars = remember {
        val r = kotlin.random.Random(5)
        List(48) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 1.6f) }
    }
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val a = (phase.value * 2.0 * PI).toFloat()
        drawRect(Brush.verticalGradient(listOf(p.bg, p.bg2)))
        val br = w * 0.8f
        val c1 = Offset(w * 0.15f + 50f * sin(a), h * 0.12f + 40f * cos(a))
        val c2 = Offset(w * 0.9f + 40f * cos(a), h * 0.45f + 50f * sin(a))
        val c3 = Offset(w * 0.3f + 60f * sin(a), h * 0.95f + 30f * cos(a))
        drawCircle(
            Brush.radialGradient(listOf(p.accent.copy(alpha = 0.40f), Color.Transparent), center = c1, radius = br),
            radius = br, center = c1
        )
        drawCircle(
            Brush.radialGradient(listOf(p.accent2.copy(alpha = 0.35f), Color.Transparent), center = c2, radius = br),
            radius = br, center = c2
        )
        drawCircle(
            Brush.radialGradient(listOf(p.bar.copy(alpha = 0.55f), Color.Transparent), center = c3, radius = br),
            radius = br, center = c3
        )
        val sc = if (p.dark) Color.White else p.accent
        val base = if (p.dark) 0.9f else 0.55f
        for (s in stars) {
            val tw = 0.3f + 0.7f * (0.5f + 0.5f * sin(a * 20f + s[2] * 6.2832f))
            val x = s[0] * w
            val y = s[1] * h
            val r = s[3] * density * 2f
            val col = sc.copy(alpha = tw * base)
            drawLine(col, Offset(x - r, y), Offset(x + r, y), 1.5f)
            drawLine(col, Offset(x, y - r), Offset(x, y + r), 1.5f)
            drawCircle(col, r * 0.35f, Offset(x, y))
        }
    }
}

// ---------- cute building blocks ----------

@Composable
fun PixelWindow(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(12.dp)
    val m = if (onClick != null) modifier.bouncyClick { onClick() } else modifier
    if (p.paper) {
        val sh = RoundedCornerShape(8.dp)
        Column(
            m.fillMaxWidth().clip(sh).border(1.dp, p.border.copy(alpha = 0.45f), sh)
                .background(p.card).padding(14.dp)
        ) {
            Text(
                title.removeSuffix(".exe").removeSuffix(".txt").replace('_', ' ').uppercase(),
                fontSize = 10.sp, color = p.soft, letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Bold, maxLines = 1
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
        return
    }
    Column(
        m.fillMaxWidth()
            .drawBehind {
                val o = 5.dp.toPx()
                drawRoundRect(
                    p.border.copy(alpha = 0.35f),
                    topLeft = Offset(o, o), size = size, cornerRadius = CornerRadius(12.dp.toPx())
                )
            }
            .clip(shape)
            .border(2.dp, p.border, shape)
            .background(p.card.copy(alpha = 0.95f))
    ) {
        Row(
            Modifier.fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(p.bar, p.accent2.copy(alpha = 0.55f))))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "♡ $title", Modifier.weight(1f),
                color = p.barText, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) {
                    Box(Modifier.size(9.dp).clip(CircleShape).border(1.5.dp, p.barText, CircleShape))
                }
            }
        }
        Column(Modifier.padding(12.dp)) { content() }
    }
}

@Composable
fun CuteButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .bouncyClick(enabled = enabled, onClick = onClick)
            .clip(shape)
            .border(2.dp, p.border, shape)
            .background(
                if (enabled) Brush.horizontalGradient(listOf(p.accent2, p.accent))
                else Brush.horizontalGradient(listOf(p.soft, p.soft))
            )
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = onAccent(p), fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun CuteChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .bouncyClick(onClick = onClick)
            .clip(shape)
            .border(1.5.dp, p.border, shape)
            .background(if (selected) p.accent2 else p.card.copy(alpha = 0.9f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text, fontSize = 12.sp, color = if (selected) onAccent(p) else p.ink)
    }
}

@Composable
fun PixelBar(fraction: Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier.fillMaxWidth().height(12.dp).clip(shape)
            .border(2.dp, p.border, shape).background(p.bg)
    ) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(p.accent2, p.accent)))
        )
    }
}

@Composable
fun SectionLabel(text: String) {
    val p = LocalPalette.current
    Text(text, color = p.soft, fontSize = 12.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun CuteField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    password: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current
) {
    val p = LocalPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = singleLine,
        shape = RoundedCornerShape(14.dp),
        textStyle = textStyle,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = p.card.copy(alpha = 0.65f),
            unfocusedContainerColor = p.card.copy(alpha = 0.5f)
        ),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = if (password) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
        modifier = modifier
    )
}

// ---------- coin reward toast ----------

@Composable
fun RewardHost(app: AppState) {
    val p = LocalPalette.current
    val current = app.toasts.firstOrNull()
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(current) {
        if (current != null) {
            Sfx.play(if (current.levelUp) Sfx.LEVEL else Sfx.COIN)
            visible = true
            delay(2300)
            visible = false
            delay(400)
            app.popToast()
        }
    }

    Box(Modifier.fillMaxSize().padding(top = 56.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            visible = visible && current != null,
            enter = fadeIn(tween(250)) +
                slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { -it },
            exit = fadeOut(tween(300)) + slideOutVertically(tween(300)) { -it }
        ) {
            val spin by rememberInfiniteTransition(label = "toastcoin").animateFloat(
                0f, 360f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "spin"
            )
            val shape = RoundedCornerShape(50)
            Row(
                Modifier.clip(shape).border(2.dp, p.border, shape).background(p.card)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (current?.levelUp == true) "🎉" else "🪙",
                    fontSize = 26.sp,
                    modifier = Modifier.graphicsLayer { rotationY = spin; cameraDistance = 14f * density }
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(current?.label ?: "", fontSize = 12.sp, color = p.soft)
                    if ((current?.coins ?: 0) > 0) {
                        Text("+${current?.coins} coins", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = p.ink)
                    }
                }
            }
        }
    }
}
