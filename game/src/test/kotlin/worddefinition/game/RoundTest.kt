package worddefinition.game

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import worddefinition.game.TestGame.Companion.started

class RoundTest {
    @Test
    fun `writing ends when everyone has submitted`() {
        val game = started()

        game.submitAll("ana", "bob", "cal")

        assertEquals(Phase.VOTING, game.phase)
        assertEquals(4, game.round.options.size)
    }

    @Test
    fun `writing ends after 90 seconds`() {
        val game = started()
        game.submitAll("ana", "bob")

        game.wait(89)
        assertEquals(Phase.WRITING, game.phase)
        game.wait(1)

        assertEquals(Phase.VOTING, game.phase)
    }

    @Test
    fun `a definition can be edited until the phase ends, and is normalized`() {
        val game = started()

        game.submit("ana", "first try")
        game.submit("ana", " second  try. ")

        assertEquals("Second try", game.round.submissions[PlayerId("ana")])
    }

    @Test
    fun `empty and overlong definitions are rejected on the server`() {
        val game = started()

        fun rejection(text: String) = game.send(Event.SubmitDefinition(PlayerId("ana"), text)).rejection
        assertEquals(Rejection.TEXT_EMPTY, rejection(" ?! "))
        assertEquals(Rejection.TEXT_TOO_LONG, rejection("x".repeat(201)))
        assertEquals(null, rejection("x".repeat(200)))
    }

    @Test
    fun `the real definition is normalized like the fakes`() {
        val game = started()
        game.submitAll("ana", "bob", "cal")

        val real = game.round.options.single { it.isReal }

        assertEquals(normalizeDefinition(game.round.card.definition), real.text)
    }

    @Test
    fun `option ids and order change from round to round`() {
        val game = started(config = GameConfig(rounds = 20))
        val ids = mutableListOf<OptionId>()
        val realPositions = mutableSetOf<Int>()
        repeat(10) {
            game.submitAll("ana", "bob", "cal")
            ids += game.round.options.map { it.id }
            realPositions += game.round.options.indexOfFirst { it.isReal }
            game.wait(45)
            game.send(Event.HostNext)
        }

        assertEquals(40, ids.toSet().size)
        assertTrue(realPositions.size > 1)
    }

    @Test
    fun `a player cannot vote for their own fake`() {
        val game = started()
        game.submitAll("ana", "bob", "cal")

        val step = game.send(Event.Vote(PlayerId("ana"), game.optionOf("ana")))

        assertEquals(Rejection.OWN_OPTION, step.rejection)
        assertTrue(game.round.votes.isEmpty())
    }

    @Test
    fun `a vote can be changed, and voting ends when everyone has voted`() {
        val game = started()
        game.submitAll("ana", "bob", "cal")

        game.vote("ana", game.optionOf("bob"))
        game.vote("ana", game.realOption())
        game.vote("bob", game.realOption())
        game.vote("cal", game.optionOf("bob"))

        assertEquals(Phase.REVEAL, game.phase)
        assertEquals(2, game.score("ana"))
        assertEquals(3, game.score("bob"))
        assertEquals(0, game.score("cal"))
    }

    @Test
    fun `voting ends after 45 seconds`() {
        val game = started()
        game.submitAll("ana", "bob", "cal")

        game.wait(45)

        assertEquals(Phase.REVEAL, game.phase)
    }

    @Test
    fun `a player who submitted nothing can still vote`() {
        val game = started("ana", "bob", "cal", "dan")
        game.submitAll("ana", "bob", "cal")
        game.wait(90)

        game.vote("dan", game.realOption())
        game.wait(45)

        assertEquals(2, game.score("dan"))
    }

    @Test
    fun `equal fakes merge into one option and every author scores`() {
        val game = started("ana", "bob", "cal", "dan")
        game.submit("ana", "A small boat")
        game.submit("bob", "a small boat!")
        game.submit("cal", "A tree")
        game.submit("dan", "A bird")

        assertEquals(4, game.round.options.size)
        val merged = game.optionOf("ana")
        assertEquals(merged, game.optionOf("bob"))
        assertEquals(Rejection.OWN_OPTION, game.send(Event.Vote(PlayerId("bob"), merged)).rejection)
        game.vote("cal", merged)
        game.wait(45)

        assertEquals(1, game.score("ana"))
        assertEquals(1, game.score("bob"))
    }

    @Test
    fun `a correct guess is worth 5 points, adds no option and earns nothing from votes`() {
        val game = started("ana", "bob", "cal", "dan")
        game.submit("ana", game.round.card.definition.uppercase() + "!")
        game.submitAll("bob", "cal", "dan")

        assertEquals(4, game.round.options.size)
        assertEquals(setOf(PlayerId("ana")), game.round.correctGuessers)
        assertEquals(
            Rejection.ALREADY_CORRECT,
            game.send(Event.Vote(PlayerId("ana"), game.optionOf("bob"))).rejection,
        )
        listOf("bob", "cal", "dan").forEach { game.vote(it, game.realOption()) }

        assertEquals(Phase.REVEAL, game.phase)
        assertEquals(5, game.score("ana"))
        assertEquals(2, game.score("bob"))
    }

    @Test
    fun `with fewer than 2 distinct fakes the vote is skipped and only correct guessers score`() {
        val game = started()
        game.submit("ana", game.round.card.definition)
        game.submit("bob", "Same thing")
        game.submit("cal", "same thing.")

        assertEquals(Phase.REVEAL, game.phase)
        assertEquals(5, game.score("ana"))
        assertEquals(0, game.score("bob"))
    }

    @Test
    fun `the reveal continues when everyone is ready, with a new card`() {
        val game = started()
        val first = game.round.card
        game.wait(90)

        game.ready("ana", "bob")
        assertEquals(Phase.REVEAL, game.phase)
        game.ready("cal")

        assertEquals(Phase.WRITING, game.phase)
        assertEquals(2, game.round.number)
        assertNotEquals(first, game.round.card)
    }

    @Test
    fun `the host can move on from the reveal`() {
        val game = started()
        game.wait(90)

        game.send(Event.HostNext)

        assertEquals(Phase.WRITING, game.phase)
    }

    @Test
    fun `moves are rejected outside their phase`() {
        val game = started()

        assertEquals(
            Rejection.WRONG_PHASE,
            game.send(Event.Vote(PlayerId("ana"), OptionId("x"))).rejection,
        )
        assertEquals(Rejection.WRONG_PHASE, game.send(Event.SetReady(PlayerId("ana"), true)).rejection)
        assertEquals(Rejection.WRONG_PHASE, game.send(Event.HostNext).rejection)
    }

    @Test
    fun `a move that arrives after the timer ran out is too late`() {
        val game = started()
        game.wait(89)
        val late = reduce(
            game.state,
            Event.SubmitDefinition(PlayerId("ana"), "late"),
            game.now + 2.seconds,
            Random(1),
        )

        assertEquals(Rejection.WRONG_PHASE, late.rejection)
        assertEquals(Phase.REVEAL, late.state.phase)
    }
}
