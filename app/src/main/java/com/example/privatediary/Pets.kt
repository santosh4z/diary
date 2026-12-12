package com.example.privatediary

import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

// ---------------------------------------------------------------- data

class PetInfo(val id: String, val emoji: String, val name: String, val price: Int)

val PetCatalog = listOf(
    PetInfo("chick", "🐥", "Pip", 30),
    PetInfo("cat", "🐱", "Mochi", 60),
    PetInfo("dog", "🐶", "Biscuit", 60),
    PetInfo("bunny", "🐰", "Clover", 80),
    PetInfo("fox", "🦊", "Ember", 120),
    PetInfo("panda", "🐼", "Bamboo", 150),
    PetInfo("unicorn", "🦄", "Sparkle", 300)
)

fun petById(id: String): PetInfo? = PetCatalog.firstOrNull { it.id == id }

data class PetData(
    val owned: List<String> = emptyList(),
    val active: String = "",
    val hunger: Int = 80,
    val joy: Int = 80,
    val stamp: Long = System.currentTimeMillis()
) {
    /** Pets slowly get hungry and lonely: 1 point every 12 minutes. */
    fun decayed(now: Long = System.currentTimeMillis()): PetData {
        val drop = ((now - stamp) / 720_000L).toInt()
        if (drop <= 0) return this
        return copy(
            hunger = (hunger - drop).coerceAtLeast(0),
            joy = (joy - drop).coerceAtLeast(0),
            stamp = stamp + drop * 720_000L
        )
    }

    fun toJson(): String = JSONObject().apply {
        put("owned", JSONArray(owned))
        put("active", active)
        put("hunger", hunger)
        put("joy", joy)
        put("stamp", stamp)
    }.toString()

    companion object {
        fun fromJson(s: String?): PetData {
            if (s == null) return PetData()
            return try {
                val o = JSONObject(s)
                val a = o.optJSONArray("owned")
                val list = List(a?.length() ?: 0) { i -> a!!.getString(i) }
                PetData(
                    list, o.optString("active"),
                    o.optInt("hunger", 80), o.optInt("joy", 80),
                    o.optLong("stamp", System.currentTimeMillis())
                )
            } catch (e: Exception) {
                PetData()
            }
        }
    }
}

// ---------------------------------------------------------------- screen

@Composable
fun PetsScreen(app: AppState) {
    val p = LocalPalette.current
    val pets = app.pets
    val active = petById(pets.active)
    val scope = rememberCoroutineScope()
    var said by remember { mutableStateOf("") }
    var typed by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val bump = remember { Animatable(0f) }
    val float by rememberInfiniteTransition(label = "float").animateFloat(
        -6f, 6f,
        infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "f"
    )

    suspend fun hop() {
        bump.snapTo(-30f)
        bump.animateTo(
            0f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        )
    }

    DisposableEffect(Unit) { onDispose { app.savePets() } }

    val mood = when {
        pets.hunger < 30 -> "I'm so hungry... 🥺"
        pets.joy < 30 -> "Play with me, please! 💔"
        pets.hunger > 70 && pets.joy > 70 -> "I'm super happy! 💖"
        else -> "I'm doing okay ♡"
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🐾 pets", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = p.ink)
            Text("🪙 ${app.game.coins}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = p.ink)
        }
        if (msg.isNotEmpty()) Text(msg, fontSize = 12.sp, color = p.accent)

        PixelWindow(if (active != null) "${active.name.lowercase()}.exe" else "my_pet.exe") {
            if (active == null) {
                Text("You don't have a pet yet.", color = p.ink)
                Text("Buy your first friend from the shop below ♡", fontSize = 12.sp, color = p.soft)
            } else {
                Text(
                    said.ifEmpty { mood },
                    Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    fontSize = 13.sp, color = p.ink
                )
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Text(
                        active.emoji,
                        fontSize = 88.sp,
                        modifier = Modifier
                            .graphicsLayer { translationY = bump.value + float; rotationZ = bump.value * 0.4f }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                Sfx.pop()
                                app.tapPet()
                                said = listOf("hehe!", "again!", "that tickles!", "♡", "more pets!").random()
                                scope.launch { hop() }
                            }
                    )
                }
                Text("tap me!", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 10.sp, color = p.soft)
                Spacer(Modifier.height(6.dp))
                Text("🍖 hunger", fontSize = 11.sp, color = p.soft)
                PixelBar(pets.hunger / 100f)
                Spacer(Modifier.height(4.dp))
                Text("💖 happiness", fontSize = 11.sp, color = p.soft)
                PixelBar(pets.joy / 100f)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CuteButton("🍖 Feed (2🪙)", {
                        if (app.feedPet()) {
                            Sfx.play(Sfx.COIN)
                            said = "yum yum!"
                            msg = ""
                            scope.launch { hop() }
                        } else {
                            msg = "Not enough coins to feed ${active.name} 🥺"
                        }
                    })
                    CuteButton("🎾 Play", {
                        app.playPet()
                        Sfx.play(Sfx.DING, 0.5f)
                        said = "wheee!"
                        scope.launch { hop() }
                    })
                }
                Spacer(Modifier.height(10.dp))
                Text("talk to ${active.name} — they'll repeat it!", fontSize = 11.sp, color = p.soft)
                CuteField(typed, { typed = it.take(60) }, "say something…", Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                CuteButton("🗣 Say", {
                    val t = typed.trim()
                    if (t.isNotEmpty()) {
                        said = t
                        typed = ""
                        scope.launch {
                            for (ch in t) {
                                if (ch != ' ') {
                                    Sfx.play(Sfx.POP, 0.8f, 1.2f + Random.nextFloat() * 0.7f)
                                    launch { hop() }
                                }
                                delay(75)
                            }
                            app.joyBoost()
                        }
                    }
                })
            }
        }

        PixelWindow("pet_shop.exe") {
            Text("Spend your coins on a new friend ♡", fontSize = 12.sp, color = p.soft)
            Spacer(Modifier.height(6.dp))
            PetCatalog.forEach { pet ->
                val owned = pet.id in pets.owned
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(pet.emoji, fontSize = 36.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(pet.name, fontWeight = FontWeight.Bold, color = p.ink)
                        Text(if (owned) "owned ✓" else "${pet.price} 🪙", fontSize = 12.sp, color = p.soft)
                    }
                    if (owned) {
                        if (pets.active == pet.id) {
                            CuteChip("active ★", true) {}
                        } else {
                            CuteChip("use", false) { app.selectPet(pet.id); said = "" }
                        }
                    } else {
                        CuteButton("Buy", {
                            if (app.buyPet(pet.id)) {
                                Sfx.play(Sfx.LEVEL)
                                msg = "🎉 ${pet.name} is now your pet!"
                            } else {
                                msg = "Need ${pet.price - app.game.coins} more coins for ${pet.name}"
                            }
                        })
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
