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

    fun setTimeout(sec: Int) {
        timeoutSec = sec
        prefs.edit().putInt("timeout", sec).apply()
    }

    fun lockAll() {
        main.lock()
        priv.lock()
    }
}
