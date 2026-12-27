package worddefinition.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import worddefinition.game.TestGame.Companion.started

class PlayAgainTest {
    private fun TestGame.again(config: GameConfig = state.config) =
        send(Event.HostPlayAgain(config, state.deck))

    /** One round in which ana and bob score, then the host ends the game. */
    private fun finished(cards: Int = 20, config: GameConfig = GameConfig()) =
        started(cards = cards, config = config).apply {
            submitAll("ana", "bob", "cal")
            vote("ana", realOption())
            vote("bob", realOption())
            wait(45)
            send(Event.HostEnd)
        }

    @Test
    fun `everyone is back in the lobby with no score and not ready`() {
        val game = finished()

        game.again()

        assertEquals(Phase.LOBBY, game.phase)
        assertEquals(listOf("ana", "bob", "cal"), game.state.players.values.map { it.name })
        assertTrue(game.state.players.values.all { it.score == 0 && !it.ready })
        assertNull(game.state.round)
    }

    @Test
    fun `the new game waits for everyone to be ready`() {
        val game = finished()
        game.again()

        game.ready("ana", "bob")
        game.wait(60)
        assertEquals(Phase.LOBBY, game.phase)
        game.ready("cal")
        game.wait(5)

        assertEquals(Phase.WRITING, game.phase)
        assertEquals(1, game.round.number)
    }

    @Test
    fun `players who left are not brought back, and dropped ones can return`() {
        val game = started("ana", "bob", "cal", "dan")
        game.leave("dan")
        game.drop("cal")
        game.send(Event.HostEnd)

        game.again()
        game.join("cal")

        assertEquals(listOf("ana", "bob", "cal"), game.state.players.values.map { it.name })
    }

    @Test
    fun `words from the last game are not repeated`() {
        val game = finished()
        val seen = game.round.card

        game.again()

        assertTrue(seen in game.state.usedCards)
    }

    @Test
    fun `the deck starts over when it can't fill another game`() {
        val game = finished(cards = 2, config = GameConfig(rounds = 2))

        game.again()

        assertTrue(game.state.usedCards.isEmpty())
    }

    @Test
    fun `changed settings apply to the new game`() {
        val game = finished()

        game.again(GameConfig(rounds = 3))

        assertEquals(3, game.state.config.rounds)
    }

    @Test
    fun `a game in progress cannot be restarted`() {
        val game = started()

        assertEquals(Rejection.WRONG_PHASE, game.again().rejection)
    }
}
