@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.privatediary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

/** Kept outside the screen so filters and scroll position survive opening a page. */
class JournalState {
    var query by mutableStateOf("")
    var filter by mutableStateOf("All")
    var mood by mutableStateOf("")
    var label by mutableStateOf("")
    var sort by mutableStateOf(0)
    var calendar by mutableStateOf(false)
    val list = LazyListState()

    fun clear() {
        query = ""
        filter = "All"
        mood = ""
        label = ""
    }
}

private val Filters = listOf("All", "Favourites", "Pinned", "Best days", "To-dos", "Sealed", "Trash")
private val Sorts = listOf("Newest", "Oldest", "Longest")

@Composable
fun JournalScreen(app: AppState, space: SpaceState, ui: JournalState, onOpen: (Entry) -> Unit) {
    val p = LocalPalette.current
    var confirmEmpty by remember { mutableStateOf(false) }
    var actions by remember { mutableStateOf<Entry?>(null) }

    val list = space.entries
        .filter { e ->
            when (ui.filter) {
                "Trash" -> e.trashed
                "Favourites" -> e.favourite && !e.trashed
                "Pinned" -> e.pinned && !e.trashed
                "Best days" -> e.rating >= 4 && !e.trashed
                "To-dos" -> !isSealed(e) && e.body.contains("☐") && !e.trashed
                "Sealed" -> isSealed(e) && !e.trashed
                else -> !e.trashed
            }
        }
        .filter { ui.mood.isEmpty() || it.mood == ui.mood }
        .filter { ui.label.isEmpty() || it.collection == ui.label || ui.label.removePrefix("#") in it.tags }
        .filter { e ->
            ui.query.isBlank() || listOf(
                e.title, if (isSealed(e)) "" else e.body, e.collection, e.place,
                e.tags.joinToString(" "), dayKey(e.created), moodOf(e.mood)?.name ?: ""
            ).any { it.contains(ui.query.trim(), ignoreCase = true) }
        }
        .let { found ->
            when (ui.sort) {
                1 -> found.sortedBy { it.created }
                2 -> found.sortedByDescending { wordCount(it.body) }
                else -> found.sortedByDescending { it.created }
            }
        }

    val groups = list.groupBy { if (ui.sort == 2) "By length" else monthLabel(it.created) }
    val labels = (space.entries.map { it.collection }.filter { it.isNotBlank() } +
        space.entries.flatMap { it.tags }.map { "#$it" }).distinct().sorted()
    val trashCount = space.entries.count { it.trashed }
    val filtered = ui.query.isNotBlank() || ui.filter != "All" || ui.mood.isNotEmpty() || ui.label.isNotEmpty()

    Column(Modifier.fillMaxSize()) {
        CuteField(
            ui.query, { ui.query = it }, "Search words, tags, places, dates",
            Modifier.fillMaxWidth().padding(horizontal = 12.dp)
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CuteChip(Sorts[ui.sort], false, Ic.LIST) { ui.sort = (ui.sort + 1) % Sorts.size }
            CuteChip(if (app.compactList) "Compact" else "Detailed", false) { app.updateCompactList(!app.compactList) }
            Filters.forEach { CuteChip(it, ui.filter == it) { ui.filter = it } }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Moods.forEach { m ->
                Box(
                    Modifier.clip(CircleShape)
                        .background(if (ui.mood == m.key) p.accent2 else Color.Transparent)
                        .clickable { ui.mood = if (ui.mood == m.key) "" else m.key }
                        .padding(3.dp)
                ) { MoodFace(m, 24.dp) }
            }
            labels.forEach { l ->
                CuteChip(l, ui.label == l) { ui.label = if (ui.label == l) "" else l }
            }
        }
        Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${list.size} ${if (list.size == 1) "page" else "pages"} · hold a page for options",
                Modifier.weight(1f), fontSize = 11.sp, color = p.soft
            )
            if (filtered) CuteChip("Clear", false, Ic.CLOSE) { ui.clear() }
        }
        if (ui.filter == "Trash" && trashCount > 0) {
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteChip("Restore all", false, Ic.UNDO) { space.restoreTrash() }
                CuteChip("Empty trash", false, Ic.TRASH) { confirmEmpty = true }
            }
        }
        if (list.isEmpty()) EmptyState("No pages here", "Write a new page or clear your filters.")
        LazyColumn(Modifier.weight(1f), state = ui.list) {
            groups.forEach { (month, group) ->
                item(key = "header-$month") {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        SectionLabel("$month · ${group.size}")
                    }
                }
                items(group, key = { it.id }) { e ->
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 5.dp)) {
                        EntryCard(e, onOpen, app.hidePreviews, app.compactList) { actions = it }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    val chosen = actions
    if (chosen != null) {
        fun act(changed: Entry) {
            space.save(changed)
            actions = null
        }
        AlertDialog(
            onDismissRequest = { actions = null },
            title = { Text(if (isSealed(chosen)) "Sealed letter" else chosen.title.ifBlank { "Untitled" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CuteChip(if (chosen.pinned) "Unpin" else "Pin", false, Ic.PIN) { act(chosen.copy(pinned = !chosen.pinned)) }
                    CuteChip(if (chosen.favourite) "Remove favourite" else "Favourite", false, Ic.STAR) {
                        act(chosen.copy(favourite = !chosen.favourite))
                    }
                    CuteChip("Duplicate", false, Ic.COPY) {
                        val t = System.currentTimeMillis()
                        act(chosen.copy(id = UUID.randomUUID().toString(), pinned = false, created = t, updated = t))
                    }
                    CuteChip(if (chosen.trashed) "Restore" else "Move to trash", false, Ic.TRASH) {
                        act(chosen.copy(trashed = !chosen.trashed))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { actions = null }) { Text("Close") } }
        )
    }
    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Empty trash?") },
            text = { Text("$trashCount pages will be deleted forever.") },
            confirmButton = {
                TextButton(onClick = { space.emptyTrash(); confirmEmpty = false }) { Text("Delete forever") }
            },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun DiaryHub(app: AppState, ui: JournalState, onStart: (Entry?) -> Unit, onOpen: (Entry) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CuteChip("List", !ui.calendar, Ic.LIST) { ui.calendar = false }
            CuteChip("Calendar", ui.calendar, Ic.CALENDAR) { ui.calendar = true }
        }
        if (ui.calendar) CalendarScreen(app, onStart, onOpen) else JournalScreen(app, app.main, ui, onOpen)
    }
}

@Composable
fun CalendarScreen(app: AppState, onStart: (Entry?) -> Unit, onOpen: (Entry) -> Unit) {
    val p = LocalPalette.current
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val live = app.main.entries.filter { !it.trashed }
    val byDay = live.groupBy { entryDate(it) }
    val inMonth = live.filter { YearMonth.from(entryDate(it)) == month }
    val today = LocalDate.now()
    val sunday = app.weekStartsSunday

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Panel("") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconChip(Ic.BACK, "Previous month") { month = month.minusMonths(1) }
                Text(
                    monthTitle(month), Modifier.weight(1f), textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold, color = p.ink
                )
                IconChip(Ic.NEXT, "Next month") { month = month.plusMonths(1) }
            }
            Spacer(Modifier.height(8.dp))
            val names = if (sunday) listOf("S", "M", "T", "W", "T", "F", "S") else listOf("M", "T", "W", "T", "F", "S", "S")
            Row {
                names.forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp, color = p.soft)
                }
            }
            val first = month.atDay(1).dayOfWeek.value
            val offset = if (sunday) first % 7 else first - 1
            val total = month.lengthOfMonth()
            val rows = (offset + total + 6) / 7
            for (r in 0 until rows) {
                Row {
                    for (c in 0 until 7) {
                        val d = r * 7 + c - offset + 1
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp)) {
                            if (d in 1..total) {
                                val date = month.atDay(d)
                                val pages = byDay[date].orEmpty()
                                val words = pages.sumOf { wordCount(it.body) }
                                val fill = when {
                                    selected == date -> p.accent2
                                    pages.isNotEmpty() -> p.accent.copy(alpha = if (words >= app.wordGoal) 0.45f else 0.2f)
                                    else -> Color.Transparent
                                }
                                Box(
                                    Modifier.fillMaxSize().clip(CircleShape).background(fill)
                                        .bouncyClick { selected = date },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "$d", fontSize = 12.sp,
                                        fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected == date) onAccent(p) else if (date == today) p.accent else p.ink
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${inMonth.size} pages · ${inMonth.sumOf { wordCount(it.body) }} words · " +
                        "${inMonth.map { entryDate(it) }.distinct().size} days",
                    Modifier.weight(1f), fontSize = 11.sp, color = p.soft
                )
                CuteChip("Today", false) { month = YearMonth.now(); selected = LocalDate.now() }
            }
        }

        val pages = byDay[selected].orEmpty()
        SectionLabel(longDate(selected.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()))
        if (pages.isEmpty()) Text("Nothing written on this day.", color = p.soft, fontSize = 13.sp)
        pages.forEach { EntryCard(it, onOpen, app.hidePreviews) }
        if (!selected.isAfter(today)) {
            CuteButton("Write for this day", {
                val at = selected.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                onStart(Entry(created = minOf(at, System.currentTimeMillis())))
            }, icon = Ic.PEN)
        }
        Spacer(Modifier.height(24.dp))
    }
}
