package com.example.privatediary

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
                            if (ok) onClose("Passphrase changed") else err = "Current passphrase is wrong."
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
                app.markBackup()
                "Encrypted backup saved"
            } catch (e: Exception) {
                "Export failed: ${e.message}"
            }
        }
    }

    val textExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            // Gather the text now, while the diary is certainly unlocked.
            val text = app.main.entries.filter { !it.trashed && !isSealed(it) }
                .sortedBy { it.created }
                .joinToString("\n----------\n\n") { pageAsText(it) }
            scope.launch {
                msg = try {
                    withContext(Dispatchers.IO) {
                        ctx.contentResolver.openOutputStream(uri)!!.use { it.write(text.toByteArray()) }
                    }
                    "Text file saved. Anyone can read it, so keep it safe."
                } catch (e: Exception) {
                    "Export failed: ${e.message}"
                }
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
            IconChip(Ic.BACK, "Back") { onBack() }
            Spacer(Modifier.width(10.dp))
            Text("Settings", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = p.ink)
        }

        Panel("Appearance") {
            Text("Theme", fontSize = 11.sp, color = p.soft)
            Choices {
                Palettes.forEachIndexed { i, pal -> CuteChip(pal.name, app.themeIdx == i) { app.setTheme(i) } }
            }
            Toggle("Ruled paper background", app.ruledPaper) { app.updateRuledPaper(it) }
            CuteField(
                nick, { nick = it; app.updateNickname(it) }, "Nickname (shown on Home, not secret)",
                Modifier.fillMaxWidth()
            )
        }

        Panel("Writing") {
            Text("Text size", fontSize = 11.sp, color = p.soft)
            Choices {
                listOf(14 to "Small", 16 to "Medium", 19 to "Large", 22 to "Extra large").forEach { (v, l) ->
                    CuteChip(l, app.fontSize == v) { app.updateFontSize(v) }
                }
            }
            Text("Font", fontSize = 11.sp, color = p.soft)
            Choices {
                listOf("Serif", "Sans", "Typewriter").forEachIndexed { i, l ->
                    CuteChip(l, app.fontStyle == i) { app.updateFontStyle(i) }
                }
            }
            Text("Line spacing", fontSize = 11.sp, color = p.soft)
            Choices {
                listOf("Tight", "Normal", "Wide").forEachIndexed { i, l ->
                    CuteChip(l, app.lineSpacing == i) { app.updateLineSpacing(i) }
                }
            }
            Text("Daily word goal", fontSize = 11.sp, color = p.soft)
            Choices {
                listOf(50, 100, 250, 500).forEach { n -> CuteChip("$n", app.wordGoal == n) { app.updateWordGoal(n) } }
            }
            Toggle("Daily prompt", app.showPrompt) { app.updateShowPrompt(it) }
            Toggle("Daily line of inspiration", app.showQuote) { app.updateShowQuote(it) }
            Toggle("Week starts on Sunday", app.weekStartsSunday) { app.updateWeekStart(it) }
        }

        Panel("Sound and touch") {
            Toggle("Typewriter sounds", app.soundOn) { app.updateSoundOn(it) }
            Toggle("Typing vibration", app.haptics) { app.updateHaptics(it) }
            Text("Volume", fontSize = 11.sp, color = p.soft)
            Choices {
                listOf("Soft", "Medium", "Loud").forEachIndexed { i, l ->
                    CuteChip(l, app.soundVol == i + 1) { app.updateSoundVol(i + 1); Sfx.key() }
                }
            }
        }

        Panel("Security") {
            Toggle("Hide page previews in lists", app.hidePreviews) { app.updateHidePreviews(it) }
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
                CuteChip("Change Lock 1 passphrase", false, Ic.LOCK) { changing = 1 }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteChip("Change Lock 2 passphrase", false, Ic.LOCK) {
                    if (app.priv.isSetUp) changing = 2 else msg = "Open the Private tab once to set up Lock 2 first."
                }
            }
            Spacer(Modifier.height(10.dp))
            FingerSetting(app.main)
            Spacer(Modifier.height(10.dp))
            CuteButton("Lock now", { app.lockAll() }, icon = Ic.LOCK)
        }

        Panel("Backup") {
            Text(
                "Your backup stays encrypted with your passphrases. Keep it somewhere safe. " +
                    "Importing replaces everything currently in the app.",
                fontSize = 12.sp, color = p.soft
            )
            Text(
                if (app.lastBackup == 0L) "No backup recorded yet." else "Last backup: ${fmtDay(app.lastBackup)}",
                fontSize = 12.sp, color = p.ink
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuteButton("Export", {
                    app.skipNextLock = true
                    exporter.launch("private-diary-backup.zip")
                })
                CuteButton("Import", { confirmImport = true })
            }
            Spacer(Modifier.height(8.dp))
            CuteChip("Export as plain text (not encrypted)", false, Ic.SHARE) {
                app.skipNextLock = true
                textExporter.launch("my-diary.txt")
            }
            if (msg.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(msg, fontSize = 12.sp, color = p.ink)
            }
        }

        Panel("Privacy") {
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

@Composable
private fun Choices(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
private fun Toggle(text: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), color = LocalPalette.current.ink, fontSize = 13.sp)
        Switch(checked = on, onCheckedChange = change)
    }
}
