package com.example.privatediary

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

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
        Spacer(Modifier.height(14.dp))
        Panel(if (creating) "Create passphrase" else "Unlock") {
            if (creating) {
                Text(
                    "Create a passphrase (8+ characters). If you forget it your diary cannot be recovered. There is no backdoor.",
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
                text = if (busy) "…" else if (creating) "Create" else "Unlock",
                enabled = !busy,
                icon = Ic.LOCK,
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EntryCard(
    e: Entry,
    onOpen: (Entry) -> Unit,
    hidePreview: Boolean = false,
    compact: Boolean = false,
    onLong: ((Entry) -> Unit)? = null
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    val mood = moodOf(e.mood)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .border(1.dp, p.border.copy(alpha = 0.3f), shape)
            .background(p.card)
            .combinedClickable(
                onClick = { Sfx.pop(); onOpen(e) },
                onLongClick = { onLong?.invoke(e) }
            )
            .padding(14.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(fmtDay(e.created), fontSize = 11.sp, color = p.soft)
                if (e.pinned) { Spacer(Modifier.width(6.dp)); LineIcon(Ic.PIN, p.accent, 13.dp, "Pinned") }
                if (e.favourite) { Spacer(Modifier.width(6.dp)); LineIcon(Ic.STAR, p.accent, 13.dp, "Favourite") }
                weatherOf(e.weather)?.let { Spacer(Modifier.width(6.dp)); LineIcon(it.icon, p.soft, 13.dp, it.name) }
            }
            Spacer(Modifier.height(3.dp))
            if (isSealed(e)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LineIcon(Ic.MAIL, p.ink, 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Sealed until ${fmtDay(e.revealAt)}", fontWeight = FontWeight.Bold, color = p.ink)
                }
            } else {
                Text(
                    e.title.ifBlank { "Untitled" }, fontWeight = FontWeight.Bold, color = p.ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    if (e.body.isNotBlank() && !hidePreview) {
                        Text(e.body, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, color = p.ink)
                    }
                    val meta = listOf(e.collection, e.place).filter { it.isNotBlank() } + e.tags.map { "#$it" }
                    if (meta.isNotEmpty()) {
                        Text(meta.joinToString("  ·  "), color = p.soft, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (mood != null) {
            Spacer(Modifier.width(10.dp))
            MoodFace(mood, 30.dp)
        }
    }
}

@Composable
fun StatPill(icon: String, value: String, label: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).border(1.dp, p.border.copy(alpha = 0.3f), shape)
            .background(p.card).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LineIcon(icon, p.accent, 20.dp)
        Spacer(Modifier.height(4.dp))
        Text(value, fontWeight = FontWeight.Bold, color = p.ink, fontSize = 16.sp)
        Text(label, fontSize = 10.sp, color = p.soft, maxLines = 1)
    }
}
