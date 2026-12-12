package com.example.privatediary

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object Sfx {
    const val KEY = 0
    const val SPACE = 1
    const val BACK = 2
    const val DING = 3
    const val POP = 4
    const val COIN = 5
    const val LEVEL = 6
    const val RATCHET = 7

    private const val SR = 22050
    private val rnd = Random(7)
    private var pool: SoundPool? = null
    private val ids = IntArray(8)
    var enabled = true
    var volume = 0.7f

    fun init(ctx: Context) {
        if (pool != null) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val sp = SoundPool.Builder().setMaxStreams(10).setAudioAttributes(attrs).build()
        val sounds = listOf(
            keySound(), spaceSound(), backSound(), dingSound(),
            popSound(), coinSound(), levelSound(), ratchetSound()
        )
        sounds.forEachIndexed { i, pcm ->
            val f = File(ctx.cacheDir, "sfx_$i.wav")
            f.writeBytes(wav(pcm))
            ids[i] = sp.load(f.absolutePath, 1)
        }
        pool = sp
    }

    fun play(which: Int, vol: Float = 1f, rate: Float = 1f) {
        if (!enabled) return
        val sp = pool ?: return
        val id = ids[which]
        if (id == 0) return
        val v = (vol * volume).coerceIn(0f, 1f)
        sp.play(id, v, v, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    fun key() = play(KEY, 0.7f + rnd.nextFloat() * 0.3f, 0.92f + rnd.nextFloat() * 0.18f)
    fun space() = play(SPACE, 0.9f, 0.95f + rnd.nextFloat() * 0.1f)
    fun back() = play(BACK, 0.6f, 0.95f + rnd.nextFloat() * 0.1f)
    fun pop() = play(POP, 0.5f, 0.95f + rnd.nextFloat() * 0.1f)

    fun carriageReturn() {
        play(RATCHET, 0.8f)
        Handler(Looper.getMainLooper()).postDelayed({ play(DING, 0.7f) }, 200)
    }

    // ---------- synthesized sounds ----------

    private fun tone(f: Double, t: Double) = sin(2 * PI * f * t)
    private fun noise() = rnd.nextDouble() * 2 - 1

    private fun gen(ms: Int, f: (Double) -> Double): ShortArray {
        val n = SR * ms / 1000
        return ShortArray(n) { i ->
            val v = f(i.toDouble() / SR).coerceIn(-1.0, 1.0)
            (v * 30000).toInt().toShort()
        }
    }

    private fun keySound() = gen(75) { t ->
        noise() * exp(-t * 240) * 0.5 +
            tone(1000.0, t) * exp(-t * 140) * 0.3 +
            tone(130.0, t) * exp(-t * 50) * 0.55
    }

    private fun spaceSound() = gen(110) { t ->
        noise() * exp(-t * 140) * 0.4 +
            tone(90.0, t) * exp(-t * 30) * 0.9 +
            tone(600.0, t) * exp(-t * 90) * 0.2
    }

    private fun backSound() = gen(45) { t ->
        noise() * exp(-t * 300) * 0.35 +
            tone(1600.0, t) * exp(-t * 220) * 0.25 +
            tone(200.0, t) * exp(-t * 90) * 0.3
    }

    private fun dingSound() = gen(1000) { t ->
        val env = exp(-t * 5.0)
        val f = 2637.0
        (tone(f, t) * 0.55 + tone(f * 2.756, t) * 0.22 + tone(f * 5.404, t) * 0.08) *
            env * (1 - exp(-t * 2500)) + noise() * exp(-t * 500) * 0.15
    }

    private fun popSound() = gen(90) { t ->
        tone(500.0 + 2500.0 * t, t) * exp(-t * 50) * 0.55
    }

    private fun coinSound() = gen(700) { t ->
        val fade = minOf(1.0, (0.075 - t) / 0.012)
        val a = if (t < 0.075) tone(988.0, t) * exp(-t * 10) * 0.6 * fade else 0.0
        val u = t - 0.075
        val b = if (u >= 0) {
            (tone(1319.0, u) * 0.55 + tone(2638.0, u) * 0.2 + tone(3957.0, u) * 0.08) *
                exp(-u * 6.5) * (1 - exp(-u * 1500))
        } else 0.0
        a + b
    }

    private val arp = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)

    private fun levelSound() = gen(800) { t ->
        val k = minOf((t / 0.09).toInt(), 3)
        val lt = t - k * 0.09
        (tone(arp[k], lt) * 0.5 + tone(arp[k] * 2, lt) * 0.15) *
            exp(-lt * (if (k == 3) 4.0 else 14.0)) * (1 - exp(-lt * 1500))
    }

    private fun ratchetSound() = gen(230) { t ->
        val ph = t % 0.011
        val fall = 1 - t / 0.23
        noise() * exp(-ph * 450) * 0.45 * fall + tone(180.0 + 600.0 * t, t) * 0.15 * fall
    }

    private fun wav(pcm: ShortArray): ByteArray {
        val dataLen = pcm.size * 2
        val bb = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray())
        bb.putInt(36 + dataLen)
        bb.put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray())
        bb.putInt(16)
        bb.putShort(1.toShort())
        bb.putShort(1.toShort())
        bb.putInt(SR)
        bb.putInt(SR * 2)
        bb.putShort(2.toShort())
        bb.putShort(16.toShort())
        bb.put("data".toByteArray())
        bb.putInt(dataLen)
        for (s in pcm) bb.putShort(s)
        return bb.array()
    }
}
