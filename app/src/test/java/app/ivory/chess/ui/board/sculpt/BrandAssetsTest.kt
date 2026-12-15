package app.ivory.chess.ui.board.sculpt

import app.ivory.chess.domain.engine.Piece
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.Deflater
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Generates the launcher icon, written to build/brand; the committed copies in res/mipmap-*
 * came from here.
 *
 * The icon: the sculpted ivory knight, rendered by the app's own piece renderer, standing on a
 * corner of a polished ivory-and-slate board that recedes into the dark, with its reflection in
 * the lacquer and a warm light behind it. The background layer (res/drawable) is the obsidian
 * and the glow; this writes the foreground (knight, board, shadow, reflection) for every density,
 * the monochrome layer for themed icons (the knight's own silhouette), and previews of the whole
 * icon under round and squircle masks and at small sizes.
 *
 * Adaptive icons are 108 dp square; everything that matters sits inside the 66 dp safe circle.
 */
class BrandAssetsTest {

    private val densities = linkedMapOf("mdpi" to 1f, "hdpi" to 1.5f, "xhdpi" to 2f, "xxhdpi" to 3f, "xxxhdpi" to 4f)

    // Layout, in the icon's 108-unit space.
    private val footY = 76f
    private val knightHeight = 40f
    private val centreX = 54.5f
    private val horizon = 57f

    @Test
    fun launcherIcon() {
        for ((name, d) in densities) {
            val s = (108 * d).toInt()
            writeRgba(File("build/brand/mipmap-$name/ic_launcher_foreground.png"), foreground(s), s)
            writeRgba(File("build/brand/mipmap-$name/ic_launcher_monochrome.png"), monochrome(s), s)
        }
        // Previews: the whole icon as launchers show it.
        val big = 432
        val full = over(background(big), foreground(big))
        writeRgba(File("build/brand/preview-square.png"), full, big)
        writeRgba(File("build/brand/preview-circle.png"), mask(full, big, squircle = false), big)
        writeRgba(File("build/brand/preview-squircle.png"), mask(full, big, squircle = true), big)
        val sheet = IntArray(big * 160)
        for (i in sheet.indices) sheet[i] = 0xFF2B2F36.toInt()
        var x = 12
        for (size in listOf(144, 96, 72, 48)) {
            val icon = mask(over(background(size), foreground(size)), size, squircle = false)
            for (yy in 0 until size) for (xx in 0 until size) {
                val p = icon[yy * size + xx]
                val a = (p ushr 24) / 255f
                val i = (8 + yy) * big + x + xx
                sheet[i] = blend(sheet[i], p, a)
            }
            x += size + 16
        }
        writeRgba(File("build/brand/preview-sizes.png"), sheet, big, 160)
        val mono = monochrome(big)
        val themed = IntArray(big * big) { 0xFF1F2A24.toInt() }
        for (i in themed.indices) themed[i] = blend(themed[i], 0xFFCFE8D6.toInt(), (mono[i] ushr 24) / 255f)
        writeRgba(File("build/brand/preview-themed.png"), mask(themed, big, squircle = false), big)
    }

    // --------------------------------------------------------------------------------------------
    // Layers
    // --------------------------------------------------------------------------------------------

    /** The ivory knight on its square: board, shadow, reflection and piece, on transparency. */
    private fun foreground(s: Int): IntArray {
        val u = s / 108f
        val out = IntArray(s * s)
        // 1. The board, in perspective, fading out well inside the safe circle.
        val f = 72f
        val c = 40f
        for (y in 0 until s) for (x in 0 until s) {
            val vx = (x + 0.5f) / u
            val vy = (y + 0.5f) / u
            if (vy <= horizon + 0.5f) continue
            val z = c / (vy - horizon)
            val wx = (vx - centreX) * z / f
            val light = (floor(wx + 0.5f).toInt() + floor(z - 0.5f).toInt()) % 2 == 0
            // Fade towards the horizon and towards the edges.
            val ex = (vx - centreX) / 31f
            val ey = (vy - (footY + 1f)) / 15f
            val r = sqrt(ex * ex + ey * ey)
            val edge = 1f - smooth(0.3f, 1f, r)
            val far = smooth(horizon + 2f, horizon + 22f, vy)
            val a = edge * far
            if (a <= 0.003f) continue
            // Lacquer: a soft sheen across the middle of the board.
            val sheen = 0.10f * exp(-(((vx - centreX + 6f) / 16f).let { it * it } + ((vy - (footY - 6f)) / 6f).let { it * it }))
            val base = if (light) floatArrayOf(0.80f, 0.76f, 0.68f) else floatArrayOf(0.40f, 0.45f, 0.53f)
            val shade = 0.50f + 0.25f * smooth(horizon, footY + 10f, vy)
            out[y * s + x] = argb(a * 0.92f, base[0] * shade + sheen, base[1] * shade + sheen, base[2] * shade + sheen)
        }
        // 2. The knight, rendered at the size that gives it its height here.
        val box = (knightHeight / 0.66f * u).toInt()
        val (ivory, _) = StauntonSet.render(Piece.KNIGHT, box, ss = 3)
        val b = bounds(ivory, box)
        val pieceW = b[2] - b[0]
        val ox = (centreX * u - (b[0] + pieceW / 2f)).toInt()
        val oy = (footY * u - b[3]).toInt()
        // 3. Contact shadow under the foot, then the reflection in the lacquer.
        val cx = centreX * u + 1.5f * u
        val cy = footY * u - 0.6f * u
        val rx = pieceW * 0.62f
        val ry = rx * 0.22f
        for (y in 0 until s) for (x in 0 until s) {
            val e = ((x - cx) / rx).let { it * it } + ((y - cy) / ry).let { it * it }
            val a = 0.6f * exp(-e * 1.8f)
            if (a > 0.004f) out[y * s + x] = blend(out[y * s + x], 0xFF000000.toInt(), a)
        }
        val mirror = footY * u
        val reach = 12f * u
        for (y in 0 until box) for (x in 0 until box) {
            val p = ivory[y * box + x]
            val pa = (p ushr 24) / 255f
            if (pa <= 0f) continue
            val ty = (2 * mirror - (y + oy)).toInt()
            val tx = x + ox
            if (tx !in 0 until s || ty !in 0 until s) continue
            val fall = 1f - ((ty - mirror) / reach).coerceIn(0f, 1f)
            val a = pa * 0.16f * fall * fall
            if (a > 0.003f) out[ty * s + tx] = over1(out[ty * s + tx], p, a)
        }
        for (y in 0 until box) for (x in 0 until box) {
            val p = ivory[y * box + x]
            val pa = (p ushr 24) / 255f
            if (pa <= 0f) continue
            val tx = x + ox
            val ty = y + oy
            if (tx !in 0 until s || ty !in 0 until s) continue
            out[ty * s + tx] = over1(out[ty * s + tx], p, pa)
        }
        return out
    }

    /** Themed icons: the knight's silhouette, white on transparency, a little smaller. */
    private fun monochrome(s: Int): IntArray {
        val u = s / 108f
        val box = (46f / 0.66f * u).toInt()
        val (ivory, _) = StauntonSet.render(Piece.KNIGHT, box, ss = 3)
        val b = bounds(ivory, box)
        val ox = (54f * u - (b[0] + b[2]) / 2f).toInt()
        val oy = (54f * u - (b[1] + b[3]) / 2f).toInt()
        val out = IntArray(s * s)
        for (y in 0 until box) for (x in 0 until box) {
            val a = ivory[y * box + x] ushr 24
            val tx = x + ox
            val ty = y + oy
            if (a == 0 || tx !in 0 until s || ty !in 0 until s) continue
            out[ty * s + tx] = (a shl 24) or 0xFFFFFF
        }
        return out
    }

    /** The background layer as res/drawable/ic_launcher_background.xml draws it (for previews). */
    private fun background(s: Int): IntArray {
        val u = s / 108f
        val out = IntArray(s * s)
        for (y in 0 until s) for (x in 0 until s) {
            val vx = (x + 0.5f) / u
            val vy = (y + 0.5f) / u
            val t = (hypot(vx - 54f, vy - 40f) / 80f).coerceIn(0f, 1f)
            var r = lerp(0x2A / 255f, 0x09 / 255f, t)
            var g = lerp(0x2F / 255f, 0x0B / 255f, t)
            var bl = lerp(0x3A / 255f, 0x0F / 255f, t)
            // The warm glow behind the knight.
            val h = (hypot(vx - 53f, vy - 48f) / 32f).coerceIn(0f, 1f)
            val glow = 0.42f * (1f - h) * (1f - h * 0.5f)
            r = lerp(r, 0xE2 / 255f, glow); g = lerp(g, 0xB4 / 255f, glow); bl = lerp(bl, 0x6A / 255f, glow)
            out[y * s + x] = argb(1f, r, g, bl)
        }
        return out
    }

    // --------------------------------------------------------------------------------------------
    // Pixels
    // --------------------------------------------------------------------------------------------

    private fun bounds(px: IntArray, s: Int): IntArray {
        var l = s; var t = s; var r = -1; var b = -1
        for (y in 0 until s) for (x in 0 until s) if ((px[y * s + x] ushr 24) > 40) {
            l = min(l, x); r = max(r, x); t = min(t, y); b = max(b, y)
        }
        return intArrayOf(l, t, r, b)
    }

    private fun smooth(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun argb(a: Float, r: Float, g: Float, b: Float): Int {
        fun c(v: Float) = (v.coerceIn(0f, 1f) * 255 + 0.5f).toInt()
        return (c(a) shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
    }

    /** [top] (its colour) over [under] at coverage [a], keeping alpha correct. */
    private fun over1(under: Int, top: Int, a: Float): Int {
        val ua = (under ushr 24) / 255f
        val oa = a + ua * (1 - a)
        if (oa <= 0f) return 0
        fun ch(shift: Int) = ((((top shr shift) and 0xFF) * a + ((under shr shift) and 0xFF) * ua * (1 - a)) / oa).toInt().coerceIn(0, 255)
        return ((oa * 255 + 0.5f).toInt() shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Opaque blend of [top] over an opaque [under]. */
    private fun blend(under: Int, top: Int, a: Float): Int {
        fun ch(shift: Int) = (((top shr shift) and 0xFF) * a + ((under shr shift) and 0xFF) * (1 - a)).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun over(bottom: IntArray, top: IntArray): IntArray = IntArray(bottom.size) { i -> blend(bottom[i], top[i], (top[i] ushr 24) / 255f) }

    /** What a launcher shows: the middle 72 of the 108 units, clipped to a circle or a squircle. */
    private fun mask(px: IntArray, s: Int, squircle: Boolean): IntArray {
        val out = IntArray(s * s)
        val half = s / 2f
        val radius = half * 72f / 108f
        for (y in 0 until s) for (x in 0 until s) {
            val dx = (x + 0.5f - half) / radius
            val dy = (y + 0.5f - half) / radius
            val d = if (squircle) sqrt(sqrt(dx * dx * dx * dx + dy * dy * dy * dy)) else sqrt(dx * dx + dy * dy)
            val a = (1f - smooth(0.985f, 1.0f, d)) * ((px[y * s + x] ushr 24) / 255f)
            if (a > 0f) out[y * s + x] = ((a * 255).toInt() shl 24) or (px[y * s + x] and 0xFFFFFF)
        }
        return out
    }

    private fun writeRgba(file: File, px: IntArray, w: Int, h: Int = w) {
        val raw = ByteArrayOutputStream()
        for (y in 0 until h) {
            raw.write(0)
            for (x in 0 until w) {
                val p = px[y * w + x]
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
        val ihdr = ByteArrayOutputStream().also { DataOutputStream(it).apply { writeInt(w); writeInt(h); write(8); write(6); write(0); write(0); write(0) } }
        chunk("IHDR", ihdr.toByteArray())
        chunk("IDAT", zipped.toByteArray())
        chunk("IEND", ByteArray(0))
        file.parentFile?.mkdirs()
        file.writeBytes(out.toByteArray())
    }
}
