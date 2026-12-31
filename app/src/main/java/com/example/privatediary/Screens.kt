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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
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
fun StatPill(icon: String, value: String, label: String, modifier: Modifier = Modifier, iconMod: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).border(2.dp, p.border, shape)
            .background(Brush.verticalGradient(listOf(p.card, p.bar.copy(alpha = 0.5f))))
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(icon, fontSize = 22.sp, modifier = iconMod)
        Text(value, fontWeight = FontWeight.Bold, color = p.ink, fontSize = 16.sp)
        Text(label, fontSize = 10.sp, color = p.soft)
    }
}

// ---------------------------------------------------------------- home

@Composable
fun HomeScreen(
    app: AppState,
    onStart: (Entry?) -> Unit,
    onOpen: (Entry) -> Unit,
    onSettings: () -> Unit,
    onInsights: () -> Unit = {}
) {
    val p = LocalPalette.current
    val live = app.main.entries.filter { !it.trashed }
    val zone = ZoneId.systemDefault()
    val todayDate = LocalDate.now()
    val today = todayDate.toEpochDay()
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
    val wordsToday = live.filter { entryDay(it) == today }.sumOf { wordCount(it.body) }
    val streak = currentStreak(writingDays(app.main.entries), today)
    val goal = app.wordGoal
    val days = (6 downTo 0).map { todayDate.minusDays(it.toLong()) }
    val perDay = days.map { d ->
        live.filter { Instant.ofEpochMilli(it.created).atZone(zone).toLocalDate() == d }
            .sumOf { wordCount(it.body) }
    }
    val pinned = live.filter { it.pinned }.sortedByDescending { it.created }
    val recent = live.filter { !it.pinned }.sortedByDescending { it.created }.take(5)
    val memory = live.filter { e ->
        val d = Instant.ofEpochMilli(e.created).atZone(zone).toLocalDate()
        d.monthValue == todayDate.monthValue && d.dayOfMonth == todayDate.dayOfMonth && d.year < todayDate.year
    }.maxByOrNull { it.created }
    val goalShown by animateFloatAsState(
        (wordsToday / goal.toFloat()).coerceIn(0f, 1f), tween(700), label = "goal"
    )
    var promptIdx by remember { mutableStateOf(0) }
    val prompt = Prompts[((today + promptIdx) % Prompts.size).toInt()]
    val cardShape = RoundedCornerShape(10.dp)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Appear(0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        java.text.SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
                            .format(java.util.Date()).uppercase(),
                        fontSize = 11.sp, color = p.soft, letterSpacing = 1.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        greet.replaceFirstChar { it.uppercase() } + (if (nick.isEmpty()) "" else ", $nick"),
                        fontSize = 24.sp, fontWeight = FontWeight.Bold, color = p.ink
                    )
                }
                CuteChip("⚙", false) { onSettings() }
            }
        }

        Appear(1) {
            Column(
                Modifier.fillMaxWidth().clip(cardShape)
                    .border(1.dp, p.border.copy(alpha = 0.5f), cardShape)
                    .background(p.card).padding(18.dp)
            ) {
                Text(
                    "TODAY'S PAGE", fontSize = 10.sp, color = p.soft,
                    letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    if (app.showPrompt) prompt else "What's on your mind today?",
                    fontSize = 21.sp, fontStyle = FontStyle.Italic,
                    lineHeight = 28.sp, color = p.ink
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CuteButton("✎ Write", {
                        onStart(if (app.showPrompt) Entry(title = "", body = prompt + "\n\n") else null)
                    })
                    if (app.showPrompt) CuteChip("↻", false) { promptIdx++ }
                    CuteChip("🎲 memory", false) {
                        val e = live.filter { !isSealed(it) }.randomOrNull()
                        if (e != null) {
                            Sfx.play(Sfx.POP, 0.7f, 1.5f)
                            onOpen(e)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                        .background(p.border.copy(alpha = 0.2f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(goalShown).fillMaxHeight().background(p.accent)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(if (wordsToday >= goal) "$wordsToday words today · goal reached ✓" else "$wordsToday words today · goal $goal", fontSize = 11.sp, color = p.soft)
            }
        }

        Appear(2) {
            Row(
                Modifier.fillMaxWidth().clickable { onInsights() },
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatPill("🔥", "$streak", "day streak", Modifier.weight(1f))
                StatPill("📄", "${live.size}", "pages", Modifier.weight(1f))
                StatPill("★", "$favs", "favourites", Modifier.weight(1f))
            }
        }

        Appear(2) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("start from a template")
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Templates.forEach { t ->
                        CuteChip("${t.emoji} ${t.name}", false) { onStart(Entry(title = t.title, body = t.body)) }
                    }
                }
            }
        }

        Appear(3) {
            Column {
                SectionLabel("this week")
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    days.forEachIndexed { i, d ->
                        val done = perDay[i] >= CHECKIN_WORDS
                        val isToday = i == 6
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(30.dp).clip(CircleShape)
                                    .border(
                                        if (isToday) 2.dp else 1.dp,
                                        if (isToday) p.accent else p.border.copy(alpha = 0.5f),
                                        CircleShape
                                    )
                                    .background(if (done) p.accent else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                if (done) Text("✓", fontSize = 13.sp, color = onAccent(p))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                d.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault()),
                                fontSize = 10.sp, color = p.soft
                            )
                        }
                    }
                }
            }
        }

        if (memory != null) {
            Appear(4) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("✦ on this day · ${Instant.ofEpochMilli(memory.created).atZone(zone).year}")
                    EntryCard(memory, onOpen)
                }
            }
        }

        if (pinned.isNotEmpty()) {
            Appear(5) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("📌 pinned")
                    pinned.forEach { EntryCard(it, onOpen) }
                }
            }
        }

        if (recent.isNotEmpty()) {
            Appear(6) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("recent pages")
                    recent.forEach { EntryCard(it, onOpen) }
                }
            }
        }

        if (live.isEmpty()) {
            Text(
                "Your journal is empty. Tap the ✎ button to write your first page.",
                color = p.soft, fontSize = 13.sp
            )
        } else {
            Text(
                "$words words written so far",
                Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                fontSize = 11.sp, color = p.soft
            )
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
    var confirmEmpty by remember { mutableStateOf(false) }
    var oldestFirst by remember { mutableStateOf(false) }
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
        .sortedWith(
            compareByDescending<Entry> { it.pinned }
                .thenBy { if (oldestFirst) it.created else -it.created }
        )

    val allTags = space.entries.flatMap { it.tags }.distinct().sorted()
    val collections = space.entries.map { it.collection }.filter { it.isNotBlank() }.distinct().sorted()
    val moodsUsed = space.entries.map { it.mood }.filter { it.isNotBlank() }.distinct()
    val trashCount = space.entries.count { it.trashed }

    Column(Modifier.fillMaxSize()) {
        CuteField(
            query, { query = it }, "search title, text, #tags, date (2026-12-10)",
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Favourites", "Pinned", "Trash").forEach {
                CuteChip(it, filter == it) { filter = it }
            }
            CuteChip(if (oldestFirst) "↑ oldest" else "↓ newest", false) { oldestFirst = !oldestFirst }
            if (filter == "Trash" && trashCount > 0) {
                CuteChip("🗑 empty trash ($trashCount)", false) { confirmEmpty = true }
            }
        }
        if (moodsUsed.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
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
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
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
            list.groupBy { if (it.pinned) "📌 pinned" else monthLabel(it.created) }.forEach { (label, group) ->
                item(key = "header-$label") {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        SectionLabel("$label · ${group.size}")
                    }
                }
                items(group, key = { it.id }) { e ->
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) { EntryCard(e, onOpen) }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Empty trash?") },
            text = { Text("$trashCount entries will be deleted forever.") },
            confirmButton = {
                TextButton(onClick = { space.emptyTrash(); confirmEmpty = false }) { Text("Delete forever") }
            },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("Cancel") } }
        )
    }
}

// ---------------------------------------------------------------- diary hub (list + calendar)

@Composable
fun DiaryHub(space: SpaceState, onStart: (Entry?) -> Unit, onOpen: (Entry) -> Unit) {
    var mode by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CuteChip("📖 list", mode == 0) { mode = 0 }
            CuteChip("🌙 calendar", mode == 1) { mode = 1 }
        }
        if (mode == 0) JournalScreen(space, onOpen) else CalendarScreen(space, onStart, onOpen)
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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
        Spacer(Modifier.height(24.dp))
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
    var createdAt by remember { mutableStateOf(initial?.created ?: System.currentTimeMillis()) }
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
    var reading by remember { mutableStateOf(false) }
    var cheer by remember { mutableStateOf("") }
    var bumpTick by remember { mutableStateOf(0) }
    val bump = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(bumpTick) {
        if (bumpTick > 0) {
            bump.snapTo(-8f)
            bump.animateTo(
                0f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            )
        }
    }
    LaunchedEffect(cheer) {
        if (cheer.isNotEmpty()) {
            delay(2500)
            cheer = ""
        }
    }

    fun sig() = listOf(title, body, tags, collection, mood, fav, pinned, trashed, revealAt, createdAt)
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
        created = createdAt,
        updated = System.currentTimeMillis()
    )

    fun saveNow() {
        if (hasContent() && sig() != lastSaved) {
            space.save(build())
            lastSaved = sig()
            status = "Saved ✓"
        }
    }

    // Saves right before the app locks or goes to the background.
    DisposableEffect(Unit) {
        app.flushHook = { saveNow() }
        onDispose { app.flushHook = null }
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
        if (reading) {
            reading = false
        } else {
            saveNow()
            onClose()
        }
    }

    val fs = app.fontSize

    if (reading) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CuteChip("✎ keep writing", false) { reading = false }
            Text(fmt(createdAt) + (if (mood.isEmpty()) "" else "  $mood"), fontSize = 12.sp, color = p.soft)
            Text(title.ifBlank { "Untitled" }, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = p.ink)
            Text(body, fontSize = (fs + 1).sp, lineHeight = (fs * 1.7f).sp, color = p.ink)
        }
        return
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CuteChip("‹ back", false) { saveNow(); onClose() }
                CuteChip(if (fav) "★" else "☆", fav) { fav = !fav }
                CuteChip(if (pinned) "📌 pinned" else "📌", pinned) { pinned = !pinned }
                CuteChip("✦ more", more) { more = !more }
                CuteChip("👁 read", false) { saveNow(); reading = true }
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteChip("◀", false) { createdAt -= 86_400_000L }
                Text("📅 ${fmtDay(createdAt)}", fontSize = 12.sp, color = p.ink)
                CuteChip("▶", false) {
                    if (createdAt + 86_400_000L <= System.currentTimeMillis()) createdAt += 86_400_000L
                }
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
            { n ->
                val old = body
                body = n
                if (n.length > old.length) {
                    when (typedChar(old, n)) {
                        '\n' -> Sfx.carriageReturn()
                        ' ' -> Sfx.space()
                        else -> Sfx.key()
                    }
                    if (app.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    bumpTick++
                    val wOld = wordCount(old)
                    val wNew = wordCount(n)
                    if (wNew > 0 && wNew / 50 > wOld / 50) cheer = "✨ $wNew words!"
                } else if (n.length < old.length) {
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
            Text(
                if (cheer.isNotEmpty()) cheer else "${wordCount(body)} words · ${body.length} chars",
                fontSize = 11.sp, color = if (cheer.isNotEmpty()) p.ink else p.soft
            )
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
fun ChangePassDialog(title: String, space: SpaceState, onClose: (String?) -> Unit) {
    var old by remember { mutableStateOf("") }
    var n1 by remember { mutableStateOf("") }
    var n2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onClose(null) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CuteField(old, { old = it }, "current passphrase", Modifier.fillMaxWidth(), password = true)
                CuteField(n1, { n1 = it }, "new passphrase (8+)", Modifier.fillMaxWidth(), password = true)
                CuteField(n2, { n2 = it }, "repeat new passphrase", Modifier.fillMaxWidth(), password = true)
                if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    if (n1.length < 8) {
                        err = "New passphrase needs 8+ characters."
                    } else if (n1 != n2) {
                        err = "New passphrases don't match."
                    } else {
                        busy = true
                        err = ""
                        scope.launch {
                            val ok = space.changePass(old.toCharArray(), n1.toCharArray())
                            busy = false
                            if (ok) onClose("Passphrase changed ♡") else err = "Current passphrase is wrong."
                        }
                    }
                }
            ) { Text(if (busy) "working…" else "Change") }
        },
        dismissButton = { TextButton(onClick = { if (!busy) onClose(null) }) { Text("Cancel") } }
    )
}

@Composable
fun SettingsScreen(app: AppState, onBack: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf("") }
    var nick by remember { mutableStateOf(app.nickname) }
    var changing by remember { mutableStateOf(0) }
    var confirmImport by remember { mutableStateOf(false) }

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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CuteChip("‹ home", false) { onBack() }
            Spacer(Modifier.width(10.dp))
            Text("settings ✦", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = p.ink)
        }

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
            Text("daily word goal", fontSize = 11.sp, color = p.soft)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(50, 100, 250, 500).forEach { n ->
                    CuteChip("$n", app.wordGoal == n) { app.updateWordGoal(n) }
                }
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Animated sky", color = p.ink)
                    Text("Turn off to save battery.", color = p.soft, fontSize = 10.sp)
                }
                Switch(checked = app.animBg, onCheckedChange = { app.updateAnimBg(it) })
            }
        }

        PixelWindow("sound_and_touch.exe") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Typewriter sounds", Modifier.weight(1f), color = p.ink)
                Switch(checked = app.soundOn, onCheckedChange = { app.updateSoundOn(it) })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Typing buzz (haptics)", Modifier.weight(1f), color = p.ink)
                Switch(checked = app.haptics, onCheckedChange = { app.updateHaptics(it) })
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteChip("🔑 change Lock 1 passphrase", false) { changing = 1 }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteChip("🔑 change Lock 2 passphrase", false) {
                    if (app.priv.isSetUp) changing = 2 else msg = "Open the Private tab once to set up Lock 2 first."
                }
            }
            Spacer(Modifier.height(10.dp))
            CuteButton("🔒 Lock now", { app.lockAll() })
        }

        PixelWindow("backup.exe") {
            Text(
                "Your backup stays encrypted with your passphrases. Keep it somewhere safe. " +
                    "Importing replaces everything currently in the app.",
                fontSize = 12.sp, color = p.soft
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteButton("Export", {
                    app.skipNextLock = true
                    exporter.launch("private-diary-backup.zip")
                })
                CuteButton("Import", { confirmImport = true })
            }
            if (msg.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(msg, fontSize = 12.sp, color = p.ink)
            }
        }

        PixelWindow("privacy_notes.txt") {
            Text(
                "• No internet permission, accounts, ads or tracking.\n" +
                    "• Entries are encrypted (AES-256-GCM) with keys from your passphrases. " +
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

    if (changing != 0) {
        ChangePassDialog(
            if (changing == 1) "Change Lock 1 passphrase" else "Change Lock 2 passphrase",
            if (changing == 1) app.main else app.priv
        ) { result ->
            if (result != null) msg = result
            changing = 0
        }
    }
    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text("Replace everything?") },
            text = { Text("Importing a backup replaces ALL current entries. Export a backup first if unsure.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = false
                    app.skipNextLock = true
                    importer.launch(arrayOf("*/*"))
                }) { Text("Choose backup") }
            },
            dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("Cancel") } }
        )
    }
}
