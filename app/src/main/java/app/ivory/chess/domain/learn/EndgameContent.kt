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
            "kr-vs-k", INTERMEDIATE, "Mating with king and rook", "The box, the opposition, the edge",
            study(
                "8/8/8/4k3/8/8/8/3RK3 w - - 0 1", "Build a box",
                "The rook cuts the king off along a rank or file, shrinking its box one line at a time. Your king walks up to support the rook. Never let the box grow, and never leave the rook where the king can take it.",
                highlights = "e5", arrows = "d1d8",
            ),
            study(
                "1k6/8/1K6/8/8/8/8/7R w - - 0 1", "Opposition at the edge",
                "Once the king is on the edge, put your king opposite it, one square between them. Then the rook checks along the edge, and there is nowhere to go.",
                highlights = "b8 b6",
            ),
            puzzle(
                "1k6/8/1K6/8/8/8/8/7R w - - 0 1", "Finish it",
                "Kings face each other. Mate in one.",
                solution = "Rh8#", hint = "Check along the back rank.",
                success = "Your king covers the second rank, the rook the first. That's the whole technique.",
            ),
        )
        lesson(
            "two-bishops", ADVANCED, "Mating with two bishops", "A wall of diagonals",
            study(
                "8/8/8/3k4/8/2BBK3/8/8 w - - 0 1", "Side by side",
                "Two bishops next to each other make a wall the king cannot cross. With your king's help, push the lone king to the edge and then into a corner, where the bishops take turns to check. Take care not to stalemate it on the way.",
                highlights = "c3 d3", arrows = "c3h8 d3h7",
            ),
        )
        lesson(
            "cut-off", INTERMEDIATE, "Cutting off the king", "A rook on the right file",
            study(
                "8/8/8/5k2/8/8/3P4/3KR3 w - - 0 1", "Keep it out",
                "Rook and pawn against a lone king: the rook stands on the file between the kings, so the defending king can never cross to stop the pawn. Then king and pawn walk up together.",
                highlights = "e1", arrows = "e1e8",
            ),
        )
        lesson(
            "queen-vs-pawn", ADVANCED, "Queen against a pawn on the seventh", "Check, pin, and bring the king",
            study(
                "8/1K6/8/8/8/8/5kp1/Q7 w - - 0 1", "Force the king in front",
                "Against a pawn on the seventh, check and pin until the defending king has to stand on the queening square in front of its pawn. Each time it does, your king takes one step closer. Against a centre or knight's pawn this wins; a rook's or bishop's pawn can save itself with stalemate.",
                highlights = "g2 g1", arrows = "a1g7",
            ),
        )
        lesson(
            "key-squares", INTERMEDIATE, "Key squares", "Where the king must reach",
            study(
                "8/8/8/8/4P3/8/8/4K2k w - - 0 1", "Two ranks ahead",
                "For a pawn on its fourth rank or lower, the key squares are the three squares two ranks in front of it. If the attacking king reaches any of them, the pawn queens whatever the defender does.",
                highlights = "d6 e6 f6",
            ),
            line(
                "King in front, pawn behind",
                "With the king already on a key square, the technique is simple: step aside, push, and keep the defender out of the corner in front of the pawn.",
                "Kd6 {Stepping aside, keeping watch over e7 and d7.} Kd8 e6 Ke8 e7 Kf7 Kd7 {The queening square is covered.} Kf6 e8=Q",
                fen = "4k3/8/4K3/4P3/8/8/8/8 w - - 0 1",
            ),
        )
        lesson(
            "breakthrough", ADVANCED, "The breakthrough", "Three pawns against three",
            study(
                "8/ppp5/8/PPP5/8/8/8/K6k w - - 0 1", "Blocked, but not stuck",
                "Three pawns face three, and the kings are far away. White to move can force a queen with a pawn sacrifice in the middle.",
                highlights = "b5",
            ),
            puzzle(
                "8/ppp5/8/PPP5/8/8/8/K6k w - - 0 1", "Break through",
                "Sacrifice to open a path for one of your pawns.",
                solution = "b6 axb6 c6 bxc6 a6", hint = "Start in the middle: b6!",
                success = "After 1.b6 axb6 2.c6 bxc6 3.a6 (or 1...cxb6 2.a6 bxa6 3.c6), a pawn runs through to queen.",
            ),
        )
        lesson(
            "outside-passer", INTERMEDIATE, "The outside passed pawn", "A decoy far from the action",
            study(
                "8/5kp1/7p/P7/8/6PP/5K2/8 w - - 0 1", "Pull the king away",
                "A passed pawn far from the other pawns is a decoy. When Black's king runs to stop it, White's king walks into the kingside and eats the pawns left behind.",
                highlights = "a5", arrows = "a5a8 f2g4",
            ),
        )
        lesson(
            "tarrasch-rule", INTERMEDIATE, "Rooks behind passed pawns", "The Tarrasch rule",
            study(
                "r5k1/5ppp/8/8/P7/8/5PPP/R5K1 w - - 0 1", "Behind, not in front",
                "Rooks belong behind passed pawns, your own or the enemy's. As the a-pawn advances, White's rook gains squares while Black's rook in front of it is squeezed into passivity.",
                highlights = "a1 a8", arrows = "a1a4 a4a7",
            ),
        )
        lesson(
            "wrong-bishop", ADVANCED, "The wrong bishop", "A whole piece up, and only a draw",
            study(
                "7k/8/6K1/7P/8/8/8/5B2 w - - 0 1", "The wrong colour",
                "A rook's pawn with a bishop that cannot control the queening square is a draw: the defending king hides in the corner and cannot be driven out. With a dark-squared bishop here, White would win.",
                highlights = "h8",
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
