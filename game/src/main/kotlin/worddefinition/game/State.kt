package worddefinition.game

import kotlin.time.Duration

@JvmInline
value class PlayerId(val value: String)

@JvmInline
value class OptionId(val value: String)

enum class Phase { LOBBY, WRITING, VOTING, REVEAL, FINISHED }

enum class Presence {
    /** Has a connection, or lost it less than the grace period ago. */
    CONNECTED,

    /** Phases no longer wait for this player. */
    DISCONNECTED,

    /** Gone long enough to stop being a playing player until they come back. */
    TIMED_OUT,

    /** Left on purpose. Their name and score are kept in case they return. */
    LEFT,
}

data class Player(
    val id: PlayerId,
    val name: String,
    val presence: Presence = Presence.CONNECTED,
    /** When the connection was lost, or null while there is one. */
    val droppedAt: Duration? = null,
    val ready: Boolean = false,
    val score: Int = 0,
)

/** An entry on the voting screen. [authors] is empty for the real definition. */
data class Option(
    val id: OptionId,
    val text: String,
    val authors: Set<PlayerId>,
    val isReal: Boolean,
)

data class Round(
    val number: Int,
    val card: Card,
    /** Who was in the game when the round started. Late joiners are never added. */
    val participants: Set<PlayerId>,
    /** Normalized text by author. */
    val submissions: Map<PlayerId, String> = emptyMap(),
    /** Set when voting starts, in the order everyone sees. */
    val options: List<Option> = emptyList(),
    /** Submitted the real definition, so they don't vote. Set when voting starts. */
    val correctGuessers: Set<PlayerId> = emptySet(),
    val votes: Map<PlayerId, OptionId> = emptyMap(),
    /** Points earned this round, set at the reveal. */
    val points: Map<PlayerId, Int> = emptyMap(),
    val resumeBonusesUsed: Int = 0,
)

/** The 5 s before the first round. It restarts if the set of [players] changes. */
data class LobbyCountdown(val endsAt: Duration, val players: Set<PlayerId>)

data class Pause(
    /** What was left on the phase timer, or null if the phase has none. */
    val remaining: Duration?,
    /** When play resumes, or null while something is still keeping the game paused. */
    val resumesAt: Duration? = null,
    /** False before a new round that replaces a dropped one: it already has all its time. */
    val grantsBonus: Boolean = true,
)

data class GameState(
    /** Fixed for the whole game. */
    val config: GameConfig,
    val deck: List<Card>,
    val pauseOnDisconnect: Boolean = false,
    val phase: Phase = Phase.LOBBY,
    /** In the order they joined. */
    val players: Map<PlayerId, Player> = emptyMap(),
    val round: Round? = null,
    /** Kept across rematches, so friends don't get a word they already know. */
    val usedCards: Set<Card> = emptySet(),
    /** Rounds that reached the reveal. Dropped rounds don't count. */
    val completedRounds: Int = 0,
    val lobbyCountdown: LobbyCountdown? = null,
    /** When the current phase times out. Null if it has no timer, or while paused. */
    val phaseEndsAt: Duration? = null,
    val pause: Pause? = null,
) {
    /** The next moment something happens on its own. Send [Event.Tick] then. */
    fun nextDeadline(): Duration? = listOfNotNull(
        nextPresenceChange(),
        lobbyCountdown?.endsAt,
        phaseEndsAt,
        pause?.resumesAt,
    ).minOrNull()

    internal fun nextPresenceChange(): Duration? =
        players.values.mapNotNull { presenceChangeAt(it) }.minOrNull()

    internal fun presenceChangeAt(player: Player): Duration? {
        val droppedAt = player.droppedAt ?: return null
        return when (player.presence) {
            Presence.CONNECTED -> droppedAt + config.gracePeriod
            Presence.DISCONNECTED -> droppedAt + config.playerTimeout
            Presence.TIMED_OUT, Presence.LEFT -> null
        }
    }

    /**
     * The players the game is being played by right now: during a round, its participants;
     * otherwise everyone who will be in the next one. Excludes those who left or timed out.
     */
    fun playingPlayers(): List<Player> {
        val inRound = round?.participants?.takeIf { phase == Phase.WRITING || phase == Phase.VOTING }
        return players.values.filter {
            it.presence != Presence.LEFT &&
                it.presence != Presence.TIMED_OUT &&
                (inRound == null || it.id in inRound)
        }
    }

    internal fun connectedPlayers(): List<Player> =
        players.values.filter { it.presence == Presence.CONNECTED }

    /** The highest scorers among those who haven't left. Ties are shared. */
    fun winners(): List<Player> {
        val ranked = players.values.filter { it.presence != Presence.LEFT }
        val best = ranked.maxOfOrNull { it.score } ?: return emptyList()
        return ranked.filter { it.score == best }
    }
}
