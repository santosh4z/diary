package com.example.privatediary

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun HomeScreen(
    app: AppState,
    onStart: (Entry?) -> Unit,
    onOpen: (Entry) -> Unit,
    onSettings: () -> Unit,
    onInsights: () -> Unit
) {
    val p = LocalPalette.current
    val live = app.main.entries.filter { !it.trashed }
    val now = LocalDate.now()
    val today = now.toEpochDay()
    val hour = LocalTime.now().hour
    val greet = when {
        hour < 5 -> "Good night"
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }
    val nick = app.nickname.trim()
    val wordsToday = live.filter { entryDay(it) == today }.sumOf { wordCount(it.body) }
    val goal = app.wordGoal
    val days = (6 downTo 0).map { now.minusDays(it.toLong()) }
    val perDay = days.map { d -> live.filter { entryDate(it) == d }.sumOf { wordCount(it.body) } }
    val top = maxOf(goal, perDay.maxOrNull() ?: 0)
    val pinned = live.filter { it.pinned }
    val recent = live.filter { !it.pinned }.take(4)
    val last = live.filter { !isSealed(it) }.maxByOrNull { it.updated }
    val flashbacks = listOf(
        "One week ago" to live.firstOrNull { entryDate(it) == now.minusWeeks(1) },
        "One month ago" to live.firstOrNull { entryDate(it) == now.minusMonths(1) },
        "On this day" to live.firstOrNull {
            val d = entryDate(it)
            d.monthValue == now.monthValue && d.dayOfMonth == now.dayOfMonth && d.year < now.year
        }
    )
    var promptShift by remember { mutableStateOf(0) }
    val prompt = Prompts[((today + promptShift) % Prompts.size).toInt()]
    val backupDue = live.size >= 5 && System.currentTimeMillis() - app.lastBackup > 14 * 86_400_000L

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SkyHeader(
            hour,
            greet + (if (nick.isEmpty()) "" else ", $nick"),
            longDate(System.currentTimeMillis()),
            onSettings
        )

        if (app.showQuote) {
            Text(
                Quotes[(today % Quotes.size).toInt()],
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                textAlign = TextAlign.Center, fontSize = 14.sp, lineHeight = 21.sp,
                fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = p.soft
            )
        }

        Panel("Today's page") {
            Text(
                if (app.showPrompt) prompt else "What is on your mind today?",
                fontSize = 22.sp, lineHeight = 30.sp, fontFamily = FontFamily.Serif, color = p.ink
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteButton("Write", {
                    onStart(if (app.showPrompt) Entry(body = prompt + "\n\n") else null)
                }, icon = Ic.PEN)
                if (app.showPrompt) IconChip(Ic.SHUFFLE, "Another prompt") { promptShift++ }
            }
            Spacer(Modifier.height(14.dp))
            PixelBar(wordsToday / goal.toFloat())
            Spacer(Modifier.height(6.dp))
            Text(
                if (wordsToday >= goal) "$wordsToday words today, goal reached" else "$wordsToday of $goal words today",
                fontSize = 11.sp, color = p.soft
            )
        }

        Toolbox(app)

        Panel("How do you feel?") {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Moods.forEach { m ->
                    Column(
                        Modifier.clickable { Sfx.pop(); onStart(Entry(mood = m.key)) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        MoodFace(m, 36.dp)
                        Text(m.name, fontSize = 10.sp, color = p.soft)
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().clickable { onInsights() },
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatPill(Ic.SPARK, "${currentStreak(writingDays(live), today)}", "day streak", Modifier.weight(1f))
            StatPill(Ic.BOOK, "${live.size}", "pages", Modifier.weight(1f))
            StatPill(Ic.STAR, "${live.count { it.favourite }}", "favourites", Modifier.weight(1f))
        }

        Panel("This week") {
            Row(
                Modifier.fillMaxWidth().height(80.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEachIndexed { i, d ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.fillMaxWidth()
                                .height((4 + 56 * perDay[i] / top).dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (perDay[i] >= CHECKIN_WORDS) p.accent else p.border.copy(alpha = 0.25f))
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(weekdayLetter(d), fontSize = 10.sp, color = p.soft)
                    }
                }
            }
        }

        if (last != null) {
            SectionLabel("Continue writing")
            EntryCard(last, onOpen, app.hidePreviews, compact = true)
            CuteChip("Open a random page", false, Ic.SHUFFLE) {
                live.filter { !isSealed(it) }.randomOrNull()?.let(onOpen)
            }
        }

        SectionLabel("Templates")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Templates.forEach { t ->
                val tile = RoundedCornerShape(18.dp)
                Column(
                    Modifier.width(92.dp)
                        .bouncyClick { onStart(Entry(title = t.title, body = t.body)) }
                        .shadow(2.dp, tile).clip(tile).background(p.card)
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LineIcon(t.icon, p.accent, 26.dp)
                    Spacer(Modifier.height(8.dp))
                    Text(t.name, fontSize = 11.sp, color = p.ink, maxLines = 1)
                }
            }
        }

        flashbacks.forEach { (label, e) ->
            if (e != null) {
                SectionLabel(label)
                EntryCard(e, onOpen, app.hidePreviews)
            }
        }
        if (pinned.isNotEmpty()) {
            SectionLabel("Pinned")
            pinned.forEach { EntryCard(it, onOpen, app.hidePreviews) }
        }
        if (recent.isNotEmpty()) {
            SectionLabel("Recent pages")
            recent.forEach { EntryCard(it, onOpen, app.hidePreviews) }
        }
        if (backupDue) {
            Panel("Backup reminder") {
                Text("Your diary has not been backed up in the last 14 days.", fontSize = 13.sp, color = p.ink)
                Spacer(Modifier.height(8.dp))
                CuteButton("Back up now", { onSettings() }, icon = Ic.SHARE)
            }
        }
        if (live.isEmpty()) {
            EmptyState("Your first page is waiting", "Tap the pen button below and write one line about today.")
        }
        Spacer(Modifier.height(16.dp))
    }
}
