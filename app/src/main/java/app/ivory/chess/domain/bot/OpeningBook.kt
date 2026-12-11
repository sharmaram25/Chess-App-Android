package app.ivory.chess.domain.bot

import app.ivory.chess.domain.engine.Position
import app.ivory.chess.domain.engine.San
import kotlin.random.Random

/**
 * A compact repertoire of main-line openings, so stronger bots open soundly and with variety.
 * Lines are written in SAN and compiled into a prefix tree of UCI moves on first use.
 */
object OpeningBook {
    val LINES: List<String> = listOf(
        // 1.e4 e5
        "e4 e5 Nf3 Nc6 Bc4 Bc5 c3 Nf6 d3 d6 O-O O-O",
        "e4 e5 Nf3 Nc6 Bc4 Nf6 d3 Be7 O-O O-O Re1 d6",
        "e4 e5 Nf3 Nc6 Bb5 a6 Ba4 Nf6 O-O Be7 Re1 b5 Bb3 d6 c3 O-O",
        "e4 e5 Nf3 Nc6 Bb5 Nf6 O-O Nxe4 d4 Nd6 Bxc6 dxc6 dxe5 Nf5",
        "e4 e5 Nf3 Nc6 d4 exd4 Nxd4 Nf6 Nxc6 bxc6 e5 Qe7",
        // Sicilian
        "e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6 Be2 e5 Nb3 Be7",
        "e4 c5 Nf3 e6 d4 cxd4 Nxd4 Nc6 Nc3 Qc7 Be2 a6",
        "e4 c5 Nf3 Nc6 d4 cxd4 Nxd4 Nf6 Nc3 e5 Ndb5 d6",
        // Semi-open
        "e4 e6 d4 d5 Nc3 Nf6 Bg5 Be7 e5 Nfd7 Bxe7 Qxe7",
        "e4 c6 d4 d5 Nc3 dxe4 Nxe4 Bf5 Ng3 Bg6 h4 h6 Nf3 Nd7",
        "e4 d5 exd5 Qxd5 Nc3 Qa5 d4 Nf6 Nf3 c6",
        // 1.d4
        "d4 d5 c4 e6 Nc3 Nf6 Bg5 Be7 e3 O-O Nf3 h6 Bh4 b6",
        "d4 d5 c4 dxc4 Nf3 Nf6 e3 e6 Bxc4 c5 O-O a6",
        "d4 d5 c4 c6 Nf3 Nf6 Nc3 dxc4 a4 Bf5 e3 e6 Bxc4 Bb4",
        "d4 Nf6 c4 g6 Nc3 Bg7 e4 d6 Nf3 O-O Be2 e5 O-O Nc6",
        "d4 Nf6 c4 e6 Nc3 Bb4 e3 O-O Bd3 d5 Nf3 c5 O-O",
        "d4 Nf6 c4 g6 Nc3 d5 cxd5 Nxd5 e4 Nxc3 bxc3 Bg7 Nf3 c5",
        "d4 d5 Bf4 Nf6 e3 e6 Nf3 c5 c3 Nc6 Nbd2 Bd6 Bg3 O-O",
        // Flank
        "c4 e5 Nc3 Nf6 Nf3 Nc6 g3 d5 cxd5 Nxd5 Bg2 Nb6 O-O Be7",
        "Nf3 d5 g3 Nf6 Bg2 e6 O-O Be7 d3 O-O",
    )

    /** Maps a space-joined UCI history (from the standard start) to candidate replies. */
    private val tree: Map<String, List<String>> by lazy { build() }

    private fun build(): Map<String, List<String>> {
        val map = HashMap<String, MutableList<String>>()
        for (line in LINES) {
            val position = Position.startPosition()
            val played = ArrayList<String>()
            for (san in line.split(' ')) {
                val move = San.parse(position, san) ?: break
                val key = played.joinToString(" ")
                val replies = map.getOrPut(key) { mutableListOf() }
                if (move.uci() !in replies) replies.add(move.uci())
                position.makeMove(move)
                played.add(move.uci())
            }
        }
        return map
    }

    /** A book reply for a game that began from the standard position, or null when out of book. */
    fun reply(uciHistory: List<String>, random: Random = Random.Default): String? =
        tree[uciHistory.joinToString(" ")]?.random(random)

    /** True when [uci], played after [uciHistory] from the standard start, follows a book line. */
    fun isBookMove(uciHistory: List<String>, uci: String): Boolean =
        tree[uciHistory.joinToString(" ")]?.contains(uci) == true
}
