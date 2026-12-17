package com.example.privatediary

import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

const val CHECKIN_WORDS = 10
const val GOAL_WORDS = 100

class Reward(val label: String, val coins: Int, val levelUp: Boolean = false)

fun stageOfLevel(l: Int): Int = when {
    l < 2 -> 0
    l < 4 -> 1
    l < 7 -> 2
    else -> 3
}

data class GameData(
    val coins: Int = 0,
    val total: Int = 0,
    val streak: Int = 0,
    val best: Int = 0,
    val checkinDay: Long = -1L,
    val goalDay: Long = -1L,
    val moodDay: Long = -1L,
    val petName: String = "Mochi",
    val species: Int = 0,
    val petColor: Int = 0,
    val fullness: Int = 70,
    val joy: Int = 70,
    val petTick: Long = 0L,
    val petDay: Long = -1L,
    val owned: Int = 0,
    val worn: Int = 0
) {
    fun level(): Int = total / 100 + 1
    fun levelProgress(): Float = (total % 100) / 100f
    fun stage(): Int = stageOfLevel(level())

    fun liveStreak(today: Long): Int =
        if (checkinDay == today || checkinDay == today - 1) streak else 0

    private fun decay(v: Int, perHour: Double, now: Long): Int {
        if (petTick == 0L) return v
        val h = (now - petTick) / 3_600_000.0
        return maxOf(15, v - (h * perHour).toInt())
    }

    fun fullNow(now: Long): Int = decay(fullness, 3.0, now)
    fun joyNow(now: Long): Int = decay(joy, 2.0, now)

    fun toJson(): String = JSONObject().apply {
        put("coins", coins)
        put("total", total)
        put("streak", streak)
        put("best", best)
        put("checkinDay", checkinDay)
        put("goalDay", goalDay)
        put("moodDay", moodDay)
        put("petName", petName)
        put("species", species)
        put("petColor", petColor)
        put("fullness", fullness)
        put("joy", joy)
        put("petTick", petTick)
        put("petDay", petDay)
        put("owned", owned)
        put("worn", worn)
    }.toString()

    companion object {
        fun fromJson(s: String?): GameData {
            if (s == null) return GameData()
            return try {
                val o = JSONObject(s)
                GameData(
                    coins = o.optInt("coins"),
                    total = o.optInt("total"),
                    streak = o.optInt("streak"),
                    best = o.optInt("best"),
                    checkinDay = o.optLong("checkinDay", -1L),
                    goalDay = o.optLong("goalDay", -1L),
                    moodDay = o.optLong("moodDay", -1L),
                    petName = o.optString("petName", "Mochi").ifBlank { "Mochi" },
                    species = o.optInt("species", 0),
                    petColor = o.optInt("petColor", 0),
                    fullness = o.optInt("fullness", 70),
                    joy = o.optInt("joy", 70),
                    petTick = o.optLong("petTick", 0L),
                    petDay = o.optLong("petDay", -1L),
                    owned = o.optInt("owned", 0),
                    worn = o.optInt("worn", 0)
                )
            } catch (e: Exception) {
                GameData()
            }
        }
    }
}

fun entryDay(e: Entry): Long =
    Instant.ofEpochMilli(e.created).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

object Game {
    fun evaluate(g0: GameData, entries: List<Entry>): Pair<GameData, List<Reward>> {
        var g = g0
        val today = LocalDate.now().toEpochDay()
        val now = System.currentTimeMillis()
        val todays = entries.filter { !it.trashed && entryDay(it) == today }
        val words = todays.sumOf { wordCount(it.body) }
        val hasMood = todays.any { it.mood.isNotBlank() }
        val out = mutableListOf<Reward>()
        val levelBefore = g.level()

        fun give(label: String, c: Int) {
            g = g.copy(coins = g.coins + c, total = g.total + c)
            out.add(Reward(label, c))
        }

        if (words >= CHECKIN_WORDS && g.checkinDay != today) {
            val newStreak = if (g.checkinDay == today - 1) g.streak + 1 else 1
            g = g.copy(streak = newStreak, best = maxOf(g.best, newStreak), checkinDay = today)
            give("Daily check-in", 10)
            if (newStreak > 1) give("🔥 $newStreak-day streak bonus", minOf(newStreak - 1, 6) * 2)
            if (newStreak % 7 == 0) give("🏆 Weekly bonus", 50)
            if (g.fullNow(now) >= 50 && g.joyNow(now) >= 50) give("🐾 ${g.petName} is happy: bonus", 2)
        }
        if (words >= GOAL_WORDS && g.goalDay != today) {
            g = g.copy(goalDay = today)
            give("Word goal reached", 15)
        }
        if (hasMood && g.moodDay != today) {
            g = g.copy(moodDay = today)
            give("Mood logged", 3)
        }
        if (g.level() > levelBefore) {
            out.add(Reward("LEVEL UP! LVL ${g.level()}", 0, true))
            if (g.stage() > stageOfLevel(levelBefore)) {
                out.add(Reward("🐣 ${g.petName} evolved!", 0, true))
            }
        }
        return Pair(g, out)
    }
}
