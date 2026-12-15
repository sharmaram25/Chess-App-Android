package app.ivory.chess.domain.learn

import app.ivory.chess.domain.learn.Level.BEGINNER

internal object FoundationsContent {
    val lessons: List<Lesson> = group(LessonCategory.BASICS, "The rules") {
        lesson(
            "pieces", BEGINNER, "How the pieces move", "Six pieces, six personalities",
            explore(
                "6k1/7p/8/8/8/8/4P3/K7 w - - 0 1", "The pawn",
                "Pawns march straight ahead one square, or two on their very first move. Tap the pawn and push it.",
                focus = "e2",
            ),
            explore(
                "6k1/7p/8/3p1n2/4P3/8/8/K7 w - - 0 1", "Pawns capture diagonally",
                "A pawn never captures straight ahead. It takes one square diagonally forward. Capture a black piece.",
                focus = "e4",
            ),
            explore(
                "6k1/7p/8/8/3N4/8/8/K7 w - - 0 1", "The knight",
                "The knight jumps in an L: two squares one way, then one to the side. It is the only piece that leaps over others. Worth about 3 pawns.",
                focus = "d4",
            ),
            explore(
                "6k1/7p/8/8/3B4/8/8/K7 w - - 0 1", "The bishop",
                "Bishops glide any distance diagonally and stay on one colour all game. Worth about 3 pawns.",
                focus = "d4",
            ),
            explore(
                "6k1/7p/8/8/3R4/8/8/K7 w - - 0 1", "The rook",
                "Rooks move in straight lines along ranks and files. They shine on open files. Worth about 5 pawns.",
                focus = "d4",
            ),
            explore(
                "6k1/7p/8/8/3Q4/8/8/K7 w - - 0 1", "The queen",
                "The queen combines rook and bishop: any distance, any straight line. Your most powerful piece, worth about 9 pawns.",
                focus = "d4",
            ),
            explore(
                "6k1/7p/8/8/3K4/8/8/8 w - - 0 1", "The king",
                "The king steps one square in any direction and may never move into check. If it is trapped in check, the game is lost.",
                focus = "d4",
            ),
        )
        lesson(
            "setup", BEGINNER, "Setting up the board", "Light on the right, queen on her colour",
            study(
                START, "Light square on the right",
                "Turn the board so each player has a light square in the right-hand corner. Rooks go in the corners, then knights, then bishops.",
                highlights = "h1 a8", arrows = "",
            ),
            study(
                START, "Queen on her colour",
                "The white queen stands on the light square d1, the black queen on the dark square d8, facing each other. The kings take the squares beside them, and the pawns fill the second and seventh ranks. White always moves first.",
                highlights = "d1 d8 e1 e8",
            ),
        )
        lesson(
            "values", BEGINNER, "What the pieces are worth", "Counting material before you trade",
            study(
                START, "The point count",
                "Pawn 1, knight 3, bishop 3, rook 5, queen 9. The king is priceless. Before any capture, count: trading a knight for a rook wins two points of material, the 'exchange'.",
                highlights = "d1 a1 h1 c1 f1 b1 g1",
            ),
            puzzle(
                "4k3/8/8/3r4/8/4N3/8/4K3 w - - 0 1", "Win material",
                "Your knight can capture something valuable. Count the points and take it.",
                solution = "Nxd5", hint = "Rooks are worth five.",
                success = "A rook for nothing. Always check what is undefended.",
            ),
        )
        lesson(
            "out-of-check", BEGINNER, "Getting out of check", "Move, block or capture",
            study(
                "4r1k1/8/8/1B6/8/8/8/4K3 w - - 0 1", "Three ways out",
                "When your king is in check you must answer it at once, in one of three ways: move the king to a safe square, put a piece in the way, or capture the piece giving check.",
                highlights = "e1", arrows = "e8e1",
            ),
            puzzle(
                "4r1k1/8/8/1B6/8/8/8/4K3 w - - 0 1", "Capture the checker",
                "The rook on e8 gives check. The best answer removes it.",
                solution = "Bxe8", hint = "Your bishop's diagonal runs from b5 to e8.",
                success = "The checking piece is gone, and you won a rook.",
            ),
            puzzle(
                "4r1k1/8/8/8/8/8/3R4/4K3 w - - 0 1", "Block the line",
                "No piece can capture the rook. Put one in its way instead.",
                solution = "Re2", hint = "The rook can step across to the e-file.",
                success = "Blocked. A defended blocker is the safest kind.",
            ),
        )
        lesson(
            "check", BEGINNER, "Check, mate and stalemate", "How games are won and drawn",
            study(
                "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "Check",
                "A king under attack is in check. The defender must respond: move the king, block the line, or capture the attacker.",
                highlights = "e8", arrows = "a1a8",
            ),
            puzzle(
                "6k1/5ppp/8/8/8/8/5PPP/R5K1 w - - 0 1", "Deliver checkmate",
                "Checkmate is a check with no escape. Black's own pawns box in the king. Find the mate in one.",
                solution = "Ra8#", hint = "Use the open a-file to reach the back rank.",
                success = "Back-rank mate! The pawns that sheltered the king became its prison.",
            ),
            study(
                "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1", "Stalemate",
                "Black to move is not in check but has no legal move. That is stalemate, a draw. When winning, always leave the enemy king a square.",
                highlights = "h8",
            ),
            study(
                "8/8/4k3/8/8/3KB3/8/8 w - - 0 1", "Other draws",
                "A game is also drawn by insufficient material (like king and bishop against king), by the same position occurring three times, or after fifty moves without a capture or pawn move.",
            ),
        )
    } + group(LessonCategory.BASICS, "Special moves") {
        lesson(
            "castling", BEGINNER, "Castling", "King safety and rook activity in one move",
            study(
                "r3k2r/pppq1ppp/2npbn2/2b1p3/2B1P3/2NPBN2/PPPQ1PPP/R3K2R w KQkq - 0 1", "Two pieces, one move",
                "Castling moves the king two squares toward a rook, then hops that rook to the king's other side. It tucks the king away and activates the rook.",
                arrows = "e1g1 h1f1",
            ),
            puzzle(
                "r3k2r/pppq1ppp/2npbn2/2b1p3/2B1P3/2NPBN2/PPPQ1PPP/R3K2R w KQkq - 0 1", "Castle kingside",
                "Drag the king two squares toward the h-rook.",
                solution = "O-O", hint = "Move the king from e1 to g1.",
                success = "Castled. The king is safe and the rook is ready for the centre.",
            ),
            study(
                "4kr2/8/8/8/8/8/8/R3K2R w KQ - 0 1", "When you cannot castle",
                "Not if the king or that rook has moved, if pieces stand between them, if you are in check, or if the king would pass through or land on an attacked square. Here f1 is attacked, so only queenside castling is allowed.",
                highlights = "f1", arrows = "f8f1",
            ),
        )
        lesson(
            "en-passant", BEGINNER, "En passant", "The pawn capture that surprises beginners",
            line(
                "In passing",
                "When a pawn advances two squares and lands beside an enemy pawn, that pawn may capture it as if it had moved only one.",
                "e4 {White claims the centre.} Nf6 {Black develops.} e5 {The pawn chases the knight.} " +
                    "d5 {Black's pawn jumps two squares and lands beside e5.} " +
                    "exd6 {En passant! e5 captures as though d5 had stopped on d6. The black pawn vanishes.}",
            ),
            puzzle(
                "rnbqkbnr/ppp1p1pp/8/3pPp2/8/8/PPPP1PPP/RNBQKBNR w KQkq f6 0 3", "Your turn",
                "Black has just played ...f7-f5. Capture en passant. It is only allowed on this very move.",
                solution = "exf6", hint = "Your e5 pawn can take toward f6.",
                success = "Exactly. Wait one move and the right expires forever.",
            ),
        )
        lesson(
            "promotion", BEGINNER, "Promotion", "Turn a pawn into a queen",
            puzzle(
                "8/1P4k1/8/8/8/8/6K1/8 w - - 0 1", "Reach the last rank",
                "A pawn reaching the far rank becomes a queen, rook, bishop or knight. Promote to a queen.",
                solution = "b8=Q", hint = "Push the b-pawn and pick the queen.",
                success = "A new queen. Most of the time the queen is right.",
            ),
            puzzle(
                "8/1q1P4/4k3/8/8/8/8/K7 w - - 0 1", "Underpromotion",
                "Now and then a knight beats a queen. Promote to a knight with check, forking king and queen.",
                solution = "d8=N+ Kd7 Nxb7", hint = "A knight on d8 attacks both e6 and b7.",
                success = "A knight fork straight from promotion. Always consider every promotion piece.",
            ),
        )
    } + group(LessonCategory.BASICS, "Reading the game") {
        lesson(
            "choosing-a-move", BEGINNER, "How to choose a move", "Four questions, every move",
            study(
                "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQK2R b KQkq - 2 5", "1. What does their move want?",
                "White just played Nc3. Before anything else, ask what it does: it develops, guards e4 and d5, and gets ready to castle. Every move has a purpose; find it first.",
                highlights = "c3", arrows = "c3d5 c3e4",
            ),
            study(
                "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQK2R b KQkq - 2 5", "2. Checks, captures, threats",
                "Next, list the forcing moves, for both sides. Can anything be taken? Is anything attacked? Here nothing hangs, so you are free to improve your position.",
            ),
            study(
                "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQK2R b KQkq - 2 5", "3. Improve your worst piece",
                "With nothing forcing, find your least useful piece and give it a better square. Here castling brings the king to safety and the rook toward the centre.",
                highlights = "e8 h8", arrows = "e8g8",
            ),
            study(
                "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQK2R b KQkq - 2 5", "4. Check before you let go",
                "Last, look at your chosen move from your opponent's side: does it leave anything undefended, or open a line to your king? This one look saves more games than any opening.",
            ),
        )
        lesson(
            "notation", BEGINNER, "Reading chess notation", "How games are written down",
            study(
                START, "Every square has a name",
                "Files run a to h from White's left, ranks 1 to 8 from White's side. A square is its file then its rank: the white king starts on e1, and e4 is the centre square in front of it.",
                highlights = "e1 e4 a8 h1",
            ),
            line(
                "Reading the moves",
                "Each move names the piece and the square it goes to. Pawns are written with the square alone.",
                "e4 {A pawn to e4: no letter for pawns.} e5 Nf3 {N is the knight, as K is the king. Q queen, R rook, B bishop.} Nc6 Bb5 a6 " +
                    "Bxc6 {x means a capture: the bishop takes on c6.} dxc6 {A pawn capture names the file it came from.} O-O " +
                    "{O-O is castling on the king's side, O-O-O on the queen's side. + marks a check and # a checkmate.}",
            ),
        )
        lesson(
            "draws", BEGINNER, "How games are drawn", "Five ways to share the point",
            study(
                "8/8/4k3/8/8/3NK3/8/8 w - - 0 1", "Not enough to mate",
                "King and knight cannot force mate against a bare king, and neither can king and bishop. When neither side has enough material, the game is drawn at once.",
                highlights = "d3",
            ),
            line(
                "Threefold repetition",
                "When the same position appears three times with the same player to move, the game is drawn.",
                "Nf3 Nf6 Ng1 Ng8 {The starting position, for the second time.} Nf3 Nf6 Ng1 Ng8 {And a third time: drawn by repetition.}",
            ),
            study(
                "8/8/3k4/8/8/2RK4/8/r7 w - - 0 1", "Fifty moves, and agreement",
                "If fifty moves pass on each side with no capture and no pawn move, the game is drawn: no endless shuffling. Players may also simply agree a draw. And stalemate, a side with no legal move and not in check, is a draw too.",
            ),
        )
    }
}
