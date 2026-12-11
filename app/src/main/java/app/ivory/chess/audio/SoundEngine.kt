package app.ivory.chess.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class Sfx { SELECT, MOVE, CAPTURE, CASTLE, CHECK, PROMOTE, ILLEGAL, GAME_END, SUCCESS, START }

/**
 * Synthesises short, tactile sound effects (wooden clicks, a glassy check ping, a soft chime)
 * into 16-bit PCM once, caches them as WAV files and plays them through a low-latency SoundPool.
 */
class SoundEngine(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ids = HashMap<Sfx, Int>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val cacheDir = File(context.cacheDir, "sfx").apply { mkdirs() }

    @Volatile
    var enabled: Boolean = true

    init {
        scope.launch {
            for (sfx in Sfx.entries) {
                val file = File(cacheDir, "${sfx.name.lowercase()}_v3.wav")
                if (!file.exists()) writeWav(file, synthesize(sfx))
                val id = pool.load(file.absolutePath, 1)
                synchronized(ids) { ids[sfx] = id }
            }
        }
    }

    fun play(sfx: Sfx, volume: Float = 1f) {
        if (!enabled) return
        val id = synchronized(ids) { ids[sfx] } ?: return
        val rate = when (sfx) {
            Sfx.MOVE, Sfx.CAPTURE -> 0.96f + Random.nextFloat() * 0.08f // subtle humanising variation
            else -> 1f
        }
        pool.play(id, volume, volume, 1, 0, rate)
    }

    fun release() {
        scope.cancel()
        pool.release()
    }

    // ------------------------------------------------------------------------------------------
    // Synthesis
    // ------------------------------------------------------------------------------------------

    private fun synthesize(sfx: Sfx): FloatArray = when (sfx) {
        Sfx.SELECT -> click(durationMs = 45, body = 1250.0, thump = 0.0, noise = 0.25, gain = 0.35)
        Sfx.MOVE -> click(durationMs = 120, body = 820.0, thump = 170.0, noise = 0.55, gain = 0.9)
        Sfx.CAPTURE -> mix(
            click(durationMs = 150, body = 640.0, thump = 140.0, noise = 0.8, gain = 1.0),
            delayed(click(durationMs = 90, body = 1150.0, thump = 0.0, noise = 0.6, gain = 0.55), 28),
        )
        Sfx.CASTLE -> mix(
            click(durationMs = 110, body = 820.0, thump = 170.0, noise = 0.5, gain = 0.8),
            delayed(click(durationMs = 110, body = 760.0, thump = 160.0, noise = 0.5, gain = 0.75), 95),
        )
        Sfx.CHECK -> mix(
            click(durationMs = 110, body = 820.0, thump = 170.0, noise = 0.5, gain = 0.8),
            delayed(bell(listOf(1318.5, 1975.5, 2637.0), durationMs = 520, gain = 0.32), 20),
        )
        Sfx.PROMOTE -> mix(
            click(durationMs = 110, body = 820.0, thump = 170.0, noise = 0.5, gain = 0.8),
            delayed(bell(listOf(1046.5, 1568.0), durationMs = 380, gain = 0.25), 40),
            delayed(bell(listOf(1568.0, 2093.0), durationMs = 420, gain = 0.22), 140),
        )
        Sfx.ILLEGAL -> click(durationMs = 140, body = 220.0, thump = 95.0, noise = 0.2, gain = 0.6)
        Sfx.GAME_END -> mix(
            bell(listOf(523.25, 1046.5), durationMs = 1300, gain = 0.30),
            delayed(bell(listOf(659.25, 1318.5), durationMs = 1200, gain = 0.26), 140),
            delayed(bell(listOf(783.99, 1568.0), durationMs = 1400, gain = 0.26), 280),
        )
        Sfx.SUCCESS -> mix(
            bell(listOf(880.0, 1760.0), durationMs = 500, gain = 0.25),
            delayed(bell(listOf(1318.5, 2637.0), durationMs = 650, gain = 0.25), 110),
        )
        Sfx.START -> mix(
            bell(listOf(659.25, 1318.5), durationMs = 600, gain = 0.18),
            delayed(bell(listOf(987.77, 1975.5), durationMs = 700, gain = 0.16), 90),
        )
    }

    /** A wooden knock: a filtered noise transient over a fast-decaying resonant body and low thump. */
    private fun click(durationMs: Int, body: Double, thump: Double, noise: Double, gain: Double): FloatArray {
        val n = SAMPLE_RATE * durationMs / 1000
        val out = FloatArray(n)
        val rnd = Random(body.toInt())
        var lp = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            lp += (rnd.nextDouble() * 2 - 1 - lp) * 0.35 // one-pole low-pass on white noise
            val transient = lp * exp(-t * 180.0) * noise
            val resonance = sin(2 * PI * body * t) * exp(-t * 55.0) * 0.55 +
                sin(2 * PI * body * 2.76 * t) * exp(-t * 90.0) * 0.18
            val low = if (thump > 0) sin(2 * PI * thump * t) * exp(-t * 38.0) * 0.5 else 0.0
            val attack = (i / (SAMPLE_RATE * 0.0015)).coerceAtMost(1.0)
            out[i] = ((transient + resonance + low) * gain * attack).toFloat()
        }
        return out
    }

    /** A glassy bell from a few inharmonic partials with exponential decay. */
    private fun bell(freqs: List<Double>, durationMs: Int, gain: Double): FloatArray {
        val n = SAMPLE_RATE * durationMs / 1000
        val out = FloatArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            var v = 0.0
            freqs.forEachIndexed { k, f ->
                v += sin(2 * PI * f * t) * exp(-t * (3.2 + k * 2.5)) / (k + 1)
            }
            val attack = (i / (SAMPLE_RATE * 0.004)).coerceAtMost(1.0)
            out[i] = (v * gain * attack).toFloat()
        }
        return out
    }

    private fun delayed(samples: FloatArray, ms: Int): FloatArray {
        val pad = SAMPLE_RATE * ms / 1000
        return FloatArray(pad + samples.size).also { samples.copyInto(it, pad) }
    }

    private fun mix(vararg parts: FloatArray): FloatArray {
        val out = FloatArray(parts.maxOf { it.size })
        for (p in parts) for (i in p.indices) out[i] += p[i]
        return out
    }

    private fun writeWav(file: File, samples: FloatArray) {
        val peak = samples.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-4f)
        val norm = if (peak > 0.95f) 0.95f / peak else 1f
        val dataSize = samples.size * 2
        val buf = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray()).putInt(36 + dataSize).put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(SAMPLE_RATE).putInt(SAMPLE_RATE * 2).putShort(2).putShort(16)
        buf.put("data".toByteArray()).putInt(dataSize)
        for (s in samples) buf.putShort((s * norm * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort())
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use { it.write(buf.array()) }
        tmp.renameTo(file)
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
    }
}
