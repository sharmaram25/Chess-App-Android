package app.ivory.chess.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

enum class Sfx { SELECT, MOVE, CAPTURE, CASTLE, CHECK, PROMOTE, ILLEGAL, GAME_END, SUCCESS, START }

/**
 * Synthesises every sound effect as mono float samples. Pure Kotlin, so the sounds can be
 * tested and previewed off the device.
 *
 * The model is a weighted, felt-based piece set down on a wooden board standing on a table:
 * a soft contact pulse (a half sine a millisecond or two long, which rolls off the highs the
 * way felt does) excites a handful of damped wooden modes and the table beneath, and a breath
 * of filtered noise adds the felt itself. Musical cues are felted-mallet marimba tones rather
 * than glassy bells. Everything passes through a small, warm room and is mastered to its own
 * level: a move is quiet, the end of a game a little fuller.
 */
object SoundSynth {
    const val SAMPLE_RATE = 44_100
    private const val SR = SAMPLE_RATE.toDouble()

    fun render(sfx: Sfx): FloatArray {
        val dry = when (sfx) {
            Sfx.SELECT -> lift()
            Sfx.MOVE -> place(pitch = 1.0, weight = 1.0, seed = 1)
            // The capturing piece lands a touch firmer; the captured one is set down beside the board.
            Sfx.CAPTURE -> mix(
                place(pitch = 1.05, weight = 1.15, contactMs = 0.8, seed = 2),
                delayed(gain(place(pitch = 0.84, weight = 0.6, contactMs = 1.2, seed = 3), 0.42), 46),
            )
            // King, then rook.
            Sfx.CASTLE -> mix(
                place(pitch = 1.0, weight = 1.0, seed = 4),
                delayed(gain(place(pitch = 0.9, weight = 0.9, seed = 5), 0.82), 115),
            )
            Sfx.CHECK -> mix(place(pitch = 1.0, weight = 1.0, seed = 6), delayed(marimba(659.26, 0.5), 28)) // E5
            Sfx.PROMOTE -> mix(
                place(pitch = 1.0, weight = 1.0, seed = 7),
                delayed(marimba(783.99, 0.36), 40), // G5
                delayed(marimba(1046.50, 0.32), 150), // C6
            )
            Sfx.ILLEGAL -> place(pitch = 0.62, weight = 0.8, contactMs = 1.6, seed = 8)
            // A C major arpeggio, C5 to C6, unhurried.
            Sfx.GAME_END -> mix(
                marimba(523.25, 0.42, sustain = 1.6),
                delayed(marimba(659.26, 0.38, sustain = 1.6), 95),
                delayed(marimba(783.99, 0.36, sustain = 1.6), 190),
                delayed(marimba(1046.50, 0.34, sustain = 1.6), 285),
            )
            Sfx.SUCCESS -> mix(marimba(659.26, 0.4), delayed(marimba(987.77, 0.36), 120)) // E5, B5
            Sfx.START -> mix(marimba(523.25, 0.36), delayed(marimba(783.99, 0.32), 110)) // C5, G5
        }
        return master(room(dry), peak = peakFor(sfx))
    }

    /** Final level of each sound (full scale = 1). Moves sit well below the musical cues. */
    fun peakFor(sfx: Sfx): Double = when (sfx) {
        Sfx.SELECT -> 0.16
        Sfx.MOVE -> 0.5
        Sfx.CAPTURE -> 0.56
        Sfx.CASTLE -> 0.5
        Sfx.CHECK -> 0.5
        Sfx.PROMOTE -> 0.5
        Sfx.ILLEGAL -> 0.3
        Sfx.GAME_END -> 0.5
        Sfx.SUCCESS -> 0.42
        Sfx.START -> 0.36
    }

    // ------------------------------------------------------------------------------------------
    // Voices
    // ------------------------------------------------------------------------------------------

    private class Mode(val freq: Double, val amp: Double, val decay: Double)

    /**
     * A piece set down: felt contact, wooden board modes and the table under the board.
     *
     * The body is voiced between 350 Hz and 1.2 kHz, where a phone's speaker is at home; softness
     * comes from what is left out, the 2 to 6 kHz click of a hard edge, not from sinking into a
     * bass the speaker cannot play.
     */
    private fun place(pitch: Double, weight: Double, contactMs: Double = 0.9, seed: Int): FloatArray {
        val n = samples(240)
        val modes = listOf(
            Mode(150.0 * pitch, 0.22 * weight, 32.0), // the table
            Mode(372.0 * pitch, 0.75, 44.0), // board body
            Mode(694.0 * pitch, 1.0, 58.0),
            Mode(1183.0 * pitch, 0.42, 82.0),
            Mode(1906.0 * pitch, 0.17, 130.0), // a little wooden presence
            Mode(2870.0 * pitch, 0.03, 190.0),
        )
        val body = convolve(modalResponse(modes, n), halfSine(contactMs))
        val felt = gain(lowpass(noiseBurst(samples(12), decay = 280.0, seed = seed), 1500.0), 0.04)
        // The felt compresses before the wood speaks: the sound blooms over a couple of milliseconds.
        return fadeIn(lowpass(mix(body, felt), 3800.0), ms = 2.5)
    }

    /** A raised-cosine onset. */
    private fun fadeIn(x: FloatArray, ms: Double): FloatArray {
        val n = (SR * ms / 1000.0).toInt().coerceAtMost(x.size)
        for (i in 0 until n) x[i] *= (0.5 - 0.5 * kotlin.math.cos(PI * i / n)).toFloat()
        return x
    }

    /** Lifting a piece off the felt: the faintest brush and tap. */
    private fun lift(): FloatArray {
        val tap = convolve(modalResponse(listOf(Mode(820.0, 1.0, 110.0), Mode(1630.0, 0.25, 170.0)), samples(70)), halfSine(1.4))
        val brush = gain(lowpass(noiseBurst(samples(30), decay = 120.0, seed = 9), 900.0), 0.5)
        return lowpass(mix(tap, brush), 3000.0)
    }

    /**
     * A marimba bar struck with a soft yarn mallet: the bar's tuned overtones (about 1 : 4 : 9)
     * are present but gentle, and higher notes ring a little shorter, as real bars do.
     */
    private fun marimba(freq: Double, level: Double, sustain: Double = 1.0): FloatArray {
        val n = samples((1500 * sustain).toInt())
        val modes = listOf(
            Mode(freq, 1.0, (2.6 + freq / 280.0) / sustain),
            Mode(freq * 3.93, 0.14, 9.0 + freq / 90.0),
            Mode(freq * 9.16, 0.03, 24.0 + freq / 40.0),
        )
        val tone = convolve(modalResponse(modes, n), halfSine(2.4))
        val mallet = gain(lowpass(noiseBurst(samples(10), decay = 400.0, seed = freq.toInt()), 1200.0), 0.015)
        return gain(normalized(lowpass(mix(tone, mallet), 5000.0)), level)
    }

    // ------------------------------------------------------------------------------------------
    // Building blocks
    // ------------------------------------------------------------------------------------------

    private fun samples(ms: Int) = SAMPLE_RATE * ms / 1000

    /** Sum of exponentially decaying sines: the ringing of a struck object. */
    private fun modalResponse(modes: List<Mode>, n: Int): FloatArray {
        val out = FloatArray(n)
        for (m in modes) {
            if (m.freq >= SR / 2) continue
            val w = 2 * PI * m.freq / SR
            val d = exp(-m.decay / SR)
            // Recursive oscillator: cheap and exact.
            var env = m.amp
            var s1 = 0.0
            var s2 = sin(-w)
            val k = 2 * kotlin.math.cos(w)
            for (i in 0 until n) {
                val s = k * s1 - s2
                s2 = s1
                s1 = s
                out[i] += (s * env).toFloat()
                env *= d
            }
        }
        return out
    }

    /** A soft contact: half a sine period, normalised to unit area. Longer contact, softer sound. */
    private fun halfSine(ms: Double): FloatArray {
        val n = (SR * ms / 1000.0).toInt().coerceAtLeast(2)
        val p = FloatArray(n) { sin(PI * (it + 0.5) / n).toFloat() }
        val sum = p.sum()
        for (i in p.indices) p[i] /= sum
        return p
    }

    private fun noiseBurst(n: Int, decay: Double, seed: Int): FloatArray {
        val rnd = Random(seed)
        return FloatArray(n) { i -> ((rnd.nextDouble() * 2 - 1) * exp(-decay * i / SR)).toFloat() }
    }

    private fun convolve(signal: FloatArray, kernel: FloatArray): FloatArray {
        val out = FloatArray(signal.size + kernel.size - 1)
        for (i in signal.indices) {
            val s = signal[i]
            if (s == 0f) continue
            for (j in kernel.indices) out[i + j] += s * kernel[j]
        }
        return out
    }

    /** Two-pole (biquad, Butterworth) low-pass. */
    private fun lowpass(x: FloatArray, cutoff: Double): FloatArray {
        val w = 2 * PI * cutoff / SR
        val alpha = sin(w) / (2 * 0.7071)
        val cos = kotlin.math.cos(w)
        val a0 = 1 + alpha
        val b0 = (1 - cos) / 2 / a0
        val b1 = (1 - cos) / a0
        val b2 = b0
        val a1 = -2 * cos / a0
        val a2 = (1 - alpha) / a0
        val y = FloatArray(x.size)
        var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
        for (i in x.indices) {
            val x0 = x[i].toDouble()
            val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x0; y2 = y1; y1 = y0
            y[i] = y0.toFloat()
        }
        return y
    }

    /**
     * A small, warm room: a short pre-delay into four damped combs and two all-passes
     * (Schroeder), mixed in low so the sound has somewhere to be without becoming distant.
     */
    private fun room(dry: FloatArray): FloatArray {
        val tail = samples(420)
        val x = FloatArray(dry.size + tail).also { dry.copyInto(it) }
        val wet = FloatArray(x.size)
        val preDelay = samples(9)
        for ((ms, g) in listOf(29.7 to 0.50, 37.1 to 0.47, 41.1 to 0.45, 43.7 to 0.43)) {
            val d = (SR * ms / 1000).toInt()
            val buf = FloatArray(d)
            var idx = 0
            var lp = 0.0
            for (i in x.indices) {
                val input = if (i >= preDelay) x[i - preDelay] else 0f
                val out = buf[idx]
                lp = out + (lp - out) * 0.42 // damping: the room swallows the highs first
                buf[idx] = (input + lp * g).toFloat()
                idx = (idx + 1) % d
                wet[i] += out
            }
        }
        val diffused = allpass(allpass(wet, samples(5), 0.6), (SR * 1.7 / 1000).toInt(), 0.6)
        return FloatArray(x.size) { x[it] + diffused[it] * 0.11f }
    }

    private fun allpass(x: FloatArray, d: Int, g: Double): FloatArray {
        val buf = FloatArray(d.coerceAtLeast(1))
        var idx = 0
        return FloatArray(x.size) { i ->
            val delayed = buf[idx]
            val v = x[i] + delayed * g
            buf[idx] = v.toFloat()
            idx = (idx + 1) % buf.size
            (delayed - v * g).toFloat()
        }
    }

    /** DC removed, levelled to [peak], trimmed after it falls silent and faded out without a click. */
    private fun master(x: FloatArray, peak: Double): FloatArray {
        // One-pole high-pass at ~25 Hz.
        val r = exp(-2 * PI * 25.0 / SR)
        var prevX = 0.0
        var prevY = 0.0
        val y = FloatArray(x.size) { i ->
            val v = x[i] - prevX + r * prevY
            prevX = x[i].toDouble()
            prevY = v
            v.toFloat()
        }
        val max = y.maxOf { abs(it) }.coerceAtLeast(1e-6f)
        val scale = (peak / max).toFloat()
        for (i in y.indices) y[i] *= scale
        // Trim once the sound stays below -66 dB.
        val floor = (10.0.pow(-66.0 / 20.0)).toFloat()
        var end = y.size
        while (end > 1 && abs(y[end - 1]) < floor) end--
        end = (end + samples(10)).coerceAtMost(y.size)
        val out = y.copyOf(end)
        val fade = samples(25).coerceAtMost(out.size)
        for (i in 0 until fade) out[out.size - 1 - i] *= i / fade.toFloat()
        return out
    }

    private fun normalized(x: FloatArray): FloatArray {
        val max = x.maxOf { abs(it) }.coerceAtLeast(1e-6f)
        return FloatArray(x.size) { x[it] / max }
    }

    private fun gain(x: FloatArray, g: Double): FloatArray = FloatArray(x.size) { (x[it] * g).toFloat() }

    private fun delayed(x: FloatArray, ms: Int): FloatArray {
        val pad = samples(ms)
        return FloatArray(pad + x.size).also { x.copyInto(it, pad) }
    }

    private fun mix(vararg parts: FloatArray): FloatArray {
        val out = FloatArray(parts.maxOf { it.size })
        for (p in parts) for (i in p.indices) out[i] += p[i]
        return out
    }
}
