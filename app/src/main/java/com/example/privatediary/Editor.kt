@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.privatediary

import androidx.compose.ui.draw.shadow
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

private val ListMarks = listOf("• ", "☐ ", "☑ ")

/** Carries a bullet or checkbox on to the next line when Enter is pressed. */
fun continueList(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    val at = new.selection.start
    if (new.text.length != old.text.length + 1 || at < 1 || new.text[at - 1] != '\n') return new
    val start = new.text.lastIndexOf('\n', at - 2) + 1
    val line = new.text.substring(start, at - 1)
    val mark = ListMarks.firstOrNull { line.startsWith(it) } ?: return new
    if (line == mark) {
        // Enter on an empty item ends the list.
        return TextFieldValue(new.text.removeRange(start, at), TextRange(start))
    }
    val next = if (mark == "☑ ") "☐ " else mark
    return TextFieldValue(
        new.text.substring(0, at) + next + new.text.substring(at),
        TextRange(at + next.length)
    )
}

fun pageAsText(e: Entry): String = buildString {
    appendLine(e.title.ifBlank { "Untitled" })
    appendLine(fmt(e.created))
    moodOf(e.mood)?.let { appendLine("Mood: ${it.name}") }
    weatherOf(e.weather)?.let { appendLine("Weather: ${it.name}") }
    if (e.place.isNotBlank()) appendLine("Place: ${e.place}")
    appendLine()
    appendLine(e.body)
}

@Composable
fun DayPicker(start: Long, onDone: (Long?) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = start)
    DatePickerDialog(
        onDismissRequest = { onDone(null) },
        confirmButton = {
            TextButton(onClick = {
                val ms = state.selectedDateMillis
                // The picker reports midnight UTC, so convert to noon local time on that date.
                onDone(
                    ms?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                            .atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }
                )
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancel") } }
    ) { DatePicker(state = state) }
}

@Composable
private fun ScrollRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
fun EditorScreen(app: AppState, space: SpaceState, initial: Entry?, onClose: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current

    val id = remember { initial?.id ?: UUID.randomUUID().toString() }
    val existed = remember { space.entries.any { it.id == initial?.id } }
    var createdAt by remember { mutableStateOf(initial?.created ?: System.currentTimeMillis()) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember {
        val start = initial?.body ?: ""
        mutableStateOf(TextFieldValue(start, TextRange(start.length)))
    }
    var tags by remember { mutableStateOf(initial?.tags?.joinToString(", ") ?: "") }
    var collection by remember { mutableStateOf(initial?.collection ?: "") }
    var place by remember { mutableStateOf(initial?.place ?: "") }
    var mood by remember { mutableStateOf(initial?.mood ?: "") }
    var weather by remember { mutableStateOf(initial?.weather ?: "") }
    var rating by remember { mutableStateOf(initial?.rating ?: 0) }
    var fav by remember { mutableStateOf(initial?.favourite ?: false) }
    var pinned by remember { mutableStateOf(initial?.pinned ?: false) }
    var trashed by remember { mutableStateOf(initial?.trashed ?: false) }
    var revealAt by remember { mutableStateOf(initial?.revealAt ?: 0L) }

    var status by remember { mutableStateOf("") }
    var more by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var focus by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(0) }
    var undo by remember { mutableStateOf(listOf<TextFieldValue>()) }
    var redo by remember { mutableStateOf(listOf<TextFieldValue>()) }
    var lastStep by remember { mutableStateOf(0L) }

    fun sig() = listOf(
        title, body.text, tags, collection, place, mood, weather, rating,
        fav, pinned, trashed, revealAt, createdAt
    ).joinToString("\u0001")

    var lastSaved by remember { mutableStateOf(sig()) }

    fun hasContent() = title.isNotBlank() || body.text.isNotBlank()

    fun build() = Entry(
        id = id,
        title = title.trim(),
        body = body.text,
        tags = tags.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct(),
        collection = collection.trim(),
        mood = mood,
        favourite = fav,
        pinned = pinned,
        trashed = trashed,
        revealAt = revealAt,
        created = createdAt,
        updated = System.currentTimeMillis(),
        weather = weather,
        place = place.trim(),
        rating = rating
    )

    fun saveNow() {
        // An existing page is saved even if you clear all its text.
        if ((hasContent() || existed) && sig() != lastSaved) {
            space.save(build())
            lastSaved = sig()
            status = "Saved"
        }
    }

    fun close() {
        saveNow()
        onClose()
    }

    fun pushUndo(before: TextFieldValue) {
        undo = (undo + before).takeLast(100)
        redo = emptyList()
    }

    fun insert(piece: String) {
        pushUndo(body)
        val from = body.selection.min
        val text = body.text.replaceRange(from, body.selection.max, piece)
        body = TextFieldValue(text, TextRange(from + piece.length))
    }

    /** Puts a list or quote mark at the start of the current line. */
    fun startLine(mark: String) {
        pushUndo(body)
        val cursor = body.selection.min
        val start = if (cursor == 0) 0 else body.text.lastIndexOf('\n', cursor - 1) + 1
        val text = body.text.substring(0, start) + mark + body.text.substring(start)
        body = TextFieldValue(text, TextRange(cursor + mark.length))
    }

    fun type(raw: TextFieldValue) {
        val old = body
        val new = continueList(old, raw)
        if (new.text != old.text) {
            val now = System.currentTimeMillis()
            // One undo step per word or pause, not per letter.
            if (undo.isEmpty() || now - lastStep > 1500 || new.text.endsWith(" ") ||
                kotlin.math.abs(new.text.length - old.text.length) > 1
            ) {
                pushUndo(old)
                lastStep = now
            }
            if (new.text.length > old.text.length) {
                val at = new.selection.start
                when (if (at > 0) new.text[at - 1] else ' ') {
                    '\n' -> Sfx.carriageReturn()
                    ' ' -> Sfx.space()
                    else -> Sfx.key()
                }
                if (app.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else {
                Sfx.back()
            }
        }
        body = new
    }

    DisposableEffect(Unit) {
        app.flushHook = { saveNow() }
        onDispose { app.flushHook = null }
    }
    LaunchedEffect(sig()) {
        if (sig() != lastSaved && (hasContent() || existed)) {
            status = "Saving…"
            delay(1000)
            saveNow()
        }
    }
    BackHandler {
        when {
            reading -> reading = false
            focus -> focus = false
            else -> close()
        }
    }

    val face = when (app.fontStyle) {
        1 -> FontFamily.SansSerif
        2 -> FontFamily.Monospace
        else -> FontFamily.Serif
    }
    val spacing = when (app.lineSpacing) {
        0 -> 1.3f
        2 -> 2.0f
        else -> 1.6f
    }
    val writing = TextStyle(
        color = p.ink, fontFamily = face,
        fontSize = app.fontSize.sp, lineHeight = (app.fontSize * spacing).sp
    )
    val words = wordCount(body.text)

    if (reading) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScrollRow {
                CuteChip("Edit", false, Ic.PEN) { reading = false }
                CuteChip("A-", false) { if (app.fontSize > 12) app.updateFontSize(app.fontSize - 1) }
                CuteChip("A+", false) { if (app.fontSize < 28) app.updateFontSize(app.fontSize + 1) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(fmt(createdAt), Modifier.weight(1f), fontSize = 12.sp, color = p.soft)
                moodOf(mood)?.let { MoodFace(it, 30.dp) }
            }
            Text(title.ifBlank { "Untitled" }, fontSize = 30.sp, lineHeight = 36.sp, fontFamily = face, fontWeight = FontWeight.Bold, color = p.ink)
            val lines = body.text.split("\n")
            lines.forEachIndexed { i, line ->
                if (line.startsWith("☐ ") || line.startsWith("☑ ")) {
                    val done = line.startsWith("☑ ")
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            val changed = lines.toMutableList()
                            changed[i] = (if (done) "☐ " else "☑ ") + line.drop(2)
                            pushUndo(body)
                            body = TextFieldValue(changed.joinToString("\n"))
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LineIcon(if (done) Ic.CHECK else Ic.BOX, p.accent, 18.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(line.drop(2), style = writing, color = if (done) p.soft else p.ink)
                    }
                } else {
                    Text(line, style = writing)
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconChip(Ic.BACK, "Back") { close() }
            Text(status, Modifier.weight(1f).padding(horizontal = 10.dp), fontSize = 11.sp, color = p.soft)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconChip(Ic.STAR, "Favourite", fav) { fav = !fav }
                IconChip(Ic.PIN, "Pin", pinned) { pinned = !pinned }
                IconChip(Ic.EYE, "Read") { saveNow(); reading = true }
                IconChip(Ic.FOCUS, "Focus mode", focus) { focus = !focus; more = false }
                IconChip(Ic.MORE, "More", more) { more = !more; focus = false }
            }
        }

        if (!focus) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable { picking = 1 }) {
                    Text(longDate(createdAt), fontSize = 12.sp, color = p.soft)
                    Text("Tap to change date", fontSize = 10.sp, color = p.soft)
                }
                Image(
                    painterResource(R.drawable.typewriter),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                )
            }
        }

        BasicTextField(
            value = title,
            onValueChange = { title = it },
            singleLine = true,
            textStyle = TextStyle(color = p.ink, fontFamily = face, fontSize = 22.sp, fontWeight = FontWeight.Bold),
            cursorBrush = SolidColor(p.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { field ->
                Box {
                    if (title.isEmpty()) Text("Title", fontSize = 22.sp, color = p.soft)
                    field()
                }
            }
        )

        if (!focus) {
            ScrollRow {
                Moods.forEach { m ->
                    Box(
                        Modifier.clip(CircleShape)
                            .background(if (mood == m.key) p.accent2 else Color.Transparent)
                            .clickable { Sfx.pop(); mood = if (mood == m.key) "" else m.key }
                            .padding(3.dp)
                    ) { MoodFace(m, 28.dp) }
                }
            }
        }

        if (more) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())
                    .border(1.dp, p.border.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .background(p.card, RoundedCornerShape(14.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionLabel("Weather")
                ScrollRow {
                    Weathers.forEach { w ->
                        CuteChip(w.name, weather == w.key, w.icon) { weather = if (weather == w.key) "" else w.key }
                    }
                }
                SectionLabel("Rate your day")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..5).forEach { n ->
                        IconChip(Ic.STAR, "$n of 5", rating >= n) { rating = if (rating == n) 0 else n }
                    }
                }
                CuteField(place, { place = it }, "Place", Modifier.fillMaxWidth())
                CuteField(collection, { collection = it }, "Collection", Modifier.fillMaxWidth())
                val collections = space.entries.map { it.collection }.filter { it.isNotBlank() }.distinct()
                if (collections.isNotEmpty()) {
                    ScrollRow { collections.forEach { c -> CuteChip(c, collection == c) { collection = c } } }
                }
                CuteField(tags, { tags = it }, "Tags, separated by commas", Modifier.fillMaxWidth())
                val used = tags.split(",").map { it.trim().removePrefix("#") }
                val others = space.entries.flatMap { it.tags }.distinct().filter { it !in used }
                if (others.isNotEmpty()) {
                    ScrollRow {
                        others.forEach { t ->
                            CuteChip("#$t", false) {
                                tags = if (tags.isBlank()) t else tags.trim().removeSuffix(",") + ", " + t
                            }
                        }
                    }
                }
                SectionLabel(if (revealAt > System.currentTimeMillis()) "Sealed until ${fmtDay(revealAt)}" else "Seal as a letter")
                ScrollRow {
                    val day = 86_400_000L
                    CuteChip("Not sealed", revealAt == 0L) { revealAt = 0L }
                    CuteChip("1 week", false) { revealAt = System.currentTimeMillis() + 7 * day }
                    CuteChip("1 month", false) { revealAt = System.currentTimeMillis() + 30 * day }
                    CuteChip("1 year", false) { revealAt = System.currentTimeMillis() + 365 * day }
                    CuteChip("Pick date", false, Ic.CALENDAR) { picking = 2 }
                }
                SectionLabel("Page")
                ScrollRow {
                    CuteChip("Copy", false, Ic.COPY) {
                        clipboard.setText(AnnotatedString(pageAsText(build())))
                        status = "Copied"
                    }
                    CuteChip("Share", false, Ic.SHARE) {
                        saveNow()
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, pageAsText(build()))
                        ctx.startActivity(Intent.createChooser(send, "Share page"))
                    }
                    CuteChip("Duplicate", false, Ic.COPY) {
                        if (hasContent()) {
                            saveNow()
                            val now = System.currentTimeMillis()
                            space.save(
                                build().copy(
                                    id = UUID.randomUUID().toString(),
                                    title = (title.trim() + " (copy)").trim(),
                                    pinned = false, created = now, updated = now
                                )
                            )
                            status = "Duplicated"
                        }
                    }
                    CuteChip(if (trashed) "Restore" else "Trash", false, Ic.TRASH) {
                        trashed = !trashed
                        close()
                    }
                    if (trashed) CuteChip("Delete forever", false, Ic.CLOSE) { confirmDelete = true }
                }
            }
        }

        if (!focus) VoiceRow(app, body.text) { insert(it) }

        BasicTextField(
            value = body,
            onValueChange = { type(it) },
            textStyle = writing,
            cursorBrush = SolidColor(p.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f).fillMaxWidth()
                .shadow(3.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(p.card)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            decorationBox = { field ->
                Box(Modifier.fillMaxSize()) {
                    if (body.text.isEmpty()) Text("Start writing…", style = writing, color = p.soft)
                    field()
                }
            }
        )

        ScrollRow {
            IconChip(Ic.UNDO, "Undo") {
                undo.lastOrNull()?.let {
                    redo = redo + body
                    body = it
                    undo = undo.dropLast(1)
                }
            }
            IconChip(Ic.REDO, "Redo") {
                redo.lastOrNull()?.let {
                    undo = undo + body
                    body = it
                    redo = redo.dropLast(1)
                }
            }
            IconChip(Ic.BOX, "Checkbox") { startLine("☐ ") }
            IconChip(Ic.LIST, "Bullet") { startLine("• ") }
            IconChip(Ic.QUOTE, "Quote") { startLine("❝ ") }
            IconChip(Ic.LINE, "Divider") { insert("\n———\n") }
            IconChip(Ic.CLOCK, "Insert time") { insert(timeNow() + " ") }
            IconChip(Ic.CALENDAR, "Insert date") { insert(fmtDay(System.currentTimeMillis()) + " ") }
        }
        if (!focus) {
            PixelBar(words / app.wordGoal.toFloat())
        }
        val minutes = maxOf(1, (words + 199) / 200)
        Text("$words words · ${body.text.length} characters · $minutes min read", fontSize = 11.sp, color = p.soft)
    }

    if (picking != 0) {
        val sealing = picking == 2
        DayPicker(if (sealing) System.currentTimeMillis() else createdAt) { chosen ->
            if (chosen != null) {
                if (sealing) {
                    if (chosen > System.currentTimeMillis()) revealAt = chosen
                } else {
                    createdAt = minOf(chosen, System.currentTimeMillis())
                }
            }
            picking = 0
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete permanently?") },
            text = { Text("This cannot be undone.") },
            confirmButton = { TextButton(onClick = { space.delete(id); onClose() }) { Text("Delete forever") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}
