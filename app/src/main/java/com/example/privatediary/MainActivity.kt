@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.privatediary

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {
    private lateinit var state: AppState
    private var leftAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Hides content in recent-apps and blocks screenshots.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        state = AppState(applicationContext)
        setContent { DiaryTheme { App(state) } }
    }

    override fun onStop() {
        super.onStop()
        if (state.skipNextLock) {
            state.skipNextLock = false
            leftAt = 0L
            return
        }
        leftAt = SystemClock.elapsedRealtime()
        if (state.timeoutSec == 0) state.lockAll()
    }

    override fun onStart() {
        super.onStart()
        if (leftAt != 0L) {
            val secs = (SystemClock.elapsedRealtime() - leftAt) / 1000
            if (secs >= state.timeoutSec) state.lockAll()
            leftAt = 0L
        }
    }
}

@Composable
fun DiaryTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content
    )
}

class EditTarget(val space: SpaceState, val entry: Entry?)

fun fmt(ts: Long): String =
    SimpleDateFormat("EEE, d MMM yyyy · HH:mm", Locale.getDefault()).format(Date(ts))

fun dayKey(ts: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(ts))

@Composable
fun App(state: AppState) {
    Surface(Modifier.fillMaxSize()) {
        if (!state.main.unlocked) {
            LockScreen("Private Diary", "Lock 1 — app passphrase", state.main)
        } else {
            MainUi(state)
        }
    }
}

@Composable
fun LockScreen(title: String, subtitle: String, space: SpaceState) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val creating = !space.isSetUp

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        if (creating) {
            Text(
                "Create a passphrase (at least 8 characters). If you forget it, your data cannot be recovered.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(
            value = pass, onValueChange = { pass = it },
            label = { Text("Passphrase") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        if (creating) {
            OutlinedTextField(
                value = confirm, onValueChange = { confirm = it },
                label = { Text("Confirm passphrase") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (msg.isNotEmpty()) {
            Text(msg, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(12.dp))
        Button(enabled = !busy, onClick = {
            if (creating) {
                if (pass.length < 8) { msg = "Use at least 8 characters."; return@Button }
                if (pass != confirm) { msg = "Passphrases don't match."; return@Button }
            }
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
        }) { Text(if (creating) "Create" else "Unlock") }
        if (busy) {
            Spacer(Modifier.height(12.dp))
            CircularProgressIndicator()
        }
    }
}

@Composable
fun MainUi(state: AppState) {
    var tab by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<EditTarget?>(null) }

    // Leaving the Private tab locks it again.
    LaunchedEffect(tab) { if (tab != 2) state.priv.lock() }

    val target = editing
    if (target != null) {
        EditorScreen(target.space, target.entry) { editing = null }
    } else {
        val tabs = listOf("📖" to "Journal", "📅" to "Calendar", "🔒" to "Private", "⚙️" to "Settings")
        Scaffold(
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            icon = { Text(t.first) }, label = { Text(t.second) }
                        )
                    }
                }
            },
            floatingActionButton = {
                if (tab == 0 || (tab == 2 && state.priv.unlocked)) {
                    ExtendedFloatingActionButton(onClick = {
                        editing = EditTarget(if (tab == 0) state.main else state.priv, null)
                    }) { Text("＋ New entry") }
                }
            }
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                when (tab) {
                    0 -> EntryListScreen(state.main) { editing = EditTarget(state.main, it) }
                    1 -> CalendarScreen(state.main) { editing = EditTarget(state.main, it) }
                    2 -> if (state.priv.unlocked) {
                        Column {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Private Space", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                                TextButton(onClick = { state.priv.lock() }) { Text("Lock now") }
                            }
                            EntryListScreen(state.priv) { editing = EditTarget(state.priv, it) }
                        }
                    } else {
                        LockScreen("Private Space", "Lock 2 — separate passphrase", state.priv)
                    }
                    else -> SettingsScreen(state)
                }
            }
        }
    }
}

@Composable
fun EntryRow(e: Entry, onOpen: (Entry) -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clickable { onOpen(e) }
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                (if (e.favourite) "★ " else "") + e.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.titleMedium
            )
            Text(fmt(e.created), style = MaterialTheme.typography.labelSmall)
            if (e.collection.isNotBlank()) {
                Text("📁 ${e.collection}", style = MaterialTheme.typography.labelMedium)
            }
            if (e.body.isNotBlank()) {
                Text(e.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (e.tags.isNotEmpty()) {
                Text(
                    e.tags.joinToString("  ") { "#$it" },
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
fun EntryListScreen(space: SpaceState, onOpen: (Entry) -> Unit) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    var tag by remember { mutableStateOf<String?>(null) }
    val activeTag = tag

    val list = space.entries
        .filter { e ->
            when (filter) {
                "Trash" -> e.trashed
                "Favourites" -> e.favourite && !e.trashed
                else -> !e.trashed
            }
        }
        .filter { e -> activeTag == null || activeTag in e.tags }
        .filter { e ->
            query.isBlank() || listOf(e.title, e.body, e.collection, e.tags.joinToString(" "), dayKey(e.created))
                .any { it.contains(query, ignoreCase = true) }
        }
    val allTags = space.entries.flatMap { it.tags }.distinct().sorted()

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Search title, text, tags, date (2026-12-10)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Favourites", "Trash").forEach {
                FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it) })
            }
            allTags.forEach { t ->
                FilterChip(
                    selected = activeTag == t,
                    onClick = { tag = if (activeTag == t) null else t },
                    label = { Text("#$t") }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (list.isEmpty()) {
            Text("No entries here yet.", Modifier.padding(16.dp))
        }
        LazyColumn(Modifier.weight(1f)) {
            items(list, key = { it.id }) { e -> EntryRow(e, onOpen) }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
fun CalendarScreen(space: SpaceState, onOpen: (Entry) -> Unit) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    val zone = ZoneId.systemDefault()
    val byDay = space.entries.filter { !it.trashed }
        .groupBy { Instant.ofEpochMilli(it.created).atZone(zone).toLocalDate() }
    val sel = selected

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { month = month.minusMonths(1) }) { Text("◀") }
            Text(
                month.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault()) + " " + month.year,
                Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium
            )
            TextButton(onClick = { month = month.plusMonths(1) }) { Text("▶") }
        }
        Row {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center)
            }
        }
        val offset = month.atDay(1).dayOfWeek.value - 1
        val days = month.lengthOfMonth()
        val rows = (offset + days + 6) / 7
        for (r in 0 until rows) {
            Row {
                for (c in 0 until 7) {
                    val d = r * 7 + c - offset + 1
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp)) {
                        if (d in 1..days) {
                            val date = month.atDay(d)
                            Column(
                                Modifier.fillMaxSize().clip(CircleShape)
                                    .background(
                                        if (sel == date) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable { selected = date },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text("$d")
                                Text(
                                    if (byDay.containsKey(date)) "•" else " ",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val dayEntries = if (sel != null) byDay[sel].orEmpty() else emptyList()
        if (sel != null && dayEntries.isEmpty()) Text("No entries on this day.")
        LazyColumn(Modifier.weight(1f)) {
            items(dayEntries, key = { it.id }) { e -> EntryRow(e, onOpen) }
        }
    }
}

@Composable
fun EditorScreen(space: SpaceState, initial: Entry?, onClose: () -> Unit) {
    val id = remember { initial?.id ?: UUID.randomUUID().toString() }
    val created = remember { initial?.created ?: System.currentTimeMillis() }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var tags by remember { mutableStateOf(initial?.tags?.joinToString(", ") ?: "") }
    var collection by remember { mutableStateOf(initial?.collection ?: "") }
    var fav by remember { mutableStateOf(initial?.favourite ?: false) }
    var trashed by remember { mutableStateOf(initial?.trashed ?: false) }
    var status by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    fun sig() = listOf(title, body, tags, collection, fav, trashed).joinToString("\u0001")
    fun hasContent() = title.isNotBlank() || body.isNotBlank()
    var lastSaved by remember { mutableStateOf(sig()) }

    fun build() = Entry(
        id, title.trim(), body,
        tags.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        collection.trim(), fav, trashed, created, System.currentTimeMillis()
    )

    fun saveNow() {
        if (hasContent()) {
            space.save(build())
            lastSaved = sig()
            status = "Saved ✓"
        }
    }

    // Autosave 1 second after you stop typing.
    LaunchedEffect(sig()) {
        if (sig() != lastSaved && hasContent()) {
            status = "Saving…"
            delay(1000)
            saveNow()
        }
    }

    BackHandler { saveNow(); onClose() }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { saveNow(); onClose() }) { Text("‹ Back") }
            Text(status, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
            TextButton(onClick = { fav = !fav }) { Text(if (fav) "★ Favourite" else "☆ Favourite") }
        }
        OutlinedTextField(
            value = title, onValueChange = { title = it },
            label = { Text("Title") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = collection, onValueChange = { collection = it },
                label = { Text("Collection") }, singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = tags, onValueChange = { tags = it },
                label = { Text("Tags (comma separated)") }, singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = body, onValueChange = { body = it },
            label = { Text("Write here…") },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            val words = body.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
            Text("$words words · ${body.length} characters", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            if (!trashed) {
                TextButton(onClick = {
                    if (hasContent()) { trashed = true; saveNow() }
                    onClose()
                }) { Text("Move to trash") }
            } else {
                TextButton(onClick = { trashed = false; saveNow(); onClose() }) { Text("Restore") }
                TextButton(onClick = { confirmDelete = true }) { Text("Delete forever") }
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

@Composable
fun SettingsScreen(state: AppState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf("") }

    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) scope.launch {
            msg = try {
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri)!!.use { Backup.write(state.root, it) }
                }
                "Encrypted backup saved."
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
                        Backup.restore(state.root, it, state.importTmp)
                    }
                }
                if (ok) {
                    state.main.afterImport()
                    state.priv.afterImport()
                    "Backup restored. Unlock with the passphrases from that backup."
                } else {
                    "That file is not a valid diary backup."
                }
            } catch (e: Exception) {
                "Import failed: ${e.message}"
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        Text("Auto-lock after leaving the app", style = MaterialTheme.typography.titleMedium)
        listOf(0 to "Immediately", 30 to "30 seconds", 60 to "1 minute", 300 to "5 minutes").forEach { (sec, label) ->
            Row(
                Modifier.fillMaxWidth().clickable { state.setTimeout(sec) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = state.timeoutSec == sec, onClick = { state.setTimeout(sec) })
                Text(label)
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { state.lockAll() }) { Text("Lock now") }

        Spacer(Modifier.height(24.dp))
        Text("Backup", style = MaterialTheme.typography.titleMedium)
        Text(
            "Your backup stays encrypted with your passphrases. Keep it somewhere safe. " +
                "Importing replaces everything currently in the app.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                state.skipNextLock = true
                exporter.launch("private-diary-backup.zip")
            }) { Text("Export backup") }
            OutlinedButton(onClick = {
                state.skipNextLock = true
                importer.launch(arrayOf("*/*"))
            }) { Text("Import backup") }
        }
        if (msg.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(msg)
        }

        Spacer(Modifier.height(24.dp))
        Text("Privacy & limits", style = MaterialTheme.typography.titleMedium)
        Text(
            "• No internet permission, accounts, ads or tracking.\n" +
                "• Entries are encrypted (AES-256-GCM) with keys derived from your passphrases. " +
                "The two locks use different keys.\n" +
                "• Forgotten passphrases cannot be recovered. There is no backdoor.\n" +
                "• This protects against casual access and a lost locked phone. It cannot protect " +
                "against malware, a rooted phone, someone who knows your passphrase, or " +
                "screenshots/exports you make yourself.\n" +
                "• Entry file names and timestamps are not hidden; entry contents are.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
