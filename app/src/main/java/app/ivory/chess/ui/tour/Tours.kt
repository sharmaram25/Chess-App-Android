package app.ivory.chess.ui.tour

/**
 * The guided tours. They skip what explains itself (how to move a piece, what Pass & Play is)
 * and spend each stop on what is not visible at a glance: how the rating works, what the review
 * tells you, how lessons follow you into your games. Two short sentences at most per stop.
 *
 * The home tour plays the first time the app opens (or after an update that brings it); the
 * others the first time each place is visited. Every tour can be skipped and replayed from
 * Settings.
 */
object Tours {

    val HOME = Tour(
        "home-v1",
        listOf(
            TourStep(
                "home.profile", "Your Ivory rating",
                "Calculated from your games against the computer, weighted by each opponent's strength. Your skills, achievements and every past game are kept here.",
            ),
            TourStep(
                "home.play", "Every game, reviewed",
                "When a game ends, each move is graded and the result names your opening and the tactics you found, nearly found or missed.",
            ),
            TourStep(
                "home.learn", "Lessons that follow you",
                "Play an opening or tactic you have studied and your games will recognise it. Any lesson position can be played out against the computer.",
            ),
            TourStep(
                "home.puzzle", "Puzzle of the day",
                "A new position every day from the tactics, mates and endgames. Solving it keeps your streak going.",
            ),
            TourStep(
                "home.settings", "Make the set your own",
                "Six boards, three hand-finished piece sets and the pace the pieces travel at. This tour can be replayed here.",
            ),
        ),
    )

    val GAME = Tour(
        "game-v1",
        listOf(
            TourStep(
                "game.strip", "The scoresheet",
                "Tap any move to look back at that position; Live returns you to the game.",
            ),
            TourStep(
                "game.bar", "Hints and take-backs",
                "A hint draws the engine's choice as an arrow. More options, including resign and copy PGN, sit under the dots.",
            ),
        ),
    )

    val REVIEW = Tour(
        "review-v1",
        listOf(
            TourStep(
                "game.board", "Every move graded",
                "Badges mark the best moves and the errors, a green arrow shows what was better, and the frame becomes an evaluation bar.",
            ),
            TourStep(
                "review.coach", "The coach line",
                "What the move did, the stronger alternative, and any tactic it contained.",
            ),
            TourStep(
                "review.graph", "The turning points",
                "Drag along the graph to travel through the game. Coloured marks flag the moments that decided it.",
            ),
        ),
    )

    val LEARN = Tour(
        "learn-v1",
        listOf(
            TourStep(
                "learn.tracks", "Seven tracks",
                "From the rules to master technique and the great games of history. Each card shows your progress.",
            ),
            TourStep(
                "learn.next", "Study, then play",
                "Lessons mix explanation, demonstrations and puzzles. What you finish counts toward your skills and is recognised in your games.",
            ),
        ),
    )

    val PROFILE = Tour(
        "profile-v1",
        listOf(
            TourStep(
                "profile.rating", "How the rating works",
                "Elo against the five computer opponents. It is provisional for your first five games, then settles.",
            ),
            TourStep(
                "profile.coach", "Your coach",
                "Suggestions drawn from your record: the right opponent next, or the lesson for an idea you keep missing.",
            ),
            TourStep(
                "profile.games", "Every game kept",
                "Reopen any of your last 60 games for a full review with its highlights.",
            ),
        ),
    )

    val ALL = listOf(HOME, GAME, REVIEW, LEARN, PROFILE)
}
