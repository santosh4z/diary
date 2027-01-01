package com.example.privatediary

import androidx.compose.ui.draw.shadow
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import java.io.File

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
        Box(Modifier.fillMaxSize().tapSparkles(p.accent)) {
            DiaryBackground(state.ruledPaper)
            if (!state.main.unlocked) {
                LockScreen("Private Diary", "Lock 1 · your diary passphrase", state.main)
            } else {
                MainUi(state)
                ShakeToLock(state)
                Celebrate(state)
            }
        }
    }
}

@Composable
fun MainUi(app: AppState) {
    val p = LocalPalette.current
    // tabs: 0 home, 1 diary, 2 insights, 3 private, 4 settings
    var tab by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<EditTarget?>(null) }
    var sealedAsk by remember { mutableStateOf<Pair<SpaceState, Entry>?>(null) }

    // Removes the old pet/coin save file left over from earlier versions.
    LaunchedEffect(Unit) { File(app.root, "main/game.dat").delete() }
    // Leaving the Private tab locks it again.
    LaunchedEffect(tab) { if (tab != 3) app.priv.lock() }
    val journal = remember { JournalState() }
    val privateJournal = remember(app.priv.unlocked) { JournalState() }
    // The system back button returns to Home before leaving the app.
    BackHandler(enabled = editing == null && tab != 0) { tab = 0 }

    fun open(space: SpaceState, e: Entry) {
        if (isSealed(e)) sealedAsk = Pair(space, e) else editing = EditTarget(space, e)
    }

    Crossfade(targetState = editing, animationSpec = tween(250), label = "editor") { tgt ->
        if (tgt != null) {
            EditorScreen(app, tgt.space, tgt.entry) { editing = null }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AnimatedContent(targetState = tab, label = "tabs", transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(tween(320)) { it / 3 * dir } + fadeIn(tween(320))) togetherWith
                            (slideOutHorizontally(tween(320)) { -it / 3 * dir } + fadeOut(tween(200)))
                    }) { t ->
                        when (t) {
                            0 -> HomeScreen(
                                app,
                                { editing = EditTarget(app.main, it) },
                                { open(app.main, it) },
                                { tab = 4 },
                                { tab = 2 }
                            )
                            1 -> DiaryHub(
                                app, journal,
                                { editing = EditTarget(app.main, it) },
                                { open(app.main, it) }
                            )
                            2 -> InsightsScreen(app) { open(app.main, it) }
                            3 -> if (app.priv.unlocked) {
                                Column(Modifier.fillMaxSize()) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Private Space", Modifier.weight(1f), fontSize = 18.sp, color = p.ink)
                                        CuteChip("Lock now", false, Ic.LOCK) { app.priv.lock() }
                                    }
                                    JournalScreen(app, app.priv, privateJournal) { open(app.priv, it) }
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
            title = { Text("Sealed letter") },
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
    val sel by animateFloatAsState(if (selected) 1f else 0f, tween(200), label = "dock")
    Column(
        Modifier.weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(p.accent.copy(alpha = 0.14f * sel))
            .bouncyClick { onClick() }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.graphicsLayer { scaleX = 1f + 0.25f * sel; scaleY = 1f + 0.25f * sel; translationY = -4f * sel }) {
            LineIcon(icon, if (selected) p.accent else p.soft, 22.dp, label)
        }
        Text(label, fontSize = 10.sp, color = if (selected) p.ink else p.soft)
    }
}

@Composable
fun Dock(tab: Int, onTab: (Int) -> Unit, onNew: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
            .shadow(10.dp, shape)
            .clip(shape)
            .background(p.card)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DockItem(Ic.HOME, "Home", tab == 0) { onTab(0) }
        DockItem(Ic.BOOK, "Diary", tab == 1) { onTab(1) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(54.dp).floating().shadow(6.dp, CircleShape).clip(CircleShape).background(p.accent).bouncyClick { onNew() },
                contentAlignment = Alignment.Center
            ) {
                LineIcon(Ic.PEN, if (p.dark) p.bg else p.card, 24.dp, "New page")
            }
        }
        DockItem(Ic.CHART, "Insights", tab == 2) { onTab(2) }
        DockItem(Ic.LOCK, "Private", tab == 3) { onTab(3) }
    }
}
