<div align="center">

<img src="docs/screenshots/pieces-hero.png" alt="Ivory Chess pieces" width="450" />

# Ivory Chess

**A quiet, tactile chess app for Android.**

Hand-sculpted vector pieces, a board that feels physical under your finger, an engine that plays
from Novice to Grandmaster, and 137 lessons that take you from your first move to master-level
ideas. No ads, no accounts, no network. Everything runs on your phone.

Created by **Ram Sharma**

</div>

---

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" width="230" /><br /><sub>Home</sub></td>
    <td align="center"><img src="docs/screenshots/game.png" width="230" /><br /><sub>Playing the Grandmaster</sub></td>
    <td align="center"><img src="docs/screenshots/play-the-computer.png" width="230" /><br /><sub>The title ladder</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/learn.png" width="230" /><br /><sub>Learn</sub></td>
    <td align="center"><img src="docs/screenshots/game-light.png" width="230" /><br /><sub>Walnut board, light theme</sub></td>
    <td align="center"><img src="docs/screenshots/settings.png" width="230" /><br /><sub>Settings</sub></td>
  </tr>
</table>

## Features

### Play the computer

Choose your opponent on a **title ladder**: a rank of board squares holding a pawn, knight, rook,
queen and king. Tap or slide along it and the chosen piece rises off its square.

| Title | Piece | How it plays |
| --- | --- | --- |
| Novice | ♙ | Searches one move ahead and makes human mistakes |
| Club Player | ♘ | Sees simple tactics, occasionally slips |
| Candidate Master | ♖ | Solid positional play, opens from a book of main lines |
| International Master | ♕ | Deeper calculation with quiescence search |
| Grandmaster | ♔ | Full strength, deepening for as long as its time budget allows |

Play as White, Black or a random colour. Your record against every title is kept on the device.

### Pass & Play

Two players, one phone. **Table mode** turns Black's pieces to face the far side when the phone
lies flat between you.

### Learn

137 lessons in seven tracks, each tagged Beginner, Intermediate, Advanced or Master:

- **Foundations**: how every piece moves, check, mate and stalemate, castling, en passant, promotion
- **Openings**: more than 50 systems with their main variations, from the Ruy Lopez and the
  Sicilian (Najdorf, Dragon, Sveshnikov and more) to the Catalan, the Benko and the Hedgehog
- **Tactics**: forks, pins, skewers, discovered and double checks, deflection, overloading,
  the windmill, perpetual check and more, mostly as puzzles
- **Checkmates**: twenty named patterns, from the back rank to Boden's, Anastasia's and the
  Swallow's tail
- **Positional play**: pawn structures, outposts, good and bad bishops, prophylaxis and the
  principle of two weaknesses
- **Endgames**: opposition, triangulation, the Lucena and Philidor positions
- **Immortal games**: Morphy's Opera Game, move by move

Every lesson position, move, arrow and puzzle solution is replayed through the rules engine
in the test suite, so a lesson can never show an illegal move.

### The board

- Spring-animated pieces that glide between squares and never teleport, including on undo
- Tap to move or drag and drop; a lifted piece grows and casts a deeper shadow
- Soft dots for quiet moves, corner marks for captures, and haptic ticks as you drag over legal squares
- A crimson glow and a heavy haptic thud for check; a checkmated king topples over
- Captured pieces break into shards; promotion picks happen right on the board
- A light along the board's edge and a raised player card show whose move it is
- Four board materials: Ivory & Slate, Walnut, Sage and Graphite, in dark, light or system theme

### Everything else

Undo and redo, hints, move-by-move review, PGN export, a game that survives the app being
closed, synthesised sound effects, and respect for the system's reduced-motion setting.

## Download

Grab the latest APK from the [Releases](../../releases) page and open it on an Android 8.0+
device. You may need to allow installs from your browser or file manager.

## Building from source

Requirements: JDK 17 and the Android SDK (API 35).

```bash
git clone <repository-url>
cd <repository-folder>
./gradlew :app:assembleRelease
```

The APK lands in `app/build/outputs/apk/release/`. Release builds are signed with the local
debug key so they install straight away; set up your own signing config in
`app/build.gradle.kts` before publishing to a store.

### Tests

```bash
./gradlew :app:testDebugUnitTest      # rules, engine, lessons and UI snapshot tests
./gradlew :app:recordPaparazziDebug   # re-render UI screenshots into app/src/test/snapshots
./gradlew :app:lintRelease            # Android Lint
```

The suite includes perft on six standard reference positions, 400 randomised full games that
check notation, hashing and undo after every move, engine tests (mates, tactics, endgame
conversion and time limits) and screenshot tests for every page.

Kotlin warnings are treated as errors.

## How it is built

| Package | What lives there |
| --- | --- |
| `domain/engine` | Rules: 64-square board with make/unmake, legal move generation, Zobrist hashing, SAN, FEN, PGN and all draw rules |
| `domain/bot` | The computer opponent: negamax alpha-beta with a transposition table, principal variation search, null-move pruning, late move reductions, quiescence, MVV-LVA ordering, tapered piece-square evaluation and an opening book |
| `domain/learn` | The lesson library, written in a compact PGN-like format |
| `ui/board` | Vector piece artwork, the animated board and piece identity tracking |
| `ui/home`, `ui/game`, `ui/learn`, `ui/settings` | Screens and their view models |
| `ui/nav`, `ui/components`, `ui/theme` | Navigation, the shared design system and themes |
| `audio` | Synthesised sound effects and haptics |
| `data` | Settings and saved-game persistence |

The domain layer is pure Kotlin with no Android dependencies. The UI is Jetpack Compose and
Material 3 with unidirectional data flow: view models expose immutable `StateFlow` state and
the screens render it. The engine searches on a background dispatcher, so the board never
drops a frame while the computer thinks.

## Contributing

Issues and pull requests are welcome. Please run the test suite before opening a pull request,
and keep the domain layer free of Android dependencies.

## License

Released under the [MIT License](LICENSE).

© 2026 Ram Sharma
