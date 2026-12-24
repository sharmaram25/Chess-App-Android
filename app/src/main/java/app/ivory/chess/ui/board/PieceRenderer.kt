package app.ivory.chess.ui.board

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.ivory.chess.domain.engine.Piece
import app.ivory.chess.ui.board.sculpt.PieceSet
import kotlin.math.roundToInt

/**
 * Draws [piece] filling [extent] (centred in it when not square).
 * @param lift 0 = resting on the board, 1 = fully picked up (the shadow drops away and softens).
 * @param shadow whether to draw the contact shadow (off for tiny HUD glyphs).
 * @param fit crop to the piece's own outline and fill [extent] with it, for icons; otherwise the
 *   piece keeps its true height, a pawn well below a king.
 * @param centred stand in the middle of the square, as on a board; otherwise on the common floor
 *   line, for pieces shown side by side or on a ground of their own.
 */
internal fun DrawScope.drawPiece(
    piece: Int,
    lift: Float = 0f,
    shadow: Boolean = true,
    alpha: Float = 1f,
    extent: Size = size,
    fit: Boolean = false,
    set: PieceSet = PieceAtlas.set,
    /** How far below the piece its shadow falls, in pixels, while the piece is carried. */
    groundOffset: Float = 0f,
    centred: Boolean = true,
) {
    if (fit) {
        drawFitted(piece, alpha, extent, set)
        return
    }
    val s = extent.minDimension
    if (s < 1f) return
    val dx = (extent.width - s) / 2f
    val dy = (extent.height - s) / 2f - if (centred) PieceAtlas.centring(Piece.type(piece)) * s else 0f
    // Reading the revision makes this draw again when a newly sculpted piece arrives.
    PieceAtlas.revision.intValue
    val px = s.roundToInt()
    val image = PieceAtlas.image(piece, px, set) ?: return
    if (shadow) drawContactShadow(Piece.type(piece), lift, alpha, dx, dy + groundOffset, s)
    drawImage(
        image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset(dx.roundToInt(), dy.roundToInt()),
        dstSize = IntSize(px, px),
        alpha = alpha,
        filterQuality = FilterQuality.High,
    )
}

/** The piece cropped to its outline, scaled to fill most of [extent] and centred in it. */
private fun DrawScope.drawFitted(piece: Int, alpha: Float, extent: Size, set: PieceSet) {
    PieceAtlas.revision.intValue
    val box = PieceAtlas.outline(piece)
    val image = PieceAtlas.image(piece, (extent.minDimension * 1.6f).roundToInt(), set) ?: return
    if (box == null) {
        drawImage(image, dstSize = IntSize(extent.width.roundToInt(), extent.height.roundToInt()), alpha = alpha, filterQuality = FilterQuality.High)
        return
    }
    val w = image.width
    val src = IntOffset((box[0] * w).roundToInt(), (box[1] * w).roundToInt())
    val srcSize = IntSize(((box[2] - box[0]) * w).roundToInt().coerceAtLeast(1), ((box[3] - box[1]) * w).roundToInt().coerceAtLeast(1))
    val scale = minOf(extent.width * 0.9f / srcSize.width, extent.height * 0.9f / srcSize.height)
    val dw = srcSize.width * scale
    val dh = srcSize.height * scale
    drawImage(
        image,
        srcOffset = src,
        srcSize = srcSize,
        dstOffset = IntOffset(((extent.width - dw) / 2f).roundToInt(), ((extent.height - dh) / 2f).roundToInt()),
        dstSize = IntSize(dw.roundToInt(), dh.roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.High,
    )
}

/**
 * A soft shadow pooled under the foot, sized to the piece and falling down and to the right,
 * away from the key light. As the piece lifts it spreads, drifts and fades.
 */
private fun DrawScope.drawContactShadow(type: Int, lift: Float, alpha: Float, dx: Float, dy: Float, s: Float) {
    val unit = s / 100f
    val foot = PieceAtlas.footRadius(type)
    val spread = 1f + lift * 0.4f
    val radius = (foot * app.ivory.chess.ui.board.sculpt.WIDTH_SCALE + 3.5f) * spread * unit
    val strength = (0.46f - lift * 0.26f) * alpha
    val center = Offset(dx + (50f + 1.5f + lift * 4f) * unit, dy + (91.5f + lift * 6f) * unit)
    scale(1f, 0.32f, pivot = center) {
        drawCircle(
            Brush.radialGradient(
                0f to Color.Black.copy(alpha = strength),
                0.55f to Color.Black.copy(alpha = strength * 0.5f),
                1f to Color.Transparent,
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}

/** A flat silhouette of [piece] in [color], used for captured-piece tallies. */
internal fun DrawScope.drawPieceSilhouette(piece: Int, color: Color) {
    val s = size.minDimension
    val px = s.roundToInt()
    if (px < 1) return
    PieceAtlas.revision.intValue
    val image = PieceAtlas.image(piece, px) ?: return
    translate((size.width - s) / 2f, (size.height - s) / 2f) {
        drawImage(
            image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstSize = IntSize(px, px),
            colorFilter = ColorFilter.tint(color, BlendMode.SrcIn),
            filterQuality = FilterQuality.High,
        )
    }
}

@Composable
fun PieceSilhouette(piece: Int, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawPieceSilhouette(piece, color) }
}

/** A standalone piece glyph, e.g. for pickers and cards; [fit] fills the space, for icons. */
@Composable
fun PieceGlyph(
    piece: Int,
    modifier: Modifier = Modifier,
    shadow: Boolean = false,
    alpha: Float = 1f,
    fit: Boolean = false,
    /** A set to draw in; null follows the player's choice. */
    set: PieceSet? = null,
    /** Stand in the middle of the space, as on a square, instead of on the common floor line. */
    centred: Boolean = false,
) {
    Canvas(modifier) { drawPiece(piece, shadow = shadow, alpha = alpha, fit = fit, set = set ?: PieceAtlas.set, centred = centred) }
}
