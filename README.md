<div align="center">

<img src="docs/screenshots/pieces-hero.png" alt="The Ivory Staunton set, sculpted and lit by the app" width="450" />

# Ivory Chess

**A quiet, tactile chess app for Android.**

A Staunton set sculpted and lit on your phone, boards of real veneer and stone, felt-soft sounds,
an engine that plays from Novice to Grandmaster, a review of every game you finish that knows the
openings and tactics you played (and the ones you nearly played), a rating that grows with you,
and 169 lessons that take you from your first move to master-level ideas. No ads, no accounts,
no network. Everything runs on your phone.

Created by **Ram Sharma**

**[Download the APK](https://github.com/sharmaram25/Chess-App-Android/releases/latest/download/IvoryChess.apk)** · Android 8.0 or later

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
    <td align="center"><img src="docs/screenshots/result.png" width="230" /><br /><sub>The result: rating, opening and highlights</sub></td>
    <td align="center"><img src="docs/screenshots/review.png" width="230" /><br /><sub>Game review</sub></td>
    <td align="center"><img src="docs/screenshots/profile.png" width="230" /><br /><sub>Your chess</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/tour.png" width="230" /><br /><sub>The guided tour</sub></td>
    <td align="center"><img src="docs/screenshots/review-light.png" width="230" /><br /><sub>Review on walnut, light theme</sub></td>
    <td align="center"><img src="docs/screenshots/settings.png" width="230" /><br /><sub>Boards and piece sets</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/learn.png" width="230" /><br /><sub>Learn</sub></td>
    <td align="center"><img src="docs/screenshots/game-light.png" width="230" /><br /><sub>Walnut board, light theme</sub></td>
    <td align="center"><img src="docs/screenshots/icon.png" width="230" /><br /><sub>The icon</sub></td>
  </tr>
</table>

## Features

### The pieces

The Ivory set is a Staunton pattern, after Jaques' 1849 original as it is still made for
tournament play, and it is sculpted by the app itself rather than drawn:

- **Turned, not drawn.** Each piece is a lathe profile (radius by height) built from real Staunton
  anatomy: a broad moulded foot of torus, cove and bead, a collar under the head of the king,
  queen, bishop and pawn, the king's cross pattée, the queen's coronet of eight points, the
  bishop's mitre cleft on the diagonal and the rook's squat crenellated turret
- **The knight is carved**, after the horse heads of the Parthenon marbles: a relief with an
  exact distance-transform volume, then a jowl, an eye in its socket, nostril, mouth and a mane
  of locks cut into it
- **Graded like a real set.** Heights follow FIDE's recommended proportions (king 9.5 cm down to
  pawn 5 cm), gently compressed to fit a square
- **Lit like an object.** A camera tilted 16 degrees shows the tops of feet and collars as
  ellipses; key, fill and rim lights, a two-lobe lacquer, crease occlusion and fine grain give
  warm ivory and glossy ebony
- **Three sets, one carving**: Ivory & Ebony, Boxwood & Rosewood (tournament woods, with grain),
  and Alabaster & Onyx (polished stone)
- Rendered once per install in the background, cached on disk, and drawn as images, so the board
  stays at full frame rate

<div align="center"><img src="docs/screenshots/piece-sets.png" alt="The three piece sets" width="600" /></div>

### Sound and touch

- **Felt-soft sounds.** Every effect is synthesised from a model of a felted piece set down on a
  wooden board: a soft contact pulse exciting damped wooden modes and the table beneath, in a
  small warm room. Musical cues are felted-mallet marimba tones instead of glassy bells. Moves sit
  around 500 Hz with no hard-edged click (a test measures it), and each sound has its own level
- **Light, matched haptics.** On devices with haptic primitives every event is a soft composition
  timed to its sound: low ticks for pieces, two for castling, a gentle thud for check, a slow swell
  at the end of a game. Nothing falls back to a long-press buzz
- **Your opponent's moves are heard, not felt**, and neither are scripted lesson replies: only
  your own hand vibrates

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

The engine is a full negamax alpha-beta search: static exchange evaluation, reverse futility,
futility and late-move pruning, logarithmic late move reductions, aspiration windows and a
bitboard evaluation of mobility, king safety, outposts and passed pawns. In a 60-game self-play
match at 40 ms a move it scored 66.7% against the 1.2.0 engine, about **+120 Elo**.

### Your chess: rating, skills and a coach

- **An Ivory rating** that moves with every game against the computer, weighted by how strong
  each opponent is (Elo against the five titles), with a title of its own from Novice to
  Grandmaster and a sparkline of its history. It settles after the first five games
- **Skills**: openings, tactics, endgames, accuracy and knowledge, built from how you play and
  what you have studied
- **A coach** that suggests the next step: an opponent to try when you are winning (or losing)
  in a row, the lesson for an idea you keep missing, a game worth another look
- **27 achievements**, from a first win to a smothered mate, and a daily streak
- **Every game kept**: open any of your last 60 games to review it again, with its highlights

Updating from an earlier version keeps everything: your rating starts by replaying the results
you already have, and your finished lessons, records and saved game carry over.

### What the app noticed

The result card reads the game the way a coach would:

- **The opening, by name**, recognised by position (so transpositions count), and whether it was
  one you studied in Learn, with a way into its lesson
- **Tactics you played**, whether you learned them in the app or not: forks, pins, skewers,
  discovered and double checks, sacrifices, the named mates, en passant and underpromotion,
  each confirmed by the material it won or the mate it gave
- **Tactics you nearly played**: a fork that was answered, a combination left unfinished, the
  right idea a move late, or the right moves in the wrong order, worked out from the engine's
  own line, plus the ones you missed and the ones your opponent missed against you
- Tap a highlight to jump to that moment in the review; the lesson behind it is one tap away

### A guided tour

The first time the app opens (including after this update), a brief tour spotlights what is not
obvious at a glance: how the rating is worked out, what the review tells you, how lessons follow
you into your games. Short tours explain the game, the review, Learn and your profile the first
time you visit them. Every tour can be skipped, and replayed from Settings.

### Game review

When a game ends, the engine reviews it in the background, on several threads at once. The
evaluation graph on the result card draws itself in from the left as each position is judged.

- **Every move judged** as Best, Excellent, Good, Inaccuracy, Mistake or Blunder by how much of
  the mover's winning chances it gave away, plus Book for opening theory and Forced for the
  only legal reply
- **Accuracy for each side**, on the 0–100 scale used by online reviews, built from those
  winning chances
- **The board explains itself**: a quality badge pins to the square the piece landed on, a
  green arrow shows the engine's better move, and the board's own frame becomes an evaluation
  gauge, filling with ivory from White's side
- **A coach line** under the board: "14… Qe6 is a mistake. Best was Qb4", with the evaluation
- **A timeline you can scrub**: slide along the graph to travel through the game, or hold the
  step buttons to run through it. Stepping forward plays each move's own sound
- Errors are coloured in the move list, so the scoresheet reads at a glance

Your last finished game waits on the home screen with its accuracy, one tap from its review.

### Pass & Play

Two players, one phone. **Table mode** turns Black's pieces to face the far side when the phone
lies flat between you; or let the board **turn after each move**, so the player to move always
sits at the bottom.

### Learn

The Learn page is a path: overall progress at the top, a carousel of tracks (each with its
sculpted emblem and progress), the next lesson offered up front, level filters, and every lesson
on a timeline that fills in as you go. 169 lessons in seven tracks, each tagged Beginner,
Intermediate, Advanced or Master:

- **Foundations**: setting up the board, how every piece moves, the value of the pieces, getting
  out of check, check, mate and stalemate, castling, en passant, promotion, reading notation, how
  games are drawn, and how to choose a move
- **Openings**: more than 50 systems with their main variations, from the Ruy Lopez and the
  Sicilian (Najdorf, Dragon, Sveshnikov and more) to the Catalan, the Benko and the Hedgehog
- **Tactics**: forks, pins, skewers, discovered and double checks, deflection, overloading,
  the windmill, perpetual check, counting attackers and defenders, removing the defender,
  attacking the pinned piece and the queen's double attack, mostly as puzzles
- **Checkmates**: more than twenty named patterns, from the kiss of death and the back rank to
  Boden's, Anastasia's and the Swallow's tail
- **Positional play**: pawn structures, outposts, good and bad bishops, prophylaxis and the
  principle of two weaknesses
- **Endgames**: mating with king and rook and with two bishops, opposition, key squares, cutting
  off the king, the breakthrough, the outside passed pawn, rooks behind passed pawns, queen against
  a pawn, the wrong bishop, triangulation, the Lucena and Philidor positions
- **Immortal games**: thirteen masterpieces with notes, from Anderssen's Immortal and Evergreen
  games, Morphy's Opera Game and Steinitz at Hastings to Botvinnik against Capablanca, Fischer's
  Game of the Century, Kasparov's Immortal and Deep Blue's win over Kasparov. The home screen
  replays a different one each day

**Puzzle of the day**: one position a day from the tactics, checkmate and endgame tracks, on the
home screen. Solving it keeps your streak going.

**Play it out**: any study, solved puzzle or the end of a line can be played against the
computer from that position. Practice games are reviewed like any other but never rated.

Every lesson position, move, arrow and puzzle solution is replayed through the rules engine
in the test suite, so a lesson can never show an illegal move, and every tactics puzzle's
answer is checked by the engine.

### The board

- **Pieces are carried, not slid.** A moved piece lifts in a short arc (a knight hops), its shadow
  staying on the board, then eases down with a soft settle. Travel time follows the distance, and
  the move's sound and touch arrive as the piece lands, not as it sets off. When castling the rook
  follows the king, a captured piece breaks as the capturer arrives, a promoting pawn transforms
  once it lands, and a piece that cannot go where you asked shakes its head. Choose the pace:
  Unhurried, Natural or Brisk
- Tap to move or drag and drop; a lifted piece grows and its shadow drops away and softens
- Soft dots for quiet moves, corner marks for captures, and haptic ticks as you drag over legal squares
- A crimson glow and a gentle haptic thud for check; a checkmated king topples over
- Captured pieces break into shards; promotion picks happen right on the board
- A light along the board's edge and a raised player card show whose move it is
- Six boards with real surfaces: honed Ivory & Slate stone, Walnut and Mahogany (veneers whose
  grain crosses between light and dark squares as on an inlaid board, every square cut from a
  different part of the timber), Sage linen, and veined Graphite marble and Travertine, each with
  an inlay line inside its frame, in dark, light or system theme
- Choose whether pawns always promote to a queen

### Everything else

Undo and redo, hints, move-by-move replay, PGN export, a game that survives the app being
closed, synthesised sound effects, and respect for the system's reduced-motion setting.

- **Predictive back**: on Android 14 and later the back gesture scrubs the page transition
  under your finger, so the previous page is already in view before you let go
- **Scales with you**: cards grow with the system font size instead of clipping
- **TalkBack**: every square announces its name, piece and state (selected, legal move, last
  move, check, review verdict) and can be activated to play, and the computer's replies are spoken
  as they are made ("knight takes f6, check")
- **Brand and type**: the mark is the sculpted ivory knight on a corner of the board, lit warmly
  from behind (it is also the launcher icon and splash, and themed icons get its silhouette). Titles are set in Cormorant Garamond, everything else in Inter with tabular
  figures; both are bundled under the SIL Open Font License
- A dithered background that never bands on 8-bit panels, and a short fall of gold when you win

## Download

**[Download IvoryChess.apk](https://github.com/sharmaram25/Chess-App-Android/releases/latest/download/IvoryChess.apk)**
(always the latest version), or browse every version on the [Releases](https://github.com/sharmaram25/Chess-App-Android/releases)
page. Open the file on an Android 8.0+ device; you may need to allow installs from your browser
or file manager.

Releases from 1.1.0 on are signed with the Ivory Chess release key and update in place. 1.0.0
was signed with a debug key: if it is installed, uninstall it once before installing a newer
version.

## Building from source

Requirements: JDK 17 and the Android SDK (API 35).

```bash
git clone <repository-url>
cd <repository-folder>
./gradlew :app:assembleRelease
```

The APK lands in `app/build/outputs/apk/release/` as `IvoryChess-<version>-release.apk`.

Release signing is read from a `keystore.properties` file in the project root, which is
gitignored and must never be committed:

```properties
storeFile=/absolute/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Without that file, release builds are signed with the local debug key, so a fresh clone still
produces an APK that installs straight away.

### Tests

```bash
./gradlew :app:testDebugUnitTest      # rules, engine, lessons and UI snapshot tests
./gradlew :app:recordPaparazziDebug   # re-render UI screenshots into app/src/test/snapshots
./gradlew :app:lintRelease            # Android Lint
```

The suite includes perft on six standard reference positions, 400 randomised full games that
check notation, hashing and undo after every move, engine tests (mates, tactics, endgame
conversion and time limits), game-review tests (the winning-chances model, scholar's mate,
a hung queen, forced replies, drawn endings and Morphy's Opera Game), sound tests (levels,
softness and the absence of a hard click, with WAV previews written to
`app/build/sfx-preview`), a render of the whole piece set checked for graded heights (contact
sheet in `app/build/pieces-preview`), insight tests (opening recognition through transpositions,
forks played, unfinished, a move late and in the wrong order, missed mates), profile tests
(rating, idempotent recording, practice games, the coach, and storage that tolerates future
versions), finished-game tests that drive the real view models over in-memory storage (a rematch
before the review is done, take-backs, reopening the app, switching between archived games), an engine check of every puzzle answer, and screenshot tests for every page,
including the tour and large system fonts.

The launcher icon is rendered by the same sculptor: `BrandAssetsTest` writes the foreground and
monochrome layers for every density, and previews under round and squircle masks, to
`app/build/brand`, from where they were copied into `res/mipmap-*`.

An opt-in strength match plays the engine against a frozen copy of the 1.2.0 engine:
`IVORY_MATCH=1 ./gradlew :app:testDebugUnitTest --tests "*MatchTest*"` (set `IVORY_MATCH_MS` for
the time per move).

Kotlin warnings are treated as errors.

## How it is built

| Package | What lives there |
| --- | --- |
| `domain/engine` | Rules: 64-square board with make/unmake, legal move generation, Zobrist hashing, SAN, FEN, PGN and all draw rules |
| `domain/bot` | The computer opponent: negamax alpha-beta with a transposition table, aspiration windows, principal variation search, null-move, futility and late-move pruning, late move reductions, static exchange evaluation, quiescence, a bitboard evaluation and an opening book |
| `domain/analysis` | Game review: a parallel analyzer (one engine per worker, positions handed out in game order), the logistic winning-chances model, move classification and accuracy |
| `domain/learn` | The lesson library, written in a compact PGN-like format |
| `domain/insight` | Reading a finished game: opening recognition by position, tactic detection and how each was carried out |
| `domain/profile` | The rating, skills, achievements, the coach and the game archive, with a version-tolerant text codec |
| `ui/board` | The animated board, piece identity tracking, the piece atlas and board surfaces |
| `ui/board/sculpt` | The piece sculptor: lathe and relief geometry, z-buffered splatting, lighting and materials, and the Staunton set itself (pure Kotlin) |
| `ui/home`, `ui/game`, `ui/learn`, `ui/profile`, `ui/settings` | Screens and their view models |
| `ui/tour` | The guided tours: spotlight overlay, targets and the tours themselves |
| `ui/nav`, `ui/components`, `ui/theme`, `ui/brand` | Navigation, the shared design system, type and themes, and the brand mark |
| `audio` | Sound synthesis (pure Kotlin), playback and haptic compositions |
| `data` | Settings, saved-game and profile persistence |

The domain layer is pure Kotlin with no Android dependencies. The UI is Jetpack Compose and
Material 3 with unidirectional data flow: view models expose immutable `StateFlow` state and
the screens render it. The engine searches on a background dispatcher, so the board never
drops a frame while the computer thinks. The game review reports each judged position through a
conflated flow, so the graph redraws at the UI's pace however fast the workers finish.

## Contributing

Issues and pull requests are welcome. Please run the test suite before opening a pull request,
and keep the domain layer free of Android dependencies.

## License

Released under the [MIT License](LICENSE).

© 2026 Ram Sharma
