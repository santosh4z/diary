package com.example.privatediary
import android.app.Activity
import android.content.*
import android.hardware.*
import android.hardware.biometrics.BiometricPrompt
import android.os.*
import android.security.keystore.*
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.Base64
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec

/** Shake the phone firmly to lock everything. */
@Composable
fun ShakeToLock(app: AppState) {
    val c = LocalContext.current
    DisposableEffect(Unit) {
        val sm = c.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val (x, y, z) = e.values
                if (x * x + y * y + z * z > 700f) { app.flushHook?.invoke(); app.lockAll() }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sm.registerListener(l, sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l) }
    }
}

/** Voice typing and read aloud, shown in the editor. */
@Composable
fun VoiceRow(app: AppState, text: String, onSpoken: (String) -> Unit) {
    val c = LocalContext.current
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        val engine = TextToSpeech(c) {}
        tts = engine
        onDispose { engine.shutdown() }
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { onSpoken("$it ") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CuteChip("Speak", false) {
            app.skipNextLock = true
            try {
                mic.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM))
            } catch (e: ActivityNotFoundException) { app.skipNextLock = false }
        }
        CuteChip("Read aloud", false) { tts?.speak(text.take(3900), TextToSpeech.QUEUE_FLUSH, null, "page") }
        CuteChip("Stop", false) { tts?.stop() }
    }
}

/** A small encrypted checklist. */
@Composable
fun SavedList(app: AppState, file: String, hint: String, defaults: String = "") {
    var items by remember(file) {
        mutableStateOf((app.main.vault.loadBlob(file) ?: defaults).split("\n").filter { it.isNotBlank() })
    }
    var fresh by remember { mutableStateOf("") }
    fun save(l: List<String>) { items = l; app.main.vault.saveBlob(file, l.joinToString("\n")) }
    items.forEachIndexed { i, s ->
        val done = s.startsWith("✓ ")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(done, { save(items.toMutableList().also { it[i] = if (done) s.drop(2) else "✓ $s" }) })
            Text(s.removePrefix("✓ "), Modifier.weight(1f), color = LocalPalette.current.ink)
            TextButton({ save(items.filterIndexed { n, _ -> n != i }) }) { Text("✕") }
        }
    }
    CuteField(fresh, { fresh = it }, hint, Modifier.fillMaxWidth())
    CuteChip("Add", false) { if (fresh.isNotBlank()) { save(items + fresh.trim()); fresh = "" } }
}

@Composable
private fun Breathe() {
    val a by rememberInfiniteTransition(label = "b").animateFloat(
        0.45f, 1f, infiniteRepeatable(tween(4000), RepeatMode.Reverse), label = "s")
    var last by remember { mutableStateOf(0f) }
    var inhale by remember { mutableStateOf(true) }
    SideEffect { if (a != last) { inhale = a > last; last = a } }
    Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(160.dp).scale(a).background(LocalPalette.current.accent.copy(alpha = 0.35f), CircleShape))
        Text(if (inhale) "Breathe in" else "Breathe out", color = LocalPalette.current.ink)
    }
}

@Composable
private fun Shredder() {
    var worry by remember { mutableStateOf("") }
    var going by remember { mutableStateOf(false) }
    val a by animateFloatAsState(if (going) 1f else 0f, tween(if (going) 1800 else 0), label = "w",
        finishedListener = { if (it == 1f) { worry = ""; going = false } })
    CuteField(worry, { worry = it }, "A worry. It is never saved.",
        Modifier.fillMaxWidth().graphicsLayer { alpha = 1f - a; translationY = a * 250f; rotationZ = a * 14f; scaleX = 1f - a },
        singleLine = false)
    CuteChip("Let it go", false) { if (worry.isNotBlank()) going = true }
}

@Composable
private fun Sprint() {
    var left by remember { mutableStateOf(300) }
    var run by remember { mutableStateOf(false) }
    LaunchedEffect(run) {
        val end = SystemClock.elapsedRealtime() + left * 1000L
        while (run && left > 0) {
            delay(250)
            left = ((end - SystemClock.elapsedRealtime() + 999) / 1000).toInt().coerceAtLeast(0)
        }
    }
    Text("%d:%02d".format(left / 60, left % 60), style = MaterialTheme.typography.displayMedium, color = LocalPalette.current.ink)
    PixelBar(1f - left / 300f)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CuteChip(if (run) "Pause" else "Start", false) { run = !run }
        CuteChip("Reset", false) { run = false; left = 300 }
    }
}

@Composable
fun Toolbox(app: AppState) {
    var open by remember { mutableStateOf("") }
    Panel("Toolbox") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Habits", "Gratitude jar", "Bucket list", "Breathe", "Worry shredder", "5 min sprint", "More").forEach {
                CuteChip(it, open == it) { open = if (open == it) "" else it }
            }
        }
        when (open) {
            "Habits" -> SavedList(app, "habits-${LocalDate.now()}.blob", "New habit for today", "Drink water\nMove\nRead\nSleep early")
            "Gratitude jar" -> SavedList(app, "jar.blob", "Something good that happened")
            "Bucket list" -> SavedList(app, "bucket.blob", "Something I want to do")
            "Breathe" -> Breathe()
            "Worry shredder" -> Shredder()
            "5 min sprint" -> Sprint()
            "More" -> MoreTools(app)
        }
    }
}
