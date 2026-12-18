package com.example.privatediary

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    private lateinit var state: AppState
    private var leftAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val log = getSharedPreferences("crash", MODE_PRIVATE)
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            log.edit().putString("e", e.stackTraceToString().take(3000)).commit()
            old?.uncaughtException(t, e)
        }
        log.getString("e", null)?.let {
            log.edit().remove("e").apply()
            android.app.AlertDialog.Builder(this)
                .setTitle("Last crash")
                .setMessage(it)
                .setPositiveButton("Copy") { _, _ ->
                    val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", it))
                    android.widget.Toast.makeText(this, "Copied. Paste it in the chat", android.widget.Toast.LENGTH_LONG).show()
                }
                .setNegativeButton("Close", null)
                .show()
        }
        Sfx.init(applicationContext)
        state = AppState(applicationContext)
        if (state.secure) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }
        setContent {
            val p = Palettes[state.themeIdx.coerceIn(0, Palettes.size - 1)]
            LaunchedEffect(state.secure) {
                if (state.secure) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            SideEffect {
                window.statusBarColor = p.bg.toArgb()
                window.navigationBarColor = p.bg2.toArgb()
                WindowCompat.getInsetsController(window, window.decorView)?.let {
                    it.isAppearanceLightStatusBars = !p.dark
                    it.isAppearanceLightNavigationBars = !p.dark
                }
            }
            DiaryTheme(p) { App(state) }
        }
    }

    override fun onStop() {
        super.onStop()
        // Save anything being typed BEFORE the vault can lock.
        state.flushHook?.invoke()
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

class EditTarget(val space: SpaceState, val entry: Entry?)

@Composable
fun App(state: AppState) {
    val p = LocalPalette.current
    Surface(Modifier.fillMaxSize(), color = Color.Transparent, contentColor = p.ink) {
        Box(Modifier.fillMaxSize()) {
            DreamBackground(state.animBg)
            if (!state.main.unlocked) {
                LockScreen("Private Diary", "Lock 1 · your diary passphrase", state.main)
            } else {
                MainUi(state)
            }
            RewardHost(state)
        }
    }
}

@Composable
fun MainUi(app: AppState) {
    val p = LocalPalette.current
    // tabs: 0 home, 1 diary, 2 pet, 3 private, 4 settings
    var tab by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<EditTarget?>(null) }
    var sealedAsk by remember { mutableStateOf<Pair<SpaceState, Entry>?>(null) }

    LaunchedEffect(Unit) { app.loadGame() }
    // Leaving the Private tab locks it again.
    LaunchedEffect(tab) { if (tab != 3) app.priv.lock() }

    fun open(space: SpaceState, e: Entry) {
        if (isSealed(e)) sealedAsk = Pair(space, e) else editing = EditTarget(space, e)
    }

    Crossfade(targetState = editing, animationSpec = tween(250), label = "editor") { tgt ->
        if (tgt != null) {
            EditorScreen(app, tgt.space, tgt.entry) { editing = null }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Crossfade(targetState = tab, animationSpec = tween(250), label = "tabs") { t ->
                        when (t) {
                            0 -> HomeScreen(
                                app,
                                { editing = EditTarget(app.main, it) },
                                { open(app.main, it) },
                                { tab = 4 }
                            )
                            1 -> DiaryHub(
                                app.main,
                                { editing = EditTarget(app.main, it) },
                                { open(app.main, it) }
                            )
                            2 -> PetScreen(app)
                            3 -> if (app.priv.unlocked) {
                                Column(Modifier.fillMaxSize()) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "🔒 Private Space ✦", Modifier.weight(1f),
                                            fontSize = 16.sp, color = p.ink
                                        )
                                        CuteChip("lock now", false) { app.priv.lock() }
                                    }
                                    JournalScreen(app.priv) { open(app.priv, it) }
                                }
                            } else {
                                LockScreen("Private Space", "Lock 2 · a different passphrase", app.priv)
                            }
                            else -> SettingsScreen(app) { tab = 0 }
                        }
                    }
                }
                Dock(tab, { tab = it }) {
                    editing = EditTarget(if (tab == 3 && app.priv.unlocked) app.priv else app.main, null)
                }
            }
        }
    }

    val ask = sealedAsk
    if (ask != null) {
        AlertDialog(
            onDismissRequest = { sealedAsk = null },
            title = { Text("💌 Sealed letter") },
            text = { Text("This letter opens on ${fmtDay(ask.second.revealAt)}. Open it early? That unseals it.") },
            confirmButton = {
                TextButton(onClick = {
                    val e = ask.second.copy(revealAt = 0L)
                    ask.first.save(e)
                    sealedAsk = null
                    editing = EditTarget(ask.first, e)
                }) { Text("Open early") }
            },
            dismissButton = { TextButton(onClick = { sealedAsk = null }) { Text("Keep sealed") } }
        )
    }
}

@Composable
fun RowScope.DockItem(icon: String, label: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    val sel by animateFloatAsState(
        if (selected) 1f else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "dock"
    )
    Column(
        Modifier.weight(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(p.accent2.copy(alpha = 0.55f * sel))
            .bouncyClick { onClick() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(icon, fontSize = 20.sp, modifier = Modifier.graphicsLayer { scaleX = 1f + 0.2f * sel; scaleY = 1f + 0.2f * sel })
        Text(label, fontSize = 9.sp, color = p.ink.copy(alpha = 0.55f + 0.45f * sel))
    }
}

@Composable
fun Dock(tab: Int, onTab: (Int) -> Unit, onNew: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(28.dp)
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        1f, 1.08f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p"
    )
    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth()
                .drawBehind {
                    val o = 4.dp.toPx()
                    drawRoundRect(
                        p.border.copy(alpha = 0.35f),
                        topLeft = Offset(o, o), size = size, cornerRadius = CornerRadius(28.dp.toPx())
                    )
                }
                .clip(shape)
                .border(2.dp, p.border, shape)
                .background(Brush.horizontalGradient(listOf(p.card.copy(alpha = 0.97f), p.bar.copy(alpha = 0.9f))))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockItem("🏠", "home", tab == 0) { onTab(0) }
            DockItem("📖", "diary", tab == 1) { onTab(1) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.offset(y = (-10).dp).size(54.dp)
                        .graphicsLayer { scaleX = pulse; scaleY = pulse }
                        .clip(CircleShape)
                        .border(3.dp, p.border, CircleShape)
                        .background(Brush.linearGradient(listOf(p.accent2, p.accent)))
                        .bouncyClick { onNew() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("✎", fontSize = 24.sp, color = onAccent(p))
                }
            }
            DockItem("🐾", "pet", tab == 2) { onTab(2) }
            DockItem("🔒", "private", tab == 3) { onTab(3) }
        }
    }
}
