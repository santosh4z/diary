package com.example.privatediary

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.draw.shadow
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
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var finger by remember { mutableStateOf(title == "Private Diary" && Finger.isOn(ctx)) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(48.dp))
        Image(
            painterResource(R.drawable.logo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(128.dp).floating().shadow(10.dp, CircleShape).clip(CircleShape).border(4.dp, p.card, CircleShape)
        )
        Spacer(Modifier.height(12.dp))
        Text(title, fontSize = 30.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = p.ink)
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
            if (title == "Private Diary" && !creating) {
                Spacer(Modifier.height(10.dp))
                CuteButton(if (finger) "Unlock with fingerprint" else "Set up fingerprint", enabled = !busy, onClick = {
                    fun use(secret: String) = scope.launch {
                        busy = true
                        if (!space.unlock(secret.toCharArray())) {
                            Finger.off(ctx); finger = false; busy = false
                            msg = "Passphrase changed. Set up fingerprint again."
                        }
                    }
                    if (finger) Finger.ask(ctx, null) { if (it != null) use(it) else { msg = Finger.error }; Unit }
                    else if (pass.isEmpty()) msg = "Type your passphrase above once, then tap Set up fingerprint."
                    else if (!space.vault.unlock(pass.toCharArray())) msg = "Wrong passphrase."
                    else Finger.ask(ctx, pass) {
                        if (it != null) { finger = true; use(it) }
                        else { space.lock(); msg = "Fingerprint not set up: " + Finger.error }
                    }
                    Unit
                })
            }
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
    val shape = RoundedCornerShape(20.dp)
    val mood = moodOf(e.mood)
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min)
            .shadow(3.dp, shape).clip(shape)
            .background(p.card)
            .combinedClickable(
                onClick = { Sfx.pop(); onOpen(e) },
                onLongClick = { onLong?.invoke(e) }
            )
    ) {
        // The spine takes the colour of the mood.
        Box(Modifier.width(5.dp).fillMaxHeight().background(mood?.color ?: p.accent.copy(alpha = 0.45f)))
        Column(
            Modifier.width(56.dp).padding(top = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                dayNumber(e.created), fontSize = 24.sp, color = p.ink,
                fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold
            )
            Text(monthShort(e.created), fontSize = 10.sp, color = p.soft, letterSpacing = 1.sp)
        }
        Column(Modifier.weight(1f).padding(top = 14.dp, bottom = 14.dp, end = 12.dp)) {
            if (isSealed(e)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LineIcon(Ic.MAIL, p.accent, 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Sealed letter", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = p.ink)
                }
                Text("Opens ${fmtDay(e.revealAt)}", fontSize = 12.sp, color = p.soft)
            } else {
                Text(
                    e.title.ifBlank { "Untitled" }, fontSize = 17.sp, color = p.ink,
                    fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    if (e.body.isNotBlank() && !hidePreview) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            e.body, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            fontSize = 13.sp, lineHeight = 19.sp, color = p.ink.copy(alpha = 0.75f)
                        )
                    }
                    val meta = listOf(e.collection, e.place).filter { it.isNotBlank() } + e.tags.map { "#$it" }
                    if (meta.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            meta.joinToString("  ·  "), color = p.accent, fontSize = 11.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        Column(
            Modifier.padding(top = 12.dp, end = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (mood != null) MoodFace(mood, 28.dp)
            weatherOf(e.weather)?.let { LineIcon(it.icon, p.soft, 14.dp, it.name) }
            if (e.pinned) LineIcon(Ic.PIN, p.accent, 14.dp, "Pinned")
            if (e.favourite) LineIcon(Ic.STAR, p.accent, 14.dp, "Favourite")
        }
    }
}

@Composable
fun StatPill(icon: String, value: String, label: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.shadow(2.dp, shape).clip(shape).background(p.card).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LineIcon(icon, p.accent, 18.dp)
        Spacer(Modifier.height(6.dp))
        Text(value, fontSize = 22.sp, color = p.ink, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        Text(label, fontSize = 10.sp, color = p.soft, maxLines = 1)
    }
}
