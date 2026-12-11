package app.ivory.chess.domain.bot

import app.ivory.chess.domain.engine.Piece

/**
 * The five bot personalities. Lower tiers search shallowly and add score noise / occasional
 * deliberate inaccuracies so they feel human; upper tiers play the best move they find.
 */
enum class Difficulty(
    /** Chess title shown to the player. */
    val label: String,
    /** Title abbreviation, as on a crosstable. */
    val shortLabel: String,
    /** The piece that represents this tier on the title ladder. */
    val pieceType: Int,
    val tagline: String,
    val depth: Int,
    val quiescence: Boolean,
    val timeLimitMs: Long,
    val minDepth: Int,
    /** Standard deviation of gaussian noise added to root scores, in centipawns. */
    val noiseCp: Int,
    /** Chance of choosing a random move among the top few instead of the best. */
    val blunderChance: Float,
    val useOpeningBook: Boolean,
) {
    CASUAL(
        label = "Novice", shortLabel = "NOV", pieceType = Piece.PAWN,
        tagline = "Relaxed, makes human mistakes",
        depth = 1, quiescence = false, timeLimitMs = 3_000, minDepth = 1,
        noiseCp = 70, blunderChance = 0.18f, useOpeningBook = false,
    ),
    CLUB(
        label = "Club Player", shortLabel = "CLUB", pieceType = Piece.KNIGHT,
        tagline = "Sees simple tactics",
        depth = 2, quiescence = false, timeLimitMs = 3_000, minDepth = 2,
        noiseCp = 22, blunderChance = 0.04f, useOpeningBook = false,
    ),
    TACTICAL(
        label = "Candidate Master", shortLabel = "CM", pieceType = Piece.ROOK,
        tagline = "Solid positional play",
        depth = 3, quiescence = false, timeLimitMs = 4_000, minDepth = 3,
        noiseCp = 0, blunderChance = 0f, useOpeningBook = true,
    ),
    MASTER(
        label = "International Master", shortLabel = "IM", pieceType = Piece.QUEEN,
        tagline = "Deep calculation, no loose tactics",
        depth = 4, quiescence = true, timeLimitMs = 5_000, minDepth = 4,
        noiseCp = 0, blunderChance = 0f, useOpeningBook = true,
    ),
    GRANDMASTER(
        label = "Grandmaster", shortLabel = "GM", pieceType = Piece.KING,
        tagline = "Full strength, deepening for 1.5 s",
        depth = 64, quiescence = true, timeLimitMs = 1_500, minDepth = 5,
        noiseCp = 0, blunderChance = 0f, useOpeningBook = true,
    ),
    ;

    val limits: SearchLimits
        get() = SearchLimits(
            maxDepth = depth,
            quiescence = quiescence,
            timeLimitMs = timeLimitMs,
            minDepth = minDepth,
            exactRootScores = noiseCp > 0,
        )
}
