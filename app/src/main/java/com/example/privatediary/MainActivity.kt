package com.example.privatediary

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private lateinit var state: AppState
    private var leftAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                window.navigationBarColor = p.bar.toArgb()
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
        Box(Modifier.fillMaxSize().cuteBg()) {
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
    var tab by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<EditTarget?>(null) }
    var notice by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { app.loadGame() }
    // Leaving the Private tab locks it again.
    LaunchedEffect(tab) { if (tab != 3) app.priv.lock() }
    LaunchedEffect(notice) {
        if (notice.isNotEmpty()) {
            delay(2500)
            notice = ""
        }
    }

    fun open(space: SpaceState, e: Entry) {
        if (isSealed(e)) {
            notice = "💌 This letter opens on ${fmtDay(e.revealAt)}"
        } else {
            editing = EditTarget(space, e)
        }
    }

    Crossfade(targetState = editing, animationSpec = tween(250), label = "editor") { tgt ->
        if (tgt != null) {
            EditorScreen(app, tgt.space, tgt.entry) { editing = null }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Crossfade(targetState = tab, animationSpec = tween(250), label = "tabs") { t ->
                        when (t) {
                            0 -> HomeScreen(app, { editing = EditTarget(app.main, it) }, { open(app.main, it) })
                            1 -> JournalScreen(app.main) { open(app.main, it) }
                            2 -> CalendarScreen(
                                app.main,
                                onStart = { editing = EditTarget(app.main, it) },
                                onOpen = { open(app.main, it) }
                            )
                            3 -> if (app.priv.unlocked) {
                                Column(Modifier.fillMaxSize()) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(18.dp),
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
                            5 -> PetsScreen(app)
                            else -> SettingsScreen(app)
                        }
                    }

                    if (tab == 1 || (tab == 3 && app.priv.unlocked)) {
                        CuteButton(
                            "＋ new",
                            { editing = EditTarget(if (tab == 1) app.main else app.priv, null) },
                            Modifier.align(Alignment.BottomEnd).padding(16.dp)
                        )
                    }
                    if (notice.isNotEmpty()) {
                        Box(
                            Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
                                .clip(RoundedCornerShape(50))
                                .border(2.dp, p.border, RoundedCornerShape(50))
                                .background(p.card)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) { Text(notice, fontSize = 12.sp, color = p.ink) }
                    }
                }
                BottomBar(tab) { tab = it }
            }
        }
    }
}

@Composable
fun BottomBar(tab: Int, onTab: (Int) -> Unit) {
    val p = LocalPalette.current
    val items = listOf("🏠" to "home", "📖" to "diary", "🌙" to "days", "🔒" to "private", "🐾" to "pets", "⚙️" to "settings")
    val ids = listOf(0, 1, 2, 3, 5, 4)
    Row(
        Modifier.fillMaxWidth().background(p.bar).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        items.forEachIndexed { idx, item ->
        val i = ids[idx]
            Column(
                Modifier.clip(RoundedCornerShape(12.dp))
                    .background(if (tab == i) p.card else Color.Transparent)
                    .bouncyClick { onTab(i) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(item.first, fontSize = 20.sp)
                Text(item.second, fontSize = 10.sp, color = p.barText)
            }
        }
    }
}
