package app.ivory.chess.ui.board.sculpt

import app.ivory.chess.domain.engine.Piece
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.Deflater
import kotlin.math.exp

/**
 * Generates the launcher icon's foreground: the sculpted ivory pawn, as a PNG for every screen
 * density, written to build/brand. The committed copies in res/mipmap-* came from here.
 *
 * Adaptive icon foregrounds are 108 dp square with a 66 dp safe circle; the pawn stands about
 * 54 dp tall, centred, with a soft shadow at its foot.
 */
class BrandAssetsTest {

    private val densities = linkedMapOf("mdpi" to 1f, "hdpi" to 1.5f, "xhdpi" to 2f, "xxhdpi" to 3f, "xxxhdpi" to 4f)

    @Test
    fun launcherForegrounds() {
        for ((name, d) in densities) {
            val canvas = (108 * d).toInt()
            val pieceBox = (88 * d).toInt()
            val (ivory, _) = StauntonSet.render(Piece.PAWN, pieceBox, ss = 3)
            val out = IntArray(canvas * canvas)
            // Where the pawn's box sits so the pawn itself is centred in the icon.
            val ox = (canvas - pieceBox) / 2
            val oy = (canvas / 2f - pieceBox * 0.69f).toInt()
            // Shadow under the foot.
            val cx = canvas / 2f + pieceBox * 0.012f
            val cy = oy + pieceBox * 0.915f
            val rx = pieceBox * 0.24f
            val ry = rx * 0.3f
            for (y in 0 until canvas) for (x in 0 until canvas) {
                val e = ((x - cx) / rx).let { it * it } + ((y - cy) / ry).let { it * it }
                val a = (0.5f * exp(-e * 1.6f)).coerceIn(0f, 1f)
                if (a > 0.004f) out[y * canvas + x] = ((a * 255).toInt() shl 24)
            }
            for (y in 0 until pieceBox) for (x in 0 until pieceBox) {
                val p = ivory[y * pieceBox + x]
                val pa = (p ushr 24) / 255f
                if (pa <= 0f) continue
                val tx = x + ox
                val ty = y + oy
                if (tx !in 0 until canvas || ty !in 0 until canvas) continue
                val i = ty * canvas + tx
                val under = out[i]
                val ua = (under ushr 24) / 255f
                val a = pa + ua * (1 - pa)
                fun ch(shift: Int) = ((((p shr shift) and 0xFF) * pa + ((under shr shift) and 0xFF) * ua * (1 - pa)) / a).toInt().coerceIn(0, 255)
                out[i] = ((a * 255 + 0.5f).toInt() shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
            }
            writeRgba(File("build/brand/mipmap-$name/ic_launcher_foreground.png"), out, canvas)
        }
    }

    private fun writeRgba(file: File, px: IntArray, s: Int) {
        val raw = ByteArrayOutputStream()
        for (y in 0 until s) {
            raw.write(0)
            for (x in 0 until s) {
                val p = px[y * s + x]
                raw.write((p shr 16) and 0xFF); raw.write((p shr 8) and 0xFF); raw.write(p and 0xFF); raw.write(p ushr 24)
            }
        }
        val deflater = Deflater(9).apply { setInput(raw.toByteArray()); finish() }
        val zipped = ByteArrayOutputStream()
        val buf = ByteArray(65536)
        while (!deflater.finished()) zipped.write(buf, 0, deflater.deflate(buf))
        val out = ByteArrayOutputStream()
        val data = DataOutputStream(out)
        data.write(byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10))
        fun chunk(type: String, body: ByteArray) {
            data.writeInt(body.size)
            val t = type.toByteArray()
            data.write(t); data.write(body)
            data.writeInt(CRC32().apply { update(t); update(body) }.value.toInt())
        }
        val ihdr = ByteArrayOutputStream().also { DataOutputStream(it).apply { writeInt(s); writeInt(s); write(8); write(6); write(0); write(0); write(0) } }
        chunk("IHDR", ihdr.toByteArray())
        chunk("IDAT", zipped.toByteArray())
        chunk("IEND", ByteArray(0))
        file.parentFile?.mkdirs()
        file.writeBytes(out.toByteArray())
    }
}
