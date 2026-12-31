@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.privatediary

import androidx.compose.ui.draw.shadow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
        "Lavender",
        Color(0xFFEFE6FF), Color(0xFFFBE3F3), Color(0xFFFFF9FF),
        Color(0xFFF2B5DF), Color(0xFF5B3A78),
        Color(0xFF4A3463), Color(0xFF8E78A8),
        Color(0xFFB48CE8), Color(0xFFF7A8D6),
        Color(0xFF9C7CC4), false
    ),
    Palette(
        "Rose",
        Color(0xFFFFEEF3), Color(0xFFFFDDE8), Color(0xFFFFF9FB),
        Color(0xFFFFB3CB), Color(0xFF7A2E4D),
        Color(0xFF5E2A40), Color(0xFFA8708A),
        Color(0xFFFF8FB1), Color(0xFFFFC27A),
        Color(0xFFD9749A), false
    ),
    Palette(
        "Midnight",
        Color(0xFF1E1B3A), Color(0xFF2F2A5C), Color(0xFF2A2650),
        Color(0xFF6C5FC7), Color(0xFFF3EEFF),
        Color(0xFFEDE7FF), Color(0xFFB3A8E0),
        Color(0xFF9C8CFF), Color(0xFFFF9ED2),
        Color(0xFF8A7FE0), true
    ),
    Palette(
        "Paper & Ink",
        Color(0xFFF5F0E8), Color(0xFFEEE7DB), Color(0xFFFFFDF9),
        Color(0xFFE9DCC3), Color(0xFF4A3B2A),
        Color(0xFF29241F), Color(0xFF80756A),
        Color(0xFFB0503A), Color(0xFFF2DCBB),
        Color(0xFF8A7760), false, true
    ),
    Palette(
        "Ink Night",
        Color(0xFF17161A), Color(0xFF1F1D24), Color(0xFF24222B),
        Color(0xFF3A3547), Color(0xFFEDE6D8),
        Color(0xFFEDE6D8), Color(0xFF9A93A6),
        Color(0xFFE5896B), Color(0xFFD9B76E),
        Color(0xFF6E6880), true, true
    ),
    Palette(
        "Forest",
        Color(0xFFEFF3EC), Color(0xFFE4EBDF), Color(0xFFFBFDF9),
        Color(0xFFD3E0CC), Color(0xFF2E4230),
        Color(0xFF233024), Color(0xFF6E7F6D),
        Color(0xFF4F7F57), Color(0xFFB9D3A9),
        Color(0xFF5E7A5E), false, true
    ),
    Palette(
        "Ocean",
        Color(0xFFEDF4F8), Color(0xFFDFEBF3), Color(0xFFFAFDFF),
        Color(0xFFCADFEC), Color(0xFF1F3F55),
        Color(0xFF1C2F3D), Color(0xFF66808F),
        Color(0xFF2F7AA8), Color(0xFFA8D2E8),
        Color(0xFF4C7C99), false, true
    ),
    Palette(
        "Graphite",
        Color(0xFF121315), Color(0xFF191B1E), Color(0xFF202328),
        Color(0xFF31363D), Color(0xFFE8EAED),
        Color(0xFFE8EAED), Color(0xFF9AA0A8),
        Color(0xFF8AB4F8), Color(0xFF5F7FB0),
        Color(0xFF6B737D), true, true
    )
)

val LocalPalette = staticCompositionLocalOf { Palettes[0] }

fun onAccent(p: Palette): Color =
    if (p.dark) Color(0xFF1E1B3A) else if (p.paper) Color(0xFF2E2A25) else Color(0xFF4A2A55)

private val mono = FontFamily.SansSerif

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

class Template(val icon: String, val name: String, val title: String, val body: String)

val Templates = listOf(
    Template(Ic.SUN, "Daily", "Today",
        "Today I feel…\n\nThree things that happened:\n1. \n2. \n3. \n\nTomorrow I want to…\n"),
    Template(Ic.HEART, "Gratitude", "Grateful for",
        "Three things I'm grateful for:\n1. \n2. \n3. \n\nSomeone I appreciate and why:\n"),
    Template(Ic.TARGET, "Goals", "My goals",
        "Goal:\n\nWhy it matters to me:\n\nSmall steps:\n☐ \n☐ \n☐ \n"),
    Template(Ic.MOON, "Dream", "Dream journal",
        "Where was I?\n\nWho was there?\n\nWhat happened?\n\nHow did it feel?\n"),
    Template(Ic.SPARK, "Brain dump", "Brain dump", "Everything on my mind, no rules:\n\n"),
    Template(Ic.MAIL, "Future letter", "Dear future me",
        "Dear future me,\n\nRight now I'm feeling…\n\nI hope that by the time you read this…\n\nFrom me\n"),
    Template(Ic.LEAF, "Reflection", "Weekly reflection",
        "What went well:\n\nWhat was hard:\n\nWhat I learned:\n\nNext week I will:\n☐ \n"),
    Template(Ic.BOOK, "Study log", "Study log",
        "Subject:\n\nWhat I covered:\n\nStill unclear:\n\nNext session:\n☐ \n"),
    Template(Ic.PLACE, "Travel", "A trip to",
        "Where I went:\n\nWho with:\n\nBest moment:\n\nSomething to remember:\n")
)

val Quotes = listOf(
    "Small notes today become big memories later.",
    "Write it as it was, not as it should have been.",
    "One honest line is enough for a page.",
    "You do not need a special day to write about one.",
    "Noticing something is the first way of keeping it.",
    "A messy page still counts.",
    "What felt ordinary today may matter next year.",
    "Put the thought down and give your mind some room.",
    "Progress is easier to see when you have written it.",
    "Begin with where you are."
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

// ---------- background ----------

@Composable
fun DiaryBackground(ruled: Boolean) {
    val p = LocalPalette.current
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(p.bg, p.bg2)))
        if (ruled) {
            val gap = 30.dp.toPx()
            val line = p.border.copy(alpha = 0.13f)
            var y = gap * 2
            while (y < size.height) {
                drawLine(line, Offset(0f, y), Offset(size.width, y), 1f)
                y += gap
            }
        }
    }
}

// ---------- cute building blocks ----------

@Composable
fun Panel(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.fillMaxWidth().shadow(3.dp, shape).clip(shape).background(p.card).padding(18.dp)
    ) {
        if (title.isNotEmpty()) {
            SectionLabel(title)
            Spacer(Modifier.height(12.dp))
        }
        content()
    }
}

@Composable
fun CuteButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: String? = null
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    val fg = if (p.dark) Color(0xFF15131C) else Color.White
    val fill = if (p.accent.red + p.accent.green + p.accent.blue > 2.0f) onAccent(p) else fg
    Row(
        modifier
            .bouncyClick(enabled = enabled, onClick = onClick)
            .clip(shape)
            .background(if (enabled) p.accent else p.soft)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            LineIcon(icon, fill, 16.dp)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = fill, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun CuteChip(text: String, selected: Boolean, icon: String? = null, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    val fg = if (selected) onAccent(p) else p.ink
    Row(
        Modifier
            .bouncyClick(onClick = onClick)
            .clip(shape)
            .border(1.dp, p.border.copy(alpha = if (selected) 0.8f else 0.35f), shape)
            .background(if (selected) p.accent2 else p.card)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) LineIcon(icon, fg, 15.dp)
        if (icon != null && text.isNotEmpty()) Spacer(Modifier.width(5.dp))
        if (text.isNotEmpty()) Text(text, fontSize = 12.sp, color = fg)
    }
}

/** A square button that only shows an icon. */
@Composable
fun IconChip(icon: String, label: String, selected: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    Box(
        Modifier.bouncyClick(onClick = onClick).clip(shape)
            .background(if (selected) p.accent2 else p.card)
            .border(1.dp, p.border.copy(alpha = 0.35f), shape)
            .padding(8.dp)
    ) {
        LineIcon(icon, if (selected) onAccent(p) else p.ink, 18.dp, label)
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
    Text(
        text.uppercase(), color = p.soft, fontSize = 11.sp,
        fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp
    )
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
