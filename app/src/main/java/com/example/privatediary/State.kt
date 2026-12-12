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
    var promptTyped = false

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
    var soundOn by mutableStateOf(prefs.getBoolean("sound", true))
        private set
    var soundVol by mutableStateOf(prefs.getInt("vol", 2))
        private set
    var game by mutableStateOf(GameData())
        private set
    var toasts by mutableStateOf(listOf<Reward>())
        private set
    var pets by mutableStateOf(PetData())
        private set
    private var petsLoaded = false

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

    fun setTimeout(v: Int) { timeoutSec = v; prefs.edit().putInt("timeout", v).apply() }
    fun setTheme(v: Int) { themeIdx = v; prefs.edit().putInt("theme", v).apply() }
    fun updateFontSize(v: Int) { fontSize = v; prefs.edit().putInt("font", v).apply() }
    fun updateShowPrompt(v: Boolean) { showPrompt = v; prefs.edit().putBoolean("prompt", v).apply() }
    fun updateSecure(v: Boolean) { secure = v; prefs.edit().putBoolean("secure", v).apply() }
    fun updateNickname(v: String) { nickname = v; prefs.edit().putString("nick", v).apply() }
    fun updateSoundOn(v: Boolean) { soundOn = v; prefs.edit().putBoolean("sound", v).apply(); applySound() }
    fun updateSoundVol(v: Int) { soundVol = v; prefs.edit().putInt("vol", v).apply(); applySound() }

    fun loadGame() {
        game = GameData.fromJson(main.vault.loadBlob("game.dat"))
        pets = PetData.fromJson(main.vault.loadBlob("pets.dat")).decayed()
        petsLoaded = true
    }

    private fun saveGame() {
        main.vault.saveBlob("game.dat", game.toJson())
    }

    fun savePets() {
        if (petsLoaded) main.vault.saveBlob("pets.dat", pets.toJson())
    }

    private fun mutatePets(f: (PetData) -> PetData) {
        if (!petsLoaded) return
        pets = f(pets.decayed())
    }

    fun buyPet(id: String): Boolean {
        val info = petById(id) ?: return false
        if (!petsLoaded || id in pets.owned || game.coins < info.price) return false
        game = game.copy(coins = game.coins - info.price)
        mutatePets { it.copy(owned = it.owned + id, active = if (it.active.isEmpty()) id else it.active) }
        saveGame()
        savePets()
        return true
    }

    fun selectPet(id: String) {
        mutatePets { it.copy(active = id) }
        savePets()
    }

    fun feedPet(): Boolean {
        if (!petsLoaded || pets.active.isEmpty() || game.coins < 2) return false
        game = game.copy(coins = game.coins - 2)
        mutatePets { it.copy(hunger = (it.hunger + 30).coerceAtMost(100), joy = (it.joy + 5).coerceAtMost(100)) }
        saveGame()
        savePets()
        return true
    }

    fun playPet() {
        mutatePets { it.copy(joy = (it.joy + 12).coerceAtMost(100), hunger = (it.hunger - 3).coerceAtLeast(0)) }
        savePets()
    }

    fun tapPet() {
        mutatePets { it.copy(joy = (it.joy + 2).coerceAtMost(100)) }
    }

    fun joyBoost() {
        mutatePets { it.copy(joy = (it.joy + 4).coerceAtMost(100)) }
        savePets()
    }

    fun afterMainSave() {
        val (g, rewards) = Game.evaluate(game, main.entries)
        if (rewards.isNotEmpty()) {
            game = g
            main.vault.saveBlob("game.dat", g.toJson())
            toasts = toasts + rewards
        }
    }

    fun popToast() {
        toasts = toasts.drop(1)
    }

    fun lockAll() {
        if (main.unlocked) savePets()
        main.lock()
        priv.lock()
        game = GameData()
        pets = PetData()
        petsLoaded = false
        toasts = emptyList()
    }
}
