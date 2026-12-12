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
import kotlin.random.Random

/**
 * Renders every effect once with [SoundSynth], caches it as a 16-bit WAV and plays it through a
 * low-latency SoundPool.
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
            // Sounds from earlier versions of the synth are no longer needed.
            cacheDir.listFiles()?.filterNot { it.name.endsWith("_v$SOUND_VERSION.wav") }?.forEach { it.delete() }
            for (sfx in Sfx.entries) {
                val file = File(cacheDir, "${sfx.name.lowercase()}_v$SOUND_VERSION.wav")
                if (!file.exists()) writeWav(file, SoundSynth.render(sfx))
                val id = pool.load(file.absolutePath, 1)
                synchronized(ids) { ids[sfx] = id }
            }
        }
    }

    fun play(sfx: Sfx, volume: Float = 1f) {
        if (!enabled) return
        val id = synchronized(ids) { ids[sfx] } ?: return
        val rate = when (sfx) {
            // No two pieces land quite alike: a whisper of pitch variation keeps repeats natural.
            Sfx.MOVE, Sfx.CAPTURE, Sfx.CASTLE -> 0.975f + Random.nextFloat() * 0.05f
            else -> 1f
        }
        pool.play(id, volume, volume, 1, 0, rate)
    }

    fun release() {
        scope.cancel()
        pool.release()
    }

    private fun writeWav(file: File, samples: FloatArray) {
        // Levels are set by the synth; only guard against clipping.
        val peak = samples.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-4f)
        val norm = if (peak > 0.98f) 0.98f / peak else 1f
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
        const val SAMPLE_RATE = SoundSynth.SAMPLE_RATE

        /** Bump when the synthesis changes, so cached files are rendered again. */
        const val SOUND_VERSION = 4
    }
}
