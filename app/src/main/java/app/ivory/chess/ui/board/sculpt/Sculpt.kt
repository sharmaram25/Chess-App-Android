package app.ivory.chess.ui.board.sculpt

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * A small renderer for turned and carved chess pieces. Pure Kotlin: it produces ARGB pixels,
 * so it runs (and is tested) off the device.
 *
 * Units: a piece lives in a 100 x 100 box. Object space has X to the right, Y up from the board
 * and Z toward the viewer. The camera looks along -Z, tilted down by [TILT_DEG] so the tops of
 * the foot and collars read as ellipses, like a real set seen from the player's chair.
 */

internal const val TILT_DEG = 16.0

/** Screen row (in units) of the board plane under the piece's axis. */
internal const val FLOOR_SCREEN = 89f

/**
 * Horizontal scale applied on screen. Tournament pieces are weighted and broad-shouldered; a
 * touch of extra width gives them the same presence on a phone-sized square.
 */
const val WIDTH_SCALE = 1.08f

/** A point of a lathe profile: distance from the axis and height above the board. */
internal data class P2(val r: Float, val y: Float)

/**
 * Builds a lathe profile from the foot upward, with Bezier segments flattened finely. Traverse
 * the outside upward and any inner surface downward: the normal is always to the right of the
 * direction of travel, so outer walls face out and inner walls face the axis.
 */
internal class Profile(r: Float, y: Float) {
    val points = arrayListOf(P2(r, y))
    private val last get() = points.last()

    fun lineTo(r: Float, y: Float) = apply { points += P2(r, y) }

    fun quadTo(cr: Float, cy: Float, r: Float, y: Float) = apply {
        val a = last
        val n = segments(a, P2(r, y))
        for (i in 1..n) {
            val t = i / n.toFloat()
            val u = 1 - t
            points += P2(u * u * a.r + 2 * u * t * cr + t * t * r, u * u * a.y + 2 * u * t * cy + t * t * y)
        }
    }

    fun cubicTo(c1r: Float, c1y: Float, c2r: Float, c2y: Float, r: Float, y: Float) = apply {
        val a = last
        val n = segments(a, P2(r, y)) * 2
        for (i in 1..n) {
            val t = i / n.toFloat()
            val u = 1 - t
            val b0 = u * u * u
            val b1 = 3 * u * u * t
            val b2 = 3 * u * t * t
            val b3 = t * t * t
            points += P2(b0 * a.r + b1 * c1r + b2 * c2r + b3 * r, b0 * a.y + b1 * c1y + b2 * c2y + b3 * y)
        }
    }

    /** Continues around a sphere centred on the axis at height [cy], from the current point to its top. */
    fun sphereTo(cy: Float, radius: Float) = apply {
        val a = last
        val start = kotlin.math.atan2((a.y - cy).toDouble(), a.r.toDouble())
        val n = 48
        for (i in 1..n) {
            val ang = start + (PI / 2 - start) * i / n
            points += P2((radius * cos(ang)).toFloat().coerceAtLeast(0f), (cy + radius * sin(ang)).toFloat())
        }
    }

    private fun segments(a: P2, b: P2): Int = max(6, (kotlin.math.hypot((b.r - a.r).toDouble(), (b.y - a.y).toDouble()) * 3).toInt())
}

/** A 2D outline in object space (X right, Y up), built from design coordinates in the 100-box. */
internal class Outline {
    val polygons = ArrayList<MutableList<P2>>()
    private var current: MutableList<P2>? = null
    private var lx = 0f
    private var ly = 0f

    /** Design coordinates: x across the box, y down from its top; the board plane is y = 89. */
    private fun obj(x: Float, y: Float) = P2(x - 50f, FLOOR_SCREEN - y)

    fun moveTo(x: Float, y: Float) = apply {
        current = arrayListOf(obj(x, y)).also { polygons += it }
        lx = x; ly = y
    }

    fun lineTo(x: Float, y: Float) = apply {
        current!! += obj(x, y)
        lx = x; ly = y
    }

    fun cubicTo(c1x: Float, c1y: Float, c2x: Float, c2y: Float, x: Float, y: Float) = apply {
        val n = 24
        for (i in 1..n) {
            val t = i / n.toFloat()
            val u = 1 - t
            val px = u * u * u * lx + 3 * u * u * t * c1x + 3 * u * t * t * c2x + t * t * t * x
            val py = u * u * u * ly + 3 * u * u * t * c1y + 3 * u * t * t * c2y + t * t * t * y
            current!! += obj(px, py)
        }
        lx = x; ly = y
    }

    /** Object-space polygon, for shapes designed directly in X/Y. */
    fun polygon(vararg xy: Float) = apply {
        polygons += MutableList(xy.size / 2) { P2(xy[it * 2], xy[it * 2 + 1]) }
    }
}

/** Optional change to a lathe surface point: tilt its normal and mark it as hollow. */
internal fun interface SurfaceMod {
    /** Returns the cavity amount (0 = plain surface, 1 = deep in a cut) and may rewrite [n]. */
    fun apply(x: Float, y: Float, z: Float, n: FloatArray): Float
}

/** A material: albedo (sRGB), lacquer and how light wraps into it. */
internal class Material(
    val albedo: Int,
    val grain: Float,
    val wrap: Float,
    val broadSpec: Float,
    val broadShine: Float,
    val sharpSpec: Float,
    val sharpShine: Float,
    val rim: Float,
    val edge: Float,
    val warmShadow: Boolean,
)

internal object Materials {
    /** Polished ivory: warm, softly translucent, a satin lacquer. */
    val Ivory = Material(
        albedo = 0xF2DFBC, grain = 0.04f, wrap = 0.3f,
        broadSpec = 0.08f, broadShine = 12f, sharpSpec = 0.32f, sharpShine = 70f,
        rim = 0.22f, edge = 0.62f, warmShadow = true,
    )

    /** Ebony: nearly black wood with a deep, glossy finish and a hint of brown in the grain. */
    val Ebony = Material(
        albedo = 0x2A2522, grain = 0.28f, wrap = 0.12f,
        broadSpec = 0.10f, broadShine = 14f, sharpSpec = 0.6f, sharpShine = 95f,
        rim = 0.55f, edge = 1f, warmShadow = false,
    )

    /** Boxwood: the pale, close-grained wood of tournament sets, honey-yellow under satin wax. */
    val Boxwood = Material(
        albedo = 0xE3C189, grain = 0.15f, wrap = 0.2f,
        broadSpec = 0.07f, broadShine = 10f, sharpSpec = 0.26f, sharpShine = 55f,
        rim = 0.24f, edge = 0.66f, warmShadow = true,
    )

    /** Rosewood: deep red-brown with an open figure and a hand-rubbed oil finish. */
    val Rosewood = Material(
        albedo = 0x5E2C1D, grain = 0.34f, wrap = 0.14f,
        broadSpec = 0.09f, broadShine = 12f, sharpSpec = 0.48f, sharpShine = 80f,
        rim = 0.48f, edge = 1f, warmShadow = true,
    )

    /** Alabaster: cool white stone, light sinking a little way in, polished to a soft gleam. */
    val Alabaster = Material(
        albedo = 0xEEEBE4, grain = 0.03f, wrap = 0.42f,
        broadSpec = 0.11f, broadShine = 16f, sharpSpec = 0.4f, sharpShine = 110f,
        rim = 0.2f, edge = 0.6f, warmShadow = false,
    )

    /** Onyx: black stone, glassy where the light catches it. */
    val Onyx = Material(
        albedo = 0x1D2123, grain = 0.05f, wrap = 0.1f,
        broadSpec = 0.13f, broadShine = 18f, sharpSpec = 0.78f, sharpShine = 140f,
        rim = 0.6f, edge = 1f, warmShadow = false,
    )
}

/**
 * Renders one piece. [size] is the output edge in pixels; geometry is sampled at [ss] times that
 * and filtered down, which antialiases edges and fine carving alike.
 */
internal class SculptRenderer(val size: Int, private val ss: Int = 3) {
    private val n = size * ss
    private val scale = n / 100f
    private val cosT = cos(TILT_DEG * PI / 180).toFloat()
    private val sinT = sin(TILT_DEG * PI / 180).toFloat()

    private val depth = FloatArray(n * n) { EMPTY }
    private val nx = FloatArray(n * n)
    private val ny = FloatArray(n * n)
    private val nz = FloatArray(n * n)
    private val gu = FloatArray(n * n)
    private val gv = FloatArray(n * n)
    private val cav = FloatArray(n * n)
    private val oy = FloatArray(n * n)

    // ------------------------------------------------------------------------------------------
    // Geometry
    // ------------------------------------------------------------------------------------------

    private fun splat(x: Float, y: Float, z: Float, onx: Float, ony: Float, onz: Float, u: Float, v: Float, cavity: Float) {
        val vnz = onz * cosT + ony * sinT
        if (vnz <= 0f) return
        val vy = y * cosT - z * sinT
        val px = ((x * WIDTH_SCALE + 50f) * scale).toInt()
        val py = ((FLOOR_SCREEN - vy) * scale).toInt()
        if (px < 0 || py < 0 || px >= n || py >= n) return
        val i = py * n + px
        val d = z * cosT + y * sinT
        if (d <= depth[i]) return
        depth[i] = d
        nx[i] = onx
        ny[i] = ony * cosT - onz * sinT
        nz[i] = vnz
        gu[i] = u
        gv[i] = v
        cav[i] = cavity
        oy[i] = y
    }

    /**
     * Turns [profile] about the vertical axis. Normals are smoothed along the profile except at
     * creases sharper than ~55 degrees. [cut] removes surface (crenels, coronet points);
     * [mod] carves into it (the bishop's cleft).
     */
    fun lathe(profile: Profile, cut: ((x: Float, y: Float, z: Float) -> Boolean)? = null, mod: SurfaceMod? = null) {
        val pts = profile.points
        val segN = Array(pts.size - 1) { i ->
            val dr = pts[i + 1].r - pts[i].r
            val dy = pts[i + 1].y - pts[i].y
            val len = sqrt(dr * dr + dy * dy).coerceAtLeast(1e-6f)
            floatArrayOf(dy / len, -dr / len, len)
        }
        // Vertex normals: averaged across gentle joints, kept apart at creases.
        fun vertexNormal(seg: Int, atEnd: Boolean): FloatArray {
            val a = segN[seg]
            val j = if (atEnd) seg + 1 else seg - 1
            if (j < 0 || j >= segN.size) return a
            val b = segN[j]
            if (a[0] * b[0] + a[1] * b[1] < 0.57f) return a
            val r = a[0] + b[0]
            val y = a[1] + b[1]
            val l = sqrt(r * r + y * y).coerceAtLeast(1e-6f)
            return floatArrayOf(r / l, y / l)
        }
        val step = 0.42f / scale
        val nrm = FloatArray(3)
        for (s in segN.indices) {
            val a = pts[s]
            val b = pts[s + 1]
            val len = segN[s][2]
            if (len < 1e-5f) continue
            val n0 = vertexNormal(s, atEnd = false)
            val n1 = vertexNormal(s, atEnd = true)
            val steps = ceil(len / step).toInt().coerceAtLeast(1)
            for (k in 0 until steps) {
                val t = (k + 0.5f) / steps
                val r = a.r + (b.r - a.r) * t
                val y = a.y + (b.y - a.y) * t
                var n2r = n0[0] + (n1[0] - n0[0]) * t
                var n2y = n0[1] + (n1[1] - n0[1]) * t
                val l = sqrt(n2r * n2r + n2y * n2y).coerceAtLeast(1e-6f)
                n2r /= l
                n2y /= l
                if (r < 1e-3f) {
                    splat(0f, y, 0f, 0f, n2y.coerceAtLeast(0f), 0f, 0f, y, 0f)
                    continue
                }
                val count = max(24, ceil(2 * PI * r * scale / 0.42).toInt())
                val dphi = 2 * PI / count
                val cd = cos(dphi)
                val sd = sin(dphi)
                var c = 1.0
                var sn = 0.0
                for (q in 0 until count) {
                    val sp = sn.toFloat()
                    val cp = c.toFloat()
                    val next = c * cd - sn * sd
                    sn = sn * cd + c * sd
                    c = next
                    val onz = n2r * cp
                    if (onz * cosT + n2y * sinT <= 0f) continue
                    val x = r * sp
                    val z = r * cp
                    if (cut != null && cut(x, y, z)) continue
                    nrm[0] = n2r * sp
                    nrm[1] = n2y
                    nrm[2] = onz
                    val cavity = mod?.apply(x, y, z, nrm) ?: 0f
                    val angle = kotlin.math.atan2(sp, cp)
                    splat(x, y, z, nrm[0], nrm[1], nrm[2], angle * 6f, y, cavity)
                }
            }
        }
    }

    /** A flat annular patch facing up, e.g. the floor of a crenel. [keep] chooses where. */
    fun ledge(y: Float, r0: Float, r1: Float, keep: (x: Float, z: Float) -> Boolean) {
        val step = 0.42f / scale
        var r = r0
        while (r <= r1) {
            val count = max(24, ceil(2 * PI * r * scale / 0.42).toInt())
            for (q in 0 until count) {
                val phi = 2 * PI * q / count
                val x = (r * sin(phi)).toFloat()
                val z = (r * cos(phi)).toFloat()
                if (keep(x, z)) splat(x, y, z, 0f, 1f, 0f, (phi * 6).toFloat(), y, 0.12f)
            }
            r += step
        }
    }

    /**
     * A carved relief: [outline] filled, given rounded volume from an exact distance transform
     * (thickness [t], edge radius [bevel]) and then shaped by [detail] (extra height in units).
     * Only the front face exists; it sits centred on the piece's axis.
     */
    fun relief(outline: Outline, t: Float, bevel: Float, detail: ((x: Float, y: Float) -> Float)? = null) {
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        for (poly in outline.polygons) for (p in poly) {
            minX = min(minX, p.r); maxX = max(maxX, p.r)
            minY = min(minY, p.y); maxY = max(maxY, p.y)
        }
        val h = 0.6f / scale
        minX -= 2 * h; minY -= 2 * h; maxX += 2 * h; maxY += 2 * h
        val w = ceil((maxX - minX) / h).toInt() + 1
        val rows = ceil((maxY - minY) / h).toInt() + 1
        val inside = BooleanArray(w * rows)
        // Even-odd scanline fill.
        val xs = ArrayList<Float>()
        for (j in 0 until rows) {
            val y = minY + j * h
            xs.clear()
            for (poly in outline.polygons) {
                for (e in poly.indices) {
                    val a = poly[e]
                    val b = poly[(e + 1) % poly.size]
                    if ((a.y <= y && b.y > y) || (b.y <= y && a.y > y)) {
                        xs += a.r + (y - a.y) / (b.y - a.y) * (b.r - a.r)
                    }
                }
            }
            xs.sort()
            var k = 0
            while (k + 1 < xs.size) {
                val i0 = ceil((xs[k] - minX) / h).toInt().coerceAtLeast(0)
                val i1 = floor((xs[k + 1] - minX) / h).toInt().coerceAtMost(w - 1)
                for (i in i0..i1) inside[j * w + i] = true
                k += 2
            }
        }
        val dist = distanceTransform(inside, w, rows)
        val z = FloatArray(w * rows)
        for (j in 0 until rows) for (i in 0 until w) {
            val idx = j * w + i
            if (!inside[idx]) continue
            val s = (sqrt(dist[idx]) * h / bevel).coerceIn(0f, 1f)
            var v = t * sqrt(1f - (1f - s) * (1f - s))
            if (detail != null) v += detail(minX + i * h, minY + j * h) * s.coerceAtMost(1f)
            z[idx] = v.coerceAtLeast(0f)
        }
        for (j in 1 until rows - 1) for (i in 1 until w - 1) {
            val idx = j * w + i
            if (!inside[idx]) continue
            val dzdx = (z[idx + 1] - z[idx - 1]) / (2 * h)
            val dzdy = (z[idx + w] - z[idx - w]) / (2 * h)
            val l = sqrt(dzdx * dzdx + dzdy * dzdy + 1f)
            val x = minX + i * h
            val y = minY + j * h
            splat(x, y, z[idx], -dzdx / l, -dzdy / l, 1f / l, x * 1.2f, y, 0f)
        }
    }

    /**
     * Squared Euclidean distance (in cells) from every inside cell to the nearest outside cell:
     * Felzenszwalb and Huttenlocher's lower envelope of parabolas, one axis at a time.
     */
    private fun distanceTransform(inside: BooleanArray, w: Int, h: Int): FloatArray {
        val inf = 1e20
        val f = DoubleArray(w * h) { if (inside[it]) inf else 0.0 }
        val len = max(w, h)
        val src = DoubleArray(len)
        val dst = DoubleArray(len)
        val v = IntArray(len)
        val z = DoubleArray(len + 1)
        fun envelope(count: Int) {
            var k = 0
            v[0] = 0
            z[0] = -inf
            z[1] = inf
            for (q in 1 until count) {
                var s = ((src[q] + q * q) - (src[v[k]] + v[k] * v[k])) / (2.0 * q - 2.0 * v[k])
                while (s <= z[k]) {
                    k--
                    s = ((src[q] + q * q) - (src[v[k]] + v[k] * v[k])) / (2.0 * q - 2.0 * v[k])
                }
                k++
                v[k] = q
                z[k] = s
                z[k + 1] = inf
            }
            k = 0
            for (q in 0 until count) {
                while (z[k + 1] < q) k++
                val p = v[k]
                dst[q] = (q - p).toDouble() * (q - p) + src[p]
            }
        }
        for (x in 0 until w) {
            for (y in 0 until h) src[y] = f[y * w + x]
            envelope(h)
            for (y in 0 until h) f[y * w + x] = dst[y]
        }
        for (y in 0 until h) {
            for (x in 0 until w) src[x] = f[y * w + x]
            envelope(w)
            for (x in 0 until w) f[y * w + x] = dst[x]
        }
        return FloatArray(w * h) { f[it].toFloat() }
    }

    // ------------------------------------------------------------------------------------------
    // Shading
    // ------------------------------------------------------------------------------------------

    /** Lights the sampled surface in [m] and filters it down to [size] x [size] ARGB pixels. */
    fun shade(m: Material): IntArray {
        fillPinholes()
        val ao = occlusion()
        val albedo = floatArrayOf(lin((m.albedo shr 16) and 0xFF), lin((m.albedo shr 8) and 0xFF), lin(m.albedo and 0xFF))
        val key = norm(-0.52f, 0.64f, 0.58f)
        val fill = norm(0.78f, 0.05f, 0.62f)
        val rim = norm(0.7f, 0.32f, -0.64f)
        val half = norm(key[0], key[1], key[2] + 1f)
        val col = FloatArray(n * n * 3)
        val covered = BooleanArray(n * n)
        val sky = if (m.warmShadow) floatArrayOf(0.40f, 0.39f, 0.38f) else floatArrayOf(0.40f, 0.42f, 0.47f)
        val ground = if (m.warmShadow) floatArrayOf(0.25f, 0.19f, 0.14f) else floatArrayOf(0.17f, 0.15f, 0.14f)
        val keyC = floatArrayOf(1.0f, 0.95f, 0.88f)
        val fillC = floatArrayOf(0.78f, 0.85f, 1.0f)
        val specC = floatArrayOf(1f, 0.97f, 0.92f)
        val wrap = m.wrap
        for (i in 0 until n * n) {
            if (depth[i] == EMPTY) continue
            covered[i] = true
            val x = nx[i]; val y = ny[i]; val z = nz[i]
            val dKey = ((x * key[0] + y * key[1] + z * key[2] + wrap) / (1f + wrap)).coerceAtLeast(0f)
            val dFill = ((x * fill[0] + y * fill[1] + z * fill[2] + wrap) / (1f + wrap)).coerceAtLeast(0f)
            val dRim = (x * rim[0] + y * rim[1] + z * rim[2]).coerceAtLeast(0f)
            val edge = (1f - z).coerceIn(0f, 1f).pow(2.2f)
            // Hemisphere ambient: cool sky above, warm bounce from the board below.
            val up = 0.5f + 0.5f * y
            val hollow = 1f - 0.72f * cav[i]
            val occl = ao[i] * hollow * (0.78f + 0.22f * smooth(0f, 2.6f, oy[i]))
            val g = 1f + m.grain * (grain(gu[i], gv[i]) - 0.5f)
            val rimLight = (dRim * m.rim + edge * m.rim * 0.35f) * occl * hollow
            // Lacquer: a broad sheen and a tight highlight from the key light.
            val nh = (x * half[0] + y * half[1] + z * half[2]).coerceAtLeast(0f)
            val spec = (m.broadSpec * nh.pow(m.broadShine) + m.sharpSpec * nh.pow(m.sharpShine)) * hollow * (0.4f + 0.6f * ao[i])
            val direct = 0.35f + 0.65f * occl
            for (c in 0 until 3) {
                val amb = ground[c] + (sky[c] - ground[c]) * up
                val light = amb * occl + (dKey * 1.2f * keyC[c] + dFill * 0.28f * fillC[c]) * direct
                col[i * 3 + c] = albedo[c] * g * light + rimLight + spec * specC[c]
            }
        }
        // Darken the outermost rim a touch so a pale piece keeps its edge on a pale square.
        if (m.edge < 1f) {
            val r = ss
            for (py in 0 until n) for (px in 0 until n) {
                val i = py * n + px
                if (!covered[i]) continue
                var open = false
                loop@ for (dy in -r..r step r) for (dx in -r..r step r) {
                    val qx = px + dx
                    val qy = py + dy
                    if (qx < 0 || qy < 0 || qx >= n || qy >= n || !covered[qy * n + qx]) {
                        open = true
                        break@loop
                    }
                }
                if (open) for (c in 0 until 3) col[i * 3 + c] *= m.edge
            }
        }
        // Box filter down to the output size.
        val out = IntArray(size * size)
        val area = (ss * ss).toFloat()
        for (oyy in 0 until size) for (oxx in 0 until size) {
            var r = 0f; var g = 0f; var b = 0f; var a = 0
            for (sy in 0 until ss) for (sx in 0 until ss) {
                val i = (oyy * ss + sy) * n + (oxx * ss + sx)
                if (!covered[i]) continue
                a++
                r += tone(col[i * 3]); g += tone(col[i * 3 + 1]); b += tone(col[i * 3 + 2])
            }
            if (a == 0) continue
            val alpha = a / area
            out[oyy * size + oxx] = ((alpha * 255 + 0.5f).toInt() shl 24) or
                (srgb(r / a) shl 16) or (srgb(g / a) shl 8) or srgb(b / a)
        }
        return out
    }

    /** Fills isolated sampling gaps from their neighbours. */
    private fun fillPinholes() {
        for (py in 1 until n - 1) for (px in 1 until n - 1) {
            val i = py * n + px
            if (depth[i] != EMPTY) continue
            var count = 0
            var best = -1
            for (j in intArrayOf(i - 1, i + 1, i - n, i + n)) if (depth[j] != EMPTY) {
                count++
                if (best < 0 || depth[j] > depth[best]) best = j
            }
            if (count >= 3) {
                depth[i] = depth[best]; nx[i] = nx[best]; ny[i] = ny[best]; nz[i] = nz[best]
                gu[i] = gu[best]; gv[i] = gv[best]; cav[i] = cav[best]; oy[i] = oy[best]
            }
        }
    }

    /** Screen-space ambient occlusion: a surface lower than its surroundings sits in a crease. */
    private fun occlusion(): FloatArray {
        val radius = (1.6f * scale).toInt().coerceAtLeast(2)
        val sum = FloatArray(n * n)
        val cnt = FloatArray(n * n)
        val tmpS = FloatArray(n * n)
        val tmpC = FloatArray(n * n)
        // Separable box blur of depth over covered samples.
        for (y in 0 until n) {
            var s = 0f; var c = 0f
            for (x in -radius until n + radius) {
                val add = x + radius
                if (add in 0 until n) { val i = y * n + add; if (depth[i] != EMPTY) { s += depth[i]; c++ } }
                val rem = x - radius - 1
                if (rem in 0 until n) { val i = y * n + rem; if (depth[i] != EMPTY) { s -= depth[i]; c-- } }
                if (x in 0 until n) { tmpS[y * n + x] = s; tmpC[y * n + x] = c }
            }
        }
        for (x in 0 until n) {
            var s = 0f; var c = 0f
            for (y in -radius until n + radius) {
                val add = y + radius
                if (add in 0 until n) { s += tmpS[add * n + x]; c += tmpC[add * n + x] }
                val rem = y - radius - 1
                if (rem in 0 until n) { s -= tmpS[rem * n + x]; c -= tmpC[rem * n + x] }
                if (y in 0 until n) { sum[y * n + x] = s; cnt[y * n + x] = c }
            }
        }
        return FloatArray(n * n) { i ->
            if (depth[i] == EMPTY || cnt[i] <= 0f) 1f
            else (1f - 0.11f * (sum[i] / cnt[i] - depth[i]).coerceAtLeast(0f)).coerceIn(0.45f, 1f)
        }
    }

    private fun grain(u: Float, v: Float): Float {
        // Long streaks along the piece's axis, as in turned wood and ivory.
        return 0.6f * valueNoise(u * 1.7f, v * 0.12f) + 0.4f * valueNoise(u * 5.1f + 13f, v * 0.4f + 7f)
    }

    private fun valueNoise(x: Float, y: Float): Float {
        val xi = floor(x).toInt(); val yi = floor(y).toInt()
        val fx = x - xi; val fy = y - yi
        val sx = fx * fx * (3 - 2 * fx); val sy = fy * fy * (3 - 2 * fy)
        fun h(a: Int, b: Int): Float {
            var k = a * 374761393 + b * 668265263
            k = (k xor (k ushr 13)) * 1274126177
            return ((k xor (k ushr 16)) and 0xFFFF) / 65535f
        }
        val top = h(xi, yi) + (h(xi + 1, yi) - h(xi, yi)) * sx
        val bottom = h(xi, yi + 1) + (h(xi + 1, yi + 1) - h(xi, yi + 1)) * sx
        return top + (bottom - top) * sy
    }

    private fun smooth(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    private fun norm(x: Float, y: Float, z: Float): FloatArray {
        val l = sqrt(x * x + y * y + z * z)
        return floatArrayOf(x / l, y / l, z / l)
    }

    private fun lin(c: Int): Float = (c / 255f).pow(2.2f)

    /** A gentle filmic shoulder so highlights roll off instead of clipping. */
    private fun tone(v: Float): Float = 1f - exp(-1.18f * v)

    private fun srgb(v: Float): Int = (v.coerceIn(0f, 1f).pow(1f / 2.2f) * 255f + 0.5f).toInt().coerceIn(0, 255)

    private companion object {
        const val EMPTY = -1e9f
    }
}
