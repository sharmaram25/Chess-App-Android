package app.ivory.chess.domain.learn

import app.ivory.chess.domain.learn.LessonCategory.CLASSICS
import app.ivory.chess.domain.learn.Level.ADVANCED
import app.ivory.chess.domain.learn.Level.BEGINNER
import app.ivory.chess.domain.learn.Level.INTERMEDIATE
import app.ivory.chess.domain.learn.Level.MASTER

internal object ClassicsContent {
    val lessons: List<Lesson> = group(CLASSICS, "The romantic age") {
        lesson(
            "immortal-game", INTERMEDIATE, "The Immortal Game", "Adolf Anderssen, London 1851",
            line(
                "Anderssen vs Kieseritzky",
                "A casual game played during the first international tournament. White gives away a bishop, both rooks and the queen, and mates with the three minor pieces left.",
                "e4 e5 f4 {The King's Gambit: a pawn for the open f-file and quick development.} exf4 Bc4 Qh4+ {The king must move and loses the right to castle.} Kf1 b5 " +
                    "{The Bryan Countergambit: Black returns the pawn to deflect the bishop.} Bxb5 Nf6 Nf3 Qh6 d3 Nh5 Nh4 Qg5 Nf5 c6 g4 " +
                    "{Another pawn offered, to drive the knight back.} Nf6 Rg1 {The rook will be given away too.} cxb5 h4 Qg6 h5 Qg5 Qf3 Ng8 " +
                    "{Black's pieces are back home; White has developed everything.} Bxf4 Qf6 Nc3 Bc5 Nd5 Qxb2 Bd6 {Letting both rooks go.} Bxg1 e5 " +
                    "{Shutting the queen off from the kingside.} Qxa1+ Ke2 Na6 Nxg7+ Kd8 Qf6+ {The last sacrifice.} Nxf6 Be7# " +
                    "{Bishop, knight and knight mate against an army. Activity is worth more than material.}",
            ),
        )
        lesson(
            "evergreen-game", ADVANCED, "The Evergreen Game", "Adolf Anderssen, Berlin 1852",
            line(
                "Anderssen vs Dufresne",
                "Named by Steinitz as the evergreen in Anderssen's laurel wreath. The finish is a cascade of sacrifices along the open e- and d-files.",
                "e4 e5 Nf3 Nc6 Bc4 Bc5 b4 {The Evans Gambit.} Bxb4 c3 Ba5 d4 exd4 O-O {Development before material.} d3 Qb3 Qf6 e5 Qg6 Re1 Nge7 Ba3 " +
                    "{The bishop rakes e7, where the black king lives.} b5 Qxb5 Rb8 Qa4 Bb6 Nbd2 Bb7 Ne4 Qf5 Bxd3 Qh5 Nf6+ {The first sacrifice opens the g-file for Black, and lines for White.} " +
                    "gxf6 exf6 Rg8 Rad1 {Quiet, and deadly: every white piece now points at the king.} Qxf3 Rxe7+ Nxe7 Qxd7+ {The queen goes too.} Kxd7 " +
                    "Bf5+ {Double check: bishop and rook.} Ke8 Bd7+ Kf8 Bxe7# {Open files and a king left in the centre.}",
            ),
        )
        lesson(
            "reti-tartakower", BEGINNER, "Réti vs Tartakower", "Vienna 1910: eleven moves",
            line(
                "A queen sacrifice and a double check",
                "Short enough to remember, and a lesson in why the king belongs out of the centre.",
                "e4 c6 d4 d5 Nc3 dxe4 Nxe4 Nf6 Qd3 e5 {Black strikes at the centre before castling.} dxe5 Qa5+ Bd2 Qxe5 O-O-O " +
                    "{White offers the knight, and the d-file is now White's.} Nxe4 Qd8+ {The queen is given away to drag the king onto the open file.} Kxd8 " +
                    "Bg5+ {Double check from the bishop and the rook.} Kc7 Bd8# {If 10...Ke8 then Rd8 is mate.}",
            ),
        )
        lesson(
            "steinitz-bardeleben", INTERMEDIATE, "Steinitz vs von Bardeleben", "Hastings 1895: the rook that would not be taken",
            line(
                "Check after check on the seventh",
                "Black's king never castled. Steinitz offers his rook again and again; it can never be taken without losing the queen or being mated.",
                "e4 e5 Nf3 Nc6 Bc4 Bc5 c3 Nf6 d4 exd4 cxd4 Bb4+ Nc3 d5 exd5 Nxd5 O-O Be6 Bg5 Be7 Bxd5 Bxd5 Nxd5 Qxd5 Bxe7 Nxe7 Re1 f6 Qe2 Qd7 Rac1 c6 " +
                    "d5 {A pawn sacrifice to open lines to the uncastled king.} cxd5 Nd4 Kf7 Ne6 Rhc8 Qg4 g6 Ng5+ Ke8 Rxe7+ {The rook cannot be taken: Kxe7 Re1+ and the attack wins.} " +
                    "Kf8 Rf7+ Kg8 Rg7+ Kh8 Rxh7+ {Von Bardeleben left the hall without resigning; Steinitz showed the mate in ten to the spectators.}",
            ),
        )
        lesson(
            "lasker-bauer", ADVANCED, "Lasker's double bishop sacrifice", "Emanuel Lasker vs Johann Bauer, Amsterdam 1889",
            line(
                "Two bishops on h7 and g7",
                "The first famous example of a pattern now named after Lasker: both bishops are given up to strip the king bare.",
                "f4 d5 e3 Nf6 b3 e6 Bb2 Be7 Bd3 b6 Nc3 Bb7 Nf3 Nbd7 O-O O-O Ne2 c5 Ng3 Qc7 Ne5 Nxe5 Bxe5 Qc6 Qe2 a6 Nh5 Nxh5 " +
                    "Bxh7+ {The first bishop.} Kxh7 Qxh5+ Kg8 Bxg7 {And the second.} Kxg7 Qg4+ Kh7 Rf3 {The rook swings over to the h-file.} e5 Rh3+ Qh6 Rxh6+ Kxh6 " +
                    "Qd7 {The point: a fork of both bishops wins the material back with interest.} Bf6 Qxb7 Kg7 Rf1 Rab8 Qd7 Rfd8 Qg4+ Kf8 fxe5 Bg7 e6 Rb7 Qg6 f6 " +
                    "Rxf6+ Bxf6 Qxf6+ Ke8 Qh8+ Ke7 Qg7+ Kxe6 Qxb7 Rd6 Qxa6 d4 exd4 cxd4 h4 d3 Qxd3 {Black resigned.}",
            ),
        )
    } + group(CLASSICS, "The modern masters") {
        lesson(
            "game-of-the-century", ADVANCED, "The Game of the Century", "Donald Byrne vs Bobby Fischer, New York 1956",
            line(
                "Thirteen-year-old Fischer",
                "Fischer gives up his queen for a whirlwind of discovered checks, and his minor pieces hunt the white king down.",
                "Nf3 Nf6 c4 g6 Nc3 Bg7 d4 O-O Bf4 d5 Qb3 dxc4 Qxc4 c6 e4 Nbd7 Rd1 Nb6 Qc5 Bg4 Bg5 Na4 " +
                    "{A bolt from the blue: if Nxa4 then Nxe4 with a strong attack.} Qa3 Nxc3 bxc3 Nxe4 Bxe7 Qb6 Bc4 Nxc3 Bc5 Rfe8+ Kf1 " +
                    "Be6 {The famous move: the queen is left to be taken.} Bxb6 Bxc4+ {The windmill begins.} Kg1 Ne2+ Kf1 Nxd4+ Kg1 Ne2+ Kf1 Nc3+ Kg1 axb6 " +
                    "{Black has a rook, two bishops and a pawn for the queen, and White's pieces are tangled.} Qb4 Ra4 Qxb6 Nxd1 h3 Rxa2 Kh2 Nxf2 Re1 Rxe1 Qd8+ Bf8 " +
                    "Nxe1 Bd5 Nf3 Ne4 Qb8 b5 h4 h5 Ne5 Kg7 Kg1 Bc5+ Kf1 Ng3+ Ke1 Bb4+ Kd1 Bb3+ Kc1 Ne2+ Kb1 Nc3+ Kc1 Rc2# " +
                    "{A mate by bishops, knight and rook against a queen that never got back.}",
            ),
        )
        lesson(
            "kasparov-topalov", MASTER, "Kasparov's Immortal", "Garry Kasparov vs Veselin Topalov, Wijk aan Zee 1999",
            line(
                "The king hunt across the board",
                "Kasparov gives a rook on d4 and drives the black king from b8 all the way to the first rank.",
                "e4 d6 d4 Nf6 Nc3 g6 Be3 Bg7 Qd2 c6 f3 b5 Nge2 Nbd7 Bh6 Bxh6 Qxh6 Bb7 a3 e5 O-O-O Qe7 Kb1 a6 Nc1 O-O-O Nb3 exd4 Rxd4 c5 Rd1 Nb6 g3 Kb8 Na5 Ba8 Bh3 d5 " +
                    "Qf4+ Ka7 Rhe1 d4 Nd5 Nbxd5 exd5 Qd6 Rxd4 {The rook sacrifice that began it all.} cxd4 Re7+ Kb6 Qxd4+ Kxa5 b4+ Ka4 " +
                    "{The king is dragged up the board.} Qc3 Qxd5 Ra7 Bb7 Rxb7 Qc4 Qxf6 Kxa3 Qxa6+ Kxb4 c3+ Kxc3 Qa1+ Kd2 Qb2+ Kd1 " +
                    "{From b8 to d1.} Bf1 Rd2 Rd7 Rxd7 Bxc4 bxc4 Qxh8 Rd3 Qa8 c3 Qa4+ Ke1 f4 f5 Kc1 Rd2 Qa7 {Black resigned.}",
            ),
        )
        lesson(
            "botvinnik-capablanca", MASTER, "Botvinnik vs Capablanca", "AVRO 1938: the bishop sacrifice on a3",
            line(
                "A passed pawn and a queen sacrifice",
                "A future world champion against a former one. Botvinnik's central pawns roll forward, and a famous bishop sacrifice clears the way for a passed pawn.",
                "d4 Nf6 c4 e6 Nc3 Bb4 e3 d5 a3 Bxc3+ bxc3 c5 cxd5 exd5 Bd3 O-O Ne2 b6 O-O Ba6 Bxa6 Nxa6 Bb2 Qd7 a4 Rfe8 Qd3 c4 Qc2 Nb8 Rae1 Nc6 " +
                    "Ng3 Na5 f3 Nb3 e4 {While Black wins a pawn on the queenside, White strikes in the centre.} Qxa4 e5 Nd7 Qf2 g6 f4 f5 exf6 Nxf6 f5 Rxe1 Rxe1 Re8 Re6 Rxe6 fxe6 " +
                    "{A passed pawn on e6, deep in Black's camp.} Kg7 Qf4 Qe8 Qe5 Qe7 Ba3 {The famous sacrifice: the bishop is given to deflect the queen from guarding e7.} Qxa3 " +
                    "Nh5+ gxh5 Qg5+ Kf8 Qxf6+ Kg8 e7 Qc1+ Kf2 Qc2+ Kg3 Qd3+ Kh4 Qe4+ Kxh5 Qe2+ Kh4 Qe4+ g4 Qe1+ Kh5 {The checks run out, and the pawn queens. Black resigned.}",
            ),
        )
        lesson(
            "deep-blue-kasparov", INTERMEDIATE, "Deep Blue vs Kasparov", "New York 1997, game six",
            line(
                "The machine wins the match",
                "The deciding game of the rematch. A known knight sacrifice in the Caro-Kann, and the world champion resigned after nineteen moves.",
                "e4 c6 d4 d5 Nc3 dxe4 Nxe4 Nd7 Ng5 Ngf6 Bd3 e6 N1f3 h6 {Known to lose to the sacrifice that follows.} Nxe6 " +
                    "{The knight for a pawn and a king that cannot castle.} Qe7 O-O fxe6 Bg6+ Kd8 Bf4 b5 a4 Bb7 Re1 Nd5 Bg3 Kc8 axb5 cxb5 Qd3 Bc6 " +
                    "Bf5 {Another piece offered.} exf5 Rxe7 Bxe7 c4 {Kasparov resigned: the c-file is opening on his king, and his pieces cannot help.}",
            ),
        )
        lesson(
            "rotlewi-rubinstein", ADVANCED, "Rubinstein's Immortal", "Georg Rotlewi vs Akiba Rubinstein, Lodz 1907",
            line(
                "Bishops on the long diagonals",
                "Rubinstein's two bishops aim at the white king; when the lines open he gives a queen and both rooks to land a crushing blow.",
                "d4 d5 Nf3 e6 e3 c5 c4 Nc6 Nc3 Nf6 dxc5 Bxc5 a3 a6 b4 Bd6 Bb2 O-O Qd2 Qe7 Bd3 dxc4 Bxc4 b5 Bd3 Rd8 Qe2 Bb7 O-O Ne5 Nxe5 Bxe5 f4 Bc7 e4 Rac8 " +
                    "e5 Bb6+ Kh1 Ng4 {The knight joins, eyeing h2.} Be4 Qh4 {The queen offers herself.} g3 Rxc3 {Ignoring it.} gxh4 Rd2 {A second rook sacrifice.} " +
                    "Qxd2 Bxe4+ Qg2 Rh3 {Mate on h2 cannot be stopped. White resigned.}",
            ),
        )
        lesson(
            "adams-torre", INTERMEDIATE, "Adams vs Torre", "New Orleans 1920: the back rank, again and again",
            line(
                "Deflection after deflection",
                "Black's queen must guard e8 and Black's rook c8. White offers the queen four times in a row until one of the guards gives way.",
                "e4 e5 Nf3 d6 d4 exd4 Qxd4 Nc6 Bb5 Bd7 Bxc6 Bxc6 Nc3 Nf6 O-O Be7 Nd5 Bxd5 exd5 O-O Bg5 c6 c4 cxd5 cxd5 Re8 Rfe1 a5 Re2 Rc8 Rae1 Qd7 " +
                    "Bxf6 Bxf6 Qg4 {The first offer: Qxg4 Rxe8+ mates.} Qb5 Qc4 {Again.} Qd7 Qc7 {And again.} Qb5 a4 Qxa4 Re4 {The fourth time.} Qb5 " +
                    "Qxb7 {The queen can no longer keep both e8 and the rook. Black resigned.}",
            ),
        )
        lesson(
            "short-timman", ADVANCED, "Short's king walk", "Nigel Short vs Jan Timman, Tilburg 1991",
            line(
                "The king joins the attack",
                "With the board locked down, White's king marches from g1 to h6 to help deliver mate.",
                "e4 Nf6 e5 Nd5 d4 d6 Nf3 g6 Bc4 Nb6 Bb3 Bg7 Qe2 Nc6 O-O O-O h3 a5 a4 dxe5 dxe5 Nd4 Nxd4 Qxd4 Re1 e6 Nd2 Nd5 Nf3 Qc5 Qe4 Qb4 " +
                    "Bc4 Nb6 b3 Nxc4 bxc4 Re8 Rd1 Qc5 Qh4 b6 Be3 Qc6 Bh6 Bh8 Rd8 Bb7 Rad1 Bg7 R8d7 Rf8 Bxg7 Kxg7 R1d4 Rae8 Qf6+ Kg8 " +
                    "h4 h5 Kh2 {The march begins.} Rc8 Kg3 Rce8 Kf4 Bc8 Kg5 {Kh6 and Qg7 mate are coming. Black resigned.}",
            ),
        )
    } + group(CLASSICS, "Masterpieces") {
        lesson(
            "opera-game", INTERMEDIATE, "The Opera Game", "Paul Morphy, Paris 1858",
            line(
                "Morphy vs Duke Karl & Count Isouard",
                "Played in a box at the Paris Opera. A perfect demonstration of rapid development and open lines.",
                "e4 e5 Nf3 d6 {The Philidor Defence.} d4 {Morphy strikes at once.} Bg4 dxe5 Bxf3 Qxf3 dxe5 " +
                    "Bc4 {Threatening Qxf7#.} Nf6 Qb3 {Double attack on f7 and b7.} Qe7 Nc3 {Development before greed.} c6 " +
                    "Bg5 {Every white piece is active.} b5 Nxb5 {A sacrifice to open lines.} cxb5 Bxb5+ Nbd7 " +
                    "O-O-O {The rook joins with deadly effect.} Rd8 Rxd7 {Another sacrifice.} Rxd7 Rd1 Qe6 Bxd7+ Nxd7 " +
                    "Qb8+ {The final queen sacrifice!} Nxb8 Rd8# {Mate with rook and bishop. Development beats material.}",
            ),
        )
    }
}
