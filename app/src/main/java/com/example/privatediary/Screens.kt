@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.privatediary

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

// ---------------------------------------------------------------- lock

@Composable
fun LockScreen(title: String, subtitle: String, space: SpaceState) {
    val p = LocalPalette.current
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val creating = !space.isSetUp

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))
        Image(
            painterResource(R.drawable.logo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(110.dp).clip(CircleShape).border(3.dp, p.border, CircleShape)
        )
        Spacer(Modifier.height(12.dp))
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink)
        Text(subtitle, color = p.soft, fontSize = 12.sp)
        Text("✦ ⋆ ˖ ✧ ˖ ⋆ ✦", color = p.accent2)
        Spacer(Modifier.height(14.dp))
        PixelWindow(if (creating) "create_passphrase.exe" else "unlock.exe") {
            if (creating) {
                Text(
                    "Create a passphrase (8+ characters). If you forget it your diary cannot be recovered. There is no backdoor ♡",
                    fontSize = 12.sp, color = p.soft
                )
                Spacer(Modifier.height(8.dp))
            }
            CuteField(pass, { pass = it }, "passphrase", Modifier.fillMaxWidth(), password = true)
            if (creating) {
                Spacer(Modifier.height(6.dp))
                CuteField(confirm, { confirm = it }, "confirm passphrase", Modifier.fillMaxWidth(), password = true)
            }
            if (msg.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
            CuteButton(
                text = if (busy) "…" else if (creating) "Create ✦" else "Unlock ✦",
                enabled = !busy,
                onClick = {
                    if (creating && pass.length < 8) {
                        msg = "Use at least 8 characters."
                    } else if (creating && pass != confirm) {
                        msg = "Passphrases don't match."
                    } else {
                        busy = true
                        msg = ""
                        val chars = pass.toCharArray()
                        scope.launch {
                            if (creating) {
                                space.setup(chars)
                            } else if (!space.unlock(chars)) {
                                msg = "Wrong passphrase."
                                pass = ""
                                busy = false
                            }
                        }
                    }
                }
            )
        }
    }
}

// ---------------------------------------------------------------- shared cards

@Composable
fun EntryCard(e: Entry, onOpen: (Entry) -> Unit) {
    val p = LocalPalette.current
    PixelWindow(fmtDay(e.created) + (if (e.pinned) "  📌" else ""), onClick = { onOpen(e) }) {
        if (isSealed(e)) {
            Text("💌 Sealed letter", fontWeight = FontWeight.Bold, color = p.ink)
            Text("Opens on ${fmtDay(e.revealAt)}", color = p.soft, fontSize = 12.sp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (e.mood.isNotBlank()) Text(e.mood + " ", fontSize = 20.sp)
                Text(
                    (if (e.favourite) "★ " else "") + e.title.ifBlank { "Untitled" },
                    fontWeight = FontWeight.Bold, color = p.ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (e.collection.isNotBlank()) Text("📁 ${e.collection}", fontSize = 11.sp, color = p.soft)
            if (e.body.isNotBlank()) {
                Text(e.body, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
            }
            if (e.tags.isNotEmpty()) {
                Text(e.tags.joinToString("  ") { "#$it" }, color = p.border, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun RowScope.Stat(emoji: String, value: String, label: String) {
    val p = LocalPalette.current
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 20.sp)
        Text(value, fontWeight = FontWeight.Bold, color = p.ink, fontSize = 16.sp)
        Text(label, fontSize = 10.sp, color = p.soft)
    }
}

@Composable
fun QuestRow(done: Boolean, text: String, reward: String) {
    val p = LocalPalette.current
    val scale by animateFloatAsState(
        if (done) 1f else 0.85f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "quest"
    )
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(22.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(CircleShape)
                .border(2.dp, p.border, CircleShape)
                .background(if (done) p.accent2 else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            if (done) Text("✓", fontSize = 12.sp, color = onAccent(p))
        }
        Spacer(Modifier.width(10.dp))
        Text(text, Modifier.weight(1f), fontSize = 13.sp, color = if (done) p.soft else p.ink)
        Text(
            (if (done) "✓ " else "") + reward + " 🪙",
            fontSize = 12.sp, color = p.border, fontWeight = FontWeight.Bold
        )
    }
}

// ---------------------------------------------------------------- home

@Composable
fun HomeScreen(app: AppState, onStart: (Entry?) -> Unit, onOpen: (Entry) -> Unit) {
    val p = LocalPalette.current
    val live = app.main.entries.filter { !it.trashed }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now().toEpochDay()
    val g = app.game
    val hour = LocalTime.now().hour
    val greet = when {
        hour < 5 -> "sleepy night"
        hour < 12 -> "good morning"
        hour < 18 -> "good afternoon"
        else -> "good evening"
    }
    val nick = app.nickname.trim()
    val words = live.sumOf { wordCount(it.body) }
    val favs = live.count { it.favourite }
    val moods = live.sortedByDescending { it.created }.map { it.mood }.filter { it.isNotBlank() }.take(7)
    val todays = live.filter { entryDay(it) == today }
    val wordsToday = todays.sumOf { wordCount(it.body) }
    val moodToday = todays.any { it.mood.isNotBlank() }
    val streak = g.liveStreak(today)
    val days = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()) }
    val perDay = days.map { d ->
        live.filter { Instant.ofEpochMilli(it.created).atZone(zone).toLocalDate() == d }
            .sumOf { wordCount(it.body) }
    }
    val pinned = live.filter { it.pinned }.sortedByDescending { it.created }

    val coinsShown by animateIntAsState(g.coins, tween(900), label = "coins")
    val xpShown by animateFloatAsState(g.levelProgress(), tween(900), label = "xp")
    val goalShown by animateFloatAsState((wordsToday / GOAL_WORDS.toFloat()).coerceAtMost(1f), tween(700), label = "goal")
    val spin by rememberInfiniteTransition(label = "wallet").animateFloat(
        0f, 360f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "spin"
    )

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Appear(0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painterResource(R.drawable.logo),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(60.dp).clip(CircleShape).border(2.dp, p.border, CircleShape)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        greet + (if (nick.isEmpty()) "" else ", $nick") + " ✦",
                        fontWeight = FontWeight.Bold, fontSize = 17.sp, color = p.ink
                    )
                    Text(
                        java.text.SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(java.util.Date()),
                        fontSize = 12.sp, color = p.soft
                    )
                }
            }
        }

        if (app.showPrompt) {
            Appear(1) {
                val prompt = remember { todaysPrompt() }
                var typed by remember { mutableStateOf(if (app.promptTyped) prompt else "") }
                val bump = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    if (!app.promptTyped) {
                        app.promptTyped = true
                        delay(900)
                        for (i in 1..prompt.length) {
                            typed = prompt.substring(0, i)
                            if (prompt[i - 1] != ' ') {
                                Sfx.play(Sfx.KEY, 0.5f, 0.9f + Random.nextFloat() * 0.25f)
                            }
                            launch {
                                bump.snapTo(-6f)
                                bump.animateTo(
                                    0f,
                                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                )
                            }
                            delay(48)
                        }
                        Sfx.play(Sfx.DING, 0.5f)
                    }
                }
                PixelWindow("today's_prompt.txt") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painterResource(R.drawable.typewriter),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(72.dp)
                                .graphicsLayer { translationY = bump.value; rotationZ = bump.value * 0.3f }
                                .clip(RoundedCornerShape(10.dp))
                                .border(2.dp, p.border, RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            typed + if (typed.length < prompt.length) "▌" else "",
                            Modifier.weight(1f).heightIn(min = 60.dp),
                            color = p.ink
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    CuteButton("✎ Write about it", {
                        onStart(Entry(title = "", body = todaysPrompt() + "\n\n"))
                    })
                }
            }
        }

        Appear(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteButton("✎ New entry", { onStart(null) })
                CuteButton("🎲 Random memory", {
                    live.filter { !isSealed(it) }.randomOrNull()?.let { onOpen(it) }
                })
            }
        }

        Appear(3) {
            PixelWindow("coin_wallet.exe") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "🪙", fontSize = 38.sp,
                        modifier = Modifier.graphicsLayer { rotationY = spin; cameraDistance = 16f * density }
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("$coinsShown", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = p.ink)
                        Text("coins", fontSize = 11.sp, color = p.soft)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("🔥 $streak", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.ink)
                        Text("day streak", fontSize = 10.sp, color = p.soft)
                        Text("best ${g.best}", fontSize = 10.sp, color = p.soft)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("LVL ${g.level()}  ·  ${g.total % 100}/100 XP", fontWeight = FontWeight.Bold, color = p.ink, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                PixelBar(xpShown)
                Spacer(Modifier.height(12.dp))
                Text("today's quests", fontSize = 11.sp, color = p.soft)
                QuestRow(wordsToday >= CHECKIN_WORDS, "✍️ Write $CHECKIN_WORDS words", "+10")
                QuestRow(wordsToday >= GOAL_WORDS, "📖 Reach $GOAL_WORDS words ($wordsToday)", "+15")
                QuestRow(moodToday, "😊 Log a mood", "+3")
                Spacer(Modifier.height(4.dp))
                PixelBar(goalShown)
                Spacer(Modifier.height(12.dp))
                Text("this week", fontSize = 10.sp, color = p.soft)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    days.forEachIndexed { i, d ->
                        val done = perDay[i] >= CHECKIN_WORDS
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(28.dp).clip(CircleShape)
                                    .border(2.dp, p.border, CircleShape)
                                    .background(if (done) p.accent2 else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(if (done) "★" else "", fontSize = 12.sp, color = onAccent(p))
                            }
                            Text(
                                d.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault()),
                                fontSize = 10.sp, color = p.soft
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Coins never go away. Missing a day only resets the streak ♡",
                    fontSize = 10.sp, color = p.soft
                )
            }
        }

        Appear(4) {
            PixelWindow("my_profile.exe") {
                Row(Modifier.fillMaxWidth()) {
                    Stat("📖", "${live.size}", "entries")
                    Stat("✍️", "$words", "words")
                    Stat("⭐", "$favs", "favourites")
                }
                if (moods.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("recent moods", fontSize = 10.sp, color = p.soft)
                    Text(moods.joinToString(" "), fontSize = 20.sp)
                }
            }
        }

        if (pinned.isNotEmpty()) {
            Appear(5) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("✦ pinned")
                    pinned.forEach { EntryCard(it, onOpen) }
                }
            }
        }
        if (live.isEmpty()) {
            Text("Your diary is empty. Tap “New entry” to write your first page ♡", color = p.soft, fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
    }
}

// ---------------------------------------------------------------- journal

@Composable
fun JournalScreen(space: SpaceState, onOpen: (Entry) -> Unit) {
    val p = LocalPalette.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var tag by remember { mutableStateOf<String?>(null) }
    var mood by remember { mutableStateOf<String?>(null) }
    var coll by remember { mutableStateOf<String?>(null) }
    val activeTag = tag
    val activeMood = mood
    val activeColl = coll

    val list = space.entries
        .filter { e ->
            when (filter) {
                "Trash" -> e.trashed
                "Favourites" -> e.favourite && !e.trashed
                "Pinned" -> e.pinned && !e.trashed
                else -> !e.trashed
            }
        }
        .filter { e -> activeTag == null || activeTag in e.tags }
        .filter { e -> activeMood == null || e.mood == activeMood }
        .filter { e -> activeColl == null || e.collection == activeColl }
        .filter { e ->
            query.isBlank() || listOf(
                e.title, if (isSealed(e)) "" else e.body, e.collection,
                e.tags.joinToString(" "), dayKey(e.created), e.mood
            ).any { it.contains(query, ignoreCase = true) }
        }
        .sortedWith(compareByDescending<Entry> { it.pinned }.thenByDescending { it.created })

    val allTags = space.entries.flatMap { it.tags }.distinct().sorted()
    val collections = space.entries.map { it.collection }.filter { it.isNotBlank() }.distinct().sorted()
    val moodsUsed = space.entries.map { it.mood }.filter { it.isNotBlank() }.distinct()

    Column(Modifier.fillMaxSize()) {
        CuteField(
            query, { query = it }, "search title, text, #tags, date (2026-12-10)",
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Favourites", "Pinned", "Trash").forEach {
                CuteChip(it, filter == it) { filter = it }
            }
        }
        if (moodsUsed.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                moodsUsed.forEach { m ->
                    CuteChip(m, activeMood == m) { mood = if (activeMood == m) null else m }
                }
            }
        }
        if (collections.isNotEmpty() || allTags.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                collections.forEach { c ->
                    CuteChip("📁 $c", activeColl == c) { coll = if (activeColl == c) null else c }
                }
                allTags.forEach { t ->
                    CuteChip("#$t", activeTag == t) { tag = if (activeTag == t) null else t }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        if (list.isEmpty()) {
            Text("Nothing here yet ♡", Modifier.padding(16.dp), color = p.soft)
        }
        LazyColumn(Modifier.weight(1f)) {
            items(list, key = { it.id }) { e ->
                Box(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) { EntryCard(e, onOpen) }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

// ---------------------------------------------------------------- calendar

@Composable
fun CalendarScreen(space: SpaceState, onStart: (Entry?) -> Unit, onOpen: (Entry) -> Unit) {
    val p = LocalPalette.current
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    val zone = ZoneId.systemDefault()
    val byDay = space.entries.filter { !it.trashed }
        .groupBy { Instant.ofEpochMilli(it.created).atZone(zone).toLocalDate() }
    val sel = selected
    val recent = space.entries.filter { !it.trashed && !it.pinned }.sortedByDescending { it.created }.take(3)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PixelWindow("calendar.exe") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CuteChip("◀", false) { month = month.minusMonths(1) }
                Text(
                    month.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault()) + " " + month.year,
                    Modifier.weight(1f), textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold, color = p.ink
                )
                CuteChip("▶", false) { month = month.plusMonths(1) }
            }
            Spacer(Modifier.height(6.dp))
            Row {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, color = p.soft)
                }
            }
            val offset = month.atDay(1).dayOfWeek.value - 1
            val total = month.lengthOfMonth()
            val rows = (offset + total + 6) / 7
            for (r in 0 until rows) {
                Row {
                    for (c in 0 until 7) {
                        val d = r * 7 + c - offset + 1
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp)) {
                            if (d in 1..total) {
                                val date = month.atDay(d)
                                val es = byDay[date]
                                val isSel = sel == date
                                val bgc = when {
                                    isSel -> p.accent2
                                    date == LocalDate.now() -> p.bar
                                    else -> Color.Transparent
                                }
                                Column(
                                    Modifier.fillMaxSize().clip(CircleShape).background(bgc)
                                        .bouncyClick { selected = date },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text("$d", fontSize = 12.sp, color = if (isSel) onAccent(p) else p.ink)
                                    Text(
                                        if (es == null) " " else (es.firstOrNull { it.mood.isNotBlank() }?.mood ?: "•"),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (sel != null) {
            val dayEntries = byDay[sel].orEmpty()
            SectionLabel("✦ $sel")
            if (dayEntries.isEmpty()) Text("No entries on this day.", color = p.soft, fontSize = 13.sp)
            dayEntries.forEach { EntryCard(it, onOpen) }
        }

        PixelWindow("templates.exe") {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Templates.forEach { t ->
                    CuteChip("${t.emoji} ${t.name}", false) {
                        onStart(Entry(title = t.title, body = t.body))
                    }
                }
            }
        }

        if (recent.isNotEmpty()) {
            SectionLabel("✦ recent")
            recent.forEach { EntryCard(it, onOpen) }
        }
        Spacer(Modifier.height(80.dp))
    }
}

// ---------------------------------------------------------------- editor

fun typedChar(old: String, new: String): Char? {
    if (new.length != old.length + 1) return null
    var i = 0
    while (i < old.length && old[i] == new[i]) i++
    return new[i]
}

@Composable
fun EditorScreen(app: AppState, space: SpaceState, initial: Entry?, onClose: () -> Unit) {
    val p = LocalPalette.current
    val id = remember { initial?.id ?: UUID.randomUUID().toString() }
    val created = remember { initial?.created ?: System.currentTimeMillis() }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var tags by remember { mutableStateOf(initial?.tags?.joinToString(", ") ?: "") }
    var collection by remember { mutableStateOf(initial?.collection ?: "") }
    var mood by remember { mutableStateOf(initial?.mood ?: "") }
    var fav by remember { mutableStateOf(initial?.favourite ?: false) }
    var pinned by remember { mutableStateOf(initial?.pinned ?: false) }
    var trashed by remember { mutableStateOf(initial?.trashed ?: false) }
    var revealAt by remember { mutableStateOf(initial?.revealAt ?: 0L) }
    var status by remember { mutableStateOf("") }
    var more by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var bumpTick by remember { mutableStateOf(0) }
    val bump = remember { Animatable(0f) }

    LaunchedEffect(bumpTick) {
        if (bumpTick > 0) {
            bump.snapTo(-8f)
            bump.animateTo(
                0f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            )
        }
    }

    fun sig() = listOf(title, body, tags, collection, mood, fav, pinned, trashed, revealAt)
        .joinToString("\u0001")

    fun hasContent() = title.isNotBlank() || body.isNotBlank()
    var lastSaved by remember { mutableStateOf(sig()) }

    fun build() = Entry(
        id = id,
        title = title.trim(),
        body = body,
        tags = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        collection = collection.trim(),
        mood = mood,
        favourite = fav,
        pinned = pinned,
        trashed = trashed,
        revealAt = revealAt,
        created = created,
        updated = System.currentTimeMillis()
    )

    fun saveNow() {
        if (hasContent() && sig() != lastSaved) {
            space.save(build())
            lastSaved = sig()
            status = "Saved ✓"
            if (space === app.main) app.afterMainSave()
        }
    }

    // Autosave one second after you stop typing.
    LaunchedEffect(sig()) {
        if (sig() != lastSaved && hasContent()) {
            status = "Saving…"
            delay(1000)
            saveNow()
        }
    }

    BackHandler {
        saveNow()
        onClose()
    }

    val fs = app.fontSize

    Column(Modifier.fillMaxSize().cuteBg().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CuteChip("‹ back", false) { saveNow(); onClose() }
                CuteChip(if (fav) "★" else "☆", fav) { fav = !fav }
                CuteChip(if (pinned) "📌 pinned" else "📌", pinned) { pinned = !pinned }
                CuteChip("✦ tags & more", more) { more = !more }
                Text(status, fontSize = 11.sp, color = p.soft)
            }
            Spacer(Modifier.width(8.dp))
            Image(
                painterResource(R.drawable.typewriter),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(44.dp)
                    .graphicsLayer { translationY = bump.value; rotationZ = bump.value * 0.25f }
                    .clip(RoundedCornerShape(8.dp))
                    .border(2.dp, p.border, RoundedCornerShape(8.dp))
            )
        }
        Spacer(Modifier.height(8.dp))
        CuteField(title, { title = it }, "title", Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Moods.forEach { m -> CuteChip(m, mood == m) { mood = if (mood == m) "" else m } }
        }
        if (more) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteField(collection, { collection = it }, "collection", Modifier.weight(1f))
                CuteField(tags, { tags = it }, "tags, comma, separated", Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (revealAt > System.currentTimeMillis()) "💌 sealed until ${fmtDay(revealAt)}" else "💌 seal as a letter until…",
                fontSize = 11.sp, color = p.soft
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val day = 86_400_000L
                CuteChip("not sealed", revealAt == 0L) { revealAt = 0L }
                CuteChip("1 week", false) { revealAt = System.currentTimeMillis() + 7 * day }
                CuteChip("1 month", false) { revealAt = System.currentTimeMillis() + 30 * day }
                CuteChip("6 months", false) { revealAt = System.currentTimeMillis() + 182 * day }
                CuteChip("1 year", false) { revealAt = System.currentTimeMillis() + 365 * day }
            }
        }
        Spacer(Modifier.height(6.dp))
        CuteField(
            body,
            { new ->
                val old = body
                body = new
                if (new.length > old.length) {
                    when (typedChar(old, new)) {
                        '\n' -> Sfx.carriageReturn()
                        ' ' -> Sfx.space()
                        else -> Sfx.key()
                    }
                    bumpTick++
                } else if (new.length < old.length) {
                    Sfx.back()
                }
            },
            "write here ♡",
            Modifier.weight(1f).fillMaxWidth(),
            singleLine = false,
            textStyle = LocalTextStyle.current.copy(fontSize = fs.sp, lineHeight = (fs * 1.5f).sp)
        )
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("${wordCount(body)} words · ${body.length} chars", fontSize = 11.sp, color = p.soft)
            CuteChip("⧉ duplicate", false) {
                if (hasContent()) {
                    saveNow()
                    val now = System.currentTimeMillis()
                    space.save(
                        build().copy(
                            id = UUID.randomUUID().toString(),
                            title = (title.trim() + " (copy)").trim(),
                            pinned = false, trashed = false, created = now, updated = now
                        )
                    )
                }
                onClose()
            }
            if (!trashed) {
                CuteChip("🗑 trash", false) {
                    if (hasContent()) {
                        trashed = true
                        saveNow()
                    }
                    onClose()
                }
            } else {
                CuteChip("↩ restore", false) {
                    trashed = false
                    saveNow()
                    onClose()
                }
                CuteChip("✕ delete forever", false) { confirmDelete = true }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete permanently?") },
            text = { Text("This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { space.delete(id); onClose() }) { Text("Delete forever") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

// ---------------------------------------------------------------- settings

@Composable
fun SettingsScreen(app: AppState) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf("") }
    var nick by remember { mutableStateOf(app.nickname) }

    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) scope.launch {
            msg = try {
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri)!!.use { Backup.write(app.root, it) }
                }
                "Encrypted backup saved ♡"
            } catch (e: Exception) {
                "Export failed: ${e.message}"
            }
        }
    }

    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            msg = try {
                val ok = withContext(Dispatchers.IO) {
                    ctx.contentResolver.openInputStream(uri)!!.use {
                        Backup.restore(app.root, it, app.importTmp)
                    }
                }
                if (ok) {
                    app.main.afterImport()
                    app.priv.afterImport()
                    "Backup restored. Unlock with the passphrases from that backup."
                } else {
                    "That file is not a valid diary backup."
                }
            } catch (e: Exception) {
                "Import failed: ${e.message}"
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        PixelWindow("look_and_feel.exe") {
            Text("theme", fontSize = 11.sp, color = p.soft)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Palettes.forEachIndexed { i, pal ->
                    CuteChip(pal.name, app.themeIdx == i) { app.setTheme(i) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("writing text size", fontSize = 11.sp, color = p.soft)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteChip("small", app.fontSize == 14) { app.updateFontSize(14) }
                CuteChip("medium", app.fontSize == 16) { app.updateFontSize(16) }
                CuteChip("large", app.fontSize == 19) { app.updateFontSize(19) }
            }
            Spacer(Modifier.height(10.dp))
            CuteField(
                nick, { nick = it; app.updateNickname(it) }, "nickname (shown on Home, not secret)",
                Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Show daily prompt", Modifier.weight(1f), color = p.ink)
                Switch(checked = app.showPrompt, onCheckedChange = { app.updateShowPrompt(it) })
            }
        }

        PixelWindow("sound_fx.exe") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Typewriter & coin sounds", Modifier.weight(1f), color = p.ink)
                Switch(checked = app.soundOn, onCheckedChange = { app.updateSoundOn(it) })
            }
            Spacer(Modifier.height(8.dp))
            Text("volume", fontSize = 11.sp, color = p.soft)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteChip("soft", app.soundVol == 1) { app.updateSoundVol(1) }
                CuteChip("medium", app.soundVol == 2) { app.updateSoundVol(2) }
                CuteChip("loud", app.soundVol == 3) { app.updateSoundVol(3) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteButton("▶ keys", { Sfx.key() })
                CuteButton("▶ return", { Sfx.carriageReturn() })
                CuteButton("▶ coin", { Sfx.play(Sfx.COIN) })
            }
        }

        PixelWindow("security.exe") {
            Text("auto-lock after leaving the app", fontSize = 11.sp, color = p.soft)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0 to "immediately", 30 to "30 sec", 60 to "1 min", 300 to "5 min").forEach { (sec, label) ->
                    CuteChip(label, app.timeoutSec == sec) { app.setTimeout(sec) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Hide app in recent apps + block screenshots", color = p.ink, fontSize = 13.sp)
                    Text("Turn off only if you want to take screenshots.", color = p.soft, fontSize = 10.sp)
                }
                Switch(checked = app.secure, onCheckedChange = { app.updateSecure(it) })
            }
            Spacer(Modifier.height(10.dp))
            CuteButton("🔒 Lock now", { app.lockAll() })
        }

        PixelWindow("backup.exe") {
            Text(
                "Your backup stays encrypted with your passphrases (it includes your coins). Keep it somewhere safe. " +
                    "Importing replaces everything currently in the app.",
                fontSize = 12.sp, color = p.soft
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteButton("Export", {
                    app.skipNextLock = true
                    exporter.launch("private-diary-backup.zip")
                })
                CuteButton("Import", {
                    app.skipNextLock = true
                    importer.launch(arrayOf("*/*"))
                })
            }
            if (msg.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(msg, fontSize = 12.sp, color = p.ink)
            }
        }

        PixelWindow("privacy_notes.txt") {
            Text(
                "• No internet permission, accounts, ads or tracking.\n" +
                    "• Entries and coins are encrypted (AES-256-GCM) with keys from your passphrases. " +
                    "The two locks use different keys.\n" +
                    "• Forgotten passphrases cannot be recovered. There is no backdoor.\n" +
                    "• Protects against casual access and a lost locked phone. It cannot protect against " +
                    "malware, a rooted phone, someone who knows your passphrase, or screenshots/exports you make.\n" +
                    "• Sealed letters are a gentle feature, not extra security.\n" +
                    "• File names and timestamps are not hidden; contents are.",
                fontSize = 11.sp, color = p.ink
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}
