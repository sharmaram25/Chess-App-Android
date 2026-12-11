package app.ivory.chess.domain.learn

import app.ivory.chess.domain.learn.LessonCategory.ENDGAMES
import app.ivory.chess.domain.learn.Level.ADVANCED
import app.ivory.chess.domain.learn.Level.BEGINNER
import app.ivory.chess.domain.learn.Level.INTERMEDIATE
import app.ivory.chess.domain.learn.Level.MASTER

internal object EndgameContent {
    val lessons: List<Lesson> = group(ENDGAMES, "Endgame technique") {
        lesson(
            "king-activity", BEGINNER, "Activate the king", "In the endgame the king is a fighter",
            study(
                "8/8/8/3k4/8/3K4/8/8 w - - 0 1", "Centralise",
                "With queens off, the king is a strong piece. March it to the centre to support pawns and attack enemy ones.",
                highlights = "d4 e4 c4",
            ),
        )
        lesson(
            "square-rule", BEGINNER, "The square of the pawn", "Can the king catch it?",
            study(
                "8/8/8/1P6/8/8/5k2/7K w - - 0 1", "Draw the square",
                "Draw a square from the pawn to its promotion rank. If the enemy king can step inside it, it catches the pawn. Here Black's king is too far.",
                highlights = "b8 e8 b5 e5", arrows = "b5b8",
            ),
            puzzle(
                "8/8/8/1P6/8/8/5k2/7K w - - 0 1", "Race to promote",
                "Run the pawn. The king can't catch it.",
                solution = "b6 Ke3 b7 Kd4 b8=Q", hint = "Push every move.",
                success = "Queened. Counting squares wins races.",
            ),
        )
        lesson(
            "opposition", INTERMEDIATE, "Opposition", "Direct, distant and diagonal",
            study(
                "8/8/4k3/8/4K3/4P3/8/8 b - - 0 1", "Direct opposition",
                "Kings facing each other with one square between them. The side NOT to move holds the opposition; the other king must give way.",
                highlights = "e4 e6", arrows = "e4e5",
            ),
            study(
                "4k3/8/8/8/8/8/4K3/8 w - - 0 1", "Distant opposition",
                "Same file, an odd number of squares apart. As the kings approach, the side holding distant opposition will gain direct opposition.",
                highlights = "e2 e8",
            ),
            study(
                "8/8/8/4k3/8/2K5/8/8 w - - 0 1", "Diagonal opposition",
                "On the same diagonal with one square between them. It converts to direct opposition with the right step.",
                highlights = "c3 e5",
            ),
        )
        lesson(
            "triangulation", ADVANCED, "Triangulation", "Lose a tempo on purpose",
            study(
                "8/8/1k6/2pK4/1pP5/1P6/8/8 w - - 0 1", "Three steps, same square",
                "When you need to hand the move to your opponent, walk your king around a small triangle of squares. You arrive back in the same position, but now it's their turn and they are in zugzwang.",
                arrows = "d5e5 e5e4 e4d5",
            ),
        )
        lesson(
            "lucena", ADVANCED, "Lucena position", "Building a bridge",
            study(
                "1K6/1P1k4/8/8/8/8/r7/2R5 w - - 0 1", "The winning setup",
                "Rook and pawn against rook, with the attacking king in front of its pawn on the seventh. The defending king is cut off. White wins by 'building a bridge' to shelter from checks.",
                highlights = "b8 b7",
            ),
            line(
                "Building the bridge", "Push the enemy king further away, put the rook on the fourth rank, then walk out and block the checks.",
                "Rd1+ {Drive the black king further away.} Ke7 Rd4 {The bridge-building move.} Ra1 Kc7 {The king steps out.} Rc1+ Kb6 Rb1+ Kc6 Rc1+ Kb5 Rb1+ Rb4 {The bridge: no more checks, and the pawn will queen.}",
                fen = "1K6/1P1k4/8/8/8/8/r7/2R5 w - - 0 1",
            ),
        )
        lesson(
            "philidor-position", ADVANCED, "Philidor position", "The defender's drawing method",
            study(
                "4k3/7R/r7/3KP3/8/8/8/8 b - - 0 1", "Third-rank defence",
                "Black keeps the rook on the sixth rank so White's king can't advance. Once the pawn steps to e6, the rook drops to the first rank and checks from behind, forever.",
                highlights = "a6", arrows = "a6g6",
            ),
        )
        lesson(
            "simplification", INTERMEDIATE, "Simplify into a won ending", "Trade down when ahead",
            puzzle(
                "3r2k1/5pp1/7p/8/8/8/5PPP/3RR1K1 w - - 0 1", "Trade the rooks",
                "A full rook ahead, the cleanest path is to remove Black's last active piece.",
                solution = "Rxd8+", hint = "Capture with check.",
                success = "With only one rook left on the board, the win is trivial.",
            ),
        )
        lesson(
            "kq-vs-k", MASTER, "Mating with king and queen", "The fundamental technique",
            study(
                "8/8/8/4k3/8/8/8/3QK3 w - - 0 1", "Box the king",
                "Use the queen a knight's move away from the enemy king to shrink its box, bring your own king up, then deliver mate on the edge. Never leave the king without a move: stalemate!",
                highlights = "e5",
            ),
        )
    }
}
