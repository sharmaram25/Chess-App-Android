package app.ivory.chess.domain.learn

import app.ivory.chess.domain.learn.LessonCategory.POSITIONAL
import app.ivory.chess.domain.learn.Level.ADVANCED
import app.ivory.chess.domain.learn.Level.BEGINNER
import app.ivory.chess.domain.learn.Level.INTERMEDIATE
import app.ivory.chess.domain.learn.Level.MASTER

internal object PositionalContent {

    private const val ADVANCE_FRENCH = "rnbqkbnr/ppp2ppp/4p3/3pP3/3P4/8/PPP2PPP/RNBQKBNR b KQkq - 0 3"
    private const val CARLSBAD = "r1bq1rk1/pp2bppp/2p2n2/3p4/1P1P4/2N1PN2/P3BPPP/R2Q1RK1 w - - 0 1"

    private val pawns = group(POSITIONAL, "Pawn structure") {
        lesson(
            "iqp", ADVANCED, "Isolated queen's pawn", "Dynamic strength or static weakness",
            study(
                "r1bq1rk1/pp2bppp/2n1pn2/8/3P4/2NB1N2/PP3PPP/R1BQ1RK1 w - - 0 1", "The IQP",
                "White's d4 pawn has no neighbours on the c- or e-files. In the middlegame it grants space and the e5 outpost for attack; in the endgame it becomes a target. Black wants to blockade on d5 and trade pieces.",
                highlights = "d4 d5 e5",
            ),
        )
        lesson(
            "hanging-pawns", ADVANCED, "Hanging pawns", "Side by side, without support",
            study(
                "2rq1rk1/p3bppp/1p2pn2/8/2PP4/5N2/P3BPPP/2RQ1RK1 w - - 0 1", "c4 and d4",
                "Two connected pawns on half-open files. Together they control key squares and can advance with force, but if one is pushed or attacked carelessly, the other can be left weak.",
                highlights = "c4 d4",
            ),
        )
        lesson(
            "doubled-pawns", INTERMEDIATE, "Doubled pawns", "Two pawns on one file",
            study(
                "4k3/pp3ppp/8/8/8/2P5/P1P2PPP/4K3 w - - 0 1", "Doubled c-pawns",
                "Doubled pawns can't protect each other and are hard to advance. In return they often open files for rooks and control extra squares. Judge them case by case.",
                highlights = "c2 c3",
            ),
        )
        lesson(
            "backward-pawn", INTERMEDIATE, "Backward pawns", "Left behind its neighbours",
            study(
                "4k3/pp3ppp/3p4/2p1p3/4P3/8/PPP2PPP/4K3 w - - 0 1", "The d6 pawn",
                "Black's d6 pawn can't be supported by other pawns and the square in front of it, d5, is a hole. Occupy that square with a piece and pressure the pawn.",
                highlights = "d6 d5",
            ),
        )
        lesson(
            "passed-pawns", BEGINNER, "Passed pawns", "Outside, protected and connected",
            study(
                "8/5kpp/8/P7/8/8/5PPP/6K1 w - - 0 1", "Outside passed pawn",
                "A passed pawn has no enemy pawns in front of it or on neighbouring files. Far from the kings, it decoys the enemy king away while your king feasts elsewhere.",
                highlights = "a5",
            ),
            study(
                "4k3/p4ppp/8/3P4/2P5/8/5PPP/4K3 w - - 0 1", "Protected passed pawn",
                "Defended by another pawn, d5 can't be won by the king alone. Protected passers are a long-term trump.",
                highlights = "d5 c4",
            ),
            study(
                "4k3/5ppp/8/1PP5/8/8/5PPP/4K3 w - - 0 1", "Connected passed pawns",
                "Side by side, they advance together and protect each other. Two connected passers on the sixth beat a rook.",
                highlights = "b5 c5",
            ),
        )
        lesson(
            "pawn-chains", INTERMEDIATE, "Pawn chains", "Attack the base, not the head",
            study(
                ADVANCE_FRENCH, "The chain",
                "White's chain d4-e5 points at the kingside; Black's d5-e6 points at the queenside. Strike the BASE of the enemy chain (d4 with ...c5) because it holds everything up. ...f6 attacks the head.",
                highlights = "d4 e5", arrows = "c7c5 f7f6",
            ),
        )
        lesson(
            "pawn-islands", BEGINNER, "Pawn islands", "Fewer islands, fewer weaknesses",
            study(
                "4k3/pp3ppp/8/8/8/8/P1P2PPP/4K3 w - - 0 1", "Counting islands",
                "A group of connected pawns is an island. White has three (a2, c2, f2-h2), Black has two. Each island's edges are weaknesses, so fewer islands is usually better.",
                highlights = "a2 c2",
            ),
        )
        lesson(
            "pawn-majority", INTERMEDIATE, "Pawn majorities", "Create a passed pawn",
            study(
                "4k3/pp3ppp/4p3/8/8/8/PPP2PPP/4K3 w - - 0 1", "Queenside majority",
                "White has three queenside pawns against two; Black has four kingside pawns against three. Advance your majority to create a passed pawn. A queenside majority is especially valuable when both sides castled kingside.",
                highlights = "a2 b2 c2",
            ),
        )
        lesson(
            "minority-attack", ADVANCED, "Minority attack and Carlsbad", "Two pawns attacking three",
            study(
                CARLSBAD, "The Carlsbad structure",
                "Arising from the Queen's Gambit Exchange. White pushes the b-pawn to b5 to break up Black's c6-d5 chain, leaving a weak pawn on c6 or d5.",
                highlights = "c6 d5", arrows = "b4b5",
            ),
        )
        lesson(
            "pawn-breaks", INTERMEDIATE, "Pawn breaks and levers", "Open the position on your terms",
            study(
                ADVANCE_FRENCH, "Levers",
                "A lever is a pawn move that attacks an enemy pawn, offering an exchange. In the French, ...c5 and ...f6 are Black's breaks. Choosing the right break at the right moment is the heart of planning.",
                arrows = "c7c5 f7f6",
            ),
        )
        lesson(
            "pawn-storm", ADVANCED, "Pawn storms", "When kings castle on opposite sides",
            study(
                "r4rk1/pp2bppp/2n1bn2/q7/6PP/2N1BN2/PPPQ1P2/2KR3R w - - 0 1", "Storm the king",
                "With kings on opposite wings, pawns become battering rams: g4-g5 and h4-h5 open files toward the enemy king. Speed matters more than material.",
                arrows = "g4g5 h4h5",
            ),
        )
        lesson(
            "maroczy", MASTER, "Maroczy Bind", "Clamp the d5 square",
            study(
                "r1bqk2r/pp1pppbp/2n2np1/8/2PNP3/2N5/PP3PPP/R1BQKB1R w KQkq - 1 7", "The bind",
                "Pawns on c4 and e4 smother Black's ...d5 and ...b5 breaks. Black must play patiently with ...d6, ...a5 and piece pressure on the dark squares.",
                highlights = "c4 e4 d5",
            ),
        )
        lesson(
            "stonewall", ADVANCED, "Stonewall structure", "A wall of pawns on light squares",
            study(
                "rnbq1rk1/pp4pp/2pbpn2/3p1p2/2PP4/5NP1/PP2PPBP/RNBQ1RK1 w - - 0 7", "Dutch Stonewall",
                "Pawns on c6, d5, e6 and f5 grip e4, which becomes a home for Black's knight. The price: the e5 square and a passive light-squared bishop.",
                highlights = "e4 e5",
            ),
        )
        lesson(
            "boleslavsky-hole", MASTER, "Boleslavsky hole", "The d5 weakness in the Sicilian",
            study(
                "rnbqkb1r/1p3ppp/p2p1n2/4p3/4P3/1NN5/PPP1BPPP/R1BQK2R b KQkq - 1 7", "d5",
                "After ...e5 Black's d-pawn is backward and d5 can never be covered by a pawn. Boleslavsky showed Black's activity compensates, as long as White can't plant a piece on d5 for good.",
                highlights = "d5 d6",
            ),
        )
    }

    private val pieces = group(POSITIONAL, "Piece activity") {
        lesson(
            "outposts", INTERMEDIATE, "Outposts", "A home no pawn can attack",
            study(
                "r4rk1/pp3ppp/3p4/2pNp3/2P1P3/8/PP3PPP/R4RK1 w - - 0 1", "Knight on d5",
                "No black pawn can ever attack d5. A knight there dominates the board and can't be chased away.",
                highlights = "d5",
            ),
        )
        lesson(
            "good-bad-bishop", INTERMEDIATE, "Good and bad bishops", "Bishops and their own pawns",
            study(
                "4k3/5b2/3p4/2pPp3/2P1P3/8/4B3/4K3 w - - 0 1", "Bad versus good",
                "White's pawns stand on light squares, so the light-squared e2 bishop is 'bad', staring at its own pawns. Black's light bishop is 'good': its pawns are on dark squares, leaving its diagonals open.",
                highlights = "e2 f7",
            ),
        )
        lesson(
            "bishop-pair", INTERMEDIATE, "The bishop pair", "Two bishops cover every square",
            study(
                "4k3/pp3ppp/8/8/8/8/PP2BBPP/4K3 w - - 0 1", "Two bishops",
                "Together they control both colours and sweep across open boards. In open positions they are worth about an extra half pawn.",
                highlights = "e2 f2",
            ),
        )
        lesson(
            "opposite-bishops", ADVANCED, "Opposite and same-coloured bishops", "Attack in the middlegame, draw in the endgame",
            study(
                "4k3/5p2/4b3/8/8/2B5/5P2/4K3 w - - 0 1", "Opposite colours",
                "Each bishop rules squares the other can never touch. In an attack this is a weapon (the defender can't oppose your bishop); in a pure endgame it is famously drawish.",
                highlights = "c3 e6",
            ),
            study(
                "4k3/5p2/8/3b4/8/3B4/5P2/4K3 w - - 0 1", "Same colour",
                "With same-coloured bishops, pawns on that colour can be attacked and the bishops can be traded. Endgames are much more winnable.",
                highlights = "d3 d5",
            ),
        )
        lesson(
            "fianchetto", BEGINNER, "The fianchetto", "A bishop on the long diagonal",
            study(
                "rnbqkbnr/pppppppp/8/8/8/5NP1/PPPPPPBP/RNBQK2R w KQkq - 0 1", "Long diagonal",
                "g3 and Bg2 put the bishop on the longest diagonal, pressing on the centre and the far queenside while guarding the king.",
                arrows = "g2a8",
            ),
        )
        lesson(
            "rooks", BEGINNER, "Rooks: open files and the seventh", "Activate your heaviest pieces",
            study(
                "2r3k1/pp3ppp/4p3/8/8/4P3/PP3PPP/2R3K1 w - - 0 1", "Open files",
                "A file with no pawns is a highway. Whoever controls the open file can invade.",
                arrows = "c1c7",
            ),
            study(
                "6k1/pp1R1ppp/8/8/8/8/5PPP/6K1 w - - 0 1", "Rook on the seventh",
                "On the seventh rank a rook attacks pawns from the side and pins the king to its back rank.",
                highlights = "b7 f7 a7",
            ),
            study(
                "5rk1/ppp2ppp/8/8/8/8/PPP2PPP/4R1K1 w - - 0 1", "Rook lift",
                "A rook can climb the third rank and swing toward the enemy king: Re3 and Rh3 or Rg3.",
                arrows = "e1e3 e3h3",
            ),
        )
        lesson(
            "overprotection", ADVANCED, "Overprotection", "Nimzowitsch's secret",
            study(
                "r2qkb1r/pp1n1ppp/2n1p3/3pP3/3P4/5N2/PP2QPPP/RNB1R1K1 w - - 0 1", "Guard the strong point",
                "Defend a key square (e5) more times than needed. The defending pieces then stand well 'by accident' whatever happens there.",
                highlights = "e5",
            ),
        )
        lesson(
            "coordination", INTERMEDIATE, "Coordination and harmony", "Pieces that work together",
            study(
                "r1bq1rk1/pppp1ppp/2n2n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQ1RK1 w - - 0 1", "Teamwork",
                "Pieces gain power when they support each other and share targets. Ask of every piece: what does it do, and who helps it?",
                arrows = "c4f7 f3e5 c3d5",
            ),
        )
        lesson(
            "domination", MASTER, "Domination", "Leave a piece without squares",
            study(
                "4k2b/6p1/8/4N3/8/8/8/4K3 w - - 0 1", "Imprisoned bishop",
                "A dominated piece has no safe moves. The h8 bishop is locked behind its own g7 pawn; the knight and king can attack it at leisure.",
                highlights = "h8 g7",
            ),
        )
        lesson(
            "knight-rim", BEGINNER, "A knight on the rim is dim", "Centralise your knights",
            study(
                "4k3/pp4pp/8/8/3N4/N7/PP4PP/4K3 w - - 0 1", "Rim versus centre",
                "The d4 knight reaches eight squares; the a3 knight only four. Knights need central posts.",
                highlights = "a3 d4",
            ),
        )
    }

    private val principles = group(POSITIONAL, "Space & principles") {
        lesson(
            "centre", BEGINNER, "Classical and hypermodern centres", "Occupy or control",
            study(
                "rnbqkbnr/ppp2ppp/8/3pp3/3PP3/8/PPP2PPP/RNBQKBNR w KQkq - 0 3", "Classical",
                "Occupy the centre with pawns: d4, d5, e4 and e5 are the high ground.",
                highlights = "d4 d5 e4 e5",
            ),
            line(
                "Hypermodern", "Control the centre from a distance with fianchettoed bishops and knights, then strike at the opponent's pawns.",
                "Nf3 Nf6 c4 g6 g3 Bg7 Bg2 O-O O-O d6",
            ),
        )
        lesson(
            "opening-principles", BEGINNER, "Opening principles", "Develop, castle, connect",
            study(
                "r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4", "Develop with purpose",
                "Knights and bishops off the back rank before moving any piece twice. Keep the queen home early: she becomes a target.",
                arrows = "g1f3 f1c4 b8c6 g8f6",
            ),
            study(
                "r1bq1rk1/pppp1ppp/2n2n2/2b1p3/2B1P3/3P1N2/PPP2PPP/RNBQ1RK1 w - - 2 6", "Castle early",
                "Castling hides the king and connects the rooks. Aim to castle within the first ten moves.",
                highlights = "g1 g8",
            ),
        )
        lesson(
            "prophylaxis", ADVANCED, "Prophylaxis", "Stop the plan before it starts",
            study(
                "r4rk1/pp3ppp/8/8/8/8/PP3PPP/R4RK1 w - - 0 1", "Ask what they want",
                "Before your own plan, ask: what does my opponent want? A quiet move like h3, making luft against back-rank mates, can be worth more than an attack. Petrosian built a career on it.",
                arrows = "h2h3",
            ),
        )
        lesson(
            "restriction", ADVANCED, "Restriction and space", "Take squares away",
            study(
                ADVANCE_FRENCH, "Space advantage",
                "White's e5 pawn takes f6 and d6 from Black's pieces: the g8 knight has no natural square. More space means more room to manoeuvre; the cramped side must break free.",
                highlights = "f6 d6 e5",
            ),
        )
        lesson(
            "zugzwang", ADVANCED, "Zugzwang", "The obligation to move",
            study(
                "4k3/8/3K4/3P4/8/8/8/8 b - - 0 1", "Forced to give way",
                "Black would love to pass, but must move: any king step lets White's king advance and escort the pawn. When every move worsens your position, you are in zugzwang.",
                highlights = "e8 d6",
            ),
        )
        lesson(
            "blockade", ADVANCED, "Blockade", "Stop the passed pawn",
            study(
                "4k3/8/8/3p4/3N4/8/8/4K3 w - - 0 1", "The ideal blockader",
                "Nimzowitsch: a passed pawn must be restrained, blockaded, then destroyed. Knights blockade best because they still control squares from the blockading post.",
                highlights = "d4 d5",
            ),
        )
        lesson(
            "weak-squares", ADVANCED, "Weak squares and colour complexes", "Holes around the king",
            study(
                "r1bq1rk1/ppp2p1p/2np1np1/4p3/2B1P3/2NP1N2/PPP2PPP/R2Q1RK1 w - - 0 1", "Dark-square weakness",
                "Black has pushed ...g6 and lost the dark-squared bishop: f6, g7 and h6 can no longer be defended by it. A white queen and knight on those squares would be devastating.",
                highlights = "h6 g7 f6",
            ),
        )
        lesson(
            "initiative-tempo", INTERMEDIATE, "Initiative and tempo", "Make threats, gain time",
            line(
                "Gaining tempo", "Developing with threats forces the opponent to react, gaining time.",
                "e4 d5 exd5 Qxd5 Nc3 {Develops AND attacks the queen: a tempo gained.} Qa5 d4 Nf6 Nf3",
            ),
            line(
                "Seizing the initiative", "The side making threats dictates the game.",
                "e4 e5 Nf3 Nc6 Bc4 Nf6 Ng5 {Immediately attacking f7: Black must defend.} d5 exd5 Na5",
            ),
        )
        lesson(
            "two-weaknesses", MASTER, "Principle of two weaknesses", "Stretch the defence",
            study(
                "8/p4kpp/8/8/8/6P1/P4PKP/1R6 w - - 0 1", "Two fronts",
                "One weakness can usually be defended. Create a second one far away and the defender's pieces can't cover both. Attack on one wing, then switch.",
                highlights = "a7 g7",
            ),
        )
        lesson(
            "tension", ADVANCED, "Maintaining tension", "To take is a mistake",
            study(
                "r1bqkbnr/pppp1ppp/2n5/4p3/3PP3/5N2/PPP2PPP/RNBQKB1R b KQkq - 0 3", "Hold your nerve",
                "When pawns face off, the side that captures often releases the pressure and helps the opponent develop. Keep the tension until capturing gains something concrete.",
                arrows = "e5d4",
            ),
        )
        lesson(
            "exchanges", ADVANCED, "Strategic exchanges", "Trade bad pieces for good ones",
            study(
                ADVANCE_FRENCH, "Swap the bad bishop",
                "Black's c8 bishop is hemmed in by its own pawns. Plans with ...b6 and ...Ba6 aim to trade it for White's good bishop. Every exchange should improve your position.",
                arrows = "b7b6 c8a6",
            ),
            puzzle(
                "3r2k1/5pp1/7p/8/8/8/5PPP/3RR1K1 w - - 0 1", "Simplify when ahead",
                "You are a rook up. Trade the remaining rooks to reach an easily won endgame.",
                solution = "Rxd8+", hint = "Capture with check.",
                success = "When ahead in material, trade pieces, not pawns.",
            ),
        )
    }

    val lessons: List<Lesson> = pawns + pieces + principles
}
