package worddefinition.game

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Every number in the rules. The host app's settings can override the ones it exposes. */
data class GameConfig(
    val minPlayers: Int = 3,
    val rounds: Int = 8,
    val maxNameLength: Int = 20,
    val maxDefinitionLength: Int = 200,

    val lobbyCountdown: Duration = 5.seconds,
    val writingTime: Duration = 90.seconds,
    val votingTime: Duration = 45.seconds,

    val pointsForRealVote: Int = 2,
    val pointsPerVoteReceived: Int = 1,
    val pointsForCorrectGuess: Int = 5,

    /** How long a dropped player still counts as connected. */
    val gracePeriod: Duration = 10.seconds,
    /** Counted from the drop. After it, the player is no longer a playing player. */
    val playerTimeout: Duration = 30.seconds,

    val resumeCountdown: Duration = 3.seconds,
    val writingResumeBonus: Duration = 10.seconds,
    val votingResumeBonus: Duration = 5.seconds,
    val maxResumeBonusesPerRound: Int = 2,
)
