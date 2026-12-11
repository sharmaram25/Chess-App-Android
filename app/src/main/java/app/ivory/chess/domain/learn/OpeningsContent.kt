package app.ivory.chess.domain.learn

import app.ivory.chess.domain.learn.LessonCategory.OPENINGS
import app.ivory.chess.domain.learn.Level.ADVANCED
import app.ivory.chess.domain.learn.Level.BEGINNER
import app.ivory.chess.domain.learn.Level.INTERMEDIATE
import app.ivory.chess.domain.learn.Level.MASTER

internal object OpeningsContent {

    private val openGames = group(OPENINGS, "Open Games · 1.e4 e5") {
        lesson(
            "ruy-lopez", INTERMEDIATE, "Ruy Lopez", "The Spanish Game: slow, lasting pressure",
            line(
                "Closed Ruy Lopez", "The most respected 1.e4 e5 opening. White pressures the knight that defends e5 and builds a long-term bind.",
                "e4 e5 Nf3 {Attacks e5.} Nc6 {Defends it.} Bb5 {Hits the defender of e5.} a6 {The Morphy Defence asks the bishop its intentions.} " +
                    "Ba4 Nf6 O-O {e4 is indirectly protected.} Be7 Re1 {Supports e4, prepares c3 and d4.} b5 Bb3 d6 c3 {Prepares d4 to build the ideal centre.} O-O",
            ),
            line(
                "Berlin Defence", "Kramnik's wall: Black heads for an early queenless middlegame that is notoriously hard to crack.",
                "e4 e5 Nf3 Nc6 Bb5 Nf6 {The Berlin.} O-O Nxe4 {Black grabs the pawn, knowing it can return it.} d4 Nd6 Bxc6 dxc6 dxe5 Nf5 " +
                    "Qxd8+ Kxd8 {The Berlin endgame: Black has the bishop pair, White a kingside majority.}",
            ),
            line(
                "Exchange Variation", "White gives up the bishop to damage Black's pawns, playing for a better endgame.",
                "e4 e5 Nf3 Nc6 Bb5 a6 Bxc6 dxc6 {Doubled c-pawns, but Black gets the bishop pair.} O-O f6 {Solidly protecting e5.}",
            ),
        )
        lesson(
            "italian", BEGINNER, "Italian Game", "Giuoco Piano, Evans Gambit, Fried Liver",
            line(
                "Giuoco Piano", "The 'quiet game': both sides develop quickly and aim at the weak f-pawn.",
                "e4 e5 Nf3 Nc6 Bc4 {The Italian bishop eyes f7.} Bc5 c3 {Prepares d4 or a slow d3.} Nf6 d3 {The modern Giuoco Pianissimo.} d6 O-O O-O",
            ),
            line(
                "Evans Gambit", "A romantic pawn sacrifice for rapid development, a favourite of Morphy and Kasparov.",
                "e4 e5 Nf3 Nc6 Bc4 Bc5 b4 {The gambit pawn.} Bxb4 c3 {Gains time on the bishop.} Ba5 d4 {Central break with a lead in development.} exd4 O-O",
            ),
            line(
                "Fried Liver Attack", "If Black answers the Two Knights with ...Nxd5?, White sacrifices a knight on f7 and drags the king into the open.",
                "e4 e5 Nf3 Nc6 Bc4 Nf6 Ng5 {Attacks f7 twice.} d5 exd5 Nxd5 {Natural, but dangerous. ...Na5 is best.} " +
                    "Nxf7 {The sacrifice.} Kxf7 Qf3+ {The king must step forward.} Ke6 Nc3 {Piling on the pinned knight. Black's king is in grave danger.}",
            ),
        )
        lesson(
            "scotch", INTERMEDIATE, "Scotch Game", "Open the centre immediately",
            line(
                "Classical Scotch", "White strikes with d4 on move three, opening lines at once.",
                "e4 e5 Nf3 Nc6 d4 {Immediate central break.} exd4 Nxd4 {White has a free centre.} Bc5 {Hits the knight.} Be3 Qf6 {Piling up on d4.} c3 Nge7 {Black develops and will castle.}",
            ),
        )
        lesson(
            "kings-gambit", INTERMEDIATE, "King's Gambit", "The romantic sacrifice of the f-pawn",
            line(
                "Kieseritzky Gambit", "White gives a pawn to tear open the f-file. Wild play from the very first moves.",
                "e4 e5 f4 {The gambit.} exf4 {Accepted.} Nf3 {Stops ...Qh4+.} g5 {Black keeps the extra pawn.} h4 {Undermines the g5 pawn.} g4 Ne5 {The Kieseritzky.} Nf6",
            ),
        )
        lesson(
            "vienna", INTERMEDIATE, "Vienna Game", "Knight first, then f4",
            line(
                "Vienna Gambit", "White develops the queen's knight before committing, then offers the f-pawn.",
                "e4 e5 Nc3 {Supports a later f4.} Nf6 f4 {The Vienna Gambit.} d5 {The principled reply: counter in the centre.} fxe5 Nxe4 Nf3 Be7",
            ),
        )
        lesson(
            "petrov", INTERMEDIATE, "Petrov's Defence", "The Russian Game: symmetry and solidity",
            line(
                "Classical Petrov", "Black counterattacks e4 instead of defending e5, a solid choice of world champions.",
                "e4 e5 Nf3 Nf6 {Counterattack.} Nxe5 d6 {First kick the knight. Taking at once with ...Nxe4? loses to Qe2.} " +
                    "Nf3 Nxe4 d4 d5 Bd3 Nc6 O-O Be7",
            ),
        )
        lesson(
            "philidor", BEGINNER, "Philidor Defence", "Solid support for e5",
            line(
                "Hanham Variation", "Named after the 18th-century master. Black keeps a compact position behind the e5 pawn.",
                "e4 e5 Nf3 d6 {Defends e5 with a pawn.} d4 Nf6 Nc3 Nbd7 {The Hanham setup.} Bc4 Be7 O-O O-O",
            ),
        )
        lesson(
            "four-knights", BEGINNER, "Four Knights Game", "Classical, symmetrical development",
            line(
                "Spanish Four Knights", "All four knights come out before anything else: sound principles in action.",
                "e4 e5 Nf3 Nc6 Nc3 Nf6 Bb5 Bb4 O-O O-O d3 d6",
            ),
        )
        lesson(
            "bishops-opening", INTERMEDIATE, "Bishop's Opening", "Bishop first, keep options open",
            line(
                "Bishop's Opening", "White points at f7 before choosing a knight setup, often transposing to the Italian.",
                "e4 e5 Bc4 Nf6 {Hits e4.} d3 c6 {Prepares ...d5.} Nf3 d5 Bb3 Bd6",
            ),
        )
        lesson(
            "danish", INTERMEDIATE, "Danish Gambit", "Two pawns for a blistering attack",
            line(
                "Danish Gambit", "White offers two pawns for two raking bishops. Returning material with ...d5 is the sober antidote.",
                "e4 e5 d4 exd4 c3 {Gambit.} dxc3 Bc4 {A second pawn on offer.} cxb2 Bxb2 {Both bishops aim at Black's king.} d5 {Black gives a pawn back to free the position.}",
            ),
        )
        lesson(
            "ponziani", ADVANCED, "Ponziani Opening", "An early c3 to prepare d4",
            line(
                "Ponziani", "A rare but rich system where White aims to build a big pawn centre.",
                "e4 e5 Nf3 Nc6 c3 {Prepares d4.} Nf6 {Counterattacks e4 at once.} d4 Nxe4 d5 Ne7 Nxe5 Ng6",
            ),
        )
        lesson(
            "latvian", ADVANCED, "Latvian Gambit", "Black's most reckless gambit",
            line(
                "Latvian Gambit", "Black plays ...f5 on move two. Exciting, but objectively dubious.",
                "e4 e5 Nf3 f5 {The Latvian.} Nxe5 Qf6 d4 d6 Nc4 fxe4 {Black has activity, but the king is airy.}",
            ),
        )
        lesson(
            "elephant", ADVANCED, "Elephant Gambit", "...d5 counter-strike",
            line(
                "Elephant Gambit", "Black strikes back in the centre at once, offering a pawn for activity.",
                "e4 e5 Nf3 d5 exd5 e4 Qe2 {Pins the e-pawn.} Nf6 d3 Be7 dxe4 O-O",
            ),
        )
    }

    private val semiOpen = group(OPENINGS, "Semi-Open Games · 1.e4") {
        lesson(
            "sicilian-open", INTERMEDIATE, "Sicilian Defence: Open", "Najdorf, Dragon, Scheveningen, Sveshnikov, Kan, Taimanov",
            line(
                "Najdorf", "Fischer's and Kasparov's weapon. ...a6 controls b5 and keeps every option open.",
                "e4 c5 {Fights for d4 from the side.} Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6 {The Najdorf.} Be2 e5 Nb3 Be7",
            ),
            line(
                "Dragon", "Black fianchettoes the bishop along the long diagonal. Opposite-side castling and racing attacks follow.",
                "e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 g6 {The Dragon.} Be3 Bg7 f3 O-O Qd2 Nc6 {The Yugoslav Attack: White castles long and storms the h-file.}",
            ),
            line(
                "Scheveningen", "A small but flexible centre: pawns on d6 and e6.",
                "e4 c5 Nf3 e6 d4 cxd4 Nxd4 Nf6 Nc3 d6 {The Scheveningen 'small centre'.} Be2 Be7 O-O O-O",
            ),
            line(
                "Sveshnikov", "Black accepts a backward d-pawn and a hole on d5 in exchange for active pieces.",
                "e4 c5 Nf3 Nc6 d4 cxd4 Nxd4 Nf6 Nc3 e5 {The Sveshnikov.} Ndb5 d6 Bg5 a6 Na3 b5",
            ),
            line(
                "Kan", "A flexible setup with ...e6 and ...a6, delaying piece commitments.",
                "e4 c5 Nf3 e6 d4 cxd4 Nxd4 a6 {The Kan.} Bd3 Nf6 O-O Qc7",
            ),
            line(
                "Taimanov", "Quick ...Nc6 and ...Qc7, keeping the structure fluid.",
                "e4 c5 Nf3 e6 d4 cxd4 Nxd4 Nc6 {The Taimanov.} Nc3 Qc7 Be3 a6",
            ),
        )
        lesson(
            "sicilian-anti", INTERMEDIATE, "Sicilian Defence: Anti-Sicilians", "Alapin, Grand Prix, Closed, Smith-Morra",
            line(
                "Alapin", "2.c3 prepares d4 so White can recapture with a pawn.",
                "e4 c5 c3 {The Alapin.} Nf6 e5 Nd5 d4 cxd4 Nf3 Nc6 cxd4 d6",
            ),
            line(
                "Grand Prix Attack", "An aggressive f4 setup aimed at the kingside.",
                "e4 c5 Nc3 Nc6 f4 {The Grand Prix.} g6 Nf3 Bg7 Bc4 e6 f5 {A typical pawn lunge.}",
            ),
            line(
                "Closed Sicilian", "White keeps the centre closed and fianchettoes, Spassky's favourite.",
                "e4 c5 Nc3 Nc6 g3 g6 Bg2 Bg7 d3 d6 Be3 e6",
            ),
            line(
                "Smith-Morra Gambit", "A pawn for fast development and open lines.",
                "e4 c5 d4 cxd4 c3 {The gambit.} dxc3 Nxc3 Nc6 Nf3 d6 Bc4 e6 O-O Nf6",
            ),
        )
        lesson(
            "french", INTERMEDIATE, "French Defence", "Winawer, Classical, Tarrasch, Advance, Exchange",
            line(
                "Winawer", "Black pins the knight and accepts structural concessions for dynamic play.",
                "e4 e6 d4 d5 Nc3 Bb4 {The Winawer pin.} e5 c5 a3 Bxc3+ bxc3 Ne7 {White has the bishop pair, Black targets the doubled c-pawns.}",
            ),
            line(
                "Classical", "Black develops naturally with ...Nf6.",
                "e4 e6 d4 d5 Nc3 Nf6 Bg5 Be7 e5 Nfd7 Bxe7 Qxe7",
            ),
            line(
                "Tarrasch", "3.Nd2 avoids the Winawer pin.",
                "e4 e6 d4 d5 Nd2 {The Tarrasch.} c5 exd5 exd5 Ngf3 Nc6 {Black accepts an isolated pawn for free piece play.}",
            ),
            line(
                "Advance", "White gains space with e5; Black attacks the base of the chain with ...c5.",
                "e4 e6 d4 d5 e5 {The Advance.} c5 {Strike the base.} c3 Nc6 Nf3 Qb6 {Pressure on d4 and b2.}",
            ),
            line(
                "Exchange", "Symmetrical and simple: a quiet route to a level game.",
                "e4 e6 d4 d5 exd5 exd5 Nf3 Nf6 Bd3 Bd6",
            ),
        )
        lesson(
            "caro-kann", INTERMEDIATE, "Caro-Kann Defence", "Classical, Advance, Panov, Fantasy",
            line(
                "Classical", "Solid support for ...d5, and the light bishop gets out before ...e6.",
                "e4 c6 d4 d5 Nc3 dxe4 Nxe4 Bf5 {The point: the bishop develops actively.} Ng3 Bg6 h4 h6 Nf3 Nd7",
            ),
            line(
                "Advance", "White grabs space; Black develops the bishop outside the chain then plays ...c5.",
                "e4 c6 d4 d5 e5 Bf5 Nf3 e6 Be2 c5",
            ),
            line(
                "Panov-Botvinnik Attack", "White plays c4, often leading to isolated-pawn positions.",
                "e4 c6 d4 d5 exd5 cxd5 c4 {The Panov.} Nf6 Nc3 e6 Nf3 Be7",
            ),
            line(
                "Fantasy Variation", "An early f3 to support e4 at all costs.",
                "e4 c6 d4 d5 f3 {The Fantasy.} dxe4 fxe4 e5 Nf3 exd4 Bc4",
            ),
        )
        lesson(
            "scandinavian", BEGINNER, "Scandinavian Defence", "The Centre Counter: ...d5 at once",
            line(
                "Main line", "Black challenges e4 immediately and recaptures with the queen.",
                "e4 d5 exd5 Qxd5 Nc3 {Gains time on the queen.} Qa5 d4 Nf6 Nf3 c6 Bc4 Bf5",
            ),
            line(
                "Modern 2...Nf6", "Black delays recapturing to develop first.",
                "e4 d5 exd5 Nf6 d4 Nxd5 c4 Nb6",
            ),
        )
        lesson(
            "pirc", ADVANCED, "Pirc Defence", "Let White build, then strike",
            line(
                "Austrian Attack", "Black fianchettoes and invites a big centre, aiming to undermine it later.",
                "e4 d6 d4 Nf6 Nc3 g6 f4 {The Austrian Attack: maximum space.} Bg7 Nf3 O-O",
            ),
        )
        lesson(
            "modern", ADVANCED, "Modern Defence", "...g6 first, hypermodern flexibility",
            line(
                "Modern", "Similar to the Pirc but keeps the knight on g8 longer, sometimes expanding with ...b5.",
                "e4 g6 d4 Bg7 Nc3 d6 Be3 a6 Qd2 b5",
            ),
        )
        lesson(
            "alekhine", ADVANCED, "Alekhine's Defence", "Provoke the pawns forward",
            line(
                "Modern Variation", "Black lures White's pawns forward so they become targets.",
                "e4 Nf6 {Attacks e4 at once.} e5 Nd5 d4 d6 {Hit the overextended centre.} Nf3 Bg4 Be2 e6 O-O Be7",
            ),
        )
        lesson(
            "nimzowitsch-defence", ADVANCED, "Nimzowitsch Defence", "1...Nc6, the eccentric choice",
            line(
                "Nimzowitsch Defence", "Black develops the queen's knight first and plays against the centre.",
                "e4 Nc6 d4 d5 Nc3 dxe4 d5 Ne5",
            ),
        )
        lesson(
            "owen", ADVANCED, "Owen's Defence", "1...b6 and the long diagonal",
            line(
                "Owen's Defence", "Black fianchettoes the queen's bishop to pressure e4 from afar.",
                "e4 b6 d4 Bb7 Bd3 e6 Nf3 c5 c3 Nf6",
            ),
        )
    }

    private val closed = group(OPENINGS, "Closed Games · 1.d4") {
        lesson(
            "queens-gambit", BEGINNER, "Queen's Gambit", "Declined, Accepted, Tarrasch, Semi-Tarrasch, Chigorin, Albin",
            line(
                "Declined", "Black keeps the strong point d5 with ...e6. Rock-solid.",
                "d4 d5 c4 {The Queen's Gambit.} e6 {Declined.} Nc3 Nf6 Bg5 Be7 e3 O-O Nf3 h6 Bh4 b6 {The Tartakower.}",
            ),
            line(
                "Accepted", "Black takes the pawn, then gives it back for free development.",
                "d4 d5 c4 dxc4 {Accepted.} Nf3 Nf6 e3 e6 Bxc4 {Pawn regained.} c5 O-O a6",
            ),
            line(
                "Tarrasch", "Black accepts an isolated queen's pawn for active pieces.",
                "d4 d5 c4 e6 Nc3 c5 {The Tarrasch.} cxd5 exd5 Nf3 Nc6 g3 Nf6 Bg2 Be7 O-O O-O",
            ),
            line(
                "Semi-Tarrasch", "Black recaptures on d5 with a piece, avoiding the isolated pawn.",
                "d4 d5 c4 e6 Nc3 Nf6 Nf3 c5 cxd5 Nxd5 e4 Nxc3 bxc3 cxd4 cxd4 Bb4+ Bd2 Bxd2+ Qxd2 O-O",
            ),
            line(
                "Chigorin", "Black develops the knight in front of the c-pawn and plays for piece activity.",
                "d4 d5 c4 Nc6 {The Chigorin.} Nc3 dxc4 Nf3 Nf6 e4 Bg4",
            ),
            line(
                "Albin Countergambit", "Black answers the gambit with a gambit of its own.",
                "d4 d5 c4 e5 {The Albin.} dxe5 d4 {A cramping wedge.} Nf3 Nc6 g3 Be6",
            ),
        )
        lesson(
            "slav", INTERMEDIATE, "Slav & Semi-Slav", "...c6 supports d5 without blocking the bishop",
            line(
                "Slav", "The c8 bishop stays free to develop to f5 or g4.",
                "d4 d5 c4 c6 {The Slav.} Nf3 Nf6 Nc3 dxc4 a4 Bf5 e3 e6 Bxc4 Bb4",
            ),
            line(
                "Semi-Slav (Meran)", "Combining ...c6 and ...e6: one of the richest systems in chess.",
                "d4 d5 c4 c6 Nf3 Nf6 Nc3 e6 {The Semi-Slav.} e3 Nbd7 Bd3 dxc4 Bxc4 b5 {The Meran.}",
            ),
        )
        lesson(
            "kings-indian", ADVANCED, "King's Indian Defence", "Classical, Sämisch, Four Pawns, Fianchetto",
            line(
                "Classical", "Black lets White build a centre, then hits back with ...e5 and a kingside pawn storm.",
                "d4 Nf6 c4 g6 Nc3 Bg7 e4 d6 Nf3 O-O Be2 e5 {The thematic break.} O-O Nc6 d5 Ne7 {The Mar del Plata: racing attacks on opposite wings.}",
            ),
            line(
                "Sämisch", "f3 supports e4 and prepares Be3, Qd2 and a kingside pawn storm.",
                "d4 Nf6 c4 g6 Nc3 Bg7 e4 d6 f3 {The Sämisch.} O-O Be3 e5",
            ),
            line(
                "Four Pawns Attack", "White grabs maximum space; Black must counter quickly.",
                "d4 Nf6 c4 g6 Nc3 Bg7 e4 d6 f4 {Four pawns abreast.} O-O Nf3 c5 d5 e6",
            ),
            line(
                "Fianchetto", "White mirrors Black's fianchetto for a solid, positional game.",
                "d4 Nf6 c4 g6 Nf3 Bg7 g3 O-O Bg2 d6 O-O Nbd7 Nc3 e5",
            ),
        )
        lesson(
            "nimzo-indian", ADVANCED, "Nimzo-Indian Defence", "Pin the knight, fight for e4",
            line(
                "Classical (4.Qc2)", "Black pins the c3 knight and is ready to give up the bishop pair to damage White's pawns.",
                "d4 Nf6 c4 e6 Nc3 Bb4 {The Nimzo pin.} Qc2 {Avoids doubled pawns.} O-O a3 Bxc3+ Qxc3 b6",
            ),
        )
        lesson(
            "queens-indian", ADVANCED, "Queen's Indian Defence", "Control e4 with the queen's bishop",
            line(
                "Queen's Indian", "A solid, flexible reply to 3.Nf3 based on light-square control.",
                "d4 Nf6 c4 e6 Nf3 b6 {The Queen's Indian.} g3 Ba6 {Pressure on c4.} b3 Bb4+ Bd2 Be7",
            ),
        )
        lesson(
            "bogo-indian", ADVANCED, "Bogo-Indian Defence", "An early bishop check",
            line(
                "Bogo-Indian", "Black checks to exchange or disrupt White's development.",
                "d4 Nf6 c4 e6 Nf3 Bb4+ {The Bogo.} Bd2 Qe7 g3 Nc6",
            ),
        )
        lesson(
            "grunfeld", MASTER, "Grünfeld Defence", "Invite the centre, then destroy it",
            line(
                "Exchange Variation", "Black lets White build a huge centre, then attacks it with pieces and ...c5.",
                "d4 Nf6 c4 g6 Nc3 d5 {The Grünfeld.} cxd5 Nxd5 e4 Nxc3 bxc3 Bg7 {The long bishop eyes d4 and c3.} Nf3 c5 Rb1 O-O",
            ),
        )
        lesson(
            "benoni", ADVANCED, "Benoni Defence", "Modern and Czech",
            line(
                "Modern Benoni", "Asymmetrical pawns: White's majority in the centre against Black's queenside majority.",
                "d4 Nf6 c4 c5 d5 e6 Nc3 exd5 cxd5 d6 e4 g6 Nf3 Bg7 Be2 O-O",
            ),
            line(
                "Czech Benoni", "A closed structure with ...e5, slow manoeuvring for both sides.",
                "d4 Nf6 c4 c5 d5 e5 {The Czech Benoni.} Nc3 d6 e4 Be7",
            ),
        )
        lesson(
            "benko", ADVANCED, "Benko Gambit", "A pawn for lasting queenside pressure",
            line(
                "Benko Gambit", "Black sacrifices a pawn to open the a- and b-files for rooks and the g7 bishop.",
                "d4 Nf6 c4 c5 d5 b5 {The Benko.} cxb5 a6 bxa6 Bxa6 Nc3 d6",
            ),
        )
        lesson(
            "dutch", INTERMEDIATE, "Dutch Defence", "Leningrad, Stonewall, Classical",
            line(
                "Leningrad", "...f5 plus a kingside fianchetto: dynamic and double-edged.",
                "d4 f5 {The Dutch.} g3 Nf6 Bg2 g6 Nf3 Bg7 O-O O-O c4 d6",
            ),
            line(
                "Stonewall", "Pawns on c6, d5, e6 and f5 form a wall; e5 becomes Black's outpost.",
                "d4 f5 g3 Nf6 Bg2 e6 Nf3 d5 {The Stonewall.} O-O Bd6 c4 c6",
            ),
            line(
                "Classical", "A flexible ...e6 and ...Be7 setup.",
                "d4 f5 g3 Nf6 Bg2 e6 Nf3 Be7 O-O O-O c4 d6",
            ),
        )
        lesson(
            "catalan", MASTER, "Catalan Opening", "Queen's Gambit meets fianchetto",
            line(
                "Open Catalan", "White's g2 bishop presses on the long diagonal, often regaining c4 later.",
                "d4 Nf6 c4 e6 g3 {The Catalan.} d5 Bg2 Be7 Nf3 O-O O-O dxc4 Qc2 a6",
            ),
        )
        lesson(
            "london", BEGINNER, "London System", "A reliable setup for White",
            line(
                "London System", "White develops the dark bishop to f4 early and builds a solid pyramid. Easy to learn, hard to crack.",
                "d4 d5 Bf4 {The signature move.} Nf6 e3 e6 Nf3 c5 c3 {The pyramid holds d4.} Nc6 Nbd2 Bd6 Bg3 O-O",
            ),
        )
        lesson(
            "colle", BEGINNER, "Colle System", "Quiet build-up, then e4",
            line(
                "Colle-Koltanowski", "White builds with e3, Bd3, Nbd2 and castles, then breaks with e4.",
                "d4 d5 Nf3 Nf6 e3 e6 Bd3 c5 c3 Nc6 Nbd2 Bd6 O-O O-O",
            ),
        )
        lesson(
            "torre", INTERMEDIATE, "Torre Attack", "Bg5 against ...Nf6",
            line(
                "Torre Attack", "An early Bg5 pins the knight; White follows with e3 and Nbd2.",
                "d4 Nf6 Nf3 e6 Bg5 {The Torre.} c5 e3 Be7 Nbd2 b6",
            ),
        )
        lesson(
            "trompowsky", INTERMEDIATE, "Trompowsky Attack", "2.Bg5 straight away",
            line(
                "Trompowsky", "White attacks the knight at once, threatening to double Black's pawns.",
                "d4 Nf6 Bg5 {The Trompowsky.} Ne4 Bf4 c5 f3 Qa5+ c3 Nf6",
            ),
        )
        lesson(
            "veresov", ADVANCED, "Veresov Attack", "Nc3 and Bg5 against ...d5",
            line(
                "Veresov", "White develops quickly and prepares f3 and e4.",
                "d4 d5 Nc3 Nf6 Bg5 {The Veresov.} Nbd7 f3 c6 e4",
            ),
        )
        lesson(
            "blackmar-diemer", ADVANCED, "Blackmar-Diemer Gambit", "A pawn for the open f-file",
            line(
                "Blackmar-Diemer", "White sacrifices a pawn for rapid development and attacking chances.",
                "d4 d5 e4 {The gambit.} dxe4 Nc3 Nf6 f3 exf3 Nxf3 e6 Bg5 Be7",
            ),
        )
        lesson(
            "budapest", ADVANCED, "Budapest Gambit", "...e5 against 1.d4",
            line(
                "Budapest Gambit", "Black gambits the e-pawn and usually wins it back with active pieces.",
                "d4 Nf6 c4 e5 {The Budapest.} dxe5 Ng4 Bf4 Nc6 Nf3 Bb4+ Nbd2 Qe7 {Black will regain e5.}",
            ),
        )
    }

    private val flank = group(OPENINGS, "Flank & Irregular") {
        lesson(
            "english", INTERMEDIATE, "English Opening", "Symmetrical and Reversed Sicilian",
            line(
                "Symmetrical", "Both sides mirror each other's fianchetto setups.",
                "c4 c5 Nc3 Nc6 g3 g6 Bg2 Bg7 Nf3 Nf6 O-O O-O",
            ),
            line(
                "Reversed Sicilian", "1...e5 makes it a Sicilian with colours reversed and an extra tempo for White.",
                "c4 e5 Nc3 Nf6 Nf3 Nc6 g3 d5 cxd5 Nxd5 Bg2 Nb6 O-O Be7",
            ),
        )
        lesson(
            "reti", ADVANCED, "Réti Opening", "Control the centre from the flanks",
            line(
                "Réti", "Hypermodern: White pressures d5 with c4 and a fianchetto rather than occupying the centre.",
                "Nf3 d5 c4 {The Réti.} e6 g3 Nf6 Bg2 Be7 O-O O-O b3 c5",
            ),
        )
        lesson(
            "kia", INTERMEDIATE, "King's Indian Attack", "A universal kingside setup",
            line(
                "King's Indian Attack", "White adopts the King's Indian with colours reversed, then plays e4 and attacks on the kingside.",
                "Nf3 d5 g3 Nf6 Bg2 c6 O-O Bg4 d3 Nbd7 Nbd2 e5 e4",
            ),
        )
        lesson(
            "larsen", ADVANCED, "Nimzowitsch-Larsen Attack", "1.b3",
            line(
                "Larsen's Opening", "The b2 bishop aims at e5 and the long diagonal.",
                "b3 e5 Bb2 Nc6 e3 d5 Bb5 Bd6",
            ),
        )
        lesson(
            "bird", INTERMEDIATE, "Bird's Opening", "1.f4 and the e5 square",
            line(
                "Bird's Opening", "A Dutch Defence with colours reversed.",
                "f4 d5 Nf3 Nf6 e3 g6 b3 Bg7 Bb2 O-O",
            ),
        )
        lesson(
            "sokolsky", ADVANCED, "Sokolsky (Orangutan)", "1.b4",
            line(
                "Sokolsky", "The b-pawn lunges to open the long diagonal for the bishop.",
                "b4 e5 Bb2 Bxb4 Bxe5 Nf6 c4 O-O",
            ),
        )
        lesson(
            "hungarian", INTERMEDIATE, "Hungarian Opening", "1.g3 King's Fianchetto",
            line(
                "King's Fianchetto", "A flexible start that can transpose into many systems.",
                "g3 d5 Bg2 Nf6 Nf3 c5 O-O Nc6 d3 e5",
            ),
        )
        lesson(
            "grob", ADVANCED, "Grob's Attack", "1.g4, the provocateur",
            line(
                "Grob", "Objectively dubious, but full of traps along the long diagonal.",
                "g4 d5 Bg2 Bxg4 c4 c6 cxd5 cxd5 Qb3 {Hitting b7 and d5 at once.}",
            ),
        )
        lesson(
            "hippopotamus", ADVANCED, "Hippopotamus Defence", "Everything on the sixth rank",
            line(
                "Hippopotamus", "Black places pawns on a6, b6, d6, e6, g6, h6 and waits behind them, ready to spring.",
                "e4 g6 d4 Bg7 Nc3 d6 Nf3 e6 Be2 Ne7 O-O b6 Re1 Bb7 Bf1 Nd7 a4 a6 h3 h6",
            ),
        )
        lesson(
            "hedgehog", MASTER, "Hedgehog System", "Spiky, compact, ready to strike",
            line(
                "Hedgehog", "Black keeps pawns on a6, b6, d6 and e6, inviting White to overextend, then breaks with ...b5 or ...d5.",
                "c4 c5 Nf3 Nf6 g3 b6 Bg2 Bb7 O-O e6 Nc3 Be7 d4 cxd4 Qxd4 d6 Rd1 a6 b3 Nbd7",
            ),
        )
    }

    val lessons: List<Lesson> = openGames + semiOpen + closed + flank
}
