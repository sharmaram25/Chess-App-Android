package app.ivory.chess.ui.board

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import app.ivory.chess.domain.engine.Square
import app.ivory.chess.ui.theme.BoardTheme
import app.ivory.chess.ui.theme.SurfaceMaterial
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/**
 * Procedural surfaces for the board: maple and walnut veneer, honed stone, veined marble and
 * linen. Each map is a grey "detail" image (1 = the theme's colour, darker = grain) that is
 * multiplied by the square colour, so a material works with any palette.
 *
 * A finished board is composed once per theme and size: every square cut from a different part
 * of the material, light and dark veneers with their grain at right angles, as on an inlaid board.
 */
internal object BoardTextures {
    private const val TEX = 512
    private const val CUT = 128

    private val maps = HashMap<String, ImageBitmap>()
    private val boards = HashMap<String, ImageBitmap>()

    /** The board's 64 squares, [px] pixels across, with White's first rank at the bottom. */
    fun board(theme: BoardTheme, px: Int): ImageBitmap = synchronized(boards) {
        boards.getOrPut("${theme.id}-$px") { compose(theme, px) }.also {
            // Keep only the boards of the current theme at a couple of sizes.
            if (boards.size > 6) boards.keys.filterNot { it.startsWith(theme.id) }.forEach(boards::remove)
        }
    }

    /** A tileable map of [material], e.g. to grain the frame. */
    fun map(material: SurfaceMaterial, across: Boolean = false): ImageBitmap = synchronized(maps) {
        maps.getOrPut("${material.name}-$across") { generate(material, across) }
    }

    private fun compose(theme: BoardTheme, px: Int): ImageBitmap {
        val image = ImageBitmap(px, px)
        val lightMap = map(theme.material, across = false)
        val darkMap = map(theme.material, across = theme.material == SurfaceMaterial.WOOD)
        val lightTint = ColorFilter.tint(theme.light, BlendMode.Modulate)
        val darkTint = ColorFilter.tint(theme.dark, BlendMode.Modulate)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(px.toFloat(), px.toFloat())) {
            for (s in 0 until 64) {
                val col = Square.file(s)
                val row = 7 - Square.rank(s)
                val x0 = col * px / 8
                val y0 = row * px / 8
                val x1 = (col + 1) * px / 8
                val y1 = (row + 1) * px / 8
                val light = Square.isLight(s)
                // Each square is cut from its own place in the timber or stone.
                val h = hash(s * 7919 + 17)
                val sx = (h and 0xFFFF) % (TEX - CUT)
                val sy = ((h ushr 16) and 0xFFFF) % (TEX - CUT)
                drawImage(
                    if (light) lightMap else darkMap,
                    srcOffset = IntOffset(sx, sy),
                    srcSize = IntSize(CUT, CUT),
                    dstOffset = IntOffset(x0, y0),
                    dstSize = IntSize(x1 - x0, y1 - y0),
                    colorFilter = if (light) lightTint else darkTint,
                    filterQuality = FilterQuality.High,
                )
            }
        }
        return image
    }

    // ------------------------------------------------------------------------------------------
    // Generation
    // ------------------------------------------------------------------------------------------

    private fun generate(material: SurfaceMaterial, across: Boolean): ImageBitmap {
        val px = IntArray(TEX * TEX)
        for (y in 0 until TEX) for (x in 0 until TEX) {
            // Wood grain runs along v; "across" turns it through a right angle.
            val u = (if (across) y else x).toFloat()
            val v = (if (across) x else y).toFloat()
            val lum = when (material) {
                SurfaceMaterial.WOOD -> wood(u, v)
                SurfaceMaterial.STONE -> stone(u, v)
                SurfaceMaterial.MARBLE -> marble(u, v)
                SurfaceMaterial.LINEN -> linen(u, v)
            }
            val c = (lum.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            px[y * TEX + x] = (0xFF shl 24) or (c shl 16) or (c shl 8) or c
        }
        return android.graphics.Bitmap.createBitmap(px, TEX, TEX, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** Veneer: growth rings drawn out into long figure, with fine fibres along the grain. */
    private fun wood(u: Float, v: Float): Float {
        val warp = fbm(u * 0.008f, v * 0.0016f, 3) * 7f
        val ring = 0.5f + 0.5f * sin((u * 0.055f + warp) * 2 * PI).toFloat()
        val late = ring.pow(4f)
        val fibre = fbm(u * 0.55f, v * 0.018f, 2)
        val figure = fbm(u * 0.02f + 40f, v * 0.004f, 2)
        return 1f - 0.11f * late - 0.06f * fibre - 0.05f * figure
    }

    /** Honed stone: soft mottling and a fine speckle. */
    private fun stone(u: Float, v: Float): Float {
        val mottle = fbm(u * 0.012f, v * 0.012f, 4)
        val speck = fbm(u * 0.35f, v * 0.35f, 1)
        return 1f - 0.06f * mottle - 0.035f * speck
    }

    /** Marble: drifting veins through a cloudy ground. */
    private fun marble(u: Float, v: Float): Float {
        val turb = fbm(u * 0.008f, v * 0.008f, 5) * 5f
        val t = abs(sin(((u * 0.006f + v * 0.004f) + turb) * PI).toFloat())
        val vein = (1f - t).pow(10f)
        val cloud = fbm(u * 0.02f + 9f, v * 0.02f, 3)
        return 1f - 0.16f * vein - 0.05f * cloud
    }

    /** Linen: a fine woven cross-grain. */
    private fun linen(u: Float, v: Float): Float {
        val warp = 0.5f + 0.5f * sin(u * 1.35f).toFloat()
        val weft = 0.5f + 0.5f * sin(v * 1.35f).toFloat()
        val slub = fbm(u * 0.05f, v * 0.4f, 2)
        return 1f - 0.03f * warp * weft - 0.035f * slub
    }

    private fun fbm(x: Float, y: Float, octaves: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var f = 1f
        var norm = 0f
        repeat(octaves) {
            sum += amp * noise(x * f, y * f)
            norm += amp
            amp *= 0.5f
            f *= 2.03f
        }
        return sum / norm
    }

    private fun noise(x: Float, y: Float): Float {
        val xi = floor(x).toInt(); val yi = floor(y).toInt()
        val fx = x - xi; val fy = y - yi
        val sx = fx * fx * (3 - 2 * fx); val sy = fy * fy * (3 - 2 * fy)
        val a = hashF(xi, yi); val b = hashF(xi + 1, yi)
        val c = hashF(xi, yi + 1); val d = hashF(xi + 1, yi + 1)
        return (a + (b - a) * sx) + ((c + (d - c) * sx) - (a + (b - a) * sx)) * sy
    }

    private fun hashF(x: Int, y: Int): Float = (hash(x * 374761393 + y * 668265263) and 0xFFFF) / 65535f

    private fun hash(seed: Int): Int {
        var k = seed
        k = (k xor (k ushr 13)) * 1274126177
        return k xor (k ushr 16)
    }
}
