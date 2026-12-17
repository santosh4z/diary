package com.example.privatediary

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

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
        Vault.recover(File(root, "main"))
        Vault.recover(File(root, "private"))
    }

    val main = SpaceState(Vault(File(root, "main")))
    val priv = SpaceState(Vault(File(root, "private")))
    var skipNextLock = false
    var promptTyped = false
    var flushHook: (() -> Unit)? = null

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
    var haptics by mutableStateOf(prefs.getBoolean("haptics", true))
        private set
    var animBg by mutableStateOf(prefs.getBoolean("animbg", true))
        private set
    var game by mutableStateOf(GameData())
        private set
    var toasts by mutableStateOf(listOf<Reward>())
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

    fun setTimeout(v: Int) { timeoutSec = v; prefs.edit().putInt("timeout", v).apply() }
    fun setTheme(v: Int) { themeIdx = v; prefs.edit().putInt("theme", v).apply() }
    fun updateFontSize(v: Int) { fontSize = v; prefs.edit().putInt("font", v).apply() }
    fun updateShowPrompt(v: Boolean) { showPrompt = v; prefs.edit().putBoolean("prompt", v).apply() }
    fun updateSecure(v: Boolean) { secure = v; prefs.edit().putBoolean("secure", v).apply() }
    fun updateNickname(v: String) { nickname = v; prefs.edit().putString("nick", v).apply() }
    fun updateSoundOn(v: Boolean) { soundOn = v; prefs.edit().putBoolean("sound", v).apply(); applySound() }
    fun updateSoundVol(v: Int) { soundVol = v; prefs.edit().putInt("vol", v).apply(); applySound() }
    fun updateHaptics(v: Boolean) { haptics = v; prefs.edit().putBoolean("haptics", v).apply() }
    fun updateAnimBg(v: Boolean) { animBg = v; prefs.edit().putBoolean("animbg", v).apply() }

    // ---------------- game + pet ----------------

    fun loadGame() {
        game = GameData.fromJson(main.vault.loadBlob("game.dat"))
    }

    private fun commit(g: GameData) {
        game = g
        main.vault.saveBlob("game.dat", g.toJson())
    }

    fun afterMainSave() {
        val (g, rewards) = Game.evaluate(game, main.entries)
        if (rewards.isNotEmpty()) {
            commit(g)
            toasts = toasts + rewards
        }
    }

    fun popToast() {
        toasts = toasts.drop(1)
    }

    fun feedPet(cost: Int, full: Int, joyAdd: Int): Boolean {
        val g = game
        if (g.coins < cost) return false
        val now = System.currentTimeMillis()
        commit(
            g.copy(
                coins = g.coins - cost,
                fullness = minOf(100, g.fullNow(now) + full),
                joy = minOf(100, g.joyNow(now) + joyAdd),
                petTick = now
            )
        )
        return true
    }

    fun buyAcc(id: Int, cost: Int): Boolean {
        val g = game
        if ((g.owned and (1 shl id)) != 0) return true
        if (g.coins < cost) return false
        commit(g.copy(coins = g.coins - cost, owned = g.owned or (1 shl id), worn = id))
        return true
    }

    fun wearAcc(id: Int) {
        val g = game
        commit(g.copy(worn = if (g.worn == id) 0 else id))
    }

    fun setSpecies(i: Int) { commit(game.copy(species = i)) }
    fun setPetColor(i: Int) { commit(game.copy(petColor = i)) }
    fun renamePet(name: String) { commit(game.copy(petName = name.trim().ifBlank { "Mochi" }.take(14))) }

    fun petPet() {
        val g = game
        val now = System.currentTimeMillis()
        val today = LocalDate.now().toEpochDay()
        var ng = g.copy(fullness = g.fullNow(now), joy = minOf(100, g.joyNow(now) + 4), petTick = now)
        if (g.petDay != today) {
            val gift = 1 + Random.nextInt(3)
            ng = ng.copy(petDay = today, coins = ng.coins + gift, total = ng.total + gift)
            toasts = toasts + Reward("🐾 ${g.petName} brought you a gift", gift)
            commit(ng)
        } else {
            game = ng
        }
    }

    fun lockAll() {
        main.lock()
        priv.lock()
        game = GameData()
        toasts = emptyList()
    }
}
