package app.ivory.chess.ui.board.sculpt

import app.ivory.chess.domain.engine.Piece
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * The Ivory set: a Staunton pattern, after Jaques' 1849 original as it is still made for
 * tournament play.
 *
 * Heights are graded as FIDE recommends (king 9.5 cm down to pawn 5 cm), gently compressed to
 * fit a square: king 88 units, queen 80, bishop 72, knight 68, rook 62, pawn 56. Every piece
 * stands on the same moulded foot: a broad torus, a cove and a bead. The king, queen, bishop
 * and pawn carry a collar beneath the head. The king wears a cross pattée, the queen a coronet
 * of eight points, the bishop a mitre cleft on the diagonal, the rook is a squat crenellated
 * turret, and the knight is a carved horse's head after the Parthenon marbles.
 */
internal object StauntonSet {

    /** Renders [type] in both materials from one sampling of its geometry: (light, dark). */
    fun render(type: Int, size: Int, ss: Int = 2, set: PieceSet = PieceSet.IVORY): Pair<IntArray, IntArray> {
        val r = SculptRenderer(size, ss)
        when (type) {
            Piece.PAWN -> pawn(r)
            Piece.KNIGHT -> knight(r)
            Piece.BISHOP -> bishop(r)
            Piece.ROOK -> rook(r)
            Piece.QUEEN -> queen(r)
            else -> king(r)
        }
        return r.shade(set.light) to r.shade(set.dark)
    }

    /** The shared foot, from the board up to the top of the bead (which ends at r = R - 6, y = 11.9). */
    private fun foot(rb: Float): Profile = Profile(rb - 1.2f, 0f)
        .quadTo(rb, 0f, rb, 1.1f)
        .lineTo(rb, 2.0f)
        .cubicTo(rb + 0.9f, 3.6f, rb + 0.2f, 6.4f, rb - 2.6f, 6.9f) // torus
        .cubicTo(rb - 4.6f, 7.2f, rb - 5.4f, 7.9f, rb - 4.8f, 8.7f) // cove
        .cubicTo(rb - 3.6f, 9.4f, rb - 3.9f, 11.4f, rb - 6.0f, 11.9f) // bead

    /** A collar: a rounded disc of radius [outer] from [y0] up, returning inward to [neck]. */
    private fun Profile.collar(stem: Float, y0: Float, outer: Float, neck: Float): Profile = this
        .lineTo(stem, y0)
        .cubicTo(stem + (outer - stem) * 0.6f, y0 + 0.2f, outer - 0.2f, y0 + 0.6f, outer, y0 + 2.0f)
        .cubicTo(outer + 0.2f, y0 + 3.2f, outer - 0.3f, y0 + 4.1f, outer - 1.6f, y0 + 4.4f)
        .lineTo(neck, y0 + 4.8f)

    // ------------------------------------------------------------------------------------------

    private fun pawn(r: SculptRenderer) {
        r.lathe(
            foot(19.5f)
                .cubicTo(10.5f, 13.5f, 8.2f, 19.0f, 7.6f, 25.5f)
                .collar(stem = 7.4f, y0 = 27.4f, outer = 12.0f, neck = 7.0f)
                .cubicTo(6.0f, 32.6f, 5.7f, 33.6f, 5.9f, 34.8f)
                .lineTo(5.9f, 36.2f)
                .sphereTo(cy = 44.6f, radius = 10.3f),
        )
    }

    private fun rook(r: SculptRenderer) {
        val top = 62f
        val notch = 57.4f
        // Four crenels on the diagonals: merlons face the player and both sides, the classic
        // three-merlon face of a Staunton rook.
        fun crenel(x: Float, z: Float): Boolean {
            val a = Math.toDegrees(atan2(x.toDouble(), z.toDouble())).let { if (it < 0) it + 360 else it }
            val local = ((a - 45.0) % 90.0 + 90.0) % 90.0
            return local < 15.0 || local > 75.0
        }
        r.lathe(
            foot(22f)
                .cubicTo(14.6f, 13.6f, 13.9f, 17f, 13.8f, 22f)
                .cubicTo(13.7f, 30f, 14.0f, 36f, 14.6f, 41f)
                .lineTo(14.8f, 42.2f)
                .cubicTo(16.6f, 42.4f, 17.6f, 43.0f, 17.6f, 44.2f)
                .cubicTo(17.6f, 45.2f, 16.9f, 45.8f, 15.6f, 46.0f)
                .lineTo(15.3f, 46.6f)
                .cubicTo(16.6f, 47.0f, 17.6f, 48.0f, 17.8f, 49.5f)
                .lineTo(17.9f, top - 1.3f)
                .quadTo(17.9f, top, 16.8f, top)
                .lineTo(13.7f, top)
                .quadTo(13.0f, top, 13.0f, top - 0.8f)
                .lineTo(13.0f, 56.0f)
                .quadTo(13.0f, 55.2f, 12.2f, 55.2f)
                .lineTo(0f, 55.2f),
            cut = { x, y, z -> y > notch && crenel(x, z) },
        )
        // The floor of each crenel.
        r.ledge(notch, 13.0f, 17.9f) { x, z -> crenel(x, z) }
    }

    private fun bishop(r: SculptRenderer) {
        // The mitre's cleft: a groove on the diagonal, upper right to lower left, cut into the
        // front of the head. Inside it the wood is in shadow and its walls face across the cut.
        val cx = 0.7071f
        val cy = -0.7071f
        val mitre = SurfaceMod { x, y, z, n ->
            if (y < 51.5f || y > 66f || z < -1f) return@SurfaceMod 0f
            val d = x * cx + (y - 59.2f) * cy
            val half = 1.7f
            if (abs(d) > half * 1.8f) return@SurfaceMod 0f
            val inCut = (1f - abs(d) / (half * 1.8f)).coerceIn(0f, 1f)
            if (abs(d) < half) {
                // Walls of the cleft: normals turned across it, facing each other.
                val s = if (d > 0) -1f else 1f
                val t = 0.85f
                n[0] = n[0] * (1 - t) + s * cx * t
                n[1] = n[1] * (1 - t) + s * cy * t
                n[2] = n[2] * (1 - t) + 0.35f * t
                val l = sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2])
                n[0] /= l; n[1] /= l; n[2] /= l
                0.55f + 0.45f * (1f - abs(d) / half)
            } else {
                inCut * 0.25f
            }
        }
        r.lathe(
            foot(22f)
                .cubicTo(12.4f, 14.3f, 9.4f, 23f, 8.6f, 33f)
                .cubicTo(8.3f, 36.5f, 8.2f, 39f, 8.3f, 40.8f)
                .collar(stem = 8.3f, y0 = 41.0f, outer = 13.6f, neck = 9.0f)
                .cubicTo(10.2f, 46.0f, 10.7f, 46.6f, 10.6f, 47.3f)
                .cubicTo(10.5f, 48.0f, 9.8f, 48.3f, 8.7f, 48.4f)
                .cubicTo(7.4f, 48.8f, 7.0f, 49.6f, 7.3f, 50.4f)
                .cubicTo(9.6f, 51.4f, 11.2f, 54.0f, 11.2f, 57.0f)
                .cubicTo(11.2f, 60.6f, 8.8f, 64.2f, 4.6f, 66.6f)
                .lineTo(2.0f, 67.4f)
                .lineTo(2.0f, 67.9f)
                .sphereTo(cy = 69.6f, radius = 2.6f),
            mod = mitre,
        )
    }

    private fun queen(r: SculptRenderer) {
        // Eight rounded points around the coronet, turned so valleys (not points seen edge-on)
        // fall on the silhouette.
        fun crownTop(x: Float, z: Float): Float {
            val a = atan2(x.toDouble(), z.toDouble()) - PI / 8
            val p = (0.5 + 0.5 * cos(8 * a)).pow(0.5)
            return (66.4 + 5.2 * p).toFloat()
        }
        r.lathe(
            foot(24f)
                .cubicTo(14.0f, 14.5f, 10.6f, 24f, 9.8f, 36f)
                .cubicTo(9.5f, 40f, 9.4f, 43f, 9.5f, 45.2f)
                .collar(stem = 9.5f, y0 = 45.4f, outer = 15.0f, neck = 10.2f)
                .cubicTo(11.4f, 50.4f, 11.9f, 51.0f, 11.8f, 51.7f)
                .cubicTo(11.7f, 52.4f, 11.0f, 52.7f, 9.9f, 52.8f)
                .cubicTo(10.4f, 55.4f, 12.6f, 58.4f, 13.8f, 61.0f)
                .cubicTo(15.3f, 61.3f, 15.7f, 62.2f, 15.4f, 63.1f)
                .lineTo(15.0f, 63.5f)
                .lineTo(15.8f, 71.4f)
                .quadTo(15.8f, 72.0f, 15.1f, 72.0f)
                .lineTo(13.6f, 72.0f)
                .lineTo(13.0f, 66.4f)
                .quadTo(12.8f, 65.5f, 11.9f, 65.5f)
                .cubicTo(10.4f, 65.6f, 6.6f, 70.2f, 4.4f, 73.4f)
                .lineTo(2.4f, 74.4f)
                .lineTo(2.2f, 74.8f)
                .sphereTo(cy = 77.0f, radius = 3.2f),
            cut = { x, y, z -> y > 64.5f && hypot(x, z) > 12.6f && y > crownTop(x, z) },
        )
    }

    private fun king(r: SculptRenderer) {
        r.lathe(
            foot(25f)
                .cubicTo(14.6f, 14.6f, 11.0f, 25f, 10.2f, 38f)
                .cubicTo(9.9f, 42.5f, 9.8f, 46f, 9.9f, 48.4f)
                .collar(stem = 9.9f, y0 = 48.6f, outer = 15.8f, neck = 10.6f)
                .cubicTo(11.9f, 53.6f, 12.4f, 54.2f, 12.3f, 54.9f)
                .cubicTo(12.2f, 55.6f, 11.4f, 55.9f, 10.3f, 56.0f)
                .cubicTo(10.8f, 58.8f, 13.4f, 62.2f, 14.6f, 65.4f)
                .cubicTo(15.9f, 65.8f, 16.3f, 66.8f, 16.0f, 67.8f)
                .lineTo(15.6f, 68.1f)
                .lineTo(15.9f, 71.3f)
                .quadTo(15.9f, 72.1f, 15.0f, 72.1f)
                .lineTo(14.2f, 72.2f)
                .cubicTo(13.0f, 73.8f, 9.6f, 76.2f, 5.8f, 76.6f)
                .cubicTo(4.6f, 76.8f, 4.0f, 77.0f, 4.0f, 77.3f)
                .lineTo(4.0f, 77.6f)
                .cubicTo(5.0f, 77.8f, 5.3f, 78.4f, 5.0f, 78.9f)
                .lineTo(0f, 79.2f),
        )
        // Cross pattée: arms narrow at the centre and flare toward their ends.
        val cross = Outline().polygon(
            -2.4f, 88.4f, 2.4f, 88.4f, 1.15f, 84.7f, 5.7f, 85.9f, 5.7f, 81.3f, 1.15f, 82.4f,
            1.9f, 78.2f, -1.9f, 78.2f, -1.15f, 82.4f, -5.7f, 81.3f, -5.7f, 85.9f, -1.15f, 84.7f,
        )
        r.relief(cross, t = 2.4f, bevel = 1.7f)
    }

    // ------------------------------------------------------------------------------------------
    // The knight
    // ------------------------------------------------------------------------------------------

    private fun knight(r: SculptRenderer) {
        r.lathe(
            foot(22f)
                .cubicTo(15.0f, 12.6f, 14.6f, 13.6f, 15.0f, 14.6f)
                .cubicTo(15.6f, 15.8f, 15.6f, 17.2f, 14.2f, 17.8f)
                .lineTo(0f, 18.4f),
        )
        // Design coordinates (the 100-box, y down): facing left, ears up, mane down the back.
        val head = Outline()
            .moveTo(68f, 76f)
            .cubicTo(70.5f, 64f, 71.5f, 52f, 67.5f, 41f) // back of the neck, under the mane
            .cubicTo(65f, 34.5f, 61.5f, 30f, 57.5f, 27.5f) // poll
            .cubicTo(58.6f, 25f, 58.4f, 22f, 56.6f, 20.0f) // ear, back edge to the tip
            .cubicTo(54.4f, 22.0f, 52.6f, 24.5f, 51.6f, 26.8f) // ear, front edge
            .cubicTo(47.0f, 27.6f, 42.0f, 30.0f, 38.2f, 34.2f) // forehead
            .cubicTo(34.0f, 38.8f, 29.6f, 45.0f, 27.0f, 50.2f) // the long face
            .cubicTo(25.2f, 53.8f, 25.0f, 57.6f, 27.6f, 59.4f) // muzzle
            .cubicTo(29.6f, 60.8f, 32.4f, 60.8f, 34.4f, 59.6f) // chin
            .cubicTo(37.0f, 58.2f, 40.2f, 57.6f, 43.0f, 58.6f) // jaw
            .cubicTo(41.4f, 62.0f, 40.4f, 67.0f, 41.6f, 76.0f) // throat and chest
            .lineTo(68f, 76f)
        r.relief(head, t = 9.5f, bevel = 11f) { x, y -> knightDetail(x, y) }
    }

    /** Carving on the head, as extra height in units at object coordinates (x, y). */
    private fun knightDetail(x: Float, y: Float): Float {
        // Back to design coordinates.
        val dx = x + 50f
        val dy = FLOOR_SCREEN - y
        var h = 0f
        // A rounded jowl, the heavy muscle of the cheek, and the groove that frames it.
        h += 1.8f * bump(dx, dy, 45.5f, 49f, 8.5f)
        h -= 0.9f * line(dx, dy, 50.5f, 41.5f, 43.0f, 57.0f, 0.9f)
        // Eye: a socket with the eyeball standing in it.
        h -= 1.6f * bump(dx, dy, 44.2f, 37.6f, 3.6f)
        h += 1.2f * bump(dx, dy, 44.0f, 37.4f, 1.7f)
        // Brow above the eye.
        h += 0.7f * bump(dx, dy, 46f, 34.4f, 3.2f)
        // Nostril and the line of the mouth.
        h -= 1.5f * bump(dx, dy, 29.4f, 52.6f, 1.9f)
        h += 0.6f * bump(dx, dy, 30.6f, 51.4f, 2.6f)
        h -= 0.9f * line(dx, dy, 27.6f, 57.1f, 33.6f, 56.8f, 0.6f)
        // Inside of the ear and the forelock between the ears.
        h -= 0.8f * line(dx, dy, 55.8f, 22.6f, 54.0f, 26.0f, 0.7f)
        h += 0.9f * bump(dx, dy, 51.4f, 28.8f, 2.6f)
        // The mane: locks running down the back of the neck, slanting backward.
        val maneEdge = 57.5f + (dy - 28f) * 0.33f
        if (dy in 27f..72f && dx > maneEdge) {
            val into = ((dx - maneEdge) / 2.5f).coerceIn(0f, 1f)
            val lock = 0.5f - 0.5f * cos(2 * PI * (dy * 0.82f + dx * 0.55f) / 3.6f).toFloat()
            h += into * (0.9f * lock + 0.5f)
            h -= 0.7f * line(dx, dy, maneEdge, dy, maneEdge, dy, 0.8f)
        }
        return h
    }

    private fun bump(x: Float, y: Float, cx: Float, cy: Float, r: Float): Float {
        val d2 = ((x - cx) * (x - cx) + (y - cy) * (y - cy)) / (r * r)
        return if (d2 >= 1f) 0f else (1f - d2) * (1f - d2)
    }

    /** A soft groove profile along the segment (x0, y0) to (x1, y1). */
    private fun line(x: Float, y: Float, x0: Float, y0: Float, x1: Float, y1: Float, width: Float): Float {
        val vx = x1 - x0
        val vy = y1 - y0
        val len2 = vx * vx + vy * vy
        val t = if (len2 < 1e-6f) 0f else (((x - x0) * vx + (y - y0) * vy) / len2).coerceIn(0f, 1f)
        val px = x0 + vx * t - x
        val py = y0 + vy * t - y
        return exp(-(px * px + py * py) / (width * width))
    }
}
