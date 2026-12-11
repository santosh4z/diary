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
        isSetUp = true
        entries = emptyList()
        unlocked = true
    }

    suspend fun unlock(p: CharArray): Boolean {
        val ok = withContext(Dispatchers.Default) { vault.unlock(p) }
        if (ok) {
            entries = withContext(Dispatchers.Default) { vault.loadAll() }.sortedByDescending { it.created }
            unlocked = true
        }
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

    fun afterImport() {
        lock()
        isSetUp = vault.isSetUp()
    }
}

class AppState(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    val root = File(ctx.filesDir, "diary")
    val importTmp = File(ctx.filesDir, "diary_import")
    val main = SpaceState(Vault(File(root, "main")))
    val priv = SpaceState(Vault(File(root, "private")))
    var skipNextLock = false

    var timeoutSec by mutableStateOf(prefs.getInt("timeout", 30))
        private set
    var themeIdx by mutableStateOf(prefs.getInt("theme", 0))
        private set
    var fontSize by mutableStateOf(prefs.getInt("font", 16))
        private set
    var showPrompt by mutableStateOf(prefs.getBoolean("prompt", true))
        private set
    var secure by mutableStateOf(prefs.getBoolean("secure", true))
        private set
    var nickname by mutableStateOf(prefs.getString("nick", "") ?: "")
        private set

    fun setTimeout(v: Int) { timeoutSec = v; prefs.edit().putInt("timeout", v).apply() }
    fun setTheme(v: Int) { themeIdx = v; prefs.edit().putInt("theme", v).apply() }
    fun updateFontSize(v: Int) { fontSize = v; prefs.edit().putInt("font", v).apply() }
    fun updateShowPrompt(v: Boolean) { showPrompt = v; prefs.edit().putBoolean("prompt", v).apply() }
    fun updateSecure(v: Boolean) { secure = v; prefs.edit().putBoolean("secure", v).apply() }
    fun updateNickname(v: String) { nickname = v; prefs.edit().putString("nick", v).apply() }

    fun lockAll() {
        main.lock()
        priv.lock()
    }
}
