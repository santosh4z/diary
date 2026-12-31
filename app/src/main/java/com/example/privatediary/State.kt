package com.example.privatediary

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class SpaceState(val vault: Vault) {
    var unlocked by mutableStateOf(false)
    var isSetUp by mutableStateOf(vault.isSetUp())
    var entries by mutableStateOf(listOf<Entry>())

    suspend fun setup(p: CharArray) {
        withContext(Dispatchers.Default) { vault.setup(p) }
        p.fill(' ')
        isSetUp = true
        entries = emptyList()
        unlocked = true
    }

    suspend fun unlock(p: CharArray): Boolean {
        val ok = withContext(Dispatchers.Default) { vault.unlock(p) }
        p.fill(' ')
        if (ok) {
            entries = withContext(Dispatchers.Default) { vault.loadAll() }.sortedByDescending { it.created }
            unlocked = true
        }
        return ok
    }

    suspend fun changePass(old: CharArray, fresh: CharArray): Boolean {
        val wasUnlocked = unlocked
        val ok = withContext(Dispatchers.Default) { vault.changePassphrase(old, fresh) }
        if (!wasUnlocked) vault.lock()
        return ok
    }

    fun lock() {
        vault.lock()
        unlocked = false
        entries = emptyList()
    }

    fun save(e: Entry) {
        vault.save(e)
        entries = (entries.filter { it.id != e.id } + e).sortedByDescending { it.created }
    }

    fun delete(id: String) {
        vault.delete(id)
        entries = entries.filter { it.id != id }
    }

    fun emptyTrash() {
        entries.filter { it.trashed }.forEach { vault.delete(it.id) }
        entries = entries.filter { !it.trashed }
    }

    fun restoreTrash() {
        entries.filter { it.trashed }.forEach { save(it.copy(trashed = false)) }
    }

    fun afterImport() {
        lock()
        isSetUp = vault.isSetUp()
    }
}

class AppState(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    val root = File(ctx.filesDir, "diary")
    val importTmp = File(ctx.filesDir, "diary_import")

    private val recovered = run {
        Backup.recover(root)
        Vault.recover(File(root, "main"))
        Vault.recover(File(root, "private"))
    }

    val main = SpaceState(Vault(File(root, "main")))
    val priv = SpaceState(Vault(File(root, "private")))
    var skipNextLock = false
    var flushHook: (() -> Unit)? = null

    var timeoutSec by mutableStateOf(prefs.getInt("timeout", 30))
        private set
    var themeIdx by mutableStateOf(prefs.getInt("theme", 3))
        private set
    var fontSize by mutableStateOf(prefs.getInt("font", 16))
        private set
    var fontStyle by mutableStateOf(prefs.getInt("face", 0))
        private set
    var lineSpacing by mutableStateOf(prefs.getInt("spacing", 1))
        private set
    var wordGoal by mutableStateOf(prefs.getInt("goal", 100))
        private set
    var showPrompt by mutableStateOf(prefs.getBoolean("prompt", true))
        private set
    var showQuote by mutableStateOf(prefs.getBoolean("quote", true))
        private set
    var hidePreviews by mutableStateOf(prefs.getBoolean("hide", false))
        private set
    var compactList by mutableStateOf(prefs.getBoolean("compact", false))
        private set
    var weekStartsSunday by mutableStateOf(prefs.getBoolean("sunday", false))
        private set
    var ruledPaper by mutableStateOf(prefs.getBoolean("ruled", true))
        private set
    var secure by mutableStateOf(prefs.getBoolean("secure", true))
        private set
    var nickname by mutableStateOf(prefs.getString("nick", "") ?: "")
        private set
    var soundOn by mutableStateOf(prefs.getBoolean("sound", true))
        private set
    var soundVol by mutableStateOf(prefs.getInt("vol", 2))
        private set
    var haptics by mutableStateOf(prefs.getBoolean("haptics", true))
        private set
    var lastBackup by mutableStateOf(prefs.getLong("backup", 0L))
        private set

    init {
        applySound()
    }

    private fun applySound() {
        Sfx.enabled = soundOn
        Sfx.volume = when (soundVol) {
            1 -> 0.35f
            3 -> 1f
            else -> 0.7f
        }
    }

    private fun put(key: String, v: Int) { prefs.edit().putInt(key, v).apply() }
    private fun put(key: String, v: Boolean) { prefs.edit().putBoolean(key, v).apply() }

    fun setTimeout(v: Int) { timeoutSec = v; put("timeout", v) }
    fun setTheme(v: Int) { themeIdx = v; put("theme", v) }
    fun updateFontSize(v: Int) { fontSize = v; put("font", v) }
    fun updateFontStyle(v: Int) { fontStyle = v; put("face", v) }
    fun updateLineSpacing(v: Int) { lineSpacing = v; put("spacing", v) }
    fun updateWordGoal(v: Int) { wordGoal = v; put("goal", v) }
    fun updateShowPrompt(v: Boolean) { showPrompt = v; put("prompt", v) }
    fun updateShowQuote(v: Boolean) { showQuote = v; put("quote", v) }
    fun updateHidePreviews(v: Boolean) { hidePreviews = v; put("hide", v) }
    fun updateCompactList(v: Boolean) { compactList = v; put("compact", v) }
    fun updateWeekStart(v: Boolean) { weekStartsSunday = v; put("sunday", v) }
    fun updateRuledPaper(v: Boolean) { ruledPaper = v; put("ruled", v) }
    fun updateSecure(v: Boolean) { secure = v; put("secure", v) }
    fun updateNickname(v: String) { nickname = v; prefs.edit().putString("nick", v).apply() }
    fun updateSoundOn(v: Boolean) { soundOn = v; put("sound", v); applySound() }
    fun updateSoundVol(v: Int) { soundVol = v; put("vol", v); applySound() }
    fun updateHaptics(v: Boolean) { haptics = v; put("haptics", v) }
    fun markBackup() {
        lastBackup = System.currentTimeMillis()
        prefs.edit().putLong("backup", lastBackup).apply()
    }

    fun lockAll() {
        main.lock()
        priv.lock()
    }
}
