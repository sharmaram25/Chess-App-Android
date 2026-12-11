package app.ivory.chess.ui.board

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import app.ivory.chess.domain.engine.Piece

/** Material for one side's pieces. */
internal class PieceMaterial(
    val top: Color,
    val bottom: Color,
    val shade: Color,
    val outline: Color,
    val rim: Color,
    val specular: Color,
    val detail: Color,
) {
    val bodyBrush = Brush.verticalGradient(listOf(top, bottom), startY = 4f, endY = 92f)
}

internal object PieceMaterials {
    val White = PieceMaterial(
        top = Color(0xFFFFFDF7),
        bottom = Color(0xFFD5C7AC),
        shade = Color(0x5C6A5434),
        outline = Color(0xE62B261E),
        rim = Color(0x00FFFFFF),
        specular = Color(0xCCFFFFFF),
        detail = Color(0xFF3A3226),
    )
    val Black = PieceMaterial(
        top = Color(0xFF5B616D),
        bottom = Color(0xFF14161B),
        shade = Color(0x80000000),
        outline = Color(0xFF060709),
        rim = Color(0x33FFFFFF),
        specular = Color(0x8CFFFFFF),
        detail = Color(0xE6D4D8E0),
    )

    fun of(color: Int) = if (color == Piece.WHITE) White else Black
}

private val OutlineStroke = Stroke(width = 2.3f, join = StrokeJoin.Round, cap = StrokeCap.Round)
private val RimStroke = Stroke(width = 0.8f, join = StrokeJoin.Round)

/**
 * Draws [piece] filling the current draw area.
 * @param lift 0 = resting on the board, 1 = fully picked up (shadow drops and softens).
 * @param shadow whether to draw the contact shadow (off for tiny HUD glyphs).
 */
internal fun DrawScope.drawPiece(
    piece: Int,
    lift: Float = 0f,
    shadow: Boolean = true,
    alpha: Float = 1f,
    extent: androidx.compose.ui.geometry.Size = size,
) {
    val art = PieceArt.of(Piece.type(piece))
    val material = PieceMaterials.of(Piece.color(piece))
    val unit = extent.minDimension / 100f
    val dx = (extent.width - extent.minDimension) / 2f
    val dy = (extent.height - extent.minDimension) / 2f

    withTransform({
        translate(dx, dy)
        scale(unit, unit, pivot = Offset.Zero)
    }) {
        if (shadow) drawContactShadow(lift, alpha)
        for (part in art.parts) {
            val b = part.bounds
            drawPath(part.path, material.bodyBrush, alpha = alpha)
            // Cylindrical shading: light wraps from the upper left, falls off to the right.
            drawPath(
                part.path,
                Brush.horizontalGradient(
                    0f to Color.White.copy(alpha = 0.20f),
                    0.32f to Color.Transparent,
                    0.62f to Color.Transparent,
                    1f to material.shade,
                    startX = b.left,
                    endX = b.right,
                ),
                alpha = alpha,
            )
            if (part.sphere) {
                drawPath(
                    part.path,
                    Brush.radialGradient(
                        listOf(material.specular, Color.Transparent),
                        center = Offset(b.left + b.width * 0.36f, b.top + b.height * 0.30f),
                        radius = b.maxDimension * 0.55f,
                    ),
                    alpha = alpha,
                )
            }
            drawPath(part.path, material.outline, style = OutlineStroke, alpha = alpha)
            if (material.rim.alpha > 0f) drawPath(part.path, material.rim, style = RimStroke, alpha = alpha)
        }
        // Lacquer sheen: a soft vertical glint down the lit side, clipped to the silhouette.
        clipPath(art.silhouette) {
            drawRect(
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.5f to Color.White.copy(alpha = if (material === PieceMaterials.White) 0.32f else 0.16f),
                    1f to Color.Transparent,
                    startX = 31f,
                    endX = 43f,
                ),
                topLeft = Offset(31f, 0f),
                size = androidx.compose.ui.geometry.Size(12f, 100f),
                alpha = alpha,
            )
        }
        for (d in art.details) {
            if (d.stroke > 0f) {
                drawPath(d.path, material.detail, style = Stroke(width = d.stroke, cap = StrokeCap.Round), alpha = alpha)
            } else {
                drawPath(d.path, material.detail, alpha = alpha)
            }
        }
    }
}

/** Soft elliptical shadow under the plinth; spreads and fades as the piece lifts. */
private fun DrawScope.drawContactShadow(lift: Float, alpha: Float) {
    val spread = 1f + lift * 0.35f
    val strength = (0.42f - lift * 0.22f) * alpha
    translate(lift * 3f, 88f + lift * 7f) {
        scale(1f, 0.2f, pivot = Offset(50f, 0f)) {
            drawCircle(
                Brush.radialGradient(
                    0f to Color.Black.copy(alpha = strength),
                    0.55f to Color.Black.copy(alpha = strength * 0.55f),
                    1f to Color.Transparent,
                    center = Offset(50f, 0f),
                    radius = 36f * spread,
                ),
                radius = 36f * spread,
                center = Offset(50f, 0f),
            )
        }
    }
}

/** A flat silhouette of [piece] in [color], used for captured-piece tallies. */
internal fun DrawScope.drawPieceSilhouette(piece: Int, color: Color) {
    val art = PieceArt.of(Piece.type(piece))
    val unit = size.minDimension / 100f
    withTransform({
        translate((size.width - size.minDimension) / 2f, (size.height - size.minDimension) / 2f)
        scale(unit, unit, pivot = Offset.Zero)
    }) {
        drawPath(art.silhouette, color)
    }
}

@Composable
fun PieceSilhouette(piece: Int, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawPieceSilhouette(piece, color) }
}

/** A standalone piece glyph, e.g. for HUD bars, pickers and lesson cards. */
@Composable
fun PieceGlyph(piece: Int, modifier: Modifier = Modifier, shadow: Boolean = false, alpha: Float = 1f) {
    Canvas(modifier) { drawPiece(piece, shadow = shadow, alpha = alpha) }
}
