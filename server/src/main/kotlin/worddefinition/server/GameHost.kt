package worddefinition.server

import java.security.SecureRandom
import kotlin.random.Random
import kotlin.random.asKotlinRandom
import kotlin.time.Duration
import kotlin.time.TimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import worddefinition.game.Card
import worddefinition.game.Event
import worddefinition.game.GameConfig
import worddefinition.game.GameState
import worddefinition.game.OptionId
import worddefinition.game.PlayerId
import worddefinition.game.reduce

/** One connection. [outbox] holds the JSON still to be sent; [playerId] belongs to [GameHost]. */
class Session {
    // Every state is a full snapshot, so a client that falls behind can lose the oldest ones.
    val outbox = Channel<String>(capacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    internal var playerId: PlayerId? = null
}

/**
 * Owns the game. Everything that happens goes through one queue and is handled by [run], one at a
 * time, so there is nothing to lock.
 */
class GameHost(
    config: GameConfig,
    deck: List<Card>,
    private val random: Random = SecureRandom().asKotlinRandom(),
) {
    private sealed interface Command {
        data class Received(val session: Session, val text: String) : Command
        data class Closed(val session: Session) : Command
        data class Host(val event: Event) : Command
    }

    private val inbox = Channel<Command>(Channel.UNLIMITED)
    private val started = TimeSource.Monotonic.markNow()
    private val sessions = mutableMapOf<PlayerId, Session>()
    private val tokens = mutableMapOf<String, PlayerId>()

    private val mutableState = MutableStateFlow(GameState(config, deck))

    /** For the host's own screen. It contains the answers: don't show them before the reveal. */
    val state: StateFlow<GameState> = mutableState.asStateFlow()

    fun receive(session: Session, text: String) {
        inbox.trySend(Command.Received(session, text))
    }

    fun closed(session: Session) {
        inbox.trySend(Command.Closed(session))
    }

    /** A control from the host, such as starting the game. */
    fun send(event: Event) {
        inbox.trySend(Command.Host(event))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun run() {
        while (true) {
            val deadline = mutableState.value.nextDeadline()
            val command = select<Command?> {
                inbox.onReceive { it }
                if (deadline != null) {
                    onTimeout((deadline - now()).coerceAtLeast(Duration.ZERO)) { null }
                }
            }
            when (command) {
                null -> apply(Event.Tick)
                is Command.Host -> apply(command.event)
                is Command.Received -> handle(command.session, command.text)
                is Command.Closed -> handleClosed(command.session)
            }
        }
    }

    private fun now(): Duration = started.elapsedNow()

    /** Runs an event and tells everyone, if anything changed. Errors go to [from]. */
    private fun apply(event: Event, from: Session? = null): PlayerId? {
        val before = mutableState.value
        val step = reduce(before, event, now(), random)
        mutableState.value = step.state
        step.rejection?.let { rejection -> from?.send(ServerMessage.Error(rejection.name)) }
        if (step.state != before) broadcast()
        return step.playerId
    }

    private fun handle(session: Session, text: String) {
        val message = try {
            protocolJson.decodeFromString<ClientMessage>(text)
        } catch (_: IllegalArgumentException) {
            session.send(ServerMessage.Error(ErrorCode.BAD_MESSAGE))
            return
        }
        if (message is ClientMessage.Join) {
            join(session, message)
            return
        }
        if (message == ClientMessage.Ping) return session.send(ServerMessage.Pong)
        val id = session.playerId ?: return session.send(ServerMessage.Error(ErrorCode.NOT_JOINED))
        when (message) {
            is ClientMessage.Join, ClientMessage.Ping -> Unit
            is ClientMessage.SetReady -> apply(Event.SetReady(id, message.ready), session)
            is ClientMessage.SubmitDefinition -> apply(Event.SubmitDefinition(id, message.text), session)
            is ClientMessage.Vote -> apply(Event.Vote(id, OptionId(message.optionId)), session)
            ClientMessage.Leave -> {
                session.playerId = null
                sessions.remove(id)
                tokens.values.removeAll { it == id }
                apply(Event.Leave(id), session)
            }
        }
    }

    private fun join(session: Session, message: ClientMessage.Join) {
        if (session.playerId != null) return session.send(ServerMessage.Error(ErrorCode.ALREADY_JOINED))

        val known = message.token?.let { tokens[it] }
        val id = apply(Event.Join(known ?: PlayerId(randomHex(8)), message.name), session) ?: return

        // A token survives a reconnection. Coming back by name replaces the old one.
        val token = if (known == id) {
            checkNotNull(message.token)
        } else {
            tokens.values.removeAll { it == id }
            randomHex(16).also { tokens[it] = id }
        }
        sessions.put(id, session)?.let { previous ->
            previous.playerId = null
            previous.send(ServerMessage.Error(ErrorCode.REPLACED))
            previous.outbox.close()
        }
        session.playerId = id
        session.send(ServerMessage.Joined(id.value, token))
        session.send(toPlayerView(mutableState.value, id, now()))
    }

    private fun handleClosed(session: Session) {
        session.outbox.close()
        val id = session.playerId ?: return
        sessions.remove(id)
        apply(Event.Disconnect(id))
    }

    private fun broadcast() {
        val state = mutableState.value
        val now = now()
        sessions.forEach { (id, session) -> session.send(toPlayerView(state, id, now)) }
    }

    private fun Session.send(message: ServerMessage) {
        outbox.trySend(protocolJson.encodeToString(message))
    }

    private fun randomHex(bytes: Int): String =
        random.nextBytes(bytes).joinToString("") { "%02x".format(it) }
}
