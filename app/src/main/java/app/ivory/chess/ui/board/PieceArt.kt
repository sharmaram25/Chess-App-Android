package app.ivory.chess.ui.board

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.vector.PathParser
import app.ivory.chess.domain.engine.Piece

/**
 * Hand-built vector artwork for the six pieces, in a 100 x 100 unit box (y grows downward).
 * Each piece is a stack of parts drawn back to front; every part is lit and outlined on its
 * own, so the joints between base, body, collar and head read as sculpted forms.
 */
internal class PieceArt(val parts: List<Part>, val details: List<Detail>) {

    class Part(val path: Path, val sphere: Boolean) {
        val bounds: Rect = path.getBounds()
    }

    /** Engraved detail drawn in the outline colour ([stroke] width in units, or filled when 0). */
    class Detail(val path: Path, val stroke: Float)

    /** Union of all parts: used for shadows and the clipped sheen. */
    val silhouette: Path by lazy {
        parts.drop(1).fold(Path().apply { addPath(parts.first().path) }) { acc, part ->
            Path().apply { op(acc, part.path, PathOperation.Union) }
        }
    }

    companion object {
        private fun svg(d: String): Path = PathParser().parsePathString(d).toPath()

        private fun circle(cx: Float, cy: Float, r: Float): Path =
            Path().apply { addOval(Rect(cx - r, cy - r, cx + r, cy + r)) }

        private fun rrect(l: Float, t: Float, r: Float, b: Float, radius: Float): Path =
            Path().apply { addRoundRect(RoundRect(l, t, r, b, CornerRadius(radius))) }

        private fun part(path: Path, sphere: Boolean = false) = Part(path, sphere)

        /** Shared plinth: a wide foot and a stepped ring. */
        private fun plinth(wide: Boolean): List<Part> {
            val inset = if (wide) 0f else 3f
            return listOf(
                part(rrect(20f + inset, 80f, 80f - inset, 91f, 5.5f)),
                part(rrect(25f + inset, 74f, 75f - inset, 81.5f, 3.8f)),
            )
        }

        private val PAWN = PieceArt(
            parts = plinth(wide = false) + listOf(
                part(svg("M33 75 C34 66 40 60 44 55 L56 55 C60 60 66 66 67 75 Z")),
                part(rrect(35f, 50f, 65f, 56.5f, 3.2f)),
                part(circle(50f, 36.5f, 14.5f), sphere = true),
            ),
            details = emptyList(),
        )

        private val ROOK = PieceArt(
            parts = plinth(wide = true) + listOf(
                part(svg("M30 75 C32 62 33 51 33.5 42 L66.5 42 C67 51 68 62 70 75 Z")),
                part(rrect(28f, 37f, 72f, 43.5f, 3f)),
                part(
                    svg(
                        "M27 38.5 L27 19 Q27 16.5 29.5 16.5 L35.5 16.5 Q38 16.5 38 19 L38 24 L44.5 24 L44.5 19 " +
                            "Q44.5 16.5 47 16.5 L53 16.5 Q55.5 16.5 55.5 19 L55.5 24 L62 24 L62 19 Q62 16.5 64.5 16.5 " +
                            "L70.5 16.5 Q73 16.5 73 19 L73 38.5 Z",
                    ),
                ),
            ),
            details = listOf(Detail(svg("M36 59 L64 59"), 1.4f)),
        )

        private val KNIGHT = PieceArt(
            parts = plinth(wide = true) + listOf(
                part(
                    svg(
                        "M31 75 C31 66 35 60 43 54.5 C38 55 31 58.5 24.5 57.5 C19.5 56.5 17 52.5 18.5 48 " +
                            "C21.5 40 27 32 33 26 C36 22.5 38.5 20.5 41.5 19 L45 7.5 L51.5 17.5 " +
                            "C62 19.5 70 28.5 71.5 42 C72.5 55 73 66 70 75 Z",
                    ),
                ),
            ),
            details = listOf(
                Detail(circle(36.5f, 30.5f, 2.7f), 0f),
                Detail(circle(23.2f, 49.5f, 1.5f), 0f),
                Detail(svg("M54 21.5 C62.5 25.5 67.5 34 68 46"), 1.6f),
                Detail(svg("M19.5 53 C22 54.2 25 54.2 28 53"), 1.3f),
            ),
        )

        private val BISHOP = PieceArt(
            parts = plinth(wide = true) + listOf(
                part(svg("M32 75 C34 66 40 60 43 54 L57 54 C60 60 66 66 68 75 Z")),
                part(rrect(35f, 49f, 65f, 55.5f, 3.2f)),
                part(
                    svg(
                        "M50 14 C62 22 67.5 33 64.5 42 C62.5 47 58.5 50 55 50 L45 50 C41.5 50 37.5 47 35.5 42 " +
                            "C32.5 33 38 22 50 14 Z",
                    ),
                    sphere = true,
                ),
                part(circle(50f, 10.5f, 4.8f), sphere = true),
            ),
            details = listOf(Detail(svg("M57 24.5 L47.5 36"), 2.6f)),
        )

        private val QUEEN = PieceArt(
            parts = plinth(wide = true) + listOf(
                part(svg("M29 75 C31 64 36 55 38.5 46 L61.5 46 C64 55 69 64 71 75 Z")),
                part(rrect(32f, 41f, 68f, 47.5f, 3.2f)),
                part(
                    svg(
                        "M33.5 42 L21.5 20.5 L34.5 31 L39 14 L46 29 L50 11.5 L54 29 L61 14 L65.5 31 " +
                            "L78.5 20.5 L66.5 42 Z",
                    ),
                ),
                part(circle(21.5f, 19.5f, 3.8f), sphere = true),
                part(circle(39f, 13f, 3.8f), sphere = true),
                part(circle(50f, 10f, 4.1f), sphere = true),
                part(circle(61f, 13f, 3.8f), sphere = true),
                part(circle(78.5f, 19.5f, 3.8f), sphere = true),
            ),
            details = listOf(Detail(svg("M35 37.5 L65 37.5"), 1.3f)),
        )

        private val KING = PieceArt(
            parts = plinth(wide = true) + listOf(
                part(svg("M29 75 C31 64 36 56 38.5 47 L61.5 47 C64 56 69 64 71 75 Z")),
                part(rrect(32f, 42f, 68f, 48.5f, 3.2f)),
                part(
                    svg(
                        "M34 43.5 C27.5 38.5 26.5 28.5 33.5 25 C40 22 46 25.5 50 31 C54 25.5 60 22 66.5 25 " +
                            "C73.5 28.5 72.5 38.5 66 43.5 Z",
                    ),
                ),
                part(rrect(46.5f, 3.5f, 53.5f, 28f, 1.8f)),
                part(rrect(40f, 9f, 60f, 16f, 1.8f)),
            ),
            details = emptyList(),
        )

        fun of(type: Int): PieceArt = when (type) {
            Piece.PAWN -> PAWN
            Piece.KNIGHT -> KNIGHT
            Piece.BISHOP -> BISHOP
            Piece.ROOK -> ROOK
            Piece.QUEEN -> QUEEN
            else -> KING
        }
    }
}
