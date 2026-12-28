package worddefinition.server

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// Mirrored in web/src/protocol.ts. Change both together, along with the files in fixtures/.

val protocolJson = Json {
    classDiscriminator = "type"
    encodeDefaults = true
    ignoreUnknownKeys = true
}

@Serializable
sealed interface ClientMessage {
    @Serializable
    @SerialName("join")
    data class Join(val name: String, val token: String? = null) : ClientMessage

    @Serializable
    @SerialName("setReady")
    data class SetReady(val ready: Boolean) : ClientMessage

    @Serializable
    @SerialName("submitDefinition")
    data class SubmitDefinition(val text: String) : ClientMessage

    @Serializable
    @SerialName("vote")
    data class Vote(val optionId: String) : ClientMessage

    @Serializable
    @SerialName("leave")
    data object Leave : ClientMessage

    /** Lets a page notice a connection that died without closing. */
    @Serializable
    @SerialName("ping")
    data object Ping : ClientMessage
}

/** Error codes that don't come from the game's rules. */
object ErrorCode {
    const val BAD_MESSAGE = "BAD_MESSAGE"
    const val NOT_JOINED = "NOT_JOINED"
    const val ALREADY_JOINED = "ALREADY_JOINED"

    /** The same player connected from somewhere else. */
    const val REPLACED = "REPLACED"
}

@Serializable
sealed interface ServerMessage {
    @Serializable
    @SerialName("joined")
    data class Joined(val playerId: String, val token: String) : ServerMessage

    @Serializable
    @SerialName("pong")
    data object Pong : ServerMessage

    @Serializable
    @SerialName("error")
    data class Error(val code: String) : ServerMessage

    /** Everything one player is allowed to see. Built only by `toPlayerView`. */
    @Serializable
    @SerialName("state")
    data class State(
        /** lobby, writing, voting, reveal or finished. */
        val phase: String,
        val you: String,
        val players: List<PlayerInfo>,
        /** Until the first round starts. */
        val countdownMs: Long?,
        /** What is left of the phase. Frozen while paused. */
        val remainingMs: Long?,
        val pause: PauseInfo?,
        val round: RoundInfo?,
        val reveal: RevealInfo?,
        /** Ids of the winners, once finished. */
        val winners: List<String>,
    ) : ServerMessage
}

@Serializable
data class PlayerInfo(
    val id: String,
    val name: String,
    val connected: Boolean,
    val ready: Boolean,
    val score: Int,
    /** Has submitted a definition. Only while writing: during the vote it would give things away. */
    val submitted: Boolean,
)

@Serializable
data class PauseInfo(
    /** Null while still waiting. */
    val resumeInMs: Long?,
    val missing: List<String>,
)

@Serializable
data class RoundInfo(
    val number: Int,
    val totalRounds: Int,
    val word: String,
    /** False for a late joiner, who only watches. */
    val playing: Boolean,
    val submission: String?,
    val options: List<OptionInfo>,
    val vote: String?,
    val guessedRight: Boolean,
)

/** Every option has the same fields, whether or not it is the real one. */
@Serializable
data class OptionInfo(val id: String, val text: String, val mine: Boolean)

@Serializable
data class RevealInfo(
    val definition: String,
    val options: List<RevealedOption>,
    val correctGuessers: List<String>,
    /** Points earned this round, by player id. */
    val points: Map<String, Int>,
)

/** Authors and voters are names, so those who left can still be shown. */
@Serializable
data class RevealedOption(
    val id: String,
    val text: String,
    val real: Boolean,
    val authors: List<String>,
    val voters: List<String>,
)
