package app.ivory.chess.domain.learn

import app.ivory.chess.domain.learn.LessonCategory.CHECKMATES
import app.ivory.chess.domain.learn.Level.ADVANCED
import app.ivory.chess.domain.learn.Level.BEGINNER
import app.ivory.chess.domain.learn.Level.INTERMEDIATE

internal object CheckmateContent {

    private fun mate(
        group: LessonGroup,
        id: String,
        level: Level,
        title: String,
        idea: String,
        fen: String,
        solution: String,
        hint: String,
        success: String,
        vararg extra: LessonStep,
    ) = group.lesson(
        id, level, title, idea,
        puzzle(fen, title, idea, solution, hint, success),
        *extra,
    )

    val lessons: List<Lesson> = group(CHECKMATES, "Essential patterns") {
        mate(
            this, "mate-back-rank", BEGINNER, "Back-rank mate",
            "The king is trapped behind its own pawns. A rook or queen on the back rank finishes it.",
            "6k1/5ppp/8/8/8/8/5PPP/R5K1 w - - 0 1", "Ra8#",
            "The eighth rank is undefended.",
            "Give your own king 'luft' with h3 or g3 to avoid this fate.",
            puzzle(
                "r5k1/5ppp/8/8/8/8/1Q3PPP/1R4K1 w - - 0 1", "Deflect the defender",
                "Only the a8-rook guards the back rank. Mate in two.",
                "Qb8+ Rxb8 Rxb8#", "Offer the queen on b8.", "The lone defender was deflected.",
            ),
        )
        mate(
            this, "mate-smothered", INTERMEDIATE, "Smothered mate",
            "A lone knight mates a king surrounded by its own pieces.",
            "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1", "Nf7#",
            "Which knight check can't be blocked or captured?",
            "Smothered: suffocated by its own army.",
            puzzle(
                "5r1k/6pp/7N/3Q4/8/8/8/6K1 w - - 0 1", "Philidor's legacy",
                "Sacrifice the queen to force the rook onto g8, then smother. Mate in two.",
                "Qg8+ Rxg8 Nf7#", "The h6 knight guards g8.", "One of the most famous combinations in chess.",
            ),
        )
        mate(
            this, "mate-ladder", BEGINNER, "Ladder mate",
            "Two rooks take turns cutting the king off rank by rank, like climbing a ladder.",
            "7k/R7/8/8/8/8/8/1R4K1 w - - 0 1", "Rb8#",
            "The a7-rook already controls the seventh rank.",
            "Ladder mate. The same technique works with queen and rook.",
        )
        mate(
            this, "mate-anastasia", INTERMEDIATE, "Anastasia's mate",
            "A knight on e7 seals g6 and g8 while a rook mates on the h-file.",
            "r7/4N1pk/8/8/8/1R6/8/6K1 w - - 0 1", "Rh3#",
            "Swing the rook to the h-file.",
            "Anastasia's mate, named after an 1803 novel.",
        )
        mate(
            this, "mate-arabian", INTERMEDIATE, "Arabian mate",
            "Rook and knight in the corner: the knight guards the rook and the escape square.",
            "7k/R7/5N2/8/8/8/8/6K1 w - - 0 1", "Rh7#",
            "The f6 knight protects h7 and covers g8.",
            "One of the oldest known mating patterns, from Arabic manuscripts.",
        )
        mate(
            this, "mate-boden", ADVANCED, "Boden's mate",
            "Two bishops on criss-crossing diagonals mate a king castled long.",
            "2kr4/p2n4/8/8/5B2/8/4B3/6K1 w - - 0 1", "Ba6#",
            "The f4 bishop already covers b8 and c7.",
            "Boden's mate: two bishops, two diagonals, one trapped king.",
        )
        mate(
            this, "mate-epaulette", INTERMEDIATE, "Epaulette mate",
            "The king's own rooks sit on both shoulders like epaulettes, blocking its escape.",
            "3rkr2/8/8/8/8/8/Q7/6K1 w - - 0 1", "Qe6#",
            "Check from straight in front, two squares away.",
            "Epaulette mate: the rooks took away d8 and f8.",
        )
        mate(
            this, "mate-opera", INTERMEDIATE, "Opera mate",
            "A rook mates on the back rank, protected by a bishop that also covers the escape square.",
            "4kb2/5p2/8/6B1/8/8/8/3R2K1 w - - 0 1", "Rd8#",
            "The g5 bishop eyes d8 and e7.",
            "As in Morphy's famous Opera Game of 1858.",
        )
        mate(
            this, "mate-lolli", INTERMEDIATE, "Lolli's mate",
            "A pawn on f6 supports the queen's invasion of g7.",
            "6k1/5p1p/5PpQ/8/8/8/8/6K1 w - - 0 1", "Qg7#",
            "The f6 pawn protects g7.",
            "Lolli's mate: a pawn wedge on f6 is deadly.",
        )
        mate(
            this, "mate-damiano", INTERMEDIATE, "Damiano's mate",
            "A pawn on g6 supports the queen landing on h7.",
            "5rk1/5p2/6P1/7Q/8/8/8/6K1 w - - 0 1", "Qh7#",
            "Use the open h-file; the g6 pawn guards h7.",
            "Damiano's mate, recorded in 1512.",
        )
        mate(
            this, "mate-greco", INTERMEDIATE, "Greco's mate",
            "A bishop seals g8 while the queen or rook mates on the h-file.",
            "7k/6p1/8/8/2B5/8/8/3Q2K1 w - - 0 1", "Qh5#",
            "The bishop already covers g8.",
            "Greco's mate, from the 17th-century master Gioachino Greco.",
        )
        mate(
            this, "mate-swallows-tail", ADVANCED, "Swallow's tail mate",
            "The Guéridon: a protected queen mates from the front, the king's rooks blocking its retreat.",
            "3r1r2/4k3/8/3P4/8/7Q/8/6K1 w - - 0 1", "Qe6#",
            "The d5 pawn will guard the queen.",
            "The rooks on d8 and f8 form the swallow's tail.",
        )
        mate(
            this, "mate-dovetail", ADVANCED, "Dovetail mate",
            "Cozio's mate: a protected queen mates diagonally, the king's own pieces blocking the squares behind.",
            "6r1/6kp/8/4P3/8/8/8/2K2Q2 w - - 0 1", "Qf6#",
            "The e5 pawn will protect the queen on f6.",
            "The rook on g8 and pawn on h7 seal the king in: a dovetail.",
        )
        mate(
            this, "mate-blackburne", ADVANCED, "Blackburne's mate",
            "Two bishops and a knight coordinate against a castled king.",
            "5rk1/p7/8/6N1/8/3B4/1B6/6K1 w - - 0 1", "Bh7#",
            "The long-diagonal bishop covers g7 and h8.",
            "Named after Joseph Henry Blackburne, 'the Black Death'.",
        )
        mate(
            this, "mate-morphy", INTERMEDIATE, "Morphy's mate",
            "A bishop checks on the long diagonal while a rook seals the g-file.",
            "7k/7p/8/8/7B/8/8/K5R1 w - - 0 1", "Bf6#",
            "The g1 rook controls the whole g-file.",
            "Morphy's mate: bishop and rook in harmony.",
        )
        mate(
            this, "mate-pillsbury", INTERMEDIATE, "Pillsbury's mate",
            "The rook mates on the g-file while the bishop on the long diagonal takes h8.",
            "5rk1/5p1p/8/8/8/R7/1B6/K7 w - - 0 1", "Rg3#",
            "Swing the rook to the g-file.",
            "Pillsbury's mate: the long diagonal and the open file.",
        )
        mate(
            this, "mate-hook", ADVANCED, "Hook mate",
            "Rook, knight and pawn link into a hook: the pawn guards the knight, the knight guards the rook.",
            "3nk3/R7/6N1/7P/8/8/8/6K1 w - - 0 1", "Re7#",
            "Check from the seventh rank, protected by the knight.",
            "Hook mate: each piece protects the next.",
        )
        mate(
            this, "mate-suffocation", ADVANCED, "Suffocation mate",
            "A knight check against a king hemmed in by its own pieces, with a bishop sealing the long diagonal.",
            "5rk1/5p1p/8/3N4/8/8/1B6/6K1 w - - 0 1", "Ne7#",
            "The b2 bishop covers g7 and h8.",
            "Suffocation mate: knight and bishop teamwork.",
        )
        mate(
            this, "mate-blind-swine", ADVANCED, "Blind swine mate",
            "Two rooks on the seventh rank, the 'blind pigs', devour everything.",
            "5rk1/1R5R/8/8/8/8/8/6K1 w - - 0 1", "Rbg7#",
            "Bring the second rook to g7, protected by its partner.",
            "Blind swine mate: doubled rooks on the seventh.",
        )
        mate(
            this, "mate-vukovic", ADVANCED, "Vukovic's mate",
            "The rook mates on the edge, protected by a knight that also covers the escape square.",
            "7k/8/5N2/8/8/8/8/K5R1 w - - 0 1", "Rg8#",
            "The f6 knight protects g8 and covers h7.",
            "Vukovic's mate: rook and knight on the edge.",
        )
        lesson(
            "mate-legal", INTERMEDIATE, "Légal's mate", "A queen sacrifice from 1750",
            line(
                "Légal's mate", "The pin on the f3 knight is only relative, and White exploits it brilliantly.",
                "e4 e5 Nf3 d6 Bc4 Bg4 {Pins the knight... or does it?} Nc3 g6 Nxe5 {The queen is offered!} Bxd1 {Greed.} " +
                    "Bxf7+ Ke7 Nd5# {Mate with three minor pieces.}",
            ),
        )
        lesson(
            "mate-traps", BEGINNER, "Fool's and Scholar's mate", "The fastest mates in chess",
            line(
                "Fool's mate", "Two careless pawn moves open the king's diagonal.",
                "f3 {Weakens e1-h4.} e5 g4 {A second weakening move.} Qh4# {Mate in two moves.}",
            ),
            line(
                "Scholar's mate", "Queen and bishop target f7, the weakest square near Black's king.",
                "e4 e5 Bc4 Nc6 Qh5 Nf6 {Attacks the queen but ignores the threat.} Qxf7# {Defend f7 with ...Qe7 or ...g6.}",
            ),
        )
        mate(
            this, "mate-kiss", BEGINNER, "The kiss of death",
            "The queen lands right in front of the enemy king, guarded by her own king. It cannot be taken, and every flight square is covered.",
            "6k1/Q7/5K2/8/8/8/8/8 w - - 0 1", "Qg7#",
            "Bring the queen next to the king, where your own king protects her.",
            "Queen and king side by side: the most common mate of all.",
        )
    }
}
