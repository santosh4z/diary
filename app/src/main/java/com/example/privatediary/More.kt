package com.example.privatediary

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate

private val Lists = listOf("To-do", "Shopping", "Books to read", "Films to watch", "Dreams", "Big goals",
    "Achievements", "Ideas", "Gift ideas", "Places to visit", "Favourite quotes", "Affirmations")
private val Counters = listOf("Glasses of water", "Cups of coffee", "Minutes moved", "Hours slept", "Kind acts")
private val Pickers = mapOf(
    "Flip a coin" to listOf("Heads", "Tails"),
    "Roll a die" to (1..6).map { "$it" },
    "Yes or no" to listOf("Yes", "No", "Ask again later"),
    "Affirmation" to listOf("You are doing enough.", "Small steps count.", "You can begin again.", "Rest is allowed."),
    "Kindness idea" to listOf("Thank someone.", "Send a kind message.", "Tidy a shared space.", "Give a real compliment."),
    "Self-care idea" to listOf("Step outside.", "Stretch gently.", "Play a favourite song.", "Put your phone away a while."))
private val Timers = mapOf("1 min calm" to 60, "10 min read" to 600, "25 min focus" to 1500, "5 min break" to 300)

@Composable
private fun Chips(names: Collection<String>, sel: String, pick: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEach { CuteChip(it, it == sel) { pick(it) } }
    }
}

@Composable
fun MoreTools(app: AppState) {
    var tool by remember { mutableStateOf("") }
    val p = LocalPalette.current
    Text("Lists", color = p.soft)
    Chips(Lists, tool) { tool = it }
    Text("Today's counters", color = p.soft)
    Chips(Counters, tool) { tool = it }
    Text("Pick for me", color = p.soft)
    Chips(Pickers.keys, tool) { tool = it }
    Text("Time", color = p.soft)
    Chips(Timers.keys + "Stopwatch" + "Countdown days", tool) { tool = it }

    key(tool) {
        when {
            tool in Lists -> SavedList(app, "list-$tool.blob", "Add to $tool")
            tool in Counters -> {
                val file = "count-$tool-${LocalDate.now()}.blob"
                var n by remember { mutableStateOf(app.main.vault.loadBlob(file)?.toIntOrNull() ?: 0) }
                fun set(v: Int) { n = v.coerceAtLeast(0); app.main.vault.saveBlob(file, "$n") }
                AnimatedContent(n, label = "n") { Text("$it", fontSize = 48.sp, color = p.ink) }
                Row { CuteChip("− 1", false) { set(n - 1) }; CuteChip("+ 1", false) { set(n + 1) } }
            }
            tool in Pickers -> {
                var shown by remember { mutableStateOf("") }
                AnimatedContent(shown, label = "p") { Text(it, fontSize = 24.sp, color = p.ink) }
                CuteChip("Pick", false) { shown = Pickers.getValue(tool).filter { it != shown }.random() }
            }
            tool in Timers || tool == "Stopwatch" -> {
                var start by remember { mutableStateOf(0L) }
                var secs by remember { mutableStateOf(0) }
                val total = Timers[tool]
                LaunchedEffect(start) {
                    while (start > 0) {
                        secs = ((SystemClock.elapsedRealtime() - start) / 1000).toInt()
                        if (total != null && secs >= total) { secs = total; start = 0; Sfx.pop() }
                        delay(200)
                    }
                }
                val s = if (total != null) total - secs else secs
                Text("%d:%02d".format(s / 60, s % 60), fontSize = 48.sp, color = p.ink)
                CuteChip(if (start > 0) "Stop" else "Start", false) {
                    start = if (start > 0) 0 else SystemClock.elapsedRealtime()
                }
            }
            tool == "Countdown days" -> {
                var text by remember { mutableStateOf(app.main.vault.loadBlob("date.blob") ?: "") }
                CuteField(text, { text = it; app.main.vault.saveBlob("date.blob", it) }, "Date as 2027-12-31", Modifier.fillMaxWidth())
                runCatching { LocalDate.parse(text).toEpochDay() - LocalDate.now().toEpochDay() }.getOrNull()
                    ?.let { Text("$it days to go", fontSize = 24.sp, color = p.ink) }
            }
            else -> {}
        }
    }
}
