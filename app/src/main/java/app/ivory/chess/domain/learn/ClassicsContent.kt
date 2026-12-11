package app.ivory.chess.domain.learn

import app.ivory.chess.domain.learn.LessonCategory.CLASSICS
import app.ivory.chess.domain.learn.Level.INTERMEDIATE

internal object ClassicsContent {
    val lessons: List<Lesson> = group(CLASSICS, "Masterpieces") {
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
