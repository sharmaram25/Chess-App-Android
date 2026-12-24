package app.ivory.chess.ui.board.sculpt

import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.ui.board.PieceAtlas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Renders the whole set, checks each piece is a solid figure graded like a real set, and writes
 * a contact sheet to build/pieces-preview for inspection.
 */
class StauntonSetTest {

    private val size = 256
    private val types = listOf(Piece.KING, Piece.QUEEN, Piece.ROOK, Piece.BISHOP, Piece.KNIGHT, Piece.PAWN)

    /** Rows and columns that contain any mostly opaque pixel: left, top, right, bottom. */
    private fun bounds(px: IntArray, s: Int): IntArray {
        var top = s; var bottom = -1; var left = s; var right = -1
        for (y in 0 until s) for (x in 0 until s) if ((px[y * s + x] ushr 24) > 128) {
            top = minOf(top, y); bottom = maxOf(bottom, y); left = minOf(left, x); right = maxOf(right, x)
        }
        return intArrayOf(left, top, right, bottom)
    }

    @Test
    fun theSetRendersWithGradedHeights() {
        val rendered = LinkedHashMap<Int, Pair<IntArray, IntArray>>()
        for (t in types) {
            val started = System.nanoTime()
            rendered[t] = StauntonSet.render(t, size)
            println("type $t rendered in ${(System.nanoTime() - started) / 1_000_000} ms")
        }
        val heights = rendered.mapValues { (_, p) -> bounds(p.first, size).let { it[3] - it[1] } }
        println("heights px: $heights")
        assertTrue(heights[Piece.KING]!! > heights[Piece.QUEEN]!!)
        assertTrue(heights[Piece.QUEEN]!! > heights[Piece.BISHOP]!!)
        assertTrue(heights[Piece.BISHOP]!! > heights[Piece.ROOK]!!)
        assertTrue(heights[Piece.ROOK]!! > heights[Piece.PAWN]!!)
        for ((t, p) in rendered) {
            val b = bounds(p.first, size)
            assertTrue("type $t must sit inside its square: ${b.toList()}", b[0] > 4 && b[2] < size - 4 && b[1] > 2 && b[3] < size - 2)
            val opaque = p.first.count { (it ushr 24) == 255 }
            assertTrue("type $t is too sparse: $opaque", opaque > size * size / 14)
        }
        writeSheet(rendered)
    }

    /** On a board every piece stands in the middle of its square: as much room above as below. */
    @Test
    fun piecesStandInTheMiddleOfTheirSquares() {
        for (t in types) {
            val b = bounds(StauntonSet.render(t, size).first, size)
            val above = b[1] / size.toFloat() - PieceAtlas.centring(t)
            val below = 1f - (b[3] + 1) / size.toFloat() + PieceAtlas.centring(t)
            assertEquals("type $t, above and below", above, below, 0.02f)
            assertEquals("type $t, left and right", b[0].toFloat(), size - 1f - b[2], size * 0.03f)
        }
    }

    /** The README's hero image: the ebony set behind the ivory set, on obsidian. */
    @Test
    fun heroImage() {
        val w = 900
        val h = 680
        val c = Canvas(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val dx = (x - w / 2f) / w
            val dy = (y - h * 0.42f) / h
            val t = (1f - (dx * dx * 1.6f + dy * dy * 2.2f) * 2.4f).coerceIn(0f, 1f)
            val r = (11 + 27 * t).toInt(); val g = (13 + 30 * t).toInt(); val b = (17 + 37 * t).toInt()
            c.px[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val order = listOf(Piece.ROOK, Piece.KNIGHT, Piece.BISHOP, Piece.QUEEN, Piece.KING, Piece.PAWN)
        val back = 210
        val front = 250
        // Back row: ebony, a little smaller and higher, as if further away.
        order.forEachIndexed { i, t ->
            val (_, ebony) = StauntonSet.render(t, back)
            c.shadow(25 + i * 128 + back / 2, 96 + (back * 0.915f).toInt(), (back * 0.24f).toInt())
            c.draw(ebony, back, 25 + i * 128, 96, back)
        }
        order.forEachIndexed { i, t ->
            val (ivory, _) = StauntonSet.render(t, front)
            c.shadow(-25 + i * 140 + front / 2, 318 + (front * 0.915f).toInt(), (front * 0.24f).toInt())
            c.draw(ivory, front, -25 + i * 140, 318, front)
        }
        c.writePng(File("build/pieces-preview/hero.png"))
    }

    /** Every piece set, light and dark, on light and dark squares of two boards. */
    @Test
    fun everySet() {
        val cell = 200
        val sets = PieceSet.entries
        val c = Canvas(cell * 6, cell * 2 * sets.size)
        val boards = listOf(intArrayOf(0xE9E3D5, 0x7F8A9A), intArrayOf(0xF1DEBC, 0xAE7F58))
        sets.forEachIndexed { si, set ->
            types.forEachIndexed { i, t ->
                val (light, dark) = StauntonSet.render(t, cell, set = set)
                for ((row, px) in listOf(light, dark).withIndex()) {
                    val y = (si * 2 + row) * cell
                    c.fill(i * cell, y, cell, cell, boards[si % 2][(i + row) % 2])
                    c.draw(px, cell, i * cell, y, cell)
                }
            }
        }
        c.writePng(File("build/pieces-preview/sets.png"))
    }

    // ------------------------------------------------------------------------------------------
    // Contact sheet
    // ------------------------------------------------------------------------------------------

    private class Canvas(val w: Int, val h: Int) {
        val px = IntArray(w * h) { 0xFF14171C.toInt() }

        /** A soft elliptical shadow centred at (cx, cy). */
        fun shadow(cx: Int, cy: Int, rx: Int) {
            val ry = rx * 0.3f
            for (y in (cy - ry * 2).toInt()..(cy + ry * 2).toInt()) for (x in cx - rx * 2..cx + rx * 2) {
                if (x !in 0 until w || y !in 0 until h) continue
                val e = ((x - cx) / rx.toFloat()).let { it * it } + ((y - cy) / ry).let { it * it }
                val a = 0.55f * kotlin.math.exp(-e * 1.5f)
                val p = px[y * w + x]
                fun ch(s: Int) = (((p shr s) and 0xFF) * (1 - a)).toInt()
                px[y * w + x] = (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
            }
        }

        fun fill(x0: Int, y0: Int, cw: Int, ch: Int, rgb: Int) {
            for (y in y0 until y0 + ch) for (x in x0 until x0 + cw) px[y * w + x] = 0xFF000000.toInt() or rgb
        }

        /** Draws [src] (s x s, ARGB) scaled to [d] x [d] with a box filter, alpha blended. */
        fun draw(src: IntArray, s: Int, x0: Int, y0: Int, d: Int) {
            val f = s.toFloat() / d
            for (y in 0 until d) for (x in 0 until d) {
                if (x0 + x !in 0 until w || y0 + y !in 0 until h) continue
                var a = 0f; var r = 0f; var g = 0f; var b = 0f; var c = 0
                val sy0 = (y * f).toInt(); val sy1 = ((y + 1) * f).toInt().coerceAtLeast(sy0 + 1)
                val sx0 = (x * f).toInt(); val sx1 = ((x + 1) * f).toInt().coerceAtLeast(sx0 + 1)
                for (sy in sy0 until sy1) for (sx in sx0 until sx1) {
                    val p = src[sy * s + sx]
                    val pa = (p ushr 24) / 255f
                    a += pa; r += ((p shr 16) and 0xFF) * pa; g += ((p shr 8) and 0xFF) * pa; b += (p and 0xFF) * pa; c++
                }
                if (a <= 0f) continue
                val alpha = a / c
                val i = (y0 + y) * w + x0 + x
                val dst = px[i]
                fun mix(src: Float, shift: Int) = (src / a * alpha + ((dst shr shift) and 0xFF) * (1 - alpha)).toInt().coerceIn(0, 255)
                px[i] = 0xFF000000.toInt() or (mix(r, 16) shl 16) or (mix(g, 8) shl 8) or mix(b, 0)
            }
        }

        fun writePng(file: File) {
            val raw = ByteArrayOutputStream()
            for (y in 0 until h) {
                raw.write(0)
                for (x in 0 until w) {
                    val p = px[y * w + x]
                    raw.write((p shr 16) and 0xFF); raw.write((p shr 8) and 0xFF); raw.write(p and 0xFF)
                }
            }
            val deflater = Deflater(6).apply { setInput(raw.toByteArray()); finish() }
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
            val ihdr = ByteArrayOutputStream().also { DataOutputStream(it).apply { writeInt(w); writeInt(h); write(8); write(2); write(0); write(0); write(0) } }
            chunk("IHDR", ihdr.toByteArray())
            chunk("IDAT", zipped.toByteArray())
            chunk("IEND", ByteArray(0))
            file.parentFile?.mkdirs()
            file.writeBytes(out.toByteArray())
        }
    }

    private fun writeSheet(rendered: Map<Int, Pair<IntArray, IntArray>>) {
        val cell = size
        val small = 64
        val c = Canvas(cell * 6, cell * 2 + 16 + small * 2)
        val walnut = intArrayOf(0xEAD7B7, 0xA77A55)
        val slate = intArrayOf(0xE9E3D5, 0x7F8A9A)
        rendered.values.forEachIndexed { i, (white, black) ->
            for ((row, px) in listOf(white, black).withIndex()) {
                c.fill(i * cell, row * cell, cell, cell, walnut[(i + row) % 2])
                c.draw(px, size, i * cell, row * cell, cell)
            }
            // Phone-sized squares: each colour on a light and a dark square of the slate board.
            for ((row, px) in listOf(white, black).withIndex()) {
                for (k in 0 until 4) {
                    val x = i * cell + k * small
                    val y = cell * 2 + 16 + row * small
                    c.fill(x, y, small, small, if (k < 2) slate[k % 2] else walnut[k % 2])
                    c.draw(px, size, x, y, small)
                }
            }
        }
        c.writePng(File("build/pieces-preview/sheet.png"))
    }
}
