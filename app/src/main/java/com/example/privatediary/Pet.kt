@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.privatediary

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

val PetColors = listOf(
    Color(0xFFFFB5D8), Color(0xFFB8A6FF), Color(0xFF9FE3D0),
    Color(0xFFFFD48A), Color(0xFF9CCBFF), Color(0xFFF2EEFF)
)
val SpeciesNames = listOf("Cat", "Bunny", "Bear", "Ghost")
val StageNames = listOf("Egg", "Baby", "Teen", "Grown-up")

class Acc(val id: Int, val name: String, val emoji: String, val cost: Int)

val Accs = listOf(
    Acc(1, "Bow", "🎀", 20),
    Acc(4, "Flower", "🌸", 25),
    Acc(2, "Party hat", "🥳", 30),
    Acc(3, "Glasses", "🤓", 40),
    Acc(5, "Crown", "👑", 100)
)

class Food(val emoji: String, val name: String, val cost: Int, val full: Int, val joy: Int)

val Foods = listOf(
    Food("🍓", "Berry", 2, 10, 5),
    Food("🍙", "Rice ball", 5, 30, 5),
    Food("🍰", "Cake", 15, 25, 30),
    Food("⭐", "Star candy", 30, 40, 50)
)

/** 0 = sleepy, 1 = calm, 2 = happy */
fun petMood(full: Int, joy: Int): Int = when {
    joy < 30 || full < 25 -> 0
    joy >= 60 && full >= 40 -> 2
    else -> 1
}

// ------------------------------------------------------------ drawing (200 x 200 space)

private val ink = Color(0xFF3B2A4A)
private val blushC = Color(0xFFFF8FB1)

@Composable
fun PetCanvas(
    species: Int, body: Color, stage: Int, acc: Int, mood: Int,
    blink: () -> Float, squash: () -> Float, wob: () -> Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val k = size.width / 200f
        scale(k, Offset.Zero) {
            drawPet(species, body, stage, acc, mood, blink(), squash(), wob())
        }
    }
}

private fun DrawScope.drawPet(
    species: Int, body: Color, stage: Int, acc: Int, mood: Int,
    blink: Float, squash: Float, wob: Float
) {
    drawOval(Color.Black.copy(alpha = 0.12f), Offset(40f, 166f), Size(120f, 18f))
    if (stage == 0) {
        drawEgg(body, wob)
        return
    }
    val sc = when (stage) {
        1 -> 0.7f
        2 -> 0.86f
        else -> 1f
    }
    val ground = Offset(100f, 174f)
    scale(sc, ground) {
        scale(1f / squash, squash, ground) {
            drawCreature(species, body, stage, acc, mood, blink)
        }
    }
}

private fun DrawScope.drawEgg(body: Color, wob: Float) {
    rotate(wob, Offset(100f, 170f)) {
        drawOval(
            Brush.verticalGradient(listOf(Color.White, lerp(Color.White, body, 0.55f)), startY = 40f, endY = 172f),
            Offset(58f, 42f), Size(84f, 128f)
        )
        drawOval(Color.White.copy(alpha = 0.6f), Offset(74f, 60f), Size(14f, 26f))
        drawCircle(body.copy(alpha = 0.85f), 9f, Offset(112f, 78f))
        drawCircle(body.copy(alpha = 0.85f), 12f, Offset(118f, 112f))
        drawCircle(body.copy(alpha = 0.85f), 8f, Offset(84f, 134f))
        val crack = Path().apply {
            moveTo(70f, 98f); lineTo(84f, 108f); lineTo(76f, 120f); lineTo(92f, 128f)
        }
        drawPath(crack, Color(0xFF8A6A86), style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.sparkle(cx: Float, cy: Float, r: Float, c: Color) {
    drawLine(c, Offset(cx - r, cy), Offset(cx + r, cy), 3f, StrokeCap.Round)
    drawLine(c, Offset(cx, cy - r), Offset(cx, cy + r), 3f, StrokeCap.Round)
}

private fun DrawScope.drawCreature(species: Int, body: Color, stage: Int, acc: Int, mood: Int, blink: Float) {
    val dark = lerp(body, Color.Black, 0.12f)
    val light = lerp(body, Color.White, 0.4f)
    val pink = Color(0xFFFF9EC4)
    translate(0f, if (species == 3) -8f else 0f) {
        // ears
        when (species) {
            0 -> {
                val l = Path().apply { moveTo(50f, 96f); lineTo(56f, 38f); lineTo(98f, 72f); close() }
                val r = Path().apply { moveTo(150f, 96f); lineTo(144f, 38f); lineTo(102f, 72f); close() }
                drawPath(l, body); drawPath(r, body)
                val li = Path().apply { moveTo(60f, 86f); lineTo(63f, 54f); lineTo(88f, 76f); close() }
                val ri = Path().apply { moveTo(140f, 86f); lineTo(137f, 54f); lineTo(112f, 76f); close() }
                drawPath(li, pink); drawPath(ri, pink)
            }
            1 -> {
                rotate(-10f, Offset(74f, 82f)) {
                    drawOval(body, Offset(60f, 6f), Size(28f, 82f))
                    drawOval(pink, Offset(66f, 18f), Size(16f, 56f))
                }
                rotate(10f, Offset(126f, 82f)) {
                    drawOval(body, Offset(112f, 6f), Size(28f, 82f))
                    drawOval(pink, Offset(118f, 18f), Size(16f, 56f))
                }
            }
            2 -> {
                drawCircle(body, 19f, Offset(58f, 76f)); drawCircle(pink, 9f, Offset(58f, 76f))
                drawCircle(body, 19f, Offset(142f, 76f)); drawCircle(pink, 9f, Offset(142f, 76f))
            }
        }
        // tail
        when (species) {
            0 -> rotate(-35f, Offset(156f, 138f)) { drawOval(body, Offset(148f, 130f), Size(36f, 16f)) }
            1 -> drawCircle(Color.White, 11f, Offset(160f, 152f))
            2 -> drawCircle(body, 9f, Offset(160f, 150f))
        }
        // feet
        if (species != 3) {
            drawOval(dark, Offset(58f, 162f), Size(30f, 16f))
            drawOval(dark, Offset(112f, 162f), Size(30f, 16f))
        }
        // body
        if (species == 3) {
            drawOval(
                Brush.verticalGradient(listOf(light, body), startY = 52f, endY = 168f),
                Offset(42f, 52f), Size(116f, 116f)
            )
            for (x in listOf(62f, 100f, 138f)) drawCircle(body, 16f, Offset(x, 164f))
        } else {
            drawOval(
                Brush.verticalGradient(listOf(light, body), startY = 64f, endY = 172f),
                Offset(40f, 64f), Size(120f, 108f)
            )
        }
        // arms
        val up = if (mood == 2) 35f else 10f
        rotate(up, Offset(44f, 118f)) { drawOval(dark, Offset(30f, 112f), Size(20f, 34f)) }
        rotate(-up, Offset(156f, 118f)) { drawOval(dark, Offset(150f, 112f), Size(20f, 34f)) }
        // belly
        drawOval(Color.White.copy(alpha = 0.45f), Offset(68f, 114f), Size(64f, 50f))
        // face
        val k = if (stage == 1) 1.2f else 1f
        val eyeY = 104f
        for (x in listOf(78f, 122f)) {
            if (mood == 2) {
                drawArc(ink, 180f, 180f, false, Offset(x - 8f, eyeY - 6f), Size(16f, 14f), style = Stroke(4f, cap = StrokeCap.Round))
            } else if (mood == 0 || blink < 0.3f) {
                drawLine(ink, Offset(x - 8f, eyeY), Offset(x + 8f, eyeY + 1f), 4f, StrokeCap.Round)
            } else {
                drawOval(ink, Offset(x - 7f * k, eyeY - 9f * k * blink), Size(14f * k, 18f * k * blink))
                drawCircle(Color.White, 3f * k, Offset(x + 2f, eyeY - 4f))
            }
        }
        drawCircle(blushC.copy(alpha = 0.45f), 9f, Offset(64f, 124f))
        drawCircle(blushC.copy(alpha = 0.45f), 9f, Offset(136f, 124f))
        when (mood) {
            2 -> {
                drawArc(ink, 0f, 180f, true, Offset(90f, 114f), Size(20f, 16f))
                drawCircle(pink, 4f, Offset(100f, 127f))
            }
            0 -> drawCircle(ink, 3f, Offset(100f, 123f))
            else -> drawArc(ink, 20f, 140f, false, Offset(92f, 114f), Size(16f, 10f), style = Stroke(3f, cap = StrokeCap.Round))
        }
        if (stage == 3) {
            val gold = Color(0xFFFFD34D)
            sparkle(26f, 70f, 8f, gold); sparkle(176f, 58f, 8f, gold); sparkle(172f, 146f, 6f, gold)
        }
        drawAcc(acc)
    }
}

private fun DrawScope.drawAcc(acc: Int) {
    when (acc) {
        1 -> {
            val c = Color(0xFFFF6B9A)
            val a = Path().apply { moveTo(140f, 78f); lineTo(120f, 66f); lineTo(120f, 90f); close() }
            val b = Path().apply { moveTo(140f, 78f); lineTo(160f, 66f); lineTo(160f, 90f); close() }
            drawPath(a, c); drawPath(b, c); drawCircle(Color(0xFFE0457A), 6f, Offset(140f, 78f))
        }
        2 -> rotate(-8f, Offset(100f, 68f)) {
            val hat = Path().apply { moveTo(100f, 10f); lineTo(76f, 72f); lineTo(124f, 72f); close() }
            drawPath(hat, Color(0xFFFFB84D))
            drawLine(Color.White, Offset(90f, 40f), Offset(110f, 40f), 4f, StrokeCap.Round)
            drawLine(Color.White, Offset(84f, 56f), Offset(116f, 56f), 4f, StrokeCap.Round)
            drawCircle(Color.White, 7f, Offset(100f, 10f))
        }
        3 -> {
            drawCircle(Color(0xFF9CCBFF).copy(alpha = 0.25f), 15f, Offset(78f, 104f))
            drawCircle(Color(0xFF9CCBFF).copy(alpha = 0.25f), 15f, Offset(122f, 104f))
            drawCircle(ink, 15f, Offset(78f, 104f), style = Stroke(3.5f))
            drawCircle(ink, 15f, Offset(122f, 104f), style = Stroke(3.5f))
            drawLine(ink, Offset(93f, 104f), Offset(107f, 104f), 3.5f, StrokeCap.Round)
        }
        4 -> {
            for (i in 0 until 5) {
                val ang = Math.toRadians(i * 72.0)
                drawCircle(
                    Color(0xFFFFA6CF), 6f,
                    Offset(62f + 9f * Math.cos(ang).toFloat(), 74f + 9f * Math.sin(ang).toFloat())
                )
            }
            drawCircle(Color(0xFFFFE066), 5f, Offset(62f, 74f))
        }
        5 -> {
            val crown = Path().apply {
                moveTo(72f, 70f); lineTo(72f, 44f); lineTo(86f, 58f); lineTo(100f, 38f)
                lineTo(114f, 58f); lineTo(128f, 44f); lineTo(128f, 70f); close()
            }
            drawPath(crown, Color(0xFFFFD34D))
            drawPath(crown, Color(0xFFE0A800), style = Stroke(3f, join = StrokeJoin.Round))
            drawCircle(Color(0xFFFF5C7A), 4f, Offset(100f, 60f))
        }
    }
}

// ------------------------------------------------------------ composables

@Composable
fun HeartPop(tick: Int, modifier: Modifier = Modifier) {
    val prog = remember { Animatable(1f) }
    LaunchedEffect(tick) {
        if (tick > 0) {
            prog.snapTo(0f)
            prog.animateTo(1f, tween(900))
        }
    }
    if (prog.value < 1f) {
        Text(
            "💗", fontSize = 28.sp,
            modifier = modifier.graphicsLayer {
                translationY = -150f * prog.value
                alpha = 1f - prog.value
                scaleX = 1f + prog.value * 0.6f
                scaleY = 1f + prog.value * 0.6f
            }
        )
    }
}

/** The current pet with a gentle idle animation (used in the editor). */
@Composable
fun PetBuddy(app: AppState, size: Dp, modifier: Modifier = Modifier, mood: Int = 2) {
    val g = app.game
    val inf = rememberInfiniteTransition(label = "buddy")
    val bob = inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob"
    )
    PetCanvas(
        species = g.species,
        body = PetColors[g.petColor.coerceIn(0, PetColors.size - 1)],
        stage = g.stage(),
        acc = g.worn,
        mood = mood,
        blink = { 1f },
        squash = { 1f + 0.04f * (bob.value - 0.5f) },
        wob = { (bob.value - 0.5f) * 10f },
        modifier = modifier.size(size)
    )
}

@Composable
fun PetScene(
    app: AppState,
    modifier: Modifier = Modifier,
    speech: String? = null,
    height: Dp = 240.dp,
    petSize: Dp = 170.dp
) {
    val p = LocalPalette.current
    val g = app.game
    val now = remember(g) { System.currentTimeMillis() }
    val stage = g.stage()
    val mood = petMood(g.fullNow(now), g.joyNow(now))
    val inf = rememberInfiniteTransition(label = "scene")
    val bob = inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob"
    )
    val drift = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(60000, easing = LinearEasing)), label = "drift")
    val blinkT = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "blink")
    var heartTick by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(18.dp)
    val tapSrc = remember { MutableInteractionSource() }

    Box(
        modifier.fillMaxWidth().height(height).clip(shape).border(2.dp, p.border, shape)
            .clickable(interactionSource = tapSrc, indication = null) {
                app.petPet()
                heartTick++
                if (app.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    Sfx.play(Sfx.POP, 0.7f, 1.5f)
                    delay(110)
                    Sfx.play(Sfx.POP, 0.7f, 1.9f)
                }
            }
    ) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val top = if (p.dark) Color(0xFF1B1840) else p.bar
            val bottom = if (p.dark) Color(0xFF3B3380) else Color(0xFFFFF1F8)
            drawRect(Brush.verticalGradient(listOf(top, bottom)))
            if (p.dark) {
                for (i in 0 until 14) {
                    drawCircle(
                        Color.White.copy(alpha = 0.6f), 1.6f * density,
                        Offset(((i * 73) % 100) / 100f * w, ((i * 37) % 55) / 100f * h)
                    )
                }
            }
            val d = drift.value
            val cloud = Color.White.copy(alpha = if (p.dark) 0.18f else 0.85f)
            fun cloudAt(off: Float, cy: Float, s: Float) {
                val u = density * s
                val cx = ((d + off) % 1f) * (w + 160f) - 80f
                drawCircle(cloud, 14f * u, Offset(cx, cy))
                drawCircle(cloud, 19f * u, Offset(cx + 18f * u, cy - 7f * u))
                drawCircle(cloud, 14f * u, Offset(cx + 38f * u, cy))
            }
            cloudAt(0.1f, h * 0.30f, 1f)
            cloudAt(0.55f, h * 0.18f, 0.8f)
            cloudAt(0.85f, h * 0.42f, 0.6f)
            drawOval(
                if (p.dark) Color(0xFF2E3A7E) else Color(0xFF9FDDB0),
                Offset(-w * 0.3f, h * 0.70f), Size(w * 1.1f, h * 0.7f)
            )
            drawOval(
                if (p.dark) Color(0xFF3C4A9A) else Color(0xFFBDEBC8),
                Offset(w * 0.1f, h * 0.76f), Size(w * 1.3f, h * 0.7f)
            )
        }
        PetCanvas(
            species = g.species,
            body = PetColors[g.petColor.coerceIn(0, PetColors.size - 1)],
            stage = stage,
            acc = g.worn,
            mood = mood,
            blink = {
                val b = blinkT.value
                if (b > 0.93f && b < 0.97f) 0.1f else 1f
            },
            squash = { 1f + 0.04f * (bob.value - 0.5f) },
            wob = { (bob.value - 0.5f) * 14f },
            modifier = Modifier.size(petSize).align(Alignment.BottomCenter).offset(y = 4.dp)
                .graphicsLayer { translationY = -10f * bob.value }
        )
        if (speech != null) {
            val bs = RoundedCornerShape(14.dp)
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = 10.dp, start = 14.dp, end = 14.dp)
                    .clip(bs).border(2.dp, p.border, bs).background(p.card.copy(alpha = 0.95f))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(speech, fontSize = 12.sp, color = p.ink)
            }
        }
        Text(
            "${g.petName} · ${StageNames[stage]}",
            Modifier.align(Alignment.BottomStart).padding(10.dp),
            fontSize = 11.sp, color = p.ink, fontWeight = FontWeight.Bold
        )
        if (mood == 0 && stage > 0) {
            Text(
                "💤", Modifier.align(Alignment.CenterEnd).padding(end = 40.dp)
                    .graphicsLayer { translationY = -16f * bob.value },
                fontSize = 22.sp
            )
        }
        HeartPop(heartTick, Modifier.align(Alignment.Center))
    }
}

@Composable
fun PetScreen(app: AppState) {
    val p = LocalPalette.current
    val g = app.game
    val now = remember(g) { System.currentTimeMillis() }
    val full = g.fullNow(now)
    val joy = g.joyNow(now)
    val today = LocalDate.now().toEpochDay()
    var msg by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf(false) }
    var nameText by remember { mutableStateOf(g.petName) }
    val fullA by animateFloatAsState(full / 100f, tween(600), label = "f")
    val joyA by animateFloatAsState(joy / 100f, tween(600), label = "j")
    val stage = g.stage()
    val nextLvl = when (stage) {
        0 -> 2
        1 -> 4
        2 -> 7
        else -> 0
    }
    val tip = when {
        stage == 0 -> "…the egg wiggles. Keep writing!"
        joy < 30 -> "I'm sleepy… cuddles?"
        full < 25 -> "My tummy is rumbling…"
        g.petDay != today -> "Pet me for a daily gift!"
        else -> "Let's write something ♡"
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Appear(0) { PetScene(app, speech = tip, height = 300.dp, petSize = 210.dp) }

        Appear(1) {
            PixelWindow("${g.petName}.exe") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${StageNames[stage]} · LVL ${g.level()}", fontWeight = FontWeight.Bold, color = p.ink)
                        Text(
                            if (nextLvl > 0) "evolves at LVL $nextLvl" else "fully grown ✦",
                            fontSize = 11.sp, color = p.soft
                        )
                    }
                    CuteChip("✎ rename", false) { nameText = g.petName; renaming = true }
                }
                Spacer(Modifier.height(10.dp))
                Text("🍙 fullness  $full%", fontSize = 12.sp, color = p.ink)
                PixelBar(fullA)
                Spacer(Modifier.height(8.dp))
                Text("💗 joy  $joy%", fontSize = 12.sp, color = p.ink)
                PixelBar(joyA)
                Spacer(Modifier.height(6.dp))
                Text("Stats only dip gently; ${g.petName} never gets sick ♡", fontSize = 10.sp, color = p.soft)
            }
        }

        Appear(2) {
            PixelWindow("snack_shop.exe") {
                Text("You have ${g.coins} 🪙", fontWeight = FontWeight.Bold, color = p.ink)
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.horizontalScrollCompat(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Foods.forEach { f ->
                        CuteChip("${f.emoji} ${f.name} · ${f.cost}🪙", false) {
                            if (app.feedPet(f.cost, f.full, f.joy)) {
                                Sfx.play(Sfx.KEY, 0.9f, 0.6f)
                                msg = "${g.petName} says yum! ♡"
                            } else {
                                msg = "Not enough coins yet. Keep writing ✎"
                            }
                        }
                    }
                }
                if (msg.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(msg, fontSize = 12.sp, color = p.ink)
                }
            }
        }

        Appear(3) {
            PixelWindow("wardrobe.exe") {
                Accs.forEach { a ->
                    val owned = (g.owned and (1 shl a.id)) != 0
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${a.emoji} ${a.name}", Modifier.weight(1f), color = p.ink)
                        if (owned) {
                            CuteChip(if (g.worn == a.id) "wearing ✓" else "wear", g.worn == a.id) { app.wearAcc(a.id) }
                        } else {
                            CuteChip("${a.cost} 🪙 buy", false) {
                                if (app.buyAcc(a.id, a.cost)) {
                                    Sfx.play(Sfx.COIN, 0.8f)
                                    msg = "New look unlocked!"
                                } else {
                                    msg = "Need ${a.cost - g.coins} more coins"
                                }
                            }
                        }
                    }
                }
            }
        }

        Appear(4) {
            PixelWindow("look.exe") {
                Text("species", fontSize = 11.sp, color = p.soft)
                Row(Modifier.horizontalScrollCompat(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpeciesNames.forEachIndexed { i, n -> CuteChip(n, g.species == i) { app.setSpecies(i) } }
                }
                Spacer(Modifier.height(10.dp))
                Text("colour", fontSize = 11.sp, color = p.soft)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PetColors.forEachIndexed { i, c ->
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(c)
                                .border(if (g.petColor == i) 4.dp else 2.dp, if (g.petColor == i) p.ink else p.border, CircleShape)
                                .bouncyClick { app.setPetColor(i) }
                        )
                    }
                }
            }
        }

        Appear(5) {
            PixelWindow("what_it_does.txt") {
                Text(
                    "• Happy pet (fullness and joy 50%+) gives +2 bonus coins on your daily check-in\n" +
                        "• Pet it once a day for a 1–3 coin gift\n" +
                        "• “Dig up a memory” on Home: your pet finds a random old entry\n" +
                        "• It hops while you type and cheers every 50 words\n" +
                        "• It grows as you level up: egg, baby, teen, grown-up",
                    fontSize = 11.sp, color = p.ink
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (renaming) {
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Name your pet") },
            text = { CuteField(nameText, { nameText = it.take(14) }, "name", Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(onClick = { app.renamePet(nameText); renaming = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Modifier.horizontalScrollCompat(): Modifier =
    this.horizontalScroll(rememberScrollState())
