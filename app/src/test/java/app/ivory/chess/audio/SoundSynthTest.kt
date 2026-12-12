package app.ivory.chess.audio

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Guards the character of the sounds: soft attacks, warm spectra, sensible levels, no clipping.
 * Every effect is also written to build/sfx-preview so it can be auditioned.
 */
class SoundSynthTest {

    private val sr = SoundSynth.SAMPLE_RATE

    /** Amplitude-weighted mean frequency of the first [ms] milliseconds: how bright a sound is. */
    private fun centroid(x: FloatArray, ms: Int = 80): Double {
        val n = minOf(x.size, sr * ms / 1000)
        var num = 0.0
        var den = 0.0
        val bins = 400
        for (b in 1 until bins) {
            val f = b * 25.0 // 25 Hz steps up to 10 kHz
            var re = 0.0
            var im = 0.0
            for (i in 0 until n) {
                val w = 0.5 - 0.5 * cos(2 * PI * i / n) // Hann
                re += x[i] * w * cos(2 * PI * f * i / sr)
                im -= x[i] * w * sin(2 * PI * f * i / sr)
            }
            val mag = sqrt(re * re + im * im)
            num += f * mag
            den += mag
        }
        return num / den
    }

    /** Share of spectral energy above 2 kHz in the first 20 ms: the "click" of a hard edge. */
    private fun clickiness(x: FloatArray): Double {
        val n = minOf(x.size, sr * 20 / 1000)
        var high = 0.0
        var total = 0.0
        for (b in 1 until 400) {
            val f = b * 25.0
            var re = 0.0
            var im = 0.0
            for (i in 0 until n) {
                val w = 0.5 - 0.5 * cos(2 * PI * i / n)
                re += x[i] * w * cos(2 * PI * f * i / sr)
                im -= x[i] * w * sin(2 * PI * f * i / sr)
            }
            val e = re * re + im * im
            total += e
            if (f >= 2000) high += e
        }
        return high / total
    }

    /** Milliseconds from the start until the signal first reaches 90% of its peak. */
    private fun attackMs(x: FloatArray): Double {
        val peak = x.maxOf { abs(it) }
        val i = x.indexOfFirst { abs(it) >= 0.9f * peak }
        return i * 1000.0 / sr
    }

    private fun writeWav(file: File, x: FloatArray) {
        val buf = ByteBuffer.allocate(44 + x.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray()).putInt(36 + x.size * 2).put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(sr).putInt(sr * 2).putShort(2).putShort(16)
        buf.put("data".toByteArray()).putInt(x.size * 2)
        for (s in x) buf.putShort((s * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort())
        file.parentFile?.mkdirs()
        file.writeBytes(buf.array())
    }

    @Test
    fun everySoundIsCleanAndLevelled() {
        val out = File("build/sfx-preview")
        for (sfx in Sfx.entries) {
            val x = SoundSynth.render(sfx)
            assertTrue("$sfx has non-finite samples", x.all { it.isFinite() })
            val peak = x.maxOf { abs(it) }
            assertTrue("$sfx peak $peak", abs(peak - SoundSynth.peakFor(sfx)) < 0.02)
            assertTrue("$sfx is ${x.size} samples", x.size in sr / 20..sr * 3)
            assertTrue("$sfx must end silently", abs(x.last()) < 0.001f)
            writeWav(File(out, "${sfx.name.lowercase()}.wav"), x)
            println("$sfx: ${x.size * 1000 / sr} ms, peak ${"%.2f".format(peak)}, centroid ${centroid(x).toInt()} Hz, click ${"%.1f".format(clickiness(x) * 100)}%, attack ${"%.1f".format(attackMs(x))} ms")
        }
    }

    /**
     * Pieces land softly but stay audible on a phone speaker, which plays little below ~400 Hz:
     * warm (centroid 400 to 1000 Hz) and without the click of a hard edge.
     */
    @Test
    fun piecesLandSoftly() {
        for (sfx in listOf(Sfx.MOVE, Sfx.CAPTURE, Sfx.CASTLE)) {
            val x = SoundSynth.render(sfx)
            val c = centroid(x)
            assertTrue("$sfx centroid $c Hz", c in 400.0..1000.0)
            assertTrue("$sfx clicks: ${clickiness(x)}", clickiness(x) < 0.05)
            assertTrue("$sfx attacks too hard: ${attackMs(x)} ms", attackMs(x) >= 1.5)
        }
    }

    /** The previous generation's move sound, kept only to compare against. */
    @Test
    fun softerThanThePreviousMoveSound() {
        val n = sr * 120 / 1000
        val rnd = kotlin.random.Random(820)
        var lp = 0.0
        val old = FloatArray(n) { i ->
            val t = i.toDouble() / sr
            lp += (rnd.nextDouble() * 2 - 1 - lp) * 0.35
            val transient = lp * kotlin.math.exp(-t * 180.0) * 0.55
            val resonance = sin(2 * PI * 820 * t) * kotlin.math.exp(-t * 55.0) * 0.55 + sin(2 * PI * 820 * 2.76 * t) * kotlin.math.exp(-t * 90.0) * 0.18
            val low = sin(2 * PI * 170 * t) * kotlin.math.exp(-t * 38.0) * 0.5
            ((transient + resonance + low) * 0.9 * (i / (sr * 0.0015)).coerceAtMost(1.0)).toFloat()
        }
        val peak = old.maxOf { abs(it) }
        for (i in old.indices) old[i] *= 0.95f / peak
        writeWav(File("build/sfx-preview/previous_move.wav"), old)
        val new = SoundSynth.render(Sfx.MOVE)
        println("previous move: centroid ${centroid(old).toInt()} Hz, click ${"%.1f".format(clickiness(old) * 100)}%, attack ${"%.1f".format(attackMs(old))} ms, peak 0.95")
        println("new move:      centroid ${centroid(new).toInt()} Hz, click ${"%.1f".format(clickiness(new) * 100)}%, attack ${"%.1f".format(attackMs(new))} ms, peak ${SoundSynth.peakFor(Sfx.MOVE)}")
        assertTrue(clickiness(new) < clickiness(old) / 3)
    }
}
