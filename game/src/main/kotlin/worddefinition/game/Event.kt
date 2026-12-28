package worddefinition.game

sealed interface Event {
    /**
     * A player arrives or comes back. [id] is the one their token identifies, or a new one.
     * See [Step.playerId] for the player they ended up as.
     */
    data class Join(val id: PlayerId, val name: String) : Event

    data class Disconnect(val id: PlayerId) : Event
    data class Leave(val id: PlayerId) : Event
    data class SetReady(val id: PlayerId, val ready: Boolean) : Event
    data class SubmitDefinition(val id: PlayerId, val text: String) : Event
    data class Vote(val id: PlayerId, val option: OptionId) : Event

    data object HostStart : Event
    data object HostNext : Event
    data object HostEnd : Event

    /** Only once the game has finished. Takes the settings and deck for the new one. */
    data class HostPlayAgain(val config: GameConfig, val deck: List<Card>) : Event
    /** New settings or deck, while still in the lobby. Later they wait for [HostPlayAgain]. */
    data class HostConfigure(val config: GameConfig, val deck: List<Card>) : Event

    data class SetPauseOnDisconnect(val enabled: Boolean) : Event

    /** A deadline was reached. Every event applies due timers first, so this does nothing else. */
    data object Tick : Event
}

enum class Rejection {
    UNKNOWN_PLAYER,
    NAME_INVALID,
    NAME_TAKEN,
    GAME_OVER,
    WRONG_PHASE,
    PAUSED,
    ALREADY_STARTING,
    NOT_PLAYING,
    TEXT_EMPTY,
    TEXT_TOO_LONG,
    ALREADY_CORRECT,
    UNKNOWN_OPTION,
    OWN_OPTION,
    NOT_ENOUGH_PLAYERS,
    NO_CARDS,
}

/** The result of an event. A rejected event changes nothing beyond the timers that were due. */
data class Step(
    val state: GameState,
    val rejection: Rejection? = null,
    /** For an accepted [Event.Join], who the caller now is. */
    val playerId: PlayerId? = null,
)
