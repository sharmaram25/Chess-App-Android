package app.ivory.chess.ui.board

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.ui.board.sculpt.PieceSet
import app.ivory.chess.ui.board.sculpt.StauntonSet
import java.io.File
import java.util.concurrent.Executors

/**
 * The rendered Ivory set, ready to draw.
 *
 * Each piece type is sculpted once by [StauntonSet] (both colours from one pass), at 256 px for
 * the board and 448 px for large showcase sizes. Smaller sizes are box-filtered down from the
 * 256 px render, so captured-piece tallies stay crisp instead of aliasing. Renders are kept in
 * memory and, once [cacheDir] is set, as PNGs on disk: sculpting happens once per install.
 *
 * With [async] on (the app), a size that is not ready yet never blocks the UI thread: the
 * nearest finished size is drawn meanwhile, the render is queued on a background thread, and
 * [revision] ticks when it lands so anything drawing pieces redraws. With [async] off (tests),
 * renders happen on the spot.
 */
object PieceAtlas {
    /** Bump when the sculpture or its materials change, so cached renders are replaced. */
    private const val VERSION = 1
    private const val BOARD = 256
    private const val SHOWCASE = 448
    private val TYPES = listOf(Piece.PAWN, Piece.KNIGHT, Piece.BISHOP, Piece.ROOK, Piece.QUEEN, Piece.KING)

    @Volatile
    var cacheDir: File? = null

    @Volatile
    var async: Boolean = false

    /** Ticks whenever a render lands. Read it while drawing to redraw when pieces arrive. */
    val revision = mutableIntStateOf(0)

    /** The set drawn when none is named. Observable: changing it redraws every board. */
    var set: PieceSet by mutableStateOf(PieceSet.IVORY)

    private val images = HashMap<Long, ImageBitmap>()
    private val pending = HashSet<Long>()
    private val locks = Array(7) { Any() }
    private val worker by lazy {
        Executors.newSingleThreadExecutor { r -> Thread(r, "piece-sculptor").apply { priority = Thread.NORM_PRIORITY - 1; isDaemon = true } }
    }

    /** Distance from the axis to the edge of each piece's foot, in the 100-unit box. */
    fun footRadius(type: Int): Float = when (type) {
        Piece.PAWN -> 19.5f
        Piece.QUEEN -> 24f
        Piece.KING -> 25f
        else -> 22f
    }

    /**
     * How far to raise each piece, as a fraction of its square, so that it stands in the middle.
     * The set is sculpted on one floor line near the bottom of the box: only the king fills it,
     * and a pawn left there sits at the foot of its square with half of it empty above.
     */
    fun centring(type: Int): Float = when (type) {
        Piece.PAWN -> 0.150f
        Piece.ROOK -> 0.098f
        Piece.KNIGHT -> 0.090f
        Piece.BISHOP -> 0.070f
        Piece.QUEEN -> 0.035f
        else -> 0f
    }

    /**
     * The image to draw [piece] of [set] at about [px] pixels square, or null if nothing is
     * ready yet. While a newly chosen set is being sculpted, another set stands in for it.
     */
    fun image(piece: Int, px: Int, set: PieceSet = this.set): ImageBitmap? {
        val bucket = when {
            px <= 72 -> 64
            px <= 140 -> 128
            px <= 280 -> BOARD
            else -> SHOWCASE
        }
        cached(piece, bucket, set)?.let { return it }
        val type = Piece.type(piece)
        if (!async) return renderNow(piece, type, bucket, set)
        // Small sizes come from the board render in a moment's work.
        if (bucket == 64 || bucket == 128) {
            if (cached(piece, BOARD, set) != null) return renderNow(piece, type, bucket, set)
            queue(type, BOARD, set)
            return standIn(piece, bucket)
        }
        queue(type, bucket, set)
        return cached(piece, BOARD, set) ?: cached(piece, SHOWCASE, set) ?: standIn(piece, bucket)
    }

    /** Any set's render of [piece] near [bucket], to show while the wanted one is made. */
    private fun standIn(piece: Int, bucket: Int): ImageBitmap? {
        for (s in PieceSet.entries) {
            for (b in listOf(bucket, BOARD, SHOWCASE)) cached(piece, b, s)?.let { return it }
        }
        return null
    }

    /** Sculpts (or loads) every piece of [set] ahead of time, board sizes first. */
    fun prewarm(set: PieceSet = this.set) {
        worker.execute { cacheDir?.listFiles()?.filterNot { it.name.startsWith("v${VERSION}_") }?.forEach { it.delete() } }
        for (type in TYPES) queue(type, BOARD, set)
        for (type in TYPES) queue(type, SHOWCASE, set)
    }

    private val outlines = HashMap<Int, FloatArray>()

    /**
     * The piece's visible extent within its image, as fractions (left, top, right, bottom), or
     * null until the board-size render exists. Used to fit a piece snugly into an icon.
     */
    fun outline(piece: Int): FloatArray? {
        synchronized(outlines) { outlines[piece] }?.let { return it }
        // The carving is the same in every set, so any set's render will do.
        val image = PieceSet.entries.firstNotNullOfOrNull { cached(piece, BOARD, it) } ?: return null
        val s = image.width
        val px = IntArray(s * s)
        image.readPixels(px)
        var l = s; var t = s; var r = -1; var b = -1
        for (y in 0 until s) for (x in 0 until s) if ((px[y * s + x] ushr 24) > 24) {
            if (x < l) l = x
            if (x > r) r = x
            if (y < t) t = y
            if (y > b) b = y
        }
        if (r < 0) return null
        val box = floatArrayOf(l / s.toFloat(), t / s.toFloat(), (r + 1) / s.toFloat(), (b + 1) / s.toFloat())
        synchronized(outlines) { outlines[piece] = box }
        return box
    }

    private fun cached(piece: Int, bucket: Int, set: PieceSet): ImageBitmap? = synchronized(images) { images[key(piece, bucket, set)] }

    private fun queue(type: Int, size: Int, set: PieceSet) {
        val k = key(Piece.of(Piece.WHITE, type), size, set)
        synchronized(pending) { if (!pending.add(k)) return }
        worker.execute {
            synchronized(locks[type]) { if (cached(Piece.of(Piece.WHITE, type), size, set) == null) renderType(type, size, set) }
            synchronized(pending) { pending.remove(k) }
            revision.intValue++
        }
    }

    private fun renderNow(piece: Int, type: Int, bucket: Int, set: PieceSet): ImageBitmap {
        synchronized(locks[type]) {
            cached(piece, bucket, set)?.let { return it }
            if (bucket == 64 || bucket == 128) {
                val source = cached(piece, BOARD, set) ?: run { renderType(type, BOARD, set); cached(piece, BOARD, set)!! }
                return downsample(source, bucket).also { synchronized(images) { images[key(piece, bucket, set)] = it } }
            }
            renderType(type, bucket, set)
            return cached(piece, bucket, set)!!
        }
    }

    /** Must hold the type's lock. Loads both colours from disk, or sculpts and stores them. */
    private fun renderType(type: Int, size: Int, set: PieceSet) {
        val white = Piece.of(Piece.WHITE, type)
        val black = Piece.of(Piece.BLACK, type)
        val dir = cacheDir
        val files = dir?.let { listOf(File(it, name(white, size, set)), File(it, name(black, size, set))) }
        if (files != null && files.all { it.isFile }) {
            val loaded = files.map { BitmapFactory.decodeFile(it.absolutePath) }
            if (loaded.all { it != null }) {
                synchronized(images) {
                    images[key(white, size, set)] = loaded[0]!!.asImageBitmap()
                    images[key(black, size, set)] = loaded[1]!!.asImageBitmap()
                }
                return
            }
        }
        val (light, dark) = StauntonSet.render(type, size, set = set)
        val bitmaps = listOf(light, dark).map { Bitmap.createBitmap(it, size, size, Bitmap.Config.ARGB_8888) }
        synchronized(images) {
            images[key(white, size, set)] = bitmaps[0].asImageBitmap()
            images[key(black, size, set)] = bitmaps[1].asImageBitmap()
        }
        if (dir != null && files != null) {
            runCatching {
                dir.mkdirs()
                for ((bitmap, file) in bitmaps.zip(files)) {
                    val tmp = File(dir, file.name + ".tmp")
                    tmp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    tmp.renameTo(file)
                }
            }
        }
    }

    /** Box-filters a square render down to [size] pixels, in premultiplied space. */
    private fun downsample(source: ImageBitmap, size: Int): ImageBitmap {
        val s = source.width
        val src = IntArray(s * s)
        source.readPixels(src)
        val out = IntArray(size * size)
        val f = s / size
        for (y in 0 until size) for (x in 0 until size) {
            var a = 0; var r = 0; var g = 0; var b = 0
            for (sy in 0 until f) for (sx in 0 until f) {
                val p = src[(y * f + sy) * s + x * f + sx]
                val pa = p ushr 24
                a += pa
                r += ((p shr 16) and 0xFF) * pa
                g += ((p shr 8) and 0xFF) * pa
                b += (p and 0xFF) * pa
            }
            if (a == 0) continue
            out[y * size + x] = ((a / (f * f)) shl 24) or ((r / a) shl 16) or ((g / a) shl 8) or (b / a)
        }
        return Bitmap.createBitmap(out, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private fun key(piece: Int, size: Int, set: PieceSet): Long = set.ordinal * 1_000_000L + piece * 10_000L + size

    /** The ivory set keeps the names earlier versions wrote, so its cache survives the update. */
    private fun name(piece: Int, size: Int, set: PieceSet) =
        if (set == PieceSet.IVORY) "v${VERSION}_${piece}_$size.png" else "v${VERSION}_${set.id}_${piece}_$size.png"
}
