package app.ivory.chess.domain.learn

import app.ivory.chess.domain.learn.LessonCategory.TACTICS
import app.ivory.chess.domain.learn.Level.ADVANCED
import app.ivory.chess.domain.learn.Level.BEGINNER
import app.ivory.chess.domain.learn.Level.INTERMEDIATE
import app.ivory.chess.domain.learn.Level.MASTER

internal object TacticsContent {

    private val direct = group(TACTICS, "Direct attacks") {
        lesson(
            "fork", BEGINNER, "The fork", "Knight, pawn, queen, king, rook and bishop forks",
            study(
                "r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1", "Double attack",
                "A fork attacks two targets at once; the opponent can only save one. Knights are champion forkers because their attack can't be blocked.",
                highlights = "e8 a8",
            ),
            puzzle(
                "r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1", "Knight fork",
                "Find the knight move that attacks king and rook together.",
                solution = "Nc7+ Kd7 Nxa8", hint = "Which square touches both e8 and a8?",
                success = "Check first, then collect the rook.",
            ),
            puzzle(
                "4k3/8/8/2n1n3/8/3P4/8/7K w - - 0 1", "Pawn fork",
                "The humblest piece can fork too. Attack both knights.",
                solution = "d4", hint = "A pawn attacks diagonally forward.",
                success = "One of them falls. Pawn forks are deadly because the pawn is worth so little.",
            ),
            puzzle(
                "r3k3/8/8/8/8/8/8/4K2Q w - - 0 1", "Queen fork",
                "Check the king and hit the rook in the same move.",
                solution = "Qe4+ Kd7 Qxa8", hint = "Find a square on the e-file that also sees the long diagonal.",
                success = "The queen's range makes her the most versatile forker.",
            ),
            puzzle(
                "8/8/8/3r1n2/8/4K3/8/7k w - - 0 1", "King fork",
                "In the endgame the king is a fighting piece. Attack two pieces at once.",
                solution = "Ke4", hint = "Step between them.",
                success = "The king forks rook and knight.",
            ),
            puzzle(
                "8/8/8/k6b/2P5/8/8/1R2K3 w - - 0 1", "Rook fork",
                "Check the king and attack the bishop on the same rank.",
                solution = "Rb5+", hint = "The c4 pawn protects b5.",
                success = "The rook forks along the fifth rank, and the pawn guards it.",
            ),
            puzzle(
                "4k3/8/8/8/r7/8/8/4KB2 w - - 0 1", "Bishop fork",
                "Bishops fork along diagonals.",
                solution = "Bb5+", hint = "One diagonal leads to e8, the other to a4.",
                success = "King and rook, both on the bishop's diagonals.",
            ),
        )
        lesson(
            "pinned-piece", INTERMEDIATE, "Attacking the pinned piece", "It can't run, so hit it again",
            study(
                "rn1qkb1r/ppp2ppp/3p1n2/4p1B1/4P3/2N5/PPP2PPP/R2QKBNR w KQkq - 0 1", "Pile on",
                "The knight on f6 is pinned: if it moves, the bishop takes the queen. A pinned piece cannot run from a new attack, so bring another attacker against it, ideally one worth less. Here Nd5 hits f6 a second time.",
                highlights = "f6", arrows = "g5d8 c3d5",
            ),
            study(
                "rn1qkb1r/ppp2ppp/3p1n2/4p1B1/4P3/2N5/PPP2PPP/R2QKBNR w KQkq - 0 1", "Breaking the pin",
                "The defender's answers: step the queen off the line, put a piece in between (...Be7), or chase the pinning bishop away with ...h6 and ...g5. Know them, so you can pile on before they arrive.",
                highlights = "d8 g5",
            ),
        )
        lesson(
            "pin", BEGINNER, "The pin", "Absolute and relative pins",
            study(
                "4k3/8/2n5/1B6/8/8/8/4K3 w - - 0 1", "Absolute pin",
                "A pinned piece can't move without exposing something more valuable. With the king behind, moving is illegal.",
                highlights = "c6", arrows = "b5e8",
            ),
            puzzle(
                "4k3/8/2n5/8/8/8/8/4KB2 w - - 0 1", "Pin the knight",
                "Play the bishop move that pins Black's knight to the king.",
                solution = "Bb5", hint = "Line up bishop, knight and king on one diagonal.",
                success = "The knight is frozen. Attack it again and it falls.",
            ),
            study(
                "4k3/4q3/8/8/4n3/8/8/4RK2 w - - 0 1", "Relative pin",
                "Here the knight may legally move, but then the rook takes the queen. A relative pin is a strong suggestion, not a rule.",
                highlights = "e4 e7", arrows = "e1e7",
            ),
        )
        lesson(
            "skewer", INTERMEDIATE, "Skewer and X-ray", "A pin in reverse",
            puzzle(
                "4q3/8/8/8/4k3/8/8/R5K1 w - - 0 1", "Through the king",
                "In a skewer the valuable piece is in front. Check the king so it steps aside, then take what stands behind.",
                solution = "Re1+ Kd5 Rxe8", hint = "Put your rook on the file of king and queen.",
                success = "The king moved and the queen fell.",
            ),
            study(
                "3r2k1/5ppp/8/8/8/8/3R1PPP/3Q2K1 w - - 0 1", "X-ray",
                "A piece can act through another on the same line. The queen on d1 backs up the d2-rook and x-rays d8 through it: if Black takes on d2, the queen recaptures and owns the file.",
                arrows = "d1d8",
            ),
        )
        lesson(
            "discovered", INTERMEDIATE, "Discovered attacks", "Unmask a hidden attacker",
            study(
                "q3k3/8/8/8/4B3/8/8/4R1K1 w - - 0 1", "Hidden battery",
                "The bishop stands between your rook and the king. When it moves, the rook gives check: a discovered check.",
                highlights = "e4", arrows = "e1e8",
            ),
            puzzle(
                "q3k3/8/8/8/4B3/8/8/4R1K1 w - - 0 1", "Discover and win",
                "Move the bishop with a threat of its own while the rook gives check.",
                solution = "Bxa8+", hint = "The queen sits on the bishop's long diagonal.",
                success = "Discovered check. The king must answer the rook, and the queen is gone.",
            ),
            puzzle(
                "4k3/8/8/8/8/8/4B3/4R1K1 w - - 0 1", "Double check",
                "Move the bishop so that BOTH pieces give check. Against double check, only the king can move.",
                solution = "Bb5+", hint = "The bishop needs its own line to e8.",
                success = "Double check: no block or capture can stop two checks at once.",
            ),
        )
        lesson(
            "battery", INTERMEDIATE, "Batteries", "Queen-bishop, queen-rook, rook-rook",
            study(
                "6k1/5ppp/8/8/8/3B4/2Q2PPP/6K1 w - - 0 1", "Queen and bishop",
                "Line up queen behind bishop on one diagonal and the pair hits h7 together. This battery decides countless attacking games.",
                arrows = "c2h7",
            ),
            study(
                "6k1/pp3ppp/8/8/8/3Q4/PP1R1PPP/3R2K1 w - - 0 1", "Alekhine's gun",
                "Two rooks behind the queen on an open file: Alekhine's famous gun. Triple the pieces, triple the pressure.",
                arrows = "d3d8",
            ),
        )
        lesson(
            "trapped", INTERMEDIATE, "Trapped pieces", "Win a piece that can't escape",
            puzzle(
                "2k5/Bpp5/8/8/8/8/8/4K3 b - - 0 1", "Cage the bishop",
                "White's bishop grabbed on a7. Shut the door so it can never get out.",
                solution = "b6 Ke2 Kb7", hint = "Take away b6, and b8 is already covered by your king.",
                success = "The bishop is entombed and falls.",
            ),
            puzzle(
                "4k3/8/8/3n4/8/8/8/3QK3 w - - 0 1", "Hanging pieces",
                "Before anything clever, look for undefended pieces. Take the free one.",
                solution = "Qxd5", hint = "Nothing protects the knight.",
                success = "A free piece. Always scan for loose pieces, yours and theirs.",
            ),
        )
    }

    private val forcing = group(TACTICS, "Forcing sequences") {
        lesson(
            "deflection", INTERMEDIATE, "Deflection and decoy", "Lure a defender away",
            puzzle(
                "r5k1/5ppp/8/8/8/8/1Q3PPP/1R4K1 w - - 0 1", "Deflection",
                "Only the a8-rook guards the back rank. Lure it away. Mate in two.",
                solution = "Qb8+ Rxb8 Rxb8#", hint = "Offer your queen on b8.",
                success = "The rook was deflected from its duty.",
            ),
            puzzle(
                "5r1k/6pp/7N/3Q4/8/8/8/6K1 w - - 0 1", "Attraction",
                "Attract the rook onto g8, where it smothers its own king. Mate in two.",
                solution = "Qg8+ Rxg8 Nf7#", hint = "The h6 knight guards g8.",
                success = "Attraction: a sacrifice that drags a piece onto a fatal square.",
            ),
        )
        lesson(
            "overloading", ADVANCED, "Overloading", "One defender, two jobs",
            puzzle(
                "4r1k1/5ppp/8/8/4n3/8/5PPP/2Q1R1K1 w - - 0 1", "The overworked rook",
                "Black's rook defends the knight AND the back rank. Make it choose.",
                solution = "Rxe4 Rxe4 Qc8+ Re8 Qxe8#", hint = "Start by capturing on e4.",
                success = "The rook couldn't do both jobs. Overloaded defenders crack.",
            ),
        )
        lesson(
            "interference", ADVANCED, "Interference and clearance", "Cut lines, open lines",
            study(
                "1r4k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1", "Interference",
                "Black's b8-rook alone stops Re8 mate by guarding the eighth rank. If White could drop a piece on c8 or d8, cutting that line, Re8 would be mate. Interference blocks a defender's line.",
                highlights = "c8 d8", arrows = "b8e8",
            ),
            study(
                "6k1/5ppp/8/8/8/2B5/1Q3PPP/6K1 w - - 0 1", "Clearance",
                "A clearance sacrifice moves a piece out of the way, even at a cost, so a stronger piece can use its square or line. If the c3 bishop vanishes with tempo, the queen's diagonal to g7 opens.",
                arrows = "b2g7",
            ),
            study(
                "6k1/5ppp/8/8/8/8/4NPPP/4Q1K1 w - - 0 1", "Vacating a square",
                "Vacating clears a square for another piece. Moving the e2 knight with tempo opens the e-file for the queen and gives it the e2 square to manoeuvre.",
                arrows = "e1e8",
            ),
        )
        lesson(
            "zwischenzug", ADVANCED, "Zwischenzug and desperado", "In-between moves",
            line(
                "Zwischenzug", "Before recapturing, look for a stronger in-between move.",
                "e4 e5 Nf3 Nc6 Bc4 Nf6 d4 exd4 e5 {Attacking the knight instead of recapturing.} d5 {Black answers with an in-between counter: the bishop is attacked.} " +
                    "Bb5 Ne4 Nxd4",
            ),
            study(
                "4k3/8/8/3n1b2/8/2N5/8/4K3 b - - 0 1", "Desperado",
                "A piece that is lost anyway should sell itself as dearly as possible. If a piece is doomed, capture something with it first: a desperado.",
                highlights = "d5",
            ),
        )
        lesson(
            "windmill", MASTER, "The windmill", "Discovered checks, again and again",
            line(
                "Windmill", "A rook and bishop alternate discovered checks and direct checks, harvesting material on every turn.",
                "Rxb7+ {Discovered check from the f6 bishop.} Kg8 Rg7+ {Back to g7: the bishop protects it.} Kh8 Rxa7+ {Another discovered check, another pawn.}",
                fen = "7k/pp4R1/5B2/8/8/8/8/6K1 w - - 0 1",
            ),
        )
        lesson(
            "perpetual", INTERMEDIATE, "Perpetual check", "Save a lost game",
            line(
                "Perpetual check", "When behind, endless checks force a draw: the king can never escape them.",
                "Qd8+ Kg7 Qd4+ Kg8 Qd8+ Kg7 Qd4+ {The checks never stop: a draw by perpetual.}",
                fen = "6k1/5p1p/6p1/pp6/8/8/q4PPP/3Q2K1 w - - 0 1",
            ),
        )
        lesson(
            "stalemate-tricks", INTERMEDIATE, "Stalemate traps", "Win without stalemating",
            puzzle(
                "7k/8/6K1/8/8/8/8/5Q2 w - - 0 1", "Mate, not stalemate",
                "Many queen moves stalemate Black. Find the one that mates.",
                solution = "Qf8#", hint = "Check along the back rank.",
                success = "Mate. With a big material lead, always check that the enemy king has a move.",
            ),
        )
        lesson(
            "demolition", ADVANCED, "Demolishing the king's cover", "The Greek gift sacrifice",
            line(
                "Greek gift", "Bxh7+ rips away the king's shelter; knight and queen rush in.",
                "Bxh7+ {The bishop sacrifice.} Kxh7 Ng5+ {Knight check from g5.} Kg8 Qh5 {Threatening Qh7#. Black's defences are gone.}",
                fen = "rnbq1rk1/pppn1ppp/4p3/3pP3/1b1P4/2NB1N2/PPP2PPP/R1BQK2R w KQ - 0 7",
            ),
        )
    }

    private val material = group(TACTICS, "Winning material") {
        lesson(
            "checks-captures-threats", BEGINNER, "Checks, captures, threats", "The habit that wins games",
            study(
                "r2qkb1r/ppp2ppp/8/4n3/8/8/PBPP1PPP/RN1QKB1R w KQkq - 0 1", "Look before you move",
                "Before every move, list the forcing moves: every check, every capture, every threat, for both sides. Here Black's knight eyes d3, with check and a fork. But it stands on a diagonal your bishop already covers.",
                highlights = "e5 d3", arrows = "b2e5 e5d3",
            ),
            puzzle(
                "r2qkb1r/ppp2ppp/8/4n3/8/8/PBPP1PPP/RN1QKB1R w KQkq - 0 1", "Take what is offered",
                "Nothing defends the knight. Capture it before it jumps to d3.",
                solution = "Bxe5", hint = "Your bishop on b2 sees all the way to e5.",
                success = "A free piece, and the threat is gone. Checks, captures and threats, every move.",
            ),
        )
        lesson(
            "counting", BEGINNER, "Counting attackers and defenders", "Who wins the fight for a square",
            study(
                "r4rk1/ppq2ppp/5n2/3p4/8/2N5/PPP2PPP/R2Q1RK1 w - - 0 1", "Two against one",
                "Black's d5-pawn is attacked twice, by the knight and the queen, and defended once, by the knight on f6. When attackers outnumber defenders, the target falls. Start the exchange with the cheapest attacker.",
                highlights = "d5", arrows = "c3d5 d1d5 f6d5",
            ),
            puzzle(
                "r4rk1/ppq2ppp/5n2/3p4/8/2N5/PPP2PPP/R2Q1RK1 w - - 0 1", "Win the pawn",
                "Capture on d5 in the right order.",
                solution = "Nxd5 Nxd5 Qxd5", hint = "The knight goes first; the queen last.",
                success = "A pawn up. Taking first with the queen would have lost it to the knight.",
            ),
        )
        lesson(
            "removing-defender", INTERMEDIATE, "Removing the defender", "Take away the guard, then the prize",
            study(
                "2r2rk1/pp1b1ppp/1q2pn2/6B1/8/2N5/PPP2PPP/R2Q1RK1 w - - 0 1", "One guard",
                "The bishop on d7 is attacked by White's queen and defended only by the knight on f6. Remove the knight, and the bishop has no one left to protect it.",
                highlights = "d7 f6", arrows = "g5f6 d1d7",
            ),
            puzzle(
                "2r2rk1/pp1b1ppp/1q2pn2/6B1/8/2N5/PPP2PPP/R2Q1RK1 w - - 0 1", "Capture the guard",
                "Win a piece.",
                solution = "Bxf6 gxf6 Qxd7", hint = "Which black piece defends d7?",
                success = "Bishop for knight, then the bishop on d7 falls. Ask of every piece: what is it guarding?",
            ),
        )
        lesson(
            "double-attack", INTERMEDIATE, "The queen's double attack", "Check one thing, take another",
            puzzle(
                "r1b3k1/p3q1pp/8/8/8/8/PP3PPP/R2Q2K1 w - - 0 1", "Check and capture",
                "The queen attacks in eight directions at once. Find a check that also hits something loose.",
                solution = "Qd5+ Kh8 Qxa8", hint = "The diagonal from d5 reaches both g8 and a8.",
                success = "Check on one diagonal, the rook on the other. The king's move comes first, then the rook falls.",
            ),
        )
    }

    val lessons: List<Lesson> = direct + forcing + material
}
