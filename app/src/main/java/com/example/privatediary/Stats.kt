package com.example.privatediary

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** A day counts towards the streak once this many words are written. */
const val CHECKIN_WORDS = 10

fun entryDay(e: Entry): Long =
    Instant.ofEpochMilli(e.created).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

fun monthLabel(ts: Long): String =
    SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(ts))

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

@Composable
fun InsightsScreen(app: AppState) {
    val p = LocalPalette.current
    val live = app.main.entries.filter { !it.trashed }
    val today = LocalDate.now().toEpochDay()
    val days = writingDays(live)
    val words = live.sumOf { wordCount(it.body) }
    val lastMonth = live.filter { entryDay(it) > today - 30 }
    val moods = lastMonth.filter { it.mood.isNotBlank() }
        .groupingBy { it.mood }.eachCount()
        .entries.sortedByDescending { it.value }
    val tags = live.flatMap { it.tags }
        .groupingBy { it }.eachCount()
        .entries.sortedByDescending { it.value }.take(5)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("your writing ✦", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = p.ink)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPill("🔥", "${currentStreak(days, today)}", "current streak", Modifier.weight(1f))
            StatPill("🏅", "${bestStreak(days)}", "best streak", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPill("📄", "${live.size}", "pages", Modifier.weight(1f))
            StatPill("✎", "$words", "words", Modifier.weight(1f))
            StatPill("📅", "${days.count { it > today - 30 }}", "days of last 30", Modifier.weight(1f))
        }

        PixelWindow("moods.exe") {
            Text("last 30 days", fontSize = 11.sp, color = p.soft)
            Spacer(Modifier.height(6.dp))
            if (moods.isEmpty()) {
                Text("Pick a mood while writing to see it here.", fontSize = 13.sp, color = p.soft)
            }
            val total = moods.sumOf { it.value }
            moods.forEach { (mood, count) ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(mood, fontSize = 20.sp)
                    Spacer(Modifier.width(10.dp))
                    PixelBar(count / total.toFloat(), Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    Text("$count", fontSize = 12.sp, color = p.ink)
                }
            }
        }

        if (tags.isNotEmpty()) {
            PixelWindow("top_tags.txt") {
                tags.forEach { (tag, count) ->
                    Text("#$tag  ·  $count", fontSize = 13.sp, color = p.ink)
                }
            }
        }

        Text(
            "Only your main diary is counted. Private Space stays out.",
            fontSize = 11.sp, color = p.soft
        )
        Spacer(Modifier.height(16.dp))
    }
}
