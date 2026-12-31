package com.example.privatediary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale

/** A day counts towards the streak once this many words are written. */
const val CHECKIN_WORDS = 10

fun entryDate(e: Entry): LocalDate =
    Instant.ofEpochMilli(e.created).atZone(ZoneId.systemDefault()).toLocalDate()

fun entryDay(e: Entry): Long = entryDate(e).toEpochDay()

private fun format(pattern: String, ts: Long): String =
    SimpleDateFormat(pattern, Locale.getDefault()).format(Date(ts))

fun monthLabel(ts: Long): String = format("MMMM yyyy", ts)
fun longDate(ts: Long): String = format("EEEE, d MMMM yyyy", ts)
fun timeNow(): String = format("HH:mm", System.currentTimeMillis())

fun monthTitle(m: YearMonth): String =
    m.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + m.year

fun weekdayLetter(d: LocalDate): String =
    d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())

/** Days (as epoch days) on which you wrote at least CHECKIN_WORDS words. */
fun writingDays(entries: List<Entry>): Set<Long> =
    entries.filter { !it.trashed }
        .groupBy { entryDay(it) }
        .filterValues { day -> day.sumOf { wordCount(it.body) } >= CHECKIN_WORDS }
        .keys

/** Stays alive until the end of today if you wrote yesterday. */
fun currentStreak(days: Set<Long>, today: Long): Int {
    var d = if (today in days) today else today - 1
    var n = 0
    while (d in days) {
        n++
        d--
    }
    return n
}

fun bestStreak(days: Set<Long>): Int {
    var best = 0
    for (start in days) {
        if (start - 1 in days) continue
        var n = 1
        while (start + n in days) n++
        best = maxOf(best, n)
    }
    return best
}

private fun counts(items: List<String>): List<Pair<String, Int>> =
    items.filter { it.isNotBlank() }.groupingBy { it }.eachCount()
        .toList().sortedByDescending { it.second }

@Composable
private fun BarRow(label: String, value: Int, max: Int) {
    val p = LocalPalette.current
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(84.dp), fontSize = 12.sp, color = p.ink, maxLines = 1)
        PixelBar(value / maxOf(1, max).toFloat(), Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Text("$value", fontSize = 12.sp, color = p.soft)
    }
}

@Composable
private fun Breakdown(title: String, rows: List<Pair<String, Int>>) {
    if (rows.isEmpty()) return
    Panel(title) {
        rows.take(5).forEach { (name, n) -> BarRow(name, n, rows.first().second) }
    }
}

@Composable
fun InsightsScreen(app: AppState, onOpen: (Entry) -> Unit) {
    val p = LocalPalette.current
    val live = app.main.entries.filter { !it.trashed }
    val now = LocalDate.now()
    val today = now.toEpochDay()
    val days = writingDays(live)
    val words = live.sumOf { wordCount(it.body) }
    val wordsByDay = live.groupBy { entryDay(it) }.mapValues { d -> d.value.sumOf { wordCount(it.body) } }
    val recent = live.filter { entryDay(it) > today - 30 }
    val moods = counts(recent.map { it.mood })
    val months = (5 downTo 0).map { YearMonth.now().minusMonths(it.toLong()) }
    val monthWords = months.map { m ->
        live.filter { YearMonth.from(entryDate(it)) == m }.sumOf { wordCount(it.body) }
    }
    val weekdays = DayOfWeek.values().map { day -> day to live.count { entryDate(it).dayOfWeek == day } }
    val times = counts(live.map {
        when (Instant.ofEpochMilli(it.created).atZone(ZoneId.systemDefault()).hour) {
            in 5..11 -> "Morning"
            in 12..16 -> "Afternoon"
            in 17..20 -> "Evening"
            else -> "Night"
        }
    })
    val longest = live.filter { !isSealed(it) }.maxByOrNull { wordCount(it.body) }
    val rated = live.filter { it.rating > 0 }
    val open = live.filter { !isSealed(it) }.sumOf { e -> e.body.lines().count { it.startsWith("☐ ") } }
    val done = live.filter { !isSealed(it) }.sumOf { e -> e.body.lines().count { it.startsWith("☑ ") } }
    // The grid shows 12 whole weeks ending with the current one.
    val gridStart = today - (now.dayOfWeek.value - 1) - 77

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Insights", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = p.ink)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPill(Ic.SPARK, "${currentStreak(days, today)}", "current streak", Modifier.weight(1f))
            StatPill(Ic.TARGET, "${bestStreak(days)}", "best streak", Modifier.weight(1f))
            StatPill(Ic.CALENDAR, "${days.count { it > today - 30 }}/30", "active days", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPill(Ic.BOOK, "${live.size}", "pages", Modifier.weight(1f))
            StatPill(Ic.PEN, "$words", "words", Modifier.weight(1f))
            StatPill(Ic.LIST, "${if (live.isEmpty()) 0 else words / live.size}", "words a page", Modifier.weight(1f))
        }

        Panel("Last 12 weeks") {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (w in 0 until 12) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (d in 0 until 7) {
                            val day = gridStart + w * 7 + d
                            val n = wordsByDay[day] ?: 0
                            val color = when {
                                day > today -> p.bg.copy(alpha = 0f)
                                n >= app.wordGoal -> p.accent
                                n > 0 -> p.accent.copy(alpha = 0.45f)
                                else -> p.border.copy(alpha = 0.15f)
                            }
                            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(4.dp)).background(color))
                        }
                    }
                }
            }
        }

        Panel("Words by month") {
            months.forEachIndexed { i, m -> BarRow(monthTitle(m).substringBefore(' '), monthWords[i], monthWords.maxOrNull() ?: 0) }
        }

        Panel("Moods, last 30 days") {
            if (moods.isEmpty()) Text("Pick a mood while writing to see it here.", fontSize = 13.sp, color = p.soft)
            moods.forEach { (key, n) ->
                moodOf(key)?.let { m ->
                    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        MoodFace(m, 24.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(m.name, Modifier.width(60.dp), fontSize = 12.sp, color = p.ink)
                        PixelBar(n / moods.first().second.toFloat(), Modifier.weight(1f))
                        Spacer(Modifier.width(10.dp))
                        Text("$n", fontSize = 12.sp, color = p.soft)
                    }
                }
            }
        }

        if (live.isNotEmpty()) {
            Panel("Pages by weekday") {
                val max = weekdays.maxOf { it.second }
                weekdays.forEach { (day, n) ->
                    BarRow(day.getDisplayName(TextStyle.SHORT, Locale.getDefault()), n, max)
                }
            }
        }
        Breakdown("When you write", times)
        Breakdown("Weather", counts(live.map { weatherOf(it.weather)?.name ?: "" }))
        Breakdown("Places", counts(live.map { it.place }))
        Breakdown("Collections", counts(live.map { it.collection }))
        Breakdown("Top tags", counts(live.flatMap { it.tags }))

        if (rated.isNotEmpty() || open + done > 0) {
            Panel("Your days") {
                if (rated.isNotEmpty()) {
                    val avg = rated.sumOf { it.rating }.toFloat() / rated.size
                    Text("Average day rating: ${String.format(Locale.getDefault(), "%.1f", avg)} of 5", fontSize = 13.sp, color = p.ink)
                }
                if (open + done > 0) Text("To-dos: $done done, $open open", fontSize = 13.sp, color = p.ink)
            }
        }
        if (longest != null) {
            SectionLabel("Longest page")
            EntryCard(longest, onOpen, app.hidePreviews)
        }
        Text("Only your main diary is counted. Private Space stays out.", fontSize = 11.sp, color = p.soft)
        Spacer(Modifier.height(16.dp))
    }
}
