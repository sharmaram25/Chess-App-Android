package app.ivory.chess.ui.board

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.ivory.chess.domain.engine.Piece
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

    /** The image to draw [piece] at about [px] pixels square, or null if nothing is ready yet. */
    fun image(piece: Int, px: Int): ImageBitmap? {
        val bucket = when {
            px <= 72 -> 64
            px <= 140 -> 128
            px <= 280 -> BOARD
            else -> SHOWCASE
        }
        cached(piece, bucket)?.let { return it }
        val type = Piece.type(piece)
        if (!async) return renderNow(piece, type, bucket)
        // Small sizes come from the board render in a moment's work.
        if (bucket == 64 || bucket == 128) {
            if (cached(piece, BOARD) != null) return renderNow(piece, type, bucket)
            queue(type, BOARD)
            return null
        }
        queue(type, bucket)
        return cached(piece, BOARD) ?: cached(piece, SHOWCASE)
    }

    /** Sculpts (or loads) every piece ahead of time, board sizes first. */
    fun prewarm() {
        worker.execute { cacheDir?.listFiles()?.filterNot { it.name.startsWith("v${VERSION}_") }?.forEach { it.delete() } }
        for (type in TYPES) queue(type, BOARD)
        for (type in TYPES) queue(type, SHOWCASE)
    }

    private val outlines = HashMap<Int, FloatArray>()

    /**
     * The piece's visible extent within its image, as fractions (left, top, right, bottom), or
     * null until the board-size render exists. Used to fit a piece snugly into an icon.
     */
    fun outline(piece: Int): FloatArray? {
        synchronized(outlines) { outlines[piece] }?.let { return it }
        val image = cached(piece, BOARD) ?: return null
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

    private fun cached(piece: Int, bucket: Int): ImageBitmap? = synchronized(images) { images[key(piece, bucket)] }

    private fun queue(type: Int, size: Int) {
        val k = key(Piece.of(Piece.WHITE, type), size)
        synchronized(pending) { if (!pending.add(k)) return }
        worker.execute {
            synchronized(locks[type]) { if (cached(Piece.of(Piece.WHITE, type), size) == null) renderType(type, size) }
            synchronized(pending) { pending.remove(k) }
            revision.intValue++
        }
    }

    private fun renderNow(piece: Int, type: Int, bucket: Int): ImageBitmap {
        synchronized(locks[type]) {
            cached(piece, bucket)?.let { return it }
            if (bucket == 64 || bucket == 128) {
                val source = cached(piece, BOARD) ?: run { renderType(type, BOARD); cached(piece, BOARD)!! }
                return downsample(source, bucket).also { synchronized(images) { images[key(piece, bucket)] = it } }
            }
            renderType(type, bucket)
            return cached(piece, bucket)!!
        }
    }

    /** Must hold the type's lock. Loads both colours from disk, or sculpts and stores them. */
    private fun renderType(type: Int, size: Int) {
        val white = Piece.of(Piece.WHITE, type)
        val black = Piece.of(Piece.BLACK, type)
        val dir = cacheDir
        val files = dir?.let { listOf(File(it, name(white, size)), File(it, name(black, size))) }
        if (files != null && files.all { it.isFile }) {
            val loaded = files.map { BitmapFactory.decodeFile(it.absolutePath) }
            if (loaded.all { it != null }) {
                synchronized(images) {
                    images[key(white, size)] = loaded[0]!!.asImageBitmap()
                    images[key(black, size)] = loaded[1]!!.asImageBitmap()
                }
                return
            }
        }
        val (ivory, ebony) = StauntonSet.render(type, size)
        val bitmaps = listOf(ivory, ebony).map { Bitmap.createBitmap(it, size, size, Bitmap.Config.ARGB_8888) }
        synchronized(images) {
            images[key(white, size)] = bitmaps[0].asImageBitmap()
            images[key(black, size)] = bitmaps[1].asImageBitmap()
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

    private fun key(piece: Int, size: Int): Long = piece * 10_000L + size

    private fun name(piece: Int, size: Int) = "v${VERSION}_${piece}_$size.png"
}
