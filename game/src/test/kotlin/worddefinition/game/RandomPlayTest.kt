package worddefinition.game

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** Thousands of arbitrary events. Whatever happens, the game must stay consistent and able to go on. */
class RandomPlayTest {
    private val names = listOf("ana", "bob", "cal", "dan", "eve")

    private fun TestGame.randomEvent(random: Random): Event {
        val id = PlayerId(names.random(random))
        val options = state.round?.options.orEmpty()
        return when (random.nextInt(21)) {
            0, 1, 2 -> Event.Join(id, id.value)
            3, 4 -> Event.Disconnect(id)
            5 -> Event.Leave(id)
            6, 7, 8 -> Event.SetReady(id, random.nextInt(5) > 0)
            9, 10, 11 -> Event.SubmitDefinition(
                id,
                listOf("one", "two", "three", state.round?.card?.definition ?: "four").random(random),
            )
            12, 13, 14 -> Event.Vote(id, options.randomOrNull(random)?.id ?: OptionId("none"))
            15 -> Event.HostStart
            16 -> Event.HostNext
            17 -> Event.SetPauseOnDisconnect(random.nextBoolean())
            18 -> if (random.nextInt(20) == 0) Event.HostEnd else Event.Tick
            19 -> Event.HostPlayAgain(state.config, state.deck)
            else -> Event.Tick
        }
    }

    private fun check(game: TestGame) {
        val state = game.state
        val next = state.nextDeadline()
        assertTrue(next == null || next > game.now, "an overdue timer was left behind: $state")
        if (state.pause != null) assertTrue(state.phaseEndsAt == null, "timer running while paused: $state")
        if (state.phase == Phase.WRITING || state.phase == Phase.VOTING) {
            assertTrue(state.pause != null || state.phaseEndsAt != null, "nothing can end this phase: $state")
        }
        val options = state.round?.options.orEmpty()
        if (options.isNotEmpty()) assertTrue(options.count { it.isReal } == 1)
        state.round?.votes?.forEach { (voter, optionId) ->
            assertTrue(voter !in options.first { it.id == optionId }.authors, "voted for own fake")
        }
    }

    @Test
    fun `no sequence of events breaks the game`() {
        val reached = mutableSetOf<Phase>()
        repeat(500) { seed ->
            val random = Random(seed)
            val game = TestGame(seed = seed)
            game.join("ana", "bob", "cal")
            repeat(400) {
                if (random.nextInt(4) == 0) game.wait((random.nextInt(12_000)).milliseconds)
                game.send(game.randomEvent(random))
                check(game)
                reached += game.phase
            }
        }
        assertTrue(reached.containsAll(Phase.entries))
    }
}
