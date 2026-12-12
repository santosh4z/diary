package com.example.privatediary

import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

const val CHECKIN_WORDS = 10
const val GOAL_WORDS = 100

class Reward(val label: String, val coins: Int, val levelUp: Boolean = false)

data class GameData(
    val coins: Int = 0,
    val total: Int = 0,
    val streak: Int = 0,
    val best: Int = 0,
    val checkinDay: Long = -1L,
    val goalDay: Long = -1L,
    val moodDay: Long = -1L
) {
    fun level(): Int = total / 100 + 1
    fun levelProgress(): Float = (total % 100) / 100f

    fun liveStreak(today: Long): Int =
        if (checkinDay == today || checkinDay == today - 1) streak else 0

    fun toJson(): String = JSONObject().apply {
        put("coins", coins)
        put("total", total)
        put("streak", streak)
        put("best", best)
        put("checkinDay", checkinDay)
        put("goalDay", goalDay)
        put("moodDay", moodDay)
    }.toString()

    companion object {
        fun fromJson(s: String?): GameData {
            if (s == null) return GameData()
            return try {
                val o = JSONObject(s)
                GameData(
                    o.optInt("coins"), o.optInt("total"), o.optInt("streak"), o.optInt("best"),
                    o.optLong("checkinDay", -1L), o.optLong("goalDay", -1L), o.optLong("moodDay", -1L)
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
        }
        return Pair(g, out)
    }
}
