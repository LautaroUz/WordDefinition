package worddefinition.game

import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Drives the engine with a clock and randomness the test controls. Players are named by their id. */
class TestGame(
    config: GameConfig = GameConfig(),
    cards: Int = 20,
    pauseOnDisconnect: Boolean = false,
    seed: Int = 1,
) {
    private val random = Random(seed)
    var now: Duration = Duration.ZERO
        private set
    var state = GameState(
        config = config,
        deck = (1..cards).map { Card("$it", "Word$it", "Real meaning $it") },
        pauseOnDisconnect = pauseOnDisconnect,
    )
        private set

    val phase get() = state.phase
    val round get() = checkNotNull(state.round)
    val pause get() = state.pause

    /** The time left on the phase timer, paused or not. */
    val timeLeft get() = state.pause?.remaining ?: state.phaseEndsAt?.let { it - now }

    fun send(event: Event): Step = reduce(state, event, now, random).also { state = it.state }

    private fun accept(event: Event) = assertEquals(null, send(event).rejection, "$event was rejected")

    fun wait(seconds: Int) = wait(seconds.seconds)

    fun wait(duration: Duration) {
        now += duration
        send(Event.Tick)
    }

    fun id(name: String) = PlayerId(name)
    fun player(name: String) = state.players.getValue(id(name))
    fun score(name: String) = player(name).score

    fun join(vararg names: String) = names.forEach { accept(Event.Join(id(it), it)) }
    fun drop(vararg names: String) = names.forEach { accept(Event.Disconnect(id(it))) }
    fun leave(name: String) = accept(Event.Leave(id(name)))
    fun ready(vararg names: String) = names.forEach { accept(Event.SetReady(id(it), true)) }
    fun submit(name: String, text: String) = accept(Event.SubmitDefinition(id(name), text))
    fun hostStart() = accept(Event.HostStart)

    fun realOption() = round.options.single { it.isReal }.id
    fun optionOf(author: String) = round.options.single { id(author) in it.authors }.id
    fun vote(name: String, option: OptionId) = accept(Event.Vote(id(name), option))

    /** Everyone submits a different fake, which starts the vote. */
    fun submitAll(vararg names: String) = names.forEach { submit(it, "Fake by $it") }

    companion object {
        /** A game already writing its first round. */
        fun started(
            vararg names: String = arrayOf("ana", "bob", "cal"),
            config: GameConfig = GameConfig(),
            cards: Int = 20,
            pauseOnDisconnect: Boolean = false,
        ) = TestGame(config, cards, pauseOnDisconnect).apply {
            join(*names)
            hostStart()
        }
    }
}
